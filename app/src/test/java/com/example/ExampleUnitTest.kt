package com.example

import com.example.ai.HydrogenAiService
import com.example.ai.LocalComputeEngine
import com.example.data.local.ChatMessageEntity
import com.example.ui.theme.StitchAccentPresets
import com.example.ui.theme.hslToHex
import com.example.ui.theme.normalizeHex
import com.example.viewmodel.normalizeChatHistoryPairs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ExampleUnitTest {

    @Test
    fun `normalizeChatHistoryPairs skips errors blanks coalesces roles and drops trailing unpaired user`() {
        val messages = listOf(
            ChatMessageEntity(id = 1, sessionId = 1, role = "model", content = "Orphan greeting"),
            ChatMessageEntity(id = 2, sessionId = 1, role = "user", content = "First question"),
            ChatMessageEntity(id = 3, sessionId = 1, role = "user", content = "  "),
            ChatMessageEntity(id = 4, sessionId = 1, role = "model", content = "Transient failure", isError = true),
            ChatMessageEntity(id = 5, sessionId = 1, role = "user", content = "Clarification"),
            ChatMessageEntity(id = 6, sessionId = 1, role = "model", content = "Verified answer"),
            ChatMessageEntity(id = 7, sessionId = 1, role = "user", content = "Latest pending prompt")
        )

        val normalized = normalizeChatHistoryPairs(messages, maxEntries = 18)

        assertEquals(2, normalized.size)
        assertEquals("user" to "First question\n\nClarification", normalized[0])
        assertEquals("model" to "Verified answer", normalized[1])
    }

    @Test
    fun `normalizeChatHistoryPairs windowing never starts with model turn`() {
        val messages = listOf(
            ChatMessageEntity(id = 1, sessionId = 1, role = "user", content = "u1"),
            ChatMessageEntity(id = 2, sessionId = 1, role = "model", content = "m1"),
            ChatMessageEntity(id = 3, sessionId = 1, role = "user", content = "u2"),
            ChatMessageEntity(id = 4, sessionId = 1, role = "model", content = "m2")
        )

        val oddWindow = normalizeChatHistoryPairs(messages, maxEntries = 3)
        assertEquals(2, oddWindow.size)
        assertEquals("user" to "u2", oddWindow[0])
        assertEquals("model" to "m2", oddWindow[1])
    }

    @Test
    fun `localComputeEngine solves bell state matrix calculus and reference pack`() {
        val bell = LocalComputeEngine.solve("Simulate Bell state")
        assertEquals("Local Quantum Verified", bell.solverLabel)
        assertTrue(bell.markdownResponse.contains("1 ebits"))
        assertTrue(bell.markdownResponse.contains("|00⟩"))
        assertTrue(bell.markdownResponse.contains("|11⟩"))

        val matrix = LocalComputeEngine.solve("Eigenvalues of [[4, 1], [2, 3]]")
        assertEquals("Local Matrix Verified", matrix.solverLabel)
        assertTrue(matrix.markdownResponse.contains("`10`")) // determinant = 12 - 2
        assertTrue(matrix.markdownResponse.contains("`7`"))  // trace = 4 + 3
        assertTrue(matrix.markdownResponse.contains("5, 2"))

        val integral = LocalComputeEngine.solve("integrate x^2 from 0 to 3")
        assertEquals("Local Calculus Verified", integral.solverLabel)
        assertTrue(integral.markdownResponse.contains("9"))

        val expr = LocalComputeEngine.solve("2 + 3 * 4")
        assertEquals("Local Math Verified", expr.solverLabel)
        assertTrue(expr.markdownResponse.contains("`14`"))

        val pqc = LocalComputeEngine.solve("Explain NIST ML-KEM Kyber")
        assertEquals("Local Reference Pack", pqc.solverLabel)
        assertTrue(pqc.markdownResponse.contains("FIPS 203"))
    }

    @Test
    fun `formatUserError produces actionable messages without raw json`() {
        assertTrue(
            HydrogenAiService.formatUserError(IllegalStateException("App Check attestation 403"))
                .contains("Firebase", ignoreCase = true)
        )
        assertTrue(
            HydrogenAiService.formatUserError(IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED"))
                .contains("rate-limited", ignoreCase = true)
        )
        assertTrue(
            HydrogenAiService.formatUserError(IllegalStateException("Response blocked by SAFETY"))
                .contains("safety", ignoreCase = true)
        )
        assertTrue(
            HydrogenAiService.formatUserError(IOException("Unable to resolve host"))
                .contains("internet", ignoreCase = true)
        )
        val sanitized = HydrogenAiService.formatUserError(RuntimeException("Bad request {\"debug\":123}"))
        assertFalse(sanitized.contains("{\"debug\""))
    }

    @Test
    fun `theme hex and hsl helpers normalize and format cleanly`() {
        assertEquals("#2979FF", normalizeHex("2979ff", "#000000"))
        assertEquals("#FF00AA", normalizeHex("#f0a", "#000000"))
        assertEquals("#FF0000", hslToHex(0f, 1f, 0.5f))
        assertEquals(3, StitchAccentPresets.SIGNATURE_TRIO.size)
    }
}
