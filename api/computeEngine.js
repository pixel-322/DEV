/**
 * Deterministic Scientific Compute Core (CommonJS)
 * Safe recursive-descent math/calculus/plotting, exact 2x2 & 3x3 linear algebra,
 * and exact multi-qubit quantum statevector simulation (zero eval).
 */

const CONSTANTS = {
  pi: Math.PI,
  e: Math.E,
  tau: Math.PI * 2
};

function factorial(n) {
  if (!Number.isFinite(n) || n < 0 || n > 170 || Math.floor(n) !== n) {
    throw new Error('Factorial requires a non-negative integer <= 170');
  }
  let res = 1;
  for (let i = 2; i <= n; i++) res *= i;
  return res;
}

const FUNCTIONS = {
  sin: Math.sin,
  cos: Math.cos,
  tan: Math.tan,
  asin: Math.asin,
  acos: Math.acos,
  atan: Math.atan,
  sinh: Math.sinh,
  cosh: Math.cosh,
  tanh: Math.tanh,
  sqrt: Math.sqrt,
  cbrt: Math.cbrt,
  abs: Math.abs,
  ln: Math.log,
  log: (x) => Math.log10(x),
  log2: Math.log2,
  exp: Math.exp,
  floor: Math.floor,
  ceil: Math.ceil,
  round: Math.round,
  fact: factorial
};

function tokenize(expr) {
  const tokens = [];
  const s = String(expr || '').trim();
  let i = 0;
  while (i < s.length) {
    const ch = s[i];
    if (/\s/.test(ch)) {
      i++;
      continue;
    }
    if (/[0-9.]/.test(ch)) {
      let num = '';
      while (i < s.length && /[0-9.eE]/.test(s[i])) {
        if ((s[i] === 'e' || s[i] === 'E') && i + 1 < s.length && (s[i + 1] === '+' || s[i + 1] === '-')) {
          num += s[i] + s[i + 1];
          i += 2;
        } else if ((s[i] === 'e' || s[i] === 'E') && !/[0-9]/.test(s[i + 1] || '')) {
          break;
        } else {
          num += s[i++];
        }
      }
      const val = Number(num);
      if (!Number.isFinite(val)) throw new Error(`Invalid number: ${num}`);
      tokens.push({ type: 'num', value: val });
      continue;
    }
    if (/[a-zA-Z_]/.test(ch)) {
      let id = '';
      while (i < s.length && /[a-zA-Z0-9_]/.test(s[i])) id += s[i++];
      tokens.push({ type: 'id', value: id.toLowerCase() });
      continue;
    }
    if ('+-*/^(),!'.includes(ch)) {
      tokens.push({ type: 'op', value: ch });
      i++;
      continue;
    }
    throw new Error(`Unsupported character: ${ch}`);
  }

  // Insert implicit multiplication (e.g., 2x, 3(x+1), (x)(x+1), 2sin(x))
  const out = [];
  for (let k = 0; k < tokens.length; k++) {
    const cur = tokens[k];
    const prev = out[out.length - 1];
    if (prev) {
      const prevIsVal = prev.type === 'num' || (prev.type === 'id' && !FUNCTIONS[prev.value]) || (prev.type === 'op' && (prev.value === ')' || prev.value === '!'));
      const curStartsVal = cur.type === 'id' || (cur.type === 'op' && cur.value === '(');
      if (prevIsVal && curStartsVal) {
        out.push({ type: 'op', value: '*' });
      }
    }
    out.push(cur);
  }
  return out;
}

