package com.example.retrofutur.agenda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class AgendaFormatterTest {

    private val paris = ZoneId.of("Europe/Paris")
    // "now" = Wednesday 2 December 2026, 10:00 in Paris
    private val now = LocalDateTime.of(2026, 12, 2, 10, 0).atZone(paris).toInstant()

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(paris).toInstant().toEpochMilli()

    /** Android stores all-day events at midnight UTC */
    private fun allDay(id: Long, title: String, day: Int, days: Int = 1) = AgendaEvent(
        id, title,
        begin = LocalDate.of(2026, 12, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        end = LocalDate.of(2026, 12, day + days).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        allDay = true
    )

    private fun timed(id: Long, title: String, day: Int, hour: Int, durationH: Int = 1) =
        AgendaEvent(id, title, at(day, hour), at(day, hour + durationH), allDay = false)

    @Test
    fun groupsByDayWithFrenchLabels() {
        val days = AgendaFormatter.group(
            listOf(timed(1, "Dentiste", 2, 14), timed(2, "Cours", 3, 9), timed(3, "Tango", 4, 20)),
            now, paris
        )
        assertEquals(listOf("AUJOURD'HUI", "DEMAIN", "VEN 04/12"), days.map { it.label })
        assertEquals("14:00", days[0].lines.single().time)
        assertEquals("Dentiste", days[0].lines.single().title)
    }

    @Test
    fun allDayEventStaysOnItsDay() {
        val days = AgendaFormatter.group(listOf(allDay(1, "Anniversaire Lana", 3)), now, paris)
        assertEquals("DEMAIN", days.single().label)
        assertEquals("JOURNÉE", days.single().lines.single().time)
    }

    @Test
    fun allDayEventStaysOnItsDayBehindUtc() {
        // In New York, midnight UTC of the 3rd is 19:00 on the 2nd: read with the local zone,
        // the event would wrongly move to the day before. Travelling abroad must not break the agenda.
        val newYork = ZoneId.of("America/New_York")
        val nowNy = LocalDateTime.of(2026, 12, 2, 10, 0).atZone(newYork).toInstant()
        val days = AgendaFormatter.group(listOf(allDay(1, "Anniversaire Lana", 3)), nowNy, newYork)
        assertEquals("DEMAIN", days.single().label)
        assertEquals(LocalDate.of(2026, 12, 3), days.single().date)
    }

    @Test
    fun allDayEventsComeFirstInTheirDay() {
        val days = AgendaFormatter.group(listOf(timed(1, "Réunion", 3, 8), allDay(2, "Férié", 3)), now, paris)
        assertEquals(listOf("Férié", "Réunion"), days.single().lines.map { it.title })
    }

    @Test
    fun pastEventsAreHidden_ongoingOnesAreShownToday() {
        val days = AgendaFormatter.group(
            listOf(
                timed(1, "Ce matin", 2, 8),                       // 8:00-9:00, already over at 10:00
                AgendaEvent(2, "Stage", at(1, 9), at(4, 18), allDay = false), // started yesterday, still going
                allDay(3, "Vacances", 1, days = 3)               // 1st to 3rd: still covers today
            ),
            now, paris
        )
        val today = days.single()
        assertEquals("AUJOURD'HUI", today.label)
        assertTrue(today.lines.none { it.title == "Ce matin" })
        assertEquals("EN COURS", today.lines.single { it.title == "Stage" }.time)
        assertTrue(today.lines.any { it.title == "Vacances" })
    }

    @Test
    fun limitedNumberOfLines_andUntitledEvents() {
        val events = (1..10).map { timed(it.toLong(), if (it == 1) "" else "E$it", 3, 8 + it % 10) }
        val lines = AgendaFormatter.group(events, now, paris, maxLines = 6).flatMap { it.lines }
        assertEquals(6, lines.size)
        assertTrue(lines.any { it.title == "(sans titre)" })
    }

    // --- ToDoToday deadlines ---

    @Test
    fun deadlinesShowOnTheirDay_overdueOnesToday() {
        val days = AgendaFormatter.group(
            listOf(timed(1, "Cours", 3, 9)),
            now, paris,
            deadlines = listOf(
                TodoDeadline(10, "Rendre le rapport", LocalDate.of(2026, 12, 3)),
                TodoDeadline(11, "Payer la facture", LocalDate.of(2026, 11, 28))
            )
        )
        assertEquals(listOf("AUJOURD'HUI", "DEMAIN"), days.map { it.label })
        val late = days[0].lines.single()
        assertEquals("EN RETARD", late.time)
        assertEquals(11L, late.deadline?.taskId)
        assertNull(late.event)
        // all-day style: the deadline comes before the timed event of the same day
        assertEquals(listOf("ÉCHÉANCE", "09:00"), days[1].lines.map { it.time })
        assertEquals("Rendre le rapport", days[1].lines[0].title)
    }

    @Test
    fun orderInADay_allDayThenDeadlinesThenTime() {
        val days = AgendaFormatter.group(
            listOf(timed(1, "Réunion", 3, 8), allDay(2, "Férié", 3)),
            now, paris,
            deadlines = listOf(
                TodoDeadline(10, "Tard", LocalDate.of(2026, 12, 3)),
                TodoDeadline(11, "Plus en retard", LocalDate.of(2026, 11, 20)),
                TodoDeadline(12, "En retard", LocalDate.of(2026, 11, 30))
            )
        )
        assertEquals(listOf("Plus en retard", "En retard"), days[0].lines.map { it.title })
        assertEquals(listOf("Férié", "Tard", "Réunion"), days[1].lines.map { it.title })
    }

    @Test
    fun deadlinesCountInTheMaxLines() {
        val deadlines = (1..5).map { TodoDeadline(it.toLong(), "D$it", LocalDate.of(2026, 12, 2)) }
        val lines = AgendaFormatter.group(
            listOf(timed(1, "Dentiste", 2, 14), timed(2, "Cours", 3, 9)),
            now, paris, maxLines = 6, deadlines = deadlines
        ).flatMap { it.lines }
        assertEquals(6, lines.size)
        assertEquals("Dentiste", lines.last().title)
    }

    // --- Countdown ---

    private fun minutesBefore(event: AgendaEvent, minutes: Long, seconds: Long = 0) =
        java.time.Instant.ofEpochMilli(event.begin).minusSeconds(minutes * 60 + seconds)

    @Test
    fun countdownLabels() {
        val e = timed(1, "Dentiste", 2, 14)
        assertEquals("dans 25 min", AgendaFormatter.countdown(e, minutesBefore(e, 25)))
        assertEquals("dans 1 min", AgendaFormatter.countdown(e, minutesBefore(e, 0, 30)))   // rounded up
        assertEquals("dans 59 min", AgendaFormatter.countdown(e, minutesBefore(e, 59)))
        assertEquals("dans 1 h", AgendaFormatter.countdown(e, minutesBefore(e, 60)))
        assertEquals("dans 1 h 05", AgendaFormatter.countdown(e, minutesBefore(e, 65)))
        assertEquals("dans 2 h", AgendaFormatter.countdown(e, minutesBefore(e, 120)))
        assertEquals("dans 3 h", AgendaFormatter.countdown(e, minutesBefore(e, 230)))   // whole hours, rounded down
    }

    @Test
    fun countdownWhileOngoingAndAfter() {
        val e = timed(1, "Dentiste", 2, 14)   // 14:00-15:00
        assertEquals("EN COURS", AgendaFormatter.countdown(e, java.time.Instant.ofEpochMilli(e.begin)))
        assertEquals("EN COURS", AgendaFormatter.countdown(e, java.time.Instant.ofEpochMilli(at(2, 14, 59))))
        assertNull(AgendaFormatter.countdown(e, java.time.Instant.ofEpochMilli(e.end)))
    }

    @Test
    fun countdownOnlyForTodaysTimedEvents() {
        val days = AgendaFormatter.group(
            listOf(
                timed(1, "Dentiste", 2, 14),
                timed(2, "Café", 2, 9, durationH = 2),                        // 9:00-11:00, ongoing at 10:00
                timed(3, "Cours", 3, 9),
                allDay(4, "Férié", 2),
                AgendaEvent(5, "Stage", at(1, 9), at(4, 18), allDay = false)  // started yesterday
            ),
            now, paris
        )
        val today = days[0].lines.associateBy { it.title }
        assertEquals("dans 4 h", today.getValue("Dentiste").countdown)
        assertEquals("14:00", today.getValue("Dentiste").time)
        assertEquals("EN COURS", today.getValue("Café").countdown)
        assertNull(today.getValue("Férié").countdown)
        assertEquals("EN COURS", today.getValue("Stage").time)
        assertNull(today.getValue("Stage").countdown)
        assertNull(days[1].lines.single().countdown)
    }

    @Test
    fun regroupingLaterUpdatesCountdownAndHidesFinishedEvents() {
        val events = listOf(timed(1, "Dentiste", 2, 14), timed(2, "Café", 2, 10))   // Café 10:00-11:00
        val later = LocalDateTime.of(2026, 12, 2, 13, 35).atZone(paris).toInstant()
        val lines = AgendaFormatter.group(events, later, paris).single().lines
        assertEquals("Dentiste", lines.single().title)
        assertEquals("dans 25 min", lines.single().countdown)
    }
}
