package com.example.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.PreparedDocument
import com.example.ai.ReasoningDomain
import com.example.data.local.HydrogenThinkingDepth
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.Surface25D
import com.example.viewmodel.PendingAttachment

@Composable
internal fun ObsidianPromptComposer(
    inputText: String,
    onInputChange: (String) -> Unit,
    pendingAttachment: PendingAttachment?,
    pendingDocument: PreparedDocument?,
    onClearAttachment: () -> Unit,
    onClearDocument: () -> Unit,
    onPickImage: () -> Unit,
    onPickDocument: () -> Unit,
    thinkingDepth: HydrogenThinkingDepth,
    onToggleDeepThink: () -> Unit,
    webSearchEnabled: Boolean,
    onToggleWebSearch: () -> Unit,
    reasoningDomain: ReasoningDomain,
    onSelectDomain: (ReasoningDomain) -> Unit,
    onStartVoiceInput: () -> Unit,
    isBusy: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalDevThemeExtras.current
    var isFocused by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showDomainMenu by remember { mutableStateOf(false) }

    val deepThinkActive = thinkingDepth == HydrogenThinkingDepth.HIGH
    val canSend = inputText.isNotBlank() || pendingAttachment != null || pendingDocument != null
    val focusLift by animateDpAsState(
        targetValue = if (isFocused) (-2).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "composer_lift"
    )
    val focusElevation by animateDpAsState(
        targetValue = if (isFocused) 18.dp else 10.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "composer_elev"
    )

    Surface25D(
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        accentRimColor = if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else null,
        depth = 3.dp,
        shadowElevation = focusElevation,
        modifier = modifier
            .fillMaxWidth()
            .offset(y = focusLift)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 10.dp)
        ) {
            AnimatedVisibility(visible = pendingAttachment != null, enter = fadeIn(), exit = fadeOut()) {
                pendingAttachment?.let { att ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, extras.borderHairline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Image(
                            bitmap = att.bitmap.asImageBitmap(),
                            contentDescription = "Attached image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Photo attached",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearAttachment, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove image",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = pendingDocument != null, enter = fadeIn(), exit = fadeOut()) {
                pendingDocument?.let { doc ->
                    val sizeKb = (doc.sizeBytes / 1024L).coerceAtLeast(1L)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, extras.borderHairline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${doc.typeBadge} • ${sizeKb} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onClearDocument,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("clear_document_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove document",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Borderless obsidian prompt input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp, top = 2.dp, bottom = 10.dp)
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = if (webSearchEnabled) "Search web with Dev AI…" else stringResource(R.string.chat_input_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
                BasicTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("chat_prompt_input")
                )
            }

            // Bottom tool row inside floating composer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Consolidated + Attach button
                Box {
                    IconButton(
                        onClick = { showAttachMenu = true },
                        enabled = !isBusy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("attach_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Attach photo or file",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showAttachMenu,
                        onDismissRequest = { showAttachMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Attach Photo") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showAttachMenu = false
                                onPickImage()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Attach PDF / Office") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showAttachMenu = false
                                onPickDocument()
                            }
                        )
                    }
                }

                // Compact scrollable pill controls (Deep Think, Web, Mode)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ComposerTogglePill(
                        label = "Deep Think",
                        icon = Icons.Filled.Psychology,
                        active = deepThinkActive,
                        testTag = "thinking_depth_button",
                        onClick = onToggleDeepThink
                    )
                    ComposerTogglePill(
                        label = stringResource(R.string.web_search_label),
                        icon = Icons.Filled.Public,
                        active = webSearchEnabled,
                        testTag = "toggle_web_search_button",
                        onClick = onToggleWebSearch
                    )
                    Box {
                        val isSpecialDomain = reasoningDomain != ReasoningDomain.GENERAL
                        Surface(
                            onClick = { showDomainMenu = true },
                            shape = RoundedCornerShape(50),
                            color = if (isSpecialDomain) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            else Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (isSpecialDomain) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                else extras.borderHairline.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(34.dp)
                                .testTag("reasoning_domain_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = reasoningDomain.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSpecialDomain) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showDomainMenu,
                            onDismissRequest = { showDomainMenu = false }
                        ) {
                            ReasoningDomain.entries.forEach { domain ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = domain.label,
                                            color = if (domain == reasoningDomain) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        showDomainMenu = false
                                        onSelectDomain(domain)
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Microphone speech-to-text button
                IconButton(
                    onClick = onStartVoiceInput,
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_dictation_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = stringResource(R.string.voice_dictation),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Primary Send / Stop circular button
                if (isBusy) {
                    Surface(
                        onClick = onStop,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .testTag("stop_generation_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop generating",
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onSend,
                        enabled = canSend,
                        shape = CircleShape,
                        color = if (canSend) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .testTag("send_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ArrowUpward,
                                contentDescription = "Send prompt",
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerTogglePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val extras = LocalDevThemeExtras.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            else extras.borderHairline.copy(alpha = 0.7f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
