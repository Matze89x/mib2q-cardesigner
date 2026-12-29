// The RS 4 (B9, 2018): its body comes from tools/make_bumpers.mjs; here it gets what that one only has painted: the honeycomb of grille and
// intakes as webs one can look between, the gloss black frame, and the ledge at the bottom with the script on it.
import { at, even, norm } from './kit.mjs';
import { quattro, quattroWidth } from './logo.mjs';
import { fade } from './pieces.mjs';

const S = 2048, COMB = [686, 1496, 400, 294], COMBS = [1090, 1636, 312, 148];      // where the painted ones are in the body's texture
const FO = [[0, 1.07], [0.528, 1.069], [0.556, 1.06], [0.712, 0.928], [0.725, 0.905], [0.722, 0.882], [0.6, 0.52], [0.583, 0.488], [0.545, 0.472], [0, 0.47]];
const Y = [[0.47, -3.52], [0.6, -3.512], [0.8, -3.505], [0.9, -3.486], [1, -3.458], [1.07, -3.43]];
export const rs4Frame = (z, y) => at(Y, y) + 0.16 * Math.max(0, Math.abs(z) - 0.42) ** 1.6;
const fx = rs4Frame;
/** a line of the frame, d further in */
const inner = (d) => FO.map(([z, y], i) => { if (!i) return [0, y - d]; if (i === FO.length - 1) return [0, y + d]; const a = FO[i - 1], b = FO[i + 1], l = Math.hypot(b[0] - a[0], b[1] - a[1]); return [z + (d * (b[1] - a[1])) / l, y - (d * (b[0] - a[0])) / l]; });
const width = (L) => (y) => { let b = 0; for (let i = 1; i < L.length; i++) { const [a, c] = [L[i - 1], L[i]]; if ((a[1] - y) * (c[1] - y) <= 0 && a[1] !== c[1]) b = Math.max(b, a[0] + ((c[0] - a[0]) * (y - a[1])) / (c[1] - a[1])); } return b; };

/** the triangles that show a painted picture: whether one is among them, and how deep it lies at (z, y), z > 0 */
function painted(C, [x, y, w, h]) {
  const { E, P } = C, I = E.subs.find((s) => s.mat === 336).indices, got = new Set(), T = [], key = (c) => c.map((v) => v.toFixed(4)).join();
  for (let i = 0; i < I.length; i += 3) {
    const v = [I[i], I[i + 1], I[i + 2]]; if (P[3 * v[0]] > -2.7 || !v.every((k) => { const a = E.uvs[2 * k] * S, b = (1 - E.uvs[2 * k + 1]) * S; return a >= x - 1 && a <= x + w + 1 && b >= y - 1 && b <= y + h + 1; })) continue;
    const p = v.map((k) => [P[3 * k], P[3 * k + 1], P[3 * k + 2]]); got.add(key([0, 1, 2].map((k) => (p[0][k] + p[1][k] + p[2][k]) / 3))); if (p.every((q) => q[2] > -0.01)) T.push(p);
  }
  const depth = (z, yy) => { for (const [a, b, c] of T) { const d = (b[2] - a[2]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[2] - a[2]); if (Math.abs(d) < 1e-10) continue; const u = ((z - a[2]) * (c[1] - a[1]) - (yy - a[1]) * (c[2] - a[2])) / d, t = ((b[2] - a[2]) * (yy - a[1]) - (b[1] - a[1]) * (z - a[2])) / d; if (u > -1e-6 && t > -1e-6 && u + t < 1 + 1e-6) return a[0] + u * (b[0] - a[0]) + t * (c[0] - a[0]); } return null; };
  return { T, has: (c) => got.has(key(c)), depth };
}
export function rs4Grille(C, K) {
  const { tone } = C, grille = painted(C, COMB), intake = painted(C, COMBS), dark = (T, d) => { for (const s of [1, -1]) { const q = K.part(338); for (const t of T) { const o = q.p.length; for (const p of t) { q.p.push([p[0] + d, p[1], s * p[2]]); q.n.push([-0.97, -0.24, 0]); q.uv.push(tone(0.02)); } q.tri.push([o, o + 1, o + 2]); } } };
  if (!grille.T.length || !intake.T.length) throw new Error('RS 4: no painted honeycomb found');
  dark(grille.T, 0.02); dark(intake.T, 0.012);
  // the frame: gloss black, a bevel inwards, then deep walls
  const loop = (d, x) => even(inner(d), 70).map(([z, y]) => [fx(z, y) + x, y, z]), edge = width(inner(0.03)), sheet = (rows, t, flat) => K.sheet(336, rows, tone(t), { face: -1, flat });
  sheet([loop(-0.001, 0.014), loop(0, -0.002)], 0.05); sheet([loop(0, -0.002), loop(0.011, -0.006)], 0.12); sheet([loop(0.011, -0.006), loop(0.028, 0.012)], 0.06); sheet([loop(0.028, 0.012), loop(0.034, 0.066)], 0.03);
  const lower = (z) => 0.512 + 0.026 * (1 - fade(0.26, 0.5, Math.abs(z)));
  K.combRS({ inside: (z, y) => Math.abs(z) < edge(y) + 0.012 && y > lower(z) - 0.03 && y < 1.045, X: (z, y) => fx(z, y) + 0.02, pitch: 0.082, row: 0.0555, w: 0.0046, box: [-0.7, 0.49, 0.68, 1.06], uv: tone(0.17), wall: tone(0.05), n: [-0.97, 0.12, 0], deep: 0.034, sides: [1] });
  { const n = 33, zs = Array.from({ length: n }, (_, i) => ((i / (n - 1)) * 2 - 1) * 0.572), row = (y, d) => zs.map((z) => [fx(z, 0.5) + d, typeof y === 'function' ? y(z) : y, z]);
    K.strip(336, row(lower, 0.02), row((z) => lower(z) - 0.006, -0.004), [-1, 0.7, 0], [-1, 0.4, 0], tone(0.22)); K.strip(336, row((z) => lower(z) - 0.006, -0.004), row(0.482, -0.007), (i) => [-1, 0.1, 0.3 * zs[i]], (i) => [-1, 0, 0.3 * zs[i]], tone(0.1));
    const h = 0.031, W = quattroWidth(h), on = (a, b) => { const z = a - W / 2, y = 0.4925 + b; return [[fx(z, 0.5) - 0.0085, y, z], norm([-1, 0.1, 0.3 * z])]; }; quattro(on, h, (V, I) => K.list.push({ mat: 336, p: V.map((v) => v[0]), n: V.map((v) => v[1]), uv: V.map(() => C.trim(0.75)), tri: I })); }
  // the intakes
  const deep = (z, y) => (z > 0 ? intake.depth(z, y) : null);
  K.combRS({ inside: (z, y) => deep(z, y) !== null, X: (z, y) => (deep(z, y) ?? deep(z - 0.004, y) ?? deep(z, y - 0.004) ?? deep(z, y + 0.004) ?? deep(z + 0.004, y) ?? -3.2) - 0.012, pitch: 0.07, row: 0.049, w: 0.0038, box: [0.7, 0.36, 1.3, 0.74], uv: tone(0.15), wall: tone(0.04), n: [-0.97, 0.1, 0.1], deep: 0.02 });
  /** what goes for it: the painted pictures and the aluminium frame (not the rings) */
  return (mat, c, v) => (mat === 336 && (grille.has(c) || intake.has(c))) || (mat === 335 && v.every((p) => p[0] < -3.34 && p[1] > 0.45 && p[1] < 1.09) && (c[1] > 1.044 || c[1] < 0.6 || Math.abs(c[2]) > 0.45));
}
