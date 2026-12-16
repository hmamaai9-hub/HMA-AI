package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class HmaExtendedColors(
    val isDark: Boolean,
    val floatingNavBg: Color,
    val floatingNavActivePill: Color,
    val floatingNavActiveText: Color,
    val floatingNavInactiveText: Color,
    val brandAccent: Color,
    val brandDeep: Color,
    val brandSecondary: Color,
    val softAccentBg: Color,
    val inputPillBg: Color,
    val cardSurface: Color,
    val neutralPillBg: Color,
    val cardBorder: Color,
    val successInk: Color,
    val successSoftBg: Color,
    val telemetryAccent: Color
)

val LocalHmaColors = staticCompositionLocalOf {
    HmaExtendedColors(
        isDark = false,
        floatingNavBg = FloatingNavLightMode,
        floatingNavActivePill = CoralPrimary,
        floatingNavActiveText = Color.White,
        floatingNavInactiveText = Color(0xFFB5ACA4),
        brandAccent = CoralPrimary,
        brandDeep = CoralDeep,
        brandSecondary = CoralMuted,
        softAccentBg = CoralSoft,
        inputPillBg = LightElevated,
        cardSurface = LightSurface,
        neutralPillBg = LightNeutralPill,
        cardBorder = LightBorder,
        successInk = EmeraldSuccess,
        successSoftBg = EmeraldSoftLight,
        telemetryAccent = WarmAmber
    )
}

private val HmaLightColorScheme = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralSoft,
    onPrimaryContainer = CoralDeep,
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = LightElevated,
    onSecondaryContainer = LightTextPrimary,
    tertiary = NeonPurple,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = Color(0xFFD6CEC4),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val HmaDarkColorScheme = darkColorScheme(
    primary = CoralDarkTheme,
    onPrimary = Color.White,
    primaryContainer = CoralSoftDark,
    onPrimaryContainer = CoralDarkTheme,
    secondary = ElectricCyan,
    onSecondary = DarkBackground,
    secondaryContainer = ElectricCyanContainer,
    onSecondaryContainer = ElectricCyan,
    tertiary = NeonPurple,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = Color(0xFF39465E),
    error = Color(0xFFFB7185),
    onError = DarkBackground
)

val HmaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HmaAiTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) HmaDarkColorScheme else HmaLightColorScheme
    val extendedColors = if (darkTheme) {
        HmaExtendedColors(
            isDark = true,
            floatingNavBg = FloatingNavDarkMode,
            floatingNavActivePill = CoralDarkTheme,
            floatingNavActiveText = Color.White,
            floatingNavInactiveText = DarkTextSecondary,
            brandAccent = CoralDarkTheme,
            brandDeep = CoralPrimary,
            brandSecondary = CoralMutedDark,
            softAccentBg = CoralSoftDark,
            inputPillBg = DarkElevated,
            cardSurface = DarkSurface,
            neutralPillBg = DarkNeutralPill,
            cardBorder = DarkBorder,
            successInk = EmeraldSuccessDark,
            successSoftBg = EmeraldSoftDark,
            telemetryAccent = ElectricCyan
        )
    } else {
        HmaExtendedColors(
            isDark = false,
            floatingNavBg = FloatingNavLightMode,
            floatingNavActivePill = CoralPrimary,
            floatingNavActiveText = Color.White,
            floatingNavInactiveText = Color(0xFFB5ACA4),
            brandAccent = CoralPrimary,
            brandDeep = CoralDeep,
            brandSecondary = CoralMuted,
            softAccentBg = CoralSoft,
            inputPillBg = LightElevated,
            cardSurface = LightSurface,
            neutralPillBg = LightNeutralPill,
            cardBorder = LightBorder,
            successInk = EmeraldSuccess,
            successSoftBg = EmeraldSoftLight,
            telemetryAccent = WarmAmber
        )
    }

    CompositionLocalProvider(LocalHmaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HmaTypography,
            shapes = HmaShapes,
            content = content
        )
    }
}
