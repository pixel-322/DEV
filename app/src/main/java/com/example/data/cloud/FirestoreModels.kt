package com.example.data.cloud

import androidx.annotation.Keep
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.ThemeCornerStyle
import com.example.ui.theme.ThemeFontPreset
import com.example.ui.theme.ThemePaletteTokens
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

data class GroundingSource(
    val title: String,
    val url: String
)

object GroundingSourceCodec {
    fun encode(sources: List<GroundingSource>): String? {
        if (sources.isEmpty()) return null
        val arr = JSONArray()
        sources.take(8).forEach { src ->
            arr.put(
                JSONObject().apply {
                    put("title", src.title.take(120))
                    put("url", src.url.take(500))
                }
            )
        }
        return arr.toString().take(15_500)
    }

    fun decode(rawJson: String?): List<GroundingSource> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isNotEmpty()) {
                        add(
                            GroundingSource(
                                title = obj.optString("title", url).ifBlank { url },
                                url = url
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudChatSession(
    @DocumentId val id: String = "",
    val title: String = "",
    val thinkingDepth: String = "LOW",
    val messageCount: Int = 0,
    val lastMessagePreview: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudChatMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val content: String = "",
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val groundingSourcesJson: String? = null,
    val usedFallbackModel: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCustomTheme(
    @DocumentId val id: String = "",
    val name: String = "",
    val tagline: String = "",
    val paletteJson: String = "{}",
    val fontPreset: String = ThemeFontPreset.SPACE_GROTESK.name,
    val cornerStyle: String = ThemeCornerStyle.BALANCED.name,
    val bubbleStyle: String = ChatBubbleStyle.GLASS.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toThemeSpec(): DevThemeSpec? = runCatching {
        val root = JSONObject(paletteJson)
        val darkObj = root.getJSONObject("dark")
        val lightObj = root.getJSONObject("light")
        DevThemeSpec(
            id = id,
            name = name.ifBlank { "Custom Theme" },
            tagline = tagline,
            isBuiltIn = false,
            dark = decodeTokens(darkObj),
            light = decodeTokens(lightObj),
            fontPreset = runCatching { ThemeFontPreset.valueOf(fontPreset) }.getOrDefault(ThemeFontPreset.SPACE_GROTESK),
            cornerStyle = runCatching { ThemeCornerStyle.valueOf(cornerStyle) }.getOrDefault(ThemeCornerStyle.BALANCED),
            bubbleStyle = runCatching { ChatBubbleStyle.valueOf(bubbleStyle) }.getOrDefault(ChatBubbleStyle.GLASS),
            createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }.getOrNull()

    companion object {
        fun toCreateMap(spec: DevThemeSpec): Map<String, Any> = mapOf(
            "name" to spec.name.trim().ifBlank { "Custom Theme" }.take(60),
            "tagline" to spec.tagline.trim().take(140),
            "paletteJson" to encodePalette(spec.dark, spec.light),
            "fontPreset" to spec.fontPreset.name,
            "cornerStyle" to spec.cornerStyle.name,
            "bubbleStyle" to spec.bubbleStyle.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(spec: DevThemeSpec): Map<String, Any> = mapOf(
            "name" to spec.name.trim().ifBlank { "Custom Theme" }.take(60),
            "tagline" to spec.tagline.trim().take(140),
            "paletteJson" to encodePalette(spec.dark, spec.light),
            "fontPreset" to spec.fontPreset.name,
            "cornerStyle" to spec.cornerStyle.name,
            "bubbleStyle" to spec.bubbleStyle.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        private fun encodePalette(dark: ThemePaletteTokens, light: ThemePaletteTokens): String =
            JSONObject().apply {
                put("dark", encodeTokens(dark))
                put("light", encodeTokens(light))
            }.toString()

        private fun encodeTokens(t: ThemePaletteTokens): JSONObject = JSONObject().apply {
            put("backgroundHex", t.backgroundHex)
            put("surfaceHex", t.surfaceHex)
            put("surfaceElevatedHex", t.surfaceElevatedHex)
            put("primaryHex", t.primaryHex)
            put("onPrimaryHex", t.onPrimaryHex)
            put("secondaryHex", t.secondaryHex)
            put("accentHex", t.accentHex)
            put("foregroundHex", t.foregroundHex)
            put("mutedForegroundHex", t.mutedForegroundHex)
            put("borderHex", t.borderHex)
        }

        private fun decodeTokens(o: JSONObject): ThemePaletteTokens = ThemePaletteTokens(
            backgroundHex = o.getString("backgroundHex"),
            surfaceHex = o.getString("surfaceHex"),
            surfaceElevatedHex = o.getString("surfaceElevatedHex"),
            primaryHex = o.getString("primaryHex"),
            onPrimaryHex = o.getString("onPrimaryHex"),
            secondaryHex = o.getString("secondaryHex"),
            accentHex = o.getString("accentHex"),
            foregroundHex = o.getString("foregroundHex"),
            mutedForegroundHex = o.getString("mutedForegroundHex"),
            borderHex = o.getString("borderHex")
        )
    }
}
