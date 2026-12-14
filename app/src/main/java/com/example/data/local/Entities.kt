package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.DevThemeSpec
import com.example.ui.theme.ThemeCornerStyle
import com.example.ui.theme.ThemeFontPreset
import com.example.ui.theme.ThemePaletteTokens

enum class HydrogenThinkingDepth(val label: String, val badge: String) {
    LOW("Low (Fast)", "LOW"),
    MEDIUM("Medium (Balanced)", "MED"),
    HIGH("High (Deep)", "HIGH")
}

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cloudId: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val thinkingDepth: String = HydrogenThinkingDepth.LOW.name,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cloudId: String = java.util.UUID.randomUUID().toString(),
    val sessionId: Long,
    val role: String, // "user" or "model"
    val content: String,
    val imageUri: String? = null,
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val groundingSourcesJson: String? = null,
    val usedFallbackModel: Boolean = false,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_themes")
data class CustomThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val tagline: String,
    val darkBackgroundHex: String,
    val darkSurfaceHex: String,
    val darkSurfaceElevatedHex: String,
    val darkPrimaryHex: String,
    val darkOnPrimaryHex: String,
    val darkSecondaryHex: String,
    val darkAccentHex: String,
    val darkForegroundHex: String,
    val darkMutedForegroundHex: String,
    val darkBorderHex: String,
    val lightBackgroundHex: String,
    val lightSurfaceHex: String,
    val lightSurfaceElevatedHex: String,
    val lightPrimaryHex: String,
    val lightOnPrimaryHex: String,
    val lightSecondaryHex: String,
    val lightAccentHex: String,
    val lightForegroundHex: String,
    val lightMutedForegroundHex: String,
    val lightBorderHex: String,
    val fontPreset: String,
    val cornerStyle: String,
    val bubbleStyle: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toThemeSpec(): DevThemeSpec = DevThemeSpec(
        id = id,
        name = name,
        tagline = tagline,
        isBuiltIn = false,
        dark = ThemePaletteTokens(
            backgroundHex = darkBackgroundHex,
            surfaceHex = darkSurfaceHex,
            surfaceElevatedHex = darkSurfaceElevatedHex,
            primaryHex = darkPrimaryHex,
            onPrimaryHex = darkOnPrimaryHex,
            secondaryHex = darkSecondaryHex,
            accentHex = darkAccentHex,
            foregroundHex = darkForegroundHex,
            mutedForegroundHex = darkMutedForegroundHex,
            borderHex = darkBorderHex
        ),
        light = ThemePaletteTokens(
            backgroundHex = lightBackgroundHex,
            surfaceHex = lightSurfaceHex,
            surfaceElevatedHex = lightSurfaceElevatedHex,
            primaryHex = lightPrimaryHex,
            onPrimaryHex = lightOnPrimaryHex,
            secondaryHex = lightSecondaryHex,
            accentHex = lightAccentHex,
            foregroundHex = lightForegroundHex,
            mutedForegroundHex = lightMutedForegroundHex,
            borderHex = lightBorderHex
        ),
        fontPreset = runCatching { ThemeFontPreset.valueOf(fontPreset) }.getOrDefault(ThemeFontPreset.SPACE_GROTESK),
        cornerStyle = runCatching { ThemeCornerStyle.valueOf(cornerStyle) }.getOrDefault(ThemeCornerStyle.BALANCED),
        bubbleStyle = runCatching { ChatBubbleStyle.valueOf(bubbleStyle) }.getOrDefault(ChatBubbleStyle.GLASS),
        createdAt = createdAt
    )

    companion object {
        fun fromSpec(spec: DevThemeSpec): CustomThemeEntity = CustomThemeEntity(
            id = spec.id,
            name = spec.name,
            tagline = spec.tagline,
            darkBackgroundHex = spec.dark.backgroundHex,
            darkSurfaceHex = spec.dark.surfaceHex,
            darkSurfaceElevatedHex = spec.dark.surfaceElevatedHex,
            darkPrimaryHex = spec.dark.primaryHex,
            darkOnPrimaryHex = spec.dark.onPrimaryHex,
            darkSecondaryHex = spec.dark.secondaryHex,
            darkAccentHex = spec.dark.accentHex,
            darkForegroundHex = spec.dark.foregroundHex,
            darkMutedForegroundHex = spec.dark.mutedForegroundHex,
            darkBorderHex = spec.dark.borderHex,
            lightBackgroundHex = spec.light.backgroundHex,
            lightSurfaceHex = spec.light.surfaceHex,
            lightSurfaceElevatedHex = spec.light.surfaceElevatedHex,
            lightPrimaryHex = spec.light.primaryHex,
            lightOnPrimaryHex = spec.light.onPrimaryHex,
            lightSecondaryHex = spec.light.secondaryHex,
            lightAccentHex = spec.light.accentHex,
            lightForegroundHex = spec.light.foregroundHex,
            lightMutedForegroundHex = spec.light.mutedForegroundHex,
            lightBorderHex = spec.light.borderHex,
            fontPreset = spec.fontPreset.name,
            cornerStyle = spec.cornerStyle.name,
            bubbleStyle = spec.bubbleStyle.name,
            createdAt = spec.createdAt
        )
    }
}

@Entity(tableName = "stitch_blueprints")
data class StitchBlueprintEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val prompt: String,
    val summary: String,
    val accentHex: String,
    val surfaceHex: String,
    val heroEyebrow: String,
    val heroTitle: String,
    val heroSubtitle: String,
    val metricsJson: String,
    val chipsJson: String,
    val cardsJson: String,
    val primaryCta: String,
    val designSpecMarkdown: String,
    val composeCodeSnippet: String,
    val createdAt: Long = System.currentTimeMillis()
)
