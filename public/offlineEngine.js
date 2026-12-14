(() => {
  'use strict';

  const VAULT_KEY_STORAGE = 'dev_ai_vault_aes256_jwk_v1';
  const VAULT_DOCS_STORAGE = 'dev_ai_vault_docs_v1';
  const VAULT_PACKS_STORAGE = 'dev_ai_vault_packs_v1';

  const BUILTIN_PACKS = {
    quantum: {
      id: 'quantum',
      title: 'Quantum Computing Reference Pack',
      badge: 'QC',
      docs: [
        {
          id: 'pack_qc_gates',
          title: 'Single & Multi-Qubit Quantum Gates',
          content:
            'Hadamard gate H = (1/sqrt(2))[[1,1],[1,-1]] maps |0> to |+> = (|0>+|1>)/sqrt(2) and |1> to |-> = (|0>-|1>)/sqrt(2). ' +
            'Pauli gates: X (bit flip), Y = [[0,-i],[i,0]], Z (phase flip). Phase gates: S = diag(1, i), T = diag(1, exp(i*pi/4)). ' +
            'Rotations: RX(theta)=exp(-i*theta*X/2), RY(theta)=exp(-i*theta*Y/2), RZ(theta)=exp(-i*theta*Z/2). ' +
            'CNOT (CX) flips target qubit when control is |1>, creating entanglement when preceded by H on control. ' +
            'CZ applies a -1 phase to |11>. Clifford+T forms a universal fault-tolerant gate set.'
        },
        {
          id: 'pack_qc_entanglement',
          title: 'Bell States, GHZ States & Entanglement Entropy',
          content:
            'The four maximally entangled 2-qubit Bell states are |Phi+>=(|00>+|11>)/sqrt(2), |Phi->=(|00>-|11>)/sqrt(2), ' +
            '|Psi+>=(|01>+|10>)/sqrt(2), and |Psi->=(|01>-|10>)/sqrt(2). Prepare |Phi+> with H on q0 then CNOT(0,1). ' +
            'An n-qubit GHZ state (|0...0>+|1...1>)/sqrt(2) is prepared by H on q0 followed by cascading CNOT(0,1), CNOT(1,2), ..., CNOT(n-2,n-1). ' +
            'Bipartite von Neumann entanglement entropy S(rho_A) = -Tr(rho_A log2 rho_A) equals 1.0 ebit for both Bell and GHZ states across a 1:(n-1) cut, and 0 for product states.'
        },
        {
          id: 'pack_qc_algorithms',
          title: 'Quantum Algorithms: QFT, Grover & Shor',
          content:
            'Quantum Fourier Transform (QFT) maps |j> to (1/sqrt(N)) sum_k exp(2*pi*i*j*k/N)|k> using O(n^2) Hadamard and controlled-phase gates. ' +
            'Grover search finds a marked item in an unstructured database of size N in O(sqrt(N)) oracle queries (optimal quadratic speedup) via alternating phase oracle and diffusion operator. ' +
            'Shor algorithm factors N-bit integers in O(n^3) gates using modular exponentiation and QFT-based quantum period finding, breaking RSA and finite-field/elliptic-curve Diffie-Hellman.'
        },
        {
          id: 'pack_qc_qec',
          title: 'Quantum Error Correction & Surface Codes',
          content:
            'No-cloning prevents direct copying of unknown quantum states; error correction encodes logical qubits into entangled stabilizer subspaces. ' +
            'The 3-qubit bit-flip code detects single X errors using Z0Z1 and Z1Z2 syndromes. Shor 9-qubit and Steane 7-qubit [[7,1,3]] codes correct arbitrary single-qubit Pauli errors. ' +
            'Surface codes arrange data and ancilla qubits on a 2D lattice with weight-4 X and Z stabilizers, offering a high fault-tolerance threshold (~1%) with nearest-neighbor connectivity.'
        }
      ]
    },
    pqc: {
      id: 'pqc',
      title: 'Post-Quantum Cryptography Pack',
      badge: 'PQC',
      docs: [
        {
          id: 'pack_pqc_nist',
          title: 'NIST Post-Quantum Standards (FIPS 203, 204, 205)',
          content:
            'NIST standardized three primary post-quantum algorithms in 2024: FIPS 203 ML-KEM (derived from CRYSTALS-Kyber) for key encapsulation based on Module-LWE; ' +
            'FIPS 204 ML-DSA (derived from CRYSTALS-Dilithium) for digital signatures based on Module-LWE and Module-SIS; ' +
            'and FIPS 205 SLH-DSA (derived from SPHINCS+) for stateless hash-based signatures relying solely on collision/preimage resistance of SHA-2 or SHAKE.'
        },
        {
          id: 'pack_pqc_symmetric',
          title: 'Quantum Impact on AES, SHA & Hybrid Key Exchange',
          content:
            'Grover algorithm gives at most a quadratic speedup against brute-force key search, reducing AES-128 security to ~64 quantum bits and AES-256 to ~128 quantum bits. ' +
            'Therefore AES-256-GCM and SHA-384/SHA-512 remain quantum-resistant. ' +
            'Best practice for transit encryption is hybrid key exchange combining X25519 with ML-KEM-768 (X25519MLKEM768) to defend against Harvest-Now-Decrypt-Later (HNDL) threats.'
        },
        {
          id: 'pack_pqc_lattices',
          title: 'Learning With Errors (LWE) & Lattice Security',
          content:
            'Learning With Errors (LWE) asks an adversary to distinguish (A, A*s + e mod q) from uniform random samples where e is small discrete Gaussian/binomial noise. ' +
            'Worst-case shortest vector problems (GapSVP, SIVP) reduce to average-case LWE. Module-LWE operates over polynomial rings R_q = Z_q[X]/(X^256+1), enabling fast Number Theoretic Transform (NTT) multiplication and compact keys.'
        }
      ]
    }
  };

  // ---------------- Safe Recursive-Descent Math Evaluator (Zero eval) ----------------
  const MATH_FUNCS = {
    sin: Math.sin, cos: Math.cos, tan: Math.tan,
    asin: Math.asin, acos: Math.acos, atan: Math.atan,
    sinh: Math.sinh, cosh: Math.cosh, tanh: Math.tanh,
    sqrt: Math.sqrt, abs: Math.abs,
    ln: Math.log, log: Math.log10 ? Math.log10 : (v) => Math.log(v) / Math.LN10,
    log2: Math.log2 ? Math.log2 : (v) => Math.log(v) / Math.LN2,
    exp: Math.exp, floor: Math.floor, ceil: Math.ceil, round: Math.round
  };

  function tokenizeExpr(expr) {
    const tokens = [];
    let i = 0;
    const s = String(expr || '').replace(/\u03C0/g, 'pi').replace(/\u221A/g, 'sqrt').replace(/\u2212/g, '-').trim();
    if (!s || s.length > 260) throw new Error('Expression empty or too long');
    while (i < s.length) {
      const ch = s[i];
      if (/\s/.test(ch)) { i++; continue; }
      if (/[0-9.]/.test(ch)) {
        let num = '';
        while (i < s.length && /[0-9.eE]/.test(s[i])) {
          if ((s[i] === 'e' || s[i] === 'E') && i + 1 < s.length && (s[i + 1] === '+' || s[i + 1] === '-')) {
            num += s[i] + s[i + 1]; i += 2; continue;
          }
          num += s[i++];
        }
        const val = Number(num);
        if (!Number.isFinite(val)) throw new Error('Invalid number: ' + num);
        tokens.push({ type: 'num', value: val });
        continue;
      }
      if (/[a-zA-Z_]/.test(ch)) {
        let id = '';
        while (i < s.length && /[a-zA-Z0-9_]/.test(s[i])) id += s[i++];
        tokens.push({ type: 'id', value: id.toLowerCase() });
        continue;
      }
      if ('+-*/^(),'.includes(ch)) {
        tokens.push({ type: 'op', value: ch });
        i++;
        continue;
      }
      throw new Error('Unexpected character: ' + ch);
    }
    const expanded = [];
    for (let k = 0; k < tokens.length; k++) {
      const cur = tokens[k];
      const prev = expanded[expanded.length - 1];
      if (prev) {
        const prevIsVal = prev.type === 'num' || (prev.type === 'op' && prev.value === ')') ||
          (prev.type === 'id' && !MATH_FUNCS[prev.value]);
        const curStartsVal = cur.type === 'id' || (cur.type === 'op' && cur.value === '(');
        if (prevIsVal && curStartsVal) expanded.push({ type: 'op', value: '*' });
      }
      expanded.push(cur);
    }
    return expanded;
  }

  function evaluateExpression(expr, vars) {
    const tokens = tokenizeExpr(expr);
    let pos = 0;
    const peek = () => tokens[pos];
    const consume = () => tokens[pos++];

    function parseAdd() {
      let left = parseMul();
      while (peek() && peek().type === 'op' && (peek().value === '+' || peek().value === '-')) {
        const op = consume().value;
        const right = parseMul();
        left = op === '+' ? left + right : left - right;
      }
      return left;
    }

    function parseMul() {
      let left = parsePow();
      while (peek() && peek().type === 'op' && (peek().value === '*' || peek().value === '/')) {
        const op = consume().value;
        const right = parsePow();
        left = op === '*' ? left * right : left / right;
      }
      return left;
    }

    function parsePow() {
      let base = parseUnary();
      if (peek() && peek().type === 'op' && peek().value === '^') {
        consume();
        const exp = parsePow();
        return Math.pow(base, exp);
      }
      return base;
    }

    function parseUnary() {
      if (peek() && peek().type === 'op' && (peek().value === '+' || peek().value === '-')) {
        const op = consume().value;
        const val = parseUnary();
        return op === '-' ? -val : val;
      }
      return parsePrimary();
    }

    function parsePrimary() {
      const tok = peek();
      if (!tok) throw new Error('Unexpected end of expression');
      if (tok.type === 'num') { consume(); return tok.value; }
      if (tok.type === 'id') {
        consume();
        if (tok.value === 'pi') return Math.PI;
        if (tok.value === 'e') return Math.E;
        if (vars && Object.prototype.hasOwnProperty.call(vars, tok.value)) return vars[tok.value];
        if (MATH_FUNCS[tok.value]) {
          if (!peek() || peek().value !== '(') throw new Error('Expected ( after ' + tok.value);
          consume();
          const arg = parseAdd();
          if (!peek() || peek().value !== ')') throw new Error('Missing )');
          consume();
          return MATH_FUNCS[tok.value](arg);
        }
        throw new Error('Unknown identifier: ' + tok.value);
      }
      if (tok.type === 'op' && tok.value === '(') {
        consume();
        const val = parseAdd();
        if (!peek() || peek().value !== ')') throw new Error('Missing )');
        consume();
        return val;
      }
      throw new Error('Unexpected token: ' + tok.value);
    }

    const result = parseAdd();
    if (pos !== tokens.length) throw new Error('Trailing expression tokens');
    return result;
  }

  function simpsonIntegral(expr, a, b, steps) {
    const n = steps % 2 === 0 ? steps : steps + 1;
    const h = (b - a) / n;
    let sum = evaluateExpression(expr, { x: a }) + evaluateExpression(expr, { x: b });
    for (let i = 1; i < n; i++) {
      const y = evaluateExpression(expr, { x: a + i * h });
      sum += (i % 2 === 0 ? 2 : 4) * y;
    }
    return (h / 3) * sum;
  }

  function buildMathArtifact(expr, options) {
    const opts = options || {};
    const hasX = /\bx\b/i.test(expr);
    const xMin = Number.isFinite(opts.xMin) ? opts.xMin : -6;
    const xMax = Number.isFinite(opts.xMax) ? opts.xMax : 6;
    const xAt = Number.isFinite(opts.xAt) ? opts.xAt : (hasX ? 0 : null);

    let value = null;
    let derivative = null;
    let integral = null;
    const points = [];

    if (!hasX) {
      value = evaluateExpression(expr, {});
    } else {
      if (xAt !== null) {
        value = evaluateExpression(expr, { x: xAt });
        const h = 1e-5;
        const yp = evaluateExpression(expr, { x: xAt + h });
        const ym = evaluateExpression(expr, { x: xAt - h });
        if (Number.isFinite(yp) && Number.isFinite(ym)) {
          derivative = (yp - ym) / (2 * h);
        }
      }
      if (opts.computeIntegral && Number.isFinite(opts.intA) && Number.isFinite(opts.intB)) {
        integral = {
          a: opts.intA,
          b: opts.intB,
          value: simpsonIntegral(expr, opts.intA, opts.intB, 120)
        };
      }
      const samples = 96;
      for (let i = 0; i <= samples; i++) {
        const x = xMin + ((xMax - xMin) * i) / samples;
        try {
          const y = evaluateExpression(expr, { x });
          if (Number.isFinite(y) && Math.abs(y) < 1e6) {
            points.push({ x: Number(x.toFixed(4)), y: Number(y.toFixed(4)) });
          }
        } catch (_) {
          // skip discontinuities
        }
      }
    }

    return {
      type: 'math',
      expression: expr,
      hasVariableX: hasX,
      xAt,
      value: Number.isFinite(value) ? Number(value.toFixed(8)) : null,
      derivative: Number.isFinite(derivative) ? Number(derivative.toFixed(6)) : null,
      integral: integral && Number.isFinite(integral.value)
        ? { a: integral.a, b: integral.b, value: Number(integral.value.toFixed(6)) }
        : null,
      xMin,
      xMax,
      points
    };
  }

  // ---------------- Exact 2x2 & 3x3 Matrix Algebra ----------------
  function r4(v) {
    const n = Math.abs(v) < 1e-10 ? 0 : v;
    return Number(n.toFixed(4));
  }

  function solveMatrix(mat) {
    if (!Array.isArray(mat) || mat.length < 2 || mat.length > 3) {
      throw new Error('Only 2x2 and 3x3 numeric matrices are supported locally');
    }
    const n = mat.length;
    for (const row of mat) {
      if (!Array.isArray(row) || row.length !== n || row.some((v) => !Number.isFinite(Number(v)))) {
        throw new Error('Matrix must be square 2x2 or 3x3 with numeric entries');
      }
    }
    const M = mat.map((r) => r.map(Number));
    const trace = M.reduce((acc, r, i) => acc + r[i], 0);
    let determinant = 0;
    let inverse = null;
    let eigenvalues = [];

    if (n === 2) {
      const [[a, b], [c, d]] = M;
      determinant = a * d - b * c;
      if (Math.abs(determinant) > 1e-10) {
        inverse = [
          [r4(d / determinant), r4(-b / determinant)],
          [r4(-c / determinant), r4(a / determinant)]
        ];
      }
      const disc = trace * trace - 4 * determinant;
      if (disc >= -1e-10) {
        const s = Math.sqrt(Math.max(0, disc));
        eigenvalues = [String(r4((trace + s) / 2)), String(r4((trace - s) / 2))];
      } else {
        const re = r4(trace / 2);
        const im = r4(Math.sqrt(-disc) / 2);
        eigenvalues = [`${re} + ${im}i`, `${re} - ${im}i`];
      }
    } else {
      const [[a, b, c], [d, e, f], [g, h, i]] = M;
      const c00 = e * i - f * h;
      const c01 = -(d * i - f * g);
      const c02 = d * h - e * g;
      const c10 = -(b * i - c * h);
      const c11 = a * i - c * g;
      const c12 = -(a * h - b * g);
      const c20 = b * f - c * e;
      const c21 = -(a * f - c * d);
      const c22 = a * e - b * d;
      determinant = a * c00 + b * c01 + c * c02;
      if (Math.abs(determinant) > 1e-10) {
        inverse = [
          [r4(c00 / determinant), r4(c10 / determinant), r4(c20 / determinant)],
          [r4(c01 / determinant), r4(c11 / determinant), r4(c21 / determinant)],
          [r4(c02 / determinant), r4(c12 / determinant), r4(c22 / determinant)]
        ];
      }
      // Characteristic polynomial: lambda^3 - p1*lambda^2 + p2*lambda - det = 0
      const p1 = trace;
      const p2 = (a * e - b * d) + (a * i - c * g) + (e * i - f * h);
      const p3 = determinant;
      const p = p2 - (p1 * p1) / 3;
      const q = (-2 * p1 * p1 * p1) / 27 + (p1 * p2) / 3 - p3;
      const disc = (q * q) / 4 + (p * p * p) / 27;
      const shift = p1 / 3;
      if (disc > 1e-10) {
        const s = Math.sqrt(disc);
        const u = Math.cbrt(-q / 2 + s);
        const v = Math.cbrt(-q / 2 - s);
        const realRoot = r4(u + v + shift);
        const re = r4(-(u + v) / 2 + shift);
        const im = r4(Math.abs(((u - v) * Math.sqrt(3)) / 2));
        eigenvalues = [String(realRoot), `${re} + ${im}i`, `${re} - ${im}i`];
      } else {
        const r = Math.sqrt(Math.max(0, (-p * p * p) / 27));
        const phi = r < 1e-12 ? 0 : Math.acos(Math.max(-1, Math.min(1, -q / (2 * r))));
        const m = 2 * Math.cbrt(r);
        eigenvalues = [0, 1, 2].map((k) =>
          String(r4(m * Math.cos((phi + 2 * Math.PI * k) / 3) + shift))
        );
      }
    }

    return {
      type: 'matrix',
      rows: n,
      cols: n,
      matrix: M,
      determinant: r4(determinant),
      trace: r4(trace),
      eigenvalues,
      inverse
    };
  }

  // ---------------- Exact 1-6 Qubit Quantum Statevector Simulator ----------------
  function simulateQuantumCircuit(numQubits, gates) {
    const n = Math.max(1, Math.min(6, Math.floor(numQubits || 2)));
    const dim = 1 << n;
    const re = new Float64Array(dim);
    const im = new Float64Array(dim);
    re[0] = 1;

    const apply1 = (q, u00r, u00i, u01r, u01i, u10r, u10i, u11r, u11i) => {
      const bit = 1 << (n - 1 - q);
      for (let i = 0; i < dim; i++) {
        if ((i & bit) !== 0) continue;
        const j = i | bit;
        const aR = re[i], aI = im[i];
        const bR = re[j], bI = im[j];
        re[i] = u00r * aR - u00i * aI + u01r * bR - u01i * bI;
        im[i] = u00r * aI + u00i * aR + u01r * bI + u01i * bR;
        re[j] = u10r * aR - u10i * aI + u11r * bR - u11i * bI;
        im[j] = u10r * aI + u10i * aR + u11r * bI + u11i * bR;
      }
    };

    const normalizedGates = [];
    const invSqrt2 = Math.SQRT1_2;

    for (const g of gates || []) {
      const name = String(g.gate || '').toUpperCase();
      const target = Number(g.target);
      const control = g.control !== undefined && g.control !== null ? Number(g.control) : null;
      const angle = Number.isFinite(Number(g.angle)) ? Number(g.angle) : Math.PI / 2;

      if (!Number.isInteger(target) || target < 0 || target >= n) continue;

      if (name === 'H') {
        apply1(target, invSqrt2, 0, invSqrt2, 0, invSqrt2, 0, -invSqrt2, 0);
        normalizedGates.push({ gate: 'H', target });
      } else if (name === 'X') {
        apply1(target, 0, 0, 1, 0, 1, 0, 0, 0);
        normalizedGates.push({ gate: 'X', target });
      } else if (name === 'Y') {
        apply1(target, 0, 0, 0, -1, 0, 1, 0, 0);
        normalizedGates.push({ gate: 'Y', target });
      } else if (name === 'Z') {
        apply1(target, 1, 0, 0, 0, 0, 0, -1, 0);
        normalizedGates.push({ gate: 'Z', target });
      } else if (name === 'S') {
        apply1(target, 1, 0, 0, 0, 0, 0, 0, 1);
        normalizedGates.push({ gate: 'S', target });
      } else if (name === 'T') {
        apply1(target, 1, 0, 0, 0, 0, 0, invSqrt2, invSqrt2);
        normalizedGates.push({ gate: 'T', target });
      } else if (name === 'RX') {
        const c = Math.cos(angle / 2), s = Math.sin(angle / 2);
        apply1(target, c, 0, 0, -s, 0, -s, c, 0);
        normalizedGates.push({ gate: 'RX', target, angle: r4(angle) });
      } else if (name === 'RY') {
        const c = Math.cos(angle / 2), s = Math.sin(angle / 2);
        apply1(target, c, 0, -s, 0, s, 0, c, 0);
        normalizedGates.push({ gate: 'RY', target, angle: r4(angle) });
      } else if (name === 'RZ') {
        const c = Math.cos(angle / 2), s = Math.sin(angle / 2);
        apply1(target, c, -s, 0, 0, 0, 0, c, s);
        normalizedGates.push({ gate: 'RZ', target, angle: r4(angle) });
      } else if ((name === 'CNOT' || name === 'CX') && Number.isInteger(control) && control >= 0 && control < n && control !== target) {
        const cBit = 1 << (n - 1 - control);
        const tBit = 1 << (n - 1 - target);
        for (let i = 0; i < dim; i++) {
          if ((i & cBit) !== 0 && (i & tBit) === 0) {
            const j = i | tBit;
            const tr = re[i], ti = im[i];
            re[i] = re[j]; im[i] = im[j];
            re[j] = tr; im[j] = ti;
          }
        }
        normalizedGates.push({ gate: 'CNOT', control, target });
      } else if (name === 'CZ' && Number.isInteger(control) && control >= 0 && control < n && control !== target) {
        const cBit = 1 << (n - 1 - control);
        const tBit = 1 << (n - 1 - target);
        for (let i = 0; i < dim; i++) {
          if ((i & cBit) !== 0 && (i & tBit) !== 0) {
            re[i] = -re[i]; im[i] = -im[i];
          }
        }
        normalizedGates.push({ gate: 'CZ', control, target });
      } else if (name === 'SWAP' && Number.isInteger(control) && control >= 0 && control < n && control !== target) {
        const aBit = 1 << (n - 1 - control);
        const bBit = 1 << (n - 1 - target);
        for (let i = 0; i < dim; i++) {
          const hasA = (i & aBit) !== 0;
          const hasB = (i & bBit) !== 0;
          if (hasA && !hasB) {
            const j = (i ^ aBit) | bBit;
            const tr = re[i], ti = im[i];
            re[i] = re[j]; im[i] = im[j];
            re[j] = tr; im[j] = ti;
          }
        }
        normalizedGates.push({ gate: 'SWAP', control, target });
      }
    }

    let norm = 0;
    const states = [];
    const ketParts = [];
    for (let i = 0; i < dim; i++) {
      const p = re[i] * re[i] + im[i] * im[i];
      norm += p;
      const basis = i.toString(2).padStart(n, '0');
      if (p > 1e-8) {
        states.push({ state: `|${basis}⟩`, probability: Number(p.toFixed(6)), re: r4(re[i]), im: r4(im[i]) });
        const aR = r4(re[i]), aI = r4(im[i]);
        let ampStr = '';
        if (Math.abs(aI) < 1e-4) ampStr = `${aR}`;
        else if (Math.abs(aR) < 1e-4) ampStr = `${aI}i`;
        else ampStr = `(${aR}${aI >= 0 ? '+' : ''}${aI}i)`;
        ketParts.push(`${ampStr}|${basis}⟩`);
      }
    }
    states.sort((a, b) => b.probability - a.probability);

    // Bipartite entanglement entropy of qubit 0 vs rest (reduced 2x2 density matrix rho_0)
    let entropy = 0;
    if (n >= 2) {
      let r00 = 0, r11 = 0, r01r = 0, r01i = 0;
      const half = 1 << (n - 1);
      for (let rest = 0; rest < half; rest++) {
        const i0 = rest;
        const i1 = half | rest;
        r00 += re[i0] * re[i0] + im[i0] * im[i0];
        r11 += re[i1] * re[i1] + im[i1] * im[i1];
        r01r += re[i0] * re[i1] + im[i0] * im[i1];
        r01i += im[i0] * re[i1] - re[i0] * im[i1];
      }
      const det = r00 * r11 - (r01r * r01r + r01i * r01i);
      const tr = r00 + r11;
      const disc = Math.sqrt(Math.max(0, tr * tr - 4 * det));
      const l1 = Math.max(0, (tr + disc) / 2);
      const l2 = Math.max(0, (tr - disc) / 2);
      if (l1 > 1e-12) entropy -= l1 * Math.log2(l1);
      if (l2 > 1e-12) entropy -= l2 * Math.log2(l2);
    }

    return {
      type: 'quantum',
      numQubits: n,
      gates: normalizedGates,
      ket: ketParts.slice(0, 8).join(' + ') + (ketParts.length > 8 ? ' + …' : ''),
      probabilities: states.slice(0, 8),
      entanglementEntropy: Number(Math.max(0, entropy).toFixed(4)),
      norm: Number(norm.toFixed(6))
    };
  }

  function parseQuantumPrompt(prompt) {
    const p = prompt.trim();
    const explicitGates = [];
    const gatePattern = /\b(CNOT|CX|CZ|SWAP|RX|RY|RZ|H|X|Y|Z|S|T)(?:\(([^)]+)\))?\s*(?:q)?(\d)(?:\s*(?:,|->|\s)\s*(?:q)?(\d))?/gi;
    let m;
    let maxQ = 0;
    while ((m = gatePattern.exec(p)) !== null) {
      const g = m[1].toUpperCase();
      const angleExpr = m[2];
      const q1 = Number(m[3]);
      const q2 = m[4] !== undefined ? Number(m[4]) : null;
      if (g === 'CNOT' || g === 'CX' || g === 'CZ' || g === 'SWAP') {
        if (q2 === null) continue;
        explicitGates.push({ gate: g === 'CX' ? 'CNOT' : g, control: q1, target: q2 });
        maxQ = Math.max(maxQ, q1, q2);
      } else {
        let angle;
        if (angleExpr) {
          try { angle = evaluateExpression(angleExpr, {}); } catch (_) { angle = Math.PI / 2; }
        }
        explicitGates.push({ gate: g, target: q1, angle });
        maxQ = Math.max(maxQ, q1);
      }
    }
    if (explicitGates.length >= 1 && /\b(qubit|circuit|gate|cnot|cx|cz|hadamard|rx|ry|rz|simulate|ket|statevector|entangle|\bH\s+\d)\b/i.test(p)) {
      return { numQubits: Math.min(6, maxQ + 1), gates: explicitGates, label: 'Custom Quantum Circuit' };
    }
    if (/\bghz\b/i.test(p)) {
      const nMatch = p.match(/(\d)\s*[- ]?\s*qubit/i) || p.match(/ghz\s*(\d)/i);
      const n = Math.max(2, Math.min(6, nMatch ? Number(nMatch[1]) : 3));
      const gates = [{ gate: 'H', target: 0 }];
      for (let i = 0; i < n - 1; i++) gates.push({ gate: 'CNOT', control: i, target: i + 1 });
      return { numQubits: n, gates, label: `${n}-Qubit GHZ State` };
    }
    if (/\bbell\b/i.test(p) && /\b(state|circuit|pair|entangle|phi|psi|simulate|derive)\b/i.test(p)) {
      const gates = [{ gate: 'H', target: 0 }, { gate: 'CNOT', control: 0, target: 1 }];
      if (/phi[-−]|minus/i.test(p)) gates.unshift({ gate: 'X', target: 0 });
      if (/psi/i.test(p)) gates.push({ gate: 'X', target: 1 });
      return { numQubits: 2, gates, label: '2-Qubit Bell State' };
    }
    if (/\bqft\b/i.test(p)) {
      const gates = [
        { gate: 'H', target: 0 },
        { gate: 'CZ', control: 1, target: 0 },
        { gate: 'H', target: 1 },
        { gate: 'SWAP', control: 0, target: 1 }
      ];
      return { numQubits: 2, gates, label: '2-Qubit QFT Circuit' };
    }
    return null;
  }

  // ---------------- AES-256-GCM Encrypted Knowledge Vault & BM25 RAG ----------------
  function bytesToBase64(bytes) {
    let bin = '';
    for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
    return btoa(bin);
  }

  function base64ToBytes(b64) {
    const bin = atob(b64);
    const arr = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
    return arr;
  }

  async function getOrCreateVaultKey() {
    if (!window.crypto || !window.crypto.subtle) return null;
    try {
      const stored = localStorage.getItem(VAULT_KEY_STORAGE);
      if (stored) {
        const jwk = JSON.parse(stored);
        return await crypto.subtle.importKey('jwk', jwk, { name: 'AES-GCM', length: 256 }, true, ['encrypt', 'decrypt']);
      }
      const key = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, true, ['encrypt', 'decrypt']);
      const jwk = await crypto.subtle.exportKey('jwk', key);
      localStorage.setItem(VAULT_KEY_STORAGE, JSON.stringify(jwk));
      return key;
    } catch (_) {
      return null;
    }
  }

  async function encryptText(plain) {
    const key = await getOrCreateVaultKey();
    if (!key) return { enc: false, data: plain };
    const iv = crypto.getRandomValues(new Uint8Array(12));
    const encoded = new TextEncoder().encode(plain);
    const cipherBuf = await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, encoded);
    return {
      enc: true,
      alg: 'AES-256-GCM',
      iv: bytesToBase64(iv),
      data: bytesToBase64(new Uint8Array(cipherBuf))
    };
  }

  async function decryptText(record) {
    if (!record || !record.enc) return record ? String(record.data || '') : '';
    const key = await getOrCreateVaultKey();
    if (!key) return '';
    try {
      const iv = base64ToBytes(record.iv);
      const cipher = base64ToBytes(record.data);
      const plainBuf = await crypto.subtle.decrypt({ name: 'AES-GCM', iv }, key, cipher);
      return new TextDecoder().decode(plainBuf);
    } catch (_) {
      return '';
    }
  }

  function loadRawVaultDocs() {
    try {
      const raw = localStorage.getItem(VAULT_DOCS_STORAGE);
      const arr = raw ? JSON.parse(raw) : [];
      return Array.isArray(arr) ? arr : [];
    } catch (_) {
      return [];
    }
  }

  function saveRawVaultDocs(docs) {
    localStorage.setItem(VAULT_DOCS_STORAGE, JSON.stringify(docs));
  }

  function getPackSettings() {
    try {
      const raw = localStorage.getItem(VAULT_PACKS_STORAGE);
      const parsed = raw ? JSON.parse(raw) : {};
      return {
        quantum: parsed.quantum !== false,
        pqc: parsed.pqc !== false
      };
    } catch (_) {
      return { quantum: true, pqc: true };
    }
  }

  function setPackEnabled(packId, enabled) {
    const cur = getPackSettings();
    cur[packId] = Boolean(enabled);
    localStorage.setItem(VAULT_PACKS_STORAGE, JSON.stringify(cur));
    return cur;
  }

  async function addVaultDocument(title, text) {
    const cleanTitle = String(title || 'Note').trim().slice(0, 80);
    const cleanText = String(text || '').trim().slice(0, 120000);
    if (!cleanText) throw new Error('Document is empty');
    const payload = await encryptText(cleanText);
    const docs = loadRawVaultDocs();
    const doc = {
      id: 'vdoc_' + Date.now() + '_' + Math.random().toString(36).slice(2, 6),
      title: cleanTitle,
      sizeBytes: cleanText.length,
      encrypted: Boolean(payload.enc),
      createdAt: Date.now(),
      payload
    };
    docs.unshift(doc);
    saveRawVaultDocs(docs);
    return { id: doc.id, title: doc.title, sizeBytes: doc.sizeBytes, encrypted: doc.encrypted };
  }

  function listVaultDocuments() {
    return loadRawVaultDocs().map((d) => ({
      id: d.id,
      title: d.title,
      sizeBytes: d.sizeBytes || 0,
      encrypted: Boolean(d.encrypted),
      createdAt: d.createdAt || 0
    }));
  }

  function deleteVaultDocument(id) {
    const next = loadRawVaultDocs().filter((d) => d.id !== id);
    saveRawVaultDocs(next);
  }

  function tokenizeTerms(text) {
    return String(text || '')
      .toLowerCase()
      .replace(/[^a-z0-9_+]+/g, ' ')
      .split(/\s+/)
      .filter((w) => w.length >= 2 && !STOPWORDS.has(w));
  }

  const STOPWORDS = new Set([
    'the', 'is', 'are', 'was', 'were', 'be', 'been', 'to', 'of', 'and', 'in', 'that', 'have', 'it',
    'for', 'not', 'on', 'with', 'as', 'you', 'do', 'at', 'this', 'but', 'by', 'from', 'or', 'an',
    'what', 'how', 'why', 'when', 'where', 'can', 'could', 'would', 'should', 'explain', 'tell', 'me', 'about'
  ]);

  function chunkText(text, maxLen) {
    const paragraphs = String(text || '').split(/\n{2,}/).map((s) => s.trim()).filter(Boolean);
    const chunks = [];
    for (const para of paragraphs) {
      if (para.length <= maxLen) {
        chunks.push(para);
      } else {
        for (let i = 0; i < para.length; i += maxLen - 60) {
          chunks.push(para.slice(i, i + maxLen).trim());
        }
      }
    }
    return chunks;
  }

  async function searchLocalVault(query, topK) {
    const qTerms = tokenizeTerms(query);
    if (!qTerms.length) return [];

    const corpus = [];
    const packs = getPackSettings();
    if (packs.quantum) {
      for (const d of BUILTIN_PACKS.quantum.docs) {
        for (const chunk of chunkText(d.content, 520)) {
          corpus.push({ sourceTitle: d.title, origin: 'Quantum Reference Pack', text: chunk });
        }
      }
    }
    if (packs.pqc) {
      for (const d of BUILTIN_PACKS.pqc.docs) {
        for (const chunk of chunkText(d.content, 520)) {
          corpus.push({ sourceTitle: d.title, origin: 'Post-Quantum Crypto Pack', text: chunk });
        }
      }
    }

    const rawDocs = loadRawVaultDocs();
    for (const doc of rawDocs) {
      const plain = await decryptText(doc.payload);
      if (!plain) continue;
      for (const chunk of chunkText(plain, 520)) {
        corpus.push({ sourceTitle: doc.title, origin: doc.encrypted ? 'AES-256 Vault Note' : 'Local Note', text: chunk });
      }
    }

    if (!corpus.length) return [];

    // BM25 ranking
    const docsTokens = corpus.map((c) => tokenizeTerms(c.sourceTitle + ' ' + c.text));
    const avgLen = docsTokens.reduce((a, t) => a + t.length, 0) / docsTokens.length || 1;
    const df = {};
    for (const tokens of docsTokens) {
      const uniq = new Set(tokens);
      for (const t of uniq) df[t] = (df[t] || 0) + 1;
    }

    const k1 = 1.4;
    const b = 0.75;
    const N = corpus.length;
    const scored = corpus.map((item, idx) => {
      const tokens = docsTokens[idx];
      const tf = {};
      for (const t of tokens) tf[t] = (tf[t] || 0) + 1;
      let score = 0;
      for (const q of qTerms) {
        const freq = tf[q] || 0;
        if (!freq) continue;
        const idf = Math.log(1 + (N - (df[q] || 0) + 0.5) / ((df[q] || 0) + 0.5));
        score += idf * ((freq * (k1 + 1)) / (freq + k1 * (1 - b + b * (tokens.length / avgLen))));
      }
      return { ...item, score };
    });

    return scored.filter((s) => s.score > 0.25).sort((a, b) => b.score - a.score).slice(0, topK || 3);
  }

  // ---------------- Unified Offline Solver ----------------
  function extractMatrixFromPrompt(prompt) {
    const match = prompt.match(/\[\s*\[[\d\s.,eE+-]+\](?:\s*,\s*\[[\d\s.,eE+-]+\])+\s*\]/);
    if (!match) return null;
    try {
      const parsed = JSON.parse(match[0]);
      if (Array.isArray(parsed) && parsed.length >= 2 && parsed.length <= 3) return parsed;
    } catch (_) {
      return null;
    }
    return null;
  }

  function extractMathFromPrompt(prompt) {
    const p = prompt.trim();
    // Integral: integrate <expr> from <a> to <b>
    const intMatch = p.match(/(?:integrate|integral(?:\s+of)?)\s+(.+?)\s+from\s+([-+]?[\d.pi/]+)\s+to\s+([-+]?[\d.pi/]+)/i);
    if (intMatch) {
      const expr = intMatch[1].replace(/\bdx\b/gi, '').trim();
      const a = evaluateExpression(intMatch[2], {});
      const b = evaluateExpression(intMatch[3], {});
      return { expr, opts: { computeIntegral: true, intA: a, intB: b, xMin: Math.min(a, b) - 1, xMax: Math.max(a, b) + 1 } };
    }
    // Derivative: derivative of <expr> at x = <val>
    const derivMatch = p.match(/(?:derivative|differentiate|d\/dx)(?:\s+of)?\s+(.+?)(?:\s+at\s+x\s*=\s*([-+]?[\d.pi/]+))?$/i);
    if (derivMatch) {
      const expr = derivMatch[1].trim();
      const xAt = derivMatch[2] ? evaluateExpression(derivMatch[2], {}) : 1;
      return { expr, opts: { xAt, xMin: xAt - 5, xMax: xAt + 5 } };
    }
    // Plot: plot <expr> [from a to b]
    const plotMatch = p.match(/(?:plot|graph|draw)\s+(?:f\(x\)\s*=\s*|y\s*=\s*)?(.+?)(?:\s+from\s+([-+]?[\d.pi/]+)\s+to\s+([-+]?[\d.pi/]+))?$/i);
    if (plotMatch) {
      const expr = plotMatch[1].trim();
      const xMin = plotMatch[2] ? evaluateExpression(plotMatch[2], {}) : -6;
      const xMax = plotMatch[3] ? evaluateExpression(plotMatch[3], {}) : 6;
      return { expr, opts: { xMin, xMax, xAt: 0 } };
    }
    // Direct math expression or "calculate/solve/evaluate <expr>"
    const direct = p.replace(/^(?:calculate|compute|evaluate|solve|what is)\s+/i, '').replace(/[=?]+$/, '').trim();
    if (/^[0-9xX+\-*/^().\s,a-zA-Z\u03C0\u221A\u2212]+$/.test(direct) && /[0-9+\-*/^()]/.test(direct) && direct.length <= 120) {
      // Avoid matching normal English sentences with numbers
      const words = direct.match(/[a-zA-Z]+/g) || [];
      const allowed = new Set([...Object.keys(MATH_FUNCS), 'x', 'pi', 'e']);
      if (words.every((w) => allowed.has(w.toLowerCase()))) {
        return { expr: direct.replace(/X/g, 'x'), opts: { xAt: 1, xMin: -6, xMax: 6 } };
      }
    }
    return null;
  }

  function tryDeterministicSolve(prompt) {
    const cleanPrompt = String(prompt || '').trim();
    const trace = [];
    const artifacts = [];

    // 1. Quantum circuit solver
    const qSpec = parseQuantumPrompt(cleanPrompt);
    if (qSpec) {
      trace.push(`[Offline Quantum Engine] Parsed ${qSpec.label} (${qSpec.numQubits} qubits, ${qSpec.gates.length} gates).`);
      const qRes = simulateQuantumCircuit(qSpec.numQubits, qSpec.gates);
      trace.push(`Simulated exact 2^${qRes.numQubits}-dim complex statevector. Norm = ${qRes.norm}, S(q0) = ${qRes.entanglementEntropy} ebits.`);
      artifacts.push(qRes);

      const probLines = qRes.probabilities
        .map((s) => `- \`${s.state}\`: **${(s.probability * 100).toFixed(2)}%** (amplitude \`${s.re}${s.im >= 0 ? '+' : ''}${s.im}i\`)`)
        .join('\n');

      return {
        text:
          `### ${qSpec.label} (Local Verified)\n` +
          `**Statevector:** \`|ψ⟩ = ${qRes.ket}\`\n\n` +
          `**Bipartite Entanglement Entropy:** \`S(ρ₀) = ${qRes.entanglementEntropy} ebits\` · **Norm:** \`${qRes.norm}\`\n\n` +
          `### Measurement Probabilities\n${probLines}`,
        thinkingTrace: trace.join('\n'),
        verifiedArtifacts: artifacts,
        sources: [],
        modelLabel: 'Local Verified Engine',
        isLocalOffline: true
      };
    }

    // 2. Matrix algebra solver
    const matrix = extractMatrixFromPrompt(cleanPrompt);
    if (matrix) {
      try {
        trace.push(`[Offline Matrix Engine] Parsed ${matrix.length}×${matrix.length} matrix.`);
        const mRes = solveMatrix(matrix);
        trace.push(`Computed det=${mRes.determinant}, tr=${mRes.trace}, eigenvalues=[${mRes.eigenvalues.join(', ')}].`);
        artifacts.push(mRes);

        const invText = mRes.inverse
          ? '```text\n' + mRes.inverse.map((r) => '[ ' + r.join(',  ') + ' ]').join('\n') + '\n```'
          : 'Singular matrix (determinant = 0, no inverse exists).';

        return {
          text:
            `### ${mRes.rows}×${mRes.cols} Matrix Analysis (Local Verified)\n` +
            `- **Determinant:** \`${mRes.determinant}\`\n` +
            `- **Trace:** \`${mRes.trace}\`\n` +
            `- **Eigenvalues:** \`${mRes.eigenvalues.join(', ')}\`\n\n` +
            `### Inverse Matrix\n${invText}`,
          thinkingTrace: trace.join('\n'),
          verifiedArtifacts: artifacts,
          sources: [],
          modelLabel: 'Local Verified Engine',
          isLocalOffline: true
        };
      } catch (e) {
        trace.push(`Matrix parser note: ${e.message}`);
      }
    }

    // 3. Math / Calculus / Function Plotting
    const mathSpec = extractMathFromPrompt(cleanPrompt);
    if (mathSpec) {
      try {
        trace.push(`[Offline Math Engine] Evaluating expression \`${mathSpec.expr}\` via safe recursive-descent parser.`);
        const mArt = buildMathArtifact(mathSpec.expr, mathSpec.opts);
        artifacts.push(mArt);
        const lines = [`### Verified Computation (\`${mArt.expression}\`)`];
        if (!mArt.hasVariableX && mArt.value !== null) {
          lines.push(`- **Exact Result:** \`${mArt.value}\``);
        } else {
          if (mArt.value !== null) lines.push(`- **f(${mArt.xAt})** = \`${mArt.value}\``);
          if (mArt.derivative !== null) lines.push(`- **f'(${mArt.xAt})** ≈ \`${mArt.derivative}\``);
          if (mArt.integral) lines.push(`- **∫[${mArt.integral.a}, ${mArt.integral.b}] f(x) dx** ≈ \`${mArt.integral.value}\``);
          lines.push(`- **2D Plot Domain:** \`[${mArt.xMin}, ${mArt.xMax}]\` (${mArt.points.length} verified points)`);
        }
        trace.push(`Generated ${mArt.points.length} plot samples with zero network calls.`);
        return {
          text: lines.join('\n'),
          thinkingTrace: trace.join('\n'),
          verifiedArtifacts: artifacts,
          sources: [],
          modelLabel: 'Local Verified Engine',
          isLocalOffline: true
        };
      } catch (e) {
        trace.push(`Math parser fallback: ${e.message}`);
      }
    }

    return null;
  }

  function tryInstantCasualReply(prompt, toneMode) {
    const p = String(prompt || '').trim().toLowerCase();
    if (/^(hi|hello|hey|yo|sup|good\s*(morning|afternoon|evening)|hola)[!.?\s]*$/.test(p)) {
      return toneMode === 'HYPER_FOCUS'
        ? 'Ready in Local Offline Mode. Enter a quantum circuit, matrix, integral, or load the Qwen2.5 Neural Engine above for open-ended reasoning.'
        : 'Hey! I’m running right here in Local Offline Mode. Ask me a math, matrix, or quantum question right away—or click **Load Local AI (~350 MB)** above to chat freely with the in-browser Qwen2.5 neural model.';
    }
    if (/^(how are you|how's it going|whats up|what's up)[!.?\s]*$/.test(p)) {
      return toneMode === 'HYPER_FOCUS'
        ? 'Operational (0 network calls). Deterministic solver and AES-256 RAG vault ready.'
        : 'Doing great and running completely privately in your browser! What would you like to explore or solve today?';
    }
    if (/^(thanks|thank you|thx|ty)[!.?\s]*$/.test(p)) {
      return 'You’re welcome! Let me know what you want to work on next.';
    }
    if (/^(who are you|what are you|who made you|who created you)[?.!\s]*$/.test(p)) {
      return 'I’m **Dev AI** (created by Mahaddev), running in Local Offline Mode with deterministic math/quantum verification, an AES-256-GCM encrypted note vault, and an optional in-browser Qwen2.5 neural engine.';
    }
    return null;
  }

  async function solveOffline(prompt, persona, toneMode) {
    const cleanPrompt = String(prompt || '').trim();
    const deterministic = tryDeterministicSolve(cleanPrompt);
    if (deterministic) return deterministic;

    const casual = tryInstantCasualReply(cleanPrompt, toneMode);
    if (casual) {
      return {
        text: casual,
        thinkingTrace: '',
        verifiedArtifacts: [],
        sources: [],
        modelLabel: 'Local Instant Engine',
        isLocalOffline: true
      };
    }

    const trace = [`[Offline Knowledge Vault] Running local BM25 search across encrypted vault notes & enabled reference packs (persona=${persona || 'GENERAL'}).`];
    const hits = await searchLocalVault(cleanPrompt, 3);
    if (hits.length) {
      trace.push(`Matched ${hits.length} local passages (top score ${hits[0].score.toFixed(2)}). Zero network traffic.`);
      const passages = hits
        .map((h, i) => `### ${i + 1}. ${h.sourceTitle} (${h.origin})\n${h.text}`)
        .join('\n\n');
      return {
        text:
          `Retrieved **${hits.length} verified local excerpt${hits.length > 1 ? 's' : ''}** from your Offline Knowledge Vault:\n\n` +
          passages,
        thinkingTrace: trace.join('\n'),
        verifiedArtifacts: [],
        sources: [],
        modelLabel: 'Local Vault RAG',
        isLocalOffline: true
      };
    }

    return {
      text:
        `Load the **Local Qwen2.5 Neural Engine (~350 MB)** in the bar above for open-ended offline conversations—or enter a quantum circuit, matrix, or math/calculus expression for instant local verification.`,
      thinkingTrace: trace.join('\n'),
      verifiedArtifacts: [],
      sources: [],
      modelLabel: 'Local Offline',
      isLocalOffline: true
    };
  }

  window.DevOfflineEngine = {
    evaluateExpression,
    buildMathArtifact,
    solveMatrix,
    simulateQuantumCircuit,
    addVaultDocument,
    listVaultDocuments,
    deleteVaultDocument,
    getPackSettings,
    setPackEnabled,
    searchLocalVault,
    tryDeterministicSolve,
    solveOffline
  };
})();
