package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.HydrogenAiService
import com.example.ai.ImageLoaderUtil
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.DevRepository
import com.example.data.local.HydrogenThinkingDepth
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data object Loading : ChatStreamState
    data class Streaming(val text: String) : ChatStreamState
    data class Error(val message: String, val retryPrompt: String?) : ChatStreamState
}

data class PendingAttachment(
    val uri: Uri,
    val bitmap: Bitmap,
    val persistedPath: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: DevRepository,
    private val aiService: HydrogenAiService
) : ViewModel() {

    val sessions: StateFlow<List<ChatSessionEntity>> = repository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    val messages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId == null) flowOf(emptyList()) else repository.observeMessages(sessionId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _thinkingDepth = MutableStateFlow(HydrogenThinkingDepth.LOW)
    val thinkingDepth: StateFlow<HydrogenThinkingDepth> = _thinkingDepth.asStateFlow()

    private val _reasoningDomain = MutableStateFlow(com.example.ai.ReasoningDomain.GENERAL)
    val reasoningDomain: StateFlow<com.example.ai.ReasoningDomain> = _reasoningDomain.asStateFlow()

    private val _modelEngine = MutableStateFlow(com.example.ai.AiModelEngine.HYDROGEN_4)
    val modelEngine: StateFlow<com.example.ai.AiModelEngine> = _modelEngine.asStateFlow()

    private val _streamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val streamState: StateFlow<ChatStreamState> = _streamState.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private var activeGenerationJob: Job? = null

    init {
        viewModelScope.launch {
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
        }
    }

    fun onInputChanged(value: String) {
        _inputText.value = value
    }

    fun setReasoningDomain(domain: com.example.ai.ReasoningDomain) {
        _reasoningDomain.value = domain
    }

    fun setModelEngine(engine: com.example.ai.AiModelEngine) {
        _modelEngine.value = engine
    }

    fun selectSession(session: ChatSessionEntity) {
        stopGeneration()
        _activeSessionId.value = session.id
        _thinkingDepth.value = runCatching {
            HydrogenThinkingDepth.valueOf(session.thinkingDepth)
        }.getOrDefault(HydrogenThinkingDepth.LOW)
        _streamState.value = ChatStreamState.Idle
    }

    fun startNewSession() {
        stopGeneration()
        _activeSessionId.value = null
        _streamState.value = ChatStreamState.Idle
        _pendingAttachment.value = null
        _inputText.value = ""
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            if (_activeSessionId.value == sessionId) {
                stopGeneration()
                _activeSessionId.value = null
                _streamState.value = ChatStreamState.Idle
            }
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
                _pendingAttachment.value = PendingAttachment(
                    uri = uri,
                    bitmap = prepared.bitmap,
                    persistedPath = prepared.persistedPath
                )
            } else {
                _streamState.value = ChatStreamState.Error(
                    message = "Could not read the selected image. Try another photo.",
                    retryPrompt = null
                )
            }
        }
    }

    fun clearAttachment() {
        _pendingAttachment.value = null
    }

    fun dismissError() {
        if (_streamState.value is ChatStreamState.Error) {
            _streamState.value = ChatStreamState.Idle
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        val current = _streamState.value
        if (current is ChatStreamState.Streaming && current.text.isNotBlank()) {
            val sessionId = _activeSessionId.value
            if (sessionId != null) {
                viewModelScope.launch {
                    repository.addMessage(
                        ChatMessageEntity(
                            sessionId = sessionId,
                            role = "model",
                            content = current.text.trimEnd()
                        )
                    )
                }
            }
        }
        _streamState.value = ChatStreamState.Idle
    }

    fun sendMessage(
        overridePrompt: String? = null,
        overrideDomain: com.example.ai.ReasoningDomain? = null
    ) {
        if (overrideDomain != null) {
            setReasoningDomain(overrideDomain)
        }
        val rawPrompt = (overridePrompt ?: _inputText.value).trim()
        val attachment = _pendingAttachment.value
        if (rawPrompt.isBlank() && attachment == null) return
        if (_streamState.value is ChatStreamState.Loading || _streamState.value is ChatStreamState.Streaming) {
            return
        }

        val effectivePrompt = rawPrompt.ifBlank { "Analyze this image and describe what you see." }
        _inputText.value = ""
        _pendingAttachment.value = null

        activeGenerationJob = viewModelScope.launch {
            _streamState.value = ChatStreamState.Loading
            try {
                val depth = _thinkingDepth.value
                val domain = _reasoningDomain.value
                val engine = _modelEngine.value
                var sessionId = _activeSessionId.value
                val isFirstTurn: Boolean
                if (sessionId == null) {
                    val autoTitle = effectivePrompt.replace("\n", " ").take(42)
                    sessionId = repository.createSession(title = autoTitle, thinkingDepth = depth)
                    _activeSessionId.value = sessionId
                    isFirstTurn = true
                } else {
                    val existing = repository.getMessagesSnapshot(sessionId)
                    isFirstTurn = existing.isEmpty()
                    if (isFirstTurn) {
                        repository.renameSession(sessionId, effectivePrompt.replace("\n", " ").take(42))
                    }
                }

                val priorMessages = repository.getMessagesSnapshot(sessionId)
                val historyContent = priorMessages
                    .filter { !it.isError && it.content.isNotBlank() }
                    .takeLast(18)
                    .map { msg ->
                        content(role = if (msg.role == "user") "user" else "model") {
                            text(msg.content)
                        }
                    }

                repository.addMessage(
                    ChatMessageEntity(
                        sessionId = sessionId,
                        role = "user",
                        content = effectivePrompt,
                        imageUri = attachment?.persistedPath
                    )
                )

                val result = aiService.streamChatTurn(
                    history = historyContent,
                    userPrompt = effectivePrompt,
                    attachedImage = attachment?.bitmap,
                    thinkingDepth = depth,
                    reasoningDomain = domain,
                    modelEngine = engine,
                    onStreamStart = {
                        _streamState.value = ChatStreamState.Loading
                    },
                    onChunk = { accumulated ->
                        _streamState.value = ChatStreamState.Streaming(accumulated)
                    }
                )

                if (result.text.isNotBlank()) {
                    repository.addMessage(
                        ChatMessageEntity(
                            sessionId = sessionId,
                            role = "model",
                            content = result.text,
                            usedFallbackModel = result.usedFallbackModel
                        )
                    )
                    _streamState.value = ChatStreamState.Idle
                } else {
                    _streamState.value = ChatStreamState.Error(
                        message = "${engine.label} returned an empty response.",
                        retryPrompt = effectivePrompt
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat streaming timed out after fallback attempt", e)
                _streamState.value = ChatStreamState.Error(
                    message = "Generation timed out. Please try again or switch to Medium/Low thinking depth.",
                    retryPrompt = effectivePrompt
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini reasoning chat failed", e)
                _streamState.value = ChatStreamState.Error(
                    message = e.localizedMessage ?: "Failed to generate response.",
                    retryPrompt = effectivePrompt
                )
            }
        }
    }
}
