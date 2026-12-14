package com.example.ui.library

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ChatExportFormat
import com.example.data.local.ChatExportPayload
import com.example.data.local.ChatSearchResult
import com.example.data.local.ChatSearchScope
import com.example.data.local.ChatSessionSummary
import com.example.data.local.HydrogenThinkingDepth
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.Surface25D
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.SemanticSearchState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TimeBucket(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_7_DAYS("Previous 7 Days"),
    EARLIER("Earlier")
}

@Composable
fun ChatLibraryScreen(
    chatViewModel: ChatViewModel,
    onOpenSearchResult: (ChatSearchResult) -> Unit,
    onStartNewChat: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val extras = LocalDevThemeExtras.current
    val keywordResults by chatViewModel.searchResults.collectAsStateWithLifecycle()
    val semanticState by chatViewModel.semanticSearchState.collectAsStateWithLifecycle()
    val searchQuery by chatViewModel.librarySearchQuery.collectAsStateWithLifecycle()
    val searchScope by chatViewModel.librarySearchScope.collectAsStateWithLifecycle()
    val activeSessionId by chatViewModel.activeSessionId.collectAsStateWithLifecycle()

    var renamingSession by remember { mutableStateOf<ChatSessionSummary?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showExportAllMenu by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<ChatExportPayload?>(null) }

    val saveMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ChatExportFormat.MARKDOWN.mimeType)
    ) { uri ->
        val payload = pendingExport
        pendingExport = null
        if (uri != null && payload != null) {
            coroutineScope.launch {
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
            coroutineScope.launch {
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

    fun launchSave(payload: ChatExportPayload?, format: ChatExportFormat) {
        if (payload == null) {
            onShowMessage("No chat history to export")
            return
        }
        pendingExport = payload
        when (format) {
            ChatExportFormat.MARKDOWN -> saveMarkdownLauncher.launch(payload.fileName)
            ChatExportFormat.JSON -> saveJsonLauncher.launch(payload.fileName)
        }
    }

    fun sharePayload(payload: ChatExportPayload?, title: String) {
        if (payload == null) {
            onShowMessage("No chat history to share")
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, payload.content)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, title)) }
    }

    val keywords = remember(searchQuery) {
        searchQuery.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }
    val isSearching = keywords.isNotEmpty()
    val isSemanticActive = semanticState is SemanticSearchState.Results
    val displayedResults = when (val st = semanticState) {
        is SemanticSearchState.Results -> st.items
        else -> keywordResults
    }
    val totalMatches = remember(keywordResults, isSearching) {
        if (isSearching) keywordResults.sumOf { it.matchCount } else 0
    }
    val groupedResults = remember(displayedResults, isSemanticActive) {
        if (isSemanticActive) emptyList() else groupByTimeBucket(displayedResults)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_library_screen")
    ) {
        Surface25D(
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            depth = 4.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.library_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, extras.borderHairline)
                    ) {
                        Text(
                            text = displayedResults.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (displayedResults.isNotEmpty()) {
                        Box {
                            IconButton(
                                onClick = { showExportAllMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("library_export_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = stringResource(R.string.export_all_chats),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            DropdownMenu(
                                expanded = showExportAllMenu,
                                onDismissRequest = { showExportAllMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Export All (.md)") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showExportAllMenu = false
                                        coroutineScope.launch {
                                            launchSave(
                                                chatViewModel.buildAllChatsExport(ChatExportFormat.MARKDOWN),
                                                ChatExportFormat.MARKDOWN
                                            )
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export All (.json)") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showExportAllMenu = false
                                        coroutineScope.launch {
                                            launchSave(
                                                chatViewModel.buildAllChatsExport(ChatExportFormat.JSON),
                                                ChatExportFormat.JSON
                                            )
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share All History") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Share,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showExportAllMenu = false
                                        coroutineScope.launch {
                                            sharePayload(
                                                chatViewModel.buildAllChatsExport(ChatExportFormat.MARKDOWN),
                                                "Dev AI Chat History"
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                    Surface25D(
                        onClick = onStartNewChat,
                        shape = RoundedCornerShape(12.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        accentRimColor = MaterialTheme.colorScheme.primary,
                        depth = 3.dp,
                        shadowElevation = 7.dp,
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("library_new_chat_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.new_chat),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = chatViewModel::onLibrarySearchChanged,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.library_search_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search chats",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { chatViewModel.onLibrarySearchChanged("") },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("library_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(extras.spec.cornerStyle.inputRadius),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extras.borderHairline,
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input")
                )

                AnimatedVisibility(visible = isSearching) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ChatSearchScope.entries.forEach { scope ->
                                val selected = !isSemanticActive && scope == searchScope
                                Surface25D(
                                    onClick = { chatViewModel.onLibrarySearchScopeChanged(scope) },
                                    shape = RoundedCornerShape(9.dp),
                                    containerColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    accentRimColor = if (selected) MaterialTheme.colorScheme.primary else null,
                                    depth = if (selected) 2.5.dp else 1.5.dp,
                                    shadowElevation = if (selected) 5.dp else 2.dp,
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("library_search_scope_${scope.name.lowercase()}")
                                ) {
                                    Text(
                                        text = scope.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            val isSmartLoading = semanticState is SemanticSearchState.Searching
                            Surface25D(
                                onClick = {
                                    if (isSemanticActive) chatViewModel.clearSemanticSearch()
                                    else chatViewModel.runSemanticSearch()
                                },
                                shape = RoundedCornerShape(9.dp),
                                containerColor = if (isSemanticActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                accentRimColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                depth = 2.5.dp,
                                shadowElevation = 6.dp,
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("library_smart_match_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    if (isSmartLoading) {
                                        CircularProgressIndicator(
                                            strokeWidth = 1.8.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (isSemanticActive) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.smart_match_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSemanticActive) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        val statsText = when (val st = semanticState) {
                            is SemanticSearchState.Searching -> "Ranking chats by semantic similarity…"
                            is SemanticSearchState.Results -> "Smart Match • ${st.items.size} ranked"
                            is SemanticSearchState.Error -> st.message
                            SemanticSearchState.Idle -> if (keywordResults.isEmpty()) "0 keyword matches • Try Smart Match"
                            else "${keywordResults.size} ${if (keywordResults.size == 1) "chat" else "chats"} • $totalMatches ${if (totalMatches == 1) "hit" else "hits"}"
                        }
                        Text(
                            text = statsText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (semanticState is SemanticSearchState.Error) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("library_search_stats")
                        )
                    }
                }
            }
        }

        if (displayedResults.isEmpty()) {
            LibraryEmptyState(
                isSearchFiltered = isSearching,
                canTrySmartMatch = isSearching && !isSemanticActive && semanticState !is SemanticSearchState.Searching,
                onTrySmartMatch = { chatViewModel.runSemanticSearch() },
                onClearSearch = {
                    chatViewModel.onLibrarySearchChanged("")
                    chatViewModel.onLibrarySearchScopeChanged(ChatSearchScope.ALL)
                },
                onStartNewChat = onStartNewChat,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = extras.uiDensity.contentPadding,
                    vertical = 10.dp
                ),
                verticalArrangement = Arrangement.spacedBy(extras.uiDensity.itemSpacing),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("library_sessions_list")
            ) {
                if (isSemanticActive) {
                    item(key = "semantic_header") {
                        Text(
                            text = "SEMANTIC RANKING",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }
                    items(displayedResults, key = { "sem_${it.summary.id}" }) { result ->
                        ChatLibraryCard(
                            result = result,
                            keywords = keywords,
                            isActive = result.summary.id == activeSessionId,
                            onClick = { onOpenSearchResult(result) },
                            onExport = { format ->
                                coroutineScope.launch {
                                    launchSave(chatViewModel.buildSessionExport(result.summary.id, format), format)
                                }
                            },
                            onShare = {
                                coroutineScope.launch {
                                    sharePayload(
                                        chatViewModel.buildSessionExport(result.summary.id, ChatExportFormat.MARKDOWN),
                                        result.summary.title.ifBlank { "Dev AI Chat" }
                                    )
                                }
                            },
                            onRename = {
                                renamingSession = result.summary
                                renameText = result.summary.title
                            },
                            onDelete = { chatViewModel.deleteSession(result.summary.id) }
                        )
                    }
                } else {
                    groupedResults.forEach { (bucket, itemsInBucket) ->
                        item(key = "bucket_${bucket.name}") {
                            Text(
                                text = bucket.label.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
                            )
                        }
                        items(itemsInBucket, key = { it.summary.id }) { result ->
                            ChatLibraryCard(
                                result = result,
                                keywords = keywords,
                                isActive = result.summary.id == activeSessionId,
                                onClick = { onOpenSearchResult(result) },
                                onExport = { format ->
                                    coroutineScope.launch {
                                        launchSave(chatViewModel.buildSessionExport(result.summary.id, format), format)
                                    }
                                },
                                onShare = {
                                    coroutineScope.launch {
                                        sharePayload(
                                            chatViewModel.buildSessionExport(result.summary.id, ChatExportFormat.MARKDOWN),
                                            result.summary.title.ifBlank { "Dev AI Chat" }
                                        )
                                    }
                                },
                                onRename = {
                                    renamingSession = result.summary
                                    renameText = result.summary.title
                                },
                                onDelete = { chatViewModel.deleteSession(result.summary.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    renamingSession?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingSession = null },
            title = { Text(stringResource(R.string.rename_chat), style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    placeholder = { Text("Chat title") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_chat_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        chatViewModel.renameSession(target.id, renameText)
                        renamingSession = null
                    },
                    enabled = renameText.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingSession = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChatLibraryCard(
    result: ChatSearchResult,
    keywords: List<String>,
    isActive: Boolean,
    onClick: () -> Unit,
    onExport: (ChatExportFormat) -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val summary = result.summary
    val extras = LocalDevThemeExtras.current
    var showExportMenu by remember { mutableStateOf(false) }
    val highlightBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    val highlightFg = MaterialTheme.colorScheme.onSurface

    val depthBadge = remember(summary.thinkingDepth) {
        runCatching { HydrogenThinkingDepth.valueOf(summary.thinkingDepth).badge }
            .getOrDefault(HydrogenThinkingDepth.LOW.badge)
    }
    val timeLabel = remember(summary.updatedAt) { formatRelativeTimestamp(summary.updatedAt) }
    val rawTitle = summary.title.ifBlank { "Untitled Chat" }
    val highlightedTitle = remember(rawTitle, keywords, highlightBg, highlightFg) {
        buildHighlightedText(rawTitle, keywords, highlightBg, highlightFg)
    }
    val snippetPrefix = when {
        result.semanticScore != null -> ""
        keywords.isEmpty() -> ""
        result.matchedRole == "user" -> "You: "
        result.matchedRole == "model" -> "DEV: "
        else -> ""
    }
    val cleanedSnippet = remember(result.matchedSnippet, snippetPrefix) {
        val body = result.matchedSnippet?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (body.isEmpty()) "" else "$snippetPrefix$body"
    }
    val highlightedSnippet = remember(cleanedSnippet, keywords, highlightBg, highlightFg) {
        if (result.semanticScore != null) AnnotatedString(cleanedSnippet)
        else buildHighlightedText(cleanedSnippet, keywords, highlightBg, highlightFg)
    }

    Surface25D(
        onClick = onClick,
        shape = RoundedCornerShape(extras.animatedCardRadius),
        containerColor = if (isActive) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        accentRimColor = if (isActive) MaterialTheme.colorScheme.primary else null,
        depth = if (isActive) 5.dp else 4.dp,
        shadowElevation = if (isActive) 12.dp else 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_chat_card_${summary.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = highlightedTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            if (cleanedSnippet.isNotEmpty()) {
                Text(
                    text = highlightedSnippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, extras.borderHairline)
                ) {
                    Text(
                        text = depthBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = if (summary.messageCount == 1) "1 msg" else "${summary.messageCount} msgs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (result.semanticScore != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${result.semanticScore}% match",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (result.matchCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = if (result.matchCount == 1) "1 match" else "${result.matchCount} matches",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Box {
                    IconButton(
                        onClick = { showExportMenu = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("export_chat_${summary.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = stringResource(R.string.export_chat),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Save Markdown (.md)") },
                            onClick = {
                                showExportMenu = false
                                onExport(ChatExportFormat.MARKDOWN)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Save JSON (.json)") },
                            onClick = {
                                showExportMenu = false
                                onExport(ChatExportFormat.JSON)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share Text") },
                            onClick = {
                                showExportMenu = false
                                onShare()
                            }
                        )
                    }
                }

                IconButton(
                    onClick = onRename,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("rename_chat_${summary.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.rename_chat),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_chat_${summary.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.delete_chat),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    isSearchFiltered: Boolean,
    canTrySmartMatch: Boolean,
    onTrySmartMatch: () -> Unit,
    onClearSearch: () -> Unit,
    onStartNewChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.Forum,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (isSearchFiltered) stringResource(R.string.library_no_results)
            else stringResource(R.string.library_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!isSearchFiltered) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.library_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        if (isSearchFiltered) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (canTrySmartMatch) {
                    Surface25D(
                        onClick = onTrySmartMatch,
                        shape = RoundedCornerShape(12.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        accentRimColor = MaterialTheme.colorScheme.primary,
                        depth = 3.5.dp,
                        shadowElevation = 8.dp,
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("library_empty_smart_match_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.smart_match_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onClearSearch,
                    modifier = Modifier.testTag("library_reset_search_button")
                ) { Text("Clear") }
            }
        } else {
            Surface25D(
                onClick = onStartNewChat,
                shape = RoundedCornerShape(14.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                accentRimColor = MaterialTheme.colorScheme.primary,
                depth = 4.dp,
                shadowElevation = 10.dp,
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(50.dp)
                    .testTag("library_empty_new_chat_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.new_chat),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

internal fun buildHighlightedText(
    source: String,
    keywords: List<String>,
    highlightBackground: Color,
    highlightColor: Color
): AnnotatedString {
    if (source.isEmpty() || keywords.isEmpty()) return AnnotatedString(source)
    val lowerSource = source.lowercase()
    val ranges = mutableListOf<IntRange>()
    for (kw in keywords) {
        val needle = kw.lowercase()
        if (needle.isEmpty()) continue
        var start = 0
        while (true) {
            val idx = lowerSource.indexOf(needle, start)
            if (idx < 0) break
            ranges.add(idx until (idx + needle.length))
            start = idx + needle.length
        }
    }
    if (ranges.isEmpty()) return AnnotatedString(source)
    return buildAnnotatedString {
        append(source)
        ranges.forEach { range ->
            addStyle(
                style = SpanStyle(
                    background = highlightBackground,
                    color = highlightColor,
                    fontWeight = FontWeight.SemiBold
                ),
                start = range.first,
                end = range.last + 1
            )
        }
    }
}

private fun groupByTimeBucket(
    results: List<ChatSearchResult>
): List<Pair<TimeBucket, List<ChatSearchResult>>> {
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startOfYesterday = startOfToday - 24L * 60L * 60L * 1000L
    val startOfLast7Days = startOfToday - 7L * 24L * 60L * 60L * 1000L

    val buckets = linkedMapOf<TimeBucket, MutableList<ChatSearchResult>>()
    results.forEach { item ->
        val bucket = when {
            item.summary.updatedAt >= startOfToday -> TimeBucket.TODAY
            item.summary.updatedAt >= startOfYesterday -> TimeBucket.YESTERDAY
            item.summary.updatedAt >= startOfLast7Days -> TimeBucket.LAST_7_DAYS
            else -> TimeBucket.EARLIER
        }
        buckets.getOrPut(bucket) { mutableListOf() }.add(item)
    }
    return buckets.entries.map { it.key to it.value }
}

private fun formatRelativeTimestamp(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = (now - timestamp).coerceAtLeast(0L)
    val minuteMs = 60_000L
    val hourMs = 60L * minuteMs
    val dayMs = 24L * hourMs

    return when {
        diff < minuteMs -> "Just now"
        diff < hourMs -> "${diff / minuteMs}m ago"
        diff < dayMs -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        diff < 2L * dayMs -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
    }
}
