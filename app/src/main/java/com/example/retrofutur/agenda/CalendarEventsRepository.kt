package com.example.retrofutur.agenda

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Reads the events of the phone's calendar (Samsung Calendar, Google Calendar, local…)
 * through Android's shared calendar database (CalendarContract). Read-only.
 */
object CalendarEventsRepository {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Event instances between now (minus 1 day, to catch all-day / ongoing events) and [daysAhead] days.
     * Instances = recurring events already expanded (every Tuesday, etc.).
     */
    suspend fun loadUpcoming(context: Context, daysAhead: Int = 7): Result<List<AgendaEvent>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasPermission(context)) error("Accès à l'agenda non autorisé")
                val now = System.currentTimeMillis()
                val from = now - TimeUnit.DAYS.toMillis(1)
                val to = now + TimeUnit.DAYS.toMillis(daysAhead.toLong())

                val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
                    ContentUris.appendId(it, from)
                    ContentUris.appendId(it, to)
                }.build()

                val projection = arrayOf(
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END,
                    CalendarContract.Instances.ALL_DAY,
                    CalendarContract.Instances.EVENT_LOCATION,
                    CalendarContract.Instances.DISPLAY_COLOR
                )
                // Only calendars shown in the calendar app, and not the events I declined
                val selection = "${CalendarContract.Instances.VISIBLE} = 1 AND " +
                    "${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ${CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED}"

                context.contentResolver.query(
                    uri, projection, selection, null, "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { c ->
                    buildList {
                        while (c.moveToNext()) {
                            add(
                                AgendaEvent(
                                    eventId = c.getLong(0),
                                    title = c.getString(1).orEmpty(),
                                    begin = c.getLong(2),
                                    end = c.getLong(3),
                                    allDay = c.getInt(4) == 1,
                                    location = c.getString(5)?.takeIf { it.isNotBlank() },
                                    color = if (c.isNull(6)) null else c.getInt(6)
                                )
                            )
                        }
                    }
                } ?: emptyList()
            }
        }

    /** Opens the event in the calendar app (Samsung Calendar on a Samsung phone). */
    fun openEvent(context: Context, event: AgendaEvent) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setData(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end)
        startSafely(context, intent)
    }

    /** Opens the calendar app on today. */
    fun openCalendarApp(context: Context) {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            .also { ContentUris.appendId(it, System.currentTimeMillis()) }.build()
        startSafely(context, Intent(Intent.ACTION_VIEW).setData(uri))
    }

    /** Opens the "new event" screen of the calendar app. */
    fun createEvent(context: Context) {
        startSafely(context, Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI))
    }

    private fun startSafely(context: Context, intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // no calendar app: nothing to open
        }
    }
}
