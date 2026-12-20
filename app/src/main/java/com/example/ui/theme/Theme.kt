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

private val LightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = Color.White,
    primaryContainer = HarborBlue,
    onPrimaryContainer = CrispNavyInk,
    secondary = FlareCoral,
    onSecondary = Color.White,
    secondaryContainer = SoftCoralContainer,
    onSecondaryContainer = CoralInk,
    tertiary = SeafoamTeal,
    onTertiary = Color.White,
    tertiaryContainer = SoftTealContainer,
    onTertiaryContainer = Color(0xFF00201D),
    background = MistBackground,
    onBackground = CrispNavyInk,
    surface = SurfaceWhite,
    onSurface = CrispNavyInk,
    surfaceVariant = SlateVariant,
    onSurfaceVariant = MutedText,
    outline = OutlineHairline,
    outlineVariant = Color(0xFFE4EBF1),
    error = ErrorCrimson,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = LightNavyPrimary,
    onPrimary = Color(0xFF00344F),
    primaryContainer = DeepHarborBlue,
    onPrimaryContainer = HarborBlue,
    secondary = LightCoralSecondary,
    onSecondary = Color(0xFF5D1D0A),
    secondaryContainer = DeepCoralContainer,
    onSecondaryContainer = SoftCoralContainer,
    tertiary = LightTealTertiary,
    onTertiary = Color(0xFF003733),
    tertiaryContainer = DeepTealContainer,
    onTertiaryContainer = SoftTealContainer,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1D3549),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val ObitoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ObitoMarketplaceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ObitoTypography,
        shapes = ObitoShapes,
        content = content
    )
}
