package com.example.ui.themes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.ThemeCornerStyle
import com.example.ui.theme.ThemeFontPreset
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemeTokenCodec
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.AiThemeGenState
import com.example.viewmodel.ThemeViewModel
import com.example.viewmodel.TokenExportFormat

private val AI_THEME_VIBES = listOf(
    "Pitch black titanium monochrome studio",
    "Matte carbon grey with brushed silver",
    "Cyberpunk Kyoto neon cyan & crimson",
    "Nordic porcelain light with slate ink"
)

private val ACCENT_SWATCHES = listOf(
    "#E4E4E7", "#A1A1AA", "#71717A", "#22D3EE",
    "#BEF264", "#FB7185", "#FF4D2E", "#F59E0B"
)

private val SURFACE_SWATCHES = listOf(
    "#050507", "#0E0F11", "#141418", "#1C1C22", "#070A0F", "#0A0C09"
)

@Composable
fun ThemeStudioScreen(
    themeViewModel: ThemeViewModel,
    onCopyText: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalDevThemeExtras.current

    val allThemes by themeViewModel.allThemes.collectAsStateWithLifecycle()
    val activeTheme by themeViewModel.activeTheme.collectAsStateWithLifecycle()
    val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
    val uiDensity by themeViewModel.uiDensity.collectAsStateWithLifecycle()
    val fontScale by themeViewModel.fontScale.collectAsStateWithLifecycle()
    val themePrompt by themeViewModel.themePrompt.collectAsStateWithLifecycle()
    val inspirationImage by themeViewModel.inspirationImage.collectAsStateWithLifecycle()
    val aiState by themeViewModel.aiState.collectAsStateWithLifecycle()
    val exportFormat by themeViewModel.exportFormat.collectAsStateWithLifecycle()

    // Manual Custom Theme Editor state
    var customName by remember(activeTheme.id) { mutableStateOf("${activeTheme.name} Remix") }
    var primaryHex by remember(activeTheme.id) { mutableStateOf(activeTheme.dark.primaryHex) }
    var secondaryHex by remember(activeTheme.id) { mutableStateOf(activeTheme.dark.secondaryHex) }
    var accentHex by remember(activeTheme.id) { mutableStateOf(activeTheme.dark.accentHex) }
    var bgHex by remember(activeTheme.id) { mutableStateOf(activeTheme.dark.backgroundHex) }
    var surfaceHex by remember(activeTheme.id) { mutableStateOf(activeTheme.dark.surfaceHex) }
    var selectedFont by remember(activeTheme.id) { mutableStateOf(activeTheme.fontPreset) }
    var selectedCorner by remember(activeTheme.id) { mutableStateOf(activeTheme.cornerStyle) }
    var selectedBubble by remember(activeTheme.id) { mutableStateOf(activeTheme.bubbleStyle) }

    var showCssImportDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            themeViewModel.attachInspirationImage(context, uri)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(extras.uiDensity.contentPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header + Mode
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custom UI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = { showCssImportDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("open_css_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import CSS", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = mode == themeMode
                        Surface(
                            onClick = { themeViewModel.setThemeMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else extras.borderHairline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("theme_mode_${mode.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact Layout Density & Font Scale
        item {
            Surface(
                shape = RoundedCornerShape(extras.animatedCardRadius),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.borderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Density", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.ui.theme.UiDensity.entries.forEach { density ->
                            SelectablePill(
                                label = density.label,
                                selected = density == uiDensity,
                                onClick = { themeViewModel.setUiDensity(density) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ui_density_${density.name.lowercase()}")
                            )
                        }
                    }

                    Text("Font Scale", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.ui.theme.FontScalePreset.entries.forEach { preset ->
                            SelectablePill(
                                label = preset.label,
                                selected = preset == fontScale,
                                onClick = { themeViewModel.setFontScale(preset) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("font_scale_${preset.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // AI Stitch Prompt-to-Theme Generator
        item {
            Surface(
                shape = RoundedCornerShape(extras.spec.cornerStyle.cardRadius),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AI Stitch Theme Synthesizer",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    OutlinedTextField(
                        value = themePrompt,
                        onValueChange = themeViewModel::onThemePromptChanged,
                        placeholder = { Text(stringResource(R.string.theme_prompt_placeholder)) },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = extras.borderHairline,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_theme_prompt_input")
                    )

                    inspirationImage?.let { img ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(8.dp)
                        ) {
                            Image(
                                bitmap = img.bitmap.asImageBitmap(),
                                contentDescription = "Theme inspiration photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Palette inspiration photo attached",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { themeViewModel.clearInspirationImage() }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove inspiration photo")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = "Pick inspiration photo",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Photo")
                        }

                        Button(
                            onClick = { themeViewModel.generateAiTheme() },
                            enabled = (themePrompt.isNotBlank() || inspirationImage != null) && aiState !is AiThemeGenState.Generating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("generate_ai_theme_button")
                        ) {
                            if (aiState is AiThemeGenState.Generating) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Synthesizing…")
                            } else {
                                Text("Generate & Apply Live")
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AI_THEME_VIBES) { vibe ->
                            Surface(
                                onClick = { themeViewModel.generateAiTheme(vibe) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, extras.borderHairline)
                            ) {
                                Text(
                                    text = vibe,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    when (val st = aiState) {
                        is AiThemeGenState.Success -> {
                            Text(
                                text = "Applied \"${st.themeName}\" live!" +
                                    if (st.usedFallback) " (via Flash-Lite fallback)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is AiThemeGenState.Error -> {
                            Text(
                                text = st.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Theme Gallery (Built-in + User Created)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "THEME GALLERY (${allThemes.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    allThemes.forEach { spec ->
                        ThemeGalleryCard(
                            spec = spec,
                            isSelected = spec.id == activeTheme.id,
                            onSelect = { themeViewModel.selectTheme(spec.id) },
                            onDelete = if (!spec.isBuiltIn) {
                                { themeViewModel.deleteCustomTheme(spec.id) }
                            } else null
                        )
                    }
                }
            }
        }

        // Manual Custom Theme Tuner
        item {
            Surface(
                shape = RoundedCornerShape(extras.spec.cornerStyle.cardRadius),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.borderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Manual Token Customizer",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Theme Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Primary Accent", style = MaterialTheme.typography.labelMedium)
                    SwatchPickerRow(
                        swatches = ACCENT_SWATCHES,
                        selectedHex = primaryHex,
                        onPick = { primaryHex = it }
                    )

                    Text("Dark Canvas Background", style = MaterialTheme.typography.labelMedium)
                    SwatchPickerRow(
                        swatches = SURFACE_SWATCHES,
                        selectedHex = bgHex,
                        onPick = { bgHex = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = primaryHex,
                            onValueChange = { primaryHex = it },
                            label = { Text("--primary") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = secondaryHex,
                            onValueChange = { secondaryHex = it },
                            label = { Text("--secondary") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Typography Pairing", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeFontPreset.entries.forEach { preset ->
                            SelectablePill(
                                label = preset.label,
                                selected = preset == selectedFont,
                                onClick = { selectedFont = preset }
                            )
                        }
                    }

                    Text("Corner Geometry", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeCornerStyle.entries.forEach { corner ->
                            SelectablePill(
                                label = corner.label,
                                selected = corner == selectedCorner,
                                onClick = { selectedCorner = corner },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("Chat Bubble Style", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChatBubbleStyle.entries.forEach { bubble ->
                            SelectablePill(
                                label = bubble.label,
                                selected = bubble == selectedBubble,
                                onClick = { selectedBubble = bubble },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            themeViewModel.saveManualCustomTheme(
                                name = customName,
                                primaryHex = primaryHex,
                                secondaryHex = secondaryHex,
                                accentHex = accentHex,
                                darkBgHex = bgHex,
                                darkSurfaceHex = surfaceHex,
                                fontPreset = selectedFont,
                                cornerStyle = selectedCorner,
                                bubbleStyle = selectedBubble
                            )
                            onShowMessage("Saved & applied \"$customName\"")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_manual_theme_button")
                    ) {
                        Text("Save & Apply Custom Theme")
                    }
                }
            }
        }

        // CSS Variables / Tailwind / Compose Token Exporter
        item {
            val exportedCode = remember(activeTheme, exportFormat) {
                when (exportFormat) {
                    TokenExportFormat.CSS_VARS -> ThemeTokenCodec.toCssVariables(activeTheme)
                    TokenExportFormat.TAILWIND -> ThemeTokenCodec.toTailwindConfig(activeTheme)
                    TokenExportFormat.COMPOSE -> ThemeTokenCodec.toComposeTokens(activeTheme)
                }
            }

            Surface(
                shape = RoundedCornerShape(extras.spec.cornerStyle.cardRadius),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.borderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Live Token Export",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { onCopyText(exportedCode) },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("copy_theme_tokens_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy theme tokens",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TokenExportFormat.entries.forEach { fmt ->
                            SelectablePill(
                                label = fmt.label,
                                selected = fmt == exportFormat,
                                onClick = { themeViewModel.selectExportFormat(fmt) }
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, extras.borderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = exportedCode,
                                fontFamily = extras.monoFont,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCssImportDialog) {
        CssImportDialog(
            onDismiss = { showCssImportDialog = false },
            onImport = { name, css ->
                val ok = themeViewModel.importFromCssVariables(css, name)
                if (ok) {
                    showCssImportDialog = false
                    onShowMessage("Imported CSS theme \"$name\"")
                } else {
                    onShowMessage("Paste valid CSS custom properties like --primary: #22D3EE;")
                }
            }
        )
    }
}

@Composable
private fun ThemeGalleryCard(
    spec: DevThemeSpec,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val extras = LocalDevThemeExtras.current
    val previewTokens = if (extras.isDark) spec.dark else spec.light
    val dots = listOf(
        parseHexColor(previewTokens.backgroundHex, Color.Black),
        parseHexColor(previewTokens.surfaceHex, Color.DarkGray),
        parseHexColor(previewTokens.primaryHex, Color.Cyan),
        parseHexColor(previewTokens.accentHex, Color.Yellow)
    )

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(extras.spec.cornerStyle.cardRadius),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else extras.borderHairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_card_${spec.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                dots.forEach { dot ->
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(dot)
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = spec.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!spec.isBuiltIn) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "CUSTOM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${spec.tagline} • ${spec.fontPreset.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Active theme",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete custom theme",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SwatchPickerRow(
    swatches: List<String>,
    selectedHex: String,
    onPick: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        swatches.forEach { hex ->
            val color = parseHexColor(hex, Color.Cyan)
            val isSelected = selectedHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .clickable { onPick(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected swatch $hex",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalDevThemeExtras.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else extras.borderHairline
        ),
        modifier = modifier.height(40.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CssImportDialog(
    onDismiss: () -> Unit,
    onImport: (name: String, css: String) -> Unit
) {
    var name by remember { mutableStateOf("My Tailwind Theme") }
    var css by remember {
        mutableStateOf(
            ":root {\n  --background: #F8FAFC;\n  --primary: #0EA5E9;\n}\n.dark {\n  --background: #060913;\n  --surface: #0F172A;\n  --primary: #38BDF8;\n  --accent: #F59E0B;\n}"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import CSS / Tailwind Variables") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Theme Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = css,
                    onValueChange = { css = it },
                    label = { Text("Paste :root / .dark CSS variables") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onImport(name, css) }) {
                Text("Import & Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
