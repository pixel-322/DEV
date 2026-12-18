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
    fun `localComputeEngine solves calculus algebra logic matrices quantum and conversions precisely`() {
        // Implicit multiplication calculus & functions
        val implicitInt = LocalComputeEngine.solve("integrate 3x^2 + 2x from 0 to 2?")
        assertEquals("Local Calculus Verified", implicitInt.solverLabel)
        assertTrue(implicitInt.markdownResponse.contains("12")) // [x^3 + x^2]_0^2 = 8 + 4 = 12

        val deriv = LocalComputeEngine.solve("derivative of sin(2x) at x = 0?")
        assertEquals("Local Calculus Verified", deriv.solverLabel)
        assertTrue(deriv.markdownResponse.contains("`2`"))

        val logEval = LocalComputeEngine.solve("log2(8) + 3(4 + 1)")
        assertEquals("Local Math Verified", logEval.solverLabel)
        assertTrue(logEval.markdownResponse.contains("`18`"))

        // Linear & quadratic equations and 2x2 systems
        val quad = LocalComputeEngine.solve("solve 2x^2 - 5x + 2 = 0")
        assertEquals("Local Algebra Verified", quad.solverLabel)
        assertTrue(quad.markdownResponse.contains("2"))
        assertTrue(quad.markdownResponse.contains("0.5"))

        val sys = LocalComputeEngine.solve("2x + 3y = 12, x - y = 1")
        assertEquals("Local Algebra Verified", sys.solverLabel)
        assertTrue(sys.markdownResponse.contains("`3`"))
        assertTrue(sys.markdownResponse.contains("`2`"))

        // Propositional truth table & FOL refutation
        val tautology = LocalComputeEngine.solve("(P -> Q) <-> (!P | Q)")
        assertEquals("Unexpected response: ${tautology.markdownResponse}", "Local Logic Verified", tautology.solverLabel)
        assertTrue(tautology.markdownResponse.contains("Tautology"))

        val fol = LocalComputeEngine.solve("Prove ∀x (S(b,x) ↔ ¬S(x,x)) is unsatisfiable in first-order logic.")
        assertEquals("Local Logic Verified", fol.solverLabel)
        assertTrue(fol.markdownResponse.contains("S(b, b)"))

        // Matrix multiplication & 4x4 determinant
        val matMul = LocalComputeEngine.solve("[[1, 2], [3, 4]] * [[5, 6], [7, 8]]")
        assertEquals("Local Matrix Verified", matMul.solverLabel)
        assertTrue(matMul.markdownResponse.contains("19, 22"))
        assertTrue(matMul.markdownResponse.contains("43, 50"))

        val mat4 = LocalComputeEngine.solve("[[2,0,0,0],[0,3,0,0],[0,0,4,0],[0,0,0,5]]")
        assertEquals("Local Matrix Verified", mat4.solverLabel)
        assertTrue(mat4.markdownResponse.contains("`120`"))

        // Parenthesized Quantum gates, GHZ with Qiskit, QFT, Grover
        val customQ = LocalComputeEngine.solve("Simulate circuit H(q0), CNOT(q0, q1)")
        assertEquals("Local Quantum Verified", customQ.solverLabel)
        assertTrue(customQ.markdownResponse.contains("|00⟩"))
        assertTrue(customQ.markdownResponse.contains("1 ebits"))

        val ghzStarter = LocalComputeEngine.solve("Derive the 3-qubit GHZ state (|000⟩+|111⟩)/√2 from |000⟩ with exact gates and Qiskit code.")
        assertEquals("Local Quantum Verified", ghzStarter.solverLabel)
        assertTrue(ghzStarter.markdownResponse.contains("QuantumCircuit(3)"))

        val grover = LocalComputeEngine.solve("Grover search for |11⟩")
        assertEquals("Local Quantum Verified", grover.solverLabel)
        assertTrue(grover.markdownResponse.contains("100%"))

        // Number theory, percentages, stats, base/unit conversions & starters
        assertTrue(LocalComputeEngine.solve("15% of 240").markdownResponse.contains("`36`"))
        assertTrue(LocalComputeEngine.solve("prime factors of 360").markdownResponse.contains("2^3 × 3^2 × 5"))
        assertTrue(LocalComputeEngine.solve("gcd(48, 180)").markdownResponse.contains("`12`"))
        assertTrue(LocalComputeEngine.solve("C(10, 3)").markdownResponse.contains("`120`"))
        assertTrue(LocalComputeEngine.solve("mean of 10, 20, 30, 40").markdownResponse.contains("`25`"))
        assertTrue(LocalComputeEngine.solve("255 to binary").markdownResponse.contains("0b11111111"))
        assertTrue(LocalComputeEngine.solve("100 C to F").markdownResponse.contains("212"))

        // Offline reference pack covers starter prompts
        val kotlinLeak = LocalComputeEngine.solve("Explain common Kotlin Coroutines memory leaks in Android ViewModels and show the exact safe pattern.")
        assertEquals("Local Reference Pack", kotlinLeak.solverLabel)
        assertTrue(kotlinLeak.markdownResponse.contains("viewModelScope"))

        val dayPlan = LocalComputeEngine.solve("Build a crisp, realistic hourly schedule for a focused 8-hour workday with deep-work blocks and breaks.")
        assertEquals("Local Reference Pack", dayPlan.solverLabel)
        assertTrue(dayPlan.markdownResponse.contains("Deep Work Block"))
    }

    @Test
    fun `theme hex and hsl helpers normalize and format cleanly`() {
        assertEquals("#2979FF", normalizeHex("2979ff", "#000000"))
        assertEquals("#FF00AA", normalizeHex("#f0a", "#000000"))
        assertEquals("#FF0000", hslToHex(0f, 1f, 0.5f))
        assertEquals(3, StitchAccentPresets.SIGNATURE_TRIO.size)
    }

    @Test
    fun `localComputeEngine handles unary exponent precedence modulo matrix add sub transpose and general roots`() {
        // Precedence & unary power
        assertTrue(LocalComputeEngine.solve("-2^2").markdownResponse.contains("`-4`"))
        assertTrue(LocalComputeEngine.solve("(-2)^2").markdownResponse.contains("`4`"))
        assertTrue(LocalComputeEngine.solve("2^-2").markdownResponse.contains("`0.25`"))
        assertTrue(LocalComputeEngine.solve("2^3^2").markdownResponse.contains("`512`"))

        // Modulo & additional functions
        assertTrue(LocalComputeEngine.solve("17 % 5").markdownResponse.contains("`2`"))
        assertTrue(LocalComputeEngine.solve("17 mod 5").markdownResponse.contains("`2`"))
        assertTrue(LocalComputeEngine.solve("cbrt(27) + log10(100)").markdownResponse.contains("`5`"))

        // Quadratic & definite integral with leading minus on x^2
        val negQuad = LocalComputeEngine.solve("solve -x^2 + 4 = 0")
        assertEquals("Local Algebra Verified", negQuad.solverLabel)
        assertTrue(negQuad.markdownResponse.contains("`x₁ = 2`") || negQuad.markdownResponse.contains("`x₁ = -2`"))
        assertTrue(negQuad.markdownResponse.contains("`x₂ = -2`") || negQuad.markdownResponse.contains("`x₂ = 2`"))

        val negInt = LocalComputeEngine.solve("integrate -x^2 + 9 from 0 to 3")
        assertEquals("Local Calculus Verified", negInt.solverLabel)
        assertTrue(negInt.markdownResponse.contains("`∫ f(x) dx = 18`"))

        val trigInt = LocalComputeEngine.solve("integrate sin(x) from 0 to pi")
        assertEquals("Local Calculus Verified", trigInt.solverLabel)
        assertTrue(trigInt.markdownResponse.contains("`∫ f(x) dx = 2`"))

        // Matrix addition, subtraction, dimension mismatch & rectangular transpose
        val matAdd = LocalComputeEngine.solve("[[1, 2], [3, 4]] + [[5, 6], [7, 8]]")
        assertEquals("Local Matrix Verified", matAdd.solverLabel)
        assertTrue(matAdd.markdownResponse.contains("6, 8"))
        assertTrue(matAdd.markdownResponse.contains("10, 12"))

        val matSub = LocalComputeEngine.solve("[[5, 6], [7, 8]] - [[1, 2], [3, 4]]")
        assertEquals("Local Matrix Verified", matSub.solverLabel)
        assertTrue(matSub.markdownResponse.contains("4, 4"))

        val matTranspose = LocalComputeEngine.solve("transpose of [[1, 2, 3], [4, 5, 6]]")
        assertEquals("Local Matrix Verified", matTranspose.solverLabel)
        assertTrue(matTranspose.markdownResponse.contains("[ 1, 4 ]"))
        assertTrue(matTranspose.markdownResponse.contains("[ 2, 5 ]"))
        assertTrue(matTranspose.markdownResponse.contains("[ 3, 6 ]"))

        // Higher-degree polynomial & transcendental equations
        val cubic = LocalComputeEngine.solve("solve x^3 - 6x^2 + 11x - 6 = 0")
        assertEquals("Local Algebra Verified", cubic.solverLabel)
        assertTrue(cubic.markdownResponse.contains("1"))
        assertTrue(cubic.markdownResponse.contains("2"))
        assertTrue(cubic.markdownResponse.contains("3"))

        val dottie = LocalComputeEngine.solve("solve cos(x) = x")
        assertEquals("Local Algebra Verified", dottie.solverLabel)
        assertTrue(dottie.markdownResponse.contains("0.739085"))
    }
}
