package com.example.retrofutur.wake

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDateTime
import java.time.ZoneId

/** Remembers the morning alarms, in private preferences. */
class WakeStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("wake", Context.MODE_PRIVATE)

    /** Trigger time of the next alarm of the phone, whatever app set it. */
    fun nextAlarm(): Long? = (app.getSystemService(Context.ALARM_SERVICE) as AlarmManager).nextAlarmClock?.triggerTime

    fun load() = WakeMemory(
        pending = prefs.getLong(PENDING, 0).takeIf { it > 0 },
        wakes = prefs.getStringSet(WAKES, emptySet()).orEmpty()
            .mapNotNull { runCatching { LocalDateTime.parse(it) }.getOrNull() }
            .associateBy { it.toLocalDate() }
    )

    /** Reads the next alarm and keeps what it teaches. */
    fun observe(nowMillis: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): WakeMemory {
        val before = load()
        val after = WakeDay.observe(before, nowMillis, nextAlarm(), zone)
        if (after != before) {
            prefs.edit()
                .putLong(PENDING, after.pending ?: 0)
                .putStringSet(WAKES, after.wakes.values.map(LocalDateTime::toString).toSet())
                .apply()
        }
        return after
    }

    private companion object {
        const val PENDING = "pending"
        const val WAKES = "wakes"
    }
}

/** The next alarm changed (set, removed, or it just rang), even when the home screen is not shown. */
class NextAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED) WakeStore(context).observe()
    }
}
