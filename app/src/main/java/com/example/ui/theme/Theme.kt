package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.core.view.WindowCompat

data class DevThemeExtras(
    val spec: DevThemeSpec,
    val isDark: Boolean,
    val activeTokens: ThemePaletteTokens,
    val accentGlow: Color,
    val surfaceElevated: Color,
    val borderHairline: Color,
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val fontScale: FontScalePreset = FontScalePreset.STANDARD,
    val animatedCardRadius: Dp = ThemeCornerStyle.BALANCED.cardRadius,
    val animatedBubbleRadius: Dp = ThemeCornerStyle.BALANCED.bubbleRadius,
    val monoFont: FontFamily = JetBrainsMonoFamily
)

val LocalDevThemeExtras = staticCompositionLocalOf {
    DevThemeExtras(
        spec = BuiltInThemes.OBSIDIAN_MONO,
        isDark = true,
        activeTokens = BuiltInThemes.OBSIDIAN_MONO.dark,
        accentGlow = Color(0xFFD4D4D8),
        surfaceElevated = Color(0xFF19191F),
        borderHairline = Color(0xFF27272E)
    )
}

@Composable
fun DevTheme(
    themeSpec: DevThemeSpec = BuiltInThemes.OBSIDIAN_MONO,
    themeMode: ThemeMode = ThemeMode.DARK,
    uiDensity: UiDensity = UiDensity.COMFORTABLE,
    fontScale: FontScalePreset = FontScalePreset.STANDARD,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val tokens = if (useDark) themeSpec.dark else themeSpec.light
    val animSpec = tween<Color>(durationMillis = 320)

    val background by animateColorAsState(parseHexColor(tokens.backgroundHex, Color(0xFF050507)), animSpec, label = "bg")
    val surface by animateColorAsState(parseHexColor(tokens.surfaceHex, Color(0xFF101014)), animSpec, label = "surface")
    val surfaceElevated by animateColorAsState(parseHexColor(tokens.surfaceElevatedHex, Color(0xFF19191F)), animSpec, label = "surfaceElev")
    val primary by animateColorAsState(parseHexColor(tokens.primaryHex, Color(0xFFE4E4E7)), animSpec, label = "primary")
    val onPrimary by animateColorAsState(parseHexColor(tokens.onPrimaryHex, Color(0xFF09090B)), animSpec, label = "onPrimary")
    val secondary by animateColorAsState(parseHexColor(tokens.secondaryHex, Color(0xFFA1A1AA)), animSpec, label = "secondary")
    val accent by animateColorAsState(parseHexColor(tokens.accentHex, Color(0xFFD4D4D8)), animSpec, label = "accent")
    val foreground by animateColorAsState(parseHexColor(tokens.foregroundHex, Color(0xFFF4F4F5)), animSpec, label = "fg")
    val mutedForeground by animateColorAsState(parseHexColor(tokens.mutedForegroundHex, Color(0xFF8E8E98)), animSpec, label = "mutedFg")
    val border by animateColorAsState(parseHexColor(tokens.borderHex, Color(0xFF27272E)), animSpec, label = "border")

    val cardRadius by animateDpAsState(
        targetValue = themeSpec.cornerStyle.cardRadius,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardRadius"
    )
    val bubbleRadius by animateDpAsState(
        targetValue = themeSpec.cornerStyle.bubbleRadius,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bubbleRadius"
    )

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = background,
            secondaryContainer = secondary.copy(alpha = 0.16f),
            onSecondaryContainer = secondary,
            tertiary = accent,
            onTertiary = background,
            tertiaryContainer = accent.copy(alpha = 0.16f),
            onTertiaryContainer = accent,
            background = background,
            onBackground = foreground,
            surface = surface,
            onSurface = foreground,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = mutedForeground,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surfaceElevated,
            surfaceContainerHigh = surfaceElevated,
            surfaceContainerHighest = border,
            outline = border,
            outlineVariant = border.copy(alpha = 0.65f),
            error = Color(0xFFF87171),
            onError = Color(0xFF2A0909),
            errorContainer = Color(0xFF2B1315),
            onErrorContainer = Color(0xFFFECACA)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primary.copy(alpha = 0.10f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.12f),
            onSecondaryContainer = secondary,
            tertiary = accent,
            onTertiary = Color.White,
            tertiaryContainer = accent.copy(alpha = 0.14f),
            onTertiaryContainer = accent,
            background = background,
            onBackground = foreground,
            surface = surface,
            onSurface = foreground,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = mutedForeground,
            surfaceContainerLowest = surface,
            surfaceContainerLow = background,
            surfaceContainer = surfaceElevated,
            surfaceContainerHigh = surfaceElevated,
            surfaceContainerHighest = border,
            outline = border,
            outlineVariant = border.copy(alpha = 0.65f),
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }

    val shapes = Shapes(
        small = RoundedCornerShape(cardRadius * 0.6f),
        medium = RoundedCornerShape(cardRadius),
        large = RoundedCornerShape(bubbleRadius),
        extraLarge = RoundedCornerShape(themeSpec.cornerStyle.inputRadius)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    val extras = DevThemeExtras(
        spec = themeSpec,
        isDark = useDark,
        activeTokens = tokens,
        accentGlow = accent,
        surfaceElevated = surfaceElevated,
        borderHairline = border,
        uiDensity = uiDensity,
        fontScale = fontScale,
        animatedCardRadius = cardRadius,
        animatedBubbleRadius = bubbleRadius
    )

    CompositionLocalProvider(LocalDevThemeExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typographyFor(themeSpec.fontPreset, fontScale.multiplier),
            shapes = shapes,
            content = content
        )
    }
}
