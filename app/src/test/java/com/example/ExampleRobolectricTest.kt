package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChatExportFormat
import com.example.data.local.ChatExportFormatter
import com.example.data.local.ChatExportOptions
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.ui.theme.BuiltInThemes
import com.example.ui.theme.ThemeTokenCodec
import com.example.ui.theme.autoContrastOnHex
import com.example.ui.theme.deriveSurfaceLadder
import com.example.ui.theme.hexToHsl
import com.example.viewmodel.parseForUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("DEV", appName)
        assertEquals("Mr. R Mahaddev", context.getString(R.string.founder_name))
    }

    @Test
    fun `autoContrastOnHex and surface ladder preserve readable contrast`() {
        assertEquals("#09090B", autoContrastOnHex("#FFFFFF"))
        assertEquals("#FAFAFA", autoContrastOnHex("#0B0D12"))

        val derivedDark = BuiltInThemes.OBSIDIAN_MONO.dark.let(
            deriveSurfaceLadder(baseBgHex = "#0B0D12", isDark = true, contrastBoost = 1.1f)
        )
        val bgL = hexToHsl(derivedDark.backgroundHex).lightness
        val surfL = hexToHsl(derivedDark.surfaceHex).lightness
        val elevL = hexToHsl(derivedDark.surfaceElevatedHex).lightness
        assertTrue(surfL > bgL)
        assertTrue(elevL > surfL)
    }

    @Test
    fun `themeTokenCodec CSS round trip preserves custom colors`() {
        val css = ThemeTokenCodec.toCssVariables(BuiltInThemes.HYDROGEN_NOIR)
        val parsed = ThemeTokenCodec.parseCssVariables(css, "RoundTrip")
        assertNotNull(parsed)
        assertEquals(BuiltInThemes.HYDROGEN_NOIR.dark.primaryHex, parsed!!.dark.primaryHex)
        assertEquals(BuiltInThemes.HYDROGEN_NOIR.light.primaryHex, parsed.light.primaryHex)
    }

    @Test
    fun `chatExportFormatter formats markdown json and plain text accurately`() {
        val session = ChatSessionEntity(
            id = 42L,
            title = "Quantum Bell Circuit",
            thinkingDepth = "HIGH",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_100_000L
        )
        val messages = listOf(
            ChatMessageEntity(
                id = 1L,
                sessionId = 42L,
                role = "user",
                content = "Derive Bell state",
                attachmentName = "circuit.png",
                timestamp = 1_700_000_050_000L
            ),
            ChatMessageEntity(
                id = 2L,
                sessionId = 42L,
                role = "model",
                content = "|Φ+⟩ = (|00⟩ + |11⟩)/√2",
                timestamp = 1_700_000_100_000L
            )
        )

        val md = ChatExportFormatter.exportSingleSession(session, messages, ChatExportFormat.MARKDOWN)
        assertEquals("quantum_bell_circuit.md", md.fileName)
        assertTrue(md.content.contains("# Quantum Bell Circuit"))
        assertTrue(md.content.contains("Attachment: `circuit.png`"))
        assertTrue(md.content.contains("Derive Bell state"))

        val json = ChatExportFormatter.exportSingleSession(
            session,
            messages,
            ChatExportOptions(format = ChatExportFormat.JSON, includeMetadataHeader = false)
        )
        assertEquals("quantum_bell_circuit.json", json.fileName)
        assertTrue(json.content.contains("\"role\": \"user\""))
        assertTrue(json.content.contains("Derive Bell state"))

        val txt = ChatExportFormatter.exportSingleSession(session, messages, ChatExportFormat.PLAIN_TEXT)
        assertEquals("quantum_bell_circuit.txt", txt.fileName)
        assertTrue(txt.content.contains("DEV AI — Quantum Bell Circuit"))
    }

    @Test
    fun `stitch parseForUi preserves valid entries when one array item is malformed`() {
        val entity = com.example.data.local.StitchBlueprintEntity(
            title = "Studio",
            prompt = "Build telemetry UI",
            summary = "Telemetry dashboard",
            accentHex = "#2979FF",
            surfaceHex = "#101014",
            heroEyebrow = "LIVE",
            heroTitle = "Monitor",
            heroSubtitle = "Status",
            metricsJson = """["bad_primitive",{"label":"Latency","value":"12ms","delta":"-2ms"}]""",
            chipsJson = """["All", "", "Active"]""",
            cardsJson = """[null, {"title":"Node 1","subtitle":"Healthy","badge":"OK","category":"Active"}]""",
            primaryCta = "Refresh",
            designSpecMarkdown = "# Spec",
            composeCodeSnippet = "@Composable fun Demo() {}"
        )
        val parsed = entity.parseForUi()
        assertEquals(1, parsed.metrics.size)
        assertEquals("Latency", parsed.metrics[0].label)
        assertEquals(listOf("All", "Active"), parsed.chips)
        assertEquals(1, parsed.cards.size)
        assertEquals("Node 1", parsed.cards[0].title)
    }
}
