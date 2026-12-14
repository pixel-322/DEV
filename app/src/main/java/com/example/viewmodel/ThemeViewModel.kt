package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.HydrogenAiService
import com.example.ai.ImageLoaderUtil
import com.example.data.local.DevRepository
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.ThemeCornerStyle
import com.example.ui.theme.ThemeFontPreset
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemeTokenCodec
import com.example.ui.theme.normalizeHex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ThemeViewModel"

sealed interface AiThemeGenState {
    data object Idle : AiThemeGenState
    data object Generating : AiThemeGenState
    data class Success(val themeName: String, val usedFallback: Boolean) : AiThemeGenState
    data class Error(val message: String) : AiThemeGenState
}

enum class TokenExportFormat(val label: String) {
    CSS_VARS("CSS Variables"),
    TAILWIND("Tailwind @theme"),
    COMPOSE("Jetpack Compose")
}

class ThemeViewModel(
    private val repository: DevRepository,
    private val aiService: HydrogenAiService
) : ViewModel() {

    val allThemes: StateFlow<List<DevThemeSpec>> = repository.allThemes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BuiltInThemes.ALL)

    val themeMode: StateFlow<ThemeMode> = repository.userPreferences
        .map { it.themeMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.DARK)

    val uiDensity: StateFlow<com.example.ui.theme.UiDensity> = repository.userPreferences
        .map { it.uiDensity }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.example.ui.theme.UiDensity.COMFORTABLE)

    val fontScale: StateFlow<com.example.ui.theme.FontScalePreset> = repository.userPreferences
        .map { it.fontScale }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.example.ui.theme.FontScalePreset.STANDARD)

    val activeTheme: StateFlow<DevThemeSpec> = combine(
        repository.allThemes,
        repository.userPreferences
    ) { themes, prefs ->
        themes.firstOrNull { it.id == prefs.activeThemeId } ?: BuiltInThemes.OBSIDIAN_MONO
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BuiltInThemes.OBSIDIAN_MONO)

    private val _themePrompt = MutableStateFlow("")
    val themePrompt: StateFlow<String> = _themePrompt.asStateFlow()

    private val _inspirationImage = MutableStateFlow<PendingAttachment?>(null)
    val inspirationImage: StateFlow<PendingAttachment?> = _inspirationImage.asStateFlow()

    private val _aiState = MutableStateFlow<AiThemeGenState>(AiThemeGenState.Idle)
    val aiState: StateFlow<AiThemeGenState> = _aiState.asStateFlow()

    private val _exportFormat = MutableStateFlow(TokenExportFormat.CSS_VARS)
    val exportFormat: StateFlow<TokenExportFormat> = _exportFormat.asStateFlow()

    fun onThemePromptChanged(value: String) {
        _themePrompt.value = value
    }

    fun selectExportFormat(format: TokenExportFormat) {
        _exportFormat.value = format
    }

    fun selectTheme(themeId: String) {
        viewModelScope.launch {
            repository.setActiveThemeId(themeId)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setUiDensity(density: com.example.ui.theme.UiDensity) {
        viewModelScope.launch {
            repository.setUiDensity(density)
        }
    }

    fun setFontScale(scale: com.example.ui.theme.FontScalePreset) {
        viewModelScope.launch {
            repository.setFontScale(scale)
        }
    }

    fun toggleQuickDarkLight() {
        val next = if (themeMode.value == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
        setThemeMode(next)
    }

    fun attachInspirationImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            val prepared = ImageLoaderUtil.loadAndCacheImage(context, uri)
            if (prepared != null) {
                _inspirationImage.value = PendingAttachment(uri, prepared.bitmap, prepared.persistedPath)
            }
        }
    }

    fun clearInspirationImage() {
        _inspirationImage.value = null
    }

    fun generateAiTheme(overridePrompt: String? = null) {
        val promptText = (overridePrompt ?: _themePrompt.value).trim()
        if (promptText.isBlank() && _inspirationImage.value == null) return
        if (_aiState.value is AiThemeGenState.Generating) return

        val effectivePrompt = promptText.ifBlank { "Extract a cohesive UI color palette and aesthetic from this image." }
        val refBitmap = _inspirationImage.value?.bitmap

        viewModelScope.launch {
            _aiState.value = AiThemeGenState.Generating
            try {
                val result = aiService.generateStitchTheme(
                    prompt = effectivePrompt,
                    referenceImage = refBitmap
                )
                repository.saveCustomTheme(result.themeSpec)
                repository.setActiveThemeId(result.themeSpec.id)
                _themePrompt.value = ""
                _inspirationImage.value = null
                _aiState.value = AiThemeGenState.Success(
                    themeName = result.themeSpec.name,
                    usedFallback = result.usedFallbackModel
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI theme generation timed out", e)
                _aiState.value = AiThemeGenState.Error("Theme generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI theme generation failed", e)
                _aiState.value = AiThemeGenState.Error(
                    e.localizedMessage ?: "Failed to generate Stitch theme."
                )
            }
        }
    }

    fun saveManualCustomTheme(
        name: String,
        primaryHex: String,
        secondaryHex: String,
        accentHex: String,
        darkBgHex: String,
        darkSurfaceHex: String,
        fontPreset: ThemeFontPreset,
        cornerStyle: ThemeCornerStyle,
        bubbleStyle: ChatBubbleStyle
    ) {
        val base = activeTheme.value
        val normPrimary = normalizeHex(primaryHex, base.dark.primaryHex)
        val normSecondary = normalizeHex(secondaryHex, base.dark.secondaryHex)
        val normAccent = normalizeHex(accentHex, base.dark.accentHex)
        val normDarkBg = normalizeHex(darkBgHex, base.dark.backgroundHex)
        val normDarkSurface = normalizeHex(darkSurfaceHex, base.dark.surfaceHex)

        val customSpec = DevThemeSpec(
            id = "manual_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "Custom Studio Theme" },
            tagline = "Hand-tuned in DEV Theme Studio",
            isBuiltIn = false,
            dark = base.dark.copy(
                backgroundHex = normDarkBg,
                surfaceHex = normDarkSurface,
                primaryHex = normPrimary,
                secondaryHex = normSecondary,
                accentHex = normAccent
            ),
            light = base.light.copy(
                primaryHex = normPrimary,
                secondaryHex = normSecondary,
                accentHex = normAccent
            ),
            fontPreset = fontPreset,
            cornerStyle = cornerStyle,
            bubbleStyle = bubbleStyle
        )

        viewModelScope.launch {
            repository.saveCustomTheme(customSpec)
            repository.setActiveThemeId(customSpec.id)
        }
    }

    fun applyAccentFromStitchBlueprint(title: String, accentHex: String, surfaceHex: String) {
        val base = activeTheme.value
        val customSpec = DevThemeSpec(
            id = "stitch_palette_${System.currentTimeMillis()}",
            name = "${title.take(18)} Theme",
            tagline = "Extracted from Google Stitch blueprint",
            isBuiltIn = false,
            dark = base.dark.copy(
                primaryHex = normalizeHex(accentHex, base.dark.primaryHex),
                surfaceHex = normalizeHex(surfaceHex, base.dark.surfaceHex),
                accentHex = normalizeHex(accentHex, base.dark.accentHex)
            ),
            light = base.light.copy(
                primaryHex = normalizeHex(accentHex, base.light.primaryHex),
                accentHex = normalizeHex(accentHex, base.light.accentHex)
            ),
            fontPreset = base.fontPreset,
            cornerStyle = base.cornerStyle,
            bubbleStyle = base.bubbleStyle
        )
        viewModelScope.launch {
            repository.saveCustomTheme(customSpec)
            repository.setActiveThemeId(customSpec.id)
        }
    }

    fun importFromCssVariables(cssText: String, themeName: String): Boolean {
        val parsed = ThemeTokenCodec.parseCssVariables(
            cssInput = cssText,
            name = themeName,
            base = activeTheme.value
        ) ?: return false

        viewModelScope.launch {
            repository.saveCustomTheme(parsed)
            repository.setActiveThemeId(parsed.id)
        }
        return true
    }

    fun deleteCustomTheme(themeId: String) {
        viewModelScope.launch {
            if (activeTheme.value.id == themeId) {
                repository.setActiveThemeId(BuiltInThemes.OBSIDIAN_MONO.id)
            }
            repository.deleteCustomTheme(themeId)
        }
    }
}
