package com.example.retrofutur.suzette

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.retrofutur.ui.theme.Laiton

const val SUZETTE_ENVELOPE_TAG = "suzette_envelope"

/**
 * Small animated envelope with a wax seal, in brass lines.
 * It rocks gently and the seal pulses; tap = open The Suzette Time.
 */
@Composable
fun SuzetteEnvelope(onClick: () -> Unit, modifier: Modifier = Modifier) {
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

    Box(
        modifier = modifier
            .size(52.dp, 44.dp)
            .testTag(SUZETTE_ENVELOPE_TAG)
            .semantics { contentDescription = "Courrier : The Suzette Time" }
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(40.dp, 28.dp).rotate(rock)) {
            val w = size.width
            val h = size.height
            val u = 1.dp.toPx()
            val stroke = Stroke(width = 1.4f * u)
            val corner = CornerRadius(3 * u)
            drawRoundRect(Laiton.Panel, cornerRadius = corner)
            drawRoundRect(Laiton.Brass, cornerRadius = corner, style = stroke)
            // flap: V from the top corners to the centre
            val flap = Path().apply { moveTo(0f, 0f); lineTo(w / 2, h * 0.58f); lineTo(w, 0f) }
            drawPath(flap, Laiton.Brass, style = stroke)
            val seal = Offset(w / 2, h * 0.58f)
            drawCircle(Laiton.Coral, radius = 5 * u * pulse, center = seal)
            drawCircle(Laiton.Ink, radius = 2 * u * pulse, center = seal, style = Stroke(u))
        }
    }
}
