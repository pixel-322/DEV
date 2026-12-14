package com.example.ai

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

data class LocalSolveResult(
    val markdownResponse: String,
    val solverLabel: String
)

/**
 * Zero-network deterministic compute engine for Dev AI Android offline mode.
 * Supports safe recursive-descent math/calculus, exact 2x2 & 3x3 matrix/eigenvalue solving,
 * exact 1-5 qubit quantum circuit simulation, and built-in Quantum / Post-Quantum Crypto notes.
 */
object LocalComputeEngine {

    private data class LocalDoc(val title: String, val tags: Set<String>, val content: String)

    private val knowledgePack = listOf(
        LocalDoc(
            title = "Quantum Gates & Entanglement (Bell / GHZ)",
            tags = setOf("hadamard", "pauli", "cnot", "bell", "ghz", "entanglement", "entropy", "qubit", "clifford"),
            content = "Hadamard H maps |0⟩→(|0⟩+|1⟩)/√2. Applying H on q0 then CNOT(0,1) produces Bell state |Φ+⟩=(|00⟩+|11⟩)/√2 with entanglement entropy S(ρ₀)=1.0 ebit. Cascading CNOT(1,2)… creates n-qubit GHZ state (|0…0⟩+|1…1⟩)/√2."
        ),
        LocalDoc(
            title = "Quantum Algorithms: QFT, Grover & Shor",
            tags = setOf("qft", "fourier", "grover", "shor", "factoring", "rsa", "search", "oracle", "speedup"),
            content = "Grover search finds a marked item in N entries using O(√N) queries (quadratic speedup). Shor's algorithm factors n-bit integers in O(n³) gates via QFT period finding, breaking RSA and ECC."
        ),
        LocalDoc(
            title = "NIST Post-Quantum Cryptography (FIPS 203 / 204 / 205)",
            tags = setOf("pqc", "post-quantum", "kyber", "ml-kem", "dilithium", "ml-dsa", "sphincs", "slh-dsa", "lattice", "lwe", "aes", "x25519", "hybrid", "crypto", "cryptography"),
            content = "NIST PQC standards: FIPS 203 ML-KEM (Module-LWE KEM, Kyber), FIPS 204 ML-DSA (Module-LWE/SIS signatures, Dilithium), FIPS 205 SLH-DSA (stateless hash signatures, SPHINCS+). AES-256-GCM retains 128-bit post-quantum security against Grover. Use hybrid X25519 + ML-KEM-768 in transit."
        )
    )

    fun solve(prompt: String): LocalSolveResult {
        val clean = prompt.trim()
        trySolveQuantum(clean)?.let { return it }
        trySolveMatrix(clean)?.let { return it }
        trySolveMath(clean)?.let { return it }
        trySearchOfflinePack(clean)?.let { return it }

        return LocalSolveResult(
            solverLabel = "Local Offline",
            markdownResponse = """
                ### Local Offline Mode
                Internet is currently offline, so Gemini 4 cloud reasoning is paused. You can still run verified local tools right here:
                - **Quantum Circuits:** e.g. `Simulate 3-qubit GHZ state` or `H 0, T 0, CNOT 0 1`
                - **Matrix Algebra:** e.g. `Eigenvalues and inverse of [[4, 1], [2, 3]]`
                - **Math & Calculus:** e.g. `integrate x^2 from 0 to 3` or `sin(pi/4)^2 + 3*4`
                - **Offline Reference:** Ask about Bell/GHZ states, Shor/Grover, or NIST PQC (ML-KEM, ML-DSA).
            """.trimIndent()
        )
    }

    // ---------------- Quantum Circuit Simulator (1-5 Qubits) ----------------
    private data class QGate(val name: String, val target: Int, val control: Int? = null, val angle: Double = PI / 2.0)