function evaluateExpression(expr, vars = {}) {
  const tokens = tokenize(expr);
  let pos = 0;

  function peek() { return tokens[pos]; }
  function consume() { return tokens[pos++]; }

  function parseExpr() {
    let left = parseTerm();
    while (peek() && peek().type === 'op' && (peek().value === '+' || peek().value === '-')) {
      const op = consume().value;
      const right = parseTerm();
      left = op === '+' ? left + right : left - right;
    }
    return left;
  }

  function parseTerm() {
    let left = parseUnary();
    while (peek() && peek().type === 'op' && (peek().value === '*' || peek().value === '/')) {
      const op = consume().value;
      const right = parseUnary();
      if (op === '/' && right === 0) throw new Error('Division by zero');
      left = op === '*' ? left * right : left / right;
    }
    return left;
  }

  function parseUnary() {
    if (peek() && peek().type === 'op' && (peek().value === '+' || peek().value === '-')) {
      const op = consume().value;
      const val = parseUnary();
      return op === '-' ? -val : val;
    }
    return parsePower();
  }

  function parsePower() {
    let base = parsePostfix();
    if (peek() && peek().type === 'op' && peek().value === '^') {
      consume();
      const exp = parseUnary();
      base = Math.pow(base, exp);
    }
    return base;
  }

  function parsePostfix() {
    let val = parsePrimary();
    while (peek() && peek().type === 'op' && peek().value === '!') {
      consume();
      val = factorial(val);
    }
    return val;
  }

  function parsePrimary() {
    const t = peek();
    if (!t) throw new Error('Unexpected end of expression');
    if (t.type === 'num') {
      consume();
      return t.value;
    }
    if (t.type === 'id') {
      consume();
      if (FUNCTIONS[t.value] && peek() && peek().type === 'op' && peek().value === '(') {
        consume(); // '('
        const arg = parseExpr();
        if (!peek() || peek().value !== ')') throw new Error(`Missing ')' after ${t.value}`);
        consume();
        return FUNCTIONS[t.value](arg);
      }
      if (Object.prototype.hasOwnProperty.call(vars, t.value)) return Number(vars[t.value]);
      if (Object.prototype.hasOwnProperty.call(CONSTANTS, t.value)) return CONSTANTS[t.value];
      throw new Error(`Unknown symbol: ${t.value}`);
    }
    if (t.type === 'op' && t.value === '(') {
      consume();
      const val = parseExpr();
      if (!peek() || peek().value !== ')') throw new Error("Missing closing ')'");
      consume();
      return val;
    }
    throw new Error(`Unexpected token: ${t.value}`);
  }

  const result = parseExpr();
  if (pos < tokens.length) throw new Error(`Unexpected token: ${tokens[pos].value}`);
  return result;
}

function numericalDerivative(expr, x0) {
  const h = 1e-5;
  const fPlus = evaluateExpression(expr, { x: x0 + h });
  const fMinus = evaluateExpression(expr, { x: x0 - h });
  return (fPlus - fMinus) / (2 * h);
}

function simpsonIntegral(expr, a, b, n = 200) {
  const steps = n % 2 === 0 ? n : n + 1;
  const h = (b - a) / steps;
  let sum = evaluateExpression(expr, { x: a }) + evaluateExpression(expr, { x: b });
  for (let i = 1; i < steps; i++) {
    const x = a + i * h;
    sum += (i % 2 === 0 ? 2 : 4) * evaluateExpression(expr, { x });
  }
  return (sum * h) / 3;
}

function evaluateMathAndPlot({ expression, xValue, xMin = -6, xMax = 6, integrateFrom, integrateTo }) {
  const expr = String(expression || '').trim();
  if (!expr) throw new Error('Expression is required');
  const hasX = /\bx\b/i.test(expr);
  const artifact = {
    type: 'math',
    kind: 'math_plot',
    expression: expr,
    hasVariableX: hasX,
    xAt: null,
    value: null,
    derivative: null,
    integral: null,
    xMin: Number(xMin),
    xMax: Number(xMax),
    points: []
  };

  if (!hasX) {
    artifact.value = Number(evaluateExpression(expr).toPrecision(12));
  } else {
    const xEval = Number.isFinite(Number(xValue)) ? Number(xValue) : 0;
    try {
      artifact.value = Number(evaluateExpression(expr, { x: xEval }).toPrecision(10));
      artifact.derivative = Number(numericalDerivative(expr, xEval).toPrecision(8));
      artifact.xAt = xEval;
    } catch (_) {
      // point may be outside domain
    }
    const lo = Number.isFinite(Number(xMin)) ? Number(xMin) : -6;
    const hi = Number.isFinite(Number(xMax)) && Number(xMax) > lo ? Number(xMax) : lo + 12;
    artifact.xMin = lo;
    artifact.xMax = hi;
    const sampleCount = 84;
    for (let i = 0; i <= sampleCount; i++) {
      const x = lo + ((hi - lo) * i) / sampleCount;
      try {
        const y = evaluateExpression(expr, { x });
        if (Number.isFinite(y) && Math.abs(y) < 1e5) {
          artifact.points.push({ x: Number(x.toFixed(4)), y: Number(y.toFixed(4)) });
        }
      } catch (_) {
        // skip discontinuity
      }
    }
    if (Number.isFinite(Number(integrateFrom)) && Number.isFinite(Number(integrateTo))) {
      const a = Number(integrateFrom);
      const b = Number(integrateTo);
      artifact.integral = {
        a,
        b,
        value: Number(simpsonIntegral(expr, a, b).toPrecision(10))
      };
    }
  }
  return artifact;
}

