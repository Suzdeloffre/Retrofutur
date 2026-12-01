package com.example.retrofutur.transport

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Reads GTFS timetables (SNCF, Optymo).
 *
 * - The archive is downloaded to the cache (once a day; the old copy is kept when offline),
 *   then read with random access: files are processed in the order needed
 *   (stops → calendar → trips → stop_times), whatever their order in the archive.
 *   (The SNCF archive has stop_times.txt BEFORE trips.txt: reading it as a stream lost every train.)
 * - Only today's trips and the stops we display are kept in memory (+ origin / terminus of each trip):
 *   the SNCF stop_times.txt is ~90 MB.
 */
object TransportGtfsRepository {

    private val GTFS_DATE = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT)

    // ── Download / cache ──────────────────────────────────────────────

    /**
     * Returns the local copy of [url] (cacheDir/gtfs/[name].zip), downloaded at most once a day.
     * If the download fails but an old copy exists, the old copy is used (offline mode).
     */
    suspend fun cachedArchive(cacheDir: File, url: String, name: String): File = withContext(Dispatchers.IO) {
        val dir = File(cacheDir, "gtfs").apply { mkdirs() }
        val file = File(dir, "$name.zip")
        val fresh = file.exists() &&
            Instant.ofEpochMilli(file.lastModified()).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
        if (fresh) return@withContext file

        val tmp = File(dir, "$name.zip.part")
        try {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            try {
                if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
                connection.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            } finally {
                connection.disconnect()
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            file
        } catch (e: Exception) {
            tmp.delete()
            if (file.exists()) file else throw IllegalStateException("téléchargement impossible (${e.message})", e)
        }
    }

    // ── Parsing ───────────────────────────────────────────────────────

    /**
     * @param keepStop stops whose departures are kept (e.g. the stations / bus stops displayed)
     * @param date service day (trips not running that day are ignored)
     */
    suspend fun loadFeed(
        archive: File,
        keepStop: (GtfsStop) -> Boolean,
        date: LocalDate = LocalDate.now()
    ): TransportFeedData = withContext(Dispatchers.IO) { parse(archive, keepStop, date) }

    /** Blocking version (used by the unit tests). */
    fun parse(archive: File, keepStop: (GtfsStop) -> Boolean, date: LocalDate): TransportFeedData =
        ZipFile(archive).use { zip ->
            val stops = HashMap<String, GtfsStop>()
            zip.csv("stops.txt") { r ->
                val id = r["stop_id"]
                val name = r["stop_name"]
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    stops[id] = GtfsStop(id, name, r["platform_code"].ifEmpty { null }, r["location_type"])
                }
            }

            val routes = HashMap<String, GtfsRoute>()
            zip.csv("routes.txt") { r ->
                val id = r["route_id"]
                if (id.isNotEmpty()) {
                    routes[id] = GtfsRoute(
                        id, r["route_short_name"].ifEmpty { null }, r["route_long_name"].ifEmpty { null },
                        r["route_type"].ifEmpty { null }
                    )
                }
            }

            val activeServices = activeServiceIds(zip, date)

            val trips = HashMap<String, GtfsTrip>()
            zip.csv("trips.txt") { r ->
                val id = r["trip_id"]
                val serviceId = r["service_id"]
                if (id.isNotEmpty() && serviceId in activeServices) {
                    trips[id] = GtfsTrip(
                        id, r["route_id"], serviceId, r["trip_headsign"].ifEmpty { null },
                        r["direction_id"].ifEmpty { null }
                    )
                }
            }

            // Per active trip: first / last stop + the stops we keep
            val keptStopIds = stops.values.filter(keepStop).mapTo(HashSet()) { it.id }
            val first = HashMap<String, StopTimeRecord>()
            val last = HashMap<String, StopTimeRecord>()
            val kept = HashMap<String, MutableList<StopTimeRecord>>()

            zip.csv("stop_times.txt") { r ->
                val tripId = r["trip_id"]
                if (tripId !in trips) return@csv
                val arrival = r["arrival_time"]
                val departure = r["departure_time"].ifEmpty { arrival }
                if (arrival.isEmpty() && departure.isEmpty()) return@csv
                val record = StopTimeRecord(
                    r["stop_id"], r["stop_sequence"].toIntOrNull() ?: 0,
                    arrival.ifEmpty { departure }, departure, r["stop_headsign"].ifEmpty { null }
                )
                if (first[tripId].let { it == null || record.sequence < it.sequence }) first[tripId] = record
                if (last[tripId].let { it == null || record.sequence > it.sequence }) last[tripId] = record
                if (record.stopId in keptStopIds) kept.getOrPut(tripId) { ArrayList(2) }.add(record)
            }

            val departuresByStopId = HashMap<String, MutableList<TransportDeparture>>()
            kept.forEach { (tripId, records) ->
                val trip = trips.getValue(tripId)
                val route = routes[trip.routeId]
                val origin = first.getValue(tripId)
                val terminus = last.getValue(tripId)
                records.forEach { rec ->
                    val stop = stops[rec.stopId] ?: return@forEach
                    departuresByStopId.getOrPut(rec.stopId) { ArrayList() }.add(
                        TransportDeparture(
                            stopId = rec.stopId,
                            stopName = stop.name,
                            routeLabel = route?.displayLabel ?: trip.routeId.ifBlank { "Ligne" },
                            headsign = rec.headsign ?: trip.headsign ?: stops[terminus.stopId]?.name ?: stop.name,
                            arrivalTime = rec.arrival,
                            departureTime = rec.departure,
                            sortKey = timeToSeconds(rec.departure),
                            platformLabel = stop.platformCode?.let { "Quai $it" },
                            directionId = trip.directionId,
                            originStopName = stops[origin.stopId]?.name.orEmpty(),
                            originDepartureTime = origin.departure,
                            destinationStopName = stops[terminus.stopId]?.name.orEmpty(),
                            destinationArrivalTime = terminus.arrival,
                            trainNumber = route?.shortName ?: trip.id,
                            tripId = tripId,
                            stopSequence = rec.sequence,
                        )
                    )
                }
            }

            TransportFeedData(
                stops = stops.values.filter { it.id in keptStopIds }.sortedBy { it.name },
                departuresByStopId = departuresByStopId.mapValues { (_, list) -> list.sortedBy { it.sortKey } },
                serviceDate = date,
            )
        }

    /** All the stops of an archive (fast: only stops.txt is read). */
    fun readStops(archive: File): List<GtfsStop> = ZipFile(archive).use { zip ->
        val stops = ArrayList<GtfsStop>()
        zip.csv("stops.txt") { r ->
            val id = r["stop_id"]
            val name = r["stop_name"]
            // location_type 1 = station (parent), the departures are on its child stops
            if (id.isNotEmpty() && name.isNotEmpty() && r["location_type"] != "1") {
                stops += GtfsStop(id, name, r["platform_code"].ifEmpty { null }, r["location_type"])
            }
        }
        stops.sortedBy { it.name }
    }

    /** Services running on [date]: calendar.txt (weekdays + range) then calendar_dates.txt exceptions. */
    private fun activeServiceIds(zip: ZipFile, date: LocalDate): Set<String> {
        val day = date.format(GTFS_DATE)
        val weekdayColumn = date.dayOfWeek.name.lowercase(Locale.ROOT) // "monday"…
        val active = HashSet<String>()
        zip.csv("calendar.txt") { r ->
            val start = r["start_date"]
            val end = r["end_date"]
            if (r[weekdayColumn] == "1" && (start.isEmpty() || start <= day) && (end.isEmpty() || end >= day)) {
                active += r["service_id"]
            }
        }
        zip.csv("calendar_dates.txt") { r ->
            if (r["date"] == day) when (r["exception_type"]) {
                "1" -> active += r["service_id"]
                "2" -> active -= r["service_id"]
            }
        }
        return active
    }

    // ── Queries ───────────────────────────────────────────────────────

    fun departuresForStopWindow(
        feedData: TransportFeedData,
        stopId: String,
        fromSeconds: Int,
        toSeconds: Int,
        allowedRoutes: Set<String>,
        limit: Int = 10,
    ): List<TransportDeparture> = feedData.departuresByStopId[stopId].orEmpty().asSequence()
        .filter { it.sortKey in fromSeconds..toSeconds && (allowedRoutes.isEmpty() || it.routeLabel in allowedRoutes) }
        .take(limit)
        .toList()

    fun findStopByAliases(feedData: TransportFeedData, aliases: List<String>): GtfsStop? {
        val normalizedAliases = aliases.map { it.normalizeSearch() }.filter { it.isNotBlank() }
        if (normalizedAliases.isEmpty()) return null
        return feedData.stops.firstOrNull { stop -> stop.name.normalizeSearch() in normalizedAliases }
            ?: feedData.stops.firstOrNull { stop ->
                val n = stop.name.normalizeSearch()
                normalizedAliases.any { alias -> n.contains(alias) || alias.contains(n) }
            }
    }

    fun findStopsByKeyword(feedData: TransportFeedData, keyword: String): List<GtfsStop> {
        val normalized = keyword.normalizeSearch()
        if (normalized.isBlank()) return emptyList()
        return feedData.stops.filter { it.name.normalizeSearch().contains(normalized) }.sortedBy { it.name }
    }

    // ── CSV ───────────────────────────────────────────────────────────

    /** One CSV row; columns looked up by name, missing column = "". */
    class Row(private val index: Map<String, Int>) {
        internal var values: List<String> = emptyList()
        operator fun get(column: String): String = index[column]?.let { values.getOrNull(it)?.trim() }.orEmpty()
    }

    /** Streams the rows of [entryName] (absent file = no rows). */
    private fun ZipFile.csv(entryName: String, onRow: (Row) -> Unit) {
        val entry = getEntry(entryName) ?: return
        getInputStream(entry).bufferedReader(Charsets.UTF_8).use { reader ->
            val header = reader.readLine()?.removePrefix("﻿") ?: return
            val index = parseCsvLine(header).withIndex().associate { (i, name) -> name.trim() to i }
            val row = Row(index)
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) continue
                row.values = parseCsvLine(line)
                onRow(row)
            }
        }
    }

    fun parseCsvLine(line: String): List<String> {
        if ('"' !in line) return line.split(',')
        val values = ArrayList<String>()
        val builder = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    builder.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    values.add(builder.toString())
                    builder.setLength(0)
                }
                else -> builder.append(c)
            }
            i++
        }
        values.add(builder.toString())
        return values
    }

    /** "08:15:00" → seconds; "25:10:00" (after midnight) is kept as is. */
    fun timeToSeconds(raw: String): Int {
        val parts = raw.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return Int.MAX_VALUE
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return Int.MAX_VALUE
        val s = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return h * 3600 + m * 60 + s
    }

    fun String.normalizeSearch(): String =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase(Locale.ROOT)
            .replace("[^a-z0-9]+".toRegex(), " ")
            .trim()
}

