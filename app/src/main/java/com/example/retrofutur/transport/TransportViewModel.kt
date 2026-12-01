package com.example.retrofutur.transport

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.retrofutur.transport.TransportGtfsRepository.normalizeSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

// --- UI models ---

data class TrainRowUi(
    val fromName: String,
    val departureTime: String,
    val toName: String,
    val arrivalTime: String,
    val countdown: String,
    /** true = leaves from Belfort (towards Besançon), false = leaves from Besançon */
    val fromBelfort: Boolean,
    /** The next train of the list (highlighted) */
    val isNext: Boolean,
    /** Real time: "+5 min", "à l'heure", "SUPPRIMÉ" (null = no real-time data for this train) */
    val realtime: String?,
    val delayed: Boolean,
    val canceled: Boolean,
    val journey: TrainJourney,
)

data class TrainUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val rows: List<TrainRowUi> = emptyList(),
    /** "temps réel 14:32" or null when the real-time feed is unavailable */
    val realtimeStatus: String? = null,
)

/** A followed stop, grouped by name (a stop usually has one id per direction). */
data class FollowedStopUi(val name: String, val ids: Set<String>, val shown: Boolean)

data class BusRowUi(
    val stopName: String,
    val time: String,
    val countdown: String,
    val route: String,
    val headsign: String,
)

data class BusUiState(
    val network: BusNetwork,
    val isLoading: Boolean = true,
    val error: String? = null,
    val stops: List<FollowedStopUi> = emptyList(),
    val rows: List<BusRowUi> = emptyList(),
)

data class TransportUiState(
    val visibleSections: Set<String> = emptySet(),
    val train: TrainUiState = TrainUiState(),
    val buses: List<BusUiState> = emptyList(),
)

// --- ViewModel ---

class TransportViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = TransportPrefs(app)
    private val cacheDir: File get() = getApplication<Application>().cacheDir

    private val _state = MutableStateFlow(
        TransportUiState(
            visibleSections = prefs.visibleSections,
            buses = TransportNetworks.ALL.map { BusUiState(it) },
        )
    )
    val state: StateFlow<TransportUiState> = _state.asStateFlow()

    // Timetables of the day (followed stops only), reloaded after midnight
    private var trainFeed: TransportFeedData? = null
    private val busFeeds = HashMap<BusNetworkId, TransportFeedData>()
    private val catalogs = HashMap<BusNetworkId, List<GtfsStop>>()

    // SNCF real time (trip updates), refreshed at most every 2 minutes while the page is visible
    private var realtime: Map<String, TripRealtime> = emptyMap()
    private var realtimeFetchedAt = 0L
    private var realtimeStatus: String? = null

    init {
        loadTrains()
        TransportNetworks.ALL.forEach { loadBusNetwork(it) }
    }

    // ── Actions from the screen ──

    /** Called every 30 s while the TRANSPORT page is visible: countdowns, next departures, midnight reload. */
    fun refreshDepartures() {
        val today = LocalDate.now()
        trainFeed?.let { if (it.serviceDate != today) loadTrains() else updateTrains(it) }
        TransportNetworks.ALL.forEach { net ->
            busFeeds[net.id]?.let { if (it.serviceDate != today) loadBusNetwork(net) else updateBuses(net) }
        }
        refreshRealtimeIfStale()
    }

    /** Filter button: show / hide a section ("TRAIN", "OPTYMO", "GINKO"). At least one stays visible. */
    fun toggleSection(key: String) {
        val current = _state.value.visibleSections
        val next = if (key in current) current - key else current + key
        if (next.isEmpty()) return
        prefs.visibleSections = next
        _state.update { it.copy(visibleSections = next) }
    }

    /** Stop chip: show / hide the departures of a followed stop. */
    fun toggleStop(network: BusNetworkId, stopName: String) {
        val hidden = prefs.hiddenStops(network)
        prefs.setHiddenStops(network, if (stopName in hidden) hidden - stopName else hidden + stopName)
        updateBuses(TransportNetworks.byId(network))
    }

    /** Stop names of a network matching [query] (stop picker). */
    suspend fun searchStops(network: BusNetworkId, query: String): List<String> = withContext(Dispatchers.Default) {
        val q = query.normalizeSearch()
        catalogs[network].orEmpty().asSequence()
            .map { it.name }.distinct()
            .filter { q.isBlank() || it.normalizeSearch().contains(q) }
            .take(30).toList()
    }

    /** Follow / unfollow every stop with this name (both directions). */
    fun setFollowed(network: BusNetworkId, stopName: String, follow: Boolean) {
        val net = TransportNetworks.byId(network)
        val ids = catalogs[network].orEmpty().filter { it.name == stopName }.map { it.id }.toSet()
        val current = followedIds(net)
        val next = if (follow) current + ids else current - ids
        prefs.setFollowedStops(network, next)
        loadBusNetwork(net)
    }

    fun isFollowed(network: BusNetworkId, stopName: String): Boolean {
        val ids = followedIds(TransportNetworks.byId(network))
        return catalogs[network].orEmpty().any { it.name == stopName && it.id in ids }
    }

    // ── Trains ──

    private fun loadTrains() = viewModelScope.launch {
        _state.update { it.copy(train = TrainUiState(isLoading = true)) }
        runCatching {
            val today = LocalDate.now()
            val cache = File(cacheDir, "transport/" + DepartureCache.feedFileName("sncf", today, listOf("besancon-belfort")))
            val feed = withContext(Dispatchers.IO) { DepartureCache.readFeed(cache) } ?: run {
                val archive = TransportGtfsRepository.cachedArchive(cacheDir, TransportNetworks.SNCF_GTFS_URL, "sncf")
                TransportGtfsRepository.loadFeed(archive, keepStop = { stop ->
                    TrainJourneys.isBesanconViotte(stop.name) || TrainJourneys.isBelfortVille(stop.name)
                }, date = today).also { withContext(Dispatchers.IO) { DepartureCache.writeFeed(cache, it) } }
            }
            trainFeed = feed
            updateTrains(feed)
            refreshRealtimeIfStale()
        }.onFailure { e ->
            _state.update { it.copy(train = TrainUiState(isLoading = false, error = e.message ?: "Erreur SNCF")) }
        }
    }

    private fun refreshRealtimeIfStale() {
        if (System.currentTimeMillis() - realtimeFetchedAt < 120_000) return
        realtimeFetchedAt = System.currentTimeMillis()
        viewModelScope.launch {
            SncfRealtime.fetch()
                .onSuccess {
                    realtime = it
                    realtimeStatus = "temps réel " + LocalTime.now().toString().take(5)
                }
                .onFailure { realtimeStatus = null } // keep the timetable, just without real time
            trainFeed?.let { updateTrains(it) }
        }
    }

    private fun updateTrains(feed: TransportFeedData) = viewModelScope.launch(Dispatchers.Default) {
        val now = secondsOfDay()
        // Look back 30 min: a delayed train may still be to come
        val journeys = TrainJourneys.between(
            feed, TrainJourneys::isBesanconViotte, TrainJourneys::isBelfortVille, fromSeconds = now - 1800, limit = 10,
        )
        val rows = journeys
            .map { j -> j to realtime[j.tripId] }
            .filter { (j, rt) -> j.sortKey + (rt?.departureDelay(j.fromStopId) ?: 0) >= now }
            .take(4)
            .mapIndexed { index, (j, rt) ->
                val delay = rt?.departureDelay(j.fromStopId)
                val expected = j.sortKey + (delay ?: 0)
                TrainRowUi(
                    fromName = stationLabel(j.fromName),
                    departureTime = j.departureTime,
                    toName = stationLabel(j.toName),
                    arrivalTime = j.arrivalTime,
                    countdown = if (rt?.canceled == true) "" else Countdown.label(now, expected),
                    fromBelfort = TrainJourneys.isBelfortVille(j.fromName),
                    isNext = index == 0,
                    realtime = SncfRealtime.label(rt, j.fromStopId),
                    delayed = (delay ?: 0) >= 60,
                    canceled = rt?.canceled == true,
                    journey = j,
                )
            }
        _state.update { it.copy(train = TrainUiState(isLoading = false, rows = rows, realtimeStatus = realtimeStatus)) }
    }

    // ── Buses / trams ──

    private fun loadBusNetwork(net: BusNetwork) = viewModelScope.launch {
        updateBusState(net.id) { it.copy(isLoading = true, error = null) }
        runCatching {
            val today = LocalDate.now()
            val archive = TransportGtfsRepository.cachedArchive(cacheDir, net.gtfsUrl, net.id.name.lowercase())

            // Catalog of all stops (stop picker), cached for the day
            val catalogFile = File(cacheDir, "transport/stops_${net.id.name}_$today.tsv")
            val catalog = withContext(Dispatchers.IO) {
                DepartureCache.readStops(catalogFile)
                    ?: TransportGtfsRepository.readStops(archive).also { DepartureCache.writeStops(catalogFile, it) }
            }
            catalogs[net.id] = catalog

            val followed = followedIds(net)
            val cache = File(cacheDir, "transport/" + DepartureCache.feedFileName(net.id.name, today, followed))
            val feed = withContext(Dispatchers.IO) { DepartureCache.readFeed(cache) } ?: run {
                TransportGtfsRepository.loadFeed(archive, keepStop = { it.id in followed }, date = today)
                    .also { withContext(Dispatchers.IO) { DepartureCache.writeFeed(cache, it) } }
            }
            busFeeds[net.id] = feed
            updateBuses(net)
        }.onFailure { e ->
            updateBusState(net.id) { it.copy(isLoading = false, error = e.message ?: "Erreur ${net.label}") }
        }
    }

    /** Followed stop ids; first launch: the default stops (exact name first, else "contains"). */
    private fun followedIds(net: BusNetwork): Set<String> {
        prefs.followedStops(net.id)?.let { return it }
        val catalog = catalogs[net.id] ?: return emptySet()
        val ids = net.defaultStops.flatMap { wanted ->
            val w = wanted.normalizeSearch()
            catalog.filter { it.name.normalizeSearch() == w }
                .ifEmpty { catalog.filter { it.name.normalizeSearch().contains(w) }.take(4) }
        }.map { it.id }.toSet()
        if (ids.isNotEmpty()) prefs.setFollowedStops(net.id, ids)
        return ids
    }

    private fun updateBuses(net: BusNetwork) = viewModelScope.launch(Dispatchers.Default) {
        val feed = busFeeds[net.id] ?: return@launch
        val now = secondsOfDay()
        val hidden = prefs.hiddenStops(net.id)
        val stops = feed.stops.groupBy { it.name }.map { (name, list) ->
            FollowedStopUi(name, list.map { it.id }.toSet(), shown = name !in hidden)
        }.sortedBy { it.name }
        val shownIds = stops.filter { it.shown }.flatMap { it.ids }.toSet()
        val rows = shownIds.flatMap { id ->
            TransportGtfsRepository.departuresForStopWindow(feed, id, now, now + 3600, emptySet(), limit = 12)
        }
            .sortedBy { it.sortKey }
            // Direction = destination only: Ginko adds the route ("Pôle Temis par Gare Viotte et Campus")
            .map { d -> BusRowUi(d.stopName, d.departureTime.take(5), Countdown.label(now, d.sortKey), d.routeLabel, d.headsign.substringBefore(" par ").trim()) }
            .distinctBy { listOf(it.stopName, it.time, it.route, it.headsign) }
            .take(10)
        updateBusState(net.id) { it.copy(isLoading = false, error = null, stops = stops, rows = rows) }
    }

    private fun updateBusState(id: BusNetworkId, change: (BusUiState) -> BusUiState) {
        _state.update { s -> s.copy(buses = s.buses.map { if (it.network.id == id) change(it) else it }) }
    }

    private fun stationLabel(raw: String): String = when {
        TrainJourneys.isBesanconViotte(raw) -> "Besançon"
        TrainJourneys.isBelfortVille(raw) -> "Belfort"
        else -> raw
    }
}

private fun secondsOfDay(): Int {
    val t = LocalTime.now()
    return t.hour * 3600 + t.minute * 60 + t.second
}