function roundNum(v) {
  if (!Number.isFinite(v)) return 0;
  return Math.abs(v) < 1e-10 ? 0 : Number(v.toFixed(6));
}

function computeMatrixAlgebra({ matrix, operation = 'analyze' }) {
  if (!Array.isArray(matrix) || (matrix.length !== 2 && matrix.length !== 3)) {
    throw new Error('Matrix must be 2x2 or 3x3 numeric array');
  }
  const n = matrix.length;
  const m = matrix.map((row) => {
    if (!Array.isArray(row) || row.length !== n) throw new Error(`Expected ${n}x${n} square matrix`);
    return row.map((v) => {
      const num = Number(v);
      if (!Number.isFinite(num)) throw new Error('Matrix entries must be finite numbers');
      return num;
    });
  });

  let determinant = 0;
  let trace = 0;
  for (let i = 0; i < n; i++) trace += m[i][i];

  let inverse = null;
  const eigenvalues = [];

  if (n === 2) {
    const [[a, b], [c, d]] = m;
    determinant = a * d - b * c;
    if (Math.abs(determinant) > 1e-10) {
      inverse = [
        [roundNum(d / determinant), roundNum(-b / determinant)],
        [roundNum(-c / determinant), roundNum(a / determinant)]
      ];
    }
    const disc = trace * trace - 4 * determinant;
    if (disc >= 0) {
      const sq = Math.sqrt(disc);
      eigenvalues.push(`${roundNum((trace + sq) / 2)}`, `${roundNum((trace - sq) / 2)}`);
    } else {
      const re = roundNum(trace / 2);
      const im = roundNum(Math.sqrt(-disc) / 2);
      eigenvalues.push(`${re} + ${im}i`, `${re} - ${im}i`);
    }
  } else {
    const [[a, b, c], [d, e, f], [g, h, k]] = m;
    determinant =
      a * (e * k - f * h) -
      b * (d * k - f * g) +
      c * (d * h - e * g);

    if (Math.abs(determinant) > 1e-10) {
      const cof = [
        [e * k - f * h, -(d * k - f * g), d * h - e * g],
        [-(b * k - c * h), a * k - c * g, -(a * h - b * g)],
        [b * f - c * e, -(a * f - c * d), a * e - b * d]
      ];
      inverse = [0, 1, 2].map((r) => [0, 1, 2].map((col) => roundNum(cof[col][r] / determinant)));
    }

    // Characteristic polynomial: -λ³ + c2 λ² + c1 λ + c0 = 0 -> λ³ - trace·λ² + m2·λ - det = 0
    const m2 = (a * e - b * d) + (a * k - c * g) + (e * k - f * h);
    const p = m2 - (trace * trace) / 3;
    const q = (2 * trace * trace * trace) / 27 - (trace * m2) / 3 + determinant;
    const shift = trace / 3;
    const disc = (q * q) / 4 + (p * p * p) / 27;
    if (disc <= 1e-12) {
      const r = Math.sqrt(Math.max(0, -p / 3));
      const phi = r === 0 ? 0 : Math.acos(Math.max(-1, Math.min(1, -q / (2 * r * r * r))));
      for (let j = 0; j < 3; j++) {
        const root = 2 * r * Math.cos((phi + 2 * Math.PI * j) / 3) + shift;
        eigenvalues.push(`${roundNum(root)}`);
      }
    } else {
      const sq = Math.sqrt(disc);
      const u = Math.cbrt(-q / 2 + sq);
      const v = Math.cbrt(-q / 2 - sq);
      const realRoot = u + v + shift;
      const rePart = -(u + v) / 2 + shift;
      const imPart = ((u - v) * Math.sqrt(3)) / 2;
      eigenvalues.push(
        `${roundNum(realRoot)}`,
        `${roundNum(rePart)} + ${roundNum(Math.abs(imPart))}i`,
        `${roundNum(rePart)} - ${roundNum(Math.abs(imPart))}i`
      );
    }
  }

  return {
    type: 'matrix',
    kind: 'matrix',
    operation,
    rows: n,
    cols: n,
    size: n,
    matrix: m,
    determinant: roundNum(determinant),
    trace: roundNum(trace),
    eigenvalues,
    inverse
  };
}

