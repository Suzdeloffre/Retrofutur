package com.example.retrofutur.wake

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** The waking day shown by the gauge. Its end may be after midnight. */
data class DayWindow(val start: LocalDateTime, val end: LocalDateTime) {
    /** Position of [at] in the day: 0 before the start, 1 after the end. */
    fun progress(at: LocalDateTime): Float {
        val total = Duration.between(start, end).seconds.toFloat()
        return (Duration.between(start, at).seconds / total).coerceIn(0f, 1f)
    }
}

/**
 * What is remembered of the alarms. Android only tells the NEXT one: [pending] is the last one seen,
 * and it becomes the wake-up of its day in [wakes] once its time has passed.
 */
data class WakeMemory(val pending: Long? = null, val wakes: Map<LocalDate, LocalDateTime> = emptyMap())

/** Pure logic: the gauge follows the morning alarm. */
object WakeDay {
    private val DEFAULT_START = LocalTime.of(6, 0)
    private val DEFAULT_END = LocalTime.of(22, 0)
    private const val SLEEP_HOURS = 8L

    /** Naps and afternoon reminders are not wake-ups. */
    private fun isMorning(at: LocalDateTime) = at.hour in 4..11

    /** The alarm to show: the first one of a morning, so that a reminder this evening does not hide it. */
    fun choose(alarms: List<Long>, zone: ZoneId): Long? =
        alarms.filter { isMorning(local(it, zone)) }.minOrNull() ?: alarms.minOrNull()

    /** To call each time the next alarm is read. An alarm removed before it rang is forgotten. */
    fun observe(memory: WakeMemory, nowMillis: Long, nextMillis: Long?, zone: ZoneId): WakeMemory {
        val today = local(nowMillis, zone).toLocalDate()
        val rang = memory.pending?.takeIf { it <= nowMillis }?.let { local(it, zone) }
        // The first alarm of the morning counts, not its repeats
        val added = if (rang != null && isMorning(rang) && rang.toLocalDate() !in memory.wakes) {
            memory.wakes + (rang.toLocalDate() to rang)
        } else {
            memory.wakes
        }
        return WakeMemory(nextMillis, added.filterKeys { it >= today.minusDays(1) })
    }

    /**
     * Start: the hour of this morning's alarm (8:30 gives 8:00). End: 8 hours before tomorrow morning's
     * alarm, or before the same time as this morning's. Without any alarm: 6:00 to 22:00.
     */
    fun window(now: LocalDateTime, memory: WakeMemory, zone: ZoneId): DayWindow {
        val next = memory.pending?.let { local(it, zone) }?.takeIf(::isMorning)
        fun wakeOf(date: LocalDate) = memory.wakes[date] ?: next?.takeIf { it.toLocalDate() == date }
        fun windowOf(date: LocalDate): DayWindow {
            val wake = wakeOf(date)
            val nextWake = wakeOf(date.plusDays(1)) ?: wake?.plusDays(1)
            return DayWindow(
                wake?.truncatedTo(ChronoUnit.HOURS) ?: date.atTime(DEFAULT_START),
                nextWake?.minusHours(SLEEP_HOURS) ?: date.atTime(DEFAULT_END)
            )
        }
        // After midnight, yesterday goes on until its own end
        val yesterday = windowOf(now.toLocalDate().minusDays(1))
        return if (now < yesterday.end) yesterday else windowOf(now.toLocalDate())
    }

    private fun local(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()
}
