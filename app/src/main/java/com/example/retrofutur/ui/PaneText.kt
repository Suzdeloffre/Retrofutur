package com.example.retrofutur.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retrofutur.ui.theme.Laiton

/** Muted information inside a panel. */
@Composable
fun PaneNote(text: String, small: Boolean = false) {
    Text(
        text = text,
        color = Laiton.Muted,
        fontFamily = Laiton.Body,
        fontSize = if (small) 13.sp else 15.sp,
        lineHeight = if (small) 18.sp else 20.sp,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

/** Tappable line of a panel or of a screen, 40 dp high at least. */
@Composable
fun PaneLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.heightIn(min = 40.dp).clickable(onClick = onClick), contentAlignment = Alignment.CenterStart) {
        Text(
            text = text,
            color = Laiton.Brass,
            fontFamily = Laiton.Body,
            fontSize = 16.sp,
            textDecoration = TextDecoration.Underline
        )
    }
}
