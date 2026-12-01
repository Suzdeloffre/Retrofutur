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

/** A ToDoToday task not completed, due on [date] (its "deadline"). */
data class TodoDeadline(val taskId: Long, val title: String, val date: LocalDate)

/**
 * One line of the panel, e.g. "> 14:30 Dentiste" or "> ÉCHÉANCE Rendre le rapport".
 * Exactly one of [event] (calendar) and [deadline] (ToDoToday) is set.
 * [countdown]: "dans 25 min" / "EN COURS" for today's timed events, null otherwise.
 */
data class AgendaLine(
    val time: String,
    val title: String,
    val event: AgendaEvent? = null,
    val deadline: TodoDeadline? = null,
    val countdown: String? = null
)

/** Events of one day, e.g. "AUJOURD'HUI". */
data class AgendaDay(val label: String, val date: LocalDate, val lines: List<AgendaLine>)

/**
 * Groups the events by day for the AGENDA panel. Pure function (testable without a phone).
 *
 * - All-day events are stored by Android at midnight **UTC**: they are converted with UTC,
 *   otherwise they would show up the day before in France.
 * - An event that started before today and is still going on is shown today ("en cours").
 * - Days are labelled AUJOURD'HUI, DEMAIN, then "MER 03/12".
 * - ToDoToday deadlines are shown on their day like all-day events ("ÉCHÉANCE"); overdue ones
 *   are shown today ("EN RETARD").
 * - Order: by day, then all-day events, then deadlines, then timed events by start time.
 * - Called again every minute by the panel (cheap), so countdowns and past events stay current.
 */
object AgendaFormatter {

    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    private val dayFormat = DateTimeFormatter.ofPattern("EEE dd/MM", Locale.FRANCE)

    fun group(
        events: List<AgendaEvent>,
        now: Instant,
        zone: ZoneId,
        maxLines: Int = 6,
        deadlines: List<TodoDeadline> = emptyList()
    ): List<AgendaDay> {
        val today = now.atZone(zone).toLocalDate()

        val eventLines = events
            .filter { endInstantExclusive(it, zone).isAfter(now) || (it.allDay && lastDay(it) >= today) }
            .map { event ->
                val startDay = startDay(event, zone)
                val shownOn = maxOf(startDay, today)
                val time = when {
                    event.allDay -> "JOURNÉE"
                    startDay < today -> "EN COURS"
                    else -> LocalDateTime.ofInstant(Instant.ofEpochMilli(event.begin), zone).format(timeFormat)
                }
                val countdown = if (!event.allDay && startDay == today) countdown(event, now) else null
                val rank = if (event.allDay) RANK_ALL_DAY else RANK_TIMED
                SortedLine(shownOn, rank, event.begin, AgendaLine(time, titleOf(event.title), event = event, countdown = countdown))
            }

        val deadlineLines = deadlines.map { deadline ->
            val overdue = deadline.date < today
            val time = if (overdue) "EN RETARD" else "ÉCHÉANCE"
            // overdue first (oldest first), then by due date
            SortedLine(
                maxOf(deadline.date, today), RANK_DEADLINE, deadline.date.toEpochDay(),
                AgendaLine(time, titleOf(deadline.title), deadline = deadline)
            )
        }

        val lines = (eventLines + deadlineLines)
            .sortedWith(compareBy({ it.day }, { it.rank }, { it.key }))
            .take(maxLines)

        return lines.groupBy({ it.day }, { it.line }).map { (date, dayLines) ->
            AgendaDay(label(date, today), date, dayLines)
        }
    }

    /**
     * Countdown of a timed event, in French: "EN COURS" while it is going on, "dans 25 min",
     * "dans 1 h 05" under two hours, then "dans 2 h" (whole hours, rounded down).
     * Null once the event is over. Minutes are rounded up: 30 s before → "dans 1 min".
     */
    fun countdown(event: AgendaEvent, now: Instant): String? {
        val nowMs = now.toEpochMilli()
        if (nowMs >= event.begin) return if (nowMs < event.end) "EN COURS" else null
        val minutes = (event.begin - nowMs + MINUTE_MS - 1) / MINUTE_MS
        return when {
            minutes < 60 -> "dans $minutes min"
            minutes < 120 -> if (minutes % 60 == 0L) "dans 1 h" else "dans 1 h %02d".format(Locale.ROOT, minutes % 60)
            else -> "dans ${minutes / 60} h"
        }
    }

    fun label(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "AUJOURD'HUI"
        today.plusDays(1) -> "DEMAIN"
        else -> date.format(dayFormat).replace(".", "").uppercase(Locale.FRANCE)
    }

    private fun titleOf(title: String) = title.ifBlank { "(sans titre)" }

    private data class SortedLine(val day: LocalDate, val rank: Int, val key: Long, val line: AgendaLine)

    private const val RANK_ALL_DAY = 0
    private const val RANK_DEADLINE = 1
    private const val RANK_TIMED = 2
    private const val MINUTE_MS = 60_000L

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