// Complex helpers: [re, im]
const cAdd = (a, b) => [a[0] + b[0], a[1] + b[1]];
const cMul = (a, b) => [a[0] * b[0] - a[1] * b[1], a[0] * b[1] + a[1] * b[0]];
const cMag2 = (a) => a[0] * a[0] + a[1] * a[1];

function singleQubitMatrix(gateName, angle = 0) {
  const g = String(gateName || '').toUpperCase();
  const invSqrt2 = 1 / Math.SQRT2;
  switch (g) {
    case 'H':
      return [[[invSqrt2, 0], [invSqrt2, 0]], [[invSqrt2, 0], [-invSqrt2, 0]]];
    case 'X':
      return [[[0, 0], [1, 0]], [[1, 0], [0, 0]]];
    case 'Y':
      return [[[0, 0], [0, -1]], [[0, 1], [0, 0]]];
    case 'Z':
      return [[[1, 0], [0, 0]], [[0, 0], [-1, 0]]];
    case 'S':
      return [[[1, 0], [0, 0]], [[0, 0], [0, 1]]];
    case 'T':
      return [[[1, 0], [0, 0]], [[0, 0], [invSqrt2, invSqrt2]]];
    case 'RX': {
      const c = Math.cos(angle / 2);
      const s = Math.sin(angle / 2);
      return [[[c, 0], [0, -s]], [[0, -s], [c, 0]]];
    }
    case 'RY': {
      const c = Math.cos(angle / 2);
      const s = Math.sin(angle / 2);
      return [[[c, 0], [-s, 0]], [[s, 0], [c, 0]]];
    }
    case 'RZ': {
      const c = Math.cos(angle / 2);
      const s = Math.sin(angle / 2);
      return [[[c, -s], [0, 0]], [[0, 0], [c, s]]];
    }
    default:
      return null;
  }
}

function formatComplex(re, im) {
  const r = Math.abs(re) < 1e-4 ? 0 : Number(re.toFixed(3));
  const i = Math.abs(im) < 1e-4 ? 0 : Number(im.toFixed(3));
  if (i === 0) return `${r}`;
  if (r === 0) return `${i}i`;
  return i > 0 ? `(${r}+${i}i)` : `(${r}${i}i)`;
}

