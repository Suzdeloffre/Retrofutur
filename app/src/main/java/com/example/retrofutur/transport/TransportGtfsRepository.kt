package com.example.retrofutur.transport

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedInputStream
import java.io.InputStreamReader
import java.net.URL
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.LinkedHashMap
import java.util.Locale
import java.util.zip.ZipInputStream

object TransportGtfsRepository {
    suspend fun loadFeed(feedUrl: String): TransportFeedData = withContext(Dispatchers.IO) {
        val stops = LinkedHashMap<String, GtfsStop>()
        val routes = LinkedHashMap<String, GtfsRoute>()
        val trips = LinkedHashMap<String, GtfsTrip>()
        val serviceCalendar = LinkedHashMap<String, ServiceCalendar>()
        val serviceExceptions = LinkedHashMap<String, MutableList<ServiceException>>()
        val departuresByStopId = LinkedHashMap<String, MutableList<TransportDeparture>>()

        URL(feedUrl).openStream().buffered().use { input ->
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }

                    when (entry.name.lowercase(Locale.US)) {
                        "stops.txt" -> parseStops(zip, stops)
                        "routes.txt" -> parseRoutes(zip, routes)
                        "trips.txt" -> parseTrips(zip, trips)
                        "calendar.txt" -> parseCalendar(zip, serviceCalendar)
                        "calendar_dates.txt" -> parseCalendarDates(zip, serviceExceptions)
                        "stop_times.txt" -> parseStopTimes(zip, stops, routes, trips, serviceCalendar, serviceExceptions, departuresByStopId)
                    }

                    zip.closeEntry()
                }
            }
        }

        val departures = departuresByStopId.mapValues { (_, items) ->
            items.sortedBy { it.sortKey }
        }

        TransportFeedData(
            stops = stops.values.sortedBy { it.name },
            departuresByStopId = departures,
        )
    }

    fun findStops(feedData: TransportFeedData, query: String, limit: Int = 6): List<GtfsStop> {
        val normalizedQuery = query.normalizeSearch()
        if (normalizedQuery.isBlank()) {
            return feedData.stops.take(limit)
        }

        return feedData.stops
            .asSequence()
            .filter { it.name.normalizeSearch().contains(normalizedQuery) || it.id.normalizeSearch().contains(normalizedQuery) }
            .take(limit)
            .toList()
    }

    fun departuresForStop(feedData: TransportFeedData, stopId: String, limit: Int = 6): List<TransportDeparture> {
        return feedData.departuresByStopId[stopId].orEmpty().take(limit)
    }

    fun departuresForStopAfter(feedData: TransportFeedData, stopId: String, afterSeconds: Int, limit: Int = 6): List<TransportDeparture> {
        return feedData.departuresByStopId[stopId]
            .orEmpty()
            .asSequence()
            .filter { departureTimeToSeconds(it.departureTime) >= afterSeconds }
            .sortedBy { departureTimeToSeconds(it.departureTime) }
            .take(limit)
            .toList()
    }

    fun departuresForStopWindow(
        feedData: TransportFeedData,
        stopId: String,
        fromSeconds: Int,
        toSeconds: Int,
        allowedRoutes: Set<String>,
        limit: Int = 10,
    ): List<TransportDeparture> {
        return feedData.departuresByStopId[stopId]
            .orEmpty()
            .asSequence()
            .filter {
                val seconds = departureTimeToSeconds(it.departureTime)
                seconds in fromSeconds..toSeconds && (allowedRoutes.isEmpty() || it.routeLabel in allowedRoutes)
            }
            .sortedBy { departureTimeToSeconds(it.departureTime) }
            .take(limit)
            .toList()
    }

    fun findStopByAliases(feedData: TransportFeedData, aliases: List<String>): GtfsStop? {
        val normalizedAliases = aliases.map { it.normalizeSearch() }.filter { it.isNotBlank() }
        if (normalizedAliases.isEmpty()) return null

        return feedData.stops.firstOrNull { stop ->
            val normalizedName = stop.name.normalizeSearch()
            normalizedAliases.any { alias -> normalizedName == alias }
        } ?: feedData.stops.firstOrNull { stop ->
            val normalizedName = stop.name.normalizeSearch()
            normalizedAliases.any { alias -> normalizedName.contains(alias) || alias.contains(normalizedName) }
        }
    }

    fun findStopsByKeyword(feedData: TransportFeedData, keyword: String): List<GtfsStop> {
        val normalized = keyword.normalizeSearch()
        if (normalized.isBlank()) return emptyList()
        return feedData.stops.filter { stop ->
            stop.name.normalizeSearch().contains(normalized)
        }.sortedBy { it.name }
    }

    fun activeServiceIds(feedData: TransportFeedData): Set<String> = feedData.activeServiceIds

    private fun parseStops(zip: ZipInputStream, stops: MutableMap<String, GtfsStop>) {
        parseCsvEntry(zip) { row ->
            val id = row["stop_id"].orEmpty().trim()
            val name = row["stop_name"].orEmpty().trim()
            if (id.isNotEmpty() && name.isNotEmpty()) {
                stops[id] = GtfsStop(
                    id = id,
                    name = name,
                    platformCode = row["platform_code"]?.trim().takeUnless { it.isNullOrEmpty() },
                    locationType = row["location_type"]?.trim().orEmpty(),
                )
            }
        }
    }

    private fun parseRoutes(zip: ZipInputStream, routes: MutableMap<String, GtfsRoute>) {
        parseCsvEntry(zip) { row ->
            val id = row["route_id"].orEmpty().trim()
            if (id.isNotEmpty()) {
                routes[id] = GtfsRoute(
                    id = id,
                    shortName = row["route_short_name"]?.trim().takeUnless { it.isNullOrEmpty() },
                    longName = row["route_long_name"]?.trim().takeUnless { it.isNullOrEmpty() },
                    routeType = row["route_type"]?.trim().takeUnless { it.isNullOrEmpty() },
                )
            }
        }
    }

    private fun parseTrips(zip: ZipInputStream, trips: MutableMap<String, GtfsTrip>) {
        parseCsvEntry(zip) { row ->
            val id = row["trip_id"].orEmpty().trim()
            if (id.isNotEmpty()) {
                trips[id] = GtfsTrip(
                    id = id,
                    routeId = row["route_id"].orEmpty().trim(),
                    serviceId = row["service_id"].orEmpty().trim(),
                    headsign = row["trip_headsign"]?.trim().takeUnless { it.isNullOrEmpty() },
                    directionId = row["direction_id"]?.trim().takeUnless { it.isNullOrEmpty() },
                )
            }
        }
    }

    private fun parseCalendar(zip: ZipInputStream, calendars: MutableMap<String, ServiceCalendar>) {
        parseCsvEntry(zip) { row ->
            val serviceId = row["service_id"].orEmpty().trim()
            if (serviceId.isNotEmpty()) {
                calendars[serviceId] = ServiceCalendar(
                    serviceId = serviceId,
                    monday = row["monday"] == "1",
                    tuesday = row["tuesday"] == "1",
                    wednesday = row["wednesday"] == "1",
                    thursday = row["thursday"] == "1",
                    friday = row["friday"] == "1",
                    saturday = row["saturday"] == "1",
                    sunday = row["sunday"] == "1",
                    startDate = row["start_date"]?.trim().takeUnless { it.isNullOrEmpty() },
                    endDate = row["end_date"]?.trim().takeUnless { it.isNullOrEmpty() },
                )
            }
        }
    }

    private fun parseCalendarDates(zip: ZipInputStream, exceptions: MutableMap<String, MutableList<ServiceException>>) {
        parseCsvEntry(zip) { row ->
            val serviceId = row["service_id"].orEmpty().trim()
            val date = row["date"].orEmpty().trim()
            val exceptionType = row["exception_type"].orEmpty().trim()
            if (serviceId.isNotEmpty() && date.isNotEmpty() && exceptionType.isNotEmpty()) {
                exceptions.getOrPut(serviceId) { mutableListOf() }.add(
                    ServiceException(date = date, exceptionType = exceptionType)
                )
            }
        }
    }

    private fun parseStopTimes(
        zip: ZipInputStream,
        stops: Map<String, GtfsStop>,
        routes: Map<String, GtfsRoute>,
        trips: Map<String, GtfsTrip>,
        calendars: Map<String, ServiceCalendar>,
        exceptions: Map<String, MutableList<ServiceException>>,
        departuresByStopId: MutableMap<String, MutableList<TransportDeparture>>,
    ) {
        val today = Calendar.getInstance()
        val activeServices = computeActiveServiceIds(today, calendars, exceptions)
        val shouldFilterByServiceId = activeServices.isNotEmpty()
        val stopTimeRecordsByTripId = LinkedHashMap<String, MutableList<StopTimeRecord>>()

        parseCsvEntry(zip) { row ->
            val tripId = row["trip_id"].orEmpty().trim()
            val trip = trips[tripId] ?: return@parseCsvEntry
            if (shouldFilterByServiceId && trip.serviceId !in activeServices) return@parseCsvEntry

            val stopId = row["stop_id"].orEmpty().trim()
            val stop = stops[stopId] ?: return@parseCsvEntry
            val arrivalTime = row["arrival_time"].orEmpty().trim()
            val departureTime = row["departure_time"].orEmpty().trim().ifBlank { arrivalTime }
            if (arrivalTime.isBlank() && departureTime.isBlank()) return@parseCsvEntry

            stopTimeRecordsByTripId.getOrPut(tripId) { mutableListOf() }.add(
                StopTimeRecord(
                    tripId = tripId,
                    stopId = stopId,
                    stopName = stop.name,
                    stopSequence = row["stop_sequence"]?.trim()?.toIntOrNull(),
                    arrivalTime = arrivalTime,
                    departureTime = departureTime,
                    headsign = row["stop_headsign"]?.trim().takeUnless { it.isNullOrEmpty() }
                        ?: trip.headsign
                        ?: stop.name,
                    routeLabel = routes[trip.routeId]?.displayLabel ?: trip.routeId.ifBlank { "Route" },
                    trainNumber = routes[trip.routeId]?.shortName?.takeIf { it.isNotBlank() }
                        ?: trip.id.ifBlank { routes[trip.routeId]?.displayLabel ?: "Train" },
                    platformLabel = stop.platformCode?.let { "Quai $it" },
                    directionId = trip.directionId,
                )
            )
        }

        stopTimeRecordsByTripId.values.forEach { records ->
            val orderedRecords = records.sortedWith(compareBy<StopTimeRecord> { it.stopSequence ?: Int.MAX_VALUE }
                .thenBy { timeToSortKey(it.departureTime) }
                .thenBy { timeToSortKey(it.arrivalTime) })
            if (orderedRecords.isEmpty()) return@forEach

            val origin = orderedRecords.first()
            val destination = orderedRecords.last()

            orderedRecords.forEach { record ->
                val departure = TransportDeparture(
                    stopId = record.stopId,
                    stopName = record.stopName,
                    routeLabel = record.routeLabel,
                    headsign = record.headsign,
                    arrivalTime = record.arrivalTime.ifBlank { record.departureTime },
                    departureTime = record.departureTime,
                    sortKey = timeToSortKey(record.departureTime),
                    platformLabel = record.platformLabel,
                    directionId = record.directionId,
                    originStopName = origin.stopName,
                    originDepartureTime = origin.departureTime.ifBlank { origin.arrivalTime },
                    destinationStopName = destination.stopName,
                    destinationArrivalTime = destination.arrivalTime.ifBlank { destination.departureTime },
                    trainNumber = record.trainNumber,
                )

                departuresByStopId.getOrPut(record.stopId) { mutableListOf() }.add(departure)
            }
        }
    }

    private fun computeActiveServiceIds(
        calendar: Calendar,
        calendars: Map<String, ServiceCalendar>,
        exceptions: Map<String, MutableList<ServiceException>>,
    ): Set<String> {
        val dateLabel = SimpleDateFormat("yyyyMMdd", Locale.US).format(calendar.time)
        val dayOfWeek = when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "monday"
            Calendar.TUESDAY -> "tuesday"
            Calendar.WEDNESDAY -> "wednesday"
            Calendar.THURSDAY -> "thursday"
            Calendar.FRIDAY -> "friday"
            Calendar.SATURDAY -> "saturday"
            else -> "sunday"
        }

        val active = calendars.values.filter { serviceCalendar ->
            val withinRange = (serviceCalendar.startDate == null || serviceCalendar.startDate <= dateLabel) &&
                (serviceCalendar.endDate == null || serviceCalendar.endDate >= dateLabel)
            val runsToday = when (dayOfWeek) {
                "monday" -> serviceCalendar.monday
                "tuesday" -> serviceCalendar.tuesday
                "wednesday" -> serviceCalendar.wednesday
                "thursday" -> serviceCalendar.thursday
                "friday" -> serviceCalendar.friday
                "saturday" -> serviceCalendar.saturday
                else -> serviceCalendar.sunday
            }
            withinRange && runsToday
        }.map { it.serviceId }.toMutableSet()

        exceptions.forEach { (serviceId, rows) ->
            rows.forEach { exception ->
                if (exception.date == dateLabel) {
                    when (exception.exceptionType) {
                        "1" -> active.add(serviceId)
                        "2" -> active.remove(serviceId)
                    }
                }
            }
        }

        return active
    }

    private fun parseCsvEntry(zip: ZipInputStream, onRow: (Map<String, String>) -> Unit) {
        val reader = BufferedReader(InputStreamReader(zip, Charsets.UTF_8))
        val headerLine = reader.readLine()?.removePrefix("\uFEFF")?.trim().orEmpty()
        if (headerLine.isBlank()) return

        val headers = parseCsvLine(headerLine)
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isBlank()) continue
            val values = parseCsvLine(line)
            val row = LinkedHashMap<String, String>(headers.size)
            headers.forEachIndexed { index, header ->
                row[header] = values.getOrNull(index).orEmpty()
            }
            onRow(row)
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val values = ArrayList<String>()
        val builder = StringBuilder()
        var inQuotes = false
        var index = 0

        while (index < line.length) {
            val character = line[index]
            when {
                character == '"' && inQuotes && index + 1 < line.length && line[index + 1] == '"' -> {
                    builder.append('"')
                    index++
                }
                character == '"' -> inQuotes = !inQuotes
                character == ',' && !inQuotes -> {
                    values.add(builder.toString())
                    builder.setLength(0)
                }
                else -> builder.append(character)
            }
            index++
        }

        values.add(builder.toString())
        return values
    }

    private fun timeToSortKey(rawTime: String): Int {
        val parts = rawTime.split(":")
        if (parts.size < 2) return Int.MAX_VALUE

        val hours = parts.getOrNull(0)?.toIntOrNull() ?: return Int.MAX_VALUE
        val minutes = parts.getOrNull(1)?.toIntOrNull() ?: return Int.MAX_VALUE
        val seconds = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return hours * 3600 + minutes * 60 + seconds
    }

    private fun departureTimeToSeconds(rawTime: String): Int = timeToSortKey(rawTime)

    private fun String.normalizeSearch(): String {
        val cleaned = Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase(Locale.getDefault())
        return cleaned.replace("[^a-z0-9]+".toRegex(), " ").trim()
    }
}

data class TransportFeedData(
    val stops: List<GtfsStop>,
    val departuresByStopId: Map<String, List<TransportDeparture>>,
) {
    val activeServiceIds: Set<String> = emptySet()
}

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
        get() = shortName?.takeIf { it.isNotBlank() }
            ?: longName?.takeIf { it.isNotBlank() }
            ?: id
}

data class GtfsTrip(
    val id: String,
    val routeId: String,
    val serviceId: String,
    val headsign: String?,
    val directionId: String?,
)

data class ServiceCalendar(
    val serviceId: String,
    val monday: Boolean,
    val tuesday: Boolean,
    val wednesday: Boolean,
    val thursday: Boolean,
    val friday: Boolean,
    val saturday: Boolean,
    val sunday: Boolean,
    val startDate: String?,
    val endDate: String?,
)

data class ServiceException(
    val date: String,
    val exceptionType: String,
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
)

private data class StopTimeRecord(
    val tripId: String,
    val stopId: String,
    val stopName: String,
    val stopSequence: Int?,
    val arrivalTime: String,
    val departureTime: String,
    val headsign: String,
    val routeLabel: String,
    val trainNumber: String,
    val platformLabel: String?,
    val directionId: String?,
)