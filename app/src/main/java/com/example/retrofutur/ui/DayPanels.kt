package com.example.retrofutur.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.lifequest.DayLogic
import com.example.retrofutur.lifequest.LifeQuestUiState
import com.example.retrofutur.lifequest.LqEvent
import com.example.retrofutur.lifequest.LqTask
import com.example.retrofutur.ui.theme.Laiton
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** "journée" panel: the LifeQuest events of the day. */
@Composable
fun DayPanel(
    state: LifeQuestUiState,
    now: ZonedDateTime,
    onOpenLifeQuest: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    BrassPane(title = "journée", tabWidth = 106.dp, onTitleClick = onOpenLifeQuest, modifier = modifier) {
        ScrollHintColumn(Modifier.fillMaxSize().padding(start = 7.dp, end = 3.dp)) {
            LifeQuestContent(state, state.events, "whatever happens, happens…", onOpenSettings) { events ->
                events.sortedWith(compareByDescending<LqEvent> { it.allDay }.thenBy { it.begin })
                    .forEach { EventRow(it, events, now) }
            }
        }
    }
}

/** "à faire" panel: up to five open tasks, ticked with the round box. */
@Composable
fun TasksPanel(
    state: LifeQuestUiState,
    onComplete: (LqTask) -> Unit,
    onOpenLifeQuest: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    BrassPane(title = "à faire", tabWidth = 100.dp, onTitleClick = onOpenLifeQuest, modifier = modifier) {
        ScrollHintColumn(Modifier.fillMaxSize()) {
            LifeQuestContent(state, state.tasks, "Tout est fait", onOpenSettings) { tasks ->
                tasks.take(LifeQuestUiState.MAX_TASKS).forEach { task ->
                    key(task.id) { TaskRow(task) { onComplete(task) } }
                }
            }
        }
    }
}

/** Common states of the two panels: not paired, unreachable, offline, empty. */
@Composable
private fun <T> LifeQuestContent(
    state: LifeQuestUiState,
    items: List<T>?,
    emptyText: String,
    onOpenSettings: () -> Unit,
    content: @Composable (List<T>) -> Unit
) {
    val inset = Modifier.padding(start = 6.dp)
    when {
        !state.configured -> PaneLink("Relier LifeQuest", onOpenSettings, inset)
        items == null -> Box(inset) { PaneNote("LifeQuest ne répond pas") }
        else -> {
            if (state.offline) Box(inset) { PaneNote("hors ligne", small = true) }
            if (items.isEmpty()) Box(inset) { PaneNote(emptyText) } else content(items)
        }
    }
}

@Composable
private fun EventRow(event: LqEvent, events: List<LqEvent>, now: ZonedDateTime) {
    val phase = DayLogic.phase(event, events, now.toInstant().toEpochMilli())
    val highlight = phase == DayLogic.Phase.NOW || phase == DayLogic.Phase.NEXT
    val color = when {
        highlight -> Laiton.Coral
        phase == DayLogic.Phase.PAST -> Laiton.Muted
        else -> Laiton.Cream
    }
    val weight = if (highlight) FontWeight.SemiBold else FontWeight.Normal
    val time = if (event.allDay) "jour" else
        DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(event.begin).atZone(now.zone))

    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(
            time, color = color, fontFamily = Laiton.Body, fontWeight = weight,
            fontSize = 15.sp, lineHeight = 19.sp, maxLines = 1,
            modifier = Modifier.widthIn(min = 48.dp).padding(end = 6.dp)
        )
        Text(
            event.title, color = color, fontFamily = Laiton.Body, fontWeight = weight,
            fontSize = 15.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TaskRow(task: LqTask, onComplete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clickable(onClick = onComplete)
                .semantics { contentDescription = "Cocher : ${task.title}" },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(19.dp).border(1.5.dp, Laiton.Brass, CircleShape))
        }
        Text(
            task.title, color = Laiton.Cream, fontFamily = Laiton.Body,
            fontSize = 15.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
