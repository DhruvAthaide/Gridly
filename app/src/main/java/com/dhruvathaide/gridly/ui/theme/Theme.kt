package com.dhruvathaide.gridly.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The accent saved in settings, as "RRGGBB"; also used for OpenF1 team colours. */
fun colorFromHex(hex: String?, ifUnreadable: Color): Color {
    val value: Long = hex?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16) ?: return ifUnreadable
    return Color(0xFF000000 or value)
}

/** Black or white, whichever reads better on [background]. */
fun contentColorOn(background: Color): Color =
    if (background.luminance() > 0.3f) Color.Black else Color.White

/** The app is dark only: it is designed around timing screens and team colours. */
@Composable
fun GridlyTheme(accent: Color, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            onPrimary = contentColorOn(accent),
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = TextPrimary,
            secondary = CyberCyan,
            onSecondary = Color.Black,
            secondaryContainer = SurfaceHighlight,
            onSecondaryContainer = TextPrimary,
            tertiary = SafetyYellow,
            onTertiary = Color.Black,
            background = DarkAsphalt,
            onBackground = TextPrimary,
            surface = DarkAsphalt,
            onSurface = TextPrimary,
            surfaceVariant = SurfaceElevated,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = DarkAsphalt,
            surfaceContainerLow = CarbonFiber,
            surfaceContainer = CarbonFiber,
            surfaceContainerHigh = SurfaceElevated,
            surfaceContainerHighest = SurfaceHighlight,
            outline = BorderMedium,
            outlineVariant = BorderSubtle
        ),
        typography = F1Typography,
        content = content
    )
}
