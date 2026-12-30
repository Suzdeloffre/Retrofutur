package com.example.retrofutur.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.ui.theme.Laiton

/**
 * Brass panel of the Laiton look: title tab, double brass line, inward corners and rivets.
 * The content gets the area inside the inner line; the panel size comes from [modifier]
 * (or from the content when the height is left free).
 */
@Composable
fun BrassPane(
    title: String,
    modifier: Modifier = Modifier,
    tabWidth: Dp = 100.dp,
    onTitleClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    var titleWidth by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    // The tab follows the title when the font size setting makes it longer
    val tab = maxOf(tabWidth, with(density) { titleWidth.toDp() } + 30.dp)

    Box(modifier.drawBehind { drawBrassFrame(tab.toPx()) }) {
        Box(
            modifier = Modifier
                .height(31.dp)
                .then(if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier)
                .padding(start = 16.dp, end = 12.dp, top = 3.dp),
            contentAlignment = Alignment.TopStart
        ) {
            Text(
                text = title,
                color = Laiton.Brass,
                fontFamily = Laiton.Pixel,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                maxLines = 1,
                modifier = Modifier.onSizeChanged { titleWidth = it.width }
            )
        }
        Box(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 34.dp, bottom = 5.dp)) {
            content()
        }
    }
}

private fun DrawScope.drawBrassFrame(tabWidth: Float) {
    val u = 1.dp.toPx()
    val w = size.width
    val h = size.height
    val tw = tabWidth.coerceAtMost(w - 14 * u)

    val outer = Path().apply {
        moveTo(u, 29 * u); lineTo(u, 12 * u)
        quadraticBezierTo(12 * u, 12 * u, 12 * u, u)
        lineTo(tw - 12 * u, u)
        quadraticBezierTo(tw - 12 * u, 12 * u, tw, 12 * u)
        lineTo(tw, 29 * u); lineTo(w - 12 * u, 29 * u)
        quadraticBezierTo(w - 12 * u, 40 * u, w - u, 40 * u)
        lineTo(w - u, h - 12 * u)
        quadraticBezierTo(w - 12 * u, h - 12 * u, w - 12 * u, h - u)
        lineTo(12 * u, h - u)
        quadraticBezierTo(12 * u, h - 12 * u, u, h - 12 * u)
        close()
    }
    val inner = Path().apply {
        moveTo(5 * u, 33 * u); lineTo(w - 16 * u, 33 * u)
        quadraticBezierTo(w - 15 * u, 43 * u, w - 5 * u, 44 * u)
        lineTo(w - 5 * u, h - 16 * u)
        quadraticBezierTo(w - 15 * u, h - 15 * u, w - 16 * u, h - 5 * u)
        lineTo(16 * u, h - 5 * u)
        quadraticBezierTo(15 * u, h - 15 * u, 5 * u, h - 16 * u)
        close()
    }
    drawPath(outer, Laiton.Panel)
    drawPath(outer, Laiton.Brass, style = Stroke(1.6f * u))
    drawPath(inner, Laiton.Brass.copy(alpha = 0.45f), style = Stroke(u))
    listOf(
        Offset(w - 5 * u, 33 * u),
        Offset(w - 5 * u, h - 5 * u),
        Offset(5 * u, h - 5 * u)
    ).forEach { drawCircle(Laiton.Brass, radius = 2 * u, center = it) }
}
