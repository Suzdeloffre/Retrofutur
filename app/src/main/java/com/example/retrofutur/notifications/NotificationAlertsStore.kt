package com.example.retrofutur.notifications

import androidx.compose.runtime.mutableStateOf

object NotificationAlertsStore {
    val activeAlerts = mutableStateOf<List<String>>(emptyList())

    fun update(alerts: List<String>) {
        activeAlerts.value = alerts
    }
}
