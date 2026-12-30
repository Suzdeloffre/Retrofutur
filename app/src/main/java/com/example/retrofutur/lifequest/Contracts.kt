package com.example.retrofutur.lifequest

/** One event of the day, read from LifeQuest. [begin] and [end] are epoch millis (all-day events: midnight UTC). */
data class LqEvent(
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean = false,
    val location: String? = null
)

/** One open task of LifeQuest. [dueDate] is an ISO date or null. */
data class LqTask(
    val id: String,
    val title: String,
    val priority: String = "OTHER",
    val dueDate: String? = null
)

/** Settings kept on the phone. The token is a LifeQuest device token ("lqd_…"): never logged, never backed up. */
data class LifeQuestSettings(
    val server: String = "",
    val token: String = "",
    /** Draw the lock screen wallpaper (off until the user turns it on: it replaces their own picture). */
    val lockWallpaper: Boolean = false,
    /** Show only the time of the next event on the lock screen. */
    val hideLockTitle: Boolean = false
) {
    val configured: Boolean get() = server.isNotBlank() && token.isNotBlank()

    // The token must not end up in a log by accident.
    override fun toString() = "LifeQuestSettings(configured=$configured, lockWallpaper=$lockWallpaper, hideLockTitle=$hideLockTitle)"
}

/** What the home screen shows. A null list is unknown (no answer and no cache), an empty one is really empty. */
data class LifeQuestUiState(
    val configured: Boolean = false,
    val events: List<LqEvent>? = null,
    /** At most [MAX_TASKS] tasks. */
    val tasks: List<LqTask>? = null,
    /** True when what is shown comes from the cache (server unreachable). */
    val offline: Boolean = false,
    /** Short French message to show once (e.g. a task that could not be ticked), or null. */
    val message: String? = null
) {
    companion object { const val MAX_TASKS = 5 }
}
