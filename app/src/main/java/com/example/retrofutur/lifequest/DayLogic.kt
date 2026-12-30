package com.example.retrofutur.lifequest

/** Pure logic of the day: no Android calls, tested on the JVM. */
object DayLogic {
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
