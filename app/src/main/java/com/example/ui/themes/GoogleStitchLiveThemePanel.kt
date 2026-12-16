package com.example.ui.themes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LiveColorRole
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.StitchAccentChannel
import com.example.ui.theme.StitchAccentPreset
import com.example.ui.theme.StitchAccentPresets
import com.example.ui.theme.Surface25D
import com.example.ui.theme.ThemePaletteTokens
import com.example.ui.theme.autoContrastOnHex
import com.example.ui.theme.hexToHsl
import com.example.ui.theme.hslToHex
import com.example.ui.theme.normalizeHex
import com.example.ui.theme.parseHexColor
import kotlin.math.roundToInt

@Composable
fun GoogleStitchLiveThemePanel(
    tokens: ThemePaletteTokens,
    isDark: Boolean,
    isLiveDraftActive: Boolean,
    surfaceContrast: Float,
    onApplySignaturePreset: (StitchAccentPreset) -> Unit,
    onUpdateObsidianBase: (String) -> Unit,
    onUpdateSurfaceContrast: (Float) -> Unit,
    onUpdateColorRole: (LiveColorRole, String) -> Unit,
    onResetDraft: () -> Unit,
    onRequestSaveTheme: () -> Unit,
    modifier: Modifier = Modifier,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = true,
    onOpenFullThemeStudio: (() -> Unit)? = null
) {
    val extras = LocalDevThemeExtras.current
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    var selectedChannel by rememberSaveable { mutableStateOf(StitchAccentChannel.OBSIDIAN) }
    var crimsonRole by rememberSaveable { mutableStateOf(LiveColorRole.SECONDARY) }
    var electricBlueRole by rememberSaveable { mutableStateOf(LiveColorRole.ACCENT) }
    var crimsonHex by remember(tokens.primaryHex, tokens.secondaryHex, tokens.accentHex, crimsonRole) {
        mutableStateOf(
            when (crimsonRole) {
                LiveColorRole.PRIMARY -> tokens.primaryHex
                LiveColorRole.SECONDARY -> tokens.secondaryHex
                LiveColorRole.ACCENT -> tokens.accentHex
                else -> tokens.secondaryHex
            }
        )
    }
    var electricBlueHex by remember(tokens.primaryHex, tokens.secondaryHex, tokens.accentHex, electricBlueRole) {
        mutableStateOf(
            when (electricBlueRole) {
                LiveColorRole.PRIMARY -> tokens.primaryHex
                LiveColorRole.SECONDARY -> tokens.secondaryHex
                LiveColorRole.ACCENT -> tokens.accentHex
                else -> tokens.accentHex
            }
        )
    }

    Surface25D(
        shape = RoundedCornerShape(extras.animatedCardRadius),
        containerColor = MaterialTheme.colorScheme.surface,
        accentRimColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
        depth = 3.dp,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("google_stitch_live_theme_panel")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                RoundedCornerShape(9.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Google Stitch Theme Studio",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isLiveDraftActive) {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Obsidian • Crimson • Electric Blue",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenFullThemeStudio != null) {
                        IconButton(
                            onClick = onOpenFullThemeStudio,
                            modifier = Modifier.testTag("stitch_panel_open_full_studio")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = "Open full Theme Studio",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (collapsible) {
                        IconButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.testTag("stitch_panel_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (expanded) "Collapse theme studio" else "Expand theme studio",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Signature Trio Selector (always visible for 1-tap switching)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StitchAccentPresets.SIGNATURE_TRIO.forEach { preset ->
                    val activeMatch = tokens.primaryHex.equals(preset.primaryHex, ignoreCase = true)
                    val chipDot = parseHexColor(preset.primaryHex, MaterialTheme.colorScheme.primary)
                    val bgDot = parseHexColor(preset.obsidianBgHex, Color.Black)
                    Surface(
                        onClick = {
                            onApplySignaturePreset(preset)
                            when (preset.id) {
                                StitchAccentPresets.OBSIDIAN.id -> {
                                    selectedChannel = StitchAccentChannel.OBSIDIAN
                                    crimsonRole = LiveColorRole.SECONDARY
                                    electricBlueRole = LiveColorRole.ACCENT
                                }
                                StitchAccentPresets.CRIMSON.id -> {
                                    selectedChannel = StitchAccentChannel.CRIMSON
                                    crimsonRole = LiveColorRole.PRIMARY
                                    electricBlueRole = LiveColorRole.ACCENT
                                }
                                StitchAccentPresets.ELECTRIC_BLUE.id -> {
                                    selectedChannel = StitchAccentChannel.ELECTRIC_BLUE
                                    electricBlueRole = LiveColorRole.PRIMARY
                                    crimsonRole = LiveColorRole.SECONDARY
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (activeMatch) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            width = if (activeMatch) 1.5.dp else 1.dp,
                            color = if (activeMatch) chipDot else extras.borderHairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("stitch_preset_${preset.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(chipDot)
                                    .border(2.dp, bgDot, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (activeMatch) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = expanded || !collapsible) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 3 Real-time Channel Customizer Tabs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StitchAccentChannel.entries.forEach { channel ->
                            val isSelected = channel == selectedChannel
                            val dotHex = when (channel) {
                                StitchAccentChannel.OBSIDIAN -> tokens.backgroundHex
                                StitchAccentChannel.CRIMSON -> crimsonHex
                                StitchAccentChannel.ELECTRIC_BLUE -> electricBlueHex
                            }
                            Surface(
                                onClick = { selectedChannel = channel },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background,
                                border = BorderStroke(
                                    if (isSelected) 1.5.dp else 1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else extras.borderHairline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("stitch_channel_${channel.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColor(dotHex, Color.Gray))
                                            .border(1.dp, extras.borderHairline, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = channel.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Active Channel Real-Time Controls
                    when (selectedChannel) {
                        StitchAccentChannel.OBSIDIAN -> {
                            ObsidianChannelEditor(
                                backgroundHex = tokens.backgroundHex,
                                surfaceHex = tokens.surfaceHex,
                                elevatedHex = tokens.surfaceElevatedHex,
                                borderHex = tokens.borderHex,
                                surfaceContrast = surfaceContrast,
                                isDark = isDark,
                                onUpdateObsidianBase = onUpdateObsidianBase,
                                onUpdateSurfaceContrast = onUpdateSurfaceContrast
                            )
                        }

                        StitchAccentChannel.CRIMSON -> {
                            AccentChannelEditor(
                                channelName = "Crimson Accent",
                                channelTag = "crimson",
                                hex = crimsonHex,
                                assignedRole = crimsonRole,
                                swatches = StitchAccentPresets.CRIMSON_SWATCHES,
                                onRoleChanged = { newRole ->
                                    crimsonRole = newRole
                                    onUpdateColorRole(newRole, crimsonHex)
                                },
                                onHexChanged = { updatedHex ->
                                    crimsonHex = updatedHex
                                    onUpdateColorRole(crimsonRole, updatedHex)
                                }
                            )
                        }

                        StitchAccentChannel.ELECTRIC_BLUE -> {
                            AccentChannelEditor(
                                channelName = "Electric Blue Accent",
                                channelTag = "electric_blue",
                                hex = electricBlueHex,
                                assignedRole = electricBlueRole,
                                swatches = StitchAccentPresets.ELECTRIC_BLUE_SWATCHES,
                                onRoleChanged = { newRole ->
                                    electricBlueRole = newRole
                                    onUpdateColorRole(newRole, electricBlueHex)
                                },
                                onHexChanged = { updatedHex ->
                                    electricBlueHex = updatedHex
                                    onUpdateColorRole(electricBlueRole, updatedHex)
                                }
                            )
                        }
                    }

                    // Live Triad Strip + Save/Reset Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, extras.borderHairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveTokenBadge(
                            label = "Primary",
                            hex = tokens.primaryHex,
                            modifier = Modifier.weight(1f)
                        )
                        LiveTokenBadge(
                            label = "Secondary",
                            hex = tokens.secondaryHex,
                            modifier = Modifier.weight(1f)
                        )
                        LiveTokenBadge(
                            label = "Accent",
                            hex = tokens.accentHex,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (isLiveDraftActive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onResetDraft,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("stitch_panel_reset_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset")
                            }
                            Button(
                                onClick = onRequestSaveTheme,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("stitch_panel_save_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Live Theme")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ObsidianChannelEditor(
    backgroundHex: String,
    surfaceHex: String,
    elevatedHex: String,
    borderHex: String,
    surfaceContrast: Float,
    isDark: Boolean,
    onUpdateObsidianBase: (String) -> Unit,
    onUpdateSurfaceContrast: (Float) -> Unit
) {
    val extras = LocalDevThemeExtras.current
    val hsl = remember(backgroundHex) { hexToHsl(backgroundHex) }
    var hexInput by remember(backgroundHex) { mutableStateOf(backgroundHex) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StitchSwatchStrip(
            swatches = StitchAccentPresets.OBSIDIAN_SWATCHES,
            selectedHex = backgroundHex,
            onSelectHex = { hex ->
                hexInput = hex
                onUpdateObsidianBase(hex)
            }
        )

        // Derived obsidian ladder preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Obsidian" to backgroundHex,
                "Surface" to surfaceHex,
                "Elevated" to elevatedHex,
                "Rim" to borderHex
            ).forEach { (label, hex) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(parseHexColor(hex, Color.Black))
                        .border(1.dp, extras.borderHairline, RoundedCornerShape(7.dp))
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = parseHexColor(autoContrastOnHex(hex), Color.White)
                    )
                }
            }
        }

        StitchSliderRow(
            label = "Obsidian Depth",
            valueLabel = "${(hsl.lightness * 100f).roundToInt()}%",
            value = hsl.lightness,
            range = if (isDark) 0.01f..0.14f else 0.88f..0.98f,
            testTag = "stitch_slider_obsidian_depth",
            onValueChange = { newLight ->
                val updated = hslToHex(hsl.hue, hsl.saturation, newLight)
                hexInput = updated
                onUpdateObsidianBase(updated)
            }
        )

        StitchSliderRow(
            label = "Obsidian Undertone Hue",
            valueLabel = "${hsl.hue.roundToInt()}°",
            value = hsl.hue,
            range = 0f..360f,
            testTag = "stitch_slider_obsidian_hue",
            onValueChange = { newHue ->
                val updated = hslToHex(newHue, hsl.saturation.coerceAtLeast(0.14f), hsl.lightness)
                hexInput = updated
                onUpdateObsidianBase(updated)
            }
        )

        StitchSliderRow(
            label = "Surface Separation",
            valueLabel = "${(surfaceContrast * 100f).roundToInt()}%",
            value = surfaceContrast,
            range = 0.45f..1.75f,
            testTag = "stitch_slider_obsidian_contrast",
            onValueChange = onUpdateSurfaceContrast
        )

        HexInputRow(
            label = "Obsidian Hex",
            hexInput = hexInput,
            previewHex = backgroundHex,
            testTag = "stitch_hex_obsidian",
            onHexInputChange = { raw ->
                hexInput = raw
                val clean = raw.trim().removePrefix("#")
                if (clean.length == 6 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                    onUpdateObsidianBase(normalizeHex(raw, backgroundHex))
                }
            }
        )
    }
}

@Composable
private fun AccentChannelEditor(
    channelName: String,
    channelTag: String,
    hex: String,
    assignedRole: LiveColorRole,
    swatches: List<String>,
    onRoleChanged: (LiveColorRole) -> Unit,
    onHexChanged: (String) -> Unit
) {
    val extras = LocalDevThemeExtras.current
    val hsl = remember(hex) { hexToHsl(hex) }
    var hexInput by remember(hex, channelTag) { mutableStateOf(hex) }

    val roleTargets = listOf(
        LiveColorRole.PRIMARY to "Primary",
        LiveColorRole.SECONDARY to "Secondary",
        LiveColorRole.ACCENT to "Accent"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Assign which Material 3 slot this accent drives in real time
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Role:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            roleTargets.forEach { (role, label) ->
                val selected = role == assignedRole
                Surface(
                    onClick = { onRoleChanged(role) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else extras.borderHairline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("stitch_role_${channelTag}_${role.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        StitchSwatchStrip(
            swatches = swatches,
            selectedHex = hex,
            onSelectHex = { selected ->
                hexInput = selected
                onHexChanged(selected)
            }
        )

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

        StitchSliderRow(
            label = "$channelName Hue",
            valueLabel = "${hsl.hue.roundToInt()}°",
            value = hsl.hue,
            range = 0f..360f,
            testTag = "stitch_slider_hue_$channelTag",
            onValueChange = { newHue ->
                val updated = hslToHex(newHue, hsl.saturation.coerceAtLeast(0.35f), hsl.lightness)
                hexInput = updated
                onHexChanged(updated)
            }
        )

        StitchSliderRow(
            label = "Saturation",
            valueLabel = "${(hsl.saturation * 100f).roundToInt()}%",
            value = hsl.saturation,
            range = 0f..1f,
            testTag = "stitch_slider_sat_$channelTag",
            onValueChange = { newSat ->
                val updated = hslToHex(hsl.hue, newSat, hsl.lightness)
                hexInput = updated
                onHexChanged(updated)
            }
        )

        StitchSliderRow(
            label = "Lightness",
            valueLabel = "${(hsl.lightness * 100f).roundToInt()}%",
            value = hsl.lightness,
            range = 0.18f..0.85f,
            testTag = "stitch_slider_light_$channelTag",
            onValueChange = { newLight ->
                val updated = hslToHex(hsl.hue, hsl.saturation, newLight)
                hexInput = updated
                onHexChanged(updated)
            }
        )

        HexInputRow(
            label = "$channelName Hex",
            hexInput = hexInput,
            previewHex = hex,
            testTag = "stitch_hex_$channelTag",
            onHexInputChange = { raw ->
                hexInput = raw
                val clean = raw.trim().removePrefix("#")
                if (clean.length == 6 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                    onHexChanged(normalizeHex(raw, hex))
                }
            }
        )
    }
}

@Composable
private fun StitchSwatchStrip(
    swatches: List<String>,
    selectedHex: String,
    onSelectHex: (String) -> Unit
) {
    val extras = LocalDevThemeExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        swatches.forEach { hex ->
            val selected = selectedHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(hex, Color.Gray))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.onBackground else extras.borderHairline,
                        shape = CircleShape
                    )
                    .clickable { onSelectHex(hex) }
                    .testTag("stitch_swatch_${hex.removePrefix("#")}"),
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
}

@Composable
private fun StitchSliderRow(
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
private fun HexInputRow(
    label: String,
    hexInput: String,
    previewHex: String,
    testTag: String,
    onHexInputChange: (String) -> Unit
) {
    val extras = LocalDevThemeExtras.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(parseHexColor(previewHex, Color.Gray))
                .border(1.dp, extras.borderHairline, RoundedCornerShape(10.dp))
        )
        OutlinedTextField(
            value = hexInput,
            onValueChange = onHexInputChange,
            label = { Text(label) },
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
                .testTag(testTag)
        )
    }
}

@Composable
private fun LiveTokenBadge(
    label: String,
    hex: String,
    modifier: Modifier = Modifier
) {
    val extras = LocalDevThemeExtras.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(parseHexColor(hex, Color.Gray))
                .border(1.dp, extras.borderHairline, CircleShape)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = hex,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
