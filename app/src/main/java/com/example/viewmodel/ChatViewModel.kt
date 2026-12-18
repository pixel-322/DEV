package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiModelEngine
import com.example.ai.DocumentLoadResult
import com.example.ai.DocumentLoaderUtil
import com.example.ai.HydrogenAiService
import com.example.ai.ImageLoaderUtil
import com.example.ai.LocalComputeEngine
import com.example.ai.PreparedDocument
import com.example.ai.ReasoningDomain
import com.example.data.cloud.GroundingSourceCodec
import com.example.data.local.ChatExportOptions
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSearchResult
import com.example.data.local.ChatSearchScope
import com.example.data.local.DevRepository
import com.example.data.local.HydrogenThinkingDepth
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "ChatViewModel"

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data object Loading : ChatStreamState
    data class Streaming(val text: String) : ChatStreamState
    data class Error(
        val message: String,
        val retryPrompt: String?,
        val retryAttachment: PendingAttachment? = null,
        val retryDocument: PreparedDocument? = null
    ) : ChatStreamState
}

data class PendingAttachment(
    val uri: Uri,
    val bitmap: Bitmap,
    val persistedPath: String
)

sealed interface SemanticSearchState {
    data object Idle : SemanticSearchState
    data object Searching : SemanticSearchState
    data class Results(val query: String, val items: List<ChatSearchResult>) : SemanticSearchState
    data class Error(val message: String) : SemanticSearchState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: DevRepository,
    private val aiService: HydrogenAiService
) : ViewModel() {

    private val _librarySearchQuery = MutableStateFlow("")
    val librarySearchQuery: StateFlow<String> = _librarySearchQuery.asStateFlow()

    private val _librarySearchScope = MutableStateFlow(ChatSearchScope.ALL)
    val librarySearchScope: StateFlow<ChatSearchScope> = _librarySearchScope.asStateFlow()

    val searchResults: StateFlow<List<ChatSearchResult>> = combine(
        _librarySearchQuery,
        _librarySearchScope
    ) { query, scope -> query to scope }
        .flatMapLatest { (query, scope) -> repository.observeChatSearchResults(query, scope) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _semanticSearchState = MutableStateFlow<SemanticSearchState>(SemanticSearchState.Idle)
    val semanticSearchState: StateFlow<SemanticSearchState> = _semanticSearchState.asStateFlow()

    private val _drawerSearchQuery = MutableStateFlow("")
    val drawerSearchQuery: StateFlow<String> = _drawerSearchQuery.asStateFlow()

    val drawerSearchResults: StateFlow<List<ChatSearchResult>> = _drawerSearchQuery
        .flatMapLatest { query -> repository.observeChatSearchResults(query, ChatSearchScope.ALL) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _highlightedMessageId = MutableStateFlow<Long?>(null)
    val highlightedMessageId: StateFlow<Long?> = _highlightedMessageId.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    val messages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId == null) flowOf(emptyList()) else repository.observeMessages(sessionId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _thinkingDepth = MutableStateFlow(HydrogenThinkingDepth.LOW)
    val thinkingDepth: StateFlow<HydrogenThinkingDepth> = _thinkingDepth.asStateFlow()

    private val _reasoningDomain = MutableStateFlow(ReasoningDomain.GENERAL)
    val reasoningDomain: StateFlow<ReasoningDomain> = _reasoningDomain.asStateFlow()

    private val _modelEngine = MutableStateFlow(AiModelEngine.HYDROGEN_4)
    val modelEngine: StateFlow<AiModelEngine> = _modelEngine.asStateFlow()

    private val _webSearchEnabled = MutableStateFlow(false)
    val webSearchEnabled: StateFlow<Boolean> = _webSearchEnabled.asStateFlow()

    private val _offlineModeEnabled = MutableStateFlow(false)
    val offlineModeEnabled: StateFlow<Boolean> = _offlineModeEnabled.asStateFlow()

    private val _streamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val streamState: StateFlow<ChatStreamState> = _streamState.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _pendingDocument = MutableStateFlow<PreparedDocument?>(null)
    val pendingDocument: StateFlow<PreparedDocument?> = _pendingDocument.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var semanticSearchJob: Job? = null

    init {
        viewModelScope.launch {
            try {
                val prefs = repository.userPreferences.first()
                _thinkingDepth.value = prefs.defaultThinkingDepth
                val existingSessions = repository.sessions.first()
                if (existingSessions.isNotEmpty()) {
                    val latest = existingSessions.first()
                    _activeSessionId.value = latest.id
                    _thinkingDepth.value = runCatching {
                        HydrogenThinkingDepth.valueOf(latest.thinkingDepth)
                    }.getOrDefault(prefs.defaultThinkingDepth)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Initial session restore failed", e)
            } finally {
                _isInitialized.value = true
            }
        }
    }

    fun onLibrarySearchChanged(query: String) {
        _librarySearchQuery.value = query
        if (query.isBlank() && _semanticSearchState.value !is SemanticSearchState.Idle) {
            clearSemanticSearch()
        }
    }

    fun onLibrarySearchScopeChanged(scope: ChatSearchScope) {
        _librarySearchScope.value = scope
        clearSemanticSearch()
    }

    fun runSemanticSearch() {
        val query = _librarySearchQuery.value.trim()
        if (query.isBlank()) return
        semanticSearchJob?.cancel()
        semanticSearchJob = viewModelScope.launch {
            _semanticSearchState.value = SemanticSearchState.Searching
            try {
                val sessionsWithDigest = repository.getSessionsWithPreviewForSemanticSearch()
                if (sessionsWithDigest.isEmpty()) {
                    _semanticSearchState.value = SemanticSearchState.Results(query, emptyList())
                    return@launch
                }
                val summaryById = sessionsWithDigest.associate { it.first.id to it.first }
                val matches = aiService.semanticSearchSessions(
                    query = query,
                    sessionDigests = sessionsWithDigest.map { it.first.id to it.second }
                )
                val ranked = matches.mapNotNull { m ->
                    val summary = summaryById[m.sessionId] ?: return@mapNotNull null
                    ChatSearchResult(
                        summary = summary,
                        matchedSnippet = m.reason.ifBlank { summary.lastMessagePreview },
                        matchedRole = null,
                        matchedMessageId = null,
                        matchCount = 0,
                        semanticScore = m.score,
                        semanticReason = m.reason
                    )
                }
                _semanticSearchState.value = SemanticSearchState.Results(query, ranked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Semantic search failed", e)
                _semanticSearchState.value = SemanticSearchState.Error(
                    HydrogenAiService.formatUserError(e)
                )
            }
        }
    }

    fun clearSemanticSearch() {
        semanticSearchJob?.cancel()
        _semanticSearchState.value = SemanticSearchState.Idle
    }

    fun onDrawerSearchChanged(query: String) {
        _drawerSearchQuery.value = query
    }

    fun clearHighlightedMessage() {
        _highlightedMessageId.value = null
    }

    fun onInputChanged(value: String) {
        _inputText.value = value
    }

    fun appendDictatedPrompt(spokenText: String) {
        val cleaned = spokenText.trim()
        if (cleaned.isEmpty()) return
        val existing = _inputText.value.trimEnd()
        _inputText.value = if (existing.isEmpty()) cleaned else "$existing $cleaned"
    }

    suspend fun buildSessionExport(
        sessionId: Long,
        format: com.example.data.local.ChatExportFormat
    ): com.example.data.local.ChatExportPayload? = repository.buildSessionExport(sessionId, format)

    suspend fun buildSessionExport(
        sessionId: Long,
        options: ChatExportOptions
    ): com.example.data.local.ChatExportPayload? = repository.buildSessionExport(sessionId, options)

    suspend fun buildAllChatsExport(
        format: com.example.data.local.ChatExportFormat
    ): com.example.data.local.ChatExportPayload? = repository.buildAllChatsExport(format)

    fun clearAllHistory() {
        stopGeneration(savePartial = false)
        _activeSessionId.value = null
        _highlightedMessageId.value = null
        _streamState.value = ChatStreamState.Idle
        viewModelScope.launch {
            repository.clearAllSessions()
        }
    }

    fun setReasoningDomain(domain: ReasoningDomain) {
        _reasoningDomain.value = domain
    }

    fun setModelEngine(engine: AiModelEngine) {
        _modelEngine.value = engine
    }

    fun toggleWebSearch() {
        _webSearchEnabled.value = !_webSearchEnabled.value
    }

    fun setOfflineMode(enabled: Boolean) {
        _offlineModeEnabled.value = enabled
    }

    fun toggleOfflineMode() {
        _offlineModeEnabled.value = !_offlineModeEnabled.value
    }

    fun openSearchResult(result: ChatSearchResult) {
        stopGeneration(savePartial = true)
        _activeSessionId.value = result.summary.id
        _highlightedMessageId.value = result.matchedMessageId
        _thinkingDepth.value = runCatching {
            HydrogenThinkingDepth.valueOf(result.summary.thinkingDepth)
        }.getOrDefault(HydrogenThinkingDepth.LOW)
        _streamState.value = ChatStreamState.Idle
    }

    fun renameSession(sessionId: Long, newTitle: String) {
        val cleaned = newTitle.trim().take(60)
        if (cleaned.isBlank()) return
        viewModelScope.launch { repository.renameSession(sessionId, cleaned) }
    }

    fun startNewSession() {
        stopGeneration(savePartial = true)
        _activeSessionId.value = null
        _highlightedMessageId.value = null
        _streamState.value = ChatStreamState.Idle
        _pendingAttachment.value = null
        _pendingDocument.value = null
        _inputText.value = ""
    }

    fun deleteSession(sessionId: Long) {
        if (_activeSessionId.value == sessionId) {
            stopGeneration(savePartial = false)
            _activeSessionId.value = null
            _highlightedMessageId.value = null
            _streamState.value = ChatStreamState.Idle
        }
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    fun setThinkingDepth(depth: HydrogenThinkingDepth) {
        _thinkingDepth.value = depth
        viewModelScope.launch {
            val currentId = _activeSessionId.value
            if (currentId != null) {
                repository.updateSessionThinkingDepth(currentId, depth)
            } else {
                repository.setDefaultThinkingDepth(depth)
            }
        }
    }

    fun attachImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            val prepared = ImageLoaderUtil.loadAndCacheImage(context, uri)
            if (prepared != null) {
                _pendingDocument.value = null
                _pendingAttachment.value = PendingAttachment(uri, prepared.bitmap, prepared.persistedPath)
            } else {
                _streamState.value = ChatStreamState.Error("Could not read the selected image.", null)
            }
        }
    }

    fun attachDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            when (val res = DocumentLoaderUtil.loadDocument(context, uri)) {
                is DocumentLoadResult.Success -> {
                    _pendingAttachment.value = null
                    _pendingDocument.value = res.document
                }
                is DocumentLoadResult.Error -> {
                    _streamState.value = ChatStreamState.Error(res.message, null)
                }
            }
        }
    }

    fun clearAttachment() {
        _pendingAttachment.value = null
    }

    fun clearDocument() {
        _pendingDocument.value = null
    }

    fun dismissError() {
        if (_streamState.value is ChatStreamState.Error) {
            _streamState.value = ChatStreamState.Idle
        }
    }

    fun stopGeneration(savePartial: Boolean = true) {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        val current = _streamState.value
        val sessionId = _activeSessionId.value
        if (savePartial && current is ChatStreamState.Streaming && current.text.isNotBlank() && sessionId != null) {
            val partialText = current.text.trimEnd()
            viewModelScope.launch {
                repository.addMessage(
                    ChatMessageEntity(
                        sessionId = sessionId,
                        role = "model",
                        content = partialText
                    )
                )
            }
        }
        _streamState.value = ChatStreamState.Idle
    }

    fun sendMessage(
        overridePrompt: String? = null,
        overrideDomain: ReasoningDomain? = null,
        overrideAttachment: PendingAttachment? = null,
        overrideDocument: PreparedDocument? = null
    ) {
        if (overrideDomain != null) setReasoningDomain(overrideDomain)
        val rawPrompt = (overridePrompt ?: _inputText.value).trim()
        val attachment = overrideAttachment ?: _pendingAttachment.value
        val document = overrideDocument ?: _pendingDocument.value
        if (rawPrompt.isBlank() && attachment == null && document == null) return
        if (_streamState.value is ChatStreamState.Loading || _streamState.value is ChatStreamState.Streaming) return

        val effectivePrompt = rawPrompt.ifBlank {
            when {
                document != null -> "Analyze ${document.displayName} and summarize key points."
                else -> "Analyze this image."
            }
        }
        if (overridePrompt == null) {
            _inputText.value = ""
        }
        _pendingAttachment.value = null
        _pendingDocument.value = null

        activeGenerationJob = viewModelScope.launch {
            _streamState.value = ChatStreamState.Loading
            try {
                val depth = _thinkingDepth.value
                val domain = _reasoningDomain.value
                val engine = _modelEngine.value
                val useWebSearch = _webSearchEnabled.value

                var sessionId = _activeSessionId.value
                if (sessionId == null) {
                    val autoTitle = (document?.displayName ?: effectivePrompt).replace("\n", " ").take(42)
                    sessionId = repository.createSession(title = autoTitle, thinkingDepth = depth)
                    _activeSessionId.value = sessionId
                } else if (repository.getMessagesSnapshot(sessionId).isEmpty()) {
                    repository.renameSession(sessionId, effectivePrompt.replace("\n", " ").take(42))
                }

                val priorMessages = repository.getMessagesSnapshot(sessionId)
                val historyPairs = normalizeChatHistoryPairs(priorMessages)
                val historyContent = historyPairs.map { (role, text) ->
                    content(role = role) { text(text) }
                }

                val lastValid = priorMessages.lastOrNull { !it.isError && it.content.isNotBlank() }
                val isRetryingUnansweredPrompt = lastValid != null &&
                    lastValid.role == "user" &&
                    lastValid.imageUri == attachment?.persistedPath &&
                    lastValid.attachmentName == document?.displayName &&
                    lastValid.content.trim() == effectivePrompt

                if (!isRetryingUnansweredPrompt) {
                    repository.addMessage(
                        ChatMessageEntity(
                            sessionId = sessionId,
                            role = "user",
                            content = effectivePrompt,
                            imageUri = attachment?.persistedPath,
                            attachmentName = document?.displayName,
                            attachmentMimeType = document?.mimeType
                        )
                    )
                }

                val result = aiService.streamChatTurn(
                    history = historyContent,
                    userPrompt = effectivePrompt,
                    attachedImage = attachment?.bitmap,
                    attachedDocument = document,
                    thinkingDepth = depth,
                    reasoningDomain = domain,
                    modelEngine = engine,
                    enableGoogleSearch = useWebSearch,
                    onStreamStart = { _streamState.value = ChatStreamState.Loading },
                    onChunk = { accumulated -> _streamState.value = ChatStreamState.Streaming(accumulated) }
                )

                if (result.text.isNotBlank()) {
                    repository.addMessage(
                        ChatMessageEntity(
                            sessionId = sessionId,
                            role = "model",
                            content = result.text,
                            groundingSourcesJson = GroundingSourceCodec.encode(result.groundingSources),
                            usedFallbackModel = result.usedFallbackModel
                        )
                    )
                    _streamState.value = ChatStreamState.Idle
                } else {
                    _streamState.value = ChatStreamState.Error(
                        message = "${engine.label} returned an empty response.",
                        retryPrompt = effectivePrompt,
                        retryAttachment = attachment,
                        retryDocument = document
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat streaming timed out", e)
                _streamState.value = ChatStreamState.Error(
                    message = "Generation timed out. Try again or use Low depth.",
                    retryPrompt = effectivePrompt,
                    retryAttachment = attachment,
                    retryDocument = document
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat failed", e)
                _streamState.value = ChatStreamState.Error(
                    message = HydrogenAiService.formatUserError(e),
                    retryPrompt = effectivePrompt,
                    retryAttachment = attachment,
                    retryDocument = document
                )
            }
        }
    }

    fun solveOfflineLocally(
        overridePrompt: String? = null,
        overrideDomain: ReasoningDomain? = null,
        overrideAttachment: PendingAttachment? = null,
        overrideDocument: PreparedDocument? = null
    ) {
        if (overrideDomain != null) setReasoningDomain(overrideDomain)
        val rawPrompt = (overridePrompt ?: _inputText.value).trim()
        val document = overrideDocument ?: _pendingDocument.value
        val attachment = overrideAttachment ?: _pendingAttachment.value
        if (rawPrompt.isBlank() && document == null && attachment == null) return
        if (_streamState.value is ChatStreamState.Loading || _streamState.value is ChatStreamState.Streaming) return

        val effectivePrompt = rawPrompt.ifBlank {
            when {
                document != null -> "Local inspect: ${document.displayName}"
                else -> "Analyze this image."
            }
        }
        if (overridePrompt == null) {
            _inputText.value = ""
        }
        _pendingDocument.value = null
        _pendingAttachment.value = null

        activeGenerationJob = viewModelScope.launch {
            _streamState.value = ChatStreamState.Loading
            try {
                val depth = _thinkingDepth.value
                var sessionId = _activeSessionId.value
                if (sessionId == null) {
                    sessionId = repository.createSession(
                        title = (document?.displayName ?: effectivePrompt).replace("\n", " ").take(42),
                        thinkingDepth = depth
                    )
                    _activeSessionId.value = sessionId
                } else if (repository.getMessagesSnapshot(sessionId).isEmpty()) {
                    repository.renameSession(sessionId, effectivePrompt.replace("\n", " ").take(42))
                }

                val priorMessages = repository.getMessagesSnapshot(sessionId)
                val lastValid = priorMessages.lastOrNull { !it.isError && it.content.isNotBlank() }
                val isRetryingUnansweredPrompt = lastValid != null &&
                    lastValid.role == "user" &&
                    lastValid.imageUri == attachment?.persistedPath &&
                    lastValid.attachmentName == document?.displayName &&
                    lastValid.content.trim() == effectivePrompt

                if (!isRetryingUnansweredPrompt) {
                    repository.addMessage(
                        ChatMessageEntity(
                            sessionId = sessionId,
                            role = "user",
                            content = effectivePrompt,
                            imageUri = attachment?.persistedPath,
                            attachmentName = document?.displayName,
                            attachmentMimeType = document?.mimeType
                        )
                    )
                }

                val responseMarkdown = withContext(Dispatchers.Default) {
                    when {
                        document != null && !document.extractedText.isNullOrBlank() -> {
                            val snippet = document.extractedText.trim().take(1200)
                            val localNote = if (rawPrompt.isNotBlank()) {
                                val solved = LocalComputeEngine.solve(rawPrompt)
                                "${solved.markdownResponse}\n\n---\n"
                            } else ""
                            "${localNote}### Offline Document Preview: `${document.displayName}`\n```text\n$snippet\n```"
                        }
                        attachment != null -> {
                            val textPart = if (rawPrompt.isNotBlank()) {
                                "${LocalComputeEngine.solve(rawPrompt).markdownResponse}\n\n---\n"
                            } else ""
                            "${textPart}### Offline Mode — Image Notice\nOn-device Local Offline Engine runs deterministic math, algebra, logic, quantum circuits, conversions, and document previews, and does not perform visual image recognition. Switch to **Online Gemini** from the top selector to analyze images visually."
                        }
                        else -> LocalComputeEngine.solve(effectivePrompt).markdownResponse
                    }
                }

                repository.addMessage(
                    ChatMessageEntity(
                        sessionId = sessionId,
                        role = "model",
                        content = responseMarkdown,
                        usedFallbackModel = true
                    )
                )
                _streamState.value = ChatStreamState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Offline compute failed", e)
                _streamState.value = ChatStreamState.Error(
                    message = e.localizedMessage ?: "Offline computation failed.",
                    retryPrompt = null
                )
            }
        }
    }
}

/**
 * Normalizes persisted messages into a strictly alternating user/model sequence
 * ending with a "model" turn so Gemini multi-turn chat never fails on unpaired retries.
 */
internal fun normalizeChatHistoryPairs(
    messages: List<ChatMessageEntity>,
    maxEntries: Int = 18
): List<Pair<String, String>> {
    val coalesced = mutableListOf<Pair<String, String>>()
    for (msg in messages) {
        if (msg.isError) continue
        val text = msg.content.trim()
        if (text.isEmpty()) continue
        val role = if (msg.role == "user") "user" else "model"
        val prev = coalesced.lastOrNull()
        if (prev == null) {
            if (role == "user") {
                coalesced += role to text
            }
        } else if (prev.first == role) {
            coalesced[coalesced.lastIndex] = role to "${prev.second}\n\n$text"
        } else {
            coalesced += role to text
        }
    }
    if (coalesced.lastOrNull()?.first == "user") {
        coalesced.removeAt(coalesced.lastIndex)
    }
    val windowed = if (coalesced.size <= maxEntries) coalesced else coalesced.takeLast(maxEntries)
    return if (windowed.firstOrNull()?.first == "model") windowed.drop(1) else windowed
}
