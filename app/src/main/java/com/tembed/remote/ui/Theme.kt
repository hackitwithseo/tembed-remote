package com.tembed.remote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

val Ink = Color(0xFF05070E)
val SurfaceDark = Color(0xFF0D1424)
val SurfaceHi = Color(0xFF131C31)
val Line = Color(0xFF24314C)
val TextMain = Color(0xFFEAF1FF)
val TextDim = Color(0xFF8CA0C4)
val Cyan = Color(0xFF35E6F2)
val Violet = Color(0xFF8B7BFF)
val Good = Color(0xFF3DDC97)
val Warn = Color(0xFFFFC857)
val Bad = Color(0xFFFF5470)
val Mono = FontFamily.Monospace

private val scheme = darkColorScheme(
    primary = Cyan,
    onPrimary = Ink,
    secondary = Violet,
    onSecondary = Ink,
    background = Ink,
    onBackground = TextMain,
    surface = SurfaceDark,
    onSurface = TextMain,
    surfaceVariant = SurfaceHi,
    onSurfaceVariant = TextDim,
    outline = Line,
    error = Bad,
    onError = Ink,
)

@Composable
fun TembedTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
