package com.example.retrofutur.wake

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.retrofutur.ui.dialHour
import com.example.retrofutur.ui.dialLabels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WakeDayTest {
    private val zone = ZoneId.of("Europe/Paris")

    /** Day of December 2026 (32 = 1 January). */
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(2026, 12, 1, hour, minute).plusDays(day - 1L)

    private fun ms(at: LocalDateTime) = at.atZone(zone).toInstant().toEpochMilli()

    private fun window(now: LocalDateTime, next: LocalDateTime?, vararg wakes: LocalDateTime) =
        WakeDay.window(now, WakeMemory(next?.let(::ms), wakes.associateBy { it.toLocalDate() }), zone)

    @Test
    fun A33_startsAtTheHourOfTheAlarm_endsEightHoursBeforeTheNext() {
        assertEquals(DayWindow(at(30, 8), at(30, 23)), window(at(30, 14), at(31, 7), at(30, 8, 30)))
        assertEquals(DayWindow(at(30, 7), at(31, 0, 30)), window(at(30, 14), at(31, 8, 30), at(30, 7)))
    }

    @Test
    fun A33_noAlarmTomorrow_usesTheTimeOfThisMorning() {
        val expected = DayWindow(at(30, 8), at(31, 0, 30))
        assertEquals(expected, window(at(30, 14), null, at(30, 8, 30)))
        // An alarm for a nap or for another day is not tomorrow morning's
        assertEquals(expected, window(at(30, 14), at(30, 16), at(30, 8, 30)))
        assertEquals(expected, window(at(30, 14), at(32, 6), at(30, 8, 30)))
    }

    @Test
    fun A33_noAlarmAtAll_isSixToTwentyTwo() {
        assertEquals(DayWindow(at(30, 6), at(30, 22)), window(at(30, 14), null))
        assertEquals(DayWindow(at(30, 6), at(30, 23)), window(at(30, 14), at(31, 7)))
    }

    @Test
    fun A33_beforeTheAlarmRings_itsHourIsAlreadyTheStart() {
        val day = window(at(30, 6), at(30, 8, 30))
        assertEquals(at(30, 8), day.start)
        assertEquals(0f, day.progress(at(30, 6)), 0f)
    }

    @Test
    fun A33_afterMidnight_theDayGoesOnUntilItsEnd() {
        val day = window(at(31, 0, 10), at(31, 8, 30), at(30, 8, 30))
        assertEquals(DayWindow(at(30, 8), at(31, 0, 30)), day)
        assertTrue(day.progress(at(31, 0, 10)) in 0.97f..0.99f)
        // Then the new day, not started
        val new = window(at(31, 0, 40), at(31, 8, 30), at(30, 8, 30))
        assertEquals(at(31, 8), new.start)
        assertEquals(0f, new.progress(at(31, 0, 40)), 0f)
    }

    @Test
    fun A33_progress() {
        val day = DayWindow(at(30, 6), at(30, 22))
        assertEquals(0f, day.progress(at(30, 5)), 0f)
        assertEquals(0.5f, day.progress(at(30, 14)), 0.001f)
        assertEquals(1f, day.progress(at(30, 23)), 0f)
    }

    @Test
    fun A33_alarmThatRangIsRemembered_removedOrSnoozedOnesAreNot() {
        var memory = WakeDay.observe(WakeMemory(), ms(at(29, 22)), ms(at(30, 8, 30)), zone)
        // Changed before it rang: the first time is forgotten
        memory = WakeDay.observe(memory, ms(at(29, 23)), ms(at(30, 7)), zone)
        assertTrue(memory.wakes.isEmpty())
        // It rings, and is snoozed for ten minutes
        memory = WakeDay.observe(memory, ms(at(30, 7)), ms(at(30, 7, 10)), zone)
        memory = WakeDay.observe(memory, ms(at(30, 7, 11)), ms(at(31, 9)), zone)
        assertEquals(listOf(at(30, 7)), memory.wakes.values.toList())
        // A nap does not count, old days are dropped
        memory = WakeDay.observe(memory.copy(pending = ms(at(30, 15))), ms(at(30, 15, 1)), null, zone)
        assertEquals(1, memory.wakes.size)
        assertTrue(WakeDay.observe(memory, ms(at(32, 12)), null, zone).wakes.isEmpty())
    }

    @Test
    fun A33_labels() {
        fun labels(start: LocalDateTime, end: LocalDateTime) = dialLabels(DayWindow(start, end)).map(::dialHour)
        assertEquals(listOf("7", "11", "19", "23"), labels(at(30, 7), at(30, 23)))
        assertEquals(listOf("8", "12", "20", "0:30"), labels(at(30, 8), at(31, 0, 30)))
        assertEquals(listOf("11", "20"), labels(at(30, 11), at(30, 20)))
    }

    @Test
    fun A33_storeKeepsTheAlarmAcrossRestarts() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val show = PendingIntent.getBroadcast(context, 0, Intent("test"), PendingIntent.FLAG_IMMUTABLE)
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(ms(at(30, 8, 30)), show), show)
        WakeStore(context).observe(ms(at(29, 22)), zone)
        manager.cancel(show)
        WakeStore(context).observe(ms(at(30, 9)), zone)
        assertEquals(at(30, 8, 30), WakeStore(context).load().wakes[at(30, 0).toLocalDate()])
    }
}
