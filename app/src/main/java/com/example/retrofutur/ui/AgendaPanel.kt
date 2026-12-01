package com.example.retrofutur.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.retrofutur.agenda.AgendaFormatter
import com.example.retrofutur.agenda.AgendaLine
import com.example.retrofutur.agenda.AgendaViewModel
import com.example.retrofutur.agenda.CalendarEventsRepository
import com.example.retrofutur.todo.TodoWidgetRepository
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId

/**
 * Content of the [ AGENDA ] panel: next events of the phone's calendar (Samsung Calendar…).
 * plus the ToDoToday deadlines ("ÉCHÉANCE" / "EN RETARD").
 * Tap an event → opens it in the calendar app; tap a deadline → opens ToDoToday.
 * "+ AJOUTER" → new event in the calendar app.
 */
@Composable
fun AgendaPanelContent(terminalGreen: Color, onOpenCalendar: () -> Unit) {
    val context = LocalContext.current
    val vm: AgendaViewModel = viewModel()
    val state by vm.state.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { vm.load() }

    // Current time, refreshed at the start of every minute: countdowns and past events update
    // without reloading the calendar (regrouping a few events is cheap).
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            now = Instant.now()
        }
    }
    val days = remember(state.events, state.deadlines, now) {
        AgendaFormatter.group(state.events, now, ZoneId.systemDefault(), deadlines = state.deadlines)
    }

    // Reload when coming back to the home screen (new day, event added elsewhere…)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = Instant.now()
                vm.load()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "[ AGENDA ]",
                color = terminalGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenCalendar)
            )
            if (state.hasPermission) {
                Text(
                    text = "+ AJOUTER",
                    color = terminalGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable { CalendarEventsRepository.createEvent(context) }
                        .padding(4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        when {
            !state.hasPermission -> AgendaLineText(
                terminalGreen,
                "> accès à l'agenda : [ AUTORISER ]",
                Modifier.clickable { permissionLauncher.launch(Manifest.permission.READ_CALENDAR) }
            )
            state.error != null -> AgendaLineText(terminalGreen, "> erreur : ${state.error}")
            state.isLoading && days.isEmpty() -> AgendaLineText(terminalGreen, "> chargement agenda...")
            days.isEmpty() -> AgendaLineText(terminalGreen, "> rien de prévu sur 7 jours")
            else -> days.forEachIndexed { index, day ->
                if (index > 0) Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "// ${day.label}",
                    color = terminalGreen.copy(alpha = 0.6f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                day.lines.forEach { line ->
                    AgendaLineRow(line, terminalGreen) {
                        when {
                            line.event != null -> CalendarEventsRepository.openEvent(context, line.event)
                            line.deadline != null -> TodoWidgetRepository.openToDoToday(context)
                        }
                    }
                }
            }
        }
    }
}

/**
 * "▌> 14:30 dans 25 min  Dentiste @ Cabinet": the bar has the calendar's colour
 * (terminal green for ToDoToday deadlines), the countdown is shown for today's timed events.
 */
@Composable
private fun AgendaLineRow(line: AgendaLine, terminalGreen: Color, onClick: () -> Unit) {
    val markerColor = line.event?.color?.let { Color(it).copy(alpha = 1f) }
        ?: terminalGreen.copy(alpha = if (line.deadline != null) 1f else 0.5f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(markerColor)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "> ${line.time.padEnd(8)}",
            color = terminalGreen.copy(alpha = 0.75f),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = if (line.deadline != null) FontWeight.SemiBold else FontWeight.Normal
        )
        line.countdown?.let {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "$it ·",
                color = terminalGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = line.title + (line.event?.location?.let { " @ $it" } ?: ""),
            color = terminalGreen.copy(alpha = 0.92f),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AgendaLineText(color: Color, text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color.copy(alpha = 0.9f),
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp,
        modifier = modifier
    )
}
