// The panoramic glass roof: a hole in the roof of Audi's 3D model and a pane of the windows' glass in it. In the model's units (0.7 m), x: from the front
// to the back, y: up, z: to the side. gap: the bar between two glasses, straight; strip: the bar behind the narrow glass at the front, bent like the front
// edge. The A4 Avant's from photos of a car and of the part 8W9877049; two glasses for the Q5 from photos, the strip of the A5 and the A3 from Audi's drawings
// of their roofs. The sedan's has one glass in Audi's price list. Their lengths, and the Q2's and Q7's, are estimates. A convertible has none.
// The file keeps its size: the roof's triangles inside the hole become the edge around it, and the pane gets some that the windscreen can spare.
import { CarFile, MAT } from './kzb.js';
import { clamp01, uvMask } from './raster.js';
import { toHalf } from './wheels.js';

const AVANT = { from: -0.32, to: 1.2, gap: 0.57, half: 0.625, round: 0.16, top: 2.18 }, A3 = { from: -0.5, half: 0.58, round: 0.14 };
const ROOFS = {
  AU491: { from: -0.32, to: 0.87, half: 0.625, round: 0.16, top: 2.17 }, AU492: AVANT, AU496: AVANT,
  AU493: { from: -0.24, to: 1.2, strip: 0.02, half: 0.61, round: 0.15, top: 2.11 }, AU494: { from: -0.24, to: 1, strip: 0.02, half: 0.61, round: 0.15, top: 2.09 },
  AU276: { from: -0.58, to: 1.4, gap: 0.45, half: 0.64, round: 0.16, top: 2.63 }, AU426: { from: -0.5, to: 1.55, gap: 0.5, half: 0.66, round: 0.16, top: 2.67 },
  AU736: { from: -0.55, to: 1.6, gap: 0.45, half: 0.68, round: 0.16, top: 2.7 },
  AU370: { ...A3, to: 0.95, strip: -0.25, top: 2.11 }, AU371: { ...A3, to: 0.85, strip: -0.25, top: 2.1 }, AU373: { ...A3, to: 1.3, gap: 0.42, top: 2.14 },
};
/** is there a glass roof for this car? */
export const hasGlassRoof = (model) => !!ROOFS[model.id];
/** its measurements, for the tests */
export const glassRoofOf = (model) => ROOFS[model.id];

const RUBBER = 24, GAP = 0, SEAL = 0.014, METAL = 0.38, LINING = 0.28;       // brightness in the texture; the seal's width; how far below its highest point the roof and the headlining go
const BAR = 0.014, DEEP = 0.004, GRID = 4;                          // half the width of the bar between the glasses; how far the pane is below the metal; it has GRID x GRID fields
const BOW = 0.09;                                                    // the front edge follows the windscreen's
/** where the front edge's bow is taken off again: the gap and the back are straight, or nearly */
const bow = (roof, x) => (roof.gap === undefined || x < roof.gap ? clamp01(((roof.gap ?? roof.to) - x) / 0.5) : 0.35);
/** how far outside the glass this is (inside: less than 0) */
function outside(roof, x, z) {
  const X = x - BOW * bow(roof, x) * (z / roof.half) ** 2, qx = Math.abs(X - (roof.from + roof.to) / 2) - (roof.to - roof.from) / 2 + roof.round, qz = Math.abs(z) - roof.half + roof.round;
  return Math.hypot(Math.max(qx, 0), Math.max(qz, 0)) + Math.min(Math.max(qx, qz), 0) - roof.round;
}
/** the hole's edge on one side (z > 0), from the middle of the front to the middle of the back: [[x, z], ...] */
function outline(roof) {
  const middle = (roof.from + roof.to) / 2, out = [];
  for (const angle of [180, 164, 150, 144, 140, 136, 132, 127, 121, 95, 58, 50, 45, 41, 37, 32, 26, 0]) {
    const a = (angle * Math.PI) / 180, dx = Math.cos(a), dz = Math.sin(a);
    let near = 0, far = 2;                                           // the glass is convex: one edge in each direction
    for (let i = 0; i < 30; i++) { const r = (near + far) / 2; if (outside(roof, middle + r * dx, r * dz) < 0) near = r; else far = r; }
    out.push([middle + near * dx, angle % 180 ? near * dz : 0]);
  }
  return out;
}

