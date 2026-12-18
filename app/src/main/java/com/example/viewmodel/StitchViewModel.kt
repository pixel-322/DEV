package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.HydrogenAiService
import com.example.ai.ImageLoaderUtil
import com.example.data.local.DevRepository
import com.example.data.local.StitchBlueprintEntity
import com.example.ui.theme.DevThemeSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray

private const val TAG = "StitchViewModel"

data class StitchMetricItem(
    val label: String,
    val value: String,
    val delta: String
)

data class StitchCardItem(
    val title: String,
    val subtitle: String,
    val badge: String,
    val category: String
)

data class ParsedStitchBlueprint(
    val entity: StitchBlueprintEntity,
    val metrics: List<StitchMetricItem>,
    val chips: List<String>,
    val cards: List<StitchCardItem>
)

enum class StitchOutputTab(val label: String) {
    PREVIEW("Live Canvas"),
    SPEC("design.md"),
    COMPOSE("Compose"),
    TOKENS("CSS / TW")
}

sealed interface StitchGenState {
    data object Idle : StitchGenState
    data object Generating : StitchGenState
    data class Error(val message: String) : StitchGenState
}

fun StitchBlueprintEntity.parseForUi(): ParsedStitchBlueprint {
    val metrics = runCatching {
        val arr = JSONArray(metricsJson)
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            StitchMetricItem(
                label = obj.optString("label", "Metric"),
                value = obj.optString("value", "--"),
                delta = obj.optString("delta", "")
            )
        }
    }.getOrDefault(emptyList())

    val chips = runCatching {
        val arr = JSONArray(chipsJson)
        (0 until arr.length()).mapNotNull { i -> arr.optString(i, "").takeIf { it.isNotBlank() } }
    }.getOrDefault(emptyList())

    val cards = runCatching {
        val arr = JSONArray(cardsJson)
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            StitchCardItem(
                title = obj.optString("title", "Component"),
                subtitle = obj.optString("subtitle", ""),
                badge = obj.optString("badge", ""),
                category = obj.optString("category", "")
            )
        }
    }.getOrDefault(emptyList())

    return ParsedStitchBlueprint(
        entity = this,
        metrics = metrics,
        chips = chips,
        cards = cards
    )
}

class StitchViewModel(
    private val repository: DevRepository,
    private val aiService: HydrogenAiService
) : ViewModel() {

    val savedBlueprints: StateFlow<List<StitchBlueprintEntity>> = repository.stitchBlueprints
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _prompt = MutableStateFlow("")
    val prompt: StateFlow<String> = _prompt.asStateFlow()

    private val _referenceImage = MutableStateFlow<PendingAttachment?>(null)
    val referenceImage: StateFlow<PendingAttachment?> = _referenceImage.asStateFlow()

    private val _selectedBlueprint = MutableStateFlow<ParsedStitchBlueprint?>(null)
    val selectedBlueprint: StateFlow<ParsedStitchBlueprint?> = _selectedBlueprint.asStateFlow()

    private val _selectedTab = MutableStateFlow(StitchOutputTab.PREVIEW)
    val selectedTab: StateFlow<StitchOutputTab> = _selectedTab.asStateFlow()

    private val _selectedFilterChip = MutableStateFlow<String?>(null)
    val selectedFilterChip: StateFlow<String?> = _selectedFilterChip.asStateFlow()

    private val _genState = MutableStateFlow<StitchGenState>(StitchGenState.Idle)
    val genState: StateFlow<StitchGenState> = _genState.asStateFlow()

    private val _usedFallbackNotice = MutableStateFlow(false)
    val usedFallbackNotice: StateFlow<Boolean> = _usedFallbackNotice.asStateFlow()

    fun onPromptChanged(value: String) {
        _prompt.value = value
        if (_genState.value is StitchGenState.Error) {
            _genState.value = StitchGenState.Idle
        }
    }

    fun selectTab(tab: StitchOutputTab) {
        _selectedTab.value = tab
    }

    fun selectFilterChip(chip: String?) {
        _selectedFilterChip.value = if (_selectedFilterChip.value == chip) null else chip
    }

    fun selectBlueprint(entity: StitchBlueprintEntity) {
        _selectedBlueprint.value = entity.parseForUi()
        _selectedFilterChip.value = null
    }

    fun deleteBlueprint(id: Long) {
        viewModelScope.launch {
            if (_selectedBlueprint.value?.entity?.id == id) {
                _selectedBlueprint.value = null
            }
            repository.deleteStitchBlueprint(id)
        }
    }

    fun attachReferenceImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            val prepared = ImageLoaderUtil.loadAndCacheImage(context, uri)
            if (prepared != null) {
                _referenceImage.value = PendingAttachment(uri, prepared.bitmap, prepared.persistedPath)
                if (_genState.value is StitchGenState.Error) {
                    _genState.value = StitchGenState.Idle
                }
            } else {
                _genState.value = StitchGenState.Error("Could not read the selected reference image.")
            }
        }
    }

    fun clearReferenceImage() {
        _referenceImage.value = null
    }

    fun generateScreen(
        activeTheme: DevThemeSpec,
        isDark: Boolean = true,
        overridePrompt: String? = null
    ) {
        val targetPrompt = (overridePrompt ?: _prompt.value).trim()
        if (targetPrompt.isBlank()) return
        if (_genState.value is StitchGenState.Generating) return

        val refBitmap: Bitmap? = _referenceImage.value?.bitmap
        _prompt.value = targetPrompt
        val activePrimary = if (isDark) activeTheme.dark.primaryHex else activeTheme.light.primaryHex

        viewModelScope.launch {
            _genState.value = StitchGenState.Generating
            _usedFallbackNotice.value = false
            try {
                val result = aiService.generateStitchScreen(
                    prompt = targetPrompt,
                    activeThemeName = activeTheme.name,
                    activePrimaryHex = activePrimary,
                    referenceImage = refBitmap
                )
                val insertedId = repository.saveStitchBlueprint(result.blueprint)
                val persisted = result.blueprint.copy(id = insertedId)
                _selectedBlueprint.value = persisted.parseForUi()
                _selectedFilterChip.value = null
                _selectedTab.value = StitchOutputTab.PREVIEW
                _usedFallbackNotice.value = result.usedFallbackModel
                _genState.value = StitchGenState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Stitch generation timed out", e)
                _genState.value = StitchGenState.Error("Stitch generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Stitch generation failed", e)
                _genState.value = StitchGenState.Error(HydrogenAiService.formatUserError(e))
            }
        }
    }
}
