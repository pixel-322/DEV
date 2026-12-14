package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class ThemeFontPreset(val label: String, val cssFamily: String) {
    SPACE_GROTESK("Space Grotesk", "'Space Grotesk', 'Plus Jakarta Sans', sans-serif"),
    PLUS_JAKARTA("Plus Jakarta Sans", "'Plus Jakarta Sans', system-ui, sans-serif"),
    INSTRUMENT_SERIF("Instrument Serif", "'Instrument Serif', Georgia, serif"),
    JETBRAINS_MONO("JetBrains Mono", "'JetBrains Mono', monospace")
}

enum class ThemeCornerStyle(
    val label: String,
    val cardRadius: Dp,
    val bubbleRadius: Dp,
    val inputRadius: Dp,
    val cssRadius: String
) {
    SHARP("Sharp", 8.dp, 10.dp, 10.dp, "0.5rem"),
    BALANCED("Balanced", 18.dp, 20.dp, 22.dp, "1.125rem"),
    PILL("Fluid Pill", 26.dp, 24.dp, 28.dp, "1.625rem")
}

enum class ChatBubbleStyle(val label: String) {
    GLASS("Glass Outline"),
    SOLID("Solid Fill"),
    MINIMAL("Editorial")
}

enum class UiDensity(
    val label: String,
    val contentPadding: Dp,
    val itemSpacing: Dp,
    val bubblePadding: Dp
) {
    COMPACT("Compact", 12.dp, 10.dp, 11.dp),
    COMFORTABLE("Balanced", 16.dp, 14.dp, 14.dp),
    SPACIOUS("Spacious", 20.dp, 18.dp, 17.dp)
}

enum class FontScalePreset(val label: String, val multiplier: Float) {
    COMPACT("90%", 0.90f),
    STANDARD("100%", 1.00f),
    LARGE("112%", 1.12f),
    XL("122%", 1.22f)
}

data class ThemePaletteTokens(
    val backgroundHex: String,
    val surfaceHex: String,
    val surfaceElevatedHex: String,
    val primaryHex: String,
    val onPrimaryHex: String,
    val secondaryHex: String,
    val accentHex: String,
    val foregroundHex: String,
    val mutedForegroundHex: String,
    val borderHex: String
)

data class DevThemeSpec(
    val id: String,
    val name: String,
    val tagline: String,
    val isBuiltIn: Boolean,
    val dark: ThemePaletteTokens,
    val light: ThemePaletteTokens,
    val fontPreset: ThemeFontPreset = ThemeFontPreset.SPACE_GROTESK,
    val cornerStyle: ThemeCornerStyle = ThemeCornerStyle.BALANCED,
    val bubbleStyle: ChatBubbleStyle = ChatBubbleStyle.GLASS,
    val createdAt: Long = System.currentTimeMillis()
)

