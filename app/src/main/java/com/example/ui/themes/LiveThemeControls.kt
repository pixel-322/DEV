package com.example.ui.themes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.FontScalePreset
import com.example.ui.theme.InstrumentSerifFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiveColorRole
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.MulishFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.Surface25D
import com.example.ui.theme.SurfaceTonePreset
import com.example.ui.theme.SurfaceTonePresets
import com.example.ui.theme.ThemeCornerStyle
import com.example.ui.theme.ThemeFontPreset
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePaletteTokens
import com.example.ui.theme.UiDensity
import com.example.ui.theme.autoContrastOnHex
import com.example.ui.theme.hexToHsl
import com.example.ui.theme.hslToHex
import com.example.ui.theme.normalizeHex
import com.example.ui.theme.parseHexColor
import kotlin.math.roundToInt

private val LIVE_COLOR_SWATCHES = listOf(
    "#E4E4E7", "#A1A1AA", "#22D3EE", "#38BDF8",
    "#60A5FA", "#818CF8", "#A78BFA", "#F472B6",
    "#FB7185", "#FF4D2E", "#F59E0B", "#BEF264",
    "#34D399", "#18181B"
)

private val ACCENT_ROLES = listOf(
    LiveColorRole.PRIMARY,
    LiveColorRole.ACCENT,
    LiveColorRole.SECONDARY
)

private val SURFACE_ROLES = listOf(
    LiveColorRole.BACKGROUND,
    LiveColorRole.SURFACE,
    LiveColorRole.SURFACE_ELEVATED,
    LiveColorRole.BORDER
)

