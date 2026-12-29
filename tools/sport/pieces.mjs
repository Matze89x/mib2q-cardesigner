// The pieces that the S and RS bumpers of the A4, A5, Q2, Q5 and Q7 are put together from. A car's own file has the outlines, measured on photos.
// Lines are [z, y] of one side, d is how far a point lies behind the body's surface (in front of it: below 0); everything is mirrored.
import { at, even, norm, sub, within } from './kit.mjs';
import { round } from './logo.mjs';

export const fade = (a, b, x) => { const t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); };
const table = (zs, xs) => zs.map((z, i) => [z, xs[i]]);

/** the front without its openings: depths at two heights, zs: where. body(z, y): Audi's own surface where it is close to that */
export function front(C, { zs, top, low, y: [y0, y1] }) {
  const A = table(zs, low), B = table(zs, top), smooth = (z, y) => { const k = Math.max(-0.4, Math.min(1.6, (y - y0) / (y1 - y0))); return at(A, Math.abs(z)) * (1 - k) + at(B, Math.abs(z)) * k; };
  return (C.front = { smooth, surf: (z, y) => { const a = smooth(z, y), b = C.hit(z, y, true); return b && Math.abs(a - b.x) < 0.06 ? b.x - 0.001 : a; } });
}
/** the rear: depths at the height y0, lean: how it goes in below that, [z, slope] */
export function rear(C, { zs, x, y0, lean }) { const A = table(zs, x); return (z, y) => at(A, Math.abs(z)) - at(lean, Math.abs(z)) * Math.max(0, y0 - y); }

/** the same, but as far out as Audi's own body from z = b outwards (from a on it nears it), so that what is made meets the body there. skip: [from, to], heights where a hollow of Audi's is bridged */
export function onBody(C, hull, a, b, skip) {
  const S = 0.03, val = {}, raw = (i, j) => { const k = `${i},${j}`; if (k in val) return val[k]; let r = 0; for (let q = 0; q < 14; q++) { const h = C.hit(i * S, (j + q) * S, false) || C.hit(i * S, (j + q) * S, false, 339), v = h && h.x - hull(i * S, (j + q) * S); if (h && Math.abs(v) < 0.12) { r = v; break; } } return (val[k] = r); };
  const plain = (z, y) => { const u = z / S, v = y / S, i = Math.floor(u), j = Math.floor(v), p = u - i, q = v - j; return (raw(i, j) * (1 - p) + raw(i + 1, j) * p) * (1 - q) + (raw(i, j + 1) * (1 - p) + raw(i + 1, j + 1) * p) * q; };
  const off = (z, y) => { if (!skip || y <= skip[0] || y >= skip[1]) return plain(z, y); const k = (y - skip[0]) / (skip[1] - skip[0]); return plain(z, skip[0]) * (1 - k) + plain(z, skip[1]) * k; };
  return (z, y) => { const w = Math.abs(z), k = Math.max(0, Math.min(1, (w - a) / (b - a))); return hull(z, y) + (k ? k * off(w, y) : 0); };
}

