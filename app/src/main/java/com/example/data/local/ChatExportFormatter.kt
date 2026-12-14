package com.example.data.local

import com.example.data.cloud.GroundingSourceCodec
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChatExportFormat(
    val label: String,
    val shortLabel: String,
    val extension: String,
    val mimeType: String
) {
    MARKDOWN("Markdown (.md)", "Markdown", "md", "text/markdown"),
    JSON("JSON (.json)", "JSON", "json", "application/json"),
    PLAIN_TEXT("Plain Text (.txt)", "Plain Text", "txt", "text/plain")
}

data class ChatExportOptions(
    val format: ChatExportFormat = ChatExportFormat.MARKDOWN,
    val includeMetadataHeader: Boolean = true,
    val includeTimestamps: Boolean = true,
    val includeSources: Boolean = true,
    val includeAttachments: Boolean = true
)

data class ChatExportPayload(
    val fileName: String,
    val mimeType: String,
    val content: String,
    val messageCount: Int = 0,
    val sessionTitle: String = ""
)

object ChatExportFormatter {

    private fun formatDate(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))

    private fun safeSlug(raw: String): String {
        val cleaned = raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
        return cleaned.ifBlank { "dev_chat" }
    }

    fun exportSingleSession(
        session: ChatSessionEntity,
        messages: List<ChatMessageEntity>,
        format: ChatExportFormat
    ): ChatExportPayload = exportSingleSession(
        session = session,
        messages = messages,
        options = ChatExportOptions(format = format)
    )

    fun exportSingleSession(
        session: ChatSessionEntity,
        messages: List<ChatMessageEntity>,
        options: ChatExportOptions
    ): ChatExportPayload {
        val slug = safeSlug(session.title)
        val fileName = "${slug}.${options.format.extension}"
        val body = when (options.format) {
            ChatExportFormat.MARKDOWN -> buildSingleMarkdown(session, messages, options)
            ChatExportFormat.JSON -> buildSessionJson(session, messages, options).toString(2)
            ChatExportFormat.PLAIN_TEXT -> buildSinglePlainText(session, messages, options)
        }
        return ChatExportPayload(
            fileName = fileName,
            mimeType = options.format.mimeType,
            content = body,
            messageCount = messages.size,
            sessionTitle = session.title.ifBlank { "Untitled Chat" }
        )
    }

    fun exportAllSessions(
        sessionsWithMessages: List<Pair<ChatSessionEntity, List<ChatMessageEntity>>>,
        format: ChatExportFormat
    ): ChatExportPayload {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "dev_ai_history_$stamp.${format.extension}"
        val defaults = ChatExportOptions(format = format)
        val body = when (format) {
            ChatExportFormat.MARKDOWN -> buildString {
                appendLine("# Dev AI — Chat History Export")
                appendLine("_Exported: ${formatDate(System.currentTimeMillis())} • ${sessionsWithMessages.size} sessions_")
                appendLine()
                sessionsWithMessages.forEach { (session, msgs) ->
                    appendLine("---")
                    appendLine()
                    append(buildSingleMarkdown(session, msgs, defaults))
                    appendLine()
                }
            }.trimEnd()
            ChatExportFormat.JSON -> {
                val root = JSONObject().apply {
                    put("app", "Dev AI")
                    put("exportedAt", System.currentTimeMillis())
                    put("sessionCount", sessionsWithMessages.size)
                    val arr = JSONArray()
                    sessionsWithMessages.forEach { (session, msgs) ->
                        arr.put(buildSessionJson(session, msgs, defaults))
                    }
                    put("sessions", arr)
                }
                root.toString(2)
            }
            ChatExportFormat.PLAIN_TEXT -> buildString {
                appendLine("DEV AI — CHAT HISTORY EXPORT")
                appendLine("Exported: ${formatDate(System.currentTimeMillis())} | Sessions: ${sessionsWithMessages.size}")
                appendLine("=".repeat(48))
                appendLine()
                sessionsWithMessages.forEach { (session, msgs) ->
                    append(buildSinglePlainText(session, msgs, defaults))
                    appendLine()
                    appendLine("-".repeat(48))
                    appendLine()
                }
            }.trimEnd()
        }
        return ChatExportPayload(
            fileName = fileName,
            mimeType = format.mimeType,
            content = body,
            messageCount = sessionsWithMessages.sumOf { it.second.size },
            sessionTitle = "All Chats"
        )
    }

    private fun buildSingleMarkdown(
        session: ChatSessionEntity,
        messages: List<ChatMessageEntity>,
        options: ChatExportOptions
    ): String = buildString {
        if (options.includeMetadataHeader) {
            appendLine("# ${session.title.ifBlank { "Untitled Chat" }}")
            appendLine("_Updated: ${formatDate(session.updatedAt)} • Depth: ${session.thinkingDepth} • ${messages.size} messages_")
            appendLine()
        }
        messages.forEach { msg ->
            val speaker = if (msg.role == "user") "You" else "Dev AI"
            val tsSuffix = if (options.includeTimestamps) " (${formatDate(msg.timestamp)})" else ""
            appendLine("### $speaker$tsSuffix")
            if (options.includeAttachments && !msg.attachmentName.isNullOrBlank()) {
                appendLine("> Attachment: `${msg.attachmentName}`")
            }
            appendLine(msg.content.trim())
            if (options.includeSources) {
                val sources = GroundingSourceCodec.decode(msg.groundingSourcesJson)
                if (sources.isNotEmpty()) {
                    appendLine()
                    appendLine("Sources:")
                    sources.forEach { src -> appendLine("- [${src.title}](${src.url})") }
                }
            }
            appendLine()
        }
    }.trimEnd()

    private fun buildSinglePlainText(
        session: ChatSessionEntity,
        messages: List<ChatMessageEntity>,
        options: ChatExportOptions
    ): String = buildString {
        if (options.includeMetadataHeader) {
            appendLine("DEV AI — ${session.title.ifBlank { "Untitled Chat" }}")
            appendLine("Updated: ${formatDate(session.updatedAt)} | Depth: ${session.thinkingDepth} | Messages: ${messages.size}")
            appendLine("=".repeat(44))
            appendLine()
        }
        messages.forEach { msg ->
            val speaker = if (msg.role == "user") "YOU" else "DEV AI"
            val tsSuffix = if (options.includeTimestamps) " [${formatDate(msg.timestamp)}]" else ""
            appendLine("$speaker$tsSuffix:")
            if (options.includeAttachments && !msg.attachmentName.isNullOrBlank()) {
                appendLine("[Attachment: ${msg.attachmentName}]")
            }
            appendLine(msg.content.trim())
            if (options.includeSources) {
                val sources = GroundingSourceCodec.decode(msg.groundingSourcesJson)
                if (sources.isNotEmpty()) {
                    appendLine("Sources: " + sources.joinToString("; ") { "${it.title} (${it.url})" })
                }
            }
            appendLine()
        }
    }.trimEnd()

    private fun buildSessionJson(
        session: ChatSessionEntity,
        messages: List<ChatMessageEntity>,
        options: ChatExportOptions
    ): JSONObject = JSONObject().apply {
        if (options.includeMetadataHeader) {
            put("app", "Dev AI")
            put("title", session.title.ifBlank { "Untitled Chat" })
            put("thinkingDepth", session.thinkingDepth)
            put("createdAt", session.createdAt)
            put("updatedAt", session.updatedAt)
        }
        val msgArray = JSONArray()
        messages.forEach { msg ->
            msgArray.put(
                JSONObject().apply {
                    put("role", msg.role)
                    put("content", msg.content)
                    if (options.includeTimestamps) put("timestamp", msg.timestamp)
                    if (options.includeAttachments && !msg.attachmentName.isNullOrBlank()) {
                        put("attachmentName", msg.attachmentName)
                    }
                    if (options.includeSources) {
                        val sources = GroundingSourceCodec.decode(msg.groundingSourcesJson)
                        if (sources.isNotEmpty()) {
                            val srcArr = JSONArray()
                            sources.forEach { src ->
                                srcArr.put(JSONObject().put("title", src.title).put("url", src.url))
                            }
                            put("sources", srcArr)
                        }
                    }
                }
            )
        }
        put("messages", msgArray)
    }
}
