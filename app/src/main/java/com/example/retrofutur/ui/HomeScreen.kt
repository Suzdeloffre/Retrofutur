package com.example.retrofutur.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.retrofutur.lifequest.LifeQuestUiState
import com.example.retrofutur.lifequest.LqTask
import com.example.retrofutur.notifications.AlertItem
import com.example.retrofutur.suzette.SuzetteEnvelope
import com.example.retrofutur.ui.theme.Laiton
import com.example.retrofutur.wake.DayWindow
import com.example.retrofutur.wake.WakeDay
import com.example.retrofutur.wake.WakeMemory
import java.time.ZonedDateTime

const val HOME_TAG = "home_page"
const val MESSAGES_TAG = "messages_panel"

/** Everything the home page shows. */
data class HomeState(
    val now: ZonedDateTime,
    val alarm: String = "pas de réveil",
    val window: DayWindow = WakeDay.window(now.toLocalDateTime(), WakeMemory(), now.zone),
    val status: String = "",
    val unreadEdition: Boolean = false,
    val alerts: List<AlertItem> = emptyList(),
    val hasNotificationAccess: Boolean = true,
    val dndFiltering: Boolean = false,
    val day: LifeQuestUiState = LifeQuestUiState()
)

/** Everything the home page can do. */
data class HomeActions(
    val openClock: () -> Unit = {},
    val openSuzette: () -> Unit = {},
    val openAlert: (AlertItem) -> Unit = {},
    val openNotificationAccess: () -> Unit = {},
    val openLifeQuest: () -> Unit = {},
    val openSettings: () -> Unit = {},
    val complete: (LqTask) -> Unit = {},
    val call: () -> Unit = {},
    val photo: () -> Unit = {},
    val openDrawer: () -> Unit = {},
    val lock: () -> Unit = {}
)

/** Home page: gauge of the day, messages, day and tasks, call and photo. It never scrolls as a whole. */
@Composable
fun HomePage(state: HomeState, actions: HomeActions, modifier: Modifier = Modifier) {
    val openDrawer by rememberUpdatedState(actions.openDrawer)
    Column(
        modifier
            .fillMaxSize()
            .testTag(HOME_TAG)
            .onDoubleTap(actions.lock)
            // Swipe up outside the scrolling panels (they consume their own drags)
            .pointerInput(Unit) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged < -80.dp.toPx()) openDrawer() }
                ) { _, amount -> dragged += amount }
            }
    ) {
        // Above the messages panel: the magpie may overlap its tab early in the morning
        Box(Modifier.zIndex(1f)) {
            DayDial(state.now, state.window, state.alarm, actions.openClock, actions.lock)
            if (state.status.isNotEmpty()) {
                Text(
                    state.status, color = Laiton.Muted, fontFamily = Laiton.Body,
                    fontSize = 13.sp, lineHeight = 17.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 10.dp)
                )
            }
            if (state.unreadEdition) {
                SuzetteEnvelope(actions.openSuzette, Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 4.dp))
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp)) {
            MessagesPanel(
                alerts = state.alerts,
                hasNotificationAccess = state.hasNotificationAccess,
                dndFiltering = state.dndFiltering,
                now = state.now,
                onOpenAlert = actions.openAlert,
                onOpenNotificationAccess = actions.openNotificationAccess,
                modifier = Modifier.fillMaxWidth().weight(1f).testTag(MESSAGES_TAG)
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().height(244.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DayPanel(
                    state.day, state.now, actions.openLifeQuest, actions.openSettings,
                    Modifier.weight(1f).height(244.dp)
                )
                TasksPanel(
                    state.day, actions.complete, actions.openLifeQuest, actions.openSettings,
                    Modifier.weight(1f).height(244.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DockButton("Appel", actions.call, Modifier.weight(1f)) { drawHandset() }
                DockButton("Photo", actions.photo, Modifier.weight(1f)) { drawCamera() }
            }
        }
    }
}

@Composable
private fun DockButton(label: String, onClick: () -> Unit, modifier: Modifier, icon: DrawScope.() -> Unit) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier
            .height(48.dp)
            .clip(shape)
            .background(Laiton.Panel)
            .border(1.4.dp, Laiton.Brass, shape)
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Row(
            Modifier.fillMaxSize().border(1.dp, Laiton.Brass.copy(alpha = 0.45f)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(Modifier.size(22.dp), icon)
            Spacer(Modifier.width(12.dp))
            Text(label, color = Laiton.Cream, fontFamily = Laiton.Body, fontSize = 18.sp)
        }
    }
}

private fun DrawScope.outline() = Stroke(1.7f * size.width / 24, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawHandset() {
    val u = size.width / 24
    val path = Path().apply {
        moveTo(4 * u, 3.5f * u); lineTo(8.5f * u, 3 * u); lineTo(11 * u, 8.5f * u); lineTo(8.5f * u, 10.5f * u)
        quadraticBezierTo(10.5f * u, 14.5f * u, 14 * u, 16 * u)
        lineTo(16 * u, 13.5f * u); lineTo(21 * u, 16 * u); lineTo(20.5f * u, 20 * u)
        quadraticBezierTo(19 * u, 21.5f * u, 16.5f * u, 21 * u)
        quadraticBezierTo(5 * u, 18.5f * u, 3 * u, 6 * u)
        quadraticBezierTo(3 * u, 4 * u, 4 * u, 3.5f * u)
        close()
    }
    drawPath(path, Laiton.Cream, style = outline())
}

private fun DrawScope.drawCamera() {
    val u = size.width / 24
    val path = Path().apply {
        moveTo(3 * u, 7 * u); lineTo(7.5f * u, 7 * u); lineTo(9 * u, 4.5f * u); lineTo(15 * u, 4.5f * u)
        lineTo(16.5f * u, 7 * u); lineTo(21 * u, 7 * u); lineTo(21 * u, 20 * u); lineTo(3 * u, 20 * u); close()
    }
    drawPath(path, Laiton.Cream, style = outline())
    drawCircle(Laiton.Cream, radius = 4 * u, center = Offset(12 * u, 13 * u), style = outline())
}

/** Discreet bottom line: the two page dots and the way to all the other apps. */
@Composable
fun BottomLine(page: Int, onPage: (Int) -> Unit, onOpenDrawer: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("Accueil", "Transport").forEachIndexed { index, label ->
            Box(
                Modifier.size(width = 28.dp, height = 34.dp)
                    .clickable(onClickLabel = label) { onPage(index) }
                    .testTag("page_dot_$index"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(8.dp)) {
                    if (index == page) drawCircle(Laiton.Brass)
                    else drawCircle(Laiton.Brass, radius = size.width / 2 - 1.dp.toPx(), style = Stroke(1.2.dp.toPx()))
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.height(34.dp).clickable(onClick = onOpenDrawer), contentAlignment = Alignment.Center) {
            Text("autre chose…", color = Laiton.Muted, fontFamily = Laiton.Body, fontSize = 15.sp)
        }
    }
}
