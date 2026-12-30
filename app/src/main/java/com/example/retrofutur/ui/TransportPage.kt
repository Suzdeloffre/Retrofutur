package com.example.retrofutur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.example.retrofutur.ui.theme.Laiton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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
private val FROM_BELFORT_COLOR = Laiton.Brass
private val FROM_BESANCON_COLOR = Laiton.Cream
private val CANCELED_COLOR = Laiton.Coral

/** TRANSPORT page, wired to its view model. */
@Composable
fun TransportPage(state: TransportUiState, vm: TransportViewModel, onOpenTrain: (TrainRowUi) -> Unit) {
    var pickerFor by remember { mutableStateOf<BusNetworkId?>(null) }
    TransportContent(
        state = state,
        onToggleSection = vm::toggleSection,
        onToggleStop = vm::toggleStop,
        onAddStop = { pickerFor = it },
        onOpenTrain = onOpenTrain
    )
    pickerFor?.let { network ->
        StopPickerDialog(network, vm, onDismiss = { pickerFor = null })
    }
}

/**
 * Filter buttons (train / Belfort / Besançon), then one panel per visible section.
 * The bus panels share the remaining height; their lines scroll inside them.
 */
@Composable
fun TransportContent(
    state: TransportUiState,
    onToggleSection: (String) -> Unit,
    onToggleStop: (BusNetworkId, String) -> Unit,
    onAddStop: (BusNetworkId) -> Unit,
    onOpenTrain: (TrainRowUi) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterButton("Train", "TRAIN" in state.visibleSections, Modifier.weight(1f)) { onToggleSection("TRAIN") }
            state.buses.forEach { bus ->
                FilterButton(cityName(bus), bus.network.id.name in state.visibleSections, Modifier.weight(1f)) {
                    onToggleSection(bus.network.id.name)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        val visibleBuses = state.buses.filter { it.network.id.name in state.visibleSections }
        if ("TRAIN" in state.visibleSections) {
            BrassPane("train", Modifier.fillMaxWidth(), tabWidth = 100.dp) {
                Column(Modifier.padding(horizontal = 6.dp)) { TrainBoard(state.train, onOpenTrain) }
            }
            Spacer(Modifier.height(10.dp))
        }
        visibleBuses.forEachIndexed { index, bus ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            BrassPane(cityName(bus), Modifier.fillMaxWidth().weight(1f), tabWidth = 112.dp) {
                BusBoard(bus, onToggleStop = { onToggleStop(bus.network.id, it) }, onAddStop = { onAddStop(bus.network.id) })
            }
        }
        if (visibleBuses.isEmpty()) Spacer(Modifier.weight(1f))
    }
}

/** "BESANÇON" -> "Besançon". */
private fun cityName(bus: BusUiState) = bus.network.label.lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun Label(
    text: String,
    color: Color = Laiton.Cream,
    size: Int = 14,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    decoration: TextDecoration? = null
) {
    Text(
        text = text,
        color = color,
        fontFamily = Laiton.Body,
        fontSize = size.sp,
        lineHeight = (size + 4).sp,
        fontWeight = weight,
        textDecoration = decoration,
        modifier = modifier
    )
}

@Composable
private fun TrainBoard(train: TrainUiState, onOpenTrain: (TrainRowUi) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Label("Besançon ↔ Belfort", size = 16, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        train.realtimeStatus?.let { Label(it, Laiton.Muted, 13) }
    }
    Spacer(Modifier.height(2.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Label("depuis Belfort", FROM_BELFORT_COLOR, 13)
        Label("depuis Besançon", FROM_BESANCON_COLOR, 13)
    }
    Spacer(Modifier.height(4.dp))
    when {
        train.isLoading && train.rows.isEmpty() -> PaneNote("Chargement des horaires SNCF…")
        train.error != null -> PaneNote("SNCF : ${train.error}")
        train.rows.isEmpty() -> PaneNote("Plus de train aujourd'hui")
        else -> train.rows.forEach { row -> TrainRow(row, onOpenTrain) }
    }
}

/** One train: next one highlighted (frame + bold), colour = departure station, tap = SNCF Connect. */
@Composable
private fun TrainRow(row: TrainRowUi, onOpen: (TrainRowUi) -> Unit) {
    val color = if (row.fromBelfort) FROM_BELFORT_COLOR else FROM_BESANCON_COLOR
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .then(if (row.isNext) Modifier.background(color.copy(alpha = 0.12f)).border(1.dp, color, shape) else Modifier)
            .clickable { onOpen(row) }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Label(
            "${row.departureTime} ${row.fromName} → ${row.toName} ${row.arrivalTime}",
            color = if (row.canceled) CANCELED_COLOR else color,
            size = 15,
            weight = if (row.isNext) FontWeight.SemiBold else FontWeight.Normal,
            decoration = if (row.canceled) TextDecoration.LineThrough else null
        )
        if (row.countdown.isNotEmpty() || row.realtime != null) Row {
            Label(row.countdown, Laiton.Muted, 13)
            row.realtime?.let {
                Spacer(Modifier.width(10.dp))
                Label(
                    it,
                    color = if (row.delayed || row.canceled) CANCELED_COLOR else Laiton.Muted,
                    size = 13,
                    weight = if (row.delayed || row.canceled) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun BusBoard(bus: BusUiState, onToggleStop: (String) -> Unit, onAddStop: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
        // Stop filter: one chip per followed stop (tap = show / hide), "+" = choose stops
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Chip("+ arrêts", false, onAddStop)
            bus.stops.forEach { stop -> Chip(stop.name, stop.shown) { onToggleStop(stop.name) } }
        }
        Spacer(Modifier.height(6.dp))
        ScrollHintColumn(Modifier.fillMaxWidth().weight(1f)) {
            when {
                bus.isLoading && bus.rows.isEmpty() -> PaneNote("Chargement des horaires…")
                bus.error != null -> PaneNote(bus.error)
                bus.stops.isEmpty() -> PaneNote("Aucun arrêt suivi : touche « + arrêts ».")
                bus.rows.isEmpty() -> PaneNote("Rien dans l'heure")
                // Stop first and direction last, time and countdown in between
                else -> bus.rows.forEach { r ->
                    Label(
                        "${r.stopName} · ${r.time} · ${r.countdown} · ${lineLabel(r.route)} → ${r.headsign}",
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
            }
        }
    }
}

/** Search a stop by name and follow / unfollow it. */
@Composable
private fun StopPickerDialog(network: BusNetworkId, vm: TransportViewModel, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<String>()) }
    var version by remember { mutableStateOf(0) } // refresh the marks after a change
    LaunchedEffect(query, version) { results = vm.searchStops(network, query) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .background(Laiton.Panel, RoundedCornerShape(6.dp))
                .border(1.6.dp, Laiton.Brass, RoundedCornerShape(6.dp))
                .padding(16.dp)
        ) {
            Text("arrêts suivis", color = Laiton.Brass, fontFamily = Laiton.Pixel, fontSize = 16.sp)
            Spacer(Modifier.height(10.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Laiton.Cream, fontFamily = Laiton.Body, fontSize = 16.sp),
                cursorBrush = SolidColor(Laiton.Brass),
                modifier = Modifier.fillMaxWidth().border(1.dp, Laiton.Brass.copy(alpha = 0.5f), RoundedCornerShape(4.dp)).padding(10.dp),
                decorationBox = { inner ->
                    if (query.isEmpty()) Label("Rechercher un arrêt…", Laiton.Muted, 16)
                    inner()
                }
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                items(results) { name ->
                    val followed = vm.isFollowed(network, name)
                    Label(
                        text = if (followed) "$name  ·  suivi" else name,
                        color = if (followed) Laiton.Coral else Laiton.Cream,
                        size = 16,
                        modifier = Modifier.fillMaxWidth().clickable {
                            vm.setFollowed(network, name, !followed)
                            version++
                        }.padding(vertical = 9.dp)
                    )
                }
            }
            PaneLink("Fermer", onDismiss, Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun FilterButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .border(1.4.dp, Laiton.Brass.copy(alpha = if (selected) 1f else 0.35f), shape)
            .background(if (selected) Laiton.Panel else Color.Transparent)
            .clickable(onClick = onClick)
    ) {
        Label(label, if (selected) Laiton.Cream else Laiton.Muted, 16)
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Label(
        text = label,
        color = if (selected) Laiton.Cream else Laiton.Muted,
        modifier = Modifier
            .clip(shape)
            .border(1.dp, Laiton.Brass.copy(alpha = if (selected) 0.9f else 0.35f), shape)
            .background(if (selected) Laiton.Track else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/** "2" → "L2"; names that already have letters (Ginko "L5", "T1") stay as they are. */
private fun lineLabel(route: String) = if (route.firstOrNull()?.isDigit() == true) "L$route" else route
