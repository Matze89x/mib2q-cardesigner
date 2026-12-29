// The S and RS models in the 3D model of every car: bumpers, grille, tailpipes and lettering, modelled for this project from outlines
// measured on photos (tools/make_sport.mjs). data/sport/CAR-KIND.json says which of Audi's triangles go, where the body is cut open, and holds the
// new parts. Audi's meshes hold most points several times: put together, they leave more than enough room, so the mesh is written anew in the
// same place and with the same length.
import { unzlibSync } from '../vendor/fflate.js';
import { CarFile } from './kzb.js';
import { toHalf } from './wheels.js';

const bytes = (s) => unzlibSync(Uint8Array.from(atob(s), (c) => c.charCodeAt(0)));
const words = (s) => { const b = bytes(s); return new Uint16Array(b.buffer.slice(b.byteOffset, b.byteOffset + b.length)); };
export const SPOT = 72;                         // two ramps from black to bright, side by side: as drawn, and trims (dark with the black optic)

/** where the ramps' brightness t (0 to 1) is in the body texture. trim: the second one */
export const tone = ([x, y, w, h], t, trim, S = 2048) => [(x + (trim ? w / 2 : 0) + 4 + t * (w / 2 - 8)) / S, 1 - (y + h / 2) / S];

/** what is left of a triangle list outside a convex outline [[z, y], ...] seen along x. V: {p, n, uv} as plain arrays, they get the new points.
 *  within: [x0, y0, z0, x1, y1, z1], only triangles with their middle in there */
export function cutOut(ind, V, poly, within) {
  const area = poly.reduce((a, p, i) => { const q = poly[(i + 1) % poly.length]; return a + p[0] * q[1] - q[0] * p[1]; }, 0), O = area > 0 ? poly : [...poly].reverse(), out = [], key = new Map();
  const get = (i) => [V.p[3 * i], V.p[3 * i + 1], V.p[3 * i + 2], V.n[3 * i], V.n[3 * i + 1], V.n[3 * i + 2], V.uv[2 * i], V.uv[2 * i + 1], i];
  const put = (v) => {
    if (v[8] >= 0) return v[8];
    const k = v.slice(0, 8).map((x) => x.toFixed(4)).join();
    if (!key.has(k)) { key.set(k, V.p.length / 3); V.p.push(v[0], v[1], v[2]); V.n.push(v[3], v[4], v[5]); V.uv.push(v[6], v[7]); }
    return key.get(k);
  };
  const split = (Q, a, b) => {
    const d = Q.map((v) => (b[0] - a[0]) * (v[1] - a[1]) - (b[1] - a[1]) * (v[2] - a[0])), I = [], U = [];
    Q.forEach((v, i) => {
      const j = (i + 1) % Q.length; (d[i] >= 0 ? I : U).push(v);
      if ((d[i] >= 0) !== (d[j] >= 0)) { const t = d[i] / (d[i] - d[j]), m = v.map((x, k) => x + (Q[j][k] - x) * t); m[8] = -1; I.push(m); U.push(m); }
    });
    return [I, U];
  };
  for (let k = 0; k < ind.length; k += 3) {
    const T = [ind[k], ind[k + 1], ind[k + 2]].map(get), c = [0, 1, 2].map((a) => (T[0][a] + T[1][a] + T[2][a]) / 3);
    if (within && !c.every((v, a) => v >= within[a] && v <= within[a + 3])) { out.push(ind[k], ind[k + 1], ind[k + 2]); continue; }
    let Q = T; const keep = [];
    O.forEach((a, i) => { if (Q.length < 3) return; const [I, U] = split(Q, a, O[(i + 1) % O.length]); if (U.length > 2) keep.push(U); Q = I; });
    if (Q.length < 3) { out.push(ind[k], ind[k + 1], ind[k + 2]); continue; }
    for (const U of keep) for (let i = 1; i + 1 < U.length; i++) out.push(put(U[0]), put(U[i]), put(U[i + 1]));
  }
  return out;
}

/** how far the wider body stands out at a point of Audi's (x, y, z of one side, z > 0). at: [[x, y, r, out], ...]: round a wheel, most at its arch */
export function wider(at, x, y) { return at.reduce((s, [cx, cy, r, wide, out]) => { const d = Math.hypot(x - cx, y - cy), k = d < r ? 1 : Math.max(0, 1 - (d - r) / wide); return s + out * k * k * (3 - 2 * k); }, 0); }