/** cuts an outline into triangles, for cutOut: it needs convex ones */
export function triangles(O) {
  const area = (a, b, c) => (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]); let P = O.map((p) => [p[0], p[1]]); if (P.reduce((s, p, i) => s + p[0] * P[(i + 1) % P.length][1] - p[1] * P[(i + 1) % P.length][0], 0) < 0) P.reverse(); const out = [];
  while (P.length > 3) { let done = false; for (let i = 0; i < P.length && !done; i++) { const a = P[(i + P.length - 1) % P.length], b = P[i], c = P[(i + 1) % P.length]; if (area(a, b, c) <= 1e-9) continue; if (P.some((p) => p !== a && p !== b && p !== c && area(a, b, p) >= -1e-9 && area(b, c, p) >= -1e-9 && area(c, a, p) >= -1e-9)) continue; out.push([a, b, c]); P.splice(i, 1); done = true; } if (!done) throw new Error('outline crosses itself'); }
  // put together again as long as they stay convex: fewer cuts
  const list = [...out, P], convex = (Q) => Q.every((p, i) => area(p, Q[(i + 1) % Q.length], Q[(i + 2) % Q.length]) > -1e-7), same = (a, b) => Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) < 1e-9;
  for (let again = true; again;) { again = false; for (let i = 0; i < list.length && !again; i++) for (let j = i + 1; j < list.length && !again; j++) { const A = list[i], B = list[j]; for (let a = 0; a < A.length && !again; a++) for (let b = 0; b < B.length; b++) if (same(A[a], B[(b + 1) % B.length]) && same(A[(a + 1) % A.length], B[b])) { const Q = [...Array.from({ length: A.length - 1 }, (_, k) => A[(a + 1 + k) % A.length]), ...Array.from({ length: B.length - 1 }, (_, k) => B[(b + 1 + k) % B.length])]; if (convex(Q)) { list[i] = Q; list.splice(j, 1); again = true; break; } } } }
  return list;
}
/** cuts of the body for an outline of one side, on both. x: [from, to] */
export const cutBody = (O, x, mat = 336) => { const ys = O.map((p) => p[1]), zs = O.map((p) => p[0]), b = [Math.min(...zs) - 0.25, Math.max(...zs) + 0.25]; return triangles(O).flatMap((T) => [1, -1].map((m) => ({ mat, outline: T.map(([z, y]) => [+(m * z).toFixed(5), +y.toFixed(5)]), within: [x[0], Math.min(...ys) - 0.3, m > 0 ? b[0] : -b[1], x[1], Math.max(...ys) + 0.3, m > 0 ? b[1] : -b[0]] }))); };

/** a skin between two closed outlines of the same number of points [z, y, d]; d null: on Audi's surface. sharp: at these points it has an edge.
 *  bend: how it goes from one to the other. Gives back the rows of points, for each run between two edges */
export function skin(C, K, A, B, t, { X = C.front.smooth, surf = C.front?.surf, sharp = A.map((_, i) => i), rows = 5, face = -1, bend = (k) => k, mat = 336, open = false, flat } = {}) {
  const n = A.length, dep = (p) => (p[2] === null ? surf(p[0], p[1]) - X(p[0], p[1]) : p[2] || 0), runs = [], S = [...sharp].sort((a, b) => a - b);
  if (open) { const m = [0, ...S.filter((i) => i > 0 && i < n - 1), n - 1]; for (let i = 0; i + 1 < m.length; i++) runs.push(Array.from({ length: m[i + 1] - m[i] + 1 }, (_, k) => m[i] + k)); }
  else S.forEach((s, i) => { const e = i + 1 < S.length ? S[i + 1] : S[0] + n; runs.push(Array.from({ length: e - s + 1 }, (_, k) => (s + k) % n)); });
  const made = [];
  for (const r of runs) {
    const up = [], lo = [];
    for (let i = 0; i + 1 < r.length; i++) { const a = A[r[i]], b = A[r[i + 1]], c = B[r[i]], d = B[r[i + 1]], m = Math.max(1, Math.ceil(Math.max(Math.hypot(a[0] - b[0], a[1] - b[1]), Math.hypot(c[0] - d[0], c[1] - d[1])) / 0.035)); for (let k = i ? 1 : 0; k <= m; k++) { const f = (p, q) => { const z = p[0] + ((q[0] - p[0]) * k) / m, y = p[1] + ((q[1] - p[1]) * k) / m; return [z, y, p[2] === null && q[2] === null ? dep([z, y, null]) : dep(p) + ((dep(q) - dep(p)) * k) / m]; }; up.push(f(a, b)); lo.push(f(c, d)); } }
    const G = Array.from({ length: rows + 1 }, (_, j) => up.map((u, i) => { const k = j / rows, z = u[0] + (lo[i][0] - u[0]) * k, y = u[1] + (lo[i][1] - u[1]) * k; return [X(z, y) - face * (u[2] + (lo[i][2] - u[2]) * bend(k)), y, z]; })); K.sheet(mat, G, t, { face, flat }); made.push(G);
  }
  return made;
}
/** a bar along a line: prof [[dy, d], ...] is its cross-section, each face with its own edge; t: a texel, or one for each face */
export function rail(C, K, line, prof, t, { X = C.front?.smooth, n = 0, face = -1, mat = 336, flat, soft = false, sides } = {}) {
  const l3 = line.map(([z, y, e = 0]) => [z, y, e]), L = n ? even(l3, n) : l3, row = ([dy, d]) => L.map(([z, y, e = 0]) => [X(z, y) - face * (d + e), y + dy, z]), o = { face, flat, ...(sides ? { sides } : {}) }, tt = (i) => (Array.isArray(t[0]) ? t[i] : t);
  if (soft) K.sheet(mat, prof.map(row), t, o); else for (let i = 0; i + 1 < prof.length; i++) K.sheet(Array.isArray(mat) ? mat[i] : mat, [row(prof[i]), row(prof[i + 1])], tt(i), o);
}
/** a flat plate with an outline [z, y, d] */
export function plate(C, K, O, t, { X = C.front.smooth, thick = 0.02, side = t, face = -1, n, mat = 336 } = {}) {
  const c = O.reduce((a, p) => [a[0] + p[0] / O.length, a[1] + p[1] / O.length, a[2] + (p[2] || 0) / O.length], [0, 0, 0]), P = (p, d = 0) => [X(p[0], p[1]) - face * ((p[2] || 0) + d), p[1], p[0]];
  for (const s of [1, -1]) {
    const m = ([x, y, z]) => [x, y, z * s], q = K.part(mat), N = norm(n ? [n[0], n[1], n[2] * s] : [face, 0.05, 0.4 * s]); q.p.push(m(P(c))); q.n.push(N); q.uv.push(t);
    [...O, O[0]].forEach((p, i) => { q.p.push(m(P(p))); q.n.push(N); q.uv.push(t); if (i) q.tri.push([0, i, i + 1]); });
    O.forEach((p, i) => { const b = O[(i + 1) % O.length], l = Math.hypot(b[0] - p[0], b[1] - p[1]); let u = [-(b[1] - p[1]) / l, (b[0] - p[0]) / l]; if (u[0] * (p[0] - c[0]) + u[1] * (p[1] - c[1]) < 0) u = u.map((v) => -v); const k = [face * 0.4, u[1], u[0] * s]; K.strip(mat, [m(P(p)), m(P(b))], [m(P(p, thick)), m(P(b, thick))], k, k, side); });
  }
}

