package com.example.retrofutur.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.notifications.AlertItem
import com.example.retrofutur.notifications.AlertsLogic
import com.example.retrofutur.ui.theme.Laiton
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** "messages" panel: every message in full, newest first, scrolling inside the panel. */
@Composable
fun MessagesPanel(
    alerts: List<AlertItem>,
    hasNotificationAccess: Boolean,
    dndFiltering: Boolean,
    now: ZonedDateTime,
    onOpenAlert: (AlertItem) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    BrassPane(title = "messages", tabWidth = 118.dp, modifier = modifier) {
        ScrollHintColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            if (!hasNotificationAccess) {
                PaneNote("Retrofutur n'a pas encore accès aux notifications.")
                PaneLink("Autoriser l'accès", onOpenNotificationAccess)
            } else {
                if (dndFiltering) PaneNote("Ne pas déranger : filtré", small = true)
                if (alerts.isEmpty()) PaneNote("Personne ne t'attend.")
                alerts.forEach { alert ->
                    key(alert.key) { MessageRow(alert, now) { onOpenAlert(alert) } }
                }
            }
        }
    }
}

@Composable
private fun MessageRow(alert: AlertItem, now: ZonedDateTime, onClick: () -> Unit) {
    val sender = alert.title.ifBlank { alert.appName }
    val body = AlertsLogic.body(alert)
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            // Name and app take the room left by the time, which stays on the right
            Row(Modifier.weight(1f).padding(end = 8.dp).alignByBaseline()) {
                Text(
                    text = sender,
                    color = Laiton.Coral,
                    fontFamily = Laiton.Body,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).alignByBaseline()
                )
                if (alert.title.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = alert.appName,
                        color = Laiton.Muted,
                        fontFamily = Laiton.Body,
                        fontSize = 14.sp,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
            Text(
                text = messageTime(alert.postTime, now),
                color = Laiton.Muted,
                fontFamily = Laiton.Pixel,
                fontSize = 15.sp,
                maxLines = 1,
                modifier = Modifier.alignByBaseline()
            )
        }
        if (body.isNotEmpty()) {
            Spacer(Modifier.height(1.dp))
            // Never truncated: the panel scrolls
            Text(body, color = Laiton.Cream, fontFamily = Laiton.Body, fontSize = 16.5.sp, lineHeight = 21.sp)
        }
    }
}

/** Hour of a message of today, day and month before that. */
private fun messageTime(postTime: Long, now: ZonedDateTime): String {
    val at = Instant.ofEpochMilli(postTime).atZone(now.zone)
    val pattern = if (at.toLocalDate() == now.toLocalDate()) "HH:mm" else "d/MM"
    return DateTimeFormatter.ofPattern(pattern).format(at)
}
