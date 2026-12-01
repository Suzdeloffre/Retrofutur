package com.example.retrofutur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.retrofutur.transport.BusNetworkId
import com.example.retrofutur.transport.BusUiState
import com.example.retrofutur.transport.TrainRowUi
import com.example.retrofutur.transport.TrainUiState
import com.example.retrofutur.transport.TransportUiState
import com.example.retrofutur.transport.TransportViewModel

/** Trains leaving from Belfort / from Besançon get their own colour. */
val FROM_BELFORT_COLOR = Color(0xFF7FE7FF)
val FROM_BESANCON_COLOR = Color(0xFFFFC857)
private val CANCELED_COLOR = Color(0xFFFF6B6B)

/**
 * TRANSPORT page: filter buttons (train / Belfort / Besançon), then one panel per visible section.
 * No scroll: the bus panels share the remaining height and are clipped.
 */
@Composable
fun ColumnScope.TransportPage(
    green: Color,
    panelDark: Color,
    state: TransportUiState,
    vm: TransportViewModel,
    onOpenTrain: (TrainRowUi) -> Unit,
) {
    var pickerFor by remember { mutableStateOf<BusNetworkId?>(null) }

    Text("// TRANSPORT", color = green.copy(alpha = 0.75f), fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    Spacer(Modifier.height(8.dp))

    // Filter icon buttons
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        FilterButton("🚆", "TRAIN", "TRAIN" in state.visibleSections, green, Modifier.weight(1f)) { vm.toggleSection("TRAIN") }
        state.buses.forEach { bus ->
            FilterButton(bus.network.icon, bus.network.label, bus.network.id.name in state.visibleSections, green, Modifier.weight(1f)) {
                vm.toggleSection(bus.network.id.name)
            }
        }
    }
    Spacer(Modifier.height(10.dp))

    if ("TRAIN" in state.visibleSections) {
        TransportPanel(panelDark, green, Modifier.fillMaxWidth()) { TrainBoard(green, state.train, onOpenTrain) }
        Spacer(Modifier.height(10.dp))
    }

    val visibleBuses = state.buses.filter { it.network.id.name in state.visibleSections }
    visibleBuses.forEachIndexed { index, bus ->
        if (index > 0) Spacer(Modifier.height(10.dp))
        TransportPanel(panelDark, green, Modifier.fillMaxWidth().weight(1f)) {
            BusBoard(green, bus, onToggleStop = { vm.toggleStop(bus.network.id, it) }, onAddStop = { pickerFor = bus.network.id })
        }
    }
    if (visibleBuses.isEmpty()) Spacer(Modifier.weight(1f))

    pickerFor?.let { network ->
        StopPickerDialog(green, panelDark, network, vm, onDismiss = { pickerFor = null })
    }
}

