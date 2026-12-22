package com.sultanfixrs.lingualite.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LinguaLightScheme = lightColorScheme(
    primary = Color(0xFF1B7F5C),
    onPrimary = Color.White,
    secondary = Color(0xFFE67E22),
    background = Color(0xFFFAFBF9),
    onBackground = Color(0xFF141A17),
    surface = Color.White,
    onSurface = Color(0xFF141A17)
)

@Composable
fun LinguaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LinguaLightScheme, content = content)
}
