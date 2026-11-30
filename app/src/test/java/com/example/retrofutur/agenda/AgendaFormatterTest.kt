package com.example.retrofutur.agenda

import org.junit.Assert.assertEquals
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
}
