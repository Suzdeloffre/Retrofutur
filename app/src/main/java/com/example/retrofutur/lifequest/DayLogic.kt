package com.example.retrofutur.lifequest

import java.time.LocalTime

/** Pure logic of the day: no Android calls, tested on the JVM. */
object DayLogic {
    /** The gauge covers the waking day. */
    val DAY_START: LocalTime = LocalTime.of(7, 0)
    val DAY_END: LocalTime = LocalTime.of(23, 0)

    /** Part of the day already gone, 0 before 7:00, 1 after 23:00. */
    fun progress(now: LocalTime): Float {
        val total = (DAY_END.toSecondOfDay() - DAY_START.toSecondOfDay()).toFloat()
        return ((now.toSecondOfDay() - DAY_START.toSecondOfDay()) / total).coerceIn(0f, 1f)
    }

    /** Next timed event that has not started yet; all-day events have no time to show. */
    fun nextEvent(events: List<LqEvent>, nowMillis: Long): LqEvent? =
        events.filter { !it.allDay && it.begin > nowMillis }.minByOrNull { it.begin }

    enum class Phase { PAST, NOW, NEXT, LATER }

    /** How to colour an event: over, going on, the next one, or later. All-day events are never "past" on their day. */
    fun phase(event: LqEvent, events: List<LqEvent>, nowMillis: Long): Phase = when {
        event.allDay -> Phase.LATER
        event.end <= nowMillis -> Phase.PAST
        event.begin <= nowMillis -> Phase.NOW
        event == nextEvent(events, nowMillis) -> Phase.NEXT
        else -> Phase.LATER
    }
}
