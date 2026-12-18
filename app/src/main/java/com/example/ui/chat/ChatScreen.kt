package com.example.ui.chat

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.AiModelEngine
import com.example.ai.ReasoningDomain
import com.example.ai.SUPPORTED_DOCUMENT_MIME_TYPES
import com.example.data.local.ChatExportFormat
import com.example.data.local.ChatExportPayload
import com.example.data.local.HydrogenThinkingDepth
import com.example.ui.DevDestination
import com.example.ui.components.DevBrandEmblem
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.Surface25D
import com.example.viewmodel.ChatStreamState
import com.example.viewmodel.ChatViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private data class StarterPrompt(
    val label: String,
    val prompt: String,
    val domain: ReasoningDomain
)

private val OBSIDIAN_STARTERS = listOf(
    StarterPrompt(
        label = "Plan my day",
        prompt = "Build a crisp, realistic hourly schedule for a focused 8-hour workday with deep-work blocks and breaks.",
        domain = ReasoningDomain.GENERAL
    ),
    StarterPrompt(
        label = "Debug Kotlin code",
        prompt = "Explain common Kotlin Coroutines memory leaks in Android ViewModels and show the exact safe pattern.",
        domain = ReasoningDomain.GENERAL
    ),
    StarterPrompt(
        label = "Logic proof",
        prompt = "Prove ∀x (S(b,x) ↔ ¬S(x,x)) is unsatisfiable in first-order logic.",
        domain = ReasoningDomain.LOGIC_REASONING
    ),
    StarterPrompt(
        label = "3-qubit GHZ state",
        prompt = "Derive the 3-qubit GHZ state (|000⟩+|111⟩)/√2 from |000⟩ with exact gates and Qiskit code.",
        domain = ReasoningDomain.QUANTUM_COMPUTING
    )
)

