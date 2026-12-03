package com.example.retrofutur.suzette

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val SUZETTE_ENVELOPE_TAG = "suzette_envelope"

/**
 * Small animated envelope with a wax seal, drawn in the terminal-green style of the launcher.
 * It rocks gently and the seal pulses; tap = open The Suzette Time.
 */
@Composable
fun SuzetteEnvelope(terminalGreen: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "suzette-envelope")
    val rock by transition.animateFloat(
        initialValue = -4f, targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "rock"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.9f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val wax = Color(0xFFC62828)

    Column(
        modifier = modifier
            .testTag(SUZETTE_ENVELOPE_TAG)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.width(64.dp).height(46.dp).rotate(rock)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = 2.5f)
            drawRoundRect(terminalGreen.copy(alpha = 0.12f), Offset.Zero, Size(w, h), CornerRadius(6f))
            drawRoundRect(terminalGreen, Offset.Zero, Size(w, h), CornerRadius(6f), stroke)
            // flap: V from the top corners to the centre
            val flap = Path().apply {
                moveTo(0f, 0f); lineTo(w / 2, h * 0.58f); lineTo(w, 0f)
            }
            drawPath(flap, terminalGreen, style = stroke)
            // wax seal
            val centre = Offset(w / 2, h * 0.58f)
            drawCircle(wax, radius = 9f * pulse, center = centre)
            drawCircle(Color(0xFFFF8A80), radius = 9f * pulse, center = centre, style = Stroke(width = 1.5f))
            drawCircle(Color(0xFF8E0000), radius = 4f * pulse, center = centre)
        }
        Text(
            text = "COURRIER",
            color = terminalGreen,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