@Composable
private fun TrainBoard(green: Color, train: TrainUiState, onOpenTrain: (TrainRowUi) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("[ TRAIN ] Besançon ↔ Belfort", color = green, fontFamily = FontFamily.Monospace, fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        train.realtimeStatus?.let { Text(it, color = green.copy(alpha = 0.5f), fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
    }
    Spacer(Modifier.height(4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("■ depuis Belfort", color = FROM_BELFORT_COLOR, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        Text("■ depuis Besançon", color = FROM_BESANCON_COLOR, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    }
    Spacer(Modifier.height(6.dp))
    when {
        train.isLoading && train.rows.isEmpty() -> InfoLine(green, "> chargement des horaires SNCF...")
        train.error != null -> InfoLine(green, "> SNCF : ${train.error}")
        train.rows.isEmpty() -> InfoLine(green, "> plus de train aujourd'hui")
        else -> train.rows.forEach { row -> TrainRow(row, onOpenTrain) }
    }
}

/** One train: next one highlighted (frame + bold), colour = departure station, tap = SNCF Connect. */
@Composable
private fun TrainRow(row: TrainRowUi, onOpen: (TrainRowUi) -> Unit) {
    val color = if (row.fromBelfort) FROM_BELFORT_COLOR else FROM_BESANCON_COLOR
    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .then(if (row.isNext) Modifier.background(color.copy(alpha = 0.14f)).border(1.dp, color, shape) else Modifier)
            .clickable { onOpen(row) }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = (if (row.isNext) "▶ " else "  ") + "${row.departureTime} ${row.fromName} → ${row.toName} ${row.arrivalTime}",
                color = if (row.canceled) CANCELED_COLOR else color,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = if (row.isNext) FontWeight.Bold else FontWeight.Normal,
                textDecoration = if (row.canceled) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Row {
            Text("   ${row.countdown}", color = color.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            row.realtime?.let {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = it,
                    color = when {
                        row.canceled -> CANCELED_COLOR
                        row.delayed -> CANCELED_COLOR.copy(alpha = 0.9f)
                        else -> color.copy(alpha = 0.6f)
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = if (row.delayed || row.canceled) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun BusBoard(green: Color, bus: BusUiState, onToggleStop: (String) -> Unit, onAddStop: () -> Unit) {
    Text("[ ${bus.network.icon} ${bus.network.label} ]", color = green, fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    // Stop filter: one chip per followed stop (tap = show / hide), "+" = choose stops
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        bus.stops.forEach { stop -> Chip(stop.name, stop.shown, green) { onToggleStop(stop.name) } }
        Chip("＋ arrêts", false, green, onAddStop)
    }
    Spacer(Modifier.height(6.dp))
    when {
        bus.isLoading && bus.rows.isEmpty() -> InfoLine(green, "> chargement ${bus.network.label.lowercase()}...")
        bus.error != null -> InfoLine(green, "> ${bus.error}")
        bus.stops.isEmpty() -> InfoLine(green, "> aucun arrêt suivi : ＋ arrêts")
        bus.rows.isEmpty() -> InfoLine(green, "> rien dans l'heure")
        // Stop first and bus last (the two most important pieces), time + countdown in between.
        // FitColumn shows only the lines that fit entirely (no half-cut line at the bottom).
        else -> FitColumn { bus.rows.forEach { r ->
            Text(
                text = "> ${r.stopName} - ${r.time} - ${r.countdown} - ${lineLabel(r.route)} → ${r.headsign}",
                color = green.copy(alpha = 0.92f),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                // long Besançon names: wrap instead of cutting the direction of the bus
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        } }
    }
}

/** Search a stop by name and follow / unfollow it. */
@Composable
private fun StopPickerDialog(green: Color, panelDark: Color, network: BusNetworkId, vm: TransportViewModel, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<String>()) }
    var version by remember { mutableStateOf(0) } // refresh the [x] marks after a change
    LaunchedEffect(query, version) { results = vm.searchStops(network, query) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, green.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                .background(panelDark)
                .padding(16.dp)
        ) {
            Text("[ ARRÊTS SUIVIS ]", color = green, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = green, fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                cursorBrush = SolidColor(green),
                modifier = Modifier.fillMaxWidth().border(1.dp, green.copy(alpha = 0.5f), RoundedCornerShape(6.dp)).padding(8.dp),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("> rechercher un arrêt...", color = green.copy(alpha = 0.4f), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    inner()
                }
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                items(results) { name ->
                    val followed = vm.isFollowed(network, name)
                    Text(
                        text = (if (followed) "[x] " else "[ ] ") + name,
                        color = green.copy(alpha = if (followed) 1f else 0.8f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().clickable {
                            vm.setFollowed(network, name, !followed)
                            version++
                        }.padding(vertical = 6.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("> FERMER", color = green, fontFamily = FontFamily.Monospace, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.End).clickable(onClick = onDismiss).padding(4.dp))
        }
    }
}

@Composable
private fun FilterButton(icon: String, label: String, selected: Boolean, green: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(shape)
            .border(1.dp, green.copy(alpha = if (selected) 0.9f else 0.3f), shape)
            .background(if (selected) green.copy(alpha = 0.15f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Text(icon, fontSize = 18.sp)
        Text(label, color = green.copy(alpha = if (selected) 1f else 0.45f), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, green: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text = label,
        color = green.copy(alpha = if (selected) 1f else 0.55f),
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        modifier = Modifier
            .clip(shape)
            .border(1.dp, green.copy(alpha = if (selected) 0.8f else 0.3f), shape)
            .background(if (selected) green.copy(alpha = 0.15f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** Vertical list that only places the children that fit entirely in the available height. */
@Composable
private fun FitColumn(content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val visible = ArrayList<androidx.compose.ui.layout.Placeable>()
        var used = 0
        for (p in placeables) {
            if (constraints.hasBoundedHeight && used + p.height > constraints.maxHeight) break
            visible += p
            used += p.height
        }
        layout(constraints.maxWidth, used) {
            var y = 0
            visible.forEach { it.placeRelative(0, y); y += it.height }
        }
    }
}

/** "2" → "L2"; names that already have letters (Ginko "L5", "T1") stay as they are. */
private fun lineLabel(route: String) = if (route.firstOrNull()?.isDigit() == true) "L$route" else route

@Composable
private fun InfoLine(green: Color, text: String) {
    Text(text, color = green.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
}

@Composable
private fun TransportPanel(panelColor: Color, border: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, border.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .background(panelColor)
            .padding(12.dp),
        content = content
    )
}