/** the double bars of the S models' grille. F.gx: its depth by height, F.curve: how round it is, F.hw: half its width by height, F.bars: heights,
 *  F.rings: [half width, lowest height] where bars stop beside the rings, F.solid: between these heights it is closed */
export function barGrille(C, K, F) {
  const { tone, trim } = C, gx = (z, y) => at(F.gx, y) + F.curve * z * z, w = (y) => at(F.hw, y), N = (z, u) => [-1, u, 2 * F.curve * z], [lo, hi] = F.grille, br = F.bright || 0.62, h = F.gap || 0.0092;
  const zs7 = [-1, -0.75, -0.5, -0.25, 0, 0.25, 0.5, 0.75, 1], ys = [lo, ...F.hw.map((p) => p[0]).filter((y) => y > lo && y < hi), hi];
  for (let j = 0; j + 1 < ys.length; j++) { const row = (y) => zs7.map((t) => [gx(t * w(y), y) + 0.055, y, t * (w(y) + 0.02)]); K.strip(338, row(ys[j]), row(ys[j + 1]), [-1, -0.1, 0], [-1, -0.1, 0], tone(0.03)); }
  for (const y of F.bars) {
    const W = w(y) + 0.012, runs = y > F.rings[1] ? [[-W, -F.rings[0]], [F.rings[0], W]] : [[-W, W]];
    for (const [a, b] of runs) {
      const m = Math.max(5, Math.round((b - a) * 16)), zs = Array.from({ length: m + 1 }, (_, i) => a + ((b - a) * i) / m), row = (dy, d) => zs.map((z) => [gx(z, y + dy) + d, y + dy, z]);
      for (const c of [h, -h]) K.strip(336, row(c + 0.0058, 0.004), row(c - 0.0058, 0.004), (i) => N(zs[i], 0.55), (i) => N(zs[i], -0.15), trim(br));
      K.strip(336, row(h - 0.0048, 0.006), row(-h + 0.0048, 0.009), (i) => N(zs[i], 0.4), (i) => N(zs[i], 0.1), trim(F.fill || 0.3));
      K.strip(338, row(-h - 0.0046, 0.004), row(-h - 0.0046, 0.05), [-0.2, -1, 0], [-0.2, -1, 0], tone(0.05));
    }
  }
  for (const v of F.verts) for (const s of v ? [1, -1] : [1]) for (const [a, b] of [[lo, F.solid[0]], [F.solid[1], v < F.rings[0] ? F.rings[1] : hi]]) { const z = s * v; if (Math.abs(v) > Math.min(w(a), w(b))) continue; const l = [a, (a + b) / 2, b]; K.strip(336, l.map((y) => [gx(z, y) + 0.024, y, z - 0.003]), l.map((y) => [gx(z, y) + 0.024, y, z + 0.003]), [-1, 0, 0], [-1, 0, 0], tone(0.3)); }
  { const row = (y) => zs7.map((t) => [gx(t * w(y), y) + 0.019, y, t * (w(y) + 0.01)]); K.strip(336, row(F.solid[0]), row(F.solid[1]), [-1, -0.35, 0], [-1, -0.35, 0], trim(F.grey || 0.34)); }
}

