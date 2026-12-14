package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class ChatSessionSummary(
    val id: Long,
    val title: String,
    val thinkingDepth: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messageCount: Int,
    val lastMessagePreview: String?
)

data class MessageSearchRow(
    val id: Long,
    val sessionId: Long,
    val role: String,
    val content: String,
    val timestamp: Long
)

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    suspend fun getSessionsSnapshot(): List<ChatSessionEntity>

    @Query("SELECT id, sessionId, role, content, timestamp FROM chat_messages ORDER BY timestamp DESC, id DESC")
    fun observeAllMessagesForSearch(): Flow<List<MessageSearchRow>>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): ChatSessionEntity?

    @Query("SELECT * FROM chat_sessions WHERE cloudId = :cloudId LIMIT 1")
    suspend fun getSessionByCloudId(cloudId: String): ChatSessionEntity?

    @Query("SELECT COUNT(*) FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun getMessageCount(sessionId: Long): Int

    @Query("SELECT cloudId FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun getMessageCloudIds(sessionId: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Query("UPDATE chat_sessions SET title = :title, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionTitle(sessionId: Long, title: String, updatedAt: Long)

    @Query("UPDATE chat_sessions SET thinkingDepth = :depth, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionThinkingDepth(sessionId: Long, depth: String, updatedAt: Long)

    @Query("UPDATE chat_sessions SET updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun touchSession(sessionId: Long, updatedAt: Long)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM chat_sessions")
    suspend fun deleteAllSessions()

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesSnapshot(sessionId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: Long)
}

@Dao
interface CustomThemeDao {
    @Query("SELECT * FROM custom_themes ORDER BY createdAt DESC")
    fun observeCustomThemes(): Flow<List<CustomThemeEntity>>

    @Query("SELECT * FROM custom_themes ORDER BY createdAt DESC")
    suspend fun getCustomThemesSnapshot(): List<CustomThemeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTheme(theme: CustomThemeEntity)

    @Query("DELETE FROM custom_themes WHERE id = :themeId")
    suspend fun deleteTheme(themeId: String)

    @Query("DELETE FROM custom_themes")
    suspend fun deleteAllThemes()
}

@Dao
interface StitchBlueprintDao {
    @Query("SELECT * FROM stitch_blueprints ORDER BY createdAt DESC")
    fun observeBlueprints(): Flow<List<StitchBlueprintEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlueprint(blueprint: StitchBlueprintEntity): Long

    @Query("DELETE FROM stitch_blueprints WHERE id = :blueprintId")
    suspend fun deleteBlueprint(blueprintId: Long)
}
