package com.example.retrofutur.ui

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import com.example.retrofutur.transport.OptymoUiState
import com.example.retrofutur.transport.SncfUiState
import com.example.retrofutur.todo.TodoWidgetUiState
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.transport.GtfsStop
import com.example.retrofutur.transport.TransportDeparture
import com.example.retrofutur.transport.TransportFeedData
import com.example.retrofutur.transport.TransportGtfsRepository
import com.example.retrofutur.transport.TransportViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.collectAsState
import com.example.retrofutur.todo.TodoWidgetViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RetroLauncherScreen(
    alerts: List<String>,
    onOpenSms: () -> Unit,
    onOpenDiscord: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenMp3: () -> Unit,
    onOpenTransportSncf: () -> Unit,
    onOpenTransportOptymo: () -> Unit,
    onOpenSystemHome: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenLock: () -> Unit
) {
    val terminalGreen = Color(0xFF4CFF4C)
    val terminalDark = Color(0xFF041304)
    val panelDark = Color(0xFF0A1E0A)
    val context = LocalContext.current
    val batteryState = rememberBatteryState(context)
    val networkState = rememberNetworkState(context)
    
    // Use ViewModel for transport data
    val transportVm: TransportViewModel = viewModel()
    val sncfState by transportVm.sncf.collectAsState()
    val optymoState by transportVm.optymo.collectAsState()
    
    // Tick 30s → just signal the VM to refresh, no calculation in Compose
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            transportVm.refreshDepartures()
        }
    }
    
    // Use ViewModel for TODO widget
    val todoVm: TodoWidgetViewModel = viewModel()
    val todoState by todoVm.state.collectAsState()
    val showAddDialog by todoVm.showAddDialog.collectAsState()

    val pagerState = rememberPagerState(pageCount = { 3 })
    val pagerScope = rememberCoroutineScope()
    val pageLabels = listOf("ACCUEIL", "PLANNING", "TRANSPORT")
    var showHomeConfirm by remember { mutableStateOf(false) }
    var showHomeHint by remember { mutableStateOf(false) }
    LaunchedEffect(showHomeHint) {
        if (showHomeHint) {
            delay(2_500)
            showHomeHint = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(terminalDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                    )
                )
                .padding(16.dp)
        ) {
            // 3 pages, swipe left / right. No vertical scroll: each page fits the screen,
            // the panels that can grow take the remaining height and are clipped.
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                Column(modifier = Modifier.fillMaxSize()) {
                    when (page) {
                        0 -> HomePage(
                            terminalGreen, panelDark, batteryState, networkState, alerts,
                            onOpenSms, onOpenDiscord, onOpenWhatsApp, onOpenDialer, onOpenCamera, onOpenMp3
                        )
                        1 -> PlanningPage(terminalGreen, panelDark, todoState, todoVm)
                        else -> TransportPage(
                            terminalGreen, panelDark, sncfState, optymoState, onOpenTransportSncf
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Page indicator (tap = go to that page)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                pageLabels.forEachIndexed { index, label ->
                    val selected = pagerState.currentPage == index
                    Text(
                        text = if (selected) "[ $label ]" else label,
                        color = terminalGreen.copy(alpha = if (selected) 1f else 0.45f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clickable { pagerScope.launch { pagerState.animateScrollToPage(index) } }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            RetroPanel(panelDark, terminalGreen, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    RetroBottomIconButton("⚙", terminalGreen, onOpenHomeSettings)
                    // Back to the system launcher: long press + confirmation (no accidental exit)
                    RetroBottomIconButton(
                        icon = "🏠",
                        color = terminalGreen,
                        onClick = { showHomeHint = true },
                        onLongClick = { showHomeConfirm = true }
                    )
                    RetroBottomIconButton("🔒", terminalGreen, onOpenLock)
                }
                if (showHomeHint) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "> appui long sur 🏠 pour quitter",
                        color = terminalGreen.copy(alpha = 0.8f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showHomeConfirm) {
        RetroConfirmDialog(
            terminalGreen = terminalGreen,
            panelDark = panelDark,
            title = "[ QUITTER RETROFUTUR ? ]",
            message = "> revenir à l'écran d'accueil du système ?",
            confirmLabel = "> CONFIRMER",
            onConfirm = {
                showHomeConfirm = false
                onOpenSystemHome()
            },
            onDismiss = { showHomeConfirm = false }
        )
    }

    // Dialog d'ajout de tâche
    if (showAddDialog) {
        RetroAddTaskDialog(
            terminalGreen = terminalGreen,
            panelDark = panelDark,
            onConfirm = { title -> todoVm.addTask(title) },
            onDismiss = { todoVm.closeAddDialog() }
        )
    }
}

// ── Page 1: title, clock, quick apps, alerts ───────────────────────────
@Composable
private fun ColumnScope.HomePage(
    terminalGreen: Color,
    panelDark: Color,
    batteryState: BatteryUiState,
    networkState: NetworkUiState,
    alerts: List<String>,
    onOpenSms: () -> Unit,
    onOpenDiscord: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenMp3: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = "WHATEVER HAPPENS, HAPPENS",
                color = terminalGreen,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "Accueil / Terminal",
                color = terminalGreen.copy(alpha = 0.75f),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RetroNetworkIndicator(terminalGreen, networkState)
            RetroBatteryIndicator(terminalGreen, batteryState.level, batteryState.isCharging)
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    RetroPanel(panelDark, terminalGreen, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AnalogClock(terminalGreen)
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(modifier = Modifier.fillMaxWidth()) {
        RetroPanel(panelDark, terminalGreen, modifier = Modifier.weight(1f)) {
            RetroPanelTitle("[ APPS RAPIDES ]", terminalGreen)
            Spacer(modifier = Modifier.height(6.dp))
            RetroActionLine("SMS", terminalGreen, onOpenSms)
            RetroActionLine("DISCORD", terminalGreen, onOpenDiscord)
            RetroActionLine("WHATSAPP", terminalGreen, onOpenWhatsApp)
            RetroActionLine("APPEL", terminalGreen, onOpenDialer)
        }

        Spacer(modifier = Modifier.width(10.dp))

        RetroPanel(panelDark, terminalGreen, modifier = Modifier.weight(1f)) {
            RetroPanelTitle("[ MEDIA ]", terminalGreen)
            Spacer(modifier = Modifier.height(8.dp))
            RetroBigIconButton("📷", "CAMERA", terminalGreen, onOpenCamera)
            Spacer(modifier = Modifier.height(8.dp))
            RetroBigIconButton("🎵", "MP3", terminalGreen, onOpenMp3)
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Takes the rest of the page; extra alerts are clipped (no scroll)
    RetroPanel(panelDark, terminalGreen, modifier = Modifier.fillMaxWidth().weight(1f)) {
        RetroPanelTitle("[ ALERTES / NOTIFICATIONS ]", terminalGreen)
        Spacer(modifier = Modifier.height(8.dp))
        if (alerts.isEmpty()) {
            RetroInfoText("> no problems today", terminalGreen)
        } else {
            alerts.take(6).forEach { alert ->
                Text(
                    text = "> $alert",
                    color = terminalGreen.copy(alpha = 0.9f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }
}

// ── Page 2: tasks (ToDoToday) + agenda ─────────────────────────────────
@Composable
private fun ColumnScope.PlanningPage(
    terminalGreen: Color,
    panelDark: Color,
    todoState: TodoWidgetUiState,
    todoVm: TodoWidgetViewModel
) {
    RetroPageTitle("PLANNING", terminalGreen)
    Spacer(modifier = Modifier.height(10.dp))

    RetroPanel(panelDark, terminalGreen, modifier = Modifier.fillMaxWidth().weight(1f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            RetroPanelTitle("[ TODO ]", terminalGreen)
            Text(
                text = "+ AJOUTER",
                color = terminalGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                modifier = Modifier
                    .clickable { todoVm.openAddDialog() }
                    .padding(4.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        when {
            todoState.isLoading -> RetroInfoText("> chargement...", terminalGreen)
            !todoState.isAppInstalled -> RetroInfoText("> ToDoToday non installé", terminalGreen)
            todoState.error != null -> RetroInfoText("> ${todoState.error}", terminalGreen)
            todoState.tasks.isEmpty() -> RetroInfoText("> no problems today", terminalGreen)
            else -> todoState.tasks.forEach { task ->
                RetroToggleRow(
                    text = task.title,
                    checked = task.isCompleted,
                    textColor = terminalGreen,
                    onToggle = { todoVm.toggleTask(task) }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    RetroPanel(panelDark, terminalGreen, modifier = Modifier.fillMaxWidth().weight(1f)) {
        AgendaPanelContent(terminalGreen)
    }
}

// ── Page 3: trains first, then buses ───────────────────────────────────
@Composable
private fun ColumnScope.TransportPage(
    terminalGreen: Color,
    panelDark: Color,
    sncfState: SncfUiState,
    optymoState: OptymoUiState,
    onOpenTransportSncf: () -> Unit
) {
    RetroPageTitle("TRANSPORT", terminalGreen)
    Spacer(modifier = Modifier.height(10.dp))

    RetroPanel(panelDark, terminalGreen, modifier = Modifier.fillMaxWidth()) {
        RetroPanelTitle("[ TRAIN ]", terminalGreen)
        Spacer(modifier = Modifier.height(8.dp))
        RetroTransportModeCard(
            terminalGreen = terminalGreen,
            title = "SNCF Besançon ↔ Belfort",
            sourceText = "Ouvre l'application SNCF Connect",
            onSourceClick = onOpenTransportSncf,
            content = {
                when {
                    sncfState.isLoading -> TransportStatusText(terminalGreen, "> chargement SNCF...")
                    sncfState.error != null -> TransportStatusText(terminalGreen, "> SNCF erreur: ${sncfState.error}")
                    sncfState.departures.isEmpty() -> TransportStatusText(terminalGreen, "> aucun train trouvé")
                    else -> sncfState.departures.forEach { d ->
                        Text(
                            text = "> ${d.originTime} - ${d.originName} -> ${d.destinationName} - ${d.destinationTime}",
                            color = terminalGreen.copy(alpha = 0.9f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    RetroPanel(panelDark, terminalGreen, modifier = Modifier.fillMaxWidth().weight(1f)) {
        RetroPanelTitle("[ BUS ]", terminalGreen)
        Spacer(modifier = Modifier.height(8.dp))
        when {
            optymoState.isLoading -> TransportStatusText(terminalGreen, "> chargement du réseau Optymo...")
            optymoState.error != null -> TransportStatusText(terminalGreen, "> ${optymoState.error}")
            else -> {
                val tabs = optymoState.departuresByTab.keys.toList()
                val selectedTab = remember { mutableStateOf(0) }

                TabRow(
                    selectedTabIndex = selectedTab.value,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Color(0xFF0A1E0A),
                    contentColor = terminalGreen
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab.value == idx,
                            onClick = { selectedTab.value = idx },
                            text = { Text(label, fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                val rows = optymoState.departuresByTab[tabs.getOrNull(selectedTab.value)].orEmpty()
                if (rows.isEmpty()) {
                    TransportStatusText(terminalGreen, "> aucun bus sur 1h")
                } else {
                    rows.forEach { row ->
                        Text(
                            text = "> ${row.time} - ${row.route} - ${row.headsign}",
                            color = terminalGreen.copy(alpha = 0.92f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetroPageTitle(title: String, color: Color) {
    Text(
        text = "// $title",
        color = color.copy(alpha = 0.75f),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace
    )
}

@Composable
private fun RetroPanelTitle(title: String, color: Color) {
    Text(
        text = title,
        color = color,
        fontFamily = FontFamily.Monospace,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun RetroInfoText(text: String, color: Color) {
    Text(
        text = text,
        color = color.copy(alpha = 0.8f),
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp
    )
}

@Composable
private fun RetroPanel(
    panelColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, borderColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .background(panelColor)
            .padding(12.dp),
        content = content
    )
}

@Composable
private fun RetroActionLine(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = "> $label",
        color = color,
        fontFamily = FontFamily.Monospace,
        fontSize = 14.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    )
}

@Composable
private fun RetroBigIconButton(icon: String, label: String, color: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = icon, color = color, fontSize = 24.sp)
        Text(
            text = label,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun RetroTransportModeCard(
    modifier: Modifier = Modifier,
    terminalGreen: Color,
    title: String,
    sourceText: String,
    onSourceClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    RetroPanel(
        panelColor = Color(0xFF0A1E0A),
        borderColor = terminalGreen,
        modifier = modifier
    ) {
        Text(
            text = "[ $title ]",
            color = terminalGreen,
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = sourceText,
            color = terminalGreen.copy(alpha = 0.8f),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "> ouvrir l'application",
            color = terminalGreen,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            modifier = Modifier.clickable(onClick = onSourceClick)
        )
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun TransportStatusText(color: Color, text: String) {
    Text(
        text = text,
        color = color.copy(alpha = 0.9f),
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp
    )
}

@Composable
private fun TransportStopHeader(color: Color, stop: GtfsStop) {
    Text(
        text = "> ${stop.name}",
        color = color,
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp
    )
    if (!stop.platformCode.isNullOrBlank()) {
        Text(
            text = "> quai ${stop.platformCode}",
            color = color.copy(alpha = 0.8f),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
    }
}

private fun String.normalizeSearch(): String {
    val normalized = java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD)
        .replace("\\p{Mn}+".toRegex(), "")
        .lowercase(Locale.getDefault())
    return normalized.replace("[^a-z0-9]+".toRegex(), " ").trim()
}

@Composable
private fun RetroMiniButton(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun RetroToggleRow(text: String, checked: Boolean, textColor: Color, onToggle: () -> Unit) {
    val marker = if (checked) "[x]" else "[ ]"
    Text(
        text = "$marker $text",
        color = textColor,
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RetroBottomIconButton(
    icon: String,
    color: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = icon, color = color, fontSize = 20.sp)
    }
}

@Composable
private fun RetroBatteryIndicator(color: Color, level: Float, charging: Boolean) {
    val clampedLevel = level.coerceIn(0f, 1f)
    Column(horizontalAlignment = Alignment.End) {
        Canvas(modifier = Modifier.size(width = 34.dp, height = 16.dp)) {
            val outlineColor = color
            val batteryWidth = size.width * 0.82f
            val batteryHeight = size.height * 0.72f
            val top = (size.height - batteryHeight) / 2f

            drawRect(
                color = outlineColor,
                topLeft = Offset(0f, top),
                size = androidx.compose.ui.geometry.Size(batteryWidth, batteryHeight),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
            )
            drawRect(
                color = outlineColor,
                topLeft = Offset(batteryWidth + 1f, top + batteryHeight * 0.28f),
                size = androidx.compose.ui.geometry.Size(size.width - batteryWidth - 2f, batteryHeight * 0.44f)
            )
            drawRect(
                color = outlineColor,
                topLeft = Offset(2f, top + 2f),
                size = androidx.compose.ui.geometry.Size((batteryWidth - 4f) * clampedLevel, batteryHeight - 4f)
            )
            if (charging) {
                drawLine(
                    color = outlineColor,
                    start = Offset(size.width * 0.42f, top + 2f),
                    end = Offset(size.width * 0.30f, top + batteryHeight * 0.55f),
                    strokeWidth = 2f
                )
                drawLine(
                    color = outlineColor,
                    start = Offset(size.width * 0.30f, top + batteryHeight * 0.55f),
                    end = Offset(size.width * 0.52f, top + batteryHeight * 0.55f),
                    strokeWidth = 2f
                )
                drawLine(
                    color = outlineColor,
                    start = Offset(size.width * 0.52f, top + batteryHeight * 0.55f),
                    end = Offset(size.width * 0.40f, top + batteryHeight - 2f),
                    strokeWidth = 2f
                )
            }
        }
    }
}

@Composable
private fun RetroNetworkIndicator(color: Color, networkState: NetworkUiState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(width = 22.dp, height = 14.dp)) {
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
            when (networkState.mode) {
                NetworkMode.WIFI -> {
                    drawArc(
                        color = color,
                        startAngle = 210f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.08f, size.height * 0.06f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.84f, size.height * 0.84f),
                        style = stroke
                    )
                    drawArc(
                        color = color,
                        startAngle = 215f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.22f, size.height * 0.20f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.56f),
                        style = stroke
                    )
                    drawCircle(color = color, radius = 2f, center = Offset(size.width / 2f, size.height * 0.82f))
                }
                NetworkMode.CELLULAR -> {
                    repeat(4) { index ->
                        val barHeight = size.height * (0.25f + index * 0.16f)
                        val barWidth = 2f
                        val left = size.width * (0.15f + index * 0.18f)
                        drawRect(
                            color = color,
                            topLeft = Offset(left, size.height - barHeight),
                            size = androidx.compose.ui.geometry.Size(barWidth, barHeight)
                        )
                    }
                }
                NetworkMode.OFFLINE -> {
                    drawArc(
                        color = color,
                        startAngle = 210f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.08f, size.height * 0.06f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.84f, size.height * 0.84f),
                        style = stroke
                    )
                    drawLine(
                        color = color,
                        start = Offset(size.width * 0.12f, size.height * 0.15f),
                        end = Offset(size.width * 0.88f, size.height * 0.85f),
                        strokeWidth = 2f
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = networkState.label,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun rememberBatteryState(context: Context): BatteryUiState {
    val state = remember { mutableStateOf(BatteryUiState(level = 1f, isCharging = false)) }

    DisposableEffect(context) {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                state.value = intent.toBatteryUiState()
            }
        }

        state.value = context.registerReceiver(null, filter).toBatteryUiState()
        context.registerReceiver(receiver, filter)

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    return state.value
}

@Composable
private fun rememberNetworkState(context: Context): NetworkUiState {
    val connectivityManager = remember {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    val state = remember { mutableStateOf(connectivityManager.currentNetworkUiState()) }

    DisposableEffect(connectivityManager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                state.value = connectivityManager.currentNetworkUiState()
            }

            override fun onLost(network: android.net.Network) {
                state.value = connectivityManager.currentNetworkUiState()
            }

            override fun onCapabilitiesChanged(network: android.net.Network, networkCapabilities: NetworkCapabilities) {
                state.value = connectivityManager.currentNetworkUiState(networkCapabilities)
            }
        }

        runCatching { connectivityManager.registerDefaultNetworkCallback(callback) }
        state.value = connectivityManager.currentNetworkUiState()

        onDispose {
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
    }

    return state.value
}

private fun ConnectivityManager.currentNetworkUiState(
    capabilities: NetworkCapabilities? = runCatching {
        getNetworkCapabilities(getActiveNetwork())
    }.getOrNull()
): NetworkUiState {
    if (capabilities == null) {
        return NetworkUiState(NetworkMode.OFFLINE, "OFF")
    }

    return when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkUiState(NetworkMode.WIFI, "WiFi")
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkUiState(NetworkMode.CELLULAR, "4G")
        else -> NetworkUiState(NetworkMode.OFFLINE, "OFF")
    }
}

private fun Intent?.toBatteryUiState(): BatteryUiState {
    if (this == null) return BatteryUiState(level = 1f, isCharging = false)

    val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val status = getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    val percent = if (level >= 0 && scale > 0) level.toFloat() / scale.toFloat() else 1f
    return BatteryUiState(level = percent, isCharging = isCharging)
}

@Composable
private fun AnalogClock(color: Color) {
    var calendar by remember { mutableStateOf(Calendar.getInstance()) }

    LaunchedEffect(Unit) {
        while (true) {
            calendar = Calendar.getInstance()
            delay(1000)
        }
    }

    val timeLabel = remember(calendar.timeInMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(calendar.time)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(150.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = min(size.width, size.height) / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    color = color.copy(alpha = 0.25f),
                    radius = radius,
                    center = center
                )

                for (i in 0 until 12) {
                    val angle = Math.toRadians((i * 30f - 90f).toDouble())
                    val outer = Offset(
                        x = center.x + cos(angle).toFloat() * radius * 0.95f,
                        y = center.y + sin(angle).toFloat() * radius * 0.95f
                    )
                    val inner = Offset(
                        x = center.x + cos(angle).toFloat() * radius * 0.82f,
                        y = center.y + sin(angle).toFloat() * radius * 0.82f
                    )
                    drawLine(color = color, start = inner, end = outer, strokeWidth = 3f)
                }

                val seconds = calendar.get(Calendar.SECOND)
                val minutes = calendar.get(Calendar.MINUTE)
                val hour = calendar.get(Calendar.HOUR)

                fun hand(angleDeg: Float, lengthRatio: Float, stroke: Float) {
                    val angle = Math.toRadians((angleDeg - 90f).toDouble())
                    val end = Offset(
                        x = center.x + cos(angle).toFloat() * radius * lengthRatio,
                        y = center.y + sin(angle).toFloat() * radius * lengthRatio
                    )
                    drawLine(color = color, start = center, end = end, strokeWidth = stroke)
                }

                hand(hour * 30f + minutes * 0.5f, 0.5f, 5f)
                hand(minutes * 6f, 0.7f, 3.5f)
                hand(seconds * 6f, 0.82f, 2f)
                drawCircle(color = color, radius = 4f, center = center)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = timeLabel,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp
        )
    }
}

private enum class NetworkMode { WIFI, CELLULAR, OFFLINE }

private data class NetworkUiState(val mode: NetworkMode, val label: String)

private data class BatteryUiState(val level: Float, val isCharging: Boolean)

private data class TodoItem(val title: String, val done: Boolean)
