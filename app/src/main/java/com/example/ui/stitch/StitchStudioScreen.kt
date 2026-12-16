package com.example.ui.stitch

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.themes.GoogleStitchLiveThemePanel
import com.example.ui.themes.SaveLiveThemeDialog
import com.example.viewmodel.StitchGenState
import com.example.viewmodel.StitchOutputTab
import com.example.viewmodel.StitchViewModel
import com.example.viewmodel.ThemeViewModel

@Composable
fun StitchStudioScreen(
    stitchViewModel: StitchViewModel,
    themeViewModel: ThemeViewModel,
    activeTheme: DevThemeSpec,
    onApplyBlueprintPalette: (title: String, accentHex: String, surfaceHex: String) -> Unit,
    onOpenFullThemeStudio: () -> Unit,
    onCopyText: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalDevThemeExtras.current

    val prompt by stitchViewModel.prompt.collectAsStateWithLifecycle()
    val refImage by stitchViewModel.referenceImage.collectAsStateWithLifecycle()
    val selectedBlueprint by stitchViewModel.selectedBlueprint.collectAsStateWithLifecycle()
    val selectedTab by stitchViewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedChip by stitchViewModel.selectedFilterChip.collectAsStateWithLifecycle()
    val genState by stitchViewModel.genState.collectAsStateWithLifecycle()
    val savedBlueprints by stitchViewModel.savedBlueprints.collectAsStateWithLifecycle()
    val isLiveDraftActive by themeViewModel.isLiveDraftActive.collectAsStateWithLifecycle()
    val surfaceContrast by themeViewModel.surfaceContrast.collectAsStateWithLifecycle()

    var showSaveDraftDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            stitchViewModel.attachReferenceImage(context, uri)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(extras.uiDensity.contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Minimal Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Stitch Studio",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    onClick = {
                        if (prompt.isNotBlank()) onCopyText(prompt)
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://stitch.withgoogle.com"))
                        runCatching { context.startActivity(intent) }
                            .onFailure { onShowMessage("https://stitch.withgoogle.com") }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extras.borderHairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_google_stitch_web_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "stitch.withgoogle.com",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.open_google_stitch),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        // Live Google Stitch Theme Studio Panel (Obsidian, Crimson & Electric Blue)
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
                onRequestSaveTheme = { showSaveDraftDialog = true },
                collapsible = true,
                initiallyExpanded = true,
                onOpenFullThemeStudio = onOpenFullThemeStudio
            )
        }

        // Compact Prompt Input
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = stitchViewModel::onPromptChanged,
                    placeholder = { Text("Describe UI screen…") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extras.borderHairline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stitch_prompt_input")
                )

                refImage?.let { img ->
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
                            contentDescription = "Reference",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reference attached",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { stitchViewModel.clearReferenceImage() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove")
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
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stitch_attach_ref_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "Reference photo",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Button(
                        onClick = { stitchViewModel.generateScreen(activeTheme = activeTheme, isDark = extras.isDark) },
                        enabled = prompt.isNotBlank() && genState !is StitchGenState.Generating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("stitch_generate_button")
                    ) {
                        if (genState is StitchGenState.Generating) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text("Generate UI")
                        }
                    }
                }
            }
        }

        if (genState is StitchGenState.Error) {
            item {
                val errMsg = (genState as StitchGenState.Error).message
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        selectedBlueprint?.let { bp ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bp.entity.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                onApplyBlueprintPalette(
                                    bp.entity.title,
                                    bp.entity.accentHex,
                                    bp.entity.surfaceHex
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("apply_stitch_palette_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Use Palette", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StitchOutputTab.entries.forEach { tab ->
                            val active = tab == selectedTab
                            Surface(
                                onClick = { stitchViewModel.selectTab(tab) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else extras.borderHairline
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    when (selectedTab) {
                        StitchOutputTab.PREVIEW -> {
                            StitchCanvasPreview(
                                blueprint = bp,
                                selectedChip = selectedChip,
                                onSelectChip = { stitchViewModel.selectFilterChip(it) },
                                onPrimaryCtaClicked = { label -> onShowMessage(label) },
                                syncLiveTheme = isLiveDraftActive
                            )
                        }
                        StitchOutputTab.SPEC -> {
                            StitchCodeExportCard(
                                title = "design.md",
                                content = bp.entity.designSpecMarkdown,
                                onCopy = { onCopyText(bp.entity.designSpecMarkdown) }
                            )
                        }
                        StitchOutputTab.COMPOSE -> {
                            StitchCodeExportCard(
                                title = "Compose",
                                content = bp.entity.composeCodeSnippet,
                                onCopy = { onCopyText(bp.entity.composeCodeSnippet) }
                            )
                        }
                        StitchOutputTab.TOKENS -> {
                            val tokenText = ThemeTokenCodec.toTailwindConfig(activeTheme)
                            StitchCodeExportCard(
                                title = "CSS / Tailwind",
                                content = tokenText,
                                onCopy = { onCopyText(tokenText) }
                            )
                        }
                    }
                }
            }
        }

        if (savedBlueprints.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedBlueprints, key = { it.id }) { item ->
                        val isSelected = selectedBlueprint?.entity?.id == item.id
                        val dotColor = parseHexColor(item.accentHex, MaterialTheme.colorScheme.primary)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else extras.borderHairline
                            ),
                            modifier = Modifier
                                .width(196.dp)
                                .minimumInteractiveComponentSize()
                                .clickable { stitchViewModel.selectBlueprint(item) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { stitchViewModel.deleteBlueprint(item.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDraftDialog) {
        SaveLiveThemeDialog(
            initialName = "${activeTheme.name.removeSuffix(" Live")} Stitch",
            onDismiss = { showSaveDraftDialog = false },
            onSave = { name ->
                val saved = themeViewModel.saveLiveDraftAsTheme(name)
                showSaveDraftDialog = false
                onShowMessage("Saved \"$saved\"")
            }
        )
    }
}

@Composable
private fun StitchCodeExportCard(
    title: String,
    content: String,
    onCopy: () -> Unit
) {
    val extras = LocalDevThemeExtras.current
    Surface(
        shape = RoundedCornerShape(extras.animatedCardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.borderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy $title",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            SelectionContainer {
                Text(
                    text = content,
                    fontFamily = extras.monoFont,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }
        }
    }
}
