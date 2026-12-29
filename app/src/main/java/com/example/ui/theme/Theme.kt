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

private val DhiigHelLightColors = lightColorScheme(
    primary = MedicalRed,
    onPrimary = BrandWhite,
    primaryContainer = MedicalRedSoft,
    onPrimaryContainer = MedicalRedDark,
    secondary = MedicalRedDark,
    onSecondary = BrandWhite,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = DarkText,
    tertiary = SuccessGreen,
    onTertiary = BrandWhite,
    tertiaryContainer = SuccessGreenContainer,
    onTertiaryContainer = Color(0xFF0D4D1C),
    background = LightSurfaceBg,
    onBackground = DarkText,
    surface = LightCardSurface,
    onSurface = DarkText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedText,
    surfaceContainerLowest = BrandWhite,
    surfaceContainerLow = Color(0xFFFAFAFC),
    surfaceContainer = LightSurfaceBg,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFE1E5EA),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = Color(0xFFB3261E),
    onError = BrandWhite,
    errorContainer = CriticalRedBg,
    onErrorContainer = MedicalRedDeep,
)

private val DhiigHelDarkColors = darkColorScheme(
    primary = Color(0xFFFF5A5F),
    onPrimary = Color(0xFF3E0005),
    primaryContainer = MedicalRedSoftDark,
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = Color(0xFFFF8A8D),
    onSecondary = Color(0xFF47060B),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF063A17),
    tertiaryContainer = SuccessGreenContainerDark,
    onTertiaryContainer = Color(0xFFBDF5CB),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = Color(0xFF0E0F12),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceHigh,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF343942),
    outline = DarkOutline,
    outlineVariant = Color(0xFF2E3239),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = CriticalRedBgDark,
    onErrorContainer = Color(0xFFFFDAD6),
)

val DhiigHelShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DhiigHelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DhiigHelDarkColors else DhiigHelLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DhiigHelTypography,
        shapes = DhiigHelShapes,
        content = content
    )
}
