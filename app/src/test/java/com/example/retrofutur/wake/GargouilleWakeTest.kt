package com.example.retrofutur.wake

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.retrofutur.ui.alarmLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

/** Stand-in for the provider of Gargouille. */
class FakeGargouille : ContentProvider() {
    var next: Long? = null
    var refuses = false

    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?): Cursor {
        if (refuses) throw SecurityException("Permission Denial: READ_WAKE")
        return MatrixCursor(arrayOf("prochain")).apply { next?.let { addRow(arrayOf<Any>(it)) } }
    }
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun getType(uri: Uri): String? = null
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GargouilleWakeTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = WakeStore(context)

    private fun at(day: Int, hour: Int) = LocalDateTime.of(2027, 1, day, hour, 0)
    private fun ms(at: LocalDateTime) = at.atZone(zone).toInstant().toEpochMilli()
    private fun gargouille() = Robolectric.setupContentProvider(FakeGargouille::class.java, "com.example.suzettereveil.provider")
    private fun phoneAlarm(at: LocalDateTime) {
        val show = PendingIntent.getBroadcast(context, 0, Intent("test"), PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .setAlarmClock(AlarmManager.AlarmClockInfo(ms(at), show), show)
    }

    @Test
    fun A35_wakeOnTheSpeakerIsShownAndMovesTheGauge() {
        gargouille().next = ms(at(5, 8))
        val evening = at(4, 21)
        val wake = store.observe(ms(evening), zone)
        assertEquals("réveil 8:00", alarmLabel(wake.pending, ms(evening), zone))
        assertEquals(at(5, 0), WakeDay.window(evening, wake, zone).end) // 8 hours before it
    }

    @Test
    fun A35_theGaugeStartsAtTheWakeThatRang() {
        val app = gargouille()
        app.next = ms(at(5, 8))
        store.observe(ms(at(4, 21)), zone)
        app.next = ms(at(6, 8))
        val wake = store.observe(ms(at(5, 9)), zone)
        assertEquals(at(5, 8), WakeDay.window(at(5, 9), wake, zone).start)
    }

    @Test
    fun A35_theFirstOfBothAlarmsCounts() {
        val app = gargouille()
        phoneAlarm(at(5, 7))
        app.next = ms(at(5, 8))
        assertEquals(ms(at(5, 7)), store.nextAlarm(zone))
        app.next = ms(at(5, 6))
        assertEquals(ms(at(5, 6)), store.nextAlarm(zone))
    }

    @Test
    fun A35_anEveningAlarmDoesNotHideTheMorningOne() {
        val app = gargouille()
        phoneAlarm(at(4, 19))
        app.next = ms(at(5, 8))
        val wake = store.observe(ms(at(4, 16)), zone)
        assertEquals(ms(at(5, 8)), wake.pending)
        assertEquals(at(5, 0), WakeDay.window(at(4, 16), wake, zone).end)
        app.next = null
        assertEquals(ms(at(4, 19)), store.nextAlarm(zone)) // alone, it is shown
    }

    @Test
    fun A35_gargouilleOffMissingOrRefusing() {
        assertNull(store.nextAlarm(zone)) // not installed
        val app = gargouille()
        assertNull(store.nextAlarm(zone)) // off
        phoneAlarm(at(5, 7))
        app.refuses = true
        assertEquals(ms(at(5, 7)), store.nextAlarm(zone))
    }
}
