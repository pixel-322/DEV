package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.cloud.GroundingSource
import com.example.data.local.HydrogenThinkingDepth
import com.example.data.local.StitchBlueprintEntity
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.ThemeCornerStyle
import com.example.ui.theme.ThemeFontPreset
import com.example.ui.theme.ThemePaletteTokens
import com.example.ui.theme.normalizeHex
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "HydrogenAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 22_000L
private const val FALLBACK_TIMEOUT_MS = 32_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)
private val DEEP_STEM_REGEX = Regex(
    "\\b(?:qubit|bloch|bell|ghz|hadamard|cnot|entangl\\w*|eigen\\w*|determinant|matrix|matrices|" +
        "integral|derivative|calculus|qalr|vcar|proof|theorem|syllogism|cipher|aes|rsa|kyber|" +
        "ml-kem|post-quantum|cryptograph\\w*|algorithm|complexity|equation|simulate|circuit|" +
        "refactor|debug|architect\\w*)\\b",
    RegexOption.IGNORE_CASE
)

enum class ReasoningDomain(val label: String, val badge: String) {
    GENERAL("Standard", "DEV"),
    LOGIC_REASONING("Logic", "LOGIC"),
    QUANTUM_COMPUTING("Quantum", "Q"),
    CRYPTO_SECURITY("Crypto", "SEC")
}

enum class AiModelEngine(val label: String, val shortBadge: String, val modelId: String) {
    HYDROGEN_4("Gemini 4 Hydrogen", "G4", PRIMARY_MODEL)
}

data class StreamChatResult(
    val text: String,
    val usedFallbackModel: Boolean,
    val modelDisplayLabel: String,
    val groundingSources: List<GroundingSource> = emptyList()
)

data class SemanticSessionMatch(
    val sessionId: Long,
    val score: Int,
    val reason: String
)

data class StitchThemeResult(
    val themeSpec: DevThemeSpec,
    val usedFallbackModel: Boolean
)

data class StitchBlueprintResult(
    val blueprint: StitchBlueprintEntity,
    val usedFallbackModel: Boolean
)

class HydrogenAiService {

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    private fun systemInstructionFor(domain: ReasoningDomain, webGrounding: Boolean): Content = content {
        val base = when (domain) {
            ReasoningDomain.GENERAL ->
                "You are Dev AI (founded by Mr. R Mahaddev). Answer everyday, casual, coding, math, logic, and quantum questions with 100% accuracy and zero bloat. " +
                    "Give ONLY the exact information the user needs—no filler intros, no restating the question, no repetitive wrap-ups, no unrequested disclaimers."
            ReasoningDomain.LOGIC_REASONING ->
                "You are Dev AI Logic Engine (founded by Mr. R Mahaddev). Solve formal logic, math, and proofs with exact precision. " +
                    "Output ONLY the minimal valid proof steps and final answer. Zero fluff, zero preamble."
            ReasoningDomain.QUANTUM_COMPUTING ->
                "You are Dev AI Quantum Engine (founded by Mr. R Mahaddev). Solve quantum computing problems with exact mathematics and Dirac notation (|0⟩, |1⟩, |ψ⟩, ⊗, √2). " +
                    "Output ONLY the required derivation, circuit, or code and exact result. Zero filler."
            ReasoningDomain.CRYPTO_SECURITY ->
                "You are Dev AI Cryptography & Security Engine (founded by Mr. R Mahaddev). Focus on modern symmetric/asymmetric cryptography, NIST post-quantum standards (ML-KEM, ML-DSA, SLH-DSA), and secure architecture. " +
                    "Output ONLY accurate technical guidance and threat models. Zero fluff."
        }
        val groundingNote = if (webGrounding) " Verify current facts via Google Search and state only verified specifics." else ""
        text(base + groundingNote)
    }