/** the file with one of its meshes written anew, in as many bytes. points: Uint16Array, 8 half floats each; lists: {material: point numbers} */
export function remesh(out, model, name, points, lists) {
  const L = new CarFile(out, model).meshLayout(name), dv = new DataView(out.buffer, out.byteOffset, out.byteLength), last = L.subs.at(-1);
  if (L.attrs.map((a) => `${a.sem}:${a.cnt}`).join() !== '0:3,1:3,3:2' || L.subs.some((s) => s.width !== 2)) throw new Error('sport: unexpected mesh');
  const start = L.base - 4, end = last.off + 2 * last.cnt + ((2 * last.cnt) % 4), heads = L.subs.map((s) => out.slice(s.off - 12, s.off - 8)), order = L.subs.map((s, i) => (L.subs.findIndex((o) => o.mat === s.mat) === i ? s.mat : `${s.mat} ${i}`));          // a material's second list stays empty: all is in its first
  // every point once
  const seen = new Map(), at = [], use = {};
  for (const mat of order) use[mat] = Array.from(lists[mat] || [], (i) => {
    let k = ''; for (let j = 0; j < 8; j++) k += String.fromCharCode(points[8 * i + j]);
    let n = seen.get(k); if (n === undefined) { n = at.length; seen.set(k, n); at.push(i); } return n;
  });
  const size = () => 4 + 16 * at.length + 4 + order.reduce((s, m) => s + 12 + 2 * use[m].length + ((2 * use[m].length) % 4), 0);
  let spare = end - start - size();
  if (spare < 0) throw new Error(`sport: ${-spare} bytes too many`);
  while (spare % 16) { use[order[0]].push(0, 0, 0, 0, 0, 0); spare = end - start - size(); }         // triangles without an area
  if (spare < 0) throw new Error('sport: no room left');
  for (; spare > 0; spare -= 16) at.push(at[0]);
  if (at.length > 65535) throw new Error('sport: too many points');
  let o = start;
  dv.setUint32(o, at.length, true); o += 4;
  for (const i of at) { for (let j = 0; j < 8; j++) dv.setUint16(o + 2 * j, points[8 * i + j], true); o += 16; }
  dv.setUint32(o, order.length, true); o += 4;
  order.forEach((mat, i) => {
    out.set(heads[i], o); dv.setUint32(o + 4, use[mat].length, true); dv.setUint32(o + 8, 2, true); o += 12;
    for (const n of use[mat]) { dv.setUint16(o, n, true); o += 2; }
    if ((2 * use[mat].length) % 4) { dv.setUint16(o, 0, true); o += 2; }
  });
  if (o !== end) throw new Error('sport: wrong length');
}

/** {bytes, atlas, region}: the car menu file with these parts in its mesh, the body texture's pixels and what its texels are. from: the file so
 *  far; img: its body texture; region: what its texels are; d: data/sport/CAR-KIND.json */
export function sporty(from, model, img, region, d) {
  const out = Uint8Array.from(from), src = new CarFile(from, model), dv = new DataView(out.buffer), parts = words(d.points), made = parts.length / 8;
  let red = null;
  for (const name of model.meshes.Rear ? ['Exterior', 'Rear'] : ['Exterior']) {
    const m = src.oneMesh(name), n = m.positions.length / 3, V = { p: Array.from(m.positions), n: Array.from(m.normals), uv: Array.from(m.uvs) }, lists = {}, more = {};
    // Audi's plastic that is painted on this model; as: a material that gets a tone of the ramps instead
    for (const [mat, t] of Object.entries(d.repaint?.tris || {})) {
      const I = m.subs.find((s) => s.mat === +mat)?.indices, num = new Map(), list = (more[mat] = []);
      if (I) for (const k of words(t)) for (let j = 0; j < 3; j++) { const i = I[3 * k + j]; if (!num.has(i)) { num.set(i, V.p.length / 3); V.p.push(...V.p.slice(3 * i, 3 * i + 3)); V.n.push(...V.n.slice(3 * i, 3 * i + 3)); V.uv.push(...(d.repaint.as?.[mat] || d.repaint.uv)); } list.push(num.get(i)); }
    }
    for (const s of m.subs) {
      const gone = new Set([d.gone, d.repaint?.tris || {}].flatMap((g) => (g[s.mat] ? [...words(g[s.mat])] : []))); let list = s.mat === 336 ? Object.values(more).flat() : [];
      for (let i = 0; i < s.indices.length; i += 3) if (!gone.has(i / 3)) list.push(s.indices[i], s.indices[i + 1], s.indices[i + 2]);
      for (const c of d.cuts) if (c.mat === s.mat) list = cutOut(list, V, c.outline, c.within);
      lists[s.mat] = list;
    }
    if (d.wide) for (let i = 0; i < V.p.length; i += 3) { const z = V.p[i + 2], k = wider(d.wide.at, V.p[i], V.p[i + 1]); if (Math.abs(z) > d.wide.from) V.p[i + 2] = z + Math.sign(z) * k * Math.min(1, (Math.abs(z) - d.wide.from) / d.wide.over); }
    const L = src.meshLayout(name), old = n * 8, points = new Uint16Array(V.p.length / 3 * 8 + parts.length), sv = new DataView(from.buffer, from.byteOffset, from.byteLength);
    for (let i = 0; i < V.p.length / 3; i++) for (let k = 0; k < 8; k++) {
      const v = k < 3 ? V.p[3 * i + k] : k < 6 ? V.n[3 * i + k - 3] : V.uv[2 * i + k - 6];
      points[8 * i + k] = 8 * i < old && !(d.wide && k === 2) ? sv.getUint16(L.base + i * L.stride + 2 * k, true) : toHalf(v);
    }
    const first = V.p.length / 3; points.set(parts, 8 * first);
    for (const [mat, t] of Object.entries(d.tris)) if (lists[mat]) { red = mat; const list = lists[mat]; for (const i of words(t)) list.push(i + first); }
    remesh(out, model, name, points, lists);
  }
  if (!made || red === null) throw new Error('sport: no parts');
  if (d.track) {                                                 // the wheels move out with the body: [front, rear]
    const { base, stride, nv } = src.meshLayout('Tires'), t = src.mesh('Tires').positions;
    for (let i = 0; i < nv; i++) dv.setUint16(base + i * stride + 4, toHalf(t[3 * i + 2] + Math.sign(t[3 * i + 2]) * d.track[t[3 * i] < 0 ? 0 : 1]), true);
  }
  const [x, y, w, h] = d.spot, data = Uint8Array.from(img.data), what = Uint8Array.from(region), c = img.channels || 1, W = img.width || 2048, half = w / 2;
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
    const at = (y + j) * W + x + i, k = i % half; data.fill(Math.round(235 * Math.max(0, Math.min(1, (k - 4) / (half - 8)))), c * at, c * (at + 1)); what[at] = i < half ? 0 : 2;
  }
  return { bytes: out, atlas: { ...img, data }, region: what };
}
