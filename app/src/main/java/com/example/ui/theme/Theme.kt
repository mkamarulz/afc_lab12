package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class AfcSemanticColors(
    val gateOpen: Color,
    val gateOpenContainer: Color,
    val gateClosed: Color,
    val gateClosedContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val lineBadgeFill: Color,
    val lineBadgeInk: Color
)

private val LightSemanticColors = AfcSemanticColors(
    gateOpen = GateOpenLight,
    gateOpenContainer = GateOpenContainerLight,
    gateClosed = GateClosedLight,
    gateClosedContainer = GateClosedContainerLight,
    warning = WarningAmberLight,
    warningContainer = WarningAmberContainerLight,
    lineBadgeFill = GoldBadgeFill,
    lineBadgeInk = GoldBadgeInk
)

private val DarkSemanticColors = AfcSemanticColors(
    gateOpen = GateOpenDark,
    gateOpenContainer = GateOpenContainerDark,
    gateClosed = GateClosedDark,
    gateClosedContainer = GateClosedContainerDark,
    warning = WarningAmberDark,
    warningContainer = WarningAmberContainerDark,
    lineBadgeFill = GoldBadgeFill,
    lineBadgeInk = GoldBadgeInk
)

val LocalAfcColors = staticCompositionLocalOf { LightSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = GoldSecondary,
    onSecondary = GoldOnSecondary,
    secondaryContainer = GoldSecondaryContainer,
    onSecondaryContainer = GoldOnSecondaryContainer,
    tertiary = SlateBlueTertiary,
    onTertiary = SlateBlueOnTertiary,
    tertiaryContainer = SlateBlueTertiaryContainer,
    onTertiaryContainer = SlateBlueOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

val AfcShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PyAfcTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalAfcColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AfcShapes,
            content = content
        )
    }
}

object AfcTheme {
    val colors: AfcSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAfcColors.current
}
