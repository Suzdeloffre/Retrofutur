package com.example.retrofutur.notifications

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class RetroNotificationListenerService : NotificationListenerService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshAlerts(activeNotifications)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshAlerts(activeNotifications)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshAlerts(activeNotifications)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        mainHandler.post {
            NotificationAlertsStore.update(emptyList())
        }
    }

    private fun refreshAlerts(notifications: Array<StatusBarNotification>?) {
        val alerts = notifications
            ?.asSequence()
            ?.filter { sbn ->
                sbn.packageName != packageName &&
                    sbn.packageName != "com.android.systemui" &&
                    sbn.packageName != "android"
            }
            ?.sortedByDescending { it.postTime }
            ?.map { sbn ->
                val packageName = sbn.packageName
                val appName = packageToLabel(packageName)
                val extras = sbn.notification.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = (
                    extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
                        ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
                    ).orEmpty()

                val payload = when {
                    title.isNotBlank() && text.isNotBlank() && !text.equals(title, ignoreCase = true) -> {
                        "$title — $text"
                    }
                    title.isNotBlank() -> title
                    text.isNotBlank() -> text
                    else -> "notification active"
                }

                "$appName: $payload"
            }
            ?.distinct()
            ?.toList()
            ?: emptyList()

        mainHandler.post {
            NotificationAlertsStore.update(alerts)
        }
    }

    private fun packageToLabel(packageName: String): String {
        return when (packageName) {
            "com.whatsapp", "com.whatsapp.w4b" -> "WhatsApp"
            "com.discord" -> "Discord"
            "com.google.android.apps.messaging" -> "Messages"
            "com.facebook.orca" -> "Messenger"
            "com.instagram.android" -> "Instagram"
            else -> packageName.substringAfterLast('.')
        }
    }
}
