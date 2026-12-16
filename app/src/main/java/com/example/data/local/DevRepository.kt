package com.example.data.local

import com.example.data.cloud.CloudSyncRepository
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.FontScalePreset
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UiDensity
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID

enum class ChatSearchScope(val label: String) {
    ALL("All"),
    TITLES("Titles"),
    MESSAGES("Messages")
}

data class ChatSearchResult(
    val summary: ChatSessionSummary,
    val matchedSnippet: String?,
    val matchedRole: String?,
    val matchedMessageId: Long?,
    val matchCount: Int,
    val semanticScore: Int? = null,
    val semanticReason: String? = null
)

class DevRepository(
    private val chatDao: ChatDao,
    private val customThemeDao: CustomThemeDao,
    private val stitchBlueprintDao: StitchBlueprintDao,
    private val preferencesStore: UserPreferencesStore,
    private val cloudSync: CloudSyncRepository
) {
    val userPreferences: Flow<DevUserPreferences> = preferencesStore.preferencesFlow
    val sessions: Flow<List<ChatSessionEntity>> = chatDao.observeSessions()
    val allThemes: Flow<List<DevThemeSpec>> = customThemeDao.observeCustomThemes().map { customEntities ->
        BuiltInThemes.ALL + customEntities.map { it.toThemeSpec() }
    }
    val stitchBlueprints: Flow<List<StitchBlueprintEntity>> = stitchBlueprintDao.observeBlueprints()

    suspend fun syncFromCloud(user: FirebaseUser) {
        cloudSync.ensureUserProfile(user)

        val cloudThemes = cloudSync.fetchCloudCustomThemes(user.uid).getOrNull().orEmpty()
        val cloudThemeIds = cloudThemes.mapTo(HashSet()) { it.id }
        cloudThemes.forEach { spec ->
            customThemeDao.upsertTheme(CustomThemeEntity.fromSpec(spec))
        }
        customThemeDao.getCustomThemesSnapshot().forEach { localTheme ->
            if (localTheme.id !in cloudThemeIds) {
                cloudSync.saveCloudCustomTheme(localTheme.toThemeSpec())
            }
        }

        val cloudChats = cloudSync.fetchAllCloudChats(user.uid).getOrNull().orEmpty()
        val cloudChatIds = HashSet<String>()
        for (cloudChat in cloudChats) {
            if (cloudChat.id.isBlank()) continue
            cloudChatIds.add(cloudChat.id)
            val existing = chatDao.getSessionByCloudId(cloudChat.id)
            val localSessionId = if (existing == null) {
                chatDao.insertSession(
                    ChatSessionEntity(
                        cloudId = cloudChat.id,
                        title = cloudChat.title.ifBlank { "Chat" },
                        thinkingDepth = cloudChat.thinkingDepth,
                        createdAt = cloudChat.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAt = cloudChat.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
            } else {
                existing.id
            }

            val existingMsgCloudIds = chatDao.getMessageCloudIds(localSessionId).toHashSet()
            val cloudMessages = cloudSync.fetchCloudMessages(user.uid, cloudChat.id).getOrNull().orEmpty()
            for (msg in cloudMessages) {
                if (msg.id.isBlank() || msg.id in existingMsgCloudIds) continue
                chatDao.insertMessage(
                    ChatMessageEntity(
                        cloudId = msg.id,
                        sessionId = localSessionId,
                        role = msg.role,
                        content = msg.content,
                        attachmentName = msg.attachmentName,
                        attachmentMimeType = msg.attachmentMimeType,
                        groundingSourcesJson = msg.groundingSourcesJson,
                        usedFallbackModel = msg.usedFallbackModel,
                        timestamp = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
            }
        }

        // Push any local-only chats created before signing in so zero local work is lost.
        chatDao.getSessionsSnapshot().forEach { localSession ->
            if (localSession.cloudId.isBlank() || localSession.cloudId in cloudChatIds) return@forEach
            val localMsgs = chatDao.getMessagesSnapshot(localSession.id)
            if (localMsgs.isEmpty()) return@forEach
            cloudSync.createCloudChat(localSession.cloudId, localSession.title, localSession.thinkingDepth)
            localMsgs.forEachIndexed { idx, msg ->
                val msgCloudId = msg.cloudId.ifBlank { UUID.randomUUID().toString() }
                cloudSync.addCloudMessage(
                    chatId = localSession.cloudId,
                    messageId = msgCloudId,
                    role = msg.role,
                    content = msg.content,
                    attachmentName = msg.attachmentName,
                    attachmentMimeType = msg.attachmentMimeType,
                    groundingSourcesJson = msg.groundingSourcesJson,
                    usedFallbackModel = msg.usedFallbackModel,
                    updatedMessageCount = idx + 1,
                    updateParentChat = idx == localMsgs.lastIndex
                )
            }
        }
    }

    suspend fun clearLocalUserCache() {
        chatDao.deleteAllSessions()
        customThemeDao.deleteAllThemes()
    }

    suspend fun clearAllSessions() {
        if (cloudSync.currentUid() != null) {
            chatDao.getSessionsSnapshot().forEach { session ->
                if (session.cloudId.isNotBlank()) {
                    cloudSync.deleteCloudChat(session.cloudId)
                }
            }
        }
        chatDao.deleteAllSessions()
    }

    suspend fun buildSessionExport(sessionId: Long, format: ChatExportFormat): ChatExportPayload? =
        buildSessionExport(sessionId, ChatExportOptions(format = format))

    suspend fun buildSessionExport(sessionId: Long, options: ChatExportOptions): ChatExportPayload? {
        val session = chatDao.getSessionById(sessionId) ?: return null
        val messages = chatDao.getMessagesSnapshot(sessionId)
        if (messages.isEmpty()) return null
        return ChatExportFormatter.exportSingleSession(session, messages, options)
    }

    suspend fun buildAllChatsExport(format: ChatExportFormat): ChatExportPayload? {
        val allSessions = chatDao.getSessionsSnapshot()
        val nonEmpty = allSessions.mapNotNull { session ->
            val msgs = chatDao.getMessagesSnapshot(session.id)
            if (msgs.isEmpty()) null else session to msgs
        }
        if (nonEmpty.isEmpty()) return null
        return ChatExportFormatter.exportAllSessions(nonEmpty, format)
    }

    suspend fun getSessionsWithPreviewForSemanticSearch(): List<Pair<ChatSessionSummary, String>> {
        val allSessions = chatDao.getSessionsSnapshot()
        return allSessions.map { session ->
            val msgs = chatDao.getMessagesSnapshot(session.id)
            val summary = ChatSessionSummary(
                id = session.id,
                title = session.title,
                thinkingDepth = session.thinkingDepth,
                createdAt = session.createdAt,
                updatedAt = session.updatedAt,
                messageCount = msgs.size,
                lastMessagePreview = msgs.lastOrNull()?.content
            )
            val digest = buildString {
                append("Title: ").append(session.title).append('\n')
                msgs.takeLast(6).forEach { m ->
                    append(if (m.role == "user") "U: " else "A: ")
                    append(m.content.replace(Regex("\\s+"), " ").take(220))
                    append('\n')
                }
            }
            summary to digest
        }
    }

    fun observeChatSearchResults(
        query: String,
        scope: ChatSearchScope = ChatSearchScope.ALL
    ): Flow<List<ChatSearchResult>> {
        val keywords = query.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

        return combine(
            chatDao.observeSessions(),
            chatDao.observeAllMessagesForSearch()
        ) { allSessions, allMessages ->
            val messagesBySession = allMessages.groupBy { it.sessionId }

            allSessions.mapNotNull { session ->
                val sessionMsgs = messagesBySession[session.id].orEmpty()
                val latestPreview = sessionMsgs.firstOrNull()?.content
                val summary = ChatSessionSummary(
                    id = session.id,
                    title = session.title,
                    thinkingDepth = session.thinkingDepth,
                    createdAt = session.createdAt,
                    updatedAt = session.updatedAt,
                    messageCount = sessionMsgs.size,
                    lastMessagePreview = latestPreview
                )

                if (keywords.isEmpty()) {
                    return@mapNotNull ChatSearchResult(
                        summary = summary,
                        matchedSnippet = latestPreview,
                        matchedRole = sessionMsgs.firstOrNull()?.role,
                        matchedMessageId = null,
                        matchCount = 0
                    )
                }

                val titleLower = session.title.lowercase()
                val titleMatchesAll = keywords.all { titleLower.contains(it.lowercase()) }
                val matchingMessages = sessionMsgs.filter { msg ->
                    val contentLower = msg.content.lowercase()
                    keywords.any { contentLower.contains(it.lowercase()) }
                }

                val sessionMatches = when (scope) {
                    ChatSearchScope.TITLES -> titleMatchesAll
                    ChatSearchScope.MESSAGES -> keywords.all { kw ->
                        val kwLower = kw.lowercase()
                        sessionMsgs.any { it.content.lowercase().contains(kwLower) }
                    }
                    ChatSearchScope.ALL -> keywords.all { kw ->
                        val kwLower = kw.lowercase()
                        titleLower.contains(kwLower) ||
                            sessionMsgs.any { it.content.lowercase().contains(kwLower) }
                    }
                }

                if (!sessionMatches) return@mapNotNull null

                val bestMessage = matchingMessages.firstOrNull { msg ->
                    val lower = msg.content.lowercase()
                    keywords.all { lower.contains(it.lowercase()) }
                } ?: matchingMessages.firstOrNull()

                val titleHits = if (scope != ChatSearchScope.MESSAGES) countKeywordHits(session.title, keywords) else 0
                val messageHits = if (scope != ChatSearchScope.TITLES) {
                    matchingMessages.sumOf { countKeywordHits(it.content, keywords) }
                } else 0

                val snippet = bestMessage?.let { buildContextualSnippet(it.content, keywords) } ?: latestPreview

                ChatSearchResult(
                    summary = summary,
                    matchedSnippet = snippet,
                    matchedRole = bestMessage?.role ?: sessionMsgs.firstOrNull()?.role,
                    matchedMessageId = bestMessage?.id,
                    matchCount = (titleHits + messageHits).coerceAtLeast(1)
                )
            }
        }.flowOn(Dispatchers.Default)
    }

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(sessionId)

    suspend fun getMessagesSnapshot(sessionId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesSnapshot(sessionId)

    suspend fun createSession(
        title: String = "New Chat",
        thinkingDepth: HydrogenThinkingDepth = HydrogenThinkingDepth.LOW
    ): Long {
        val cloudId = UUID.randomUUID().toString()
        val id = chatDao.insertSession(
            ChatSessionEntity(
                cloudId = cloudId,
                title = title,
                thinkingDepth = thinkingDepth.name
            )
        )
        if (cloudSync.currentUid() != null) {
            cloudSync.createCloudChat(cloudId, title, thinkingDepth.name)
        }
        return id
    }

    suspend fun renameSession(sessionId: Long, title: String) {
        chatDao.updateSessionTitle(sessionId, title, System.currentTimeMillis())
        if (cloudSync.currentUid() != null) {
            chatDao.getSessionById(sessionId)?.let { session ->
                if (session.cloudId.isNotBlank()) {
                    cloudSync.updateCloudChat(chatId = session.cloudId, title = title)
                }
            }
        }
    }

    suspend fun updateSessionThinkingDepth(sessionId: Long, depth: HydrogenThinkingDepth) {
        chatDao.updateSessionThinkingDepth(sessionId, depth.name, System.currentTimeMillis())
        preferencesStore.setDefaultThinkingDepth(depth)
        if (cloudSync.currentUid() != null) {
            chatDao.getSessionById(sessionId)?.let { session ->
                if (session.cloudId.isNotBlank()) {
                    cloudSync.updateCloudChat(chatId = session.cloudId, thinkingDepth = depth.name)
                }
            }
        }
    }

    suspend fun deleteSession(sessionId: Long) {
        val cloudId = if (cloudSync.currentUid() != null) {
            chatDao.getSessionById(sessionId)?.cloudId
        } else {
            null
        }
        chatDao.deleteSession(sessionId)
        if (!cloudId.isNullOrBlank()) {
            cloudSync.deleteCloudChat(cloudId)
        }
    }

    suspend fun addMessage(message: ChatMessageEntity): Long {
        val msgWithCloudId = if (message.cloudId.isBlank()) {
            message.copy(cloudId = UUID.randomUUID().toString())
        } else {
            message
        }
        val id = chatDao.insertMessage(msgWithCloudId)
        chatDao.touchSession(msgWithCloudId.sessionId, System.currentTimeMillis())
        if (cloudSync.currentUid() != null) {
            chatDao.getSessionById(msgWithCloudId.sessionId)?.let { session ->
                if (session.cloudId.isNotBlank()) {
                    val count = chatDao.getMessageCount(session.id)
                    cloudSync.addCloudMessage(
                        chatId = session.cloudId,
                        messageId = msgWithCloudId.cloudId,
                        role = msgWithCloudId.role,
                        content = msgWithCloudId.content,
                        attachmentName = msgWithCloudId.attachmentName,
                        attachmentMimeType = msgWithCloudId.attachmentMimeType,
                        groundingSourcesJson = msgWithCloudId.groundingSourcesJson,
                        usedFallbackModel = msgWithCloudId.usedFallbackModel,
                        updatedMessageCount = count
                    )
                }
            }
        }
        return id
    }

    suspend fun saveCustomTheme(spec: DevThemeSpec) {
        customThemeDao.upsertTheme(CustomThemeEntity.fromSpec(spec))
        if (cloudSync.currentUid() != null) {
            cloudSync.saveCloudCustomTheme(spec)
        }
    }

    suspend fun deleteCustomTheme(themeId: String) {
        customThemeDao.deleteTheme(themeId)
        if (cloudSync.currentUid() != null) {
            cloudSync.deleteCloudCustomTheme(themeId)
        }
    }

    suspend fun setActiveThemeId(themeId: String) = preferencesStore.setActiveThemeId(themeId)
    suspend fun setThemeMode(mode: ThemeMode) = preferencesStore.setThemeMode(mode)
    suspend fun setDefaultThinkingDepth(depth: HydrogenThinkingDepth) = preferencesStore.setDefaultThinkingDepth(depth)
    suspend fun setUiDensity(density: UiDensity) = preferencesStore.setUiDensity(density)
    suspend fun setFontScale(scale: FontScalePreset) = preferencesStore.setFontScale(scale)

    suspend fun saveStitchBlueprint(blueprint: StitchBlueprintEntity): Long =
        stitchBlueprintDao.insertBlueprint(blueprint)

    suspend fun deleteStitchBlueprint(blueprintId: Long) =
        stitchBlueprintDao.deleteBlueprint(blueprintId)
}

private fun countKeywordHits(text: String, keywords: List<String>): Int {
    if (text.isBlank() || keywords.isEmpty()) return 0
    val lower = text.lowercase()
    var count = 0
    for (kw in keywords) {
        val needle = kw.lowercase()
        var startIdx = 0
        while (true) {
            val found = lower.indexOf(needle, startIdx)
            if (found < 0) break
            count++
            startIdx = found + needle.length
        }
    }
    return count
}

private fun buildContextualSnippet(content: String, keywords: List<String>, maxLength: Int = 140): String {
    val flat = content.replace(Regex("\\s+"), " ").trim()
    if (flat.length <= maxLength) return flat
    val lower = flat.lowercase()
    val firstMatchPos = keywords
        .mapNotNull { kw -> lower.indexOf(kw.lowercase()).takeIf { it >= 0 } }
        .minOrNull() ?: 0
    val windowStart = (firstMatchPos - 36).coerceAtLeast(0)
    val windowEnd = (windowStart + maxLength).coerceAtMost(flat.length)
    val prefix = if (windowStart > 0) "…" else ""
    val suffix = if (windowEnd < flat.length) "…" else ""
    return prefix + flat.substring(windowStart, windowEnd).trim() + suffix
}
