package com.example.retrofutur.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.notifications.AlertItem
import com.example.retrofutur.notifications.AlertOpener
import com.example.retrofutur.notifications.AlertsLogic
import com.example.retrofutur.notifications.NotificationAlertsStore

/**
 * Body of the ALERTES panel (home page). Fills the remaining height of its panel without
 * scrolling: the alerts that do not fit are summed up in a last line "> +N autres".
 */
@Composable
fun ColumnScope.AlertsPanel(
    terminalGreen: Color,
    alerts: List<AlertItem>,
    hasNotificationAccess: Boolean,
    onOpenNotificationAccess: () -> Unit,
    dndFiltering: Boolean = NotificationAlertsStore.dndFiltering.value
) {
    val context = LocalContext.current

    Text(
        text = "[ ALERTES / NOTIFICATIONS ]",
        color = terminalGreen,
        fontFamily = FontFamily.Monospace,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )
    if (hasNotificationAccess && dndFiltering) {
        Text(
            text = "// ne pas déranger : filtré",
            color = terminalGreen.copy(alpha = 0.55f),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
    }
    Spacer(modifier = Modifier.height(8.dp))

    when {
        !hasNotificationAccess -> Text(
            text = "> accès aux notifications : [ AUTORISER ]",
            color = terminalGreen,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onOpenNotificationAccess).padding(vertical = 4.dp)
        )
        alerts.isEmpty() -> Text(
            text = "> no problems today",
            color = terminalGreen.copy(alpha = 0.8f),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
        )
        else -> {
            // Keys of the alerts opened with [+]; forgotten when the alert goes away
            val expanded = remember { mutableStateListOf<String>() }
            LaunchedEffect(alerts) { expanded.retainAll(alerts.map { it.key }.toSet()) }

            FittingAlertList(
                count = alerts.size,
                modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds(),
                item = { index ->
                    val alert = alerts[index]
                    AlertRow(
                        alert = alert,
                        color = terminalGreen,
                        expanded = alert.key in expanded,
                        onToggle = {
                            if (alert.key in expanded) expanded.remove(alert.key) else expanded.add(alert.key)
                        },
                        onOpen = { AlertOpener.open(context, alert) }
                    )
                },
                more = { hidden ->
                    Text(
                        text = "> +$hidden autres",
                        color = terminalGreen.copy(alpha = 0.6f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

/** One alert: "> App: title" then the text; 2 lines when collapsed, everything when expanded. */
@Composable
private fun AlertRow(
    alert: AlertItem,
    color: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit
) {
    var overflows by remember(alert.key, alert.text) { mutableStateOf(false) }
    val body = AlertsLogic.body(alert)
    val content = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append("> ")
            append(AlertsLogic.header(alert))
        }
        if (body.isNotEmpty()) {
            append("\n")
            append(body)
        }
    }

    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.Top) {
        Text(
            text = content,
            color = color.copy(alpha = 0.9f),
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout -> if (!expanded) overflows = layout.hasVisualOverflow },
            modifier = Modifier.weight(1f).clickable(onClick = onOpen)
        )
        if (expanded || overflows) {
            Text(
                text = if (expanded) "[-]" else "[+]",
                color = color,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable(onClick = onToggle)
                    .padding(start = 6.dp, end = 2.dp, bottom = 6.dp)
            )
        }
    }
}

/**
 * Places as many items as fit in the available height, then "more(hidden)" when some are left.
 * At least the first item is shown (clipped if it is taller than the whole panel).
 */
@Composable
private fun FittingAlertList(
    count: Int,
    modifier: Modifier,
    item: @Composable (Int) -> Unit,
    more: @Composable (Int) -> Unit
) {
    SubcomposeLayout(modifier) { constraints ->
        val maxHeight = constraints.maxHeight
        val childConstraints = Constraints(maxWidth = constraints.maxWidth)

        val rows = (0 until count).map { index ->
            subcompose("item$index") { item(index) }.map { it.measure(childConstraints) }
        }
        val heights = rows.map { row -> row.sumOf { it.height } }

        // Everything fits: no "more" line
        val shown = if (heights.sum() <= maxHeight) {
            count
        } else {
            val probeHeight = subcompose("probe") { more(count) }
                .sumOf { it.measure(childConstraints).height }
            var used = probeHeight
            var fit = 0
            while (fit < count && used + heights[fit] <= maxHeight) {
                used += heights[fit]
                fit++
            }
            fit.coerceAtLeast(1)
        }
        val footer = if (shown < count) {
            subcompose("more") { more(count - shown) }.map { it.measure(childConstraints) }
        } else {
            emptyList()
        }

        val width = constraints.maxWidth
        val height = if (constraints.hasBoundedHeight) maxHeight else heights.take(shown).sum()
        layout(width, height) {
            var y = 0
            rows.take(shown).forEach { row ->
                row.forEach { placeable ->
                    placeable.placeRelative(0, y)
                    y += placeable.height
                }
            }
            footer.forEach { placeable ->
                placeable.placeRelative(0, y)
                y += placeable.height
            }
        }
    }
}