data class TransportFeedData(
    /** Only the kept stops */
    val stops: List<GtfsStop>,
    val departuresByStopId: Map<String, List<TransportDeparture>>,
    val serviceDate: LocalDate,
)

data class GtfsStop(
    val id: String,
    val name: String,
    val platformCode: String?,
    val locationType: String,
)

data class GtfsRoute(
    val id: String,
    val shortName: String?,
    val longName: String?,
    val routeType: String?,
) {
    val displayLabel: String
        get() = shortName?.takeIf { it.isNotBlank() } ?: longName?.takeIf { it.isNotBlank() } ?: id
}

data class GtfsTrip(
    val id: String,
    val routeId: String,
    val serviceId: String,
    val headsign: String?,
    val directionId: String?,
)

data class TransportDeparture(
    val stopId: String,
    val stopName: String,
    val routeLabel: String,
    val headsign: String,
    val arrivalTime: String,
    val departureTime: String,
    val sortKey: Int,
    val platformLabel: String?,
    val directionId: String?,
    val originStopName: String,
    val originDepartureTime: String,
    val destinationStopName: String,
    val destinationArrivalTime: String,
    val trainNumber: String,
    val tripId: String = "",
    val stopSequence: Int = 0,
)

private data class StopTimeRecord(
    val stopId: String,
    val sequence: Int,
    val arrival: String,
    val departure: String,
    val headsign: String?,
)
