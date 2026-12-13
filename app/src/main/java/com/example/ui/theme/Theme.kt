package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = MusafirRedBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7F1D1D),
    onPrimaryContainer = Color(0xFFFEE2E2),
    secondary = HighwayBlueBright,
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = BengalGreenBright,
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color(0xFFDCFCE7),
    background = AsphaltDarkBg,
    onBackground = AsphaltDarkOnSurface,
    surface = AsphaltDarkSurface,
    onSurface = AsphaltDarkOnSurface,
    surfaceVariant = AsphaltDarkSurfaceVariant,
    onSurfaceVariant = AsphaltDarkMuted,
    outline = AsphaltOutlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = MusafirRed,
    onPrimary = Color.White,
    primaryContainer = MusafirRedContainer,
    onPrimaryContainer = MusafirOnRedContainer,
    secondary = HighwayBlue,
    onSecondary = Color.White,
    secondaryContainer = HighwayBlueContainer,
    onSecondaryContainer = HighwayOnBlueContainer,
    tertiary = BengalGreen,
    onTertiary = Color.White,
    tertiaryContainer = BengalGreenContainer,
    onTertiaryContainer = BengalOnGreenContainer,
    background = AsphaltLightBg,
    onBackground = AsphaltLightOnSurface,
    surface = AsphaltLightSurface,
    onSurface = AsphaltLightOnSurface,
    surfaceVariant = AsphaltLightSurfaceVariant,
    onSurfaceVariant = AsphaltLightMuted,
    outline = AsphaltOutlineLight
)

val MusafirShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MusafirBikersTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = MusafirShapes,
        content = content
    )
}
