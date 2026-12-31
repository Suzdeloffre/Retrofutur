package com.example.retrofutur.wake

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.concurrent.thread

/** Remembers the morning alarms, in private preferences. */
class WakeStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("wake", Context.MODE_PRIVATE)

    /** The next alarm among the one of the phone, whatever app set it, and the one of Gargouille. */
    fun nextAlarm(zone: ZoneId = ZoneId.systemDefault()): Long? {
        val phone = (app.getSystemService(Context.ALARM_SERVICE) as AlarmManager).nextAlarmClock?.triggerTime
        return WakeDay.choose(listOfNotNull(phone, gargouilleWake()), zone)
    }

    /** Gargouille may ring on the speaker, which Android does not know. Null when it is missing or refuses. */
    private fun gargouilleWake(): Long? = runCatching {
        app.contentResolver.query(Uri.parse(GARGOUILLE_URI), null, null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(c.getColumnIndexOrThrow("prochain")).takeIf { it > 0 } else null
        }
    }.getOrNull()

    fun load() = WakeMemory(
        pending = prefs.getLong(PENDING, 0).takeIf { it > 0 },
        wakes = prefs.getStringSet(WAKES, emptySet()).orEmpty()
            .mapNotNull { runCatching { LocalDateTime.parse(it) }.getOrNull() }
            .associateBy { it.toLocalDate() }
    )

    /** Reads the next alarm and keeps what it teaches. Asks another app: not on the main thread. */
    @Synchronized
    fun observe(nowMillis: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): WakeMemory {
        val before = load()
        val after = WakeDay.observe(before, nowMillis, nextAlarm(zone), zone)
        if (after != before) {
            prefs.edit()
                .putLong(PENDING, after.pending ?: 0)
                .putStringSet(WAKES, after.wakes.values.map(LocalDateTime::toString).toSet())
                .apply()
        }
        return after
    }

    private companion object {
        const val GARGOUILLE_URI = "content://com.example.suzettereveil.provider/prochain"
        const val PENDING = "pending"
        const val WAKES = "wakes"
    }
}

/** The next alarm changed (set, removed, or it just rang), even when the home screen is not shown. */
class NextAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED) return
        val pending = goAsync()
        thread { try { WakeStore(context).observe() } finally { pending.finish() } }
    }
}