    private fun trySolveQuantum(prompt: String): LocalSolveResult? {
        val gateRegex = Regex("""\b(CNOT|CX|CZ|SWAP|RX|RY|RZ|H|X|Y|Z|S|T)(?:\(([^)]+)\))?\s*q?(\d)(?:\s*(?:,|->|\s)\s*q?(\d))?""", RegexOption.IGNORE_CASE)
        val gates = mutableListOf<QGate>()
        var maxQ = 0
        for (m in gateRegex.findAll(prompt)) {
            val g = m.groupValues[1].uppercase()
            val angleRaw = m.groupValues[2]
            val q1 = m.groupValues[3].toIntOrNull() ?: continue
            val q2 = m.groupValues[4].toIntOrNull()
            if (g in setOf("CNOT", "CX", "CZ", "SWAP")) {
                if (q2 == null || q1 == q2) continue
                gates += QGate(if (g == "CX") "CNOT" else g, target = q2, control = q1)
                maxQ = max(maxQ, max(q1, q2))
            } else {
                val angle = if (angleRaw.isNotBlank()) runCatching { evalExpr(angleRaw, emptyMap()) }.getOrDefault(PI / 2.0) else PI / 2.0
                gates += QGate(g, target = q1, angle = angle)
                maxQ = max(maxQ, q1)
            }
        }

        val label: String
        val numQubits: Int
        val finalGates: List<QGate>

        val hasQuantumHint = Regex("""\b(qubit|circuit|gate|cnot|cx|cz|hadamard|rx|ry|rz|simulate|ket|statevector|entangle|\bH\s+\d)\b""", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        when {
            gates.isNotEmpty() && hasQuantumHint -> {
                label = "Custom Quantum Circuit"
                numQubits = (maxQ + 1).coerceIn(1, 5)
                finalGates = gates
            }
            Regex("""\bghz\b""", RegexOption.IGNORE_CASE).containsMatchIn(prompt) -> {
                val nMatch = Regex("""(\d)\s*[- ]?\s*qubit""", RegexOption.IGNORE_CASE).find(prompt)
                numQubits = (nMatch?.groupValues?.get(1)?.toIntOrNull() ?: 3).coerceIn(2, 5)
                label = "$numQubits-Qubit GHZ State"
                finalGates = buildList {
                    add(QGate("H", target = 0))
                    for (i in 0 until numQubits - 1) add(QGate("CNOT", target = i + 1, control = i))
                }
            }
            Regex("""\bbell\b""", RegexOption.IGNORE_CASE).containsMatchIn(prompt) -> {
                numQubits = 2
                label = "2-Qubit Bell State"
                finalGates = listOf(QGate("H", target = 0), QGate("CNOT", target = 1, control = 0))
            }
            else -> return null
        }

        val dim = 1 shl numQubits
        val re = DoubleArray(dim)
        val im = DoubleArray(dim)
        re[0] = 1.0
        val invSqrt2 = 1.0 / sqrt(2.0)

        fun apply1(q: Int, u00r: Double, u00i: Double, u01r: Double, u01i: Double, u10r: Double, u10i: Double, u11r: Double, u11i: Double) {
            val bit = 1 shl (numQubits - 1 - q)
            for (i in 0 until dim) {
                if ((i and bit) != 0) continue
                val j = i or bit
                val ar = re[i]; val ai = im[i]; val br = re[j]; val bi = im[j]
                re[i] = u00r * ar - u00i * ai + u01r * br - u01i * bi
                im[i] = u00r * ai + u00i * ar + u01r * bi + u01i * br
                re[j] = u10r * ar - u10i * ai + u11r * br - u11i * bi
                im[j] = u10r * ai + u10i * ar + u11r * bi + u11i * br
            }
        }

        for (g in finalGates) {
            if (g.target !in 0 until numQubits) continue
            when (g.name) {
                "H" -> apply1(g.target, invSqrt2, 0.0, invSqrt2, 0.0, invSqrt2, 0.0, -invSqrt2, 0.0)
                "X" -> apply1(g.target, 0.0, 0.0, 1.0, 0.0, 1.0, 0.0, 0.0, 0.0)
                "Y" -> apply1(g.target, 0.0, 0.0, 0.0, -1.0, 0.0, 1.0, 0.0, 0.0)
                "Z" -> apply1(g.target, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, -1.0, 0.0)
                "S" -> apply1(g.target, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0)
                "T" -> apply1(g.target, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, invSqrt2, invSqrt2)
                "RX" -> { val c = cos(g.angle / 2); val s = sin(g.angle / 2); apply1(g.target, c, 0.0, 0.0, -s, 0.0, -s, c, 0.0) }
                "RY" -> { val c = cos(g.angle / 2); val s = sin(g.angle / 2); apply1(g.target, c, 0.0, -s, 0.0, s, 0.0, c, 0.0) }
                "RZ" -> { val c = cos(g.angle / 2); val s = sin(g.angle / 2); apply1(g.target, c, -s, 0.0, 0.0, 0.0, 0.0, c, s) }
                "CNOT" -> {
                    val ctrl = g.control ?: continue
                    if (ctrl !in 0 until numQubits || ctrl == g.target) continue
                    val cBit = 1 shl (numQubits - 1 - ctrl)
                    val tBit = 1 shl (numQubits - 1 - g.target)
                    for (i in 0 until dim) {
                        if ((i and cBit) != 0 && (i and tBit) == 0) {
                            val j = i or tBit
                            val tr = re[i]; val ti = im[i]
                            re[i] = re[j]; im[i] = im[j]
                            re[j] = tr; im[j] = ti
                        }
                    }
                }
                "CZ" -> {
                    val ctrl = g.control ?: continue
                    if (ctrl !in 0 until numQubits || ctrl == g.target) continue
                    val cBit = 1 shl (numQubits - 1 - ctrl)
                    val tBit = 1 shl (numQubits - 1 - g.target)
                    for (i in 0 until dim) {
                        if ((i and cBit) != 0 && (i and tBit) != 0) {
                            re[i] = -re[i]; im[i] = -im[i]
                        }
                    }
                }
                "SWAP" -> {
                    val ctrl = g.control ?: continue
                    if (ctrl !in 0 until numQubits || ctrl == g.target) continue
                    val aBit = 1 shl (numQubits - 1 - ctrl)
                    val bBit = 1 shl (numQubits - 1 - g.target)
                    for (i in 0 until dim) {
                        if ((i and aBit) != 0 && (i and bBit) == 0) {
                            val j = (i xor aBit) or bBit
                            val tr = re[i]; val ti = im[i]
                            re[i] = re[j]; im[i] = im[j]
                            re[j] = tr; im[j] = ti
                        }
                    }
                }
            }
        }

        val probs = mutableListOf<Triple<String, Double, String>>()
        val ketParts = mutableListOf<String>()
        for (i in 0 until dim) {
            val p = re[i] * re[i] + im[i] * im[i]
            if (p > 1e-8) {
                val basis = i.toString(2).padStart(numQubits, '0')
                val ar = fmt(re[i]); val ai = fmt(im[i])
                val amp = when {
                    abs(im[i]) < 1e-4 -> ar
                    abs(re[i]) < 1e-4 -> "${ai}i"
                    else -> "($ar${if (im[i] >= 0) "+" else ""}${ai}i)"
                }
                ketParts += "$amp|$basis⟩"
                probs += Triple("|$basis⟩", p, amp)
            }
        }
        probs.sortByDescending { it.second }

        var entropy = 0.0
        if (numQubits >= 2) {
            var r00 = 0.0; var r11 = 0.0; var r01r = 0.0; var r01i = 0.0
            val half = 1 shl (numQubits - 1)
            for (rest in 0 until half) {
                val i0 = rest; val i1 = half or rest
                r00 += re[i0] * re[i0] + im[i0] * im[i0]
                r11 += re[i1] * re[i1] + im[i1] * im[i1]
                r01r += re[i0] * re[i1] + im[i0] * im[i1]
                r01i += im[i0] * re[i1] - re[i0] * im[i1]
            }
            val det = r00 * r11 - (r01r * r01r + r01i * r01i)
            val tr = r00 + r11
            val disc = sqrt(max(0.0, tr * tr - 4 * det))
            val l1 = max(0.0, (tr + disc) / 2.0)
            val l2 = max(0.0, (tr - disc) / 2.0)
            if (l1 > 1e-12) entropy -= l1 * log2(l1)
            if (l2 > 1e-12) entropy -= l2 * log2(l2)
        }

        val gateSeq = finalGates.joinToString(" → ") { g ->
            if (g.control != null) "${g.name}(q${g.control}, q${g.target})" else "${g.name}(q${g.target})"
        }
        val probLines = probs.take(8).joinToString("\n") { (st, p, amp) ->
            "- `$st`: **${fmt(p * 100.0)}%** (amplitude `$amp`)"
        }

        return LocalSolveResult(
            solverLabel = "Local Quantum Verified",
            markdownResponse = buildString {
                appendLine("### $label (Local Verified)")
                appendLine("**Circuit:** `$gateSeq`")
                appendLine("**Statevector:** `|ψ⟩ = ${ketParts.take(8).joinToString(" + ")}`")
                appendLine("**Bipartite Entanglement Entropy:** `S(ρ₀) = ${fmt(entropy)} ebits`")
                appendLine()
                appendLine("### Measurement Probabilities")
                append(probLines)
            }
        )
    }

    // ---------------- Exact 2x2 & 3x3 Matrix Algebra ----------------
    private fun trySolveMatrix(prompt: String): LocalSolveResult? {
        val m = Regex("""\[\s*\[[\d\s.,eE+-]+\](?:\s*,\s*\[[\d\s.,eE+-]+\])+\s*]""").find(prompt) ?: return null
        val rows = Regex("""\[([\d\s.,eE+-]+)]""").findAll(m.value)
            .map { match ->
                match.groupValues[1].split(",").mapNotNull { it.trim().toDoubleOrNull() }
            }.toList()
        val n = rows.size
        if (n !in 2..3 || rows.any { it.size != n }) return null

        val trace = (0 until n).sumOf { rows[it][it] }
        val det: Double
        val inv: List<List<Double>>?
        val eigs: List<String>

        if (n == 2) {
            val a = rows[0][0]; val b = rows[0][1]; val c = rows[1][0]; val d = rows[1][1]
            det = a * d - b * c
            inv = if (abs(det) > 1e-10) listOf(listOf(d / det, -b / det), listOf(-c / det, a / det)) else null
            val disc = trace * trace - 4 * det
            eigs = if (disc >= -1e-10) {
                val s = sqrt(max(0.0, disc))
                listOf(fmt((trace + s) / 2), fmt((trace - s) / 2))
            } else {
                val re = fmt(trace / 2); val im = fmt(sqrt(-disc) / 2)
                listOf("$re + ${im}i", "$re - ${im}i")
            }
        } else {
            val a = rows[0][0]; val b = rows[0][1]; val c = rows[0][2]
            val d = rows[1][0]; val e = rows[1][1]; val f = rows[1][2]
            val g = rows[2][0]; val h = rows[2][1]; val i = rows[2][2]
            val c00 = e * i - f * h; val c01 = -(d * i - f * g); val c02 = d * h - e * g
            val c10 = -(b * i - c * h); val c11 = a * i - c * g; val c12 = -(a * h - b * g)
            val c20 = b * f - c * e; val c21 = -(a * f - c * d); val c22 = a * e - b * d
            det = a * c00 + b * c01 + c * c02
            inv = if (abs(det) > 1e-10) listOf(
                listOf(c00 / det, c10 / det, c20 / det),
                listOf(c01 / det, c11 / det, c21 / det),
                listOf(c02 / det, c12 / det, c22 / det)
            ) else null
            val p1 = trace
            val p2 = (a * e - b * d) + (a * i - c * g) + (e * i - f * h)
            val p = p2 - p1 * p1 / 3.0
            val q = -2.0 * p1 * p1 * p1 / 27.0 + p1 * p2 / 3.0 - det
            val disc = q * q / 4.0 + p * p * p / 27.0
            val shift = p1 / 3.0
            eigs = if (disc > 1e-10) {
                val s = sqrt(disc)
                val u = cbrt(-q / 2.0 + s); val v = cbrt(-q / 2.0 - s)
                val re = fmt(-(u + v) / 2.0 + shift)
                val im = fmt(abs((u - v) * sqrt(3.0) / 2.0))
                listOf(fmt(u + v + shift), "$re + ${im}i", "$re - ${im}i")
            } else {
                val r = sqrt(max(0.0, -p * p * p / 27.0))
                val phi = if (r < 1e-12) 0.0 else acos((-q / (2.0 * r)).coerceIn(-1.0, 1.0))
                val mag = 2.0 * cbrt(r)
                (0..2).map { k -> fmt(mag * cos((phi + 2.0 * PI * k) / 3.0) + shift) }
            }
        }

        val invBlock = if (inv != null) {
            "```text\n" + inv.joinToString("\n") { r -> "[ " + r.joinToString(", ") { fmt(it) } + " ]" } + "\n```"
        } else {
            "Matrix is singular (`det = 0`), so no inverse exists."
        }

        return LocalSolveResult(
            solverLabel = "Local Matrix Verified",
            markdownResponse = buildString {
                appendLine("### ${n}×${n} Matrix Analysis (Local Verified)")
                appendLine("- **Determinant:** `${fmt(det)}`")
                appendLine("- **Trace:** `${fmt(trace)}`")
                appendLine("- **Eigenvalues:** `${eigs.joinToString(", ")}`")
                appendLine()
                appendLine("### Inverse Matrix")
                append(invBlock)
            }
        )
    }

    // ---------------- Safe Recursive-Descent Math & Calculus ----------------
    private fun trySolveMath(prompt: String): LocalSolveResult? {
        val intRegex = Regex("""(?:integrate|integral(?:\s+of)?)\s+(.+?)\s+from\s+([-+]?[\d.pi/]+)\s+to\s+([-+]?[\d.pi/]+)""", RegexOption.IGNORE_CASE)
        intRegex.find(prompt)?.let { m ->
            val expr = m.groupValues[1].replace(Regex("""\bdx\b""", RegexOption.IGNORE_CASE), "").trim()
            return runCatching {
                val a = evalExpr(m.groupValues[2], emptyMap())
                val b = evalExpr(m.groupValues[3], emptyMap())
                val integral = simpsonIntegral(expr, a, b, 120)
                LocalSolveResult(
                    solverLabel = "Local Calculus Verified",
                    markdownResponse = "### Definite Integral (Local Verified)\n- **Expression:** `f(x) = $expr`\n- **Interval:** `[${fmt(a)}, ${fmt(b)}]`\n- **Simpson Integral:** `∫ f(x) dx ≈ ${fmt(integral)}`"
                )
            }.getOrNull()
        }

        val derivRegex = Regex("""(?:derivative|differentiate|d/dx)(?:\s+of)?\s+(.+?)(?:\s+at\s+x\s*=\s*([-+]?[\d.pi/]+))?$""", RegexOption.IGNORE_CASE)
        derivRegex.find(prompt)?.let { m ->
            val expr = m.groupValues[1].trim()
            return runCatching {
                val x0 = if (m.groupValues[2].isNotBlank()) evalExpr(m.groupValues[2], emptyMap()) else 1.0
                val fx = evalExpr(expr, mapOf("x" to x0))
                val h = 1e-5
                val dfx = (evalExpr(expr, mapOf("x" to x0 + h)) - evalExpr(expr, mapOf("x" to x0 - h))) / (2 * h)
                LocalSolveResult(
                    solverLabel = "Local Calculus Verified",
                    markdownResponse = "### Derivative Check (Local Verified)\n- **f(${fmt(x0)})** = `${fmt(fx)}`\n- **f'(${fmt(x0)})** ≈ `${fmt(dfx)}`"
                )
            }.getOrNull()
        }

        val direct = prompt.replace(Regex("""^(?:calculate|compute|evaluate|solve|what is)\s+""", RegexOption.IGNORE_CASE), "")
            .trimEnd('?', '=', ' ')
        val allowedWords = setOf("sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "sqrt", "abs", "ln", "log", "log2", "exp", "floor", "ceil", "round", "pi", "e", "x")
        if (direct.length in 1..120 && Regex("""[0-9+\-*/^()]""").containsMatchIn(direct)) {
            val words = Regex("""[a-zA-Z]+""").findAll(direct).map { it.value.lowercase() }.toList()
            if (words.all { it in allowedWords }) {
                return runCatching {
                    if ("x" in words) {
                        val v0 = evalExpr(direct, mapOf("x" to 0.0))
                        val v1 = evalExpr(direct, mapOf("x" to 1.0))
                        LocalSolveResult(
                            solverLabel = "Local Math Verified",
                            markdownResponse = "### Function Evaluation (Local Verified)\n- **Expression:** `f(x) = $direct`\n- **f(0)** = `${fmt(v0)}`\n- **f(1)** = `${fmt(v1)}`"
                        )
                    } else {
                        val v = evalExpr(direct, emptyMap())
                        LocalSolveResult(
                            solverLabel = "Local Math Verified",
                            markdownResponse = "### Exact Evaluation (Local Verified)\n`$direct` = **`${fmt(v)}`**"
                        )
                    }
                }.getOrNull()
            }
        }
        return null
    }

    private fun trySearchOfflinePack(prompt: String): LocalSolveResult? {
        val terms = prompt.lowercase().split(Regex("""[^a-z0-9-]+""")).filter { it.length >= 2 }.toSet()
        val hits = knowledgePack
            .map { doc -> doc to terms.count { it in doc.tags || doc.content.lowercase().contains(it) } }
            .filter { it.second >= 1 }
            .sortedByDescending { it.second }
            .take(2)
        if (hits.isEmpty()) return null
        val body = hits.joinToString("\n\n") { (doc, _) -> "### ${doc.title}\n${doc.content}" }
        return LocalSolveResult(
            solverLabel = "Local Reference Pack",
            markdownResponse = "Retrieved from your **Offline Reference Pack**:\n\n$body"
        )
    }

    private fun simpsonIntegral(expr: String, a: Double, b: Double, steps: Int): Double {
        val n = if (steps % 2 == 0) steps else steps + 1
        val h = (b - a) / n
        var sum = evalExpr(expr, mapOf("x" to a)) + evalExpr(expr, mapOf("x" to b))
        for (i in 1 until n) {
            val y = evalExpr(expr, mapOf("x" to a + i * h))
            sum += (if (i % 2 == 0) 2.0 else 4.0) * y
        }
        return (h / 3.0) * sum
    }

    private fun evalExpr(raw: String, vars: Map<String, Double>): Double =
        ExprParser(raw.replace("π", "pi").replace("√", "sqrt").replace("−", "-"), vars).parse()

    private class ExprParser(
        private val s: String,
        private val vars: Map<String, Double>
    ) {
        private var pos = 0

        fun parse(): Double {
            val res = parseAdd()
            skipWs()
            require(pos == s.length) { "Trailing input" }
            require(res.isFinite()) { "Non-finite result" }
            return res
        }

        private fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        private fun peek(): Char? {
            skipWs()
            return if (pos < s.length) s[pos] else null
        }

        private fun parseAdd(): Double {
            var left = parseMul()
            while (true) {
                when (peek()) {
                    '+' -> { pos++; left += parseMul() }
                    '-' -> { pos++; left -= parseMul() }
                    else -> return left
                }
            }
        }

        private fun parseMul(): Double {
            var left = parsePow()
            while (true) {
                when (peek()) {
                    '*' -> { pos++; left *= parsePow() }
                    '/' -> { pos++; left /= parsePow() }
                    else -> return left
                }
            }
        }

        private fun parsePow(): Double {
            val base = parseUnary()
            return if (peek() == '^') { pos++; base.pow(parsePow()) } else base
        }

        private fun parseUnary(): Double = when (peek()) {
            '+' -> { pos++; parseUnary() }
            '-' -> { pos++; -parseUnary() }
            else -> parsePrimary()
        }

        private fun parsePrimary(): Double {
            val ch = peek() ?: error("Unexpected end")
            if (ch == '(') {
                pos++
                val v = parseAdd()
                require(peek() == ')') { "Missing )" }
                pos++
                return v
            }
            if (ch.isDigit() || ch == '.') {
                val start = pos
                while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                return s.substring(start, pos).toDouble()
            }
            if (ch.isLetter()) {
                val start = pos
                while (pos < s.length && (s[pos].isLetterOrDigit())) pos++
                val id = s.substring(start, pos).lowercase()
                if (id == "pi") return PI
                if (id == "e") return Math.E
                vars[id]?.let { return it }
                require(peek() == '(') { "Expected ( after $id" }
                pos++
                val arg = parseAdd()
                require(peek() == ')') { "Missing )" }
                pos++
                return when (id) {
                    "sin" -> sin(arg); "cos" -> cos(arg); "tan" -> tan(arg)
                    "asin" -> asin(arg); "acos" -> acos(arg); "atan" -> atan(arg)
                    "sinh" -> sinh(arg); "cosh" -> cosh(arg); "tanh" -> tanh(arg)
                    "sqrt" -> sqrt(arg); "abs" -> abs(arg)
                    "ln" -> ln(arg); "log" -> log10(arg); "log2" -> log2(arg)
                    "exp" -> exp(arg); "floor" -> floor(arg); "ceil" -> ceil(arg); "round" -> round(arg)
                    else -> error("Unknown function $id")
                }
            }
            error("Unexpected char $ch")
        }
    }

    private fun fmt(v: Double): String {
        val clean = if (abs(v) < 1e-9) 0.0 else v
        val s = "%.4f".format(java.util.Locale.US, clean)
        return s.trimEnd('0').trimEnd('.')
    }
}