const cross = (a, b, c) => (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
/** the triangles that fill an outline without crossings, as numbers of its corners: always the best shaped corner first */
function filled(pts) {
  const left = pts.map((_, i) => i), out = [], turn = Math.sign(pts.reduce((s, p, i) => { const q = pts[(i + 1) % pts.length]; return s + p[0] * q[1] - q[0] * p[1]; }, 0));
  while (left.length > 2) {
    let best = -1, how = 0;
    for (let k = 0; k < left.length; k++) {
      const [i, j, l] = [left[(k + left.length - 1) % left.length], left[k], left[(k + 1) % left.length]], [a, b, c] = [pts[i], pts[j], pts[l]], area = turn * cross(a, b, c);
      if (area <= 1e-9) continue;
      const long = Math.max((a[0] - b[0]) ** 2 + (a[1] - b[1]) ** 2, (b[0] - c[0]) ** 2 + (b[1] - c[1]) ** 2, (c[0] - a[0]) ** 2 + (c[1] - a[1]) ** 2);
      if (area / long <= how || left.some((n) => n !== i && n !== j && n !== l && turn * cross(a, b, pts[n]) >= -1e-9 && turn * cross(b, c, pts[n]) >= -1e-9 && turn * cross(c, a, pts[n]) >= -1e-9)) continue;
      best = k; how = area / long;
    }
    if (best < 0) throw new Error('glass roof: the edge cannot be closed');
    out.push([left[(best + left.length - 1) % left.length], left[best], left[(best + 1) % left.length]]);
    left.splice(best, 1);
  }
  return out;
}

/** a mesh of the file to write into: its layout, its values, and put(vertex, [x, y, z, normal, u, v]) */
function open(bytes, model, name) {
  const car = new CarFile(bytes, model), L = car.meshLayout(name), dv = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  if (L.attrs.map((a) => `${a.sem}:${a.cnt}`).join() !== '0:3,1:3,3:2' || L.subs.some((s) => s.width !== 2)) throw new Error('glass roof: unexpected mesh');
  const m = car.mesh(name), at = (i) => [...m.positions.subarray(3 * i, 3 * i + 3), ...m.normals.subarray(3 * i, 3 * i + 3), ...m.uvs.subarray(2 * i, 2 * i + 2)];
  const put = (i, v) => { const l = Math.hypot(v[3], v[4], v[5]) || 1; v.forEach((x, k) => dv.setUint16(L.base + i * L.stride + 2 * k, toHalf(k > 2 && k < 6 ? x / l : x), true)); };
  const triangle = (sub, t, v) => v.forEach((i, k) => dv.setUint16(L.subs[sub].off + 6 * t + 2 * k, i, true));
  const list = (sub) => { const I = m.subs[sub].indices; return Array.from({ length: I.length / 3 }, (_, t) => [I[3 * t], I[3 * t + 1], I[3 * t + 2]]); };
  return { m, at, put, triangle, list };
}
const mixed = (vs, w) => vs[0].map((_, k) => vs.reduce((s, v, i) => s + w[i] * v[k], 0));

/** cuts the hole into the roof, and lays the bar between the two glasses over it. Returns on(x, z): the roof's surface there, as it was */
function cut(bytes, model, roof) {
  const e = open(bytes, model, 'Exterior'), edge = outline(roof), sub = [], P = e.m.positions;
  e.m.subs.forEach((s, n) => { if (s.mat === MAT.PAINT) e.list(n).forEach((v, t) => { if (v.every((i) => P[3 * i + 1] > roof.top - METAL && P[3 * i] > roof.from - 0.6 && P[3 * i] < roof.to + 1.2 && Math.abs(P[3 * i + 2]) < 1.1)) sub.push({ n, t, v }); }); });
  const flat = ({ v }) => v.map((i) => [P[3 * i], P[3 * i + 2]]);
  const weights = (t, x, z) => { const [a, b, c] = flat(t), area = cross(a, b, c); return Math.abs(area) < 1e-9 ? null : [cross(b, c, [x, z]) / area, cross(c, a, [x, z]) / area, cross(a, b, [x, z]) / area]; };
  const on = (x, z, side = z) => {                              // the two sides have pictures of their own that meet in the middle
    let best = null, least = -1e9;
    for (const t of sub) { if (t.v.reduce((s, i) => s + P[3 * i + 2], 0) * side < 0) continue; const w = weights(t, x, z); if (w && Math.min(...w) > least) { least = Math.min(...w); best = [t, w]; } }
    if (!best || least < -0.05) throw new Error('glass roof: no roof there');
    return mixed(best[0].v.map(e.at), best[1]);
  };
  const touches = (t) => { const c = flat(t); for (let i = 0; i <= 12; i++) for (let j = 0; i + j <= 12; j++) { const w = [i / 12, j / 12, (12 - i - j) / 12]; if (outside(roof, ...[0, 1].map((k) => w[0] * c[0][k] + w[1] * c[1][k] + w[2] * c[2][k])) < 0.004) return true; } return false; };
  const gone = sub.filter((t) => flat(t).some((p, i, c) => cross(c[0], c[1], c[2]) !== 0) && touches(t)), made = [], key = (p) => `${Math.round(p[0] * 2000)} ${Math.round(p[1] * 2000)}`;
  for (const side of [1, -1]) {
    const mine = gone.filter((t) => t.v.reduce((s, i) => s + P[3 * i + 2], 0) * side > 0), next = new Map(), pairs = new Set();
    if (mine.some((t) => t.v.some((i) => P[3 * i + 2] * side < -0.003))) throw new Error('glass roof: a triangle across the middle');
    for (const t of mine) { const c = flat(t); for (let k = 0; k < 3; k++) pairs.add(`${key(c[k])}>${key(c[(k + 1) % 3])}`); }
    for (const t of mine) { const c = flat(t); for (let k = 0; k < 3; k++) { const [a, b] = [key(c[k]), key(c[(k + 1) % 3])]; if (a !== b && !pairs.has(`${b}>${a}`)) next.set(a, [b, t.v[k]]); } }
    // around what goes, without the middle line
    const middle = (k) => Math.abs(+k.split(' ')[1]) < 6, start = [...next.keys()].find((k) => middle(k) && !middle(next.get(k)[0])), rim = [];
    if (!start) throw new Error('glass roof: no edge found');
    let k = start; do { const [to, i] = next.get(k); rim.push(e.at(i)); k = to; if (rim.length > next.size) throw new Error('glass roof: the edge does not close'); } while (!middle(k));
    rim.push(e.at(next.get(k)?.[1] ?? mine.flatMap((t) => t.v).find((i) => key([P[3 * i], P[3 * i + 2]]) === k)));
    const inner = edge.map(([x, z]) => on(x, z * side, side));
    if (Math.abs(rim[rim.length - 1][0] - inner[0][0]) > Math.abs(rim[0][0] - inner[0][0])) inner.reverse();          // go on where the rim ends
    const ring = [...rim, ...inner];
    made.push(...filled(ring.map((v) => [v[0], v[2]])).map((t) => t.map((i) => ring[i])));
  }
  const bar = roof.gap ?? roof.strip;
  if (bar !== undefined) {
    const dark = on(bar, roof.half + SEAL / 2).slice(6), n = 6, point = (x, k) => { const z = (k / n - 0.5) * 2 * (roof.half + 0.01); return [...on(x + (roof.gap === undefined ? BOW * (z / roof.half) ** 2 : 0), z).slice(0, 6), ...dark]; };
    for (let k = 0; k < n; k++) { const [a, b, c, d] = [point(bar - BAR, k), point(bar + BAR, k), point(bar + BAR, k + 1), point(bar - BAR, k + 1)]; made.push([a, b, c], [a, c, d]); }
  }
  // the same way round as Audi's, into the places that are free now
  const up = (c) => Math.sign(cross(...c)), way = up(flat(gone[0])), used = new Set(), slots = [], lost = new Set(gone);
  e.m.subs.forEach((s, n) => e.list(n).forEach((v, t) => { if (!gone.some((g) => g.n === n && g.t === t)) v.forEach((i) => used.add(i)); }));
  for (const t of lost) for (const i of t.v) if (!used.has(i)) { used.add(i); slots.push(i); }
  for (let i = 0; i < e.m.count; i++) if (!used.has(i)) slots.push(i);          // points no triangle has any more (without the rear reflectors)
  const name = (v) => v.map((x) => x.toFixed(4)).join(), placed = new Map(gone.flatMap((t) => t.v).filter((i) => used.has(i) && !slots.includes(i)).map((i) => [name(e.at(i)), i]));      // the rim's points are there already
  const slot = (v) => { const k = name(v); if (!placed.has(k)) { if (!slots.length) throw new Error('glass roof: no points left'); const i = slots.shift(); e.put(i, v); placed.set(k, i); } return placed.get(k); };
  if (made.length > gone.length) throw new Error(`glass roof: ${made.length} triangles, room for ${gone.length}`);
  gone.forEach(({ n, t, v }, k) => { const c = made[k]; if (!c) e.triangle(n, t, [v[0], v[0], v[0]]); else e.triangle(n, t, (up(c.map((q) => [q[0], q[2]])) === way ? c : [c[0], c[2], c[1]]).map(slot)); });
  return on;
}

/** the headlining under the hole goes */
function clear(bytes, model, roof) {
  const e = open(bytes, model, 'Interior'), P = e.m.positions;
  e.m.subs.forEach((_, n) => e.list(n).forEach((v, t) => {
    if (v.some((i) => P[3 * i + 1] < roof.top - LINING)) return;
    for (let i = 0; i <= 6; i++) for (let j = 0; i + j <= 6; j++) { const w = [i / 6, j / 6, (6 - i - j) / 6], at = (k) => v.reduce((s, q, m) => s + w[m] * P[3 * q + k], 0); if (outside(roof, at(0), at(2)) < 0) { e.triangle(n, t, [v[0], v[0], v[0]]); return; } }
  }));
}

/** triangles that hang together, in lists */
function pieces(faces, key) {
  const to = new Map(), root = (k) => { while (to.get(k) !== k) k = to.get(k); return k; }, out = new Map();
  for (const { v } of faces) { const k = v.map(key); for (const q of k) if (!to.has(q)) to.set(q, q); to.set(root(k[1]), root(k[0])); to.set(root(k[2]), root(k[0])); }
  for (const f of faces) { const k = root(key(f.v[0])); if (!out.has(k)) out.set(k, []); out.get(k).push(f); }
  return [...out.values()];
}

/** the pane, just below the metal: it is a little larger than the hole. Its triangles come from the windscreen, whose inner points with the least bend go; its points are those no triangle needs any more */
function pane(bytes, model, roof, on) {
  const g = open(bytes, model, 'Glas'), P = g.m.positions, want = 2 * GRID * GRID, at = (i) => [P[3 * i], P[3 * i + 1], P[3 * i + 2]], key = (i) => at(i).map((x) => Math.round(x * 500)).join(), free = [];
  // each point once: that leaves some for the pane
  const lists = g.m.subs.map((_, n) => g.list(n).map((v, t) => ({ t, v }))), once = new Map(), same = (i) => { const k = g.at(i).join(); if (!once.has(k)) once.set(k, i); return once.get(k); };
  lists.forEach((list, n) => list.forEach((f) => { f.v = f.v.map(same); g.triangle(n, f.t, f.v); }));
  const unused = () => { const used = new Set(lists.flatMap((l, m) => (m === n ? l.filter((f) => !free.includes(f)) : l)).flatMap((f) => f.v)); return Array.from({ length: g.m.count }, (_, i) => i).filter((i) => !used.has(i)); };
  // the windscreen: the piece of glass in the middle that is the furthest forward
  const { n, faces } = lists.flatMap((list, n) => pieces(list, key).map((faces) => ({ n, faces }))).filter(({ faces }) => { const z = faces.flatMap((f) => f.v.map((i) => P[3 * i + 2])); return Math.min(...z) < -0.5 && Math.max(...z) > 0.5; })
    .sort((a, b) => Math.min(...a.faces.flatMap((f) => f.v.map((i) => P[3 * i]))) - Math.min(...b.faces.flatMap((f) => f.v.map((i) => P[3 * i]))))[0];
  let glass = faces;
  const normal = (a, b, c) => { const u = b.map((x, k) => x - a[k]), w = c.map((x, k) => x - a[k]), q = [u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0]], l = Math.hypot(...q) || 1; return [...q.map((x) => x / l), l]; };
  while (free.length < want || unused().length < (GRID + 1) ** 2) {
    const around = new Map(), edges = new Map();
    for (const f of glass) f.v.forEach((i, k) => { const a = key(i), b = key(f.v[(k + 1) % 3]), e = [a, b].sort().join('|'); if (!around.has(a)) around.set(a, []); around.get(a).push(f); edges.set(e, (edges.get(e) || 0) + 1); });
    const rim = new Set([...edges].filter(([, q]) => q === 1).flatMap(([e]) => e.split('|')));
    let best = null;
    for (const [a, fans] of around) {
      if (rim.has(a)) continue;
      const from = at(fans[0].v.find((i) => key(i) === a));
      for (const b of new Set(fans.flatMap((f) => f.v.map(key)).filter((k) => k !== a))) {
        const to = fans.flatMap((f) => f.v).find((i) => key(i) === b), rest = fans.filter((f) => !f.v.some((i) => key(i) === b));
        if (fans.length - rest.length !== 2) continue;
        let cost = 0;
        for (const f of rest) {
          const was = f.v.map(at), now = f.v.map((i) => (key(i) === a ? at(to) : at(i))), o = normal(...was), q = normal(...now), same = o[0] * q[0] + o[1] * q[1] + o[2] * q[2];
          if (same < 0.9 || q[3] < 1e-4) { cost = Infinity; break; }
          cost = Math.max(cost, Math.abs(q[0] * (from[0] - now[0][0]) + q[1] * (from[1] - now[0][1]) + q[2] * (from[2] - now[0][2])));
        }
        cost += 0.01 * Math.hypot(...from.map((x, k) => x - at(to)[k]));
        if (cost < (best?.cost ?? 0.03)) best = { cost, a, to, fans, rest };
      }
    }
    if (!best) throw new Error('glass roof: the windscreen has no triangles to spare');
    const goes = best.fans.filter((f) => !best.rest.includes(f));
    free.push(...goes); glass = glass.filter((f) => !goes.includes(f));
    for (const f of best.rest) { f.v = f.v.map((i) => (key(i) === best.a ? best.to : i)); g.triangle(n, f.t, f.v); }
  }
  // outward is up: the same way round as the windscreen, which looks up as well
  const f0 = glass[0].v.map(at), way = Math.sign(normal(...f0)[1]), field = [];
  const X = (i) => roof.from - 0.05 + ((roof.to - roof.from + 0.1 + BOW * 0.35) * i) / GRID, Z = (k) => (2 * k / GRID - 1) * (roof.half + 0.03);
  const slots = unused(), number = (i, k) => slots[i * (GRID + 1) + k];
  for (let i = 0; i <= GRID; i++) for (let k = 0; k <= GRID; k++) { const v = on(X(i), Z(k)); v[1] -= DEEP; v[6] = v[7] = 0.5; g.put(number(i, k), v); P.set(v.slice(0, 3), 3 * number(i, k)); }
  for (let i = 0; i < GRID; i++) for (let k = 0; k < GRID; k++) { const [a, b, c, d] = [number(i, k), number(i + 1, k), number(i + 1, k + 1), number(i, k + 1)]; field.push([a, b, c], [a, c, d]); }
  free.forEach(({ t, v }, k) => { const c = field[k]; g.triangle(n, t, !c ? [v[0], v[0], v[0]] : Math.sign(normal(...c.map(at))[1]) === way ? c : [c[0], c[2], c[1]]); });
}

