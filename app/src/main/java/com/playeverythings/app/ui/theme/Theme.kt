package com.playeverythings.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AccentPalette(
    val label: String,
    val primary: Color,
    val secondary: Color
) {
    CYAN("Cyan", Color(0xFF56D8E5), Color(0xFFA8B8FF)),
    VIOLET("Violet Pro", Color(0xFF9D4EDD), Color(0xFFFF4D94)),
    MAGENTA("Magenta Pulse", Color(0xFFFF2E93), Color(0xFF00D2FF)),
    EMERALD("Émeraude", Color(0xFF00E676), Color(0xFF00B0FF)),
    AMBER("Or Cinéma", Color(0xFFFFB300), Color(0xFFFF6D00)),
    CRIMSON("Rouge Studio", Color(0xFFFF3D57), Color(0xFFFF9100))
}

@Composable
fun PlayEverythingsTheme(
    palette: AccentPalette,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = Color(0xFF05070B),
        secondary = palette.secondary,
        background = Color(0xFF101319),
        onBackground = Color(0xFFF3F5FA),
        surface = Color(0xFF192029),
        onSurface = Color(0xFFF3F5FA),
        surfaceVariant = Color(0xFF252D38),
        onSurfaceVariant = Color(0xFF9AA3B8),
        surfaceTint = palette.primary
    )
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
