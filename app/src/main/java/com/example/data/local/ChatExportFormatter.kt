package com.example.data.local

import com.example.data.cloud.GroundingSourceCodec
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChatExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    MARKDOWN("Markdown (.md)", "md", "text/markdown"),
    JSON("JSON (.json)", "json", "application/json")
}

data class ChatExportPayload(
    val fileName: String,
    val mimeType: String,
    val content: String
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
    ): ChatExportPayload {
        val slug = safeSlug(session.title)
        val fileName = "${slug}.${format.extension}"
        val body = when (format) {
            ChatExportFormat.MARKDOWN -> buildSingleMarkdown(session, messages)
            ChatExportFormat.JSON -> buildSessionJson(session, messages).toString(2)
        }
        return ChatExportPayload(fileName = fileName, mimeType = format.mimeType, content = body)
    }

    fun exportAllSessions(
        sessionsWithMessages: List<Pair<ChatSessionEntity, List<ChatMessageEntity>>>,
        format: ChatExportFormat
    ): ChatExportPayload {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "dev_ai_history_$stamp.${format.extension}"
        val body = when (format) {
            ChatExportFormat.MARKDOWN -> buildString {
                appendLine("# Dev AI — Chat History Export")
                appendLine("_Exported: ${formatDate(System.currentTimeMillis())} • ${sessionsWithMessages.size} sessions_")
                appendLine()
                sessionsWithMessages.forEach { (session, msgs) ->
                    appendLine("---")
                    appendLine()
                    append(buildSingleMarkdown(session, msgs))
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
                        arr.put(buildSessionJson(session, msgs))
                    }
                    put("sessions", arr)
                }
                root.toString(2)
            }
        }
        return ChatExportPayload(fileName = fileName, mimeType = format.mimeType, content = body)
    }

    private fun buildSingleMarkdown(
        session: ChatSessionEntity,
        messages: List<ChatMessageEntity>
    ): String = buildString {
        appendLine("# ${session.title.ifBlank { "Untitled Chat" }}")
        appendLine("_Updated: ${formatDate(session.updatedAt)} • Depth: ${session.thinkingDepth}_")
        appendLine()
        messages.forEach { msg ->
            val speaker = if (msg.role == "user") "You" else "Dev AI"
            appendLine("### $speaker (${formatDate(msg.timestamp)})")
            if (!msg.attachmentName.isNullOrBlank()) {
                appendLine("> Attachment: `${msg.attachmentName}`")
            }
            appendLine(msg.content.trim())
            val sources = GroundingSourceCodec.decode(msg.groundingSourcesJson)
            if (sources.isNotEmpty()) {
                appendLine()
                appendLine("Sources:")
                sources.forEach { src -> appendLine("- [${src.title}](${src.url})") }
            }
            appendLine()
        }
    }.trimEnd()

    private fun buildSessionJson(
        session: ChatSessionEntity,
        messages: List<ChatMessageEntity>
    ): JSONObject = JSONObject().apply {
        put("title", session.title)
        put("thinkingDepth", session.thinkingDepth)
        put("createdAt", session.createdAt)
        put("updatedAt", session.updatedAt)
        val msgArray = JSONArray()
        messages.forEach { msg ->
            msgArray.put(
                JSONObject().apply {
                    put("role", msg.role)
                    put("content", msg.content)
                    put("timestamp", msg.timestamp)
                    if (!msg.attachmentName.isNullOrBlank()) put("attachmentName", msg.attachmentName)
                    val sources = GroundingSourceCodec.decode(msg.groundingSourcesJson)
                    if (sources.isNotEmpty()) {
                        val srcArr = JSONArray()
                        sources.forEach { src ->
                            srcArr.put(JSONObject().put("title", src.title).put("url", src.url))
                        }
                        put("sources", srcArr)
                    }
                }
            )
        }
        put("messages", msgArray)
    }
}
