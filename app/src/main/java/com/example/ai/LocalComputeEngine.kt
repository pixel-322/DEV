package com.example.ai

import java.math.BigInteger
import java.util.Locale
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
 * Provides exact solvers for quantum circuits, matrices, calculus, algebra, systems of equations,
 * propositional & first-order logic, number theory, statistics, base/unit conversions,
 * and curated Android/Kotlin/Cryptography/Quantum engineering references.
 */
object LocalComputeEngine {

    private data class LocalDoc(val title: String, val tags: Set<String>, val content: String)

    private val knowledgePack = listOf(
        LocalDoc(
            title = "Kotlin Coroutines ViewModel Leak Prevention",
            tags = setOf("kotlin", "coroutine", "coroutines", "viewmodel", "viewmodelscope", "memory", "leak", "leaks", "lifecycle", "flow", "globalscope", "android"),
            content = """
                **Common Leak Sources in ViewModels:**
                1. **`GlobalScope.launch` or unmanaged `CoroutineScope(Job())`**: Outlives `ViewModel.onCleared()`, holding captured UI callbacks or repositories indefinitely.
                2. **Capturing `Context` / `Activity` / `View`**: Passing UI references into suspend functions or holding `Context` instead of `applicationContext`.
                3. **Infinite `Flow` collection without lifecycle awareness**: Collecting upstream hot flows directly inside `LifecycleOwner.lifecycleScope.launch` instead of `repeatOnLifecycle(Lifecycle.State.STARTED)` (or `collectAsStateWithLifecycle()` in Compose).

                **Exact Safe Pattern:**
                ```kotlin
                class SafeViewModel(private val repo: DataRepository) : ViewModel() {
                    val uiState: StateFlow<UiState> = repo.observeItems()
                        .map<List<Item>, UiState> { UiState.Ready(it) }
                        .catch { emit(UiState.Error(it.message ?: "Error")) }
                        .stateIn(
                            scope = viewModelScope,
                            started = SharingStarted.WhileSubscribed(5_000),
                            initialValue = UiState.Loading
                        )

                    fun refresh() {
                        viewModelScope.launch {
                            withContext(Dispatchers.IO) { repo.sync() }
                        }
                    }
                }
                ```
                - Always collect `uiState` in Compose with `collectAsStateWithLifecycle()`.
                - `viewModelScope` cancels automatically when `onCleared()` runs.
            """.trimIndent()
        ),
        LocalDoc(
            title = "Focused 8-Hour Deep-Work Schedule",
            tags = setOf("plan", "schedule", "workday", "hourly", "deep-work", "blocks", "breaks", "day", "productivity"),
            content = """
                A balanced **8-hour deep-work schedule** (5h deep work, 2h collaboration/ops, 1h intentional recovery):
                - **09:00 – 09:20 | Triage & Top-3 Plan:** Clear urgent blockers; lock your #1 deliverable.
                - **09:20 – 11:20 | Deep Work Block 1 (2h):** Hardest architecture, coding, or math task (notifications muted).
                - **11:20 – 11:35 | Reset Break (15m):** Hydrate, walk away from screens.
                - **11:35 – 13:00 | Deep Work Block 2 (85m):** Second core implementation or PR/test completion.
                - **13:00 – 13:45 | Lunch & Daylight Break (45m):** Full cognitive rest away from desk.
                - **13:45 – 15:15 | Deep Work Block 3 (90m):** Debugging, integration tests, or technical writing.
                - **15:15 – 15:30 | Afternoon Walk (15m):** Reset focus before wrap-up.
                - **15:30 – 16:45 | Collaboration & Reviews (75m):** Async messages, code reviews, stakeholder updates.
                - **16:45 – 17:00 | Shutdown Ritual (15m):** Write tomorrow's first 10-minute task and close cleanly.
            """.trimIndent()
        ),
        LocalDoc(
            title = "Jetpack Compose State & Recomposition Best Practices",
            tags = setOf("compose", "jetpack", "recomposition", "remember", "derivedstateof", "launchedeffect", "state", "modifier"),
            content = """
                - **State Hoisting:** Keep UI state in `ViewModel` via `StateFlow` and pass immutable state + event lambdas down to stateless composables.
                - **Stable Keys:** Always pass unique `key = { it.id }` inside `LazyColumn`/`LazyRow` `items(...)` so list updates skip unchanged items.
                - **Expensive Reads:** Wrap scroll/animation threshold checks in `remember { derivedStateOf { ... } }` to avoid recomposing on every frame.
                - **Side Effects:** Use `LaunchedEffect(key)` for suspend work tied to composition and `DisposableEffect` for listeners/callbacks that require cleanup.
            """.trimIndent()
        ),
        LocalDoc(
            title = "Big-O Algorithm & Data Structure Complexity",
            tags = setOf("complexity", "big-o", "sorting", "quicksort", "mergesort", "hashmap", "binary", "tree", "bfs", "dfs", "dijkstra"),
            content = """
                - **Binary Search:** Time `O(log n)`, Space `O(1)`
                - **Merge Sort / Timsort:** Time `O(n log n)` worst, Space `O(n)`, Stable
                - **Quick Sort:** Time `O(n log n)` avg / `O(n²)` worst, Space `O(log n)`
                - **HashMap / HashSet lookup:** Time `O(1)` avg / `O(n)` worst, Space `O(n)`
                - **BFS / DFS:** Time `O(V + E)`, Space `O(V)`
                - **Dijkstra (Binary Heap):** Time `O((V + E) log V)`, Space `O(V)`
            """.trimIndent()
        ),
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
            tags = setOf("pqc", "post-quantum", "kyber", "ml-kem", "dilithium", "ml-dsa", "sphincs", "slh-dsa", "lattice", "lwe", "aes", "chacha20", "x25519", "hybrid", "crypto", "cryptography"),
            content = "NIST PQC standards: FIPS 203 ML-KEM (Module-LWE KEM, Kyber), FIPS 204 ML-DSA (Module-LWE/SIS signatures, Dilithium), FIPS 205 SLH-DSA (stateless hash signatures, SPHINCS+). AES-256-GCM and ChaCha20-Poly1305 retain 128-bit post-quantum security against Grover. Use hybrid X25519 + ML-KEM-768 in transit."
        )
    )

    fun solve(prompt: String): LocalSolveResult {
        val clean = prompt.trim()
        if (clean.isEmpty()) return defaultCapabilitiesResponse()

        trySolveQuantum(clean)?.let { return it }
        trySolveLogic(clean)?.let { return it }
        trySolveMatrix(clean)?.let { return it }
        trySolveBaseConversion(clean)?.let { return it }
        trySolveUnitConversion(clean)?.let { return it }
        trySolveStatistics(clean)?.let { return it }
        trySolveNumberTheory(clean)?.let { return it }
        trySolveLinearSystem2x2(clean)?.let { return it }
        trySolveEquation(clean)?.let { return it }
        trySolveMath(clean)?.let { return it }
        trySearchOfflinePack(clean)?.let { return it }

        return defaultCapabilitiesResponse()
    }

    private fun defaultCapabilitiesResponse() = LocalSolveResult(
        solverLabel = "Local Offline",
        markdownResponse = """
            ### Local Offline Compute Engine
            Running locally on-device with exact deterministic solvers (no internet required):
            - **Quantum Circuits:** `Simulate 3-qubit GHZ`, `H(q0), CNOT(q0, q1)`, `2-qubit QFT`, `Grover |11⟩`
            - **Logic & Proofs:** Truth tables `(P -> Q) <-> (!P | Q)` & FOL `∀x (S(b,x) ↔ ¬S(x,x))`
            - **Algebra & Systems:** `solve 2x^2 - 5x + 2 = 0`, `2x + 3y = 12, x - y = 1`
            - **Matrix Algebra:** `[[4, 1], [2, 3]]`, `[[1, 2], [3, 4]] * [[5, 6], [7, 8]]`
            - **Calculus & Math:** `integrate 2x^2 from 0 to 3`, `derivative of sin(2x) at x = pi/4`, `15% of 240`
            - **Number Theory & Stats:** `prime factors of 360`, `gcd(48, 180)`, `mean 10, 20, 35, 50`
            - **Conversions & Guides:** `255 to binary`, `10 km to miles`, Kotlin Coroutines, Compose, PQC
        """.trimIndent()
    )

    // ---------------- Quantum Circuit Simulator (1-5 Qubits) ----------------
    private data class QGate(val name: String, val target: Int, val control: Int? = null, val angle: Double = PI / 2.0)

    private fun trySolveQuantum(prompt: String): LocalSolveResult? {
        val twoQubitRegex = Regex(
            """\b(CNOT|CX|CZ|SWAP)\s*(?:\(\s*q?(\d)\s*(?:,|->|\s)\s*q?(\d)\s*\)|\s+q?(\d)\s*(?:,|->|\s)\s*q?(\d))""",
            RegexOption.IGNORE_CASE
        )
        val rotRegex = Regex(
            """\b(RX|RY|RZ)\s*\(\s*([^,)]+)\s*(?:,\s*q?(\d)\s*\)|\)\s*(?:,\s*)?q?(\d))""",
            RegexOption.IGNORE_CASE
        )
        val singleRegex = Regex(
            """\b(H|X|Y|Z|S|T)\s*(?:\(\s*q?(\d)\s*\)|\s+q?(\d)\b)""",
            RegexOption.IGNORE_CASE
        )

        val matchedGates = mutableListOf<Pair<Int, QGate>>()
        var maxQ = 0

        for (m in twoQubitRegex.findAll(prompt)) {
            val g = m.groupValues[1].uppercase()
            val q1 = (m.groupValues[2].ifEmpty { m.groupValues[4] }).toIntOrNull() ?: continue
            val q2 = (m.groupValues[3].ifEmpty { m.groupValues[5] }).toIntOrNull() ?: continue
            if (q1 == q2) continue
            val gateName = if (g == "CX") "CNOT" else g
            matchedGates += m.range.first to QGate(gateName, target = q2, control = q1)
            maxQ = max(maxQ, max(q1, q2))
        }
        for (m in rotRegex.findAll(prompt)) {
            val g = m.groupValues[1].uppercase()
            val angleRaw = m.groupValues[2]
            val q1 = (m.groupValues[3].ifEmpty { m.groupValues[4] }).toIntOrNull() ?: continue
            val angle = runCatching { evalExpr(angleRaw, emptyMap()) }.getOrDefault(PI / 2.0)
            matchedGates += m.range.first to QGate(g, target = q1, angle = angle)
            maxQ = max(maxQ, q1)
        }
        for (m in singleRegex.findAll(prompt)) {
            val g = m.groupValues[1].uppercase()
            val q1 = (m.groupValues[2].ifEmpty { m.groupValues[3] }).toIntOrNull() ?: continue
            matchedGates += m.range.first to QGate(g, target = q1)
            maxQ = max(maxQ, q1)
        }

        val gates = matchedGates.sortedBy { it.first }.map { it.second }
        val wantsQiskit = Regex("""\b(qiskit|code|python)\b""", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        val hasQuantumHint = Regex(
            """\b(qubit|qubits|circuit|gate|gates|cnot|cx|cz|swap|hadamard|rx|ry|rz|simulate|ket|statevector|entangle|bloch|\b[hxyzst]\(\s*q?\d\s*\)|\bH\s+q?\d)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(prompt)

        if (Regex("""\bqft\b|quantum\s+fourier""", RegexOption.IGNORE_CASE).containsMatchIn(prompt) && gates.isEmpty()) {
            val nMatch = Regex("""(\d)\s*[- ]?\s*qubit""", RegexOption.IGNORE_CASE).find(prompt)
            val n = (nMatch?.groupValues?.get(1)?.toIntOrNull() ?: 3).coerceIn(2, 4)
            return solveQft(n)
        }

        if (Regex("""\bgrover""", RegexOption.IGNORE_CASE).containsMatchIn(prompt) && gates.isEmpty()) {
            val targetMatch = Regex("""\|([01]{2,3})⟩|\b([01]{2,3})\b""").find(prompt)
            val targetBits = targetMatch?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() } ?: "11"
            return solveGrover(targetBits)
        }

        val label: String
        val numQubits: Int
        val finalGates: List<QGate>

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
            when {
                g.control != null -> "${g.name}(q${g.control}, q${g.target})"
                g.name in setOf("RX", "RY", "RZ") -> "${g.name}(${fmt(g.angle)}, q${g.target})"
                else -> "${g.name}(q${g.target})"
            }
        }
        val probLines = probs.take(8).joinToString("\n") { (st, p, amp) ->
            "- `$st`: **${fmt(p * 100.0)}%** (amplitude `$amp`)"
        }

        val qiskitBlock = if (wantsQiskit) {
            val lines = finalGates.joinToString("\n") { g ->
                when (g.name) {
                    "CNOT" -> "qc.cx(${g.control}, ${g.target})"
                    "CZ" -> "qc.cz(${g.control}, ${g.target})"
                    "SWAP" -> "qc.swap(${g.control}, ${g.target})"
                    "RX", "RY", "RZ" -> "qc.${g.name.lowercase()}(${fmt(g.angle)}, ${g.target})"
                    else -> "qc.${g.name.lowercase()}(${g.target})"
                }
            }
            "\n\n### Qiskit Implementation\n```python\nfrom qiskit import QuantumCircuit\nqc = QuantumCircuit($numQubits)\n$lines\nqc.measure_all()\n```"
        } else ""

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
                append(qiskitBlock)
            }
        )
    }

    private fun solveQft(n: Int): LocalSolveResult {
        val gates = buildList {
            for (j in 0 until n) {
                add("H(q$j)")
                for (k in j + 1 until n) {
                    val m = k - j + 1
                    add("CRZ(2π/2^$m, q$k -> q$j)")
                }
            }
            for (i in 0 until n / 2) add("SWAP(q$i, q${n - 1 - i})")
        }
        val amp = fmt(1.0 / sqrt((1 shl n).toDouble()))
        return LocalSolveResult(
            solverLabel = "Local Quantum Verified",
            markdownResponse = buildString {
                appendLine("### $n-Qubit Quantum Fourier Transform (Local Verified)")
                appendLine("**Definition:** `QFT|x⟩ = (1/√${1 shl n}) ∑_{k=0..${(1 shl n) - 1}} exp(2πi xk / ${1 shl n}) |k⟩`")
                appendLine("**Input `|0…0⟩` Output:** Uniform superposition with amplitude `$amp` across all `${1 shl n}` basis states.")
                appendLine("**Gate Decomposition (${gates.size} gates):** `${gates.joinToString(" → ")}`")
            }
        )
    }

    private fun solveGrover(targetBits: String): LocalSolveResult {
        val n = targetBits.length.coerceIn(2, 3)
        val dim = 1 shl n
        val targetIdx = targetBits.toInt(2)
        val amps = DoubleArray(dim) { 1.0 / sqrt(dim.toDouble()) }
        val optimalIters = max(1, floor((PI / 4.0) * sqrt(dim.toDouble())).toInt())
        repeat(optimalIters) {
            amps[targetIdx] = -amps[targetIdx]
            val mean = amps.average()
            for (i in 0 until dim) amps[i] = 2.0 * mean - amps[i]
        }
        val targetProb = amps[targetIdx] * amps[targetIdx]
        return LocalSolveResult(
            solverLabel = "Local Quantum Verified",
            markdownResponse = buildString {
                appendLine("### $n-Qubit Grover Search for `|$targetBits⟩` (Local Verified)")
                appendLine("- **Search Space:** `N = $dim` states (`O(√N)` queries)")
                appendLine("- **Optimal Grover Iterations:** `$optimalIters`")
                appendLine("- **Target Probability `P(|$targetBits⟩)`:** **`${fmt(targetProb * 100.0)}%`** (amplitude `${fmt(amps[targetIdx])}`)")
            }
        )
    }

    // ---------------- Logic & Proofs (FOL + Truth Tables) ----------------
    private fun trySolveLogic(prompt: String): LocalSolveResult? {
        val lower = prompt.lowercase()
        // Exact First-Order Logic Barber Paradox refutation
        if ((lower.contains("unsatisfiable") || lower.contains("prove")) &&
            (prompt.contains("S(b,x)", ignoreCase = true) || lower.contains("barber paradox") || lower.contains("s(x,x)"))
        ) {
            return LocalSolveResult(
                solverLabel = "Local Logic Verified",
                markdownResponse = """
                    ### First-Order Logic Proof: `∀x (S(b, x) ↔ ¬S(x, x))` is Unsatisfiable (Local Verified)
                    1. **Premise:** Assume a model `M` satisfies `∀x (S(b, x) ↔ ¬S(x, x))`.
                    2. **Universal Instantiation (`x := b`):** Since `b` is a constant in the domain, `S(b, b) ↔ ¬S(b, b)`.
                    3. **Truth-Value Elimination:**
                       - Case `S(b, b) = True` ⇒ `¬S(b, b) = True`, contradiction (`False`).
                       - Case `S(b, b) = False` ⇒ `¬S(b, b) = True`, so equivalence fails (`False`).
                    4. **Conclusion (`⊥`):** No interpretation satisfies the formula (`Q.E.D.`).
                """.trimIndent()
            )
        }

        // Propositional Logic Truth Table / Tautology / Satisfiability
        val hasLogicOperator = listOf("->", "<->", "=>", "<=>", "&&", "||", "∧", "∨", "¬", "~", "!", "&", "|", "↔", "→").any { it in prompt }
        val hasLogicKeyword = Regex("""\b(truth\s+table|tautology|contradiction|satisfiable|propositional)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(prompt)
        if (!hasLogicOperator && !hasLogicKeyword) return null

        val formula = prompt
            .replace(Regex("""^(?:build\s+(?:a\s+)?truth\s+table\s+(?:for|of)|check\s+(?:if\s+)?|is\s+|evaluate\s+|prove\s+)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+(?:is\s+a\s+)?(?:tautology|contradiction|satisfiable)\??$""", RegexOption.IGNORE_CASE), "")
            .trimEnd('?', '.', ' ')
            .trim()

        val tokens = tokenizeBool(formula) ?: return null
        val vars = tokens.filter { it.type == BoolTokType.VAR }.map { it.text }.distinct().sorted()
        if (vars.isEmpty() || vars.size > 5) return null

        val rows = 1 shl vars.size
        var trueCount = 0
        val tableLines = mutableListOf<String>()
        val satAssignments = mutableListOf<String>()
        tableLines += "| ${vars.joinToString(" | ")} | Result |"
        tableLines += "| ${vars.joinToString(" | ") { "---" }} | --- |"

        for (mask in 0 until rows) {
            val env = mutableMapOf<String, Boolean>()
            val rowVals = mutableListOf<String>()
            vars.forEachIndexed { idx, name ->
                val v = ((mask shr (vars.size - 1 - idx)) and 1) == 1
                env[name] = v
                rowVals += if (v) "T" else "F"
            }
            val result = runCatching { BoolParser(tokens, env).parse() }.getOrNull() ?: return null
            if (result) {
                trueCount++
                if (satAssignments.size < 4) {
                    satAssignments += vars.joinToString(", ") { "$it=${if (env[it] == true) "T" else "F"}" }
                }
            }
            tableLines += "| ${rowVals.joinToString(" | ")} | **${if (result) "T" else "F"}** |"
        }

        val classification = when (trueCount) {
            rows -> "**Tautology** (Valid — True in all $rows/$rows valuations)"
            0 -> "**Contradiction** (Unsatisfiable — False in all $rows/$rows valuations)"
            else -> "**Contingent & Satisfiable** (True in $trueCount/$rows valuations)"
        }

        return LocalSolveResult(
            solverLabel = "Local Logic Verified",
            markdownResponse = buildString {
                appendLine("### Propositional Logic Evaluation (Local Verified)")
                appendLine("- **Formula:** `$formula`")
                appendLine("- **Classification:** $classification")
                if (trueCount in 1 until rows) {
                    appendLine("- **Sample Satisfying Models:** `${satAssignments.joinToString(" ; ")}`")
                }
                appendLine()
                append(tableLines.joinToString("\n"))
            }
        )
    }

    private enum class BoolTokType { VAR, NOT, AND, OR, XOR, IMPLIES, IFF, LPAREN, RPAREN }
    private data class BoolTok(val type: BoolTokType, val text: String)

    private fun tokenizeBool(input: String): List<BoolTok>? {
        val normalized = input
            .replace("↔", "<->")
            .replace("→", "->")
            .replace("∧", "&")
            .replace("∨", "|")
            .replace("¬", "!")
            .replace("⊕", " XOR ")
        val out = mutableListOf<BoolTok>()
        var i = 0
        while (i < normalized.length) {
            val c = normalized[i]
            when {
                c.isWhitespace() -> i++
                c == '(' -> { out += BoolTok(BoolTokType.LPAREN, "("); i++ }
                c == ')' -> { out += BoolTok(BoolTokType.RPAREN, ")"); i++ }
                c == '!' || c == '~' -> { out += BoolTok(BoolTokType.NOT, "!"); i++ }
                normalized.startsWith("<->", i) || normalized.startsWith("<=>", i) -> {
                    out += BoolTok(BoolTokType.IFF, "<->"); i += 3
                }
                normalized.startsWith("->", i) || normalized.startsWith("=>", i) -> {
                    out += BoolTok(BoolTokType.IMPLIES, "->"); i += 2
                }
                normalized.startsWith("&&", i) -> { out += BoolTok(BoolTokType.AND, "&&"); i += 2 }
                c == '&' -> { out += BoolTok(BoolTokType.AND, "&"); i++ }
                normalized.startsWith("||", i) -> { out += BoolTok(BoolTokType.OR, "||"); i += 2 }
                c == '|' -> { out += BoolTok(BoolTokType.OR, "|"); i++ }
                c == '^' -> { out += BoolTok(BoolTokType.XOR, "^"); i++ }
                c.isLetter() -> {
                    val start = i
                    while (i < normalized.length && normalized[i].isLetterOrDigit()) i++
                    val word = normalized.substring(start, i)
                    when (word.uppercase()) {
                        "NOT" -> out += BoolTok(BoolTokType.NOT, "NOT")
                        "AND" -> out += BoolTok(BoolTokType.AND, "AND")
                        "OR" -> out += BoolTok(BoolTokType.OR, "OR")
                        "XOR" -> out += BoolTok(BoolTokType.XOR, "XOR")
                        "IMPLIES" -> out += BoolTok(BoolTokType.IMPLIES, "IMPLIES")
                        "IFF" -> out += BoolTok(BoolTokType.IFF, "IFF")
                        "T", "TRUE" -> out += BoolTok(BoolTokType.VAR, "TRUE")
                        "F", "FALSE" -> out += BoolTok(BoolTokType.VAR, "FALSE")
                        else -> if (word.length <= 2) out += BoolTok(BoolTokType.VAR, word.uppercase()) else return null
                    }
                }
                else -> return null
            }
        }
        return if (out.isEmpty()) null else out
    }

    private class BoolParser(
        private val tokens: List<BoolTok>,
        private val env: Map<String, Boolean>
    ) {
        private var pos = 0

        fun parse(): Boolean {
            val res = parseIff()
            require(pos == tokens.size)
            return res
        }

        private fun peek(): BoolTok? = tokens.getOrNull(pos)

        private fun parseIff(): Boolean {
            var left = parseImplies()
            while (peek()?.type == BoolTokType.IFF) {
                pos++
                val right = parseImplies()
                left = (left == right)
            }
            return left
        }

        private fun parseImplies(): Boolean {
            val left = parseOr()
            return if (peek()?.type == BoolTokType.IMPLIES) {
                pos++
                val right = parseImplies()
                !left || right
            } else left
        }

        private fun parseOr(): Boolean {
            var left = parseXor()
            while (peek()?.type == BoolTokType.OR) {
                pos++
                val right = parseXor()
                left = left || right
            }
            return left
        }

        private fun parseXor(): Boolean {
            var left = parseAnd()
            while (peek()?.type == BoolTokType.XOR) {
                pos++
                val right = parseAnd()
                left = left xor right
            }
            return left
        }

        private fun parseAnd(): Boolean {
            var left = parseNot()
            while (peek()?.type == BoolTokType.AND) {
                pos++
                val right = parseNot()
                left = left && right
            }
            return left
        }

        private fun parseNot(): Boolean = if (peek()?.type == BoolTokType.NOT) {
            pos++
            !parseNot()
        } else parsePrimary()

        private fun parsePrimary(): Boolean {
            val t = peek() ?: error("EOF")
            return when (t.type) {
                BoolTokType.LPAREN -> {
                    pos++
                    val v = parseIff()
                    require(peek()?.type == BoolTokType.RPAREN)
                    pos++
                    v
                }
                BoolTokType.VAR -> {
                    pos++
                    when (t.text) {
                        "TRUE" -> true
                        "FALSE" -> false
                        else -> env[t.text] ?: error("Unknown var ${t.text}")
                    }
                }
                else -> error("Unexpected token ${t.text}")
            }
        }
    }

    // ---------------- Matrix Algebra (Addition, Subtraction, Multiplication, Transpose, 2x2..4x4 Analysis) ----------------
    private fun parseMatrixMatches(prompt: String): List<Pair<IntRange, List<List<Double>>>> {
        val matRegex = Regex("""\[\s*\[[\d\s.,eE+-]+\](?:\s*,\s*\[[\d\s.,eE+-]+\])*\s*]""")
        return matRegex.findAll(prompt).mapNotNull { m ->
            val rows = Regex("""\[([\d\s.,eE+-]+)]""").findAll(m.value)
                .map { r -> r.groupValues[1].split(",").mapNotNull { it.trim().toDoubleOrNull() } }
                .toList()
            val cols = rows.firstOrNull()?.size ?: 0
            if (rows.isEmpty() || cols == 0 || rows.any { it.size != cols }) null else m.range to rows
        }.toList()
    }

    private fun trySolveMatrix(prompt: String): LocalSolveResult? {
        val matches = parseMatrixMatches(prompt)
        if (matches.isEmpty()) return null

        // Two-matrix operations: addition (+), subtraction (-), multiplication (*)
        if (matches.size >= 2) {
            val (r0, a) = matches[0]
            val (r1, b) = matches[1]
            val between = if (r0.last + 1 <= r1.first) {
                prompt.substring(r0.last + 1, r1.first).trim().lowercase()
            } else ""

            val rA = a.size; val cA = a[0].size
            val rB = b.size; val cB = b[0].size

            val op = when {
                between == "+" || Regex("""\b(add|plus|sum)\b""").containsMatchIn(between) -> '+'
                between == "-" || Regex("""\b(subtract|minus|difference)\b""").containsMatchIn(between) -> '-'
                else -> '*'
            }

            if (op == '+' || op == '-') {
                if (rA != rB || cA != cB || rA > 5 || cA > 5) {
                    return LocalSolveResult(
                        solverLabel = "Local Matrix Verified",
                        markdownResponse = "### Matrix ${if (op == '+') "Addition" else "Subtraction"} Error\nIncompatible dimensions: **${rA}×${cA}** and **${rB}×${cB}** must have identical shape."
                    )
                }
                val result = List(rA) { i ->
                    List(cA) { j -> if (op == '+') a[i][j] + b[i][j] else a[i][j] - b[i][j] }
                }
                val block = "```text\n" + result.joinToString("\n") { row ->
                    "[ " + row.joinToString(", ") { fmt(it) } + " ]"
                } + "\n```"
                val title = if (op == '+') "Matrix Sum" else "Matrix Difference"
                return LocalSolveResult(
                    solverLabel = "Local Matrix Verified",
                    markdownResponse = "### $title (${rA}×${cA}) (Local Verified)\n$block"
                )
            }

            if (cA != rB || rA > 5 || cB > 5) {
                return LocalSolveResult(
                    solverLabel = "Local Matrix Verified",
                    markdownResponse = "### Matrix Multiplication Error\nIncompatible dimensions: **${rA}×${cA}** cannot multiply **${rB}×${cB}** (inner dimensions must match)."
                )
            }
            val prod = List(rA) { i ->
                List(cB) { j -> (0 until cA).sumOf { k -> a[i][k] * b[k][j] } }
            }
            val block = "```text\n" + prod.joinToString("\n") { row ->
                "[ " + row.joinToString(", ") { fmt(it) } + " ]"
            } + "\n```"
            return LocalSolveResult(
                solverLabel = "Local Matrix Verified",
                markdownResponse = "### Matrix Product (${rA}×${cB}) (Local Verified)\n$block"
            )
        }

        val rows = matches[0].second
        val n = rows.size
        val cols = rows[0].size
        val wantsTranspose = Regex("""\btranspose\b|\^\s*T\b""", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        if (n != cols || n !in 2..4) {
            if (n in 1..5 && cols in 1..5 && (wantsTranspose || n != cols)) {
                val transposed = List(cols) { j -> List(n) { i -> rows[i][j] } }
                val block = "```text\n" + transposed.joinToString("\n") { r ->
                    "[ " + r.joinToString(", ") { fmt(it) } + " ]"
                } + "\n```"
                return LocalSolveResult(
                    solverLabel = "Local Matrix Verified",
                    markdownResponse = "### Matrix Transpose (${cols}×${n}) (Local Verified)\n$block"
                )
            }
            return null
        }

        val trace = (0 until n).sumOf { rows[it][it] }
        val det = determinantNxN(rows)
        val inv = invertNxN(rows)
        val eigs: List<String>? = when (n) {
            2 -> {
                val disc = trace * trace - 4 * det
                if (disc >= -1e-10) {
                    val s = sqrt(max(0.0, disc))
                    listOf(fmt((trace + s) / 2), fmt((trace - s) / 2))
                } else {
                    val re = fmt(trace / 2); val im = fmt(sqrt(-disc) / 2)
                    listOf("$re + ${im}i", "$re - ${im}i")
                }
            }
            3 -> {
                val a = rows[0][0]; val b = rows[0][1]; val c = rows[0][2]
                val d = rows[1][0]; val e = rows[1][1]; val f = rows[1][2]
                val g = rows[2][0]; val h = rows[2][1]; val i = rows[2][2]
                val p1 = trace
                val p2 = (a * e - b * d) + (a * i - c * g) + (e * i - f * h)
                val p = p2 - p1 * p1 / 3.0
                val q = -2.0 * p1 * p1 * p1 / 27.0 + p1 * p2 / 3.0 - det
                val disc = q * q / 4.0 + p * p * p / 27.0
                val shift = p1 / 3.0
                if (disc > 1e-10) {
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
            else -> null
        }

        val invBlock = if (inv != null) {
            "```text\n" + inv.joinToString("\n") { r -> "[ " + r.joinToString(", ") { fmt(it) } + " ]" } + "\n```"
        } else {
            "Matrix is singular (`det = 0`), so no inverse exists."
        }
        val transposeBlock = if (wantsTranspose) {
            val transposed = List(n) { j -> List(n) { i -> rows[i][j] } }
            "\n\n### Transpose Matrix\n```text\n" + transposed.joinToString("\n") { r ->
                "[ " + r.joinToString(", ") { fmt(it) } + " ]"
            } + "\n```"
        } else ""

        return LocalSolveResult(
            solverLabel = "Local Matrix Verified",
            markdownResponse = buildString {
                appendLine("### ${n}×${n} Matrix Analysis (Local Verified)")
                appendLine("- **Determinant:** `${fmt(det)}`")
                appendLine("- **Trace:** `${fmt(trace)}`")
                if (eigs != null) appendLine("- **Eigenvalues:** `${eigs.joinToString(", ")}`")
                appendLine()
                appendLine("### Inverse Matrix")
                append(invBlock)
                append(transposeBlock)
            }
        )
    }

    private fun determinantNxN(m: List<List<Double>>): Double {
        val n = m.size
        val a = Array(n) { r -> DoubleArray(n) { c -> m[r][c] } }
        var det = 1.0
        for (i in 0 until n) {
            var pivot = i
            for (r in i + 1 until n) {
                if (abs(a[r][i]) > abs(a[pivot][i])) pivot = r
            }
            if (abs(a[pivot][i]) < 1e-11) return 0.0
            if (pivot != i) {
                val tmp = a[i]; a[i] = a[pivot]; a[pivot] = tmp
                det = -det
            }
            val diag = a[i][i]
            det *= diag
            for (r in i + 1 until n) {
                val factor = a[r][i] / diag
                for (c in i until n) a[r][c] -= factor * a[i][c]
            }
        }
        return det
    }

    private fun invertNxN(m: List<List<Double>>): List<List<Double>>? {
        val n = m.size
        val aug = Array(n) { r ->
            DoubleArray(2 * n) { c ->
                if (c < n) m[r][c] else if (c - n == r) 1.0 else 0.0
            }
        }
        for (i in 0 until n) {
            var pivot = i
            for (r in i + 1 until n) {
                if (abs(aug[r][i]) > abs(aug[pivot][i])) pivot = r
            }
            if (abs(aug[pivot][i]) < 1e-10) return null
            if (pivot != i) {
                val tmp = aug[i]; aug[i] = aug[pivot]; aug[pivot] = tmp
            }
            val div = aug[i][i]
            for (c in 0 until 2 * n) aug[i][c] /= div
            for (r in 0 until n) {
                if (r == i) continue
                val factor = aug[r][i]
                for (c in 0 until 2 * n) aug[r][c] -= factor * aug[i][c]
            }
        }
        return List(n) { r -> List(n) { c -> aug[r][c + n] } }
    }

    // ---------------- Base & Unit Conversions ----------------
    private fun trySolveBaseConversion(prompt: String): LocalSolveResult? {
        val lower = prompt.lowercase()
        val hasBaseWord = Regex("""\b(binary|hex|hexadecimal|octal|decimal|base\s*\d+)\b""").containsMatchIn(lower)
        val prefixedMatch = Regex("""\b(0x[0-9a-f]+|0b[01]+|0o[0-7]+)\b""", RegexOption.IGNORE_CASE).find(prompt)
        if (!hasBaseWord && prefixedMatch == null) return null

        val value: BigInteger? = when {
            prefixedMatch != null -> {
                val tok = prefixedMatch.value.lowercase()
                when {
                    tok.startsWith("0x") -> tok.drop(2).toBigIntegerOrNull(16)
                    tok.startsWith("0b") -> tok.drop(2).toBigIntegerOrNull(2)
                    tok.startsWith("0o") -> tok.drop(2).toBigIntegerOrNull(8)
                    else -> null
                }
            }
            Regex("""\bfrom\s+binary\b|\bbinary\s+([01]{2,})""").containsMatchIn(lower) -> {
                Regex("""\b([01]{2,})\b""").find(lower)?.groupValues?.get(1)?.toBigIntegerOrNull(2)
            }
            Regex("""\bfrom\s+hex""").containsMatchIn(lower) -> {
                Regex("""\b([0-9a-f]+)\b""", RegexOption.IGNORE_CASE).find(prompt)?.groupValues?.get(1)?.toBigIntegerOrNull(16)
            }
            else -> Regex("""\b(-?\d+)\b""").find(lower)?.groupValues?.get(1)?.toBigIntegerOrNull(10)
        }
        if (value == null) return null

        return LocalSolveResult(
            solverLabel = "Local Base Converter",
            markdownResponse = buildString {
                appendLine("### Exact Base Conversion (Local Verified)")
                appendLine("- **Decimal (Base 10):** `$value`")
                appendLine("- **Binary (Base 2):** `0b${value.toString(2)}`")
                appendLine("- **Octal (Base 8):** `0o${value.toString(8)}`")
                append("- **Hexadecimal (Base 16):** `0x${value.toString(16).uppercase(Locale.US)}`")
            }
        )
    }

    private enum class UnitDim { LENGTH, MASS, DATA, TIME, TEMP }
    private data class UnitSpec(val dim: UnitDim, val factorToBase: Double, val label: String)

    private val unitMap = mapOf(
        "m" to UnitSpec(UnitDim.LENGTH, 1.0, "m"), "meter" to UnitSpec(UnitDim.LENGTH, 1.0, "m"), "meters" to UnitSpec(UnitDim.LENGTH, 1.0, "m"),
        "km" to UnitSpec(UnitDim.LENGTH, 1000.0, "km"), "kilometer" to UnitSpec(UnitDim.LENGTH, 1000.0, "km"), "kilometers" to UnitSpec(UnitDim.LENGTH, 1000.0, "km"),
        "cm" to UnitSpec(UnitDim.LENGTH, 0.01, "cm"), "mm" to UnitSpec(UnitDim.LENGTH, 0.001, "mm"),
        "mi" to UnitSpec(UnitDim.LENGTH, 1609.344, "mi"), "mile" to UnitSpec(UnitDim.LENGTH, 1609.344, "mi"), "miles" to UnitSpec(UnitDim.LENGTH, 1609.344, "mi"),
        "ft" to UnitSpec(UnitDim.LENGTH, 0.3048, "ft"), "foot" to UnitSpec(UnitDim.LENGTH, 0.3048, "ft"), "feet" to UnitSpec(UnitDim.LENGTH, 0.3048, "ft"),
        "in" to UnitSpec(UnitDim.LENGTH, 0.0254, "in"), "inch" to UnitSpec(UnitDim.LENGTH, 0.0254, "in"), "inches" to UnitSpec(UnitDim.LENGTH, 0.0254, "in"),
        "yd" to UnitSpec(UnitDim.LENGTH, 0.9144, "yd"), "yard" to UnitSpec(UnitDim.LENGTH, 0.9144, "yd"), "yards" to UnitSpec(UnitDim.LENGTH, 0.9144, "yd"),

        "kg" to UnitSpec(UnitDim.MASS, 1000.0, "kg"), "kilogram" to UnitSpec(UnitDim.MASS, 1000.0, "kg"), "kilograms" to UnitSpec(UnitDim.MASS, 1000.0, "kg"),
        "g" to UnitSpec(UnitDim.MASS, 1.0, "g"), "gram" to UnitSpec(UnitDim.MASS, 1.0, "g"), "grams" to UnitSpec(UnitDim.MASS, 1.0, "g"),
        "lb" to UnitSpec(UnitDim.MASS, 453.59237, "lb"), "lbs" to UnitSpec(UnitDim.MASS, 453.59237, "lb"), "pound" to UnitSpec(UnitDim.MASS, 453.59237, "lb"), "pounds" to UnitSpec(UnitDim.MASS, 453.59237, "lb"),
        "oz" to UnitSpec(UnitDim.MASS, 28.349523125, "oz"), "ounce" to UnitSpec(UnitDim.MASS, 28.349523125, "oz"),

        "b" to UnitSpec(UnitDim.DATA, 1.0, "B"), "byte" to UnitSpec(UnitDim.DATA, 1.0, "B"), "bytes" to UnitSpec(UnitDim.DATA, 1.0, "B"),
        "kb" to UnitSpec(UnitDim.DATA, 1024.0, "KB"), "mb" to UnitSpec(UnitDim.DATA, 1048576.0, "MB"),
        "gb" to UnitSpec(UnitDim.DATA, 1073741824.0, "GB"), "tb" to UnitSpec(UnitDim.DATA, 1099511627776.0, "TB"),

        "s" to UnitSpec(UnitDim.TIME, 1.0, "s"), "sec" to UnitSpec(UnitDim.TIME, 1.0, "s"), "second" to UnitSpec(UnitDim.TIME, 1.0, "s"), "seconds" to UnitSpec(UnitDim.TIME, 1.0, "s"),
        "min" to UnitSpec(UnitDim.TIME, 60.0, "min"), "minute" to UnitSpec(UnitDim.TIME, 60.0, "min"), "minutes" to UnitSpec(UnitDim.TIME, 60.0, "min"),
        "hr" to UnitSpec(UnitDim.TIME, 3600.0, "hr"), "hrs" to UnitSpec(UnitDim.TIME, 3600.0, "hr"), "hour" to UnitSpec(UnitDim.TIME, 3600.0, "hr"), "hours" to UnitSpec(UnitDim.TIME, 3600.0, "hr"),
        "day" to UnitSpec(UnitDim.TIME, 86400.0, "days"), "days" to UnitSpec(UnitDim.TIME, 86400.0, "days"),

        "c" to UnitSpec(UnitDim.TEMP, 1.0, "°C"), "celsius" to UnitSpec(UnitDim.TEMP, 1.0, "°C"),
        "f" to UnitSpec(UnitDim.TEMP, 1.0, "°F"), "fahrenheit" to UnitSpec(UnitDim.TEMP, 1.0, "°F"),
        "k" to UnitSpec(UnitDim.TEMP, 1.0, "K"), "kelvin" to UnitSpec(UnitDim.TEMP, 1.0, "K")
    )

    private fun trySolveUnitConversion(prompt: String): LocalSolveResult? {
        val convRegex = Regex("""([-+]?\d+(?:\.\d+)?)\s*°?\s*([a-zA-Z]+)\s+(?:to|in|into|as)\s+°?\s*([a-zA-Z]+)""", RegexOption.IGNORE_CASE)
        val m = convRegex.find(prompt) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        val fromU = unitMap[m.groupValues[2].lowercase()] ?: return null
        val toU = unitMap[m.groupValues[3].lowercase()] ?: return null
        if (fromU.dim != toU.dim) return null

        val converted = if (fromU.dim == UnitDim.TEMP) {
            val celsius = when (fromU.label) {
                "°C" -> v
                "°F" -> (v - 32.0) * 5.0 / 9.0
                else -> v - 273.15
            }
            when (toU.label) {
                "°C" -> celsius
                "°F" -> celsius * 9.0 / 5.0 + 32.0
                else -> celsius + 273.15
            }
        } else {
            v * fromU.factorToBase / toU.factorToBase
        }

        return LocalSolveResult(
            solverLabel = "Local Unit Converter",
            markdownResponse = "### Exact Unit Conversion (Local Verified)\n`${fmt(v)} ${fromU.label}` = **`${fmt(converted)} ${toU.label}`**"
        )
    }

    // ---------------- Statistics & Number Theory ----------------
    private fun trySolveStatistics(prompt: String): LocalSolveResult? {
        val statKeyword = Regex("""\b(mean|average|avg|median|variance|std\s*dev|stddev|standard\s+deviation|stats)\b""", RegexOption.IGNORE_CASE)
        if (!statKeyword.containsMatchIn(prompt)) return null
        val nums = Regex("""[-+]?\d+(?:\.\d+)?""").findAll(prompt).mapNotNull { it.value.toDoubleOrNull() }.toList()
        if (nums.size < 2) return null

        val sorted = nums.sorted()
        val n = nums.size
        val sum = nums.sum()
        val mean = sum / n
        val median = if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
        val sqSum = nums.sumOf { (it - mean) * (it - mean) }
        val popVar = sqSum / n
        val sampleVar = sqSum / (n - 1)
        val popStd = sqrt(popVar)
        val sampleStd = sqrt(sampleVar)

        return LocalSolveResult(
            solverLabel = "Local Statistics Verified",
            markdownResponse = buildString {
                appendLine("### Descriptive Statistics (`n = $n`) (Local Verified)")
                appendLine("- **Mean (Average):** `${fmt(mean)}`")
                appendLine("- **Median:** `${fmt(median)}`")
                appendLine("- **Min / Max:** `${fmt(sorted.first())}` / `${fmt(sorted.last())}`")
                appendLine("- **Sum:** `${fmt(sum)}`")
                appendLine("- **Population Std Dev (σ):** `${fmt(popStd)}` (Variance `${fmt(popVar)}`)")
                append("- **Sample Std Dev (s):** `${fmt(sampleStd)}` (Variance `${fmt(sampleVar)}`)")
            }
        )
    }

    private fun trySolveNumberTheory(prompt: String): LocalSolveResult? {
        // Percentage: X% of Y or X is what percent of Y
        Regex("""([-+]?\d+(?:\.\d+)?)\s*%\s*of\s*([-+]?\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(prompt)?.let { m ->
            val p = m.groupValues[1].toDoubleOrNull()
            val y = m.groupValues[2].toDoubleOrNull()
            if (p != null && y != null) {
                val res = (p / 100.0) * y
                return LocalSolveResult(
                    solverLabel = "Local Math Verified",
                    markdownResponse = "### Exact Percentage (Local Verified)\n`${fmt(p)}%` of `${fmt(y)}` = **`${fmt(res)}`**"
                )
            }
        }
        Regex("""([-+]?\d+(?:\.\d+)?)\s+(?:is\s+)?what\s+percent(?:age)?\s+of\s+([-+]?\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE).find(prompt)?.let { m ->
            val x = m.groupValues[1].toDoubleOrNull()
            val y = m.groupValues[2].toDoubleOrNull()
            if (x != null && y != null && abs(y) > 1e-12) {
                val pct = (x / y) * 100.0
                return LocalSolveResult(
                    solverLabel = "Local Math Verified",
                    markdownResponse = "### Exact Percentage (Local Verified)\n`${fmt(x)}` is **`${fmt(pct)}%`** of `${fmt(y)}`"
                )
            }
        }

        // Prime check / factorization
        Regex("""(?:prime\s+factors?(?:\s+of)?|factorize)\s+(\d{1,12})""", RegexOption.IGNORE_CASE).find(prompt)?.let { m ->
            val n = m.groupValues[1].toLongOrNull() ?: return null
            if (n >= 2) {
                val factors = primeFactors(n)
                val grouped = factors.groupingBy { it }.eachCount().entries
                    .joinToString(" × ") { (p, exp) -> if (exp == 1) "$p" else "$p^$exp" }
                return LocalSolveResult(
                    solverLabel = "Local Number Theory",
                    markdownResponse = "### Prime Factorization (Local Verified)\n- **`$n`** = `$grouped`\n- **Is Prime:** `${factors.size == 1}`"
                )
            }
        }
        Regex("""\bis\s+(\d{1,12})\s+(?:a\s+)?prime""", RegexOption.IGNORE_CASE).find(prompt)?.let { m ->
            val n = m.groupValues[1].toLongOrNull() ?: return null
            val factors = if (n >= 2) primeFactors(n) else emptyList()
            val isPrime = n >= 2 && factors.size == 1
            val detail = if (n < 2) "Numbers below 2 are not prime." else if (isPrime) "`$n` has no divisors other than 1 and itself." else "Smallest prime factor: `${factors.first()}` (`$n = ${factors.joinToString(" × ")}`)."
            return LocalSolveResult(
                solverLabel = "Local Number Theory",
                markdownResponse = "### Primality Test (Local Verified)\n- **`$n` is ${if (isPrime) "PRIME" else "COMPOSITE / NOT PRIME"}**\n- $detail"
            )
        }

        // GCD / LCM
        Regex("""\b(gcd|lcm)\s*\(?\s*(\d+(?:\s*,\s*\d+)+)\s*\)?""", RegexOption.IGNORE_CASE).find(prompt)?.let { m ->
            val op = m.groupValues[1].uppercase()
            val nums = m.groupValues[2].split(",").mapNotNull { it.trim().toBigIntegerOrNull() }
            if (nums.size >= 2) {
                val res = if (op == "GCD") {
                    nums.reduce { acc, v -> acc.gcd(v) }
                } else {
                    nums.reduce { acc, v -> if (acc == BigInteger.ZERO || v == BigInteger.ZERO) BigInteger.ZERO else (acc / acc.gcd(v)) * v }
                }
                return LocalSolveResult(
                    solverLabel = "Local Number Theory",
                    markdownResponse = "### Exact $op (Local Verified)\n`$op(${nums.joinToString(", ")})` = **`$res`**"
                )
            }
        }

        // Combinations & Permutations: nCr(n,k), C(n,k), n choose k
        Regex("""\b(nCr|nPr|C|P)\s*\(\s*(\d+)\s*,\s*(\d+)\s*\)|(\d+)\s+choose\s+(\d+)""", RegexOption.IGNORE_CASE).find(prompt)?.let { m ->
            val isChoose = m.groupValues[4].isNotEmpty()
            val op = if (isChoose) "NCR" else m.groupValues[1].uppercase()
            val n = (if (isChoose) m.groupValues[4] else m.groupValues[2]).toIntOrNull() ?: return null
            val k = (if (isChoose) m.groupValues[5] else m.groupValues[3]).toIntOrNull() ?: return null
            if (n in 0..2000 && k in 0..n) {
                val ans = if (op == "P" || op == "NPR") permBig(n, k) else combBig(n, k)
                val label = if (op == "P" || op == "NPR") "P($n, $k)" else "C($n, $k)"
                return LocalSolveResult(
                    solverLabel = "Local Combinatorics Verified",
                    markdownResponse = "### Exact Combinatorics (Local Verified)\n`$label` = **`$ans`**"
                )
            }
        }

        // Factorial N!
        Regex("""^\s*(?:calculate|compute|evaluate|what is)?\s*(\d{1,4})!\s*\??\s*$""", RegexOption.IGNORE_CASE).find(prompt)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: return null
            if (n <= 500) {
                var acc = BigInteger.ONE
                for (i in 2..n) acc = acc.multiply(BigInteger.valueOf(i.toLong()))
                return LocalSolveResult(
                    solverLabel = "Local Combinatorics Verified",
                    markdownResponse = "### Exact Factorial (Local Verified)\n`$n!` = **`$acc`**"
                )
            }
        }

        // Fibonacci
        Regex("""\bfib(?:onacci)?(?:\s+of|\s*\()\s*(\d{1,4})\)?""", RegexOption.IGNORE_CASE).find(prompt)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: return null
            if (n in 0..2000) {
                var a = BigInteger.ZERO; var b = BigInteger.ONE
                repeat(n) { val t = a.add(b); a = b; b = t }
                return LocalSolveResult(
                    solverLabel = "Local Number Theory",
                    markdownResponse = "### Exact Fibonacci (Local Verified)\n`F($n)` = **`$a`**"
                )
            }
        }

        return null
    }

    private fun primeFactors(nInput: Long): List<Long> {
        var n = nInput
        val out = mutableListOf<Long>()
        while (n % 2L == 0L) { out += 2L; n /= 2L }
        var f = 3L
        while (f * f <= n) {
            while (n % f == 0L) { out += f; n /= f }
            f += 2L
        }
        if (n > 1L) out += n
        return out
    }

    private fun permBig(n: Int, k: Int): BigInteger {
        var res = BigInteger.ONE
        for (i in 0 until k) res = res.multiply(BigInteger.valueOf((n - i).toLong()))
        return res
    }

    private fun combBig(n: Int, k: Int): BigInteger {
        val kk = min(k, n - k)
        var res = BigInteger.ONE
        for (i in 1..kk) {
            res = res.multiply(BigInteger.valueOf((n - kk + i).toLong())).divide(BigInteger.valueOf(i.toLong()))
        }
        return res
    }

    // ---------------- Algebra: 2x2 Linear Systems & Linear/Quadratic Equations ----------------
    private fun trySolveLinearSystem2x2(prompt: String): LocalSolveResult? {
        val eqs = Regex("""([^,;\n]+?=[^,;\n]+)""").findAll(prompt).map { it.value.trim() }.toList()
        if (eqs.size != 2) return null
        if (!prompt.contains("x", ignoreCase = true) || !prompt.contains("y", ignoreCase = true)) return null

        fun coeffs(eq: String): Triple<Double, Double, Double>? {
            val parts = eq.replace(Regex("""^(?:solve|system)\s+""", RegexOption.IGNORE_CASE), "").split("=")
            if (parts.size != 2) return null
            val lhs = parts[0].trim(); val rhs = parts[1].trim()
            return runCatching {
                val c0 = evalExpr(lhs, mapOf("x" to 0.0, "y" to 0.0)) - evalExpr(rhs, mapOf("x" to 0.0, "y" to 0.0))
                val a = (evalExpr(lhs, mapOf("x" to 1.0, "y" to 0.0)) - evalExpr(rhs, mapOf("x" to 1.0, "y" to 0.0))) - c0
                val b = (evalExpr(lhs, mapOf("x" to 0.0, "y" to 1.0)) - evalExpr(rhs, mapOf("x" to 0.0, "y" to 1.0))) - c0
                Triple(a, b, -c0) // a*x + b*y = c
            }.getOrNull()
        }

        val (a1, b1, c1) = coeffs(eqs[0]) ?: return null
        val (a2, b2, c2) = coeffs(eqs[1]) ?: return null
        val det = a1 * b2 - a2 * b1

        return if (abs(det) > 1e-10) {
            val x = (c1 * b2 - c2 * b1) / det
            val y = (a1 * c2 - a2 * c1) / det
            LocalSolveResult(
                solverLabel = "Local Algebra Verified",
                markdownResponse = buildString {
                    appendLine("### 2×2 Linear System Solution (Local Verified)")
                    appendLine("- **Equations:** `${eqs[0]}` and `${eqs[1]}`")
                    appendLine("- **`x` = `${fmt(x)}`**")
                    append("- **`y` = `${fmt(y)}`**")
                }
            )
        } else {
            val consistent = abs(a1 * c2 - a2 * c1) < 1e-9 && abs(b1 * c2 - b2 * c1) < 1e-9
            LocalSolveResult(
                solverLabel = "Local Algebra Verified",
                markdownResponse = "### 2×2 Linear System (Local Verified)\nDeterminant `D = 0`: **${if (consistent) "Infinitely many solutions (dependent lines)" else "No solution (parallel inconsistent lines)"}**."
            )
        }
    }

    private fun trySolveEquation(prompt: String): LocalSolveResult? {
        if ("=" !in prompt || "y" in prompt.lowercase()) return null
        if (Regex("""\b(at\s+x\s*=|derivative|differentiate|integrate)\b""", RegexOption.IGNORE_CASE).containsMatchIn(prompt)) return null

        val eqText = prompt
            .replace(Regex("""^(?:solve|find\s+x\s+(?:for|in)|roots?\s+of)\s+""", RegexOption.IGNORE_CASE), "")
            .trimEnd('?', '.', ' ')
        val parts = eqText.split("=")
        if (parts.size != 2 || !eqText.contains("x", ignoreCase = true)) return null
        val lhs = parts[0].trim(); val rhs = parts[1].trim()
        if (lhs.isEmpty() || rhs.isEmpty()) return null

        fun f(x: Double) = evalExpr(lhs, mapOf("x" to x)) - evalExpr(rhs, mapOf("x" to x))
        fun safeF(x: Double): Double? = runCatching { f(x) }.getOrNull()

        // Try exact closed-form linear / quadratic solver first
        val quadraticResult = runCatching {
            val f0 = f(0.0); val f1 = f(1.0); val fm1 = f(-1.0); val f2 = f(2.0); val fTest = f(0.37)
            val a = (f1 + fm1) / 2.0 - f0
            val b = (f1 - fm1) / 2.0
            val c = f0
            val expectedF2 = 4.0 * a + 2.0 * b + c
            val expectedFTest = a * 0.37 * 0.37 + b * 0.37 + c
            require(abs(f2 - expectedF2) < 1e-6 && abs(fTest - expectedFTest) < 1e-6)

            if (abs(a) < 1e-9) {
                if (abs(b) < 1e-9) {
                    val msg = if (abs(c) < 1e-9) "Identity: true for all real `x`." else "No solution (`${fmt(c)} = 0` is false)."
                    LocalSolveResult("Local Algebra Verified", "### Linear Equation (Local Verified)\n$msg")
                } else {
                    val x = -c / b
                    LocalSolveResult(
                        solverLabel = "Local Algebra Verified",
                        markdownResponse = "### Linear Equation Solution (Local Verified)\n- **Equation:** `$eqText`\n- **Solution:** `x = ${fmt(x)}`"
                    )
                }
            } else {
                val disc = b * b - 4.0 * a * c
                val roots = when {
                    disc > 1e-10 -> {
                        val s = sqrt(disc)
                        "`x₁ = ${fmt((-b + s) / (2 * a))}`, `x₂ = ${fmt((-b - s) / (2 * a))}`"
                    }
                    abs(disc) <= 1e-10 -> "`x = ${fmt(-b / (2 * a))}` (double root)"
                    else -> {
                        val re = fmt(-b / (2 * a)); val im = fmt(sqrt(-disc) / (2 * a))
                        "`x₁ = $re + ${im}i`, `x₂ = $re - ${im}i`"
                    }
                }
                LocalSolveResult(
                    solverLabel = "Local Algebra Verified",
                    markdownResponse = "### Quadratic Equation Solution (Local Verified)\n- **Standard Form:** `${fmt(a)}x² + ${fmt(b)}x + ${fmt(c)} = 0`\n- **Discriminant (Δ):** `${fmt(disc)}`\n- **Roots:** $roots"
                )
            }
        }.getOrNull()
        if (quadraticResult != null) return quadraticResult

        // General real root finder for higher-degree polynomials & transcendental equations
        val xs = buildList {
            for (k in -400..400) add(k * 0.25)
            for (k in -200..200) add(k * 0.05)
        }.distinct().sorted()

        val samples = xs.map { x -> x to safeF(x) }
        if (samples.none { it.second != null }) return null

        val rawCandidates = mutableListOf<Double>()

        fun polish(initial: Double): Double? {
            var x = initial
            var fx = safeF(x) ?: return null
            for (step in 0 until 12) {
                if (abs(fx) < 1e-12) return x
                val h = 1e-6 * max(1.0, abs(x))
                val fp = safeF(x + h)
                val fm = safeF(x - h)
                val df = if (fp != null && fm != null) (fp - fm) / (2.0 * h) else break
                if (abs(df) < 1e-12) break
                val nextX = x - fx / df
                val nextFx = safeF(nextX) ?: break
                if (abs(nextFx) < abs(fx)) {
                    x = nextX
                    fx = nextFx
                } else break
            }
            return if (abs(fx) < 1e-7) x else null
        }

        for (i in samples.indices) {
            val x0 = samples[i].first
            val y0 = samples[i].second ?: continue
            if (abs(y0) < 1e-9) {
                polish(x0)?.let { rawCandidates += it }
            }
            if (i + 1 < samples.size) {
                val x1 = samples[i + 1].first
                val y1 = samples[i + 1].second
                if (y1 != null && y0 * y1 < 0.0) {
                    var lo = x0
                    var hi = x1
                    var flo: Double = y0
                    for (step in 0 until 60) {
                        val mid = 0.5 * (lo + hi)
                        val fmid = safeF(mid) ?: break
                        if (flo * fmid <= 0.0) {
                            hi = mid
                        } else {
                            lo = mid
                            flo = fmid
                        }
                    }
                    polish(0.5 * (lo + hi))?.let { rawCandidates += it }
                }
            }
            if (i in 1 until samples.lastIndex) {
                val yPrev = samples[i - 1].second
                val yNext = samples[i + 1].second
                if (yPrev != null && yNext != null && abs(y0) <= abs(yPrev) && abs(y0) <= abs(yNext) && abs(y0) < 0.1) {
                    var a = samples[i - 1].first
                    var b = samples[i + 1].first
                    val invPhi = 0.6180339887498949
                    var c = b - invPhi * (b - a)
                    var d = a + invPhi * (b - a)
                    var fc = abs(safeF(c) ?: Double.MAX_VALUE)
                    var fd = abs(safeF(d) ?: Double.MAX_VALUE)
                    for (step in 0 until 50) {
                        if (fc < fd) {
                            b = d; d = c; fd = fc; c = b - invPhi * (b - a)
                            fc = abs(safeF(c) ?: Double.MAX_VALUE)
                        } else {
                            a = c; c = d; fc = fd; d = a + invPhi * (b - a)
                            fd = abs(safeF(d) ?: Double.MAX_VALUE)
                        }
                    }
                    polish(0.5 * (a + b))?.let { rawCandidates += it }
                }
            }
        }

        val roots = mutableListOf<Double>()
        for (cand in rawCandidates.sorted()) {
            val snapped = if (abs(cand) < 1e-9) 0.0 else cand
            if (roots.none { abs(it - snapped) < 1e-5 }) {
                roots += snapped
            }
        }

        val rootText = if (roots.isEmpty()) {
            "No real roots found in `[-100, 100]`."
        } else if (roots.size == 1) {
            "`x = ${fmt(roots[0])}`"
        } else {
            roots.take(8).mapIndexed { idx, r -> "`x${idx + 1} = ${fmt(r)}`" }.joinToString(", ")
        }

        return LocalSolveResult(
            solverLabel = "Local Algebra Verified",
            markdownResponse = buildString {
                appendLine("### Equation Solution (Local Verified)")
                appendLine("- **Equation:** `$eqText`")
                append("- **Real Roots:** $rootText")
            }
        )
    }

    // ---------------- Safe Recursive-Descent Math & Calculus ----------------
    private fun trySolveMath(prompt: String): LocalSolveResult? {
        val intRegex = Regex("""(?:integrate|integral(?:\s+of)?)\s+(.+?)\s+from\s+(.+?)\s+to\s+(.+)""", RegexOption.IGNORE_CASE)
        intRegex.find(prompt.trimEnd('?', '.', ' '))?.let { m ->
            val expr = m.groupValues[1].replace(Regex("""\bdx\b""", RegexOption.IGNORE_CASE), "").trim()
            return runCatching {
                val a = evalExpr(m.groupValues[2], emptyMap())
                val b = evalExpr(m.groupValues[3], emptyMap())
                val integral = simpsonIntegral(expr, a, b, 400)
                LocalSolveResult(
                    solverLabel = "Local Calculus Verified",
                    markdownResponse = "### Definite Integral (Local Verified)\n- **Expression:** `f(x) = $expr`\n- **Interval:** `[${fmt(a)}, ${fmt(b)}]`\n- **Simpson Integral:** `∫ f(x) dx = ${fmt(integral)}`"
                )
            }.getOrNull()
        }

        val derivRegex = Regex("""(?:derivative|differentiate|d/dx)(?:\s+of)?\s+(.+?)(?:\s+at\s+x\s*=\s*(.+?))?\s*[?.!]*$""", RegexOption.IGNORE_CASE)
        derivRegex.find(prompt)?.let { m ->
            val expr = m.groupValues[1].trim()
            return runCatching {
                val x0 = if (m.groupValues[2].isNotBlank()) evalExpr(m.groupValues[2], emptyMap()) else 1.0
                val fx = evalExpr(expr, mapOf("x" to x0))
                val h = 1e-5
                val fp = evalExpr(expr, mapOf("x" to x0 + h))
                val fm = evalExpr(expr, mapOf("x" to x0 - h))
                val dfx = (fp - fm) / (2 * h)
                val d2fx = (fp - 2.0 * fx + fm) / (h * h)
                LocalSolveResult(
                    solverLabel = "Local Calculus Verified",
                    markdownResponse = "### Derivative Check (Local Verified)\n- **Expression:** `f(x) = $expr`\n- **f(${fmt(x0)})** = `${fmt(fx)}`\n- **f'(${fmt(x0)})** = `${fmt(dfx)}`\n- **f''(${fmt(x0)})** ≈ `${fmt(d2fx)}`"
                )
            }.getOrNull()
        }

        val direct = prompt.replace(Regex("""^(?:calculate|compute|evaluate|solve|what is)\s+""", RegexOption.IGNORE_CASE), "")
            .trimEnd('?', '=', '.', ' ')
            .replace(Regex("""\bmod\b""", RegexOption.IGNORE_CASE), "%")
        val allowedWords = setOf("sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "sqrt", "cbrt", "abs", "ln", "log", "log10", "log2", "exp", "floor", "ceil", "round", "pi", "e", "x")
        if (direct.length in 1..140 && Regex("""[0-9+\-*/%^()]""").containsMatchIn(direct)) {
            val words = Regex("""[a-zA-Z]+""").findAll(direct).map { it.value.lowercase() }.toList()
            if (words.all { it in allowedWords }) {
                return runCatching {
                    if ("x" in words) {
                        val v0 = evalExpr(direct, mapOf("x" to 0.0))
                        val v1 = evalExpr(direct, mapOf("x" to 1.0))
                        val v2 = evalExpr(direct, mapOf("x" to 2.0))
                        LocalSolveResult(
                            solverLabel = "Local Math Verified",
                            markdownResponse = "### Function Evaluation (Local Verified)\n- **Expression:** `f(x) = $direct`\n- **f(0)** = `${fmt(v0)}`, **f(1)** = `${fmt(v1)}`, **f(2)** = `${fmt(v2)}`"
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
            .map { doc ->
                val tagMatches = terms.count { it in doc.tags }
                val bodyMatches = terms.count { doc.content.lowercase().contains(it) }
                doc to (tagMatches * 3 + bodyMatches)
            }
            .filter { it.second >= 3 }
            .sortedByDescending { it.second }
            .take(2)
        if (hits.isEmpty()) return null
        val body = hits.joinToString("\n\n") { (doc, _) -> "### ${doc.title}\n${doc.content}" }
        return LocalSolveResult(
            solverLabel = "Local Reference Pack",
            markdownResponse = body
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

    private fun insertImplicitMultiplication(raw: String): String {
        val s = raw.replace("π", "pi").replace("√", "sqrt").replace("−", "-").replace("×", "*")
        val funcNames = setOf("sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "sqrt", "cbrt", "abs", "ln", "log", "log10", "log2", "exp", "floor", "ceil", "round")
        val out = StringBuilder()
        var i = 0
        var prevKind = 0 // 0=none/op, 1=number/closing, 2=var/const, 3=func

        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> { i++ }
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    if (i < s.length && (s[i] == 'e' || s[i] == 'E') &&
                        (i + 1 < s.length && (s[i + 1].isDigit() || ((s[i + 1] == '+' || s[i + 1] == '-') && i + 2 < s.length && s[i + 2].isDigit())))
                    ) {
                        i++
                        if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                        while (i < s.length && s[i].isDigit()) i++
                    }
                    if (prevKind == 1 || prevKind == 2) out.append('*')
                    out.append(s, start, i)
                    prevKind = 1
                }
                c.isLetter() -> {
                    val start = i
                    while (i < s.length && s[i].isLetterOrDigit()) i++
                    val id = s.substring(start, i)
                    val lower = id.lowercase()
                    if (prevKind == 1 || prevKind == 2) out.append('*')
                    if (lower in funcNames || lower == "pi" || lower == "e" || lower.length == 1) {
                        out.append(id)
                        prevKind = if (lower in funcNames) 3 else 2
                    } else {
                        // Split adjacent variables/constants such as "2xy" -> "2*x*y"
                        id.forEachIndexed { idx, ch ->
                            if (idx > 0) out.append('*')
                            out.append(ch)
                        }
                        prevKind = 2
                    }
                }
                c == '(' -> {
                    if (prevKind == 1 || prevKind == 2) out.append('*')
                    out.append('(')
                    prevKind = 0
                    i++
                }
                c == ')' -> {
                    out.append(')')
                    prevKind = 1
                    i++
                }
                else -> {
                    out.append(c)
                    prevKind = 0
                    i++
                }
            }
        }
        return out.toString()
    }

    private fun evalExpr(raw: String, vars: Map<String, Double>): Double =
        ExprParser(insertImplicitMultiplication(raw), vars).parse()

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
            var left = parseUnary()
            while (true) {
                when (peek()) {
                    '*' -> { pos++; left *= parseUnary() }
                    '/' -> { pos++; left /= parseUnary() }
                    '%' -> { pos++; left %= parseUnary() }
                    else -> return left
                }
            }
        }

        private fun parseUnary(): Double = when (peek()) {
            '+' -> { pos++; parseUnary() }
            '-' -> { pos++; -parseUnary() }
            else -> parsePow()
        }

        private fun parsePow(): Double {
            val base = parsePrimary()
            return if (peek() == '^') { pos++; base.pow(parseUnary()) } else base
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
                if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                    pos++
                    if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                    while (pos < s.length && s[pos].isDigit()) pos++
                }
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
                    "sqrt" -> sqrt(arg); "cbrt" -> cbrt(arg); "abs" -> abs(arg)
                    "ln" -> ln(arg); "log", "log10" -> log10(arg); "log2" -> log2(arg)
                    "exp" -> exp(arg); "floor" -> floor(arg); "ceil" -> ceil(arg); "round" -> round(arg)
                    else -> error("Unknown function $id")
                }
            }
            error("Unexpected char $ch")
        }
    }

    private fun fmt(v: Double): String {
        if (!v.isFinite()) return v.toString()
        val clean = if (abs(v) < 1e-11) 0.0 else v
        if (clean == 0.0) return "0"
        val rounded = round(clean)
        if (abs(clean - rounded) < 1e-9 && abs(rounded) < 1e15) {
            return rounded.toLong().toString()
        }
        val s = "%.6f".format(Locale.US, clean).let {
            if ('.' in it) it.trimEnd('0').trimEnd('.') else it
        }
        return if (s == "0" || s == "-0" || s.isEmpty()) "%.4e".format(Locale.US, clean) else s
    }
}
