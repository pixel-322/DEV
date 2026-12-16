package com.example.ui.themes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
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
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.ThemeTokenCodec
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.AiThemeGenState
import com.example.viewmodel.ThemeViewModel
import com.example.viewmodel.TokenExportFormat

private enum class StudioTab(val label: String) {
    COLORS("Colors"),
    SURFACES("Surfaces"),
    FONTS("Fonts"),
    PRESETS("Presets")
}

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
    val isLiveDraftActive by themeViewModel.isLiveDraftActive.collectAsStateWithLifecycle()
    val surfaceContrast by themeViewModel.surfaceContrast.collectAsStateWithLifecycle()
    val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
    val uiDensity by themeViewModel.uiDensity.collectAsStateWithLifecycle()
    val fontScale by themeViewModel.fontScale.collectAsStateWithLifecycle()
    val themePrompt by themeViewModel.themePrompt.collectAsStateWithLifecycle()
    val inspirationImage by themeViewModel.inspirationImage.collectAsStateWithLifecycle()
    val aiState by themeViewModel.aiState.collectAsStateWithLifecycle()
    val exportFormat by themeViewModel.exportFormat.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(StudioTab.COLORS) }
    var showCssImportDialog by remember { mutableStateOf(false) }
    var showSaveDraftDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            themeViewModel.attachInspirationImage(context, uri)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(extras.uiDensity.contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("stitch_live_theme_studio")
    ) {
        // Header + Live Draft Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Stitch Theme Studio",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (isLiveDraftActive) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showCssImportDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .testTag("open_css_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("CSS", style = MaterialTheme.typography.labelMedium)
                    }
                }

                AnimatedVisibility(visible = isLiveDraftActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                themeViewModel.discardLiveDraft()
                                onShowMessage("Reverted live theme changes")
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("discard_live_draft_button")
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
                            onClick = { showSaveDraftDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("save_live_draft_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Save,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Theme")
                        }
                    }
                }
            }
        }

        // Real-Time Preview Stage
        item {
            LiveThemePreviewStage(activeTheme = activeTheme)
        }

        // Studio Control Tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioTab.entries.forEach { tab ->
                    StudioSelectablePill(
                        label = tab.label,
                        selected = tab == activeTab,
                        onClick = { activeTab = tab },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Active Studio Tab Content
        when (activeTab) {
            StudioTab.COLORS -> {
                item {
                    GoogleStitchLiveThemePanel(
                        tokens = extras.activeTokens,
                        isDark = extras.isDark,
                        isLiveDraftActive = isLiveDraftActive,
                        surfaceContrast = surfaceContrast,
                        onApplySignaturePreset = { preset ->
                            themeViewModel.applyLiveStitchAccentPreset(preset, extras.isDark)
                        },
                        onUpdateObsidianBase = { hex ->
                            themeViewModel.applyLiveObsidianBase(hex, extras.isDark)
                        },
                        onUpdateSurfaceContrast = { boost ->
                            themeViewModel.updateLiveSurfaceContrast(boost, extras.isDark)
                        },
                        onUpdateColorRole = { role, hex ->
                            themeViewModel.updateLiveColor(role, hex, extras.isDark)
                        },
                        onResetDraft = {
                            themeViewModel.discardLiveDraft()
                            onShowMessage("Reverted live theme changes")
                        },
                        onRequestSaveTheme = { showSaveDraftDialog = true }
                    )
                }

                item {
                    RealTimeColorPanel(
                        tokens = extras.activeTokens,
                        isDark = extras.isDark,
                        onUpdateColor = { role, hex ->
                            themeViewModel.updateLiveColor(role, hex, extras.isDark)
                        }
                    )
                }
            }

            StudioTab.SURFACES -> {
                item {
                    RealTimeSurfacePanel(
                        activeTheme = activeTheme,
                        tokens = extras.activeTokens,
                        themeMode = themeMode,
                        isDark = extras.isDark,
                        surfaceContrast = surfaceContrast,
                        uiDensity = uiDensity,
                        onSetThemeMode = themeViewModel::setThemeMode,
                        onApplySurfacePreset = themeViewModel::applyLiveSurfaceTone,
                        onUpdateSurfaceContrast = { boost ->
                            themeViewModel.updateLiveSurfaceContrast(boost, extras.isDark)
                        },
                        onUpdateSurfaceColor = { role, hex ->
                            themeViewModel.updateLiveColor(role, hex, extras.isDark)
                        },
                        onUpdateCornerStyle = themeViewModel::updateLiveCornerStyle,
                        onUpdateBubbleStyle = themeViewModel::updateLiveBubbleStyle,
                        onSetUiDensity = themeViewModel::setUiDensity
                    )
                }
            }

            StudioTab.FONTS -> {
                item {
                    RealTimeFontPanel(
                        selectedFont = activeTheme.fontPreset,
                        fontScale = fontScale,
                        onSelectFont = themeViewModel::updateLiveFont,
                        onSelectFontScale = themeViewModel::setFontScale
                    )
                }
            }

            StudioTab.PRESETS -> {
                item {
                    StitchAiThemeCard(
                        themePrompt = themePrompt,
                        inspirationImage = inspirationImage,
                        aiState = aiState,
                        onPromptChange = themeViewModel::onThemePromptChanged,
                        onPickPhoto = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearPhoto = themeViewModel::clearInspirationImage,
                        onGenerate = { themeViewModel.generateAiTheme() }
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SAVED & BUILT-IN THEMES (${allThemes.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        allThemes.forEach { spec ->
                            ThemeGalleryCard(
                                spec = spec,
                                isSelected = !isLiveDraftActive && spec.id == activeTheme.id,
                                onSelect = { themeViewModel.selectTheme(spec.id) },
                                onDelete = if (!spec.isBuiltIn) {
                                    { themeViewModel.deleteCustomTheme(spec.id) }
                                } else null
                            )
                        }
                    }
                }

                item {
                    TokenExportCard(
                        activeTheme = activeTheme,
                        exportFormat = exportFormat,
                        onSelectFormat = themeViewModel::selectExportFormat,
                        onCopyText = onCopyText
                    )
                }
            }
        }
    }

    if (showSaveDraftDialog) {
        SaveLiveThemeDialog(
            initialName = "${activeTheme.name.removeSuffix(" Live")} Custom",
            onDismiss = { showSaveDraftDialog = false },
            onSave = { name ->
                val saved = themeViewModel.saveLiveDraftAsTheme(name)
                showSaveDraftDialog = false
                onShowMessage("Saved \"$saved\"")
            }
        )
    }

    if (showCssImportDialog) {
        CssImportDialog(
            onDismiss = { showCssImportDialog = false },
            onImport = { name, css ->
                val ok = themeViewModel.importFromCssVariables(css, name)
                if (ok) {
                    showCssImportDialog = false
                    onShowMessage("Imported \"$name\"")
                } else {
                    onShowMessage("Paste valid CSS custom properties like --primary: #22D3EE;")
                }
            }
        )
    }
}

@Composable
private fun StitchAiThemeCard(
    themePrompt: String,
    inspirationImage: com.example.viewmodel.PendingAttachment?,
    aiState: AiThemeGenState,
    onPromptChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onGenerate: () -> Unit
) {
    val extras = LocalDevThemeExtras.current
    Surface(
        shape = RoundedCornerShape(extras.animatedCardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Stitch AI Synthesizer",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            OutlinedTextField(
                value = themePrompt,
                onValueChange = onPromptChange,
                placeholder = { Text(stringResource(R.string.theme_prompt_placeholder)) },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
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
                        .padding(6.dp)
                ) {
                    Image(
                        bitmap = img.bitmap.asImageBitmap(),
                        contentDescription = "Theme inspiration photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reference photo attached",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearPhoto) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove photo")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickPhoto,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = "Pick photo",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Photo")
                }

                Button(
                    onClick = onGenerate,
                    enabled = (themePrompt.isNotBlank() || inspirationImage != null) && aiState !is AiThemeGenState.Generating,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("generate_ai_theme_button")
                ) {
                    if (aiState is AiThemeGenState.Generating) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating…")
                    } else {
                        Text("Generate & Apply")
                    }
                }
            }

            when (aiState) {
                is AiThemeGenState.Success -> {
                    Text(
                        text = "Applied \"${aiState.themeName}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                is AiThemeGenState.Error -> {
                    Text(
                        text = aiState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun TokenExportCard(
    activeTheme: DevThemeSpec,
    exportFormat: TokenExportFormat,
    onSelectFormat: (TokenExportFormat) -> Unit,
    onCopyText: (String) -> Unit
) {
    val extras = LocalDevThemeExtras.current
    val exportedCode = remember(activeTheme, exportFormat) {
        when (exportFormat) {
            TokenExportFormat.CSS_VARS -> ThemeTokenCodec.toCssVariables(activeTheme)
            TokenExportFormat.TAILWIND -> ThemeTokenCodec.toTailwindConfig(activeTheme)
            TokenExportFormat.COMPOSE -> ThemeTokenCodec.toComposeTokens(activeTheme)
        }
    }

    Surface(
        shape = RoundedCornerShape(extras.animatedCardRadius),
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
                        .size(48.dp)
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
                    StudioSelectablePill(
                        label = fmt.label,
                        selected = fmt == exportFormat,
                        onClick = { onSelectFormat(fmt) }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, extras.borderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        text = exportedCode,
                        fontFamily = extras.monoFont,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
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
        shape = RoundedCornerShape(extras.animatedCardRadius),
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
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                dots.forEach { dot ->
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(dot)
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.fontPreset.label,
                    style = MaterialTheme.typography.bodySmall,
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
                        contentDescription = "Active theme",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete theme",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SaveLiveThemeDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Live Theme") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Theme Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_live_theme_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CssImportDialog(
    onDismiss: () -> Unit,
    onImport: (name: String, css: String) -> Unit
) {
    var name by remember { mutableStateOf("My Stitch Theme") }
    var css by remember {
        mutableStateOf(
            ":root {\n  --background: #F8FAFC;\n  --primary: #0EA5E9;\n}\n.dark {\n  --background: #060913;\n  --surface: #0F172A;\n  --primary: #38BDF8;\n  --accent: #F59E0B;\n}"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import CSS Variables") },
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
                    label = { Text(":root / .dark CSS variables") },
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
