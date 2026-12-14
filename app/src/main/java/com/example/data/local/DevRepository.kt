package com.example.data.local

import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DevRepository(
    private val chatDao: ChatDao,
    private val customThemeDao: CustomThemeDao,
    private val stitchBlueprintDao: StitchBlueprintDao,
    private val preferencesStore: UserPreferencesStore
) {
    val userPreferences: Flow<DevUserPreferences> = preferencesStore.preferencesFlow

    val sessions: Flow<List<ChatSessionEntity>> = chatDao.observeSessions()

    val allThemes: Flow<List<DevThemeSpec>> = customThemeDao.observeCustomThemes().map { customEntities ->
        BuiltInThemes.ALL + customEntities.map { it.toThemeSpec() }
    }

    val stitchBlueprints: Flow<List<StitchBlueprintEntity>> = stitchBlueprintDao.observeBlueprints()

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(sessionId)

    suspend fun getMessagesSnapshot(sessionId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesSnapshot(sessionId)

    suspend fun createSession(
        title: String = "New Hydrogen Chat",
        thinkingDepth: HydrogenThinkingDepth = HydrogenThinkingDepth.LOW
    ): Long = chatDao.insertSession(
        ChatSessionEntity(
            title = title,
            thinkingDepth = thinkingDepth.name
        )
    )

    suspend fun getSessionById(sessionId: Long): ChatSessionEntity? =
        chatDao.getSessionById(sessionId)

    suspend fun renameSession(sessionId: Long, title: String) {
        chatDao.updateSessionTitle(sessionId, title, System.currentTimeMillis())
    }

    suspend fun updateSessionThinkingDepth(sessionId: Long, depth: HydrogenThinkingDepth) {
        chatDao.updateSessionThinkingDepth(sessionId, depth.name, System.currentTimeMillis())
        preferencesStore.setDefaultThinkingDepth(depth)
    }

    suspend fun deleteSession(sessionId: Long) {
        chatDao.deleteSession(sessionId)
    }

    suspend fun addMessage(message: ChatMessageEntity): Long {
        val id = chatDao.insertMessage(message)
        chatDao.touchSession(message.sessionId, System.currentTimeMillis())
        return id
    }

    suspend fun deleteMessage(messageId: Long) {
        chatDao.deleteMessage(messageId)
    }

    suspend fun saveCustomTheme(spec: DevThemeSpec) {
        customThemeDao.upsertTheme(CustomThemeEntity.fromSpec(spec))
    }

    suspend fun deleteCustomTheme(themeId: String) {
        customThemeDao.deleteTheme(themeId)
    }

    suspend fun setActiveThemeId(themeId: String) {
        preferencesStore.setActiveThemeId(themeId)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferencesStore.setThemeMode(mode)
    }

    suspend fun setDefaultThinkingDepth(depth: HydrogenThinkingDepth) {
        preferencesStore.setDefaultThinkingDepth(depth)
    }

    suspend fun setUiDensity(density: com.example.ui.theme.UiDensity) {
        preferencesStore.setUiDensity(density)
    }

    suspend fun setFontScale(scale: com.example.ui.theme.FontScalePreset) {
        preferencesStore.setFontScale(scale)
    }

    suspend fun saveStitchBlueprint(blueprint: StitchBlueprintEntity): Long =
        stitchBlueprintDao.insertBlueprint(blueprint)

    suspend fun deleteStitchBlueprint(blueprintId: Long) {
        stitchBlueprintDao.deleteBlueprint(blueprintId)
    }
}
