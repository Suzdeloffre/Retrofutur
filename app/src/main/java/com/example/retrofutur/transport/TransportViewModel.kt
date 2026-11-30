package com.example.retrofutur.transport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Calendar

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

class TransportViewModel : ViewModel() {

    private val _sncf = MutableStateFlow(SncfUiState())
    val sncf: StateFlow<SncfUiState> = _sncf.asStateFlow()

    private val _optymo = MutableStateFlow(OptymoUiState())
    val optymo: StateFlow<OptymoUiState> = _optymo.asStateFlow()

    // Cache en mémoire (survit aux recompositions, pas aux process kills)
    private var sncfFeed: TransportFeedData? = null
    private var optymoFeed: TransportFeedData? = null

    init {
        loadSncf()
        loadOptymo()
    }

    // Appelé par le tick de 30s depuis l'UI — recalcul uniquement sur Dispatchers.Default
    fun refreshDepartures() {
        val now = currentSecondsOfDay()
        val sncfData = sncfFeed
        val optymoData = optymoFeed
        if (sncfData != null) viewModelScope.launch { computeSncf(sncfData, now) }
        if (optymoData != null) viewModelScope.launch { computeOptymo(optymoData, now) }
    }

    private fun loadSncf() = viewModelScope.launch {
        _sncf.value = SncfUiState(isLoading = true)
        runCatching {
            val feed = withContext(Dispatchers.IO) {
                // Add small delay to prevent starvation
                delay(50)
                TransportGtfsRepository.loadFeed(
                    "https://eu.ftp.opendatasoft.com/sncf/plandata/Export_OpenData_SNCF_GTFS_NewTripId.zip"
                )
            }
            sncfFeed = feed
            computeSncf(feed, currentSecondsOfDay())
        }.onFailure { e ->
            _sncf.value = SncfUiState(isLoading = false, error = e.message ?: "Erreur SNCF")
        }
    }

    private fun loadOptymo() = viewModelScope.launch {
        _optymo.value = OptymoUiState(isLoading = true)
        runCatching {
            val feed = withContext(Dispatchers.IO) {
                // Add small delay to prevent starvation
                delay(50)
                TransportGtfsRepository.loadFeed(
                    "https://static.data.gouv.fr/resources/arrets-circuits-et-horaires-du-reseau-optymo-de-belfort/20260213-085833/gtfs.zip"
                )
            }
            optymoFeed = feed
            computeOptymo(feed, currentSecondsOfDay())
        }.onFailure { e ->
            _optymo.value = OptymoUiState(isLoading = false, error = e.message ?: "Erreur Optymo")
        }
    }

    // Tout le filtrage lourd se fait ici — sur Dispatchers.Default (CPU), pas sur Main
    private suspend fun computeSncf(feed: TransportFeedData, nowSeconds: Int) =
        withContext(Dispatchers.Default) {
            val until = nowSeconds + 3600
            val departures = feed.stops
                .filter { isSncfTargetStation(it.name) }
                .flatMap { stop ->
                    TransportGtfsRepository.departuresForStopWindow(
                        feedData = feed,
                        stopId = stop.id,
                        fromSeconds = nowSeconds,
                        toSeconds = until,
                        allowedRoutes = emptySet(),
                        limit = 50,
                    )
                }
                .filter { isSncfCommuteTrip(it) }
                .distinctBy {
                    it.originDepartureTime + it.destinationArrivalTime +
                        it.originStopName + it.destinationStopName
                }
                .sortedBy { it.sortKey }
                .take(12)
                .map { d ->
                    SncfDepartureUi(
                        originName = formatSncfStationName(d.originStopName),
                        originTime = d.originDepartureTime,
                        destinationName = formatSncfStationName(d.destinationStopName),
                        destinationTime = d.destinationArrivalTime,
                    )
                }

            _sncf.value = SncfUiState(isLoading = false, departures = departures)
        }

    private suspend fun computeOptymo(feed: TransportFeedData, nowSeconds: Int) =
        withContext(Dispatchers.Default) {
            val until = nowSeconds + 3600
            val routeFilter = setOf("1", "2", "3")
            val stopSpecs = listOf(
                StopSpec("Gare", listOf("Gare", "Gare Centrale"), listOf("gare")),
                StopSpec("Faubourg de Lyon", listOf("Faubourg de Lyon", "Faubourg Lyon"), listOf("faubourg de lyon", "faubourg lyon", "faubourg")),
                StopSpec("IUT", listOf("IUT"), listOf("iut")),
                StopSpec("Mairie Valdoie", listOf("Mairie Valdoie", "Valdoie"), listOf("mairie valdoie", "valdoie")),
            )

            val departuresByTab = stopSpecs.associate { spec ->
                val stops = buildList {
                    TransportGtfsRepository.findStopByAliases(feed, spec.aliases)?.let { add(it) }
                    spec.keywords.forEach { kw ->
                        addAll(TransportGtfsRepository.findStopsByKeyword(feed, kw))
                    }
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
                val rows = (if (filtered.isNotEmpty()) filtered else raw)
                    .take(12)
                    .map { d ->
                        OptymoRowUi(
                            stopName = d.stopName,
                            time = d.departureTime,
                            route = d.routeLabel,
                            headsign = d.headsign,
                        )
                    }

                spec.label to rows
            }

            _optymo.value = OptymoUiState(isLoading = false, departuresByTab = departuresByTab)
        }

    // --- helpers (déplacés hors Compose) ---

    private fun isSncfTargetStation(name: String): Boolean {
        val n = name.normalizeSearch()
        return n.contains("besancon viotte") || n.contains("belfort ville")
    }

    private fun isSncfCommuteTrip(d: TransportDeparture): Boolean {
        val o = d.originStopName.normalizeSearch()
        val dest = d.destinationStopName.normalizeSearch()
        return (o.contains("besancon viotte") || dest.contains("besancon viotte")) &&
            (o.contains("belfort ville") || dest.contains("belfort ville"))
    }

    private fun formatSncfStationName(raw: String): String = when {
        raw.normalizeSearch().contains("besancon viotte") -> "Besançon Viotte"
        raw.normalizeSearch().contains("belfort ville") -> "Belfort-ville"
        else -> raw
    }

    private fun matchesOptymoRoute(label: String, allowed: Set<String>): Boolean {
        if (allowed.isEmpty()) return true
        val n = label.normalizeSearch()
        if (n in allowed) return true
        if (n.split(" ").any { it in allowed }) return true
        return "\\d+".toRegex().findAll(n).any { it.value in allowed }
    }

    private fun String.normalizeSearch(): String =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase()
            .replace("[^a-z0-9]+".toRegex(), " ")
            .trim()

    private data class StopSpec(
        val label: String,
        val aliases: List<String>,
        val keywords: List<String>,
    )
}

private fun currentSecondsOfDay(): Int {
    val c = Calendar.getInstance()
    return c.get(Calendar.HOUR_OF_DAY) * 3600 + c.get(Calendar.MINUTE) * 60 + c.get(Calendar.SECOND)
}
