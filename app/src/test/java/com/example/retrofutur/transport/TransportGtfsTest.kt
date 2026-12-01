package com.example.retrofutur.transport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TransportGtfsTest {

    private val day = LocalDate.of(2026, 12, 2) // a Wednesday

    /** Builds a GTFS zip with the files in the given order. */
    private fun gtfs(vararg files: Pair<String, String>): File {
        val file = File.createTempFile("gtfs", ".zip").apply { deleteOnExit() }
        ZipOutputStream(file.outputStream()).use { zip ->
            files.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.trimIndent().toByteArray())
                zip.closeEntry()
            }
        }
        return file
    }

    /** Same order as the real SNCF archive: stop_times.txt BEFORE trips.txt, calendar_dates only. */
    private val sncfLike = gtfs(
        "stops.txt" to """
            stop_id,stop_name
            LYO,Lyon Part-Dieu
            BES,Besançon Viotte
            BEL,Belfort-Ville
            MUL,Mulhouse
        """,
        "calendar_dates.txt" to """
            service_id,date,exception_type
            TODAY,20261202,1
            OTHER,20261203,1
        """,
        "stop_times.txt" to """
            trip_id,arrival_time,departure_time,stop_id,stop_sequence
            T1,06:00:00,06:00:00,LYO,1
            T1,08:30:00,08:35:00,BES,2
            T1,09:40:00,09:42:00,BEL,3
            T1,10:20:00,10:20:00,MUL,4
            T2,17:00:00,17:05:00,BEL,1
            T2,18:10:00,18:10:00,BES,2
            T3,12:00:00,12:00:00,BES,1
            T3,13:00:00,13:00:00,BEL,2
            T4,07:00:00,07:00:00,BES,1
            T4,07:30:00,07:30:00,LYO,2
        """,
        "routes.txt" to """
            route_id,route_short_name,route_long_name,route_type
            R,TER,TER Bourgogne-Franche-Comté,2
        """,
        "trips.txt" to """
            route_id,service_id,trip_id,trip_headsign
            R,TODAY,T1,Mulhouse
            R,TODAY,T2,Besançon
            R,OTHER,T3,Belfort
            R,TODAY,T4,Lyon
        """
    )

    private fun loadSncfLike() = TransportGtfsRepository.parse(
        sncfLike,
        keepStop = { TrainJourneys.isBesanconViotte(it.name) || TrainJourneys.isBelfortVille(it.name) },
        date = day
    )

    @Test
    fun readsTrainsWhateverTheOrderOfFilesInTheArchive() {
        val feed = loadSncfLike()
        assertTrue("departures found at the stations", feed.departuresByStopId.values.flatten().isNotEmpty())
        assertEquals(listOf("Belfort-Ville", "Besançon Viotte"), feed.stops.map { it.name })
    }

    @Test
    fun journeysInBothDirections_includingTrainsPassingThrough_onlyToday() {
        val journeys = TrainJourneys.between(
            loadSncfLike(), TrainJourneys::isBesanconViotte, TrainJourneys::isBelfortVille, fromSeconds = 0
        )
        assertEquals(
            listOf(
                TrainJourney("Besançon Viotte", "08:35", "Belfort-Ville", "09:40", 8 * 3600 + 35 * 60, "T1", "BES"), // Lyon → Mulhouse
                TrainJourney("Belfort-Ville", "17:05", "Besançon Viotte", "18:10", 17 * 3600 + 5 * 60, "T2", "BEL")
            ),
            journeys
        )
        // T3 runs another day, T4 doesn't go to Belfort: excluded
    }

    @Test
    fun pastTrainsAreHidden() {
        val journeys = TrainJourneys.between(
            loadSncfLike(), TrainJourneys::isBesanconViotte, TrainJourneys::isBelfortVille, fromSeconds = 12 * 3600
        )
        assertEquals(listOf("17:05"), journeys.map { it.departureTime })
    }

    @Test
    fun weeklyCalendarAndRemovedDays() {
        val feed = TransportGtfsRepository.parse(
            gtfs(
                "stops.txt" to "stop_id,stop_name\nG,Gare\nI,IUT",
                "calendar.txt" to """
                    service_id,monday,tuesday,wednesday,thursday,friday,saturday,sunday,start_date,end_date
                    WEEK,1,1,1,1,1,0,0,20260901,20270701
                    WEEKEND,0,0,0,0,0,1,1,20260901,20270701
                    HOLIDAY,1,1,1,1,1,0,0,20260901,20270701
                """,
                "calendar_dates.txt" to "service_id,date,exception_type\nHOLIDAY,20261202,2",
                "routes.txt" to "route_id,route_short_name\n1,1\n2,2",
                "trips.txt" to "route_id,service_id,trip_id\n1,WEEK,A\n1,WEEKEND,B\n2,HOLIDAY,C",
                "stop_times.txt" to """
                    trip_id,arrival_time,departure_time,stop_id,stop_sequence
                    A,08:00:00,08:00:00,G,1
                    A,08:10:00,08:10:00,I,2
                    B,09:00:00,09:00:00,G,1
                    C,10:00:00,10:00:00,G,1
                """
            ),
            keepStop = { true },
            date = day
        )
        val atGare = feed.departuresByStopId.getValue("G")
        assertEquals("only the weekday trip, not the weekend one nor the removed one", listOf("08:00:00"), atGare.map { it.departureTime })
        assertEquals("IUT", atGare.single().destinationStopName)
    }

    @Test
    fun csvWithQuotes() {
        assertEquals(listOf("A", "Gare, quai 1", "say \"hi\""), TransportGtfsRepository.parseCsvLine("A,\"Gare, quai 1\",\"say \"\"hi\"\"\""))
    }

    /**
     * Real data (optional): GTFS_SNCF=/path/sncf.zip GTFS_OPTYMO=/path/optymo.zip ./gradlew testDebugUnitTest
     * Prints the next trains / buses of the day; skipped when the files are not provided.
     */
    @Test
    fun realFeeds() {
        val sncf = System.getenv("GTFS_SNCF")?.let(::File)
        val optymo = System.getenv("GTFS_OPTYMO")?.let(::File)
        assumeTrue(sncf?.exists() == true && optymo?.exists() == true)

        val start = System.currentTimeMillis()
        val sncfFeed = TransportGtfsRepository.parse(sncf!!, {
            TrainJourneys.isBesanconViotte(it.name) || TrainJourneys.isBelfortVille(it.name)
        }, LocalDate.now())
        val trains = TrainJourneys.between(sncfFeed, TrainJourneys::isBesanconViotte, TrainJourneys::isBelfortVille, 0, limit = 50)
        println("SNCF parsed in ${System.currentTimeMillis() - start} ms, ${trains.size} trains today:")
        trains.take(8).forEach { println("  ${it.departureTime} ${it.fromName} -> ${it.toName} ${it.arrivalTime}") }
        assertTrue("trains between Besançon and Belfort today", trains.isNotEmpty())

        val optymoFeed = TransportGtfsRepository.parse(optymo!!, { true }, LocalDate.now())
        val gare = TransportGtfsRepository.findStopsByKeyword(optymoFeed, "gare")
        val buses = gare.flatMap { optymoFeed.departuresByStopId[it.id].orEmpty() }
        println("Optymo: ${gare.size} 'gare' stops, ${buses.size} departures today")
        assertTrue("buses at the station today", buses.isNotEmpty())
    }
}
