package com.example.retrofutur.transport

import java.io.File
import java.time.LocalDate

/**
 * Small text cache of the day's results (a few KB), so the big GTFS archives (up to 90 MB of
 * timetables) are parsed at most once a day instead of at every launch.
 * Plain tab-separated text: no JSON library needed, easy to test on the JVM.
 */
object DepartureCache {

    private const val SEP = '\t'

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    // ── Stops catalog (all stops of a network, for the stop picker) ──

    fun writeStops(file: File, stops: List<GtfsStop>) {
        file.parentFile?.mkdirs()
        file.writeText(stops.joinToString("\n") { listOf(it.id, it.name, it.platformCode.orEmpty(), it.locationType).joinToString(SEP.toString(), transform = ::clean) })
    }

    fun readStops(file: File): List<GtfsStop>? = runCatching {
        if (!file.exists()) return null
        file.readLines().filter { it.isNotBlank() }.map { line ->
            val c = line.split(SEP)
            GtfsStop(c[0], c[1], c.getOrNull(2)?.ifEmpty { null }, c.getOrNull(3).orEmpty())
        }
    }.getOrNull()

    // ── Feed of the day (followed stops only) ──

    fun writeFeed(file: File, feed: TransportFeedData) {
        file.parentFile?.mkdirs()
        val lines = buildList {
            add("date$SEP${feed.serviceDate}")
            feed.stops.forEach { add("stop$SEP" + listOf(it.id, it.name, it.platformCode.orEmpty(), it.locationType).joinToString(SEP.toString(), transform = ::clean)) }
            feed.departuresByStopId.values.flatten().forEach { d ->
                add("dep$SEP" + listOf(
                    d.stopId, d.stopName, d.routeLabel, d.headsign, d.arrivalTime, d.departureTime, d.sortKey.toString(),
                    d.platformLabel.orEmpty(), d.directionId.orEmpty(), d.originStopName, d.originDepartureTime,
                    d.destinationStopName, d.destinationArrivalTime, d.trainNumber, d.tripId, d.stopSequence.toString()
                ).joinToString(SEP.toString(), transform = ::clean))
            }
        }
        file.writeText(lines.joinToString("\n"))
    }

    fun readFeed(file: File): TransportFeedData? = runCatching {
        if (!file.exists()) return null
        var date: LocalDate? = null
        val stops = ArrayList<GtfsStop>()
        val deps = HashMap<String, MutableList<TransportDeparture>>()
        file.readLines().forEach { line ->
            val c = line.split(SEP)
            when (c[0]) {
                "date" -> date = LocalDate.parse(c[1])
                "stop" -> stops += GtfsStop(c[1], c[2], c[3].ifEmpty { null }, c[4])
                "dep" -> deps.getOrPut(c[1]) { ArrayList() } += TransportDeparture(
                    stopId = c[1], stopName = c[2], routeLabel = c[3], headsign = c[4], arrivalTime = c[5],
                    departureTime = c[6], sortKey = c[7].toInt(), platformLabel = c[8].ifEmpty { null },
                    directionId = c[9].ifEmpty { null }, originStopName = c[10], originDepartureTime = c[11],
                    destinationStopName = c[12], destinationArrivalTime = c[13], trainNumber = c[14],
                    tripId = c[15], stopSequence = c[16].toInt()
                )
            }
        }
        TransportFeedData(stops, deps.mapValues { (_, l) -> l.sortedBy { it.sortKey } }, date ?: return null)
    }.getOrNull()

    /** File name of the day's feed for a given network and set of followed stops. */
    fun feedFileName(network: String, date: LocalDate, stopIds: Collection<String>): String =
        "feed_${network}_${date}_${stopIds.sorted().joinToString(",").hashCode().toUInt()}.tsv"
}
