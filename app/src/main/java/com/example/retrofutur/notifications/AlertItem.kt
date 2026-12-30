package com.example.retrofutur.notifications

import android.app.PendingIntent

/** One active notification, as shown in the "messages" panel of the home screen. */
data class AlertItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    /** Full readable text (big text, or the last messages of a conversation). */
    val text: String,
    val postTime: Long,
    /** What tapping the notification would open; null if the app gave none. */
    val contentIntent: PendingIntent? = null
)

/** One message of a messaging-style notification (EXTRA_MESSAGES). */
data class AlertMessage(val sender: String?, val text: String)

/**
 * Pure logic of the "messages" panel: no Android calls here, so it runs in JVM unit tests.
 */
object AlertsLogic {

    /** How many messages of a conversation are shown at most. */
    const val MAX_MESSAGES = 5

    /** Packages never shown: the launcher itself and the system UI. Apps are never filtered otherwise. */
    fun isExcludedPackage(packageName: String, ownPackageName: String): Boolean =
        packageName == ownPackageName ||
            packageName == "com.android.systemui" ||
            packageName == "android"

    /** Only the messaging apps reach the "messages" panel. */
    fun isMessagingPackage(packageName: String): Boolean = packageName in MESSAGING_PACKAGES

    private val MESSAGING_PACKAGES = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.discord"
    )

    /**
     * Full text of a notification: the last messages of a conversation if any,
     * else the big text, else the normal text. A text that only repeats the title is dropped.
     */
    fun buildText(
        title: String?,
        text: String?,
        bigText: String?,
        messages: List<AlertMessage> = emptyList()
    ): String {
        val cleanTitle = title?.trim().orEmpty()
        val lastMessages = messages
            .filter { it.text.isNotBlank() }
            .takeLast(MAX_MESSAGES)
        if (lastMessages.isNotEmpty()) {
            return lastMessages.joinToString("\n") { message ->
                val sender = message.sender?.trim().orEmpty()
                if (sender.isNotEmpty() && !sender.equals(cleanTitle, ignoreCase = true)) {
                    "$sender: ${message.text.trim()}"
                } else {
                    message.text.trim()
                }
            }
        }
        val body = bigText?.trim().takeUnless { it.isNullOrEmpty() } ?: text?.trim().orEmpty()
        return if (body.equals(cleanTitle, ignoreCase = true)) "" else body
    }

    /** One-line header "App: title" (the title may be empty). */
    fun header(item: AlertItem): String =
        if (item.title.isBlank()) item.appName else "${item.appName}: ${item.title}"

    /** Body shown under the header; never empty so every alert has something to read. */
    fun body(item: AlertItem): String =
        item.text.ifBlank { if (item.title.isBlank()) "notification active" else "" }

    /**
     * Do-not-disturb decision. [filterActive] = the phone's interruption filter is not "all";
     * [matchesFilter] = Ranking.matchesInterruptionFilter(), null when the ranking is unknown.
     * When DND filters, a notification is shown only if it is allowed to interrupt.
     */
    fun shouldShow(filterActive: Boolean, matchesFilter: Boolean?): Boolean =
        !filterActive || matchesFilter == true

    /**
     * True when the interruption filter hides some notifications.
     * [filter] is NotificationListenerService.getCurrentInterruptionFilter():
     * 1 = INTERRUPTION_FILTER_ALL, 0 = INTERRUPTION_FILTER_UNKNOWN (not connected yet).
     */
    fun isFilterActive(filter: Int): Boolean =
        filter != INTERRUPTION_FILTER_ALL && filter != INTERRUPTION_FILTER_UNKNOWN

    /** Newest first; the key keeps the order stable for equal times. Duplicate keys are dropped. */
    fun orderNewestFirst(items: List<AlertItem>): List<AlertItem> =
        items
            .distinctBy { it.key }
            .sortedWith(compareByDescending<AlertItem> { it.postTime }.thenBy { it.key })

    // Same values as NotificationListenerService.INTERRUPTION_FILTER_* (kept here for JVM tests).
    const val INTERRUPTION_FILTER_UNKNOWN = 0
    const val INTERRUPTION_FILTER_ALL = 1
}