/** how bright the roof is here, or -1: painted metal */
function shade(roof, x, z) {
  const out = outside(roof, x, z);
  return out > SEAL + 0.005 ? -1 : out > SEAL ? GAP : RUBBER;
}

/** {bytes, atlas, region}: the car menu file with the hole and its glass, the body texture with the seal around it, and what its texels are: the seal
 *  keeps its brightness in every colour. from: the file as far as it is made */
export function withGlassRoof(from, model, img, region) {
  const roof = ROOFS[model.id], bytes = Uint8Array.from(from);
  const on = cut(bytes, model, roof); clear(bytes, model, roof); pane(bytes, model, roof, on);
  const S = img.width, m = new CarFile(bytes, model).mesh('Exterior'), P = m.positions, data = Uint8Array.from(img.data), what = Uint8Array.from(region);
  const near = (i) => P[3 * i + 1] > roof.top - METAL && P[3 * i] > roof.from - 0.6 && P[3 * i] < roof.to + 1.2 && Math.abs(P[3 * i + 2]) < 1.1, onRoof = (mat, v) => mat === MAT.PAINT && v.every(near);
  const mine = uvMask(m, S, onRoof), others = uvMask(m, S, (mat, v) => !onRoof(mat, v)), far = new Float32Array(S * S).fill(9);
  for (const { mat, indices } of m.subs) for (let k = 0; k < indices.length; k += 3) {
    const v = [indices[k], indices[k + 1], indices[k + 2]];
    if (!onRoof(mat, v)) continue;
    const down = Math.floor(Math.min(...v.map((i) => m.uvs[2 * i + 1]))), left = Math.floor(Math.min(...v.map((i) => m.uvs[2 * i])));
    const [a, b, c] = v.map((i) => [(m.uvs[2 * i] - left) * S, (1 - (m.uvs[2 * i + 1] - down)) * S]), area = cross(a, b, c);
    if (Math.abs(area) < 1e-3) continue;
    // a few texels more than the triangle has: smaller copies of the texture mix them in, and the colour beside it would show
    const EDGE = 8, long = [[b, c], [c, a], [a, b]].map(([p, q]) => Math.hypot(p[0] - q[0], p[1] - q[1])), span = (n) => [Math.max(0, Math.floor(Math.min(a[n], b[n], c[n]) - EDGE)), Math.min(S - 1, Math.ceil(Math.max(a[n], b[n], c[n]) + EDGE))];
    const [x0, x1] = span(0), [y0, y1] = span(1);
    for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
      const p = [x + 0.5, y + 0.5], w = [cross(b, c, p) / area, cross(c, a, p) / area, cross(a, b, p) / area];
      const off = Math.max(0, ...w.map((q, i) => (-q * Math.abs(area)) / long[i])), o = y * S + x;       // texels outside the triangle; the nearest one counts
      if (off > EDGE || off >= far[o] || (off > 1 && (mine[o] || others[o]))) continue;
      const at = (n) => w[0] * P[3 * v[0] + n] + w[1] * P[3 * v[1] + n] + w[2] * P[3 * v[2] + n], s = shade(roof, at(0), at(2));
      far[o] = off;
      if (s < 0) { data[o] = img.data[o]; what[o] = region[o]; } else { data[o] = s; what[o] = 0; }
    }
  }
  return { bytes, atlas: { ...img, data }, region: what };
}
