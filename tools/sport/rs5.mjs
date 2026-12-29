// The RS 5 (F5, 2017), Coupé and Sportback. Outlines [z, y] of one side, measured on photos of both.
import { at, even, norm } from './kit.mjs';
import { quattro, quattroWidth, round } from './logo.mjs';
import { corner, cutBody, fade, front, onBody, plate, rail, rear, seam, skin, triangles, within } from './pieces.mjs';
import { rs3Rear } from './rs3.mjs';
import { F5, HULL5 } from './s5.mjs';

const T = [[0.632, 0.6], [0.68, 0.652], [0.875, 0.696], [1.087, 0.718], [1.219, 0.716], [1.252, 0.7], [1.272, 0.62]], B = [[0.612, 0.44], [0.71, 0.452], [0.858, 0.478], [0.933, 0.404], [1.171, 0.41], [1.2, 0.426], [1.29, 0.42]];
const SLOT = [[0.785, 0.62], [0.855, 0.643], [0.802, 0.507], [0.742, 0.505]], MOUTH = [[0.905, 0.654], [0.939, 0.672], [1.087, 0.692], [1.219, 0.694], [1.244, 0.686], [1.258, 0.61], [1.26, 0.448], [1.196, 0.44], [1.171, 0.42], [0.936, 0.412], [0.868, 0.476]];
const closed = (O, r) => { const m = [(O[0][0] + O.at(-1)[0]) / 2, (O[0][1] + O.at(-1)[1]) / 2]; return round([m, ...O, m], r, 3).slice(0, -1); };
function rs5Front(C, K) {
  const { tone } = C, { smooth, surf } = front(C, F5), paint = C.paint(), gloss = (t) => tone(t), gx = (z, y) => at(F5.gx, y) + F5.curve * z * z, w = (y) => at(F5.hw, y) + 0.012;
  // the grille: dark behind, honeycomb, the frame in gloss black, broader at the bottom with the script on it
  { const ys = [0.46, 0.6, 0.75, 0.85, 0.92, 1], zs = [-1, -0.6, -0.25, 0, 0.25, 0.6, 1]; for (let j = 0; j + 1 < ys.length; j++) { const row = (y) => zs.map((t) => [gx(t, y) + 0.055, y, t * (w(y) + 0.02)]); K.strip(338, row(ys[j]), row(ys[j + 1]), [-1, -0.2, 0], [-1, -0.2, 0], tone(0.03)); } }
  const lower = (z) => 0.478 + 0.047 * (1 - fade(0.28, 0.5, Math.abs(z)));
  {
    K.combRS({ inside: (z, y) => Math.abs(z) < w(y) + 0.006 && y > lower(z) - 0.03 && y < 0.995, X: (z, y) => gx(z, y) + 0.008, pitch: 0.082, row: 0.0555, w: 0.0044, box: [-0.7, 0.46, 0.68, 1.0], uv: tone(0.16), wall: tone(0.05), n: [-0.97, 0.12, 0], sides: [1] }); }
  { const O = [[0, 1.012, -0.045], [0.55, 1.004, -0.03], [0.695, 0.862, -0.012], [0.6, 0.474, -0.042], [0, 0.468, -0.045]], I = [[0, 0.982, -0.02], [0.532, 0.976, -0.014], [0.656, 0.86, 0], [0.562, 0.49, -0.02], [0, 0.49, -0.03]], J = I.map(([z, y, d]) => [z * 0.985, 0.74 + (y - 0.74) * 0.98, d + 0.05]);
    skin(C, K, O, I, gloss(0.06), { X: gx, open: true, rows: 2 }); skin(C, K, I, J, gloss(0.03), { X: gx, open: true, rows: 1 }); }
  { const n = 33, zs = Array.from({ length: n }, (_, i) => (i / (n - 1) * 2 - 1) * 0.56), row = (y, d) => zs.map((z) => [gx(z, 0.5) + d, y(z), z]); K.strip(336, row(lower, 0), row((z) => lower(z) - 0.005, -0.026), [-1, 0.7, 0], [-1, 0.4, 0], gloss(0.24)); K.strip(336, row((z) => lower(z) - 0.005, -0.026), row(() => 0.474, -0.036), (i) => [-1, 0.1, 0.3 * zs[i]], (i) => [-1, 0, 0.3 * zs[i]], gloss(0.1));
    const h = 0.03, W = quattroWidth(h), y0 = 0.482, on = (a, b) => { const z = a - W / 2, y = y0 + b; return [[gx(z, 0.5) - 0.038, y, z], norm([-1, 0.1, 0.38 * z])]; }; quattro(on, h, (V, I) => K.list.push({ mat: 336, p: V.map((v) => v[0]), n: V.map((v) => v[1]), uv: V.map(() => C.trim(0.8)), tri: I })); }
  // the bumper's side with its hollow, the slot and the large opening
  const edge = (z, y) => Math.min(fade(0, 0.018, at(T, z) - y), 1), d = (z, y) => 0.034 * fade(0.63, 0.74, z) * (1 - fade(1.18, 1.262, z)) * fade(0, 0.07, at(T, z) - y) + 0.002, X = (z, y) => { const k = edge(z, y) * (1 - fade(1.262, 1.285, z)) * fade(0.625, 0.66, z); return surf(z, y) * (1 - k) + (smooth(z, y) + d(z, y)) * k; };
  const holes = [closed(SLOT, 0.012), closed(MOUTH, 0.014)]; K.panel(336, T, B, X, paint, { cols: 60, rows: 24, holes: [holes[0], ...triangles(holes[1])] });
  K.well(holes[0], X, { deep: 0.09, narrow: 0.9, wall: tone(0.06), back: tone(0.02) }); K.well(holes[1], X, { deep: 0.09, narrow: 0.96, rim: tone(0.1), wall: tone(0.06), back: tone(0.02) });
  { const c = [1.08, 0.55], small = holes[1].map(([z, y]) => [c[0] + (z - c[0]) * 1.03, c[1] + (y - c[1]) * 1.03]); K.combRS({ inside: (z, y) => within(small)(z, y) && z < 1.205, X: (z, y) => smooth(z, y) + 0.062, pitch: 0.07, row: 0.049, w: 0.0038, box: [0.84, 0.4, 1.24, 0.72], uv: tone(0.15), wall: tone(0.04), n: [-0.97, 0.1, 0.1], deep: 0.02 }); }
  // the black fin that stands in the opening's outer end
  plate(C, K, [[1.186, 0.69, 0.045], [1.222, 0.692, 0.03], [1.222, 0.45, 0.006], [1.2, 0.442, 0.01]], gloss(0.09), { side: tone(0.05), thick: 0.05, n: [-1, -0.2, 0.3] });
  // the gloss black shelf below, the painted lip under it
  const P = [[0.528, 0.428, 0.004], [0.62, 0.438, 0.002], [0.71, 0.452, 0.012], [0.858, 0.478, 0.034], [0.933, 0.406, 0.03], [1.171, 0.412, 0.02], [1.2, 0.428, 0.014]], Q = [[0.545, 0.415, -0.012], [0.6, 0.378, -0.035], [0.68, 0.335, -0.055], [0.732, 0.31, -0.06], [1.038, 0.332, -0.055], [1.14, 0.345, -0.042], [1.2, 0.421, -0.004]];
  skin(C, K, P, Q, gloss(0.13), { open: true, rows: 5, bend: (k) => k * k * 0.4 + k * 0.6 });
  seam(C, K, [...T, [1.2855, 0.47]]);
  { const U = [Q[3], Q[4], Q[5], [1.2, 0.428, 0], [1.29, 0.427, null]], L = [[0.745, 0.296, -0.066], [1.036, 0.318, -0.06], [1.17, 0.327, -0.045], [1.235, 0.36, -0.012], [1.29, 0.365, null]], M = [[0.76, 0.268, -0.045], [1.034, 0.286, -0.04], [1.18, 0.3, -0.028], [1.245, 0.325, -0.008], [1.29, 0.34, null]];
    const s = [skin(C, K, U, L, paint, { open: true, rows: 2 }), skin(C, K, L, M, paint, { open: true, rows: 3 })].flatMap((g) => g.at(-1).map((r) => r.at(-1)));
    // round the corner to the wheel
    const e = (k) => { const z = T.at(-1)[0] + (B.at(-1)[0] - T.at(-1)[0]) * k, y = 0.62 - 0.2 * k; return [X(z, y), y, z]; }; corner(C, K, [...[18, 20, 22, 24].map((j) => e(j / 24)), ...s], { low: 0.325 }); rail(C, K, M.slice(0, 4), [[0, 0], [0.004, 0.3]], tone(0.02), { n: 20, mat: 338, flat: () => [0, -1, 0] }); }
  // nothing to see through between the frame and the bumper: a dark strip behind the gap
  { const ys = [0.425, 0.5, 0.6, 0.7, 0.8, 0.87, 0.93, 0.985], x = (z, y) => Math.max(gx(z, y), smooth(z, y)) + 0.045, row = (y) => [-0.03, 0.03, 0.08].map((e) => { const z = Math.min(w(Math.max(y, 0.47)), 0.7) + e; return [x(z, y), y, z]; });
    K.sheet(338, ys.map(row), tone(0.02), { face: -1 }); }
  // the middle: a painted bar, the slot, the black splitter
  rail(C, K, [[0, 0.468], [0.3, 0.468], [0.5, 0.47], [0.61, 0.474]], [[0.002, 0.004], [-0.012, -0.002], [-0.03, 0], [-0.038, 0.01]], paint, { n: 24, soft: true });
  rail(C, K, [[0, 0.432], [0.35, 0.432], [0.58, 0.434], [0.74, 0.434]], [[0, 0.055], [-0.14, 0.05]], tone(0.03), { n: 14, mat: 338, flat: () => [-1, -0.3, 0] }); rail(C, K, [[0, 0.432], [0.35, 0.432], [0.58, 0.434]], [[0, 0.008], [0, 0.06]], tone(0.03), { n: 14, mat: 338, flat: () => [0, -1, 0] });
  for (const z of [0.1, 0.3, 0.48]) plate(C, K, [[z - 0.004, 0.43, 0.035], [z + 0.004, 0.43, 0.035], [z + 0.004, 0.32, 0.035], [z - 0.004, 0.32, 0.035]], tone(0.1), { n: [-1, -0.3, 0] });
  { const L = [[0, 0.322], [0.3, 0.32], [0.55, 0.316], [0.74, 0.306]]; rail(C, K, L, [[0.004, 0.06], [0.004, -0.052], [-0.004, -0.064], [-0.018, -0.058], [-0.022, 0.2]], [gloss(0.07), gloss(0.3), gloss(0.12), tone(0.03)], { n: 26 }); }
  // the black vents beside the headlights
  vents(C, K, [[-2.72, 1.15, 1.234], [-2.658, 1.123, 1.265], [-2.696, 1.068, 1.279], [-2.792, 0.96, 1.286], [-2.852, 0.947, 1.267]], [-0.55, 0, 0.84]);
}
function vents(C, K, O, n, out_ = 0.016) {
  for (const s of [1, -1]) { const q = K.part(336), out = O.map(([x, y, z]) => [x + n[0] * out_, y, s * (z + n[2] * out_)]); out.forEach((p) => { q.p.push(p); q.n.push(norm([n[0], -0.35, n[2] * s])); q.uv.push(C.tone(0.05)); }); for (let i = 1; i + 1 < out.length; i++) q.tri.push([0, i, i + 1]);
    const a = out[0], b = out.at(-1), c = out[1], d = out[3], mix = (p, r, k) => p.map((v, i) => v + (r[i] - v) * k); for (const k of [0.25, 0.5, 0.75]) { const l = mix(a, b, k), r = mix(c, d, k), up = (p, y) => [p[0] + n[0] * 0.003, p[1] + y, p[2] + s * n[2] * 0.003]; K.strip(336, [up(l, 0.003), up(r, 0.003)], [up(l, -0.003), up(r, -0.003)], [n[0], 0.5, n[2] * s], [n[0], 0.2, n[2] * s], C.tone(0.3)); } }
}
const TOP = [[0, 0.665], [0.26, 0.666], [0.44, 0.673], [0.655, 0.672], [0.68, 0.682], [0.715, 0.706], [0.771, 0.722], [0.98, 0.72], [1.085, 0.697], [1.137, 0.657], [1.155, 0.608], [1.166, 0.521], [1.171, 0.4]], LOW = [[0, 0.633], [0.26, 0.631], [0.44, 0.624], [0.665, 0.609], [0.7, 0.641], [0.75, 0.664], [0.81, 0.674], [0.9, 0.678], [0.98, 0.67], [1.045, 0.648], [1.08, 0.597], [1.092, 0.52], [1.1, 0.4]];
const SIDE = [[0.771, 0.726], [0.79, 0.75], [0.98, 0.752], [1.1, 0.735], [1.165, 0.69], [1.182, 0.62], [1.185, 0.4]];
export function rs5(dx = 0) {
  return (C, K, { onLid, inGrille }) => {
    const hull = onBody(C, rear(C, { ...HULL5, x: HULL5.x.map((v) => v + dx) }), 0.8, 0.95, [0.6, 0.75]), red = C.red(); rs5Front(C, K);
    rs3Rear(C, K, { hull, top: TOP, low: LOW, seam: true, bottom: [[0, 0.482], [0.68, 0.476], [1, 0.45], [1.08, 0.425], [1.175, 0.4]], y0: 0.62, mid: [0.888, 0.55], deep: [0.6, 0.62, 0.69], fin: 0.6, corner: [0.94, 1.04], open: [[0.672, 0.38], [0.7, 0.575], [0.745, 0.625], [0.805, 0.647], [0.93, 0.646], [1.0, 0.622], [1.042, 0.57], [1.056, 0.38]], pipe: { at: [0.888, 0.556], r: [0.112, 0.07] }, fins: [0.36, 0.57], gills: [] });
    // the paint above the corner: Audi's has the hollow of its own reflector there
    K.panel(336, SIDE, TOP.slice(6), hull, C.paintAt(3.1 + dx, 0.62, 1.2), { cols: 40, rows: 5, face: 1 }); seam(C, K, SIDE, { front: false, X: hull });
    // the narrow reflectors
    { const U = even([[0.795, 0.744], [0.98, 0.738], [1.095, 0.708]], 24), L = even([[0.8, 0.726], [0.98, 0.724], [1.088, 0.7]], 24), X = hull, row = (P, d, e = 0) => P.map(([z, y]) => [X(z, y) + d, y + e, z]);
      K.sheet(339, [row(U, 0.005), row(L, 0.005)], red); K.sheet(338, [row(U, 0.005), row(U, -0.003, 0.002)], C.tone(0.03), { flat: () => [0.2, 1, 0] }); K.sheet(338, [row(L, 0.005), row(L, -0.003, -0.002)], C.tone(0.03), { flat: () => [0.2, -1, 0] }); }
    vents(C, K, [[3.045 - 0.092 + dx, 1.327, 1.145], [2.952 - 0.092 + dx, 1.31, 1.193], [2.985 - 0.092 + dx, 1.24, 1.21], [3.01 - 0.092 + dx, 1.167, 1.218], [3.1 - 0.092 + dx, 1.171, 1.178]], [0.45, 0, 0.89]);
    onLid(C, K, ['RS5', 0.705, 1.092, 0.046]); inGrille(C, K, ['RS5', -0.585, 0.844, 0.041], (z, y) => at(F5.gx, y) + F5.curve * z * z);
    return {
      cuts: [...cutBody([[0, 0.485], [0.6, 0.485], ...T.map(([z, y]) => [z, y - 0.004]), [1.2855, 0.47], [1.42, 0.47], [1.42, 0.2], [0, 0.2]], [-4, -2.6]), ...cutBody([...TOP.slice(0, 6), ...SIDE, [1.185, 0.2], [0, 0.2]].map(([z, y]) => [z, y - 0.003]), [2.6, 4])],
      gone: (mat, c, v) => { const z = Math.abs(c[2]), y = c[1], x = c[0], dark = mat === 337 || mat === 338;
        if (mat === 335 && ((x > 2.9 && v.every((p) => p[1] > 1.05 && p[1] < 1.17 && Math.abs(p[2]) > 0.5 && Math.abs(p[2]) < 0.8)) || (x < -2.7 && z > 0.68 && y < 0.6) || (x < -3.2 && (z > 0.24 || y > 0.985 || y < 0.8)))) return true;
        if (mat === 339 && x > 2.8 && y < 0.72) return true;
        return dark && ((x < -2.7 && ((z < 0.72 && y < 1.02) || y < 0.72)) || (x > 2.6 && y < 0.72) || (x > 2.1 && z < 1.05 && y < 0.5)); },
      more: { wide: { from: 1.02, over: 0.1, at: [[-2.183, 0.5, 0.6, 0.4, 0.012], [1.962, 0.5, 0.6, 0.4, 0.02]] }, track: [0.008, 0.015] },
    };
  };
}
