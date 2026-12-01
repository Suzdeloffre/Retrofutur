package com.example.retrofutur.transport

import com.google.transit.realtime.GtfsRealtime.FeedEntity
import com.google.transit.realtime.GtfsRealtime.FeedHeader
import com.google.transit.realtime.GtfsRealtime.FeedMessage
import com.google.transit.realtime.GtfsRealtime.TripDescriptor
import com.google.transit.realtime.GtfsRealtime.TripUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class TransportExtrasTest {

    @Test
    fun countdownLabels() {
        val now = 10 * 3600
        assertEquals("maintenant", Countdown.label(now, now + 20))
        assertEquals("dans 12 min", Countdown.label(now, now + 12 * 60))
        assertEquals("dans 1 h", Countdown.label(now, now + 3600))
        assertEquals("dans 1 h 05", Countdown.label(now, now + 3900))
    }

    @Test
    fun cacheRoundTrip() {
        val dep = TransportDeparture(
            "S1", "Gare", "2", "Justice", "08:00:00", "08:01:00", 28860, "Quai 1", "0",
            "Valdoie", "07:40:00", "Justice", "08:20:00", "2", "TRIP\t1", 4
        )
        val feed = TransportFeedData(listOf(GtfsStop("S1", "Gare", null, "")), mapOf("S1" to listOf(dep)), LocalDate.of(2026, 12, 1))
        val file = File.createTempFile("feed", ".tsv").apply { deleteOnExit() }
        DepartureCache.writeFeed(file, feed)
        val back = DepartureCache.readFeed(file)!!
        assertEquals(feed.serviceDate, back.serviceDate)
        assertEquals(feed.stops, back.stops)
        assertEquals(dep.copy(tripId = "TRIP 1"), back.departuresByStopId.getValue("S1").single()) // tabs are cleaned
        assertNull(DepartureCache.readFeed(File("/nonexistent/x.tsv")))
    }

    @Test
    fun sncfRealtimeDelaysAndCancellations() {
        fun update(tripId: String, canceled: Boolean, stopDelays: List<Pair<String, Int>>) = FeedEntity.newBuilder()
            .setId(tripId)
            .setTripUpdate(TripUpdate.newBuilder()
                .setTrip(TripDescriptor.newBuilder().setTripId(tripId).setScheduleRelationship(
                    if (canceled) TripDescriptor.ScheduleRelationship.CANCELED else TripDescriptor.ScheduleRelationship.SCHEDULED))
                .apply {
                    stopDelays.forEach { (stop, delay) ->
                        addStopTimeUpdate(TripUpdate.StopTimeUpdate.newBuilder().setStopId(stop)
                            .setDeparture(TripUpdate.StopTimeEvent.newBuilder().setDelay(delay)))
                    }
                })
            .build()
        val bytes = FeedMessage.newBuilder()
            .setHeader(FeedHeader.newBuilder().setGtfsRealtimeVersion("2.0"))
            .addEntity(update("LATE", false, listOf("BES" to 420)))
            .addEntity(update("ONTIME", false, listOf("BES" to 0)))
            .addEntity(update("GONE", true, emptyList()))
            .build().toByteArray()

        val rt = SncfRealtime.parse(bytes.inputStream())
        assertEquals("+7 min", SncfRealtime.label(rt["LATE"], "BES"))
        assertEquals("+7 min", SncfRealtime.label(rt["LATE"], "BEL")) // delay propagated to later stops
        assertEquals("à l'heure", SncfRealtime.label(rt["ONTIME"], "BES"))
        assertEquals("SUPPRIMÉ", SncfRealtime.label(rt["GONE"], "BES"))
        assertNull(SncfRealtime.label(rt["UNKNOWN"], "BES"))
        assertTrue(rt.getValue("GONE").canceled)
    }
}
