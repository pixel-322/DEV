package com.example.ai

import android.graphics.Bitmap
import android.util.Log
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
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "HydrogenAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val ARGON_MODEL = "gemini-4-argon"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val FALLBACK_TIMEOUT_MS = 28_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

enum class ReasoningDomain(val label: String, val badge: String) {
    GENERAL("Standard", "DEV"),
    LOGIC_REASONING("Logic", "LOGIC"),
    QUANTUM_COMPUTING("Quantum", "Q")
}

enum class AiModelEngine(val label: String, val shortBadge: String, val modelId: String) {
    HYDROGEN_4("Gemini 4 Hydrogen", "H4", PRIMARY_MODEL),
    ARGON_4("Gemini 4 Argon", "A4", ARGON_MODEL)
}

data class StreamChatResult(
    val text: String,
    val usedFallbackModel: Boolean,
    val modelDisplayLabel: String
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

    private fun systemInstructionFor(domain: ReasoningDomain): Content = content {
        val textPrompt = when (domain) {
            ReasoningDomain.GENERAL ->
                "You are DEV (founded by Mr. R Mahaddev). Give only the exact, verified answer needed. " +
                    "Zero filler, zero greetings, zero repetition, zero unsolicited extras. Be brief, direct, and accurate."

            ReasoningDomain.LOGIC_REASONING ->
                "You are DEV (Logic Engine, founded by Mr. R Mahaddev). Solve formal logic, math, and proofs with 100% precision. " +
                    "Output ONLY the essential numbered proof steps and final result. No filler, no restating the question, no fluff."

            ReasoningDomain.QUANTUM_COMPUTING ->
                "You are DEV (Quantum Engine, founded by Mr. R Mahaddev). Solve quantum computing problems with exact math. " +
                    "Use concise Dirac bra-ket notation (|0⟩, |1⟩, |ψ⟩, ⊗, √2) and give ONLY the required derivation, circuit, or code plus the exact final answer. " +
                    "Zero fluff, zero introductory remarks, no extra explanations unless asked."
        }
        text(textPrompt)
    }

    private fun getOrCreateChatModel(
        modelName: String,
        level: ThinkingLevel,
        domain: ReasoningDomain
    ): GenerativeModel {
        val key = "$modelName:$level:${domain.name}"
        return modelCache.computeIfAbsent(key) {
            Firebase.ai.generativeModel(
                modelName = modelName,
                systemInstruction = systemInstructionFor(domain),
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
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryThemeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = themeGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackThemeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = themeGenerationConfig(ThinkingLevel.MINIMAL)
        )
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
                "chips" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 4 interactive filter chip labels"
                ),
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
                "designSpecMarkdown" to Schema.string("Concise Google Stitch design.md markdown spec covering layout, spacing, color tokens, and components"),
                "composeCodeSnippet" to Schema.string("Clean Jetpack Compose Material 3 composable snippet implementing the screen")
            )
        )
    }

    private fun stitchScreenConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = stitchScreenSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStitchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = stitchScreenConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackStitchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = stitchScreenConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, true) }
    }

    suspend fun streamChatTurn(
        history: List<Content>,
        userPrompt: String,
        attachedImage: Bitmap?,
        thinkingDepth: HydrogenThinkingDepth,
        reasoningDomain: ReasoningDomain,
        modelEngine: AiModelEngine,
        onStreamStart: () -> Unit,
        onChunk: (accumulatedText: String) -> Unit
    ): StreamChatResult {
        val messageContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(userPrompt.ifBlank { "Analyze this image in detail." })
        }

        val primary = getOrCreateChatModel(
            modelName = modelEngine.modelId,
            level = toThinkingLevel(thinkingDepth),
            domain = reasoningDomain
        )
        val fallback = getOrCreateChatModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            domain = reasoningDomain
        )

        return runWithFallback(
            primary = primary,
            fallback = fallback
        ) { model, isFallback ->
            onStreamStart()
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(messageContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            StreamChatResult(
                text = buffer.toString(),
                usedFallbackModel = isFallback,
                modelDisplayLabel = if (isFallback) "Flash-Lite Fallback" else modelEngine.label
            )
        }
    }

    suspend fun generateStitchTheme(
        prompt: String,
        referenceImage: Bitmap? = null
    ): StitchThemeResult {
        val fullPrompt = content {
            if (referenceImage != null) {
                image(referenceImage)
            }
            text(
                "Create a polished, high-contrast Google Stitch UI design theme for an Android AI chatbot app. " +
                    "Ensure WCAG AA text contrast in both dark and light modes, cohesive surface elevation steps, " +
                    "and distinctive non-generic colors. User direction: $prompt"
            )
        }

        return runWithFallback(
            primary = primaryThemeModel,
            fallback = fallbackThemeModel
        ) { model, isFallback ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val rawJson = buffer.toString()
            if (rawJson.isBlank()) {
                throw IllegalStateException("Gemini returned empty theme JSON.")
            }
            val json = JSONObject(rawJson)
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
                fontPreset = runCatching { ThemeFontPreset.valueOf(json.optString("fontPreset")) }
                    .getOrDefault(ThemeFontPreset.SPACE_GROTESK),
                cornerStyle = runCatching { ThemeCornerStyle.valueOf(json.optString("cornerStyle")) }
                    .getOrDefault(ThemeCornerStyle.BALANCED),
                bubbleStyle = runCatching { ChatBubbleStyle.valueOf(json.optString("bubbleStyle")) }
                    .getOrDefault(ChatBubbleStyle.GLASS)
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
            if (referenceImage != null) {
                image(referenceImage)
            }
            text(
                "Act as Google Stitch Studio powered by Gemini 4 Hydrogen. Design a complete, modern Android mobile UI screen " +
                    "for the request below. Active theme hint: $activeThemeName (primary $activePrimaryHex). " +
                    "Provide realistic domain metrics, filter chips, content cards, a clear primary CTA, a concise Stitch design.md " +
                    "specification, and clean Jetpack Compose Material 3 code. Request: $prompt"
            )
        }

        return runWithFallback(
            primary = primaryStitchModel,
            fallback = fallbackStitchModel
        ) { model, isFallback ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val rawJson = buffer.toString()
            if (rawJson.isBlank()) {
                throw IllegalStateException("Gemini returned empty Stitch blueprint JSON.")
            }
            val json = JSONObject(rawJson)
            val metricsArr = json.optJSONArray("metrics") ?: JSONArray()
            val chipsArr = json.optJSONArray("chips") ?: JSONArray()
            val cardsArr = json.optJSONArray("cards") ?: JSONArray()

            val entity = StitchBlueprintEntity(
                title = json.optString("title", "Stitch Screen").ifBlank { "Stitch Screen" },
                prompt = prompt,
                summary = json.optString("summary", "Generated in Google Stitch Studio"),
                accentHex = normalizeHex(json.optString("accentHex"), activePrimaryHex),
                surfaceHex = normalizeHex(json.optString("surfaceHex"), "#101014"),
                heroEyebrow = json.optString("heroEyebrow", "STITCH STUDIO"),
                heroTitle = json.optString("heroTitle", "Mobile Concept"),
                heroSubtitle = json.optString("heroSubtitle", "Interactive native screen preview"),
                metricsJson = metricsArr.toString(),
                chipsJson = chipsArr.toString(),
                cardsJson = cardsArr.toString(),
                primaryCta = json.optString("primaryCta", "Continue"),
                designSpecMarkdown = json.optString("designSpecMarkdown", "# Stitch Design Spec"),
                composeCodeSnippet = json.optString("composeCodeSnippet", "@Composable fun StitchScreen() {}")
            )
            StitchBlueprintResult(blueprint = entity, usedFallbackModel = isFallback)
        }
    }
}
