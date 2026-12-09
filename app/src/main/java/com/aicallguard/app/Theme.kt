package com.aicallguard.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFFF4F7FB)
val CardBg = Color.White
val Ink = Color(0xFF0F172A)
val Muted = Color(0xFF64748B)
val Faint = Color(0xFF94A3B8)
val Line = Color(0xFFE2E8F0)
val Chip = Color(0xFFE8EDF4)
val Accent = Color(0xFF0F9D8A)
val AccentSoft = Color(0xFFE1F5F2)
val Violet = Color(0xFF6D5BD0)
val Green = Color(0xFF16A34A)
val Danger = Color(0xFFE11D48)
val Amber = Color(0xFFD99A00)

@Composable
fun GuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            secondary = Violet,
            background = Bg,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink,
            surfaceVariant = Chip,
            onSurfaceVariant = Muted,
            outline = Line,
            error = Danger
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Bg, contentColor = Ink, content = content)
    }
}
