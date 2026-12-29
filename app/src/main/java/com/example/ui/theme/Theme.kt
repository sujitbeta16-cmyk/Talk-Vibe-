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

private val TalkVibeLightScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = OnTealContainer,
    secondary = MarigoldSecondary,
    onSecondary = Color.White,
    secondaryContainer = MarigoldContainer,
    onSecondaryContainer = OnMarigoldContainer,
    tertiary = CoralTertiary,
    onTertiary = Color.White,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = OnCoralContainer,
    background = WarmCreamBackground,
    onBackground = InkDark,
    surface = SoftWhiteSurface,
    onSurface = InkDark,
    surfaceVariant = SandVariant,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceMid,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SandVariant,
    outline = OutlineWarm,
    outlineVariant = OutlineSubtle,
    error = ErrorBerry,
    onError = Color.White,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
)

private val TalkVibeDarkScheme = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkOnTealPrimary,
    primaryContainer = DarkTealContainer,
    onPrimaryContainer = DarkOnTealContainer,
    secondary = DarkMarigold,
    onSecondary = DarkOnMarigold,
    secondaryContainer = DarkMarigoldContainer,
    onSecondaryContainer = MarigoldContainer,
    tertiary = DarkCoral,
    onTertiary = Color(0xFF421006),
    tertiaryContainer = DarkCoralContainer,
    onTertiaryContainer = CoralContainer,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceMid,
    onSurfaceVariant = DarkTextMuted,
    surfaceContainerLowest = Color(0xFF0A1414),
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceMid,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF284242),
    outline = DarkOutline,
    outlineVariant = Color(0xFF253939),
    error = Color(0xFFFF8A92),
    onError = Color(0xFF4F0A11),
    errorContainer = Color(0xFF6B141D),
    onErrorContainer = ErrorContainer,
)

val TalkVibeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun TalkVibeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) TalkVibeDarkScheme else TalkVibeLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TalkVibeTypography,
        shapes = TalkVibeShapes,
        content = content,
    )
}
