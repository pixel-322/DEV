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
import com.example.ui.theme.LiveColorRole
import com.example.ui.theme.StitchAccentPreset
import com.example.ui.theme.SurfaceTonePreset
import com.example.ui.theme.ThemeCornerStyle
import com.example.ui.theme.ThemeFontPreset
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePaletteTokens
import com.example.ui.theme.ThemeTokenCodec
import com.example.ui.theme.autoContrastOnHex
import com.example.ui.theme.deriveSurfaceLadder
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

    private val _liveDraftTheme = MutableStateFlow<DevThemeSpec?>(null)
    val isLiveDraftActive: StateFlow<Boolean> = _liveDraftTheme
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _surfaceContrast = MutableStateFlow(1.0f)
    val surfaceContrast: StateFlow<Float> = _surfaceContrast.asStateFlow()

    val activeTheme: StateFlow<DevThemeSpec> = combine(
        repository.allThemes,
        repository.userPreferences,
        _liveDraftTheme
    ) { themes, prefs, draft ->
        draft ?: (themes.firstOrNull { it.id == prefs.activeThemeId } ?: BuiltInThemes.OBSIDIAN_MONO)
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
        _liveDraftTheme.value = null
        _surfaceContrast.value = 1.0f
        viewModelScope.launch {
            repository.setActiveThemeId(themeId)
        }
    }

    private fun editLiveDraft(transform: (DevThemeSpec) -> DevThemeSpec) {
        val current = _liveDraftTheme.value ?: activeTheme.value
        _liveDraftTheme.value = transform(current)
    }

    fun updateLiveColor(role: LiveColorRole, hex: String, isDark: Boolean) {
        editLiveDraft { spec ->
            val targetTokens = if (isDark) spec.dark else spec.light
            val updatedTokens = updatePaletteToken(targetTokens, role, hex)
            if (isDark) spec.copy(dark = updatedTokens) else spec.copy(light = updatedTokens)
        }
    }

    fun applyLiveSurfaceTone(preset: SurfaceTonePreset) {
        _surfaceContrast.value = 1.0f
        editLiveDraft { spec ->
            if (preset.isDark) {
                spec.copy(
                    dark = spec.dark.copy(
                        backgroundHex = preset.backgroundHex,
                        surfaceHex = preset.surfaceHex,
                        surfaceElevatedHex = preset.surfaceElevatedHex,
                        borderHex = preset.borderHex,
                        foregroundHex = preset.foregroundHex,
                        mutedForegroundHex = preset.mutedForegroundHex
                    )
                )
            } else {
                spec.copy(
                    light = spec.light.copy(
                        backgroundHex = preset.backgroundHex,
                        surfaceHex = preset.surfaceHex,
                        surfaceElevatedHex = preset.surfaceElevatedHex,
                        borderHex = preset.borderHex,
                        foregroundHex = preset.foregroundHex,
                        mutedForegroundHex = preset.mutedForegroundHex
                    )
                )
            }
        }
    }

    fun updateLiveSurfaceContrast(boost: Float, isDark: Boolean) {
        val clamped = boost.coerceIn(0.4f, 1.8f)
        _surfaceContrast.value = clamped
        editLiveDraft { spec ->
            val currentTokens = if (isDark) spec.dark else spec.light
            val adjusted = deriveSurfaceLadder(currentTokens.backgroundHex, isDark, clamped)(currentTokens)
            if (isDark) spec.copy(dark = adjusted) else spec.copy(light = adjusted)
        }
    }

    fun applyLiveObsidianBase(baseHex: String, isDark: Boolean) {
        val norm = normalizeHex(baseHex, if (isDark) "#0B0D12" else "#F4F6FA")
        editLiveDraft { spec ->
            val currentTokens = if (isDark) spec.dark else spec.light
            val adjusted = deriveSurfaceLadder(norm, isDark, _surfaceContrast.value)(currentTokens)
            if (isDark) spec.copy(dark = adjusted) else spec.copy(light = adjusted)
        }
    }

    fun applyLiveStitchAccentPreset(preset: StitchAccentPreset, isDark: Boolean) {
        val normPrimary = normalizeHex(preset.primaryHex, "#2979FF")
        val normSecondary = normalizeHex(preset.secondaryHex, "#FF2E54")
        val normAccent = normalizeHex(preset.accentHex, "#00C8FF")
        editLiveDraft { spec ->
            val targetTokens = if (isDark) spec.dark else spec.light
            val withSurfaces = if (isDark) {
                deriveSurfaceLadder(preset.obsidianBgHex, true, _surfaceContrast.value)(targetTokens)
            } else {
                targetTokens
            }
            val updated = withSurfaces.copy(
                primaryHex = normPrimary,
                onPrimaryHex = autoContrastOnHex(normPrimary),
                secondaryHex = normSecondary,
                accentHex = normAccent
            )
            if (isDark) {
                spec.copy(
                    dark = updated,
                    light = spec.light.copy(
                        primaryHex = normPrimary,
                        onPrimaryHex = autoContrastOnHex(normPrimary),
                        secondaryHex = normSecondary,
                        accentHex = normAccent
                    )
                )
            } else {
                spec.copy(light = updated)
            }
        }
    }

    fun updateLiveFont(preset: ThemeFontPreset) {
        editLiveDraft { it.copy(fontPreset = preset) }
    }

    fun updateLiveCornerStyle(style: ThemeCornerStyle) {
        editLiveDraft { it.copy(cornerStyle = style) }
    }

    fun updateLiveBubbleStyle(style: ChatBubbleStyle) {
        editLiveDraft { it.copy(bubbleStyle = style) }
    }

    fun discardLiveDraft() {
        _liveDraftTheme.value = null
        _surfaceContrast.value = 1.0f
    }

    fun saveLiveDraftAsTheme(name: String): String {
        val draft = _liveDraftTheme.value ?: activeTheme.value
        val finalName = name.trim().ifBlank { "${draft.name.removeSuffix(" Remix")} Live" }
        val savedSpec = draft.copy(
            id = "stitch_live_${System.currentTimeMillis()}",
            name = finalName,
            tagline = "Tuned live in Stitch Theme Studio",
            isBuiltIn = false,
            createdAt = System.currentTimeMillis()
        )
        _liveDraftTheme.value = null
        _surfaceContrast.value = 1.0f
        viewModelScope.launch {
            repository.saveCustomTheme(savedSpec)
            repository.setActiveThemeId(savedSpec.id)
        }
        return finalName
    }

    private fun updatePaletteToken(
        tokens: ThemePaletteTokens,
        role: LiveColorRole,
        rawHex: String
    ): ThemePaletteTokens = when (role) {
        LiveColorRole.PRIMARY -> {
            val norm = normalizeHex(rawHex, tokens.primaryHex)
            tokens.copy(primaryHex = norm, onPrimaryHex = autoContrastOnHex(norm))
        }
        LiveColorRole.ACCENT -> tokens.copy(accentHex = normalizeHex(rawHex, tokens.accentHex))
        LiveColorRole.SECONDARY -> tokens.copy(secondaryHex = normalizeHex(rawHex, tokens.secondaryHex))
        LiveColorRole.BACKGROUND -> tokens.copy(backgroundHex = normalizeHex(rawHex, tokens.backgroundHex))
        LiveColorRole.SURFACE -> tokens.copy(surfaceHex = normalizeHex(rawHex, tokens.surfaceHex))
        LiveColorRole.SURFACE_ELEVATED -> tokens.copy(surfaceElevatedHex = normalizeHex(rawHex, tokens.surfaceElevatedHex))
        LiveColorRole.BORDER -> tokens.copy(borderHex = normalizeHex(rawHex, tokens.borderHex))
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
                if (_aiState.value is AiThemeGenState.Error) {
                    _aiState.value = AiThemeGenState.Idle
                }
            } else {
                _aiState.value = AiThemeGenState.Error("Could not read the selected inspiration image.")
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
                _liveDraftTheme.value = null
                _surfaceContrast.value = 1.0f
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
                _aiState.value = AiThemeGenState.Error(HydrogenAiService.formatUserError(e))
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
                onPrimaryHex = autoContrastOnHex(normPrimary),
                secondaryHex = normSecondary,
                accentHex = normAccent
            ),
            light = base.light.copy(
                primaryHex = normPrimary,
                onPrimaryHex = autoContrastOnHex(normPrimary),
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
        val normDarkPrimary = normalizeHex(accentHex, base.dark.primaryHex)
        val normLightPrimary = normalizeHex(accentHex, base.light.primaryHex)
        val customSpec = DevThemeSpec(
            id = "stitch_palette_${System.currentTimeMillis()}",
            name = "${title.take(18)} Theme",
            tagline = "Extracted from Google Stitch blueprint",
            isBuiltIn = false,
            dark = base.dark.copy(
                primaryHex = normDarkPrimary,
                onPrimaryHex = autoContrastOnHex(normDarkPrimary),
                surfaceHex = normalizeHex(surfaceHex, base.dark.surfaceHex),
                accentHex = normDarkPrimary
            ),
            light = base.light.copy(
                primaryHex = normLightPrimary,
                onPrimaryHex = autoContrastOnHex(normLightPrimary),
                accentHex = normLightPrimary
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
        if (_liveDraftTheme.value?.id == themeId) {
            _liveDraftTheme.value = null
            _surfaceContrast.value = 1.0f
        }
        viewModelScope.launch {
            if (activeTheme.value.id == themeId) {
                repository.setActiveThemeId(BuiltInThemes.OBSIDIAN_MONO.id)
            }
            repository.deleteCustomTheme(themeId)
        }
    }
}