    private fun getOrCreateChatModel(
        modelName: String,
        level: ThinkingLevel,
        domain: ReasoningDomain,
        enableGoogleSearch: Boolean
    ): GenerativeModel {
        val key = "$modelName:$level:${domain.name}:web=$enableGoogleSearch"
        return modelCache.computeIfAbsent(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                systemInstruction = systemInstructionFor(domain, enableGoogleSearch),
                tools = if (enableGoogleSearch) listOf(Tool.googleSearch()) else null,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = level
                    }
                }
            )
        }
    }

    private fun toThinkingLevel(depth: HydrogenThinkingDepth): ThinkingLevel = when (depth) {
        HydrogenThinkingDepth.LOW -> ThinkingLevel.LOW
        HydrogenThinkingDepth.MEDIUM -> ThinkingLevel.MEDIUM
        HydrogenThinkingDepth.HIGH -> ThinkingLevel.HIGH
    }

    private val semanticSearchSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "matches" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sessionId" to Schema.long("Exact numeric session ID from the catalog"),
                            "score" to Schema.integer("Semantic relevance score from 0 to 100"),
                            "reason" to Schema.string("Short 4-10 word explanation of why this chat matches")
                        )
                    ),
                    description = "Sessions semantically related to the query, sorted by highest score first"
                )
            )
        )
    }

    private fun semanticSearchConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = semanticSearchSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primarySemanticModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = semanticSearchConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSemanticModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = semanticSearchConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val themeSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "name" to Schema.string("Short evocative theme name (2-3 words)"),
                "tagline" to Schema.string("Concise 5-8 word aesthetic tagline"),
                "darkBackground" to Schema.string("6-digit hex color e.g. #050507"),
                "darkSurface" to Schema.string("6-digit hex color for dark surface"),
                "darkSurfaceElevated" to Schema.string("6-digit hex color for elevated dark card"),
                "darkPrimary" to Schema.string("6-digit hex color for crisp dark mode primary"),
                "darkOnPrimary" to Schema.string("6-digit hex color with strong contrast on darkPrimary"),
                "darkSecondary" to Schema.string("6-digit hex color for dark secondary accent"),
                "darkAccent" to Schema.string("6-digit hex color for dark highlight badge"),
                "darkForeground" to Schema.string("6-digit hex color for crisp light text on dark background"),
                "darkMutedForeground" to Schema.string("6-digit hex color for muted text on dark background"),
                "darkBorder" to Schema.string("6-digit hex color for subtle dark hairline border"),
                "lightBackground" to Schema.string("6-digit hex color for light canvas"),
                "lightSurface" to Schema.string("6-digit hex color for light card surface"),
                "lightSurfaceElevated" to Schema.string("6-digit hex color for light elevated chip"),
                "lightPrimary" to Schema.string("6-digit hex color for accessible light primary"),
                "lightOnPrimary" to Schema.string("6-digit hex color contrasting lightPrimary"),
                "lightSecondary" to Schema.string("6-digit hex color for light secondary"),
                "lightAccent" to Schema.string("6-digit hex color for light accent"),
                "lightForeground" to Schema.string("6-digit hex color for dark ink on light canvas"),
                "lightMutedForeground" to Schema.string("6-digit hex color for secondary ink on light canvas"),
                "lightBorder" to Schema.string("6-digit hex color for crisp light border"),
                "fontPreset" to Schema.enumeration(
                    values = listOf("SPACE_GROTESK", "PLUS_JAKARTA", "INSTRUMENT_SERIF", "JETBRAINS_MONO"),
                    description = "Best matching typography pairing"
                ),
                "cornerStyle" to Schema.enumeration(
                    values = listOf("SHARP", "BALANCED", "PILL"),
                    description = "Corner radius geometry"
                ),
                "bubbleStyle" to Schema.enumeration(
                    values = listOf("GLASS", "SOLID", "MINIMAL"),
                    description = "Chat bubble surface style"
                )
            )
        )
    }

    private fun themeGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = themeSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryThemeModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, generationConfig = themeGenerationConfig(ThinkingLevel.LOW))
    }

    private val fallbackThemeModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, generationConfig = themeGenerationConfig(ThinkingLevel.MINIMAL))
    }

    private val stitchScreenSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short screen title (2-4 words)"),
                "summary" to Schema.string("One sentence describing layout hierarchy and UX goal"),
                "accentHex" to Schema.string("6-digit hex primary accent color e.g. #E4E4E7"),
                "surfaceHex" to Schema.string("6-digit hex dark card background color e.g. #101014"),
                "heroEyebrow" to Schema.string("Short uppercase eyebrow label e.g. QUANTUM TELEMETRY"),
                "heroTitle" to Schema.string("Bold hero screen heading"),
                "heroSubtitle" to Schema.string("Concise supporting subtitle"),
                "metrics" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "label" to Schema.string("Short metric label"),
                            "value" to Schema.string("Compact metric value e.g. 99.4%"),
                            "delta" to Schema.string("Short trend tag e.g. +12%")
                        )
                    ),
                    description = "Exactly 2 or 3 KPI cards"
                ),
                "chips" to Schema.array(items = Schema.string(), description = "3 to 4 interactive filter chip labels"),
                "cards" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string("Card row title"),
                            "subtitle" to Schema.string("Card row supporting detail"),
                            "badge" to Schema.string("Short right-side badge or status"),
                            "category" to Schema.string("Matches one of the chips labels")
                        )
                    ),
                    description = "3 to 4 realistic interactive content cards"
                ),
                "primaryCta" to Schema.string("Primary action button label"),
                "designSpecMarkdown" to Schema.string("Concise Google Stitch design.md markdown spec"),
                "composeCodeSnippet" to Schema.string("Clean Jetpack Compose Material 3 composable snippet")
            )
        )
    }

    private fun stitchScreenConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = stitchScreenSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryStitchModel by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, generationConfig = stitchScreenConfig(ThinkingLevel.LOW))
    }

    private val fallbackStitchModel by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, generationConfig = stitchScreenConfig(ThinkingLevel.MINIMAL))
    }

    private class EmptyOrMalformedAiResponseException(message: String, cause: Throwable? = null) :
        IllegalStateException(message, cause)

    private fun parseJsonObjectSafe(rawText: String, contextLabel: String): JSONObject {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isBlank()) {
            throw EmptyOrMalformedAiResponseException("$contextLabel returned an empty response.")
        }
        return try {
            JSONObject(cleaned)
        } catch (e: JSONException) {
            throw EmptyOrMalformedAiResponseException(
                "$contextLabel returned an incomplete structured response. Please try again.",
                e
            )
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is EmptyOrMalformedAiResponseException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, Boolean) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, false) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, true) }
    }

    private fun shouldUseFastLane(
        userPrompt: String,
        reasoningDomain: ReasoningDomain,
        thinkingDepth: HydrogenThinkingDepth,
        hasImage: Boolean,
        hasDocument: Boolean,
        enableGoogleSearch: Boolean
    ): Boolean {
        if (reasoningDomain != ReasoningDomain.GENERAL) return false
        if (thinkingDepth != HydrogenThinkingDepth.LOW) return false
        if (hasImage || hasDocument || enableGoogleSearch) return false
        val trimmed = userPrompt.trim()
        if (trimmed.length > 220) return false
        return !DEEP_STEM_REGEX.containsMatchIn(trimmed)
    }

    suspend fun streamChatTurn(
        history: List<Content>,
        userPrompt: String,
        attachedImage: Bitmap?,
        attachedDocument: PreparedDocument?,
        thinkingDepth: HydrogenThinkingDepth,
        reasoningDomain: ReasoningDomain,
        modelEngine: AiModelEngine,
        enableGoogleSearch: Boolean,
        onStreamStart: () -> Unit,
        onChunk: (accumulatedText: String) -> Unit
    ): StreamChatResult {
        val messageContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            if (attachedDocument != null) {
                val pdfBytes = attachedDocument.pdfBytes
                if (attachedDocument.isPdf && pdfBytes != null) {
                    inlineData(pdfBytes, attachedDocument.mimeType)
                } else if (!attachedDocument.extractedText.isNullOrBlank()) {
                    text(
                        "Attached ${attachedDocument.typeBadge} file (${attachedDocument.displayName}):\n" +
                            "```text\n${attachedDocument.extractedText}\n```"
                    )
                }
            }
            val fallbackPrompt = when {
                attachedDocument != null -> "Analyze ${attachedDocument.displayName} and summarize the key points accurately."
                attachedImage != null -> "Analyze this image concisely."
                else -> ""
            }
            text(userPrompt.ifBlank { fallbackPrompt })
        }

        val fastLane = shouldUseFastLane(
            userPrompt = userPrompt,
            reasoningDomain = reasoningDomain,
            thinkingDepth = thinkingDepth,
            hasImage = attachedImage != null,
            hasDocument = attachedDocument != null,
            enableGoogleSearch = enableGoogleSearch
        )

        val primary = if (fastLane) {
            getOrCreateChatModel(
                modelName = FALLBACK_MODEL,
                level = ThinkingLevel.MINIMAL,
                domain = reasoningDomain,
                enableGoogleSearch = false
            )
        } else {
            getOrCreateChatModel(
                modelName = modelEngine.modelId,
                level = toThinkingLevel(thinkingDepth),
                domain = reasoningDomain,
                enableGoogleSearch = enableGoogleSearch
            )
        }
        val fallback = if (fastLane) {
            getOrCreateChatModel(
                modelName = modelEngine.modelId,
                level = ThinkingLevel.LOW,
                domain = reasoningDomain,
                enableGoogleSearch = false
            )
        } else {
            // Drop Google Search on fallback so Search quota limits never cascade into a second 429
            getOrCreateChatModel(
                modelName = FALLBACK_MODEL,
                level = ThinkingLevel.MINIMAL,
                domain = reasoningDomain,
                enableGoogleSearch = false
            )
        }

        return runWithFallback(primary = primary, fallback = fallback) { model, isFallback ->
            onStreamStart()
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            val sourcesByUrl = linkedMapOf<String, GroundingSource>()

            chat.sendMessageStream(messageContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
                chunk.candidates.forEach { candidate ->
                    candidate.groundingMetadata?.groundingChunks?.forEach { gc ->
                        val web = gc.web
                        val url = web?.uri?.trim().orEmpty()
                        if (url.isNotEmpty() && url !in sourcesByUrl) {
                            sourcesByUrl[url] = GroundingSource(
                                title = web?.title?.trim().orEmpty().ifBlank { url },
                                url = url
                            )
                        }
                    }
                }
            }
            val finalText = buffer.toString()
            if (finalText.isBlank()) {
                throw EmptyOrMalformedAiResponseException("${modelEngine.label} returned an empty response.")
            }
            val displayLabel = when {
                fastLane && !isFallback -> "Gemini 3.5 Flash Lite"
                fastLane && isFallback -> modelEngine.label
                !fastLane && isFallback -> "Gemini 3.5 Flash Lite"
                else -> modelEngine.label
            }
            StreamChatResult(
                text = finalText,
                usedFallbackModel = !fastLane && isFallback,
                modelDisplayLabel = displayLabel,
                groundingSources = sourcesByUrl.values.toList()
            )
        }
    }

    companion object {
        fun formatUserError(error: Throwable): String {
            val raw = error.message.orEmpty()
            val lower = raw.lowercase()
            return when {
                "app check" in lower || "attestation" in lower || "403" in lower || "permission_denied" in lower ->
                    "App verification with Firebase failed. Restart the app or check your App Check debug token."
                error is QuotaExceededException || "429" in lower || "resource_exhausted" in lower || "quota" in lower || "rate limit" in lower ->
                    "Online Gemini is temporarily rate-limited. Wait a few seconds and retry, or disable Web Search."
                error is RequestTimeoutException || "timeout" in lower || "deadline" in lower ->
                    "The response timed out. Try again or switch to a shorter reasoning depth."
                "safety" in lower || "blocked" in lower || "finish_reason" in lower ->
                    "The request was blocked by model safety filters. Try rephrasing your prompt."
                error is IOException || "network" in lower || "unable to resolve host" in lower ||
                    "failed to connect" in lower || "offline" in lower || "unknownhost" in lower ->
                    "No internet connection detected. Check your network or use local math & quantum tools."
                else ->
                    raw.replace(Regex("\\{.*\\}", RegexOption.DOT_MATCHES_ALL), "").trim()
                        .ifBlank { "Unable to reach Gemini right now. Please try again." }
            }
        }
    }

    suspend fun semanticSearchSessions(
        query: String,
        sessionDigests: List<Pair<Long, String>>
    ): List<SemanticSessionMatch> {
        if (query.isBlank() || sessionDigests.isEmpty()) return emptyList()
        val catalogText = buildString {
            sessionDigests.take(40).forEach { (id, digest) ->
                append("[SESSION_ID=").append(id).append("]\n")
                append(digest.take(450)).append("\n---\n")
            }
        }
        val prompt = content {
            text(
                "Perform semantic search and similarity ranking over these saved chat sessions for the user query below. " +
                    "Match by meaning, concepts, synonyms, and topic — not just exact keywords. " +
                    "Return only genuinely relevant sessions with score >= 35 (0-100), sorted highest score first.\n\n" +
                    "User Query: $query\n\nCatalog:\n$catalogText"
            )
        }

        return runWithFallback(primary = primarySemanticModel, fallback = fallbackSemanticModel) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val raw = buffer.toString()
            if (raw.isBlank()) return@runWithFallback emptyList()
            val arr = parseJsonObjectSafe(raw, "Semantic search").optJSONArray("matches")
                ?: return@runWithFallback emptyList()
            val validIds = sessionDigests.map { it.first }.toHashSet()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optLong("sessionId", -1L)
                    val score = obj.optInt("score", 0).coerceIn(0, 100)
                    val reason = obj.optString("reason", "").trim()
                    if (id in validIds && score >= 35) {
                        add(SemanticSessionMatch(sessionId = id, score = score, reason = reason))
                    }
                }
            }.sortedByDescending { it.score }
        }
    }

    suspend fun generateStitchTheme(
        prompt: String,
        referenceImage: Bitmap? = null
    ): StitchThemeResult {
        val fullPrompt = content {
            if (referenceImage != null) image(referenceImage)
            text(
                "Create a polished, high-contrast Google Stitch UI design theme for an Android AI chatbot app. " +
                    "Ensure WCAG AA text contrast in both dark and light modes, cohesive surface elevation steps, " +
                    "and distinctive non-generic colors. User direction: $prompt"
            )
        }

        return runWithFallback(primary = primaryThemeModel, fallback = fallbackThemeModel) { model, isFallback ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { buffer.append(it.text.orEmpty()) }
            val json = parseJsonObjectSafe(buffer.toString(), "Stitch theme generator")
            val baseDark = BuiltInThemes.OBSIDIAN_MONO.dark
            val baseLight = BuiltInThemes.OBSIDIAN_MONO.light

            val spec = DevThemeSpec(
                id = "stitch_ai_${System.currentTimeMillis()}",
                name = json.optString("name", "Stitch Custom").ifBlank { "Stitch Custom" },
                tagline = json.optString("tagline", "AI-crafted Google Stitch palette"),
                isBuiltIn = false,
                dark = ThemePaletteTokens(
                    backgroundHex = normalizeHex(json.optString("darkBackground"), baseDark.backgroundHex),
                    surfaceHex = normalizeHex(json.optString("darkSurface"), baseDark.surfaceHex),
                    surfaceElevatedHex = normalizeHex(json.optString("darkSurfaceElevated"), baseDark.surfaceElevatedHex),
                    primaryHex = normalizeHex(json.optString("darkPrimary"), baseDark.primaryHex),
                    onPrimaryHex = normalizeHex(json.optString("darkOnPrimary"), baseDark.onPrimaryHex),
                    secondaryHex = normalizeHex(json.optString("darkSecondary"), baseDark.secondaryHex),
                    accentHex = normalizeHex(json.optString("darkAccent"), baseDark.accentHex),
                    foregroundHex = normalizeHex(json.optString("darkForeground"), baseDark.foregroundHex),
                    mutedForegroundHex = normalizeHex(json.optString("darkMutedForeground"), baseDark.mutedForegroundHex),
                    borderHex = normalizeHex(json.optString("darkBorder"), baseDark.borderHex)
                ),
                light = ThemePaletteTokens(
                    backgroundHex = normalizeHex(json.optString("lightBackground"), baseLight.backgroundHex),
                    surfaceHex = normalizeHex(json.optString("lightSurface"), baseLight.surfaceHex),
                    surfaceElevatedHex = normalizeHex(json.optString("lightSurfaceElevated"), baseLight.surfaceElevatedHex),
                    primaryHex = normalizeHex(json.optString("lightPrimary"), baseLight.primaryHex),
                    onPrimaryHex = normalizeHex(json.optString("lightOnPrimary"), baseLight.onPrimaryHex),
                    secondaryHex = normalizeHex(json.optString("lightSecondary"), baseLight.secondaryHex),
                    accentHex = normalizeHex(json.optString("lightAccent"), baseLight.accentHex),
                    foregroundHex = normalizeHex(json.optString("lightForeground"), baseLight.foregroundHex),
                    mutedForegroundHex = normalizeHex(json.optString("lightMutedForeground"), baseLight.mutedForegroundHex),
                    borderHex = normalizeHex(json.optString("lightBorder"), baseLight.borderHex)
                ),
                fontPreset = runCatching { ThemeFontPreset.valueOf(json.optString("fontPreset")) }.getOrDefault(ThemeFontPreset.SPACE_GROTESK),
                cornerStyle = runCatching { ThemeCornerStyle.valueOf(json.optString("cornerStyle")) }.getOrDefault(ThemeCornerStyle.BALANCED),
                bubbleStyle = runCatching { ChatBubbleStyle.valueOf(json.optString("bubbleStyle")) }.getOrDefault(ChatBubbleStyle.GLASS)
            )
            StitchThemeResult(themeSpec = spec, usedFallbackModel = isFallback)
        }
    }

    suspend fun generateStitchScreen(
        prompt: String,
        activeThemeName: String,
        activePrimaryHex: String,
        referenceImage: Bitmap? = null
    ): StitchBlueprintResult {
        val fullPrompt = content {
            if (referenceImage != null) image(referenceImage)
            text(
                "Act as Google Stitch Studio powered by Gemini 4 Hydrogen. Design a complete, modern Android mobile UI screen " +
                    "for the request below. Active theme hint: $activeThemeName (primary $activePrimaryHex). " +
                    "Provide realistic domain metrics, filter chips, content cards, a clear primary CTA, a concise Stitch design.md " +
                    "specification, and clean Jetpack Compose Material 3 code. Request: $prompt"
            )
        }

        return runWithFallback(primary = primaryStitchModel, fallback = fallbackStitchModel) { model, isFallback ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { buffer.append(it.text.orEmpty()) }
            val json = parseJsonObjectSafe(buffer.toString(), "Stitch Studio")
            val entity = StitchBlueprintEntity(
                title = json.optString("title", "Stitch Screen").ifBlank { "Stitch Screen" },
                prompt = prompt,
                summary = json.optString("summary", "Generated in Google Stitch Studio"),
                accentHex = normalizeHex(json.optString("accentHex"), activePrimaryHex),
                surfaceHex = normalizeHex(json.optString("surfaceHex"), "#101014"),
                heroEyebrow = json.optString("heroEyebrow", "STITCH STUDIO"),
                heroTitle = json.optString("heroTitle", "Mobile Concept"),
                heroSubtitle = json.optString("heroSubtitle", "Interactive native screen preview"),
                metricsJson = (json.optJSONArray("metrics") ?: JSONArray()).toString(),
                chipsJson = (json.optJSONArray("chips") ?: JSONArray()).toString(),
                cardsJson = (json.optJSONArray("cards") ?: JSONArray()).toString(),
                primaryCta = json.optString("primaryCta", "Continue"),
                designSpecMarkdown = json.optString("designSpecMarkdown", "# Stitch Design Spec"),
                composeCodeSnippet = json.optString("composeCodeSnippet", "@Composable fun StitchScreen() {}")
            )
            StitchBlueprintResult(blueprint = entity, usedFallbackModel = isFallback)
        }
    }
}