@Composable
internal fun LiveThemePreviewStage(
    activeTheme: DevThemeSpec,
    modifier: Modifier = Modifier
) {
    val extras = LocalDevThemeExtras.current
    val tokens = extras.activeTokens

    Surface(
        shape = RoundedCornerShape(extras.animatedCardRadius),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, extras.borderHairline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_theme_preview_stage")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "DEV",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, extras.borderHairline)
                    ) {
                        Text(
                            text = activeTheme.fontPreset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(extras.animatedCardRadius * 0.6f),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "Primary CTA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Mini live chat preview reflecting bubble style, corner radius, font & surfaces
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(extras.animatedBubbleRadius),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(0.7f)
                ) {
                    Text(
                        text = "Bell state |Φ+⟩ circuit?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }
            }

            val assistantBg = when (activeTheme.bubbleStyle) {
                ChatBubbleStyle.GLASS -> MaterialTheme.colorScheme.surface
                ChatBubbleStyle.SOLID -> MaterialTheme.colorScheme.surfaceVariant
                ChatBubbleStyle.MINIMAL -> Color.Transparent
            }
            val assistantBorder = when (activeTheme.bubbleStyle) {
                ChatBubbleStyle.MINIMAL -> BorderStroke(0.dp, Color.Transparent)
                else -> BorderStroke(1.dp, extras.borderHairline)
            }
            Surface(
                shape = RoundedCornerShape(extras.animatedBubbleRadius),
                color = assistantBg,
                border = assistantBorder,
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                    Text(
                        text = "Apply H on q0, then CNOT(q0, q1).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "|Φ+⟩ = (|00⟩ + |11⟩) / √2",
                        fontFamily = extras.monoFont,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            // Live Surface Ladder Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "BG" to tokens.backgroundHex,
                    "SURF" to tokens.surfaceHex,
                    "ELEV" to tokens.surfaceElevatedHex,
                    "BDR" to tokens.borderHex
                ).forEach { (label, hex) ->
                    val swatchColor = parseHexColor(hex, Color.DarkGray)
                    val onSwatch = parseHexColor(autoContrastOnHex(hex), Color.White)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(swatchColor)
                            .border(1.dp, extras.borderHairline, RoundedCornerShape(7.dp))
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = onSwatch
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RealTimeColorPanel(
    tokens: ThemePaletteTokens,
    isDark: Boolean,
    onUpdateColor: (LiveColorRole, String) -> Unit
) {
    val extras = LocalDevThemeExtras.current
    var selectedRole by remember { mutableStateOf(LiveColorRole.PRIMARY) }
    val currentHex = tokenHexForRole(tokens, selectedRole)

    Surface(
        shape = RoundedCornerShape(extras.animatedCardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.borderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ACCENT_ROLES.forEach { role ->
                    val roleHex = tokenHexForRole(tokens, role)
                    val isSelected = role == selectedRole
                    Surface(
                        onClick = { selectedRole = role },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else extras.borderHairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("color_role_${role.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(roleHex, Color.Gray))
                                    .border(1.dp, extras.borderHairline, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = role.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Quick Swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                LIVE_COLOR_SWATCHES.forEach { hex ->
                    val swatchColor = parseHexColor(hex, Color.Gray)
                    val selected = currentHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onBackground else extras.borderHairline,
                                shape = CircleShape
                            )
                            .clickable { onUpdateColor(selectedRole, hex) }
                            .testTag("swatch_${hex.removePrefix("#")}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected $hex",
                                tint = parseHexColor(autoContrastOnHex(hex), Color.White),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Real-time HSL Sliders + Hex Input
            HslColorTuner(
                role = selectedRole,
                hex = currentHex,
                modeTag = if (isDark) "dark" else "light",
                onHexChanged = { newHex -> onUpdateColor(selectedRole, newHex) }
            )
        }
    }
}

@Composable
internal fun RealTimeSurfacePanel(
    activeTheme: DevThemeSpec,
    tokens: ThemePaletteTokens,
    themeMode: ThemeMode,
    isDark: Boolean,
    surfaceContrast: Float,
    uiDensity: UiDensity,
    onSetThemeMode: (ThemeMode) -> Unit,
    onApplySurfacePreset: (SurfaceTonePreset) -> Unit,
    onUpdateSurfaceContrast: (Float) -> Unit,
    onUpdateSurfaceColor: (LiveColorRole, String) -> Unit,
    onUpdateCornerStyle: (ThemeCornerStyle) -> Unit,
    onUpdateBubbleStyle: (ChatBubbleStyle) -> Unit,
    onSetUiDensity: (UiDensity) -> Unit
) {
    val extras = LocalDevThemeExtras.current
    var selectedSurfaceRole by remember { mutableStateOf(LiveColorRole.BACKGROUND) }
    val tonePresets = if (isDark) SurfaceTonePresets.DARK else SurfaceTonePresets.LIGHT
    val currentSurfaceHex = tokenHexForRole(tokens, selectedSurfaceRole)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Mode + Curated Surface Tones + Elevation Depth Slider
        Surface(
            shape = RoundedCornerShape(extras.animatedCardRadius),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extras.borderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        StudioSelectablePill(
                            label = mode.label,
                            selected = mode == themeMode,
                            onClick = { onSetThemeMode(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = if (isDark) "DARK SURFACE TONES" else "LIGHT SURFACE TONES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tonePresets.forEach { preset ->
                        val isMatch = tokens.backgroundHex.equals(preset.backgroundHex, ignoreCase = true)
                        Surface(
                            onClick = { onApplySurfacePreset(preset) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                if (isMatch) 1.5.dp else 1.dp,
                                if (isMatch) MaterialTheme.colorScheme.primary else extras.borderHairline
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("surface_tone_${preset.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                    listOf(preset.backgroundHex, preset.surfaceHex, preset.surfaceElevatedHex).forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(hex, Color.Black))
                                                .border(1.dp, extras.borderHairline, CircleShape)
                                        )
                                    }
                                }
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Surface Depth / Contrast Slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Surface Separation",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(surfaceContrast * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = surfaceContrast,
                        onValueChange = onUpdateSurfaceContrast,
                        valueRange = 0.45f..1.75f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("surface_contrast_slider")
                    )
                }
            }
        }

        // Precision Surface Token Tuner (BG / Surface / Elevated / Border)
        Surface(
            shape = RoundedCornerShape(extras.animatedCardRadius),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extras.borderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "FINE SURFACE TOKENS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SURFACE_ROLES.forEach { role ->
                        val hex = tokenHexForRole(tokens, role)
                        val selected = role == selectedSurfaceRole
                        Surface(
                            onClick = { selectedSurfaceRole = role },
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else extras.borderHairline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(42.dp)
                                .testTag("surface_role_${role.name.lowercase()}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(hex, Color.Black))
                                        .border(1.dp, extras.borderHairline, CircleShape)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = role.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                HslColorTuner(
                    role = selectedSurfaceRole,
                    hex = currentSurfaceHex,
                    modeTag = if (isDark) "dark_surface" else "light_surface",
                    onHexChanged = { onUpdateSurfaceColor(selectedSurfaceRole, it) }
                )
            }
        }

        // Geometry, Bubble Style & Density (Live)
        Surface(
            shape = RoundedCornerShape(extras.animatedCardRadius),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extras.borderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Corner Geometry", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeCornerStyle.entries.forEach { corner ->
                        StudioSelectablePill(
                            label = corner.label,
                            selected = corner == activeTheme.cornerStyle,
                            onClick = { onUpdateCornerStyle(corner) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("corner_style_${corner.name.lowercase()}")
                        )
                    }
                }

                Text("Chat Bubbles", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChatBubbleStyle.entries.forEach { bubble ->
                        StudioSelectablePill(
                            label = bubble.label,
                            selected = bubble == activeTheme.bubbleStyle,
                            onClick = { onUpdateBubbleStyle(bubble) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bubble_style_${bubble.name.lowercase()}")
                        )
                    }
                }

                Text("Layout Density", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UiDensity.entries.forEach { density ->
                        StudioSelectablePill(
                            label = density.label,
                            selected = density == uiDensity,
                            onClick = { onSetUiDensity(density) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ui_density_${density.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RealTimeFontPanel(
    selectedFont: ThemeFontPreset,
    fontScale: FontScalePreset,
    onSelectFont: (ThemeFontPreset) -> Unit,
    onSelectFontScale: (FontScalePreset) -> Unit
) {
    val extras = LocalDevThemeExtras.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(extras.animatedCardRadius),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extras.borderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "TYPEFACE FAMILY (LIVE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ThemeFontPreset.entries.forEach { preset ->
                    val isSelected = preset == selectedFont
                    val family = previewFontFamilyFor(preset)
                    Surface(
                        onClick = { onSelectFont(preset) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else extras.borderHairline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("font_preset_${preset.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    fontFamily = family,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Aa Bb 0123 — Quantum & Formal Logic",
                                    fontFamily = family,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Active font",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Font Scale
        Surface(
            shape = RoundedCornerShape(extras.animatedCardRadius),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extras.borderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "TEXT SCALE (LIVE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FontScalePreset.entries.forEach { preset ->
                        StudioSelectablePill(
                            label = preset.label,
                            selected = preset == fontScale,
                            onClick = { onSelectFontScale(preset) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("font_scale_${preset.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HslColorTuner(
    role: LiveColorRole,
    hex: String,
    modeTag: String,
    onHexChanged: (String) -> Unit
) {
    val extras = LocalDevThemeExtras.current
    val hsl = remember(hex) { hexToHsl(hex) }
    var hexInput by remember(role, hex) { mutableStateOf(hex) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Hue spectrum reference bar + slider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Red, Color.Yellow, Color.Green,
                            Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                    )
                )
        )

        SliderRow(
            label = "Hue",
            valueLabel = "${hsl.hue.roundToInt()}°",
            value = hsl.hue,
            range = 0f..360f,
            testTag = "slider_hue_${modeTag}_${role.name.lowercase()}",
            onValueChange = { newHue ->
                val updated = hslToHex(newHue, hsl.saturation.coerceAtLeast(0.18f), hsl.lightness)
                hexInput = updated
                onHexChanged(updated)
            }
        )

        SliderRow(
            label = "Saturation",
            valueLabel = "${(hsl.saturation * 100f).roundToInt()}%",
            value = hsl.saturation,
            range = 0f..1f,
            testTag = "slider_sat_${modeTag}_${role.name.lowercase()}",
            onValueChange = { newSat ->
                val updated = hslToHex(hsl.hue, newSat, hsl.lightness)
                hexInput = updated
                onHexChanged(updated)
            }
        )

        SliderRow(
            label = "Lightness",
            valueLabel = "${(hsl.lightness * 100f).roundToInt()}%",
            value = hsl.lightness,
            range = 0.02f..0.98f,
            testTag = "slider_light_${modeTag}_${role.name.lowercase()}",
            onValueChange = { newLight ->
                val updated = hslToHex(hsl.hue, hsl.saturation, newLight)
                hexInput = updated
                onHexChanged(updated)
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(parseHexColor(hex, Color.Gray))
                    .border(1.dp, extras.borderHairline, RoundedCornerShape(10.dp))
            )
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    hexInput = raw
                    val clean = raw.trim().removePrefix("#")
                    if (clean.length == 6 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                        onHexChanged(normalizeHex(raw, hex))
                    }
                },
                label = { Text(role.cssVar) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extras.borderHairline,
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("hex_input_${role.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
internal fun StudioSelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface25D(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        accentRimColor = if (selected) MaterialTheme.colorScheme.primary else null,
        depth = if (selected) 3.dp else 2.dp,
        shadowElevation = if (selected) 7.dp else 3.dp,
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
    }
}

private fun tokenHexForRole(tokens: ThemePaletteTokens, role: LiveColorRole): String = when (role) {
    LiveColorRole.PRIMARY -> tokens.primaryHex
    LiveColorRole.ACCENT -> tokens.accentHex
    LiveColorRole.SECONDARY -> tokens.secondaryHex
    LiveColorRole.BACKGROUND -> tokens.backgroundHex
    LiveColorRole.SURFACE -> tokens.surfaceHex
    LiveColorRole.SURFACE_ELEVATED -> tokens.surfaceElevatedHex
    LiveColorRole.BORDER -> tokens.borderHex
}

private fun previewFontFamilyFor(preset: ThemeFontPreset): FontFamily = when (preset) {
    ThemeFontPreset.DEV_OBSIDIAN -> MulishFamily
    ThemeFontPreset.SPACE_GROTESK -> SpaceGroteskFamily
    ThemeFontPreset.PLUS_JAKARTA -> PlusJakartaSansFamily
    ThemeFontPreset.INSTRUMENT_SERIF -> InstrumentSerifFamily
    ThemeFontPreset.JETBRAINS_MONO -> JetBrainsMonoFamily
}
