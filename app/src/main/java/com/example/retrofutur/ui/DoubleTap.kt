package com.example.retrofutur.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Double tap anywhere that is not a button, to lock the screen without the power key.
 * Buttons, messages and tasks consume their own taps, so they never lock by accident.
 */
@Composable
fun Modifier.onDoubleTap(action: () -> Unit): Modifier {
    val current by rememberUpdatedState(action)
    return pointerInput(Unit) { detectTapGestures(onDoubleTap = { current() }) }
}
