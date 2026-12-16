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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.core.view.WindowCompat

data class DevThemeExtras(
    val spec: DevThemeSpec,
    val isDark: Boolean,
    val activeTokens: ThemePaletteTokens,
    val accentGlow: Color,
    val surfaceDim: Color,
    val surfaceDrawer: Color,
    val surfaceElevated: Color,
    val surfaceHighest: Color,
    val borderHairline: Color,
    val outlineMuted: Color,
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val fontScale: FontScalePreset = FontScalePreset.STANDARD,
    val animatedCardRadius: Dp = ThemeCornerStyle.BALANCED.cardRadius,
    val animatedBubbleRadius: Dp = ThemeCornerStyle.BALANCED.bubbleRadius,
    val monoFont: FontFamily = SourceCodeProFamily
)

val LocalDevThemeExtras = staticCompositionLocalOf {
    DevThemeExtras(
        spec = BuiltInThemes.OBSIDIAN_MONO,
        isDark = true,
        activeTokens = BuiltInThemes.OBSIDIAN_MONO.dark,
        accentGlow = Color(0xFFFBC65E),
        surfaceDim = Color(0xFF0C0E12),
        surfaceDrawer = Color(0xFF1A1C20),
        surfaceElevated = Color(0xFF282A2E),
        surfaceHighest = Color(0xFF333539),
        borderHairline = Color(0xFF424750),
        outlineMuted = Color(0xFF8D919B)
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
    val animSpec = tween<Color>(durationMillis = 120)

    val background by animateColorAsState(parseHexColor(tokens.backgroundHex, Color(0xFF111317)), animSpec, label = "bg")
    val surface by animateColorAsState(parseHexColor(tokens.surfaceHex, Color(0xFF1E2024)), animSpec, label = "surface")
    val surfaceElevated by animateColorAsState(parseHexColor(tokens.surfaceElevatedHex, Color(0xFF282A2E)), animSpec, label = "surfaceElev")
    val primary by animateColorAsState(parseHexColor(tokens.primaryHex, Color(0xFFB5CFFF)), animSpec, label = "primary")
    val onPrimary by animateColorAsState(parseHexColor(tokens.onPrimaryHex, Color(0xFF003061)), animSpec, label = "onPrimary")
    val secondary by animateColorAsState(parseHexColor(tokens.secondaryHex, Color(0xFFB8C7E5)), animSpec, label = "secondary")
    val accent by animateColorAsState(parseHexColor(tokens.accentHex, Color(0xFFFBC65E)), animSpec, label = "accent")
    val foreground by animateColorAsState(parseHexColor(tokens.foregroundHex, Color(0xFFE2E2E8)), animSpec, label = "fg")
    val mutedForeground by animateColorAsState(parseHexColor(tokens.mutedForegroundHex, Color(0xFFC3C6D1)), animSpec, label = "mutedFg")
    val border by animateColorAsState(parseHexColor(tokens.borderHex, Color(0xFF424750)), animSpec, label = "border")

    // Exact Dev AI Obsidian tonal ladder (dynamically derived when user switches to custom palettes)
    val surfaceDim = if (useDark) lerp(background, Color.Black, 0.28f) else lerp(background, Color.White, 0.5f)
    val surfaceDrawer = if (useDark) lerp(background, surface, 0.72f) else lerp(background, surface, 0.55f)
    val surfaceHighest = if (useDark) lerp(surfaceElevated, Color.White, 0.06f) else lerp(surfaceElevated, Color.Black, 0.05f)
    val outlineMuted = if (useDark) lerp(mutedForeground, border, 0.45f) else lerp(mutedForeground, border, 0.35f)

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

    val onSecondary = if ((0.2126f * secondary.red + 0.7152f * secondary.green + 0.0722f * secondary.blue) > 0.56f) {
        Color(0xFF09090B)
    } else {
        Color(0xFFFAFAFA)
    }
    val onTertiary = if ((0.2126f * accent.red + 0.7152f * accent.green + 0.0722f * accent.blue) > 0.56f) {
        Color(0xFF09090B)
    } else {
        Color(0xFFFAFAFA)
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(primary, background, 0.72f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = lerp(secondary, background, 0.74f),
            onSecondaryContainer = secondary,
            tertiary = accent,
            onTertiary = onTertiary,
            tertiaryContainer = lerp(accent, background, 0.76f),
            onTertiaryContainer = accent,
            background = background,
            onBackground = foreground,
            surface = surface,
            onSurface = foreground,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = mutedForeground,
            surfaceContainerLowest = surfaceDim,
            surfaceContainerLow = surfaceDrawer,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceElevated,
            surfaceContainerHighest = surfaceHighest,
            outline = outlineMuted,
            outlineVariant = border,
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primary.copy(alpha = 0.12f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondary.copy(alpha = 0.14f),
            onSecondaryContainer = secondary,
            tertiary = accent,
            onTertiary = onTertiary,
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
            surfaceContainerHigh = surfaceHighest,
            surfaceContainerHighest = border,
            outline = outlineMuted,
            outlineVariant = border,
            error = Color(0xFFBA1A1A),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002)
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

    val monoFont = if (themeSpec.fontPreset == ThemeFontPreset.JETBRAINS_MONO) JetBrainsMonoFamily else SourceCodeProFamily

    val extras = DevThemeExtras(
        spec = themeSpec,
        isDark = useDark,
        activeTokens = tokens,
        accentGlow = accent,
        surfaceDim = surfaceDim,
        surfaceDrawer = surfaceDrawer,
        surfaceElevated = surfaceElevated,
        surfaceHighest = surfaceHighest,
        borderHairline = border,
        outlineMuted = outlineMuted,
        uiDensity = uiDensity,
        fontScale = fontScale,
        animatedCardRadius = cardRadius,
        animatedBubbleRadius = bubbleRadius,
        monoFont = monoFont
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
