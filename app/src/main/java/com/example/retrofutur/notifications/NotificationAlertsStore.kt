package com.example.retrofutur.notifications

import androidx.compose.runtime.mutableStateOf

/** Active notifications shown on the home screen (Compose state, written on the main thread). */
object NotificationAlertsStore {
    /** Newest first, already filtered by "Do not disturb" when it is on. */
    val activeAlerts = mutableStateOf<List<AlertItem>>(emptyList())

    /** True when "Do not disturb" hides some notifications from the panel. */
    val dndFiltering = mutableStateOf(false)

    fun update(alerts: List<AlertItem>, filtering: Boolean = false) {
        activeAlerts.value = alerts
        dndFiltering.value = filtering
    }
}