function simulateQuantumCircuit({ numQubits = 2, gates = [] }) {
  const n = Math.max(1, Math.min(6, Math.floor(Number(numQubits) || 2)));
  const dim = 1 << n;
  const state = Array.from({ length: dim }, (_, idx) => (idx === 0 ? [1, 0] : [0, 0]));
  const normalizedGates = [];

  for (const rawGate of Array.isArray(gates) ? gates.slice(0, 64) : []) {
    if (!rawGate || typeof rawGate !== 'object') continue;
    const type = String(rawGate.gate || rawGate.type || '').toUpperCase();
    const target = Number.isInteger(rawGate.target) ? rawGate.target : Number(rawGate.target ?? 0);
    const control = rawGate.control !== undefined && rawGate.control !== null ? Number(rawGate.control) : null;
    const angle = Number(rawGate.angle || 0);
    if (target < 0 || target >= n) continue;

    if (type === 'CNOT' || type === 'CX') {
      if (control === null || control < 0 || control >= n || control === target) continue;
      const cBit = 1 << (n - 1 - control);
      const tBit = 1 << (n - 1 - target);
      for (let i = 0; i < dim; i++) {
        if ((i & cBit) && !(i & tBit)) {
          const j = i | tBit;
          const tmp = state[i];
          state[i] = state[j];
          state[j] = tmp;
        }
      }
      normalizedGates.push({ gate: 'CNOT', control, target });
    } else if (type === 'CZ') {
      if (control === null || control < 0 || control >= n || control === target) continue;
      const cBit = 1 << (n - 1 - control);
      const tBit = 1 << (n - 1 - target);
      for (let i = 0; i < dim; i++) {
        if ((i & cBit) && (i & tBit)) {
          state[i] = [-state[i][0], -state[i][1]];
        }
      }
      normalizedGates.push({ gate: 'CZ', control, target });
    } else if (type === 'SWAP') {
      if (control === null || control < 0 || control >= n || control === target) continue;
      const aBit = 1 << (n - 1 - control);
      const bBit = 1 << (n - 1 - target);
      for (let i = 0; i < dim; i++) {
        const hasA = Boolean(i & aBit);
        const hasB = Boolean(i & bBit);
        if (hasA && !hasB) {
          const j = (i ^ aBit) | bBit;
          const tmp = state[i];
          state[i] = state[j];
          state[j] = tmp;
        }
      }
      normalizedGates.push({ gate: 'SWAP', control, target });
    } else {
      const mat = singleQubitMatrix(type, angle);
      if (!mat) continue;
      const bit = 1 << (n - 1 - target);
      for (let i = 0; i < dim; i++) {
        if (!(i & bit)) {
          const j = i | bit;
          const a0 = state[i];
          const a1 = state[j];
          state[i] = cAdd(cMul(mat[0][0], a0), cMul(mat[0][1], a1));
          state[j] = cAdd(cMul(mat[1][0], a0), cMul(mat[1][1], a1));
        }
      }
      normalizedGates.push({ gate: type, target, angle: Number(angle.toFixed(4)) });
    }
  }

  const probabilities = [];
  const ketTerms = [];
  let normSum = 0;
  for (let i = 0; i < dim; i++) {
    const p = cMag2(state[i]);
    normSum += p;
    const bits = i.toString(2).padStart(n, '0');
    if (p > 1e-6) {
      probabilities.push({ state: `|${bits}⟩`, probability: Number(p.toFixed(4)) });
      ketTerms.push(`${formatComplex(state[i][0], state[i][1])}|${bits}⟩`);
    }
  }

  // Exact bipartite von Neumann entropy of qubit 0 vs rest (reduced 2x2 density matrix)
  let entanglementEntropy = 0;
  if (n >= 2) {
    let rho00 = 0;
    let rho11 = 0;
    let rho01Re = 0;
    let rho01Im = 0;
    const half = dim >> 1;
    for (let k = 0; k < half; k++) {
      const a = state[k];
      const b = state[k + half];
      rho00 += cMag2(a);
      rho11 += cMag2(b);
      rho01Re += a[0] * b[0] + a[1] * b[1];
      rho01Im += a[1] * b[0] - a[0] * b[1];
    }
    const diff = rho00 - rho11;
    const off2 = rho01Re * rho01Re + rho01Im * rho01Im;
    const rad = Math.sqrt(diff * diff + 4 * off2);
    const l1 = Math.max(0, 0.5 * (1 + rad));
    const l2 = Math.max(0, 0.5 * (1 - rad));
    if (l1 > 1e-9) entanglementEntropy -= l1 * Math.log2(l1);
    if (l2 > 1e-9) entanglementEntropy -= l2 * Math.log2(l2);
  }

  const ket = ketTerms.join(' + ') || `|${'0'.repeat(n)}⟩`;
  return {
    type: 'quantum',
    kind: 'quantum_circuit',
    numQubits: n,
    gates: normalizedGates,
    ket,
    diracState: ket,
    probabilities: probabilities.sort((a, b) => b.probability - a.probability).slice(0, 8),
    entanglementEntropy: Number(entanglementEntropy.toFixed(4)),
    norm: Number(normSum.toFixed(6)),
    normVerified: Math.abs(normSum - 1) < 1e-5
  };
}

function executeToolCall(name, args) {
  switch (name) {
    case 'simulate_quantum_circuit':
      return simulateQuantumCircuit(args || {});
    case 'compute_matrix_algebra':
      return computeMatrixAlgebra(args || {});
    case 'evaluate_math_and_plot':
      return evaluateMathAndPlot(args || {});
    default:
      throw new Error(`Unsupported tool: ${name}`);
  }
}

module.exports = {
  evaluateExpression,
  evaluateMathAndPlot,
  computeMatrixAlgebra,
  simulateQuantumCircuit,
  executeToolCall
};