/** the rear of an S model: trim, panel with fins, openings with two tailpipes a side. R: hull(z, y), top and low: the trim's edges, bottom,
 *  open: outline of the opening, pipes, r, fins, fill: up to which height the paint is closed above the trim, comb: [z to, y from, y to] */
export function sRear(C, K, R) {
  const { tone, trim } = C, paint = C.paint(), X = R.hull, bot = (z) => (Array.isArray(R.bottom) ? at(R.bottom, Math.abs(z)) : R.bottom), T = even(round(R.top, 0.02, 2), 60), L = even(round(R.low, 0.02, 2), 60), t = { face: [0.7, 0.56, 0.26], panel: 0.14, ...R.tones }, mix = (k, d) => T.map((a, i) => { const z = a[0] + (L[i][0] - a[0]) * k, y = a[1] + (L[i][1] - a[1]) * k; return [X(z, y) + d, y, z]; });
  K.sheet(336, [mix(0, -0.006), mix(0.2, 0.024)], trim(t.face[0])); K.sheet(336, [mix(0.2, 0.024), mix(0.78, 0.022)], trim(t.face[1])); K.sheet(336, [mix(0.78, 0.022), mix(1, -0.014)], trim(t.face[2]));
  // the paint down to the trim, and its edge round the corner
  { const up = T.filter((a) => a[1] > R.top[0][1] - 0.05), f = (k) => up.map((a) => { const y = a[1] + Math.max(0, (Array.isArray(R.fill) ? at(R.fill, a[0]) : R.fill) - a[1]) * k; return [X(a[0], y) - 0.004 - 0.008 * k, y, a[0]]; }); K.sheet(336, [0, 0.5, 1].map(f), paint);
    const side = T.filter((a) => a[1] < R.top[0][1] - 0.02), g = (d) => side.map((a) => { const e = d * fade(bot(a[0]) + 0.01, bot(a[0]) + 0.13, a[1]); return [X(...a) - 0.003 - e, a[1], a[0] + e * 0.1]; }); K.sheet(336, [g(0), g(0.12)], paint, { flat: (s) => [0.5, 0.25, 0.8 * s] }); }
  // honeycomb between the reflectors
  if (R.comb) { const [z1, a, b] = R.comb, zs = Array.from({ length: 24 }, (_, i) => (z1 * i) / 23), row = (y, d) => zs.map((z) => [X(z, y) + d, y, z]); K.sheet(338, [row(b, -0.004), row(b - 0.003, -0.014), row(a, -0.014)], tone(0.03), { flat: () => [0.3, -0.95, 0] }); K.comb({ inside: (z, y) => z < z1 - 0.004 && y > a + 0.002 && y < b - 0.002 && z > -0.02, X: (z, y) => X(z, y) - 0.008, r: 0.0135, w: 0.0026, flat: 0.62, box: [0, a, z1, b], uv: tone(0.24), n: [0.6, -0.8, 0] }); }
  // the panel, its middle deeper towards the bottom
  const pan = (z, y) => X(z, y) - 0.012 - 0.1 * Math.max(0, L[0][1] - y), z0 = Math.min(...R.open.map((p) => p[0])), deep = (z, y) => pan(z, y) - (R.dip ?? 0.4) * Math.max(0, L[0][1] - 0.02 - y) * (1 - fade(z0 - 0.07, z0, z)), O = round([R.open[0], ...R.open, R.open.at(-1)].slice(1, -1), 0.045, 4), P = (v) => (R.silver ? trim(v) : tone(v));
  { const rows = [0, 0.08, 0.1, 0.35, 0.65, 1], got = K.sheet(336, rows.map((k, j) => L.map((b) => { const y = b[1] + (bot(b[0]) - b[1]) * k; return [deep(b[0], y) - (j ? 0 : 0.004), y, b[0]]; })), (j) => (j < 1 ? tone(0.05) : P(t.panel * [0, 1.4, 1.1, 1, 0.88, 0.75][j]))); K.cut([got[0]], O); K.cut([got[1]], O.map(([z, y]) => [-z, y])); }
  K.sheet(338, [L.map((b) => [deep(b[0], bot(b[0])), bot(b[0]), b[0]]), L.map((b) => [deep(b[0], bot(b[0])) - 0.3, bot(b[0]) + 0.012, b[0]])], tone(0.02), { flat: () => [0.3, -0.95, 0] });
  const mid = R.open.reduce((s, p) => s + p[0] / R.open.length, 0), ym = R.pipes[0][1];
  { const Q = O.map(([z, y]) => [z, Math.max(y, bot(z))]), ring = (k, d) => Q.map(([z, y]) => [pan(z, y) + d, y > bot(z) + 1e-6 ? ym + (y - ym) * k : y, mid + (z - mid) * k]); K.sheet(336, [ring(1.006, 0.001), ring(0.975, -0.012)], P(Math.max(0.2, t.panel * 1.3))); K.sheet(338, [ring(0.975, -0.012), ring(0.95, -0.14)], tone(0.03)); K.sheet(338, [ring(0.96, -0.14), Q.map(() => [pan(mid, ym) - 0.15, bot(mid) - 0.004, mid])], tone(0), { flat: () => [0.3, -0.95, 0] }); }
  // a honeycomb band in the panel, right below the trim
  if (R.band) { const O2 = R.band, [z1, a, b] = [Math.max(...O2.map((p) => p[0])), Math.min(...O2.map((p) => p[1])), Math.max(...O2.map((p) => p[1]))], c = [z1 / 2, (a + b) / 2]; plate(C, K, O2.map(([z, y]) => [z, y, -0.0015]), tone(0.03), { X: pan, face: 1, n: [0.3, -0.95, 0], thick: 0.001 }); K.comb({ inside: (z, y) => within(O2)(z, y), X: (z, y) => pan(z, y) + 0.003, r: 0.0125, w: 0.0024, flat: 0.62, box: [0, a, z1, b], uv: tone(0.24), n: [0.6, -0.8, 0] }); }
  for (const p of R.pipes) K.pipe({ at: p, r: R.r, x: pan(...p) + (R.out ?? 0.02), slant: R.slant ?? -0.12, long: 0.14, tone, rim: 0.62, body: 0.2, wide: R.rim ?? 0.12 });
  // fins: upright, one flank runs out sideways
  for (const z of R.fins) for (const s of [1, -1]) {
    const a = L[0][1] - 0.008, ys = [0, 0.25, 0.5, 0.75, 1].map((k) => a + (bot(z) + 0.002 - a) * k), w = 0.006, F = ys.map((y, i) => pan(z, y) + [-0.006, 0.004, 0.008, 0.008, 0.002][i]), B = ys.map((y) => deep(z, y) - 0.004);
    const add = (A, D, N, v) => K.strip(336, A, D, N, N, P(v));
    add(ys.map((y, i) => [F[i], y, s * z - w]), ys.map((y, i) => [F[i], y, s * z + w]), [0.75, -0.6, 0], t.panel * 2.2); add(ys.map((y, i) => [F[i], y, s * (z + w)]), ys.map((y, i) => [B[i], y, s * (z + w * 1.5)]), [0.2, -0.8, 0.5 * s], t.panel * 1.1); add(ys.map((y, i) => [F[i], y, s * (z - w)]), ys.map((y, i) => [B[i], y, s * (z - w - 0.011 * i)]), [0.3, -0.9, -0.3 * s], t.panel * 0.7);
  }
}
export { within, sub };
/** paint behind the seam between what is made here and Audi's body, along an edge [z, y], so that no dark line shows there: a strip of width 2 w, d behind the skin */
export function seam(C, K, edge, { w = 0.011, d = 0.007, front = true, X = C.front?.surf } = {}) {
  const L = even(edge.map((p) => [p[0], p[1]]), Math.max(4, Math.ceil(edge.reduce((s, p, i) => s + (i ? Math.hypot(p[0] - edge[i - 1][0], p[1] - edge[i - 1][1]) : 0), 0) / 0.02))), off = (k) => L.map((p, i) => { const a = L[Math.max(0, i - 1)], b = L[Math.min(L.length - 1, i + 1)], l = Math.hypot(b[0] - a[0], b[1] - a[1]) || 1, z = p[0] - ((b[1] - a[1]) / l) * k, y = p[1] + ((b[0] - a[0]) / l) * k, m = X(...p), x = X(z, y); return [(Math.abs(x - m) < 0.05 ? x : m) + (front ? d : -d), y, z]; });
  K.sheet(336, [off(w), off(0), off(-w)], C.paint(), { face: front ? -1 : 1 });
}
/** the bumper's corner: from the end of what is made here, points [x, y, z] from top to bottom, along the car's side to the edge of the wheel arch.
 *  up, low: from which height to which one it goes there; keep: [y, lean], below y it does not follow Audi's edge but goes in by lean */
