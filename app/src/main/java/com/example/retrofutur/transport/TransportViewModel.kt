package com.example.retrofutur.transport

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.retrofutur.transport.TransportGtfsRepository.normalizeSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

// --- UI models ---

data class SncfUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val departures: List<SncfDepartureUi> = emptyList(),
)

data class SncfDepartureUi(
    val originName: String,
    val originTime: String,
    val destinationName: String,
    val destinationTime: String,
)

data class OptymoUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    // tab label → liste de départs
    val departuresByTab: Map<String, List<OptymoRowUi>> = emptyMap(),
)

data class OptymoRowUi(
    val stopName: String,
    val time: String,
    val route: String,
    val headsign: String,
)

// --- ViewModel ---

/** Timetable sources (open data). */
private const val SNCF_GTFS_URL =
    "https://eu.ftp.opendatasoft.com/sncf/plandata/Export_OpenData_SNCF_GTFS_NewTripId.zip"

/** Permanent data.gouv.fr link: always redirects to the latest Optymo file (the dated URL broke). */
private const val OPTYMO_GTFS_URL =
    "https://www.data.gouv.fr/fr/datasets/r/797c424e-7d28-4e65-84f6-6677e47d8a6e"

class TransportViewModel(app: Application) : AndroidViewModel(app) {

    private val _sncf = MutableStateFlow(SncfUiState())
    val sncf: StateFlow<SncfUiState> = _sncf.asStateFlow()

    private val _optymo = MutableStateFlow(OptymoUiState())
    val optymo: StateFlow<OptymoUiState> = _optymo.asStateFlow()

    // Parsed timetables of the day (kept in memory, reloaded after midnight)
    private var sncfFeed: TransportFeedData? = null
    private var optymoFeed: TransportFeedData? = null

    private val busStops = listOf(
        StopSpec("Gare", listOf("Gare", "Gare Centrale"), listOf("gare")),
        StopSpec("Faubourg de Lyon", listOf("Faubourg de Lyon", "Faubourg Lyon"), listOf("faubourg de lyon", "faubourg lyon", "faubourg")),
        StopSpec("IUT", listOf("IUT"), listOf("iut")),
        StopSpec("Mairie Valdoie", listOf("Mairie Valdoie", "Valdoie"), listOf("mairie valdoie", "valdoie")),
    )

    init {
        loadSncf()
        loadOptymo()
    }

    /** Called every 30 s by the screen: recomputes the next departures, reloads after midnight. */
    fun refreshDepartures() {
        val today = LocalDate.now()
        val now = currentSecondsOfDay()
        sncfFeed?.let { feed ->
            if (feed.serviceDate != today) loadSncf() else viewModelScope.launch { computeSncf(feed, now) }
        }
        optymoFeed?.let { feed ->
            if (feed.serviceDate != today) loadOptymo() else viewModelScope.launch { computeOptymo(feed, now) }
        }
    }

    private fun loadSncf() = viewModelScope.launch {
        _sncf.value = SncfUiState(isLoading = true)
        runCatching {
            val archive = TransportGtfsRepository.cachedArchive(getApplication<Application>().cacheDir, SNCF_GTFS_URL, "sncf")
            val feed = TransportGtfsRepository.loadFeed(archive, keepStop = { stop ->
                TrainJourneys.isBesanconViotte(stop.name) || TrainJourneys.isBelfortVille(stop.name)
            })
            sncfFeed = feed
            computeSncf(feed, currentSecondsOfDay())
        }.onFailure { e ->
            _sncf.value = SncfUiState(isLoading = false, error = e.message ?: "Erreur SNCF")
        }
    }

    private fun loadOptymo() = viewModelScope.launch {
        _optymo.value = OptymoUiState(isLoading = true)
        runCatching {
            val archive = TransportGtfsRepository.cachedArchive(getApplication<Application>().cacheDir, OPTYMO_GTFS_URL, "optymo")
            val keywords = busStops.flatMap { it.keywords + it.aliases }.map { it.normalizeSearch() }
            val feed = TransportGtfsRepository.loadFeed(archive, keepStop = { stop ->
                val name = stop.name.normalizeSearch()
                keywords.any { name.contains(it) }
            })
            optymoFeed = feed
            computeOptymo(feed, currentSecondsOfDay())
        }.onFailure { e ->
            _optymo.value = OptymoUiState(isLoading = false, error = e.message ?: "Erreur Optymo")
        }
    }

    /** Next trains between Besançon Viotte and Belfort-Ville (both directions), for the rest of the day. */
    private suspend fun computeSncf(feed: TransportFeedData, nowSeconds: Int) = withContext(Dispatchers.Default) {
        val journeys = TrainJourneys.between(
            feed,
            isStationA = TrainJourneys::isBesanconViotte,
            isStationB = TrainJourneys::isBelfortVille,
            fromSeconds = nowSeconds,
            limit = 6,
        )
        _sncf.value = SncfUiState(
            isLoading = false,
            departures = journeys.map { j ->
                SncfDepartureUi(
                    originName = formatSncfStationName(j.fromName),
                    originTime = j.departureTime,
                    destinationName = formatSncfStationName(j.toName),
                    destinationTime = j.arrivalTime,
                )
            }
        )
    }

    /** Next buses (lines 1, 2, 3 first) at each followed stop, within the next hour. */
    private suspend fun computeOptymo(feed: TransportFeedData, nowSeconds: Int) = withContext(Dispatchers.Default) {
        val until = nowSeconds + 3600
        val routeFilter = setOf("1", "2", "3")

        val departuresByTab = busStops.associate { spec ->
            val stops = buildList {
                TransportGtfsRepository.findStopByAliases(feed, spec.aliases)?.let { add(it) }
                spec.keywords.forEach { kw -> addAll(TransportGtfsRepository.findStopsByKeyword(feed, kw)) }
            }.distinctBy { it.id }

            val raw = stops.flatMap { stop ->
                TransportGtfsRepository.departuresForStopWindow(
                    feedData = feed,
                    stopId = stop.id,
                    fromSeconds = nowSeconds,
                    toSeconds = until,
                    allowedRoutes = emptySet(),
                    limit = 20,
                )
            }.sortedBy { it.sortKey }

            val filtered = raw.filter { matchesOptymoRoute(it.routeLabel, routeFilter) }
            val rows = (filtered.ifEmpty { raw })
                .map { d -> OptymoRowUi(d.stopName, d.departureTime.take(5), d.routeLabel, d.headsign) }
                .distinctBy { Triple(it.time, it.route, it.headsign) } // same bus at two nearby stops: once
                .take(8)

            spec.label to rows
        }

        _optymo.value = OptymoUiState(isLoading = false, departuresByTab = departuresByTab)
    }

    // --- helpers ---

    private fun formatSncfStationName(raw: String): String = when {
        TrainJourneys.isBesanconViotte(raw) -> "Besançon Viotte"
        TrainJourneys.isBelfortVille(raw) -> "Belfort-ville"
        else -> raw
    }

    private fun matchesOptymoRoute(label: String, allowed: Set<String>): Boolean {
        if (allowed.isEmpty()) return true
        val n = label.normalizeSearch()
        if (n in allowed) return true
        if (n.split(" ").any { it in allowed }) return true
        return "\\d+".toRegex().findAll(n).any { it.value in allowed }
    }

    private data class StopSpec(
        val label: String,
        val aliases: List<String>,
        val keywords: List<String>,
    )
}

private fun currentSecondsOfDay(): Int {
    val t = LocalTime.now()
    return t.hour * 3600 + t.minute * 60 + t.second
}
