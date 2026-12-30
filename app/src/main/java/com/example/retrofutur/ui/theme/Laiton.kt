package com.example.retrofutur.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.retrofutur.R

/** "Laiton" look of version 3: dusk colours, brass lines. The only place where colours and fonts are defined. */
object Laiton {
    val Ink = Color(0xFF1A132B)        // background
    val Panel = Color(0xFF241A3A)
    val Track = Color(0xFF35284F)      // empty part of the gauge
    val Cream = Color(0xFFF3E9D2)      // text
    val Brass = Color(0xFFD9B36A)      // lines, titles
    val Coral = Color(0xFFFF9D86)      // the only bright accent: now / next / who writes
    val Muted = Color(0xFFB3A4C4)      // secondary text
    val Lantern = Color(0xFFFFD980)

    /** Pixel font: hours and titles only. */
    val Pixel = FontFamily(Font(R.font.dotgothic16_latin))
    /** Everything that is read. */
    val Body = FontFamily(
        Font(R.font.plex_condensed_regular, FontWeight.Normal),
        Font(R.font.plex_condensed_semibold, FontWeight.SemiBold)
    )
}