export function corner(C, K, end, { front = true, up = end[0][1], low = end.at(-1)[1], t = C.paint(), cols = 7, dark = 338, keep = [0, 0] } = {}) {
  const y0 = end[0][1], y1 = end.at(-1)[1], on = (y) => { let q = y, e; while (!(e = C.arch(q, front)) && q < 1) q += 0.01; const a = C.arch(q + 0.05, front) || e; return [e[0], e[1] - Math.max(0, Math.min(0.5, (a[1] - e[1]) / 0.05)) * (q - y)]; }, edge = (y) => { if (y >= keep[0]) return on(y); const [x, z] = on(keep[0]); return [x, z - keep[1] * (keep[0] - y)]; };
  const rows = end.map((p) => { const y = up + ((p[1] - y0) * (low - up)) / (y1 - y0), [xa, za] = edge(y), d0 = (C.side(p[0], p[1]) ?? p[2]) - p[2];
    return Array.from({ length: cols + 1 }, (_, i) => { const k = i / cols, x = p[0] + (xa - p[0]) * k, v = p[1] + (y - p[1]) * k, l = p[2] + (za - p[2]) * k, s = v < keep[0] ? null : C.side(x, v), m = s !== null && Math.abs(s - l) < 0.09 && Math.abs(d0) < 0.09 ? s - d0 * (1 - k) : l; return [x, v, (i === 0 ? p[2] : i === cols ? za : m)]; }); });
  K.sheet(336, rows, t, { out: true });
  // paint behind its seams above and to the front
  K.sheet(336, [0.012, -0.012].map((d) => rows[0].map(([x, y, z]) => [x, y + d, z - 0.006])), t, { out: true }); K.sheet(336, [-1, 1].map((d) => rows.map((r) => [r[0][0] + (front ? 0.007 : -0.007) + (d > 0 ? (r[1][0] - r[0][0]) * 0.5 : 0), r[0][1], r[0][2] + (d > 0 ? (r[1][2] - r[0][2]) * 0.5 - 0.004 : -0.012)])), t, { out: true });
  // its edge at the wheel, and the underside
  const inn = rows.map((r) => r.at(-1)); K.sheet(dark, [inn, inn.map(([x, y, z]) => [x + (front ? 0.004 : -0.004), y, z - 0.09])], C.tone(0.03), { flat: () => [front ? 1 : -1, 0, 0] });
  const b = rows.at(-1); K.sheet(dark, [b, b.map(([x, y, z]) => [x, y + 0.01, z - 0.2])], C.tone(0.02), { flat: () => [0, -1, 0] });
}
/** the dark lining of a wheelhouse where the bumper behind it is new: an arc round the wheel, angles in degrees (180: to the front) */
export function liner(C, K, [cx, cy], r, [a, b], [z0, z1]) {
  const n = 14, row = (z) => Array.from({ length: n + 1 }, (_, i) => { const w = ((a + ((b - a) * i) / n) * Math.PI) / 180; return [cx + r * Math.cos(w), cy + r * Math.sin(w), z]; }); K.sheet(338, [row(z0), row(z1)], C.tone(0.01), { flat: (s) => [0, -1, 0.1 * s] });
}
