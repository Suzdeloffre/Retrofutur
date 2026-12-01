package com.example.retrofutur.transport

import com.google.transit.realtime.GtfsRealtime.FeedMessage
import com.google.transit.realtime.GtfsRealtime.TripDescriptor
import com.google.transit.realtime.GtfsRealtime.TripUpdate.StopTimeUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Real-time state of one train (from the SNCF GTFS-RT trip updates). */
data class TripRealtime(
    val canceled: Boolean,
    /** departure (or arrival) delay in seconds, per stop id */
    val delayByStop: Map<String, Int>,
    /** delay propagated from the last stop that has one, when the stop itself has none */
    val defaultDelay: Int?,
) {
    fun departureDelay(stopId: String): Int? = delayByStop[stopId] ?: defaultDelay
}

/**
 * SNCF real-time feed (TER, TGV, Intercités), free, no key, published on transport.data.gouv.fr.
 * Its trip_id values match the static GTFS used for the timetables (~88 % of trips; the others are
 * trips added on the day, which have no timetable here anyway).
 */
object SncfRealtime {

    const val TRIP_UPDATES_URL = "https://proxy.transport.data.gouv.fr/resource/sncf-gtfs-rt-trip-updates"

    suspend fun fetch(url: String = TRIP_UPDATES_URL): Result<Map<String, TripRealtime>> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
            }
            try {
                if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
                connection.inputStream.use(::parse)
            } finally {
                connection.disconnect()
            }
        }
    }

    fun parse(input: InputStream): Map<String, TripRealtime> {
        val feed = FeedMessage.parseFrom(input)
        return feed.entityList.filter { it.hasTripUpdate() }.associate { entity ->
            val update = entity.tripUpdate
            val trip = update.trip
            val canceled = trip.scheduleRelationship == TripDescriptor.ScheduleRelationship.CANCELED
            val delays = HashMap<String, Int>()
            var last: Int? = if (update.hasDelay()) update.delay else null
            update.stopTimeUpdateList.forEach { stu ->
                val delay = when {
                    stu.scheduleRelationship == StopTimeUpdate.ScheduleRelationship.SKIPPED -> null
                    stu.hasDeparture() && stu.departure.hasDelay() -> stu.departure.delay
                    stu.hasArrival() && stu.arrival.hasDelay() -> stu.arrival.delay
                    else -> null
                }
                if (delay != null) {
                    delays[stu.stopId] = delay
                    last = delay
                }
            }
            trip.tripId to TripRealtime(canceled, delays, last)
        }
    }

    /** "SUPPRIMÉ", "+7 min", "à l'heure", or null (no real-time data). */
    fun label(rt: TripRealtime?, stopId: String): String? {
        if (rt == null) return null
        if (rt.canceled) return "SUPPRIMÉ"
        val delay = rt.departureDelay(stopId) ?: return "à l'heure"
        val minutes = delay / 60
        return if (minutes >= 1) "+$minutes min" else "à l'heure"
    }
}
