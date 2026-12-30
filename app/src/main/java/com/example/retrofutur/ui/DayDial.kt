package com.example.retrofutur.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.R
import com.example.retrofutur.wake.DayWindow
import com.example.retrofutur.ui.theme.Laiton
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

const val DIAL_TAG = "day_dial"
const val DIAL_BIRD_TAG = "dial_bird"

/** "réveil 7:00", with the day when it is more than 24 h away, or "pas de réveil". */
fun alarmLabel(triggerMillis: Long?, nowMillis: Long, zone: ZoneId): String {
    if (triggerMillis == null) return "pas de réveil"
    val at = Instant.ofEpochMilli(triggerMillis).atZone(zone)
    val pattern = if (triggerMillis - nowMillis > 24 * 3600_000L) "EEE H:mm" else "H:mm"
    return "réveil " + DateTimeFormatter.ofPattern(pattern, Locale.FRANCE).format(at)
}

/** Hours written around the dial: both ends, then 4 and 12 hours after the start when there is room. */
internal fun dialLabels(window: DayWindow): List<LocalDateTime> {
    val between = listOf(4L, 12L).map(window.start::plusHours)
        // Neither against the end, nor at the top where the magpie flies
        .filter { it <= window.end.minusHours(2) && window.progress(it) !in 0.4f..0.6f }
    return listOf(window.start) + between + window.end
}

/** "8", or "0:30" when it is not a whole hour. */
internal fun dialHour(at: LocalDateTime): String =
    DateTimeFormatter.ofPattern(if (at.minute == 0) "H" else "H:mm").format(at)

// Geometry of the mockup, in units of a 390 wide drawing
private const val WIDTH = 390f
private const val HEIGHT = 264f
private const val CX = 195f
private const val CY = 194f
private const val RADIUS = 118f
private const val BIRD_WIDTH = 88f
private const val BIRD_HEIGHT = BIRD_WIDTH * 360f / 332f
// Position of the lantern inside the picture
private const val LANTERN_X = 0.765f
private const val LANTERN_Y = 0.775f

/** Point of the 240° arc at [t] (0 = start of the day, 1 = its end). */
private fun arcPoint(t: Float, radius: Float): Offset {
    val angle = Math.toRadians((210f - 240f * t).toDouble())
    return Offset(CX + radius * cos(angle).toFloat(), CY - radius * sin(angle).toFloat())
}

/**
 * Gauge of the waking day: arc over [window], the magpie carrying its lantern at the current
 * time, date, clock and next alarm in the middle. Its texts ignore the system font size.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayDial(now: ZonedDateTime, window: DayWindow, alarm: String, onClick: () -> Unit, onDoubleClick: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(WIDTH / HEIGHT)
            .testTag(DIAL_TAG)
            .combinedClickable(
                onClickLabel = "ouvrir l'horloge",
                onDoubleClick = onDoubleClick,
                onClick = onClick
            )
    ) {
        val k = maxWidth.value / WIDTH
        val density = LocalDensity.current
        val progress = window.progress(now.toLocalDateTime())
        val point = arcPoint(progress, RADIUS)

        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
            Canvas(Modifier.fillMaxSize()) { drawDial(progress, window) }

            // Hour labels
            dialLabels(window).forEach { label ->
                val t = window.progress(label)
                var at = arcPoint(t, RADIUS + 25)
                // "0:30" is wider than "23": further from the arc
                val aside = if (label.minute == 0) 6 else 15
                if (t == 0f || t == 1f) at = Offset(at.x + if (t == 0f) -aside else aside, at.y - 22)
                DialText(
                    dialHour(label), 15f, Laiton.Muted, Laiton.Pixel, k,
                    Modifier.offset(((at.x - 20) * k).dp, ((at.y - 10) * k).dp).width((40 * k).dp)
                )
            }

            Column(
                modifier = Modifier.offset((100 * k).dp, (123 * k).dp).width((190 * k).dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DialText(shortDate(now), 15f, Laiton.Muted, Laiton.Body, k)
                DialText(DateTimeFormatter.ofPattern("HH:mm").format(now), 60f, Laiton.Cream, Laiton.Pixel, k)
                DialText(alarm, 15f, Laiton.Brass, Laiton.Body, k)
            }

            // Lantern of the magpie exactly on the point of the gauge. On the right half of the arc
            // the picture is mirrored, so the bird flies outside the dial and never hides the texts.
            val mirrored = progress > 0.5f
            val lanternX = if (mirrored) 1f - LANTERN_X else LANTERN_X
            Image(
                painter = painterResource(R.drawable.pie_petite),
                contentDescription = null,
                modifier = Modifier
                    .offset(
                        ((point.x - BIRD_WIDTH * lanternX) * k).dp,
                        ((point.y - BIRD_HEIGHT * LANTERN_Y) * k).dp
                    )
                    .size((BIRD_WIDTH * k).dp, (BIRD_HEIGHT * k).dp)
                    .testTag(DIAL_BIRD_TAG)
                    .graphicsLayer { scaleX = if (mirrored) -1f else 1f }
            )
        }
    }
}

private fun shortDate(now: ZonedDateTime): String =
    DateTimeFormatter.ofPattern("EEE d MMMM", Locale.FRANCE).format(now)

@Composable
private fun DialText(text: String, size: Float, color: Color, family: FontFamily, k: Float, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = color,
            fontFamily = family,
            fontSize = (size * k).sp,
            lineHeight = (size * 1.15f * k).sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun DrawScope.drawMark(t: Float, major: Boolean, k: Float) {
    val from = arcPoint(t, RADIUS - 17)
    val to = arcPoint(t, RADIUS - if (major) 29 else 24)
    drawLine(
        color = Laiton.Brass,
        start = Offset(from.x * k, from.y * k),
        end = Offset(to.x * k, to.y * k),
        strokeWidth = (if (major) 2f else 1f) * k
    )
}

private fun DrawScope.drawDial(progress: Float, window: DayWindow) {
    val k = size.width / WIDTH
    fun at(p: Offset) = Offset(p.x * k, p.y * k)
    fun arc(radius: Float, color: Color, width: Float, from: Float = 0f, to: Float = 1f) {
        drawArc(
            color = color,
            // Canvas angles go clockwise from 3 o'clock
            startAngle = -210f + 240f * from,
            sweepAngle = 240f * (to - from),
            useCenter = false,
            topLeft = at(Offset(CX - radius, CY - radius)),
            size = Size(2 * radius * k, 2 * radius * k),
            style = Stroke(width * k)
        )
    }
    arc(RADIUS + 9, Laiton.Brass, 1.6f)
    arc(RADIUS - 9, Laiton.Brass, 1.6f)
    arc(RADIUS - 14, Laiton.Brass.copy(alpha = 0.45f), 1f)
    arc(RADIUS, Laiton.Track, 15f)
    if (progress > 0f) arc(RADIUS, Laiton.Coral, 9f, 0f, progress)

    // One mark every half hour, a long one every 4 hours and at the end
    var mark = window.start
    var index = 0
    while (mark <= window.end) {
        drawMark(window.progress(mark), major = index % 8 == 0 || mark == window.end, k)
        mark = mark.plusMinutes(30)
        index++
    }

    // Halo behind the lantern
    val lantern = at(arcPoint(progress, RADIUS))
    drawCircle(Laiton.Ink, radius = 21 * k, center = lantern)
    drawCircle(Laiton.Brass.copy(alpha = 0.22f), radius = 21 * k, center = lantern)
}
