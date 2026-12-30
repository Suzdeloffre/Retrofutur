package com.example.retrofutur.notifications

import android.app.Notification
import android.app.Person
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class RetroNotificationListenerService : NotificationListenerService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val labelCache = HashMap<String, String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshAlerts()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshAlerts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshAlerts()
    }

    // "Do not disturb" turned on / off (manually or by its schedule)
    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        super.onInterruptionFilterChanged(interruptionFilter)
        refreshAlerts()
    }

    // Which notifications may interrupt can change without any notification being posted
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) {
        super.onNotificationRankingUpdate(rankingMap)
        refreshAlerts()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        mainHandler.post {
            NotificationAlertsStore.update(emptyList())
        }
    }

    private fun refreshAlerts() {
        // Calls on a disconnected listener throw SecurityException
        val notifications = try {
            activeNotifications
        } catch (_: SecurityException) {
            null
        } ?: emptyArray()

        val filterActive = try {
            AlertsLogic.isFilterActive(currentInterruptionFilter)
        } catch (_: SecurityException) {
            false
        }
        val rankingMap = if (filterActive) {
            try {
                currentRanking
            } catch (_: SecurityException) {
                null
            }
        } else {
            null
        }

        val visible = notifications.filter { sbn ->
            !AlertsLogic.isExcludedPackage(sbn.packageName, packageName) &&
                AlertsLogic.isMessagingPackage(sbn.packageName)
        }
        // A group summary ("3 new messages") only repeats its children when they are also there
        val groupsWithChildren = visible
            .filter { !it.isGroupSummary() }
            .mapNotNull { it.groupKey }
            .toSet()

        val alerts = visible
            .asSequence()
            .filterNot { it.isGroupSummary() && it.groupKey in groupsWithChildren }
            .filter { sbn ->
                val matches = rankingMap?.let { map ->
                    val ranking = Ranking()
                    if (map.getRanking(sbn.key, ranking)) ranking.matchesInterruptionFilter() else null
                }
                AlertsLogic.shouldShow(filterActive, matches)
            }
            .map { it.toAlertItem() }
            .toList()
            .let(AlertsLogic::orderNewestFirst)

        mainHandler.post {
            NotificationAlertsStore.update(alerts, filterActive)
        }
    }

    private fun StatusBarNotification.isGroupSummary(): Boolean =
        notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

    private fun StatusBarNotification.toAlertItem(): AlertItem {
        val extras = notification.extras
        val title = (
            extras?.getCharSequence(Notification.EXTRA_TITLE)
                ?: extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            )?.toString()?.trim().orEmpty()
        val text = AlertsLogic.buildText(
            title = title,
            text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            messages = extras?.let(::readMessages).orEmpty()
        )
        return AlertItem(
            key = key,
            packageName = packageName,
            appName = packageToLabel(packageName),
            title = title,
            text = text,
            postTime = postTime,
            contentIntent = notification.contentIntent
        )
    }

    /** Messages of a MessagingStyle notification (bundles with "text" and "sender" / "sender_person"). */
    @Suppress("DEPRECATION")
    private fun readMessages(extras: Bundle): List<AlertMessage> {
        val bundles = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return emptyList()
        return bundles.mapNotNull { parcelable ->
            val bundle = parcelable as? Bundle ?: return@mapNotNull null
            val text = bundle.getCharSequence("text")?.toString() ?: return@mapNotNull null
            var sender = bundle.getCharSequence("sender")?.toString()
            if (sender == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                sender = bundle.getParcelable<Person>("sender_person")?.name?.toString()
            }
            AlertMessage(sender, text)
        }
    }

    private fun packageToLabel(packageName: String): String = labelCache.getOrPut(packageName) {
        when (packageName) {
            "com.whatsapp", "com.whatsapp.w4b" -> "WhatsApp"
            "com.discord" -> "Discord"
            "com.google.android.apps.messaging", "com.samsung.android.messaging" -> "Messages"
            else -> try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
            } catch (_: PackageManager.NameNotFoundException) {
                packageName.substringAfterLast('.')
            }
        }
    }
}
