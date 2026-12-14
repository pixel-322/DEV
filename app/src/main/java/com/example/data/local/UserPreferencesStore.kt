package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.FontScalePreset
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UiDensity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.devPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "dev_user_prefs")

data class DevUserPreferences(
    val activeThemeId: String = BuiltInThemes.OBSIDIAN_MONO.id,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultThinkingDepth: HydrogenThinkingDepth = HydrogenThinkingDepth.LOW,
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val fontScale: FontScalePreset = FontScalePreset.STANDARD
)

class UserPreferencesStore(private val context: Context) {
    private object Keys {
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id_mono_v2")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THINKING_DEPTH = stringPreferencesKey("thinking_depth_fast_v3")
        val UI_DENSITY = stringPreferencesKey("ui_density")
        val FONT_SCALE = stringPreferencesKey("font_scale")
    }

    val preferencesFlow: Flow<DevUserPreferences> = context.devPrefsDataStore.data.map { prefs ->
        DevUserPreferences(
            activeThemeId = prefs[Keys.ACTIVE_THEME_ID] ?: BuiltInThemes.OBSIDIAN_MONO.id,
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            defaultThinkingDepth = runCatching {
                HydrogenThinkingDepth.valueOf(prefs[Keys.THINKING_DEPTH] ?: HydrogenThinkingDepth.LOW.name)
            }.getOrDefault(HydrogenThinkingDepth.LOW),
            uiDensity = runCatching {
                UiDensity.valueOf(prefs[Keys.UI_DENSITY] ?: UiDensity.COMFORTABLE.name)
            }.getOrDefault(UiDensity.COMFORTABLE),
            fontScale = runCatching {
                FontScalePreset.valueOf(prefs[Keys.FONT_SCALE] ?: FontScalePreset.STANDARD.name)
            }.getOrDefault(FontScalePreset.STANDARD)
        )
    }

    suspend fun setActiveThemeId(themeId: String) {
        context.devPrefsDataStore.edit { it[Keys.ACTIVE_THEME_ID] = themeId }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.devPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultThinkingDepth(depth: HydrogenThinkingDepth) {
        context.devPrefsDataStore.edit { it[Keys.THINKING_DEPTH] = depth.name }
    }

    suspend fun setUiDensity(density: UiDensity) {
        context.devPrefsDataStore.edit { it[Keys.UI_DENSITY] = density.name }
    }

    suspend fun setFontScale(scale: FontScalePreset) {
        context.devPrefsDataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }
}