fun parseHexColor(hex: String, fallback: Color): Color {
    val cleaned = hex.trim().removePrefix("#")
    return try {
        when (cleaned.length) {
            6 -> Color(android.graphics.Color.parseColor("#$cleaned"))
            8 -> Color(android.graphics.Color.parseColor("#$cleaned"))
            3 -> {
                val expanded = cleaned.map { "$it$it" }.joinToString("")
                Color(android.graphics.Color.parseColor("#$expanded"))
            }
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

fun normalizeHex(hex: String, fallback: String): String {
    val cleaned = hex.trim().removePrefix("#").uppercase()
    val valid = cleaned.filter { it in '0'..'9' || it in 'A'..'F' }
    return when (valid.length) {
        6 -> "#$valid"
        3 -> "#" + valid.map { "$it$it" }.joinToString("")
        else -> fallback
    }
}

object BuiltInThemes {
    val OBSIDIAN_MONO = DevThemeSpec(
        id = "obsidian_mono",
        name = "Obsidian Mono",
        tagline = "Pitch black canvas with titanium & slate grey",
        isBuiltIn = true,
        dark = ThemePaletteTokens(
            backgroundHex = "#050507",
            surfaceHex = "#101014",
            surfaceElevatedHex = "#19191F",
            primaryHex = "#E4E4E7",
            onPrimaryHex = "#09090B",
            secondaryHex = "#A1A1AA",
            accentHex = "#D4D4D8",
            foregroundHex = "#F4F4F5",
            mutedForegroundHex = "#8E8E98",
            borderHex = "#27272E"
        ),
        light = ThemePaletteTokens(
            backgroundHex = "#F4F4F5",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#E4E4E7",
            primaryHex = "#18181B",
            onPrimaryHex = "#FAFAFA",
            secondaryHex = "#52525B",
            accentHex = "#3F3F46",
            foregroundHex = "#09090B",
            mutedForegroundHex = "#52525B",
            borderHex = "#D4D4D8"
        ),
        fontPreset = ThemeFontPreset.SPACE_GROTESK,
        cornerStyle = ThemeCornerStyle.BALANCED,
        bubbleStyle = ChatBubbleStyle.GLASS
    )

    val GRAPHITE_MATTE = DevThemeSpec(
        id = "graphite_matte",
        name = "Graphite Matte",
        tagline = "Soft charcoal grey with brushed steel contrast",
        isBuiltIn = true,
        dark = ThemePaletteTokens(
            backgroundHex = "#0E0F11",
            surfaceHex = "#17181C",
            surfaceElevatedHex = "#22242A",
            primaryHex = "#D1D5DB",
            onPrimaryHex = "#111214",
            secondaryHex = "#9CA3AF",
            accentHex = "#F3F4F6",
            foregroundHex = "#F3F4F6",
            mutedForegroundHex = "#9CA3AF",
            borderHex = "#2E3138"
        ),
        light = ThemePaletteTokens(
            backgroundHex = "#EFEFF1",
            surfaceHex = "#FAFAFB",
            surfaceElevatedHex = "#E2E3E7",
            primaryHex = "#27272A",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#52525B",
            accentHex = "#3F3F46",
            foregroundHex = "#111214",
            mutedForegroundHex = "#5A5C63",
            borderHex = "#CFCFD6"
        ),
        fontPreset = ThemeFontPreset.PLUS_JAKARTA,
        cornerStyle = ThemeCornerStyle.PILL,
        bubbleStyle = ChatBubbleStyle.SOLID
    )

    val HYDROGEN_NOIR = DevThemeSpec(
        id = "hydrogen_noir",
        name = "Hydrogen Noir",
        tagline = "Obsidian void with electric cyan glow",
        isBuiltIn = true,
        dark = ThemePaletteTokens(
            backgroundHex = "#070A0F",
            surfaceHex = "#0F141D",
            surfaceElevatedHex = "#161E2B",
            primaryHex = "#22D3EE",
            onPrimaryHex = "#04131A",
            secondaryHex = "#38BDF8",
            accentHex = "#F59E0B",
            foregroundHex = "#F1F5F9",
            mutedForegroundHex = "#94A3B8",
            borderHex = "#1E293B"
        ),
        light = ThemePaletteTokens(
            backgroundHex = "#F5F8FB",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#E8F1F6",
            primaryHex = "#0891B2",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#0284C7",
            accentHex = "#D97706",
            foregroundHex = "#0F172A",
            mutedForegroundHex = "#475569",
            borderHex = "#CBD5E1"
        ),
        fontPreset = ThemeFontPreset.SPACE_GROTESK,
        cornerStyle = ThemeCornerStyle.BALANCED,
        bubbleStyle = ChatBubbleStyle.GLASS
    )

    val STITCH_ATELIER = DevThemeSpec(
        id = "stitch_atelier",
        name = "Stitch Atelier",
        tagline = "Warm alabaster editorial with cobalt & terracotta",
        isBuiltIn = true,
        dark = ThemePaletteTokens(
            backgroundHex = "#141210",
            surfaceHex = "#1E1B18",
            surfaceElevatedHex = "#292420",
            primaryHex = "#60A5FA",
            onPrimaryHex = "#0A192F",
            secondaryHex = "#E07A5F",
            accentHex = "#F2CC8F",
            foregroundHex = "#F5F0E6",
            mutedForegroundHex = "#B3A89A",
            borderHex = "#38312B"
        ),
        light = ThemePaletteTokens(
            backgroundHex = "#F8F4EC",
            surfaceHex = "#FFFDF9",
            surfaceElevatedHex = "#EFE8DC",
            primaryHex = "#1D4ED8",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#C85A3F",
            accentHex = "#B45309",
            foregroundHex = "#1C1917",
            mutedForegroundHex = "#57534E",
            borderHex = "#DDD4C5"
        ),
        fontPreset = ThemeFontPreset.INSTRUMENT_SERIF,
        cornerStyle = ThemeCornerStyle.BALANCED,
        bubbleStyle = ChatBubbleStyle.MINIMAL
    )

    val SOLARIS_ACID = DevThemeSpec(
        id = "solaris_acid",
        name = "Solaris Acid",
        tagline = "Carbon terminal with acid lime & amber signal",
        isBuiltIn = true,
        dark = ThemePaletteTokens(
            backgroundHex = "#0A0C09",
            surfaceHex = "#121611",
            surfaceElevatedHex = "#1B2119",
            primaryHex = "#BEF264",
            onPrimaryHex = "#121D05",
            secondaryHex = "#4ADE80",
            accentHex = "#FBBF24",
            foregroundHex = "#F4F7F0",
            mutedForegroundHex = "#9CA894",
            borderHex = "#273024"
        ),
        light = ThemePaletteTokens(
            backgroundHex = "#F6F9F2",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#E9F1DF",
            primaryHex = "#4D7C0F",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#15803D",
            accentHex = "#B45309",
            foregroundHex = "#141A10",
            mutedForegroundHex = "#4D5747",
            borderHex = "#D2DEC6"
        ),
        fontPreset = ThemeFontPreset.JETBRAINS_MONO,
        cornerStyle = ThemeCornerStyle.SHARP,
        bubbleStyle = ChatBubbleStyle.GLASS
    )

    val MONOLITH_BRUTAL = DevThemeSpec(
        id = "monolith_brutal",
        name = "Monolith Brutal",
        tagline = "High-contrast Swiss paper with vermilion punch",
        isBuiltIn = true,
        dark = ThemePaletteTokens(
            backgroundHex = "#080808",
            surfaceHex = "#121212",
            surfaceElevatedHex = "#1D1D1D",
            primaryHex = "#FF4D2E",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#F5F5F5",
            accentHex = "#FACC15",
            foregroundHex = "#FAFAFA",
            mutedForegroundHex = "#A3A3A3",
            borderHex = "#2E2E2E"
        ),
        light = ThemePaletteTokens(
            backgroundHex = "#F4F4F0",
            surfaceHex = "#FFFFFF",
            surfaceElevatedHex = "#E8E8E2",
            primaryHex = "#E03116",
            onPrimaryHex = "#FFFFFF",
            secondaryHex = "#171717",
            accentHex = "#CA8A04",
            foregroundHex = "#0D0D0D",
            mutedForegroundHex = "#525252",
            borderHex = "#C8C8C0"
        ),
        fontPreset = ThemeFontPreset.SPACE_GROTESK,
        cornerStyle = ThemeCornerStyle.SHARP,
        bubbleStyle = ChatBubbleStyle.MINIMAL
    )

    val ALL = listOf(
        OBSIDIAN_MONO,
        GRAPHITE_MATTE,
        HYDROGEN_NOIR,
        STITCH_ATELIER,
        SOLARIS_ACID,
        MONOLITH_BRUTAL
    )
}

object ThemeTokenCodec {
    fun toCssVariables(spec: DevThemeSpec): String = buildString {
        appendLine("/* DEV Theme: ${spec.name} — ${spec.tagline} */")
        appendLine(":root {")
        appendLine("  --background: ${spec.light.backgroundHex};")
        appendLine("  --surface: ${spec.light.surfaceHex};")
        appendLine("  --surface-elevated: ${spec.light.surfaceElevatedHex};")
        appendLine("  --primary: ${spec.light.primaryHex};")
        appendLine("  --on-primary: ${spec.light.onPrimaryHex};")
        appendLine("  --secondary: ${spec.light.secondaryHex};")
        appendLine("  --accent: ${spec.light.accentHex};")
        appendLine("  --foreground: ${spec.light.foregroundHex};")
        appendLine("  --muted-foreground: ${spec.light.mutedForegroundHex};")
        appendLine("  --border: ${spec.light.borderHex};")
        appendLine("  --radius: ${spec.cornerStyle.cssRadius};")
        appendLine("  --font-sans: ${spec.fontPreset.cssFamily};")
        appendLine("}")
        appendLine()
        appendLine(".dark {")
        appendLine("  --background: ${spec.dark.backgroundHex};")
        appendLine("  --surface: ${spec.dark.surfaceHex};")
        appendLine("  --surface-elevated: ${spec.dark.surfaceElevatedHex};")
        appendLine("  --primary: ${spec.dark.primaryHex};")
        appendLine("  --on-primary: ${spec.dark.onPrimaryHex};")
        appendLine("  --secondary: ${spec.dark.secondaryHex};")
        appendLine("  --accent: ${spec.dark.accentHex};")
        appendLine("  --foreground: ${spec.dark.foregroundHex};")
        appendLine("  --muted-foreground: ${spec.dark.mutedForegroundHex};")
        appendLine("  --border: ${spec.dark.borderHex};")
        appendLine("}")
    }

    fun toTailwindConfig(spec: DevThemeSpec): String = buildString {
        appendLine("/* Tailwind CSS v4 @theme block — ${spec.name} */")
        appendLine("@theme {")
        appendLine("  --color-background: var(--background);")
        appendLine("  --color-surface: var(--surface);")
        appendLine("  --color-surface-elevated: var(--surface-elevated);")
        appendLine("  --color-primary: var(--primary);")
        appendLine("  --color-on-primary: var(--on-primary);")
        appendLine("  --color-secondary: var(--secondary);")
        appendLine("  --color-accent: var(--accent);")
        appendLine("  --color-foreground: var(--foreground);")
        appendLine("  --color-muted: var(--muted-foreground);")
        appendLine("  --color-border: var(--border);")
        appendLine("  --radius-card: ${spec.cornerStyle.cssRadius};")
        appendLine("  --font-display: ${spec.fontPreset.cssFamily};")
        appendLine("}")
        appendLine()
        appendLine("/* Default Dark Tokens */")
        appendLine("/* primary=${spec.dark.primaryHex} bg=${spec.dark.backgroundHex} surface=${spec.dark.surfaceHex} */")
    }

    fun toComposeTokens(spec: DevThemeSpec): String = buildString {
        val safeName = spec.name.filter { it.isLetterOrDigit() }.ifBlank { "Custom" }
        appendLine("// Jetpack Compose Material 3 Tokens — ${spec.name}")
        appendLine("val ${safeName}DarkScheme = darkColorScheme(")
        appendLine("    primary = Color(0xFF${spec.dark.primaryHex.removePrefix("#")}),")
        appendLine("    onPrimary = Color(0xFF${spec.dark.onPrimaryHex.removePrefix("#")}),")
        appendLine("    secondary = Color(0xFF${spec.dark.secondaryHex.removePrefix("#")}),")
        appendLine("    tertiary = Color(0xFF${spec.dark.accentHex.removePrefix("#")}),")
        appendLine("    background = Color(0xFF${spec.dark.backgroundHex.removePrefix("#")}),")
        appendLine("    surface = Color(0xFF${spec.dark.surfaceHex.removePrefix("#")}),")
        appendLine("    surfaceVariant = Color(0xFF${spec.dark.surfaceElevatedHex.removePrefix("#")}),")
        appendLine("    onBackground = Color(0xFF${spec.dark.foregroundHex.removePrefix("#")}),")
        appendLine("    outline = Color(0xFF${spec.dark.borderHex.removePrefix("#")})")
        appendLine(")")
    }

    /**
     * Parses CSS custom properties (e.g. `--primary: #22D3EE;`) into a live DevThemeSpec.
     */
    fun parseCssVariables(cssInput: String, name: String, base: DevThemeSpec = BuiltInThemes.HYDROGEN_NOIR): DevThemeSpec? {
        val regex = Regex("--([a-zA-Z0-9_-]+)\\s*:\\s*(#[0-9a-fA-F]{3,8})")
        val darkBlockIndex = cssInput.indexOf(".dark", ignoreCase = true)
        val firstSection = if (darkBlockIndex > 0) cssInput.substring(0, darkBlockIndex) else cssInput
        val secondSection = if (darkBlockIndex > 0) cssInput.substring(darkBlockIndex) else ""

        val firstMap = regex.findAll(firstSection).associate { it.groupValues[1].lowercase() to it.groupValues[2].uppercase() }
        val secondMap = regex.findAll(secondSection).associate { it.groupValues[1].lowercase() to it.groupValues[2].uppercase() }

        if (firstMap.isEmpty() && secondMap.isEmpty()) return null

        fun applyMap(defaults: ThemePaletteTokens, map: Map<String, String>): ThemePaletteTokens =
            defaults.copy(
                backgroundHex = normalizeHex(map["background"] ?: map["bg"] ?: defaults.backgroundHex, defaults.backgroundHex),
                surfaceHex = normalizeHex(map["surface"] ?: map["card"] ?: defaults.surfaceHex, defaults.surfaceHex),
                surfaceElevatedHex = normalizeHex(map["surface-elevated"] ?: map["muted"] ?: defaults.surfaceElevatedHex, defaults.surfaceElevatedHex),
                primaryHex = normalizeHex(map["primary"] ?: defaults.primaryHex, defaults.primaryHex),
                onPrimaryHex = normalizeHex(map["on-primary"] ?: map["primary-foreground"] ?: defaults.onPrimaryHex, defaults.onPrimaryHex),
                secondaryHex = normalizeHex(map["secondary"] ?: defaults.secondaryHex, defaults.secondaryHex),
                accentHex = normalizeHex(map["accent"] ?: defaults.accentHex, defaults.accentHex),
                foregroundHex = normalizeHex(map["foreground"] ?: map["text"] ?: defaults.foregroundHex, defaults.foregroundHex),
                mutedForegroundHex = normalizeHex(map["muted-foreground"] ?: defaults.mutedForegroundHex, defaults.mutedForegroundHex),
                borderHex = normalizeHex(map["border"] ?: defaults.borderHex, defaults.borderHex)
            )

        val hasDualBlocks = secondMap.isNotEmpty()
        val darkTokens = if (hasDualBlocks) applyMap(base.dark, secondMap) else applyMap(base.dark, firstMap)
        val lightTokens = if (hasDualBlocks) applyMap(base.light, firstMap) else base.light.copy(
            primaryHex = darkTokens.primaryHex,
            secondaryHex = darkTokens.secondaryHex,
            accentHex = darkTokens.accentHex
        )

        return DevThemeSpec(
            id = "custom_css_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "Imported CSS Theme" },
            tagline = "Imported from CSS / Tailwind variables",
            isBuiltIn = false,
            dark = darkTokens,
            light = lightTokens,
            fontPreset = base.fontPreset,
            cornerStyle = base.cornerStyle,
            bubbleStyle = base.bubbleStyle
        )
    }
}
