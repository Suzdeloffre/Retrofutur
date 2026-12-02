package com.example.retrofutur.transport

import com.example.retrofutur.transport.TransportGtfsRepository.normalizeSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Pure transport logic: GTFS times, stop search, departure window, realtime labels. */
class TransportLogicTest {

    private fun dep(stop: String, sortKey: Int, route: String = "1") = TransportDeparture(
        stop, "Gare", route, route, "00:00:00", "00:00:00", sortKey, "", "0",
        "X", "", "Y", "", "", "T$sortKey", 1
    )

    private val feed = TransportFeedData(
        listOf(
            GtfsStop("S1", "Gare", null, ""),
            GtfsStop("S2", "Faubourg de Lyon", null, ""),
            GtfsStop("S3", "Mairie Valdoie", null, ""),
        ),
        mapOf("S1" to listOf(dep("S1", 100), dep("S1", 500, "2"), dep("S1", 900), dep("S1", 5000))),
        LocalDate.of(2026, 12, 1),
    )

    @Test
    fun timeToSecondsHandlesAfterMidnightAndGarbage() {
        assertEquals(8 * 3600 + 15 * 60, TransportGtfsRepository.timeToSeconds("08:15:00"))
        assertEquals(25 * 3600 + 600, TransportGtfsRepository.timeToSeconds("25:10:00"))
        assertEquals(Int.MAX_VALUE, TransportGtfsRepository.timeToSeconds("abc"))
    }

    @Test
    fun normalizeSearchRemovesAccentsAndPunctuation() {
        assertEquals("besancon viotte", "Besançon-Viotte".normalizeSearch())
    }

    @Test
    fun stopSearchIsAccentAndCaseInsensitive() {
        assertEquals("S2", TransportGtfsRepository.findStopsByKeyword(feed, "LYON").single().id)
        assertTrue(TransportGtfsRepository.findStopsByKeyword(feed, "  ").isEmpty())
        assertEquals("S3", TransportGtfsRepository.findStopByAliases(feed, listOf("mairie valdoie"))?.id)
        assertNull(TransportGtfsRepository.findStopByAliases(feed, emptyList()))
    }

    @Test
    fun departureWindowFiltersByTimeRouteAndLimit() {
        val r = TransportGtfsRepository
        assertEquals(listOf(100, 500, 900), r.departuresForStopWindow(feed, "S1", 0, 3600, emptySet()).map { it.sortKey })
        assertEquals(listOf(500), r.departuresForStopWindow(feed, "S1", 0, 3600, setOf("2")).map { it.sortKey })
        assertEquals(2, r.departuresForStopWindow(feed, "S1", 0, 3600, emptySet(), limit = 2).size)
        assertTrue(r.departuresForStopWindow(feed, "nope", 0, 3600, emptySet()).isEmpty())
    }

    @Test
    fun csvLineParsing() {
        assertEquals(listOf("a", "b,c", "d"), TransportGtfsRepository.parseCsvLine("a,\"b,c\",d"))
    }

    @Test
    fun realtimeLabels() {
        assertNull(SncfRealtime.label(null, "S"))
        assertEquals("SUPPRIMÉ", SncfRealtime.label(TripRealtime(true, emptyMap(), null), "S"))
        assertEquals("+7 min", SncfRealtime.label(TripRealtime(false, mapOf("S" to 420), 420), "S"))
        assertEquals("à l'heure", SncfRealtime.label(TripRealtime(false, mapOf("S" to 30), 30), "S"))
        assertEquals("à l'heure", SncfRealtime.label(TripRealtime(false, emptyMap(), null), "S"))
    }
}
