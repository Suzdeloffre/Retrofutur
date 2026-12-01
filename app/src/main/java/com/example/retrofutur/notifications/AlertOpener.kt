package com.example.retrofutur.notifications

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast

/** Opens an alert like a tap on the notification in the status bar. */
object AlertOpener {

    fun open(context: Context, item: AlertItem) {
        if (item.contentIntent != null && sendContentIntent(context, item.contentIntent)) return
        launchApp(context, item.packageName)
    }

    /** Sends the notification's contentIntent; false if it was cancelled meanwhile. */
    private fun sendContentIntent(context: Context, intent: PendingIntent): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                // Android 14+: the sender (our foreground activity) must explicitly lend its
                // right to start activities, otherwise the target activity may be blocked.
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                intent.send(context, 0, null, null, null, null, options.toBundle())
            } else {
                intent.send()
            }
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        }
    }

    /** Fallback: the app's main screen. */
    private fun launchApp(context: Context, packageName: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch == null) {
            Toast.makeText(context, "Impossible d'ouvrir cette notification", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Impossible d'ouvrir cette notification", Toast.LENGTH_SHORT).show()
        }
    }
}
