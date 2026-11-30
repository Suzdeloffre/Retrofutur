package com.example.retrofutur

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.notifications.NotificationAlertsStore
import kotlinx.coroutines.launch
import java.util.Calendar

class LockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LockScreen(onUnlock = { finish() })
        }
    }
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val terminalGreen = Color(0xFF4CFF4C)
    val panelDark = Color(0xFF0A1E0A)
    val alerts by remember { NotificationAlertsStore.activeAlerts }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(18.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            // top-left icons
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🎵", fontSize = 22.sp, modifier = Modifier.padding(end = 8.dp))
                Text("📷", fontSize = 22.sp)
            }

            // analog clock top-right (simple)
            Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                SimpleAnalogClock(color = terminalGreen)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Notifications panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, terminalGreen.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                .background(panelDark)
                .padding(12.dp)
        ) {
            Text(
                text = "[ ALERTES / NOTIFICATIONS ]",
                color = terminalGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (alerts.isNullOrEmpty()) {
                Text(
                    text = "> no problems today",
                    color = terminalGreen.copy(alpha = 0.9f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
            } else {
                alerts.take(6).forEach { alert ->
                    Text(
                        text = "> $alert",
                        color = terminalGreen.copy(alpha = 0.9f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Neon text
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = "welcome back space cowboy",
                color = Color(0xFFEA3AF0),
                fontFamily = FontFamily.Monospace,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(6.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Rocket area + keypad
        val pin = remember { mutableStateOf("") }
        val requiredPin = "1234"

        // rocket draggable & animation state
        val rocketOffset = remember { Animatable(0f) }
        val smokeAlpha = remember { Animatable(0f) }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // PIN display
                Row {
                    repeat(4) { idx ->
                        val ch = pin.value.getOrNull(idx)?.toString() ?: ""
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .border(1.dp, terminalGreen, RoundedCornerShape(6.dp))
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = ch, color = terminalGreen, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                // rocket (draggable)
                val density = LocalDensity.current
                var dragY by remember { mutableStateOf(0f) }
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(onDrag = { _, dragAmount ->
                                dragY += dragAmount.y
                            }, onDragEnd = {
                                // if dragged sufficiently up and pin correct -> animate unlock
                                if (dragY < -140f && pin.value == requiredPin) {
                                    scope.launch {
                                        smokeAlpha.animateTo(1f, tween(300))
                                        rocketOffset.animateTo(-600f, tween(900))
                                        onUnlock()
                                    }
                                } else {
                                    dragY = 0f
                                }
                            })
                        }, contentAlignment = Alignment.Center
                ) {
                    // smoke
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val cx = size.width / 2f
                        val cy = size.height * 0.8f
                        drawCircle(
                            color = Color.Gray.copy(alpha = smokeAlpha.value * 0.6f),
                            radius = 24f,
                            center = Offset(cx, cy + rocketOffset.value / 6)
                        )
                    }
                    Text(
                        text = "🚀",
                        fontSize = 48.sp,
                        modifier = Modifier
                            .offset { androidx.compose.ui.unit.IntOffset(0, rocketOffset.value.toInt() + dragY.toInt()) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Keypad
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val keys = listOf(
                        listOf("1","2","3"),
                        listOf("4","5","6"),
                        listOf("7","8","9"),
                        listOf("", "0", "⌫")
                    )
                    keys.forEach { row ->
                        Row {
                            row.forEach { key ->
                                Box(modifier = Modifier
                                    .size(72.dp)
                                    .padding(6.dp)
                                    .border(1.dp, terminalGreen, RoundedCornerShape(10.dp))
                                    .background(panelDark)
                                    .clickable {
                                        when (key) {
                                            "" -> {}
                                            "⌫" -> if (pin.value.isNotEmpty()) pin.value = pin.value.dropLast(1)
                                            else -> if (pin.value.length < 4) pin.value += key
                                        }
                                    }, contentAlignment = Alignment.Center) {
                                    Text(text = key, color = terminalGreen, fontSize = 20.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Helper small analog clock used in lock screen
@Composable
fun SimpleAnalogClock(color: Color) {
    val now = remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (true) {
            now.value = Calendar.getInstance()
            kotlinx.coroutines.delay(1000L)
        }
    }
    val hours = now.value.get(Calendar.HOUR)
    val minutes = now.value.get(Calendar.MINUTE)
    val seconds = now.value.get(Calendar.SECOND)

    Canvas(modifier = Modifier.size(72.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(color = color.copy(alpha = 0.08f), radius = size.minDimension / 2f)
        // hour hand
        val hourAngle = ((hours + minutes / 60f) / 12f) * 2f * Math.PI.toFloat() - Math.PI.toFloat() / 2f
        drawLine(color = color, start = Offset(cx, cy), end = Offset(cx + kotlin.math.cos(hourAngle) * 14f, cy + kotlin.math.sin(hourAngle) * 14f), strokeWidth = 3f)
        // minute hand
        val minuteAngle = ((minutes + seconds / 60f) / 60f) * 2f * Math.PI.toFloat() - Math.PI.toFloat() / 2f
        drawLine(color = color, start = Offset(cx, cy), end = Offset(cx + kotlin.math.cos(minuteAngle) * 20f, cy + kotlin.math.sin(minuteAngle) * 20f), strokeWidth = 2f)
    }
}
