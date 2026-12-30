package com.example.retrofutur.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.retrofutur.ui.theme.Laiton
import kotlinx.coroutines.launch

const val MORE_BELOW_TAG = "more_below"
const val MORE_BELOW_DESCRIPTION = "Il y a d'autres éléments plus bas"

/**
 * Fixed-size scrolling column: the surrounding panel never grows, the content scrolls inside it.
 * A small inverted brass triangle shows that something is left below; tapping it scrolls one page.
 * [modifier] must give a bounded height.
 */
@Composable
fun ScrollHintColumn(
    modifier: Modifier = Modifier,
    state: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    var viewport by remember { mutableStateOf(0) }
    // maxValue is Int.MAX_VALUE until the first measure
    val moreBelow by remember(state) {
        derivedStateOf { state.maxValue != Int.MAX_VALUE && state.value < state.maxValue }
    }

    Box(modifier.onSizeChanged { viewport = it.height }) {
        Column(Modifier.fillMaxSize().verticalScroll(state), content = content)
        if (moreBelow) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Laiton.Panel)))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(width = 56.dp, height = 24.dp)
                    .testTag(MORE_BELOW_TAG)
                    .semantics { contentDescription = MORE_BELOW_DESCRIPTION }
                    .clickable { scope.launch { state.animateScrollBy(viewport * 0.85f) } },
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(Modifier.size(width = 16.dp, height = 10.dp)) {
                    val triangle = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width / 2, size.height)
                        close()
                    }
                    drawPath(triangle, Laiton.Brass)
                }
            }
        }
    }
}
