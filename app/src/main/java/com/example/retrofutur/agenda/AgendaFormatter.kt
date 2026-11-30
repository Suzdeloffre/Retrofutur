package com.example.retrofutur.agenda

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One event instance read from the phone's calendar (Samsung Calendar, Google…). */
data class AgendaEvent(
    val eventId: Long,
    val title: String,
    /** epoch millis; for all-day events: midnight UTC of the day (Android convention) */
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val location: String? = null,
    /** colour of the calendar, ARGB */
    val color: Int? = null
)

/** One line of the panel, e.g. "> 14:30 Dentiste". */
data class AgendaLine(val time: String, val title: String, val event: AgendaEvent)

/** Events of one day, e.g. "AUJOURD'HUI". */
data class AgendaDay(val label: String, val date: LocalDate, val lines: List<AgendaLine>)

/**
 * Groups the events by day for the AGENDA panel. Pure function (testable without a phone).
 *
 * - All-day events are stored by Android at midnight **UTC**: they are converted with UTC,
 *   otherwise they would show up the day before in France.
 * - An event that started before today and is still going on is shown today ("en cours").
 * - Days are labelled AUJOURD'HUI, DEMAIN, then "MER 03/12".
 */
object AgendaFormatter {

    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    private val dayFormat = DateTimeFormatter.ofPattern("EEE dd/MM", Locale.FRANCE)

    fun group(
        events: List<AgendaEvent>,
        now: Instant,
        zone: ZoneId,
        maxLines: Int = 6
    ): List<AgendaDay> {
        val today = now.atZone(zone).toLocalDate()

        val lines = events
            .filter { endInstantExclusive(it, zone).isAfter(now) || (it.allDay && lastDay(it) >= today) }
            .map { event ->
                val startDay = startDay(event, zone)
                val shownOn = maxOf(startDay, today)
                val time = when {
                    event.allDay -> "JOURNÉE"
                    startDay < today -> "EN COURS"
                    else -> LocalDateTime.ofInstant(Instant.ofEpochMilli(event.begin), zone).format(timeFormat)
                }
                shownOn to AgendaLine(time, event.title.ifBlank { "(sans titre)" }, event)
            }
            // all-day events first in a day, then by start time
            .sortedWith(compareBy({ it.first }, { !it.second.event.allDay }, { it.second.event.begin }))
            .take(maxLines)

        return lines.groupBy({ it.first }, { it.second }).map { (date, dayLines) ->
            AgendaDay(label(date, today), date, dayLines)
        }
    }

    fun label(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "AUJOURD'HUI"
        today.plusDays(1) -> "DEMAIN"
        else -> date.format(dayFormat).replace(".", "").uppercase(Locale.FRANCE)
    }

    private fun startDay(event: AgendaEvent, zone: ZoneId): LocalDate =
        if (event.allDay) Instant.ofEpochMilli(event.begin).atZone(ZoneOffset.UTC).toLocalDate()
        else Instant.ofEpochMilli(event.begin).atZone(zone).toLocalDate()

    /** Last day covered by an all-day event (its end is exclusive, at midnight UTC). */
    private fun lastDay(event: AgendaEvent): LocalDate =
        Instant.ofEpochMilli(event.end).atZone(ZoneOffset.UTC).toLocalDate().minusDays(1)

    private fun endInstantExclusive(event: AgendaEvent, zone: ZoneId): Instant =
        if (event.allDay) lastDay(event).plusDays(1).atStartOfDay(zone).toInstant()
        else Instant.ofEpochMilli(maxOf(event.end, event.begin))
}