@Composable
fun ChatScreen(
    chatViewModel: ChatViewModel,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onNavigateDestination: (DevDestination) -> Unit,
    onOpenAboutFounder: () -> Unit,
    onCopyText: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = LocalDevThemeExtras.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val listState = rememberLazyListState()

    val messages by chatViewModel.messages.collectAsStateWithLifecycle()
    val activeSessionId by chatViewModel.activeSessionId.collectAsStateWithLifecycle()
    val highlightedMessageId by chatViewModel.highlightedMessageId.collectAsStateWithLifecycle()
    val drawerSearchQuery by chatViewModel.drawerSearchQuery.collectAsStateWithLifecycle()
    val drawerResults by chatViewModel.drawerSearchResults.collectAsStateWithLifecycle()
    val thinkingDepth by chatViewModel.thinkingDepth.collectAsStateWithLifecycle()
    val reasoningDomain by chatViewModel.reasoningDomain.collectAsStateWithLifecycle()
    val modelEngine by chatViewModel.modelEngine.collectAsStateWithLifecycle()
    val webSearchEnabled by chatViewModel.webSearchEnabled.collectAsStateWithLifecycle()
    val offlineModeEnabled by chatViewModel.offlineModeEnabled.collectAsStateWithLifecycle()
    val streamState by chatViewModel.streamState.collectAsStateWithLifecycle()
    val pendingAttachment by chatViewModel.pendingAttachment.collectAsStateWithLifecycle()
    val pendingDocument by chatViewModel.pendingDocument.collectAsStateWithLifecycle()
    val inputText by chatViewModel.inputText.collectAsStateWithLifecycle()

    val isBusy = streamState is ChatStreamState.Loading || streamState is ChatStreamState.Streaming
    val isOnline = rememberIsNetworkOnline(context)
    val useOfflineEngine = !isOnline || offlineModeEnabled
    var showEngineMenu by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<ChatExportPayload?>(null) }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    // Photo & Document Pickers (zero storage permission)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) chatViewModel.attachImage(context, uri)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) chatViewModel.attachDocument(context, uri)
    }

    // Native Speech-to-Text Voice Dictation
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                chatViewModel.appendDictatedPrompt(spoken)
            }
        }
    }

    fun launchSpeechRecognizer() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Dev AI")
        }
        runCatching { voiceLauncher.launch(intent) }
            .onFailure { onShowMessage("Voice recognition is unavailable on this device.") }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchSpeechRecognizer()
        else onShowMessage("Microphone permission is needed for voice input.")
    }

    fun requestVoiceDictation() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) launchSpeechRecognizer()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // Active Chat SAF Exporters (zero storage permission)
    val saveMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ChatExportFormat.MARKDOWN.mimeType)
    ) { uri ->
        val payload = pendingExport
        pendingExport = null
        if (uri != null && payload != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payload.content.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                onShowMessage(if (ok) "Exported ${payload.fileName}" else "Export failed")
            }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ChatExportFormat.JSON.mimeType)
    ) { uri ->
        val payload = pendingExport
        pendingExport = null
        if (uri != null && payload != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payload.content.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                onShowMessage(if (ok) "Exported ${payload.fileName}" else "Export failed")
            }
        }
    }

    val savePlainTextLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ChatExportFormat.PLAIN_TEXT.mimeType)
    ) { uri ->
        val payload = pendingExport
        pendingExport = null
        if (uri != null && payload != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payload.content.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                onShowMessage(if (ok) "Exported ${payload.fileName}" else "Export failed")
            }
        }
    }

    fun launchSavePayload(payload: ChatExportPayload, format: ChatExportFormat) {
        pendingExport = payload
        when (format) {
            ChatExportFormat.MARKDOWN -> saveMarkdownLauncher.launch(payload.fileName)
            ChatExportFormat.JSON -> saveJsonLauncher.launch(payload.fileName)
            ChatExportFormat.PLAIN_TEXT -> savePlainTextLauncher.launch(payload.fileName)
        }
    }

    fun shareExportPayload(payload: ChatExportPayload) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, payload.fileName)
            putExtra(Intent.EXTRA_TEXT, payload.content)
        }
        runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share chat")) }
    }

    LaunchedEffect(messages.size, streamState) {
        if (highlightedMessageId == null && (messages.isNotEmpty() || isBusy)) {
            val targetIdx = (messages.size + (if (isBusy) 1 else 0) - 1).coerceAtLeast(0)
            listState.animateScrollToItem(targetIdx)
        }
    }

    LaunchedEffect(highlightedMessageId, messages) {
        val targetId = highlightedMessageId ?: return@LaunchedEffect
        val idx = messages.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            listState.animateScrollToItem(idx)
            delay(2600L)
            chatViewModel.clearHighlightedMessage()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DevNavigationDrawerContent(
                searchQuery = drawerSearchQuery,
                onSearchQueryChange = chatViewModel::onDrawerSearchChanged,
                results = drawerResults,
                activeSessionId = activeSessionId,
                isSignedIn = isSignedIn,
                isSigningIn = isSigningIn,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                onSignInWithGoogle = {
                    scope.launch { drawerState.close() }
                    onSignInWithGoogle()
                },
                onSignOut = {
                    scope.launch { drawerState.close() }
                    onSignOut()
                },
                onNewChat = {
                    chatViewModel.startNewSession()
                    scope.launch { drawerState.close() }
                },
                onOpenResult = { result ->
                    chatViewModel.openSearchResult(result)
                    scope.launch { drawerState.close() }
                },
                onDeleteSession = { chatViewModel.deleteSession(it) },
                onNavigateDestination = { dest ->
                    scope.launch { drawerState.close() }
                    onNavigateDestination(dest)
                },
                onOpenAboutFounder = {
                    scope.launch { drawerState.close() }
                    onOpenAboutFounder()
                },
                onCloseDrawer = { scope.launch { drawerState.close() } }
            )
        },
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("chat_screen")
        ) {
            // Minimal Obsidian Phone Header (56dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { scope.launch { drawerState.open() } },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Open menu",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                // Engine status pill (switch between Online Gemini 4 and Local Offline Engine)
                Box {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { showEngineMenu = true }
                            )
                            .testTag("model_engine_button")
                    ) {
                        Surface25D(
                            shape = RoundedCornerShape(50),
                            containerColor = MaterialTheme.colorScheme.surface,
                            depth = 2.dp,
                            shadowElevation = 5.dp,
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (!useOfflineEngine) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.tertiary
                                        )
                                )
                                Text(
                                    text = if (useOfflineEngine) "Local Offline" else modelEngine.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Select engine mode",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = showEngineMenu,
                        onDismissRequest = { showEngineMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(modelEngine.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Cloud,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = if (!offlineModeEnabled) {
                                { Icon(imageVector = Icons.Filled.Check, contentDescription = null) }
                            } else null,
                            onClick = {
                                chatViewModel.setOfflineMode(false)
                                showEngineMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Local Offline Engine") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = if (offlineModeEnabled) {
                                { Icon(imageVector = Icons.Filled.Check, contentDescription = null) }
                            } else null,
                            onClick = {
                                chatViewModel.setOfflineMode(true)
                                showEngineMenu = false
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (activeSessionId != null && messages.isNotEmpty()) {
                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_export_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = stringResource(R.string.export_chat),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = { onNavigateDestination(DevDestination.THEMES) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("header_theme_studio_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = stringResource(R.string.nav_themes),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = { chatViewModel.startNewSession() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("header_new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.new_chat),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { onNavigateDestination(DevDestination.SETTINGS) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("header_settings_button")
                ) {
                    DevBrandEmblem(
                        size = 30.dp,
                        cornerRadius = 8.dp,
                        contentDescription = stringResource(R.string.nav_settings)
                    )
                }
            }

            AnimatedVisibility(visible = useOfflineEngine, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("offline_status_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudOff,
                            contentDescription = "Offline",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (!isOnline) {
                                "Offline — local math, algebra, logic, quantum circuits & docs run on-device."
                            } else {
                                "Local Offline Engine active — exact deterministic solvers without cloud calls."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Main Conversation Feed or Obsidian Empty Hero
            if (messages.isEmpty() && !isBusy && streamState !is ChatStreamState.Error) {
                ObsidianEmptyHero(
                    onSelectStarter = { starter ->
                        if (useOfflineEngine) {
                            chatViewModel.solveOfflineLocally(
                                overridePrompt = starter.prompt,
                                overrideDomain = starter.domain
                            )
                        } else {
                            chatViewModel.sendMessage(
                                overridePrompt = starter.prompt,
                                overrideDomain = starter.domain
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("chat_messages_list")
                ) {
                    items(messages, key = { it.id }) { message ->
                        ChatMessageBubble(
                            message = message,
                            onCopy = onCopyText,
                            isHighlighted = message.id == highlightedMessageId
                        )
                    }

                    when (val state = streamState) {
                        ChatStreamState.Loading -> {
                            item(key = "streaming_loading") {
                                StreamingAssistantBubble(streamingText = null, onCopyCode = onCopyText)
                            }
                        }
                        is ChatStreamState.Streaming -> {
                            item(key = "streaming_active") {
                                StreamingAssistantBubble(streamingText = state.text, onCopyCode = onCopyText)
                            }
                        }
                        is ChatStreamState.Error -> {
                            item(key = "stream_error") {
                                val hasRetryPayload = !state.retryPrompt.isNullOrBlank() ||
                                    state.retryAttachment != null ||
                                    state.retryDocument != null
                                ChatErrorBanner(
                                    message = state.message,
                                    canRetry = hasRetryPayload,
                                    onRetry = {
                                        val prompt = state.retryPrompt
                                        val att = state.retryAttachment
                                        val doc = state.retryDocument
                                        chatViewModel.dismissError()
                                        if (hasRetryPayload) {
                                            chatViewModel.sendMessage(
                                                overridePrompt = prompt,
                                                overrideAttachment = att,
                                                overrideDocument = doc
                                            )
                                        }
                                    },
                                    onSolveOffline = if (hasRetryPayload) {
                                        {
                                            val prompt = state.retryPrompt
                                            val att = state.retryAttachment
                                            val doc = state.retryDocument
                                            chatViewModel.dismissError()
                                            chatViewModel.solveOfflineLocally(
                                                overridePrompt = prompt,
                                                overrideAttachment = att,
                                                overrideDocument = doc
                                            )
                                        }
                                    } else null,
                                    onDismiss = chatViewModel::dismissError
                                )
                            }
                        }
                        ChatStreamState.Idle -> Unit
                    }
                }
            }

            // Floating Obsidian Prompt Composer
            ObsidianPromptComposer(
                inputText = inputText,
                onInputChange = chatViewModel::onInputChanged,
                pendingAttachment = pendingAttachment,
                pendingDocument = pendingDocument,
                onClearAttachment = chatViewModel::clearAttachment,
                onClearDocument = chatViewModel::clearDocument,
                onPickImage = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onPickDocument = {
                    documentPickerLauncher.launch(SUPPORTED_DOCUMENT_MIME_TYPES)
                },
                thinkingDepth = thinkingDepth,
                onToggleDeepThink = {
                    chatViewModel.setThinkingDepth(
                        if (thinkingDepth == HydrogenThinkingDepth.HIGH) HydrogenThinkingDepth.LOW
                        else HydrogenThinkingDepth.HIGH
                    )
                },
                webSearchEnabled = webSearchEnabled,
                onToggleWebSearch = chatViewModel::toggleWebSearch,
                reasoningDomain = reasoningDomain,
                onSelectDomain = chatViewModel::setReasoningDomain,
                onStartVoiceInput = { requestVoiceDictation() },
                isBusy = isBusy,
                onSend = {
                    if (useOfflineEngine) {
                        chatViewModel.solveOfflineLocally()
                    } else {
                        chatViewModel.sendMessage()
                    }
                },
                onStop = chatViewModel::stopGeneration
            )
        }
    }

    val currentExportSessionId = activeSessionId
    if (showExportDialog && currentExportSessionId != null) {
        ChatExportModalDialog(
            sessionId = currentExportSessionId,
            buildExport = { id, opts -> chatViewModel.buildSessionExport(id, opts) },
            onCopyPayload = { payload ->
                onCopyText(payload.content)
                showExportDialog = false
            },
            onSharePayload = { payload ->
                shareExportPayload(payload)
                showExportDialog = false
            },
            onSavePayload = { payload, format ->
                showExportDialog = false
                launchSavePayload(payload, format)
            },
            onDismiss = { showExportDialog = false }
        )
    }
}

@Composable
private fun rememberIsNetworkOnline(context: Context): Boolean {
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    fun checkNow(): Boolean {
        val active = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    var isOnline by remember { mutableStateOf(checkNow()) }
    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }
            override fun onLost(network: Network) {
                isOnline = checkNow()
            }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                isOnline = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }
    return isOnline
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObsidianEmptyHero(
    onSelectStarter: (StarterPrompt) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalDevThemeExtras.current
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(104.dp)
                .drawBehind {
                    if (extras.isDark) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.24f),
                                    accent.copy(alpha = 0.08f),
                                    Color.Transparent
                                ),
                                radius = size.minDimension * 0.65f
                            ),
                            radius = size.minDimension * 0.65f
                        )
                    }
                }
        ) {
            DevBrandEmblem(
                size = 72.dp,
                cornerRadius = 18.dp,
                shadowElevation = 14.dp,
                borderColor = extras.borderHairline.copy(alpha = 0.9f),
                spotColor = primary.copy(alpha = 0.45f),
                contentDescription = "Dev AI"
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Hello",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "What are we building today?",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OBSIDIAN_STARTERS.forEachIndexed { idx, starter ->
                Surface25D(
                    onClick = { onSelectStarter(starter) },
                    shape = RoundedCornerShape(50),
                    containerColor = MaterialTheme.colorScheme.surface,
                    depth = 2.dp,
                    shadowElevation = 6.dp,
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .testTag("starter_chip_$idx")
                ) {
                    Text(
                        text = starter.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
            }
        }
    }
}
