// The red reflectors in the rear bumper, taken out: the bumper is closed there. In every car each of them is a piece of its own in the
// rear lamps' material, below the lamp and across the bumper. The red field of an S or RS lettering has that material too, but is small.
import { CarFile, MAT } from './kzb.js';
import { cutOut, remesh } from './sport.js';
import { toHalf } from './wheels.js';

/** the pieces a triangle list falls into: [[triangle, ...], ...] */
export function pieces({ positions: P }, indices) {
  const places = new Map(), up = [], root = (a) => { while (up[a] !== a) a = up[a] = up[up[a]]; return a; };
  const place = (i) => { const k = [0, 1, 2].map((c) => P[3 * i + c].toFixed(3)).join(); if (!places.has(k)) { places.set(k, up.length); up.push(up.length); } return places.get(k); };
  const at = Array.from(indices, place), out = new Map();
  for (let t = 0; t < at.length; t += 3) for (const k of [1, 2]) up[root(at[t + k])] = root(at[t]);
  for (let t = 0; t < at.length; t += 3) { const r = root(at[t]); if (!out.has(r)) out.set(r, []); out.get(r).push(t / 3); }
  return [...out.values()];
}

/** the reflectors in a mesh: the numbers of their triangles in the rear lamps' list, one list for each */
export function reflectorsIn(mesh) {
  const I = mesh.subs.find((s) => s.mat === MAT.REAR)?.indices, P = mesh.positions; if (!I) return [];
  const all = pieces(mesh, I).map((tris) => {
    const b = { tris, x0: Infinity, y0: Infinity, y1: -Infinity, z0: Infinity, z1: -Infinity };
    for (const t of tris) for (let j = 0; j < 3; j++) { const i = 3 * I[3 * t + j], [x, y, z] = [P[i], P[i + 1], P[i + 2]]; b.x0 = Math.min(b.x0, x); b.y0 = Math.min(b.y0, y); b.y1 = Math.max(b.y1, y); b.z0 = Math.min(b.z0, z); b.z1 = Math.max(b.z1, z); }
    return b;
  }).filter((b) => b.x0 > 0), lamps = Math.min(...all.filter((b) => b.y1 - b.y0 > 0.15).map((b) => b.y0));         // the lamps are much higher
  return all.filter((b) => b.z1 - b.z0 > 0.2 && b.y1 < lamps).map((b) => b.tris);
}

const INNER = 0.045, OUTER = 0.015, OVER = 0.003;            // OVER: the new surface reaches this far over the body's edge, so that no gap is seen
/** how far above and below the reflector the new surface begins */
const MARGINS = [0.012, 0.012];
/** what the place becomes, by car and bumpers (else `all`):
 *  smooth: the bumper between two lines, just above and just below what the reflector is part of: a groove across the whole bumper and on to
 *    the wheel in the A4s, a hollow in the Q5 and the Q2. [[x, z, y above, y below], ...] from the car's middle to the side.
 *    beside: only from the reflector's inner end; ny: how much it looks upwards, from above to below; bulge: how far it stands out between them;
 *    whole: with a new surface from the middle to the side; still: only the light on it changes, not its shape
 *  part: it belongs to the cladding ('dark'), or its upper part to the paint and its lower one to the cladding ('split')
 *  gone: one of our own, on a flat panel: it is left out */
const GROOVE = {
  AU492: [[3.535, 0, 0.766, 0.694], [3.48, 0.7, 0.764, 0.688], [3.45, 0.82, 0.763, 0.687], [3.418, 0.91, 0.764, 0.685], [3.36, 1.02, 0.762, 0.68], [3.21, 1.14, 0.745, 0.665], [3.1, 1.187, 0.73, 0.655], [3.0, 1.22, 0.722, 0.645], [2.9, 1.247, 0.712, 0.636], [2.8, 1.271, 0.702, 0.626], [2.7, 1.294, 0.692, 0.617], [2.64, 1.306, 0.687, 0.615]],
  AU491: [[3.535, 0, 0.766, 0.694], [3.48, 0.7, 0.764, 0.688], [3.45, 0.82, 0.763, 0.687], [3.418, 0.91, 0.766, 0.685], [3.36, 1.02, 0.766, 0.67], [3.21, 1.143, 0.77, 0.654], [3.1, 1.186, 0.775, 0.672], [3.0, 1.214, 0.782, 0.69], [2.9, 1.239, 0.787, 0.695], [2.8, 1.262, 0.787, 0.688], [2.7, 1.287, 0.772, 0.68], [2.62, 1.31, 0.75, 0.675]],
};
const Q2 = { smooth: [[3.32, 0.6, 1.035, 1.024], [3.28, 0.88, 1.038, 1.008], [3.262, 0.95, 1.045, 1.0], [3.249, 1.0, 1.062, 0.995], [3.187, 1.15, 1.072, 0.987], [3.09, 1.31, 1.066, 0.982], [3.05, 1.35, 1.045, 0.982], [3.0, 1.4, 1.01, 0.989]], ny: 'above', still: true };
const Q5 = { smooth: [[3.569, 0, 1.049, 0.928], [3.548, 0.41, 1.049, 0.928], [3.523, 0.52, 1.049, 0.928], [3.437, 0.98, 1.047, 0.928], [3.2, 1.3, 1.047, 0.928], [3.137, 1.36, 1.05, 0.928], [2.96, 1.42, 1.046, 0.93], [2.82, 1.462, 1.045, 0.93]], ny: [0.19, 0.19, 0.17, 0.15, 0.1, 0.03, 0.01], bulge: [-0.015, -0.012, -0.007, -0.004, -0.001, 0, 0], whole: true };
const PLACE = {
  AU492: { a4: { smooth: GROOVE.AU492 }, all: { smooth: GROOVE.AU492, beside: true }, rs4: { part: 'dark' } },
  AU491: { a4: { smooth: GROOVE.AU491 }, all: { smooth: GROOVE.AU491, beside: true }, rs4: { part: 'dark' } },
  AU496: { all: { part: 'dark' } }, AU276: { all: Q2 }, AU426: { all: Q5 }, AU736: { a4: { part: 'split' } },
  AU493: { rs: { gone: true } }, AU494: { rs: { gone: true } },
};

/** the edges of what is closed, seen along x, from the reflector's points [[z, y], ...] (z > 0): the car's middle on the left */
function edges(at, [above, below]) {
  const z0 = Math.min(...at.map((p) => p[0])), z1 = Math.max(...at.map((p) => p[0]));
  const hull = (points, up) => {               // the outline on one side: from left to right, bent outwards only
    const out = [];
    for (const p of [...points].sort((a, b) => a[0] - b[0] || up * (b[1] - a[1]))) {
      if (out.length && p[0] - out.at(-1)[0] < 1e-4) continue;
      while (out.length > 1) { const [a, b] = out.slice(-2); if (up * ((b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])) < 0) break; out.pop(); }
      out.push(p);
    }
    return out;
  };
  const line = (h) => (z) => { let k = 0; while (k < h.length - 2 && z > h[k + 1][0]) k++; const [a, b] = [h[k], h[k + 1]]; return a[1] + ((b[1] - a[1]) * (z - a[0])) / (b[0] - a[0]); };
  // its ends are often slanted or round: towards them the long sides are extended
  const long = z1 - z0, side = (up) => {
    const l = line(hull(at, up)), out = (z, a, b) => l(a) + ((l(b) - l(a)) * (z - a)) / (b - a), a = z0 + 0.3 * long, b = z0 + 0.6 * long, c = z0 + 0.85 * long;
    return (z) => (z < a ? out(z, a, b) : z > c ? (up > 0 ? Math.max : Math.min)(out(z, b, c), z < z1 ? l(z) : -up * Infinity) : l(z)) + (up > 0 ? above : -below);
  };
  return { from: z0 - INNER, to: z1 + OUTER, top: side(1), low: side(-1) };
}

/** the file with its reflectors gone and the hollows they are in closed: what the bumper is like next to them, towards the car's middle,
 *  goes on to the corner. bumpers: see bumpers.js; body: the body texture's pixels, region: what its texels are (1: paint) */
export function withoutReflectors(from, model, bumpers, body, region) {
  // as fine as there is room for in the file
  for (const size of [[10, 16], [8, 12], [6, 9]]) try { return taken(from, model, bumpers, body, region, size); } catch (e) { if (!/too many|no room/.test(e.message) || size[0] === 6) throw e; }
}
function taken(from, model, bumpers, body, region, [COLS, ROWS]) {
  const data = Uint8Array.from(body.data), what = Uint8Array.from(region), src = new CarFile(from, model), out = Uint8Array.from(from), names = model.meshes.Rear ? ['Exterior', 'Rear'] : ['Exterior'], S = body.width || 2048, ch = body.channels || 1;
  const all = names.map((n) => src.oneMesh(n)), ext = all[0], paint = ext.subs.filter((s) => s.mat === MAT.PAINT).flatMap((s) => Array.from(s.indices)), P = ext.positions;
  const texel = (u, v) => { const i = Math.min(S - 1, Math.max(0, Math.floor((1 - v) * S))) * S + Math.min(S - 1, Math.max(0, Math.floor(u * S))); return region[i] === 1 ? data[ch * i] : -1; };
  /** the body itself, not the trims of an S or RS model, which have the paint's material but another place in the texture */
  const isBody = (V, uvs) => texel((uvs[2 * V[0]] + uvs[2 * V[1]] + uvs[2 * V[2]]) / 3, (uvs[2 * V[0] + 1] + uvs[2 * V[1] + 1] + uvs[2 * V[2] + 1]) / 3) >= 0;
  const flat = (u, v) => { const t = [[0, 0], [3, 0], [-3, 0], [0, 3], [0, -3]].map(([a, b]) => texel(u + a / S, v + b / S)); return Math.min(...t) >= 0 && Math.max(...t) - Math.min(...t) < 6 ? t[0] : -1; };
  const place = PLACE[model.id]?.[bumpers] || PLACE[model.id]?.all, patches = [], gone = all.map((m) => {
    const I = m.subs.find((s) => s.mat === MAT.REAR)?.indices, found = reflectorsIn(m);
    for (const tris of found) {
      const corners = tris.flatMap((t) => [0, 1, 2].map((j) => I[3 * t + j])), xyz = corners.map((i) => Array.from(m.positions.slice(3 * i, 3 * i + 3))), mid = [0, 1, 2].map((c) => xyz.reduce((s, p) => s + p[c], 0) / xyz.length);
      patches.push((!place && !/^AU37/.test(model.id) && patch(xyz, mid)) || { ...painted(m, corners, mid), xyz, side: Math.sign(mid[2]), mid });
    }
    return new Set(found.flat());
  });

  /** the paint next to it: where in the body texture the middle one of the tones around is */
  function toneAt(mid, want) {
    const near = [];
    for (let t = 0; t < paint.length; t += 3) {
      const at = (A, n, c) => (A[n * paint[t] + c] + A[n * paint[t + 1] + c] + A[n * paint[t + 2] + c]) / 3;
      if (Math.hypot(...mid.map((v, c) => v - at(P, 3, c))) < 0.4) { const u = at(ext.uvs, 2, 0), v = at(ext.uvs, 2, 1), tone = flat(u, v); if (tone >= 0) near.push([tone, u, v]); }
    }
    if (!near.length) throw new Error('reflectors: no paint next to them');
    near.sort((a, b) => a[0] - b[0]);
    return near[want === undefined ? near.length >> 1 : near.reduce((best, v, i) => (Math.abs(v[0] - want) < Math.abs(near[best][0] - want) ? i : best), 0)].slice(1);
  }
  /** the reflector itself, in the paint */
  function painted(m, corners, mid) { return { points: corners.map((i) => [...m.positions.slice(3 * i, 3 * i + 3), ...m.normals.slice(3 * i, 3 * i + 3)]), tris: corners.map((_, k) => k), uv: toneAt(mid) }; }
  /** the body near a reflector: a function of z (from the middle outwards) and y that gives [x, normal, texture], or null where it is not painted */
  function bodyAt(x0, side) {
    const here = [];
    for (let t = 0; t < paint.length; t += 3) { const V = [paint[t], paint[t + 1], paint[t + 2]]; if (V.some((i) => P[3 * i] >= x0) && V.some((i) => side * P[3 * i + 2] > -0.05) && isBody(V, ext.uvs)) here.push(V); }
    return (z, y) => {
      let best = null;
      for (const V of here) {
        const [a, b, c] = V.map((i) => [side * P[3 * i + 2], P[3 * i + 1]]), d = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]); if (Math.abs(d) < 1e-12) continue;
        const u = ((z - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (y - a[1])) / d, v = ((b[0] - a[0]) * (y - a[1]) - (z - a[0]) * (b[1] - a[1])) / d, w = [1 - u - v, u, v]; if (Math.min(...w) < -1e-4) continue;
        const sum = (A, k) => w.reduce((s, q, j) => s + q * A[3 * V[j] + k], 0), x = sum(P, 0); if (sum(ext.normals, 0) > 0 && (!best || x > best[0])) { const uv = [0, 1].map((k) => w.reduce((s, q, j) => s + q * ext.uvs[2 * V[j] + k], 0)); best = [x, sum(ext.normals, 0), sum(ext.normals, 1), side * sum(ext.normals, 2), ...uv]; }
      }
      return best;
    };
  }
  /** the A3s: the reflectors end an edge that goes across the whole bumper. It goes with them, as on the S3 before 2016: from just above the edge
   *  to just below it the bumper is smooth. Audi's points move for it, none are new */
  function smooth(V, xyz, side, list) {
    const zs = xyz.map((p) => side * p[2]), z0 = Math.min(...zs), z1 = Math.max(...zs), at = bodyAt(Math.min(...xyz.map((p) => p[0])) - 0.15, side), n = 40, step = (z1 + 0.025) / n, lines = [];
    const start = Math.max(...xyz.filter((p) => side * p[2] < z0 + 0.3 * (z1 - z0)).map((p) => p[1])), first = Math.floor((z0 - 0.03) / step);
    const tip = (z) => (z > z1 - 0.08 ? 0.025 : 0);           // at its outer end the hollow's rim runs over the edge's lines
    /** the edge at z: [y above, y below], looked for from y downwards */
    const edge = (z, y) => {
      let top = null, up = false;
      for (let k = 0; k < 220; k++, y -= 0.001) {
        const s = at(z, y), ny = s ? s[2] : 0;
        if (top === null) { if (s && (ny < -0.2 || ny > 0.02)) { top = y + 0.005; up = ny > 0.02; } } else if (s && ny > 0.02) up = true; else if (up && s && ny < -0.1) return [top, y - 0.002];
      }
      return null;
    };
    for (const way of [-1, 1]) for (let i = way < 0 ? first : first + 1, y = way < 0 ? start : lines[first][0]; i >= 0 && i <= n; i += way) { lines[i] = edge(i * step, y + 0.03) || lines[i - way]; if (!lines[i]) throw new Error('reflectors: no edge next to them'); y = lines[i][0]; }
    const rows = lines.map(([a, b], i) => { const near = (k) => { const l = lines.slice(Math.max(0, i - 2), i + 3).map((v) => v[k]).sort((p, q) => p - q); return l[l.length >> 1]; }, top = near(0), low = near(1); return { top, low, a: at(i * step, top), b: at(i * step, low) }; });
    const mix = (a, b, t) => a + (b - a) * t;
    // Audi drew the edge's shadow into the paint's texture: between the tones above and below it, that goes too
    const tones = (way) => { const raw = rows.map((v, i) => { const own = []; for (const d of [0.008, 0.011, 0.014, 0.017]) { const p = at(i * step, way > 0 ? v.top + d : v.low - d), t = p ? texel(p[4], p[5]) : -1; if (t >= 0) own.push(t); } return own.sort((a, b) => b - a)[own.length >> 1]; }); return raw.map((_, i) => { const l = raw.slice(Math.max(0, i - 4), i + 5).filter((v) => v !== undefined).sort((a, b) => a - b); return l[l.length >> 1]; }); };
    const above = tones(1), below = tones(-1).map((v, i) => v ?? above[i]), inside = (z, y) => { const q = Math.min(n - 1e-6, z / step), k = Math.floor(q), t = q - k, top = mix(rows[k].top, rows[k + 1].top, t), low = mix(rows[k].low, rows[k + 1].low, t); return y > top + 0.006 + tip(z) || y < low - 0.004 - tip(z) ? null : mix(mix(above[k], above[k + 1], t), mix(below[k], below[k + 1], t), Math.min(1, Math.max(0, (top - y) / (top - low)))); };
    for (let t = 0; t < list.length; t += 3) {
      const I = list.slice(t, t + 3), at3 = I.map((i) => [side * V.p[3 * i + 2], V.p[3 * i + 1]]);
      if (!I.every((i) => V.body[i] && V.p[3 * i] > 2) || at3.some(([z]) => z < -0.05 || z > z1 + 0.15) || at3.every(([, y]) => y > rows[0].top + 0.05) || at3.every(([, y]) => y < rows[n].low - 0.05)) continue;
      const uv = I.map((i) => [V.uv[2 * i] * S, (1 - V.uv[2 * i + 1]) * S]), [a, b, c] = uv, d = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]); if (Math.abs(d) < 1e-9) continue;
      const long = Math.max(...uv.map((p, k) => Math.hypot(p[0] - uv[(k + 1) % 3][0], p[1] - uv[(k + 1) % 3][1]))), slack = Math.min(1, (1.5 * long) / Math.abs(d));       // a little over the triangle's edge, for the texture's filter
      for (let y = Math.floor(Math.min(a[1], b[1], c[1])) - 2; y <= Math.max(a[1], b[1], c[1]) + 2; y++) for (let x = Math.floor(Math.min(a[0], b[0], c[0])) - 2; x <= Math.max(a[0], b[0], c[0]) + 2; x++) {
        const px = x + 0.5, py = y + 0.5, u = ((px - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (py - a[1])) / d, v = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / d, w = [1 - u - v, u, v]; if (Math.min(...w) < -slack || x < 0 || y < 0 || x >= S || y >= S) continue;
        const z = Math.max(0, w.reduce((s, q, k) => s + q * at3[k][0], 0)), tone = z > z1 + 0.02 ? null : inside(z, w.reduce((s, q, k) => s + q * at3[k][1], 0)), i = y * S + x;
        if (tone !== null && region[i] === 1) for (let k = 0; k < Math.min(3, ch); k++) data[ch * i + k] = Math.round(tone);
      }
    }
    const middle = [0, 1, 2].map((c) => xyz.reduce((s, p) => s + p[c], 0) / xyz.length), want = inside(side * middle[2], middle[1]);
    for (let i = 0; i < V.p.length / 3; i++) {
      const z = side * V.p[3 * i + 2], y = V.p[3 * i + 1];
      if (z < (side > 0 ? 0 : 1e-6) || z > z1 + 0.05 || V.p[3 * i] < 2) continue;
      const q = Math.min(n - 1e-6, z / step), k = Math.floor(q), t = q - k, A = rows[k], B = rows[k + 1], top = mix(A.top, B.top, t), low = mix(A.low, B.low, t);
      const more = tip(z); if (y > top + more || y < low - more || !V.body[i]) continue;
      const d = (top - y) / (top - low), value = (c) => mix(mix(A.a[c], B.a[c], t), mix(A.b[c], B.b[c], t), c ? Math.min(1, Math.max(0, d)) : d), fade = Math.min(1, Math.max(0, (z1 + 0.05 - z) / 0.03)), N = [1, 2, 3].map(value), l = Math.hypot(...N);
      if (z <= z1 + 0.02) V.p[3 * i] = value(0);
      const own = V.n.slice(3 * i, 3 * i + 3), to = [N[0] / l, N[1] / l, (side * N[2]) / l], w = z <= z1 + 0.02 ? 1 : fade; for (let c = 0; c < 3; c++) V.n[3 * i + c] = mix(own[c], to[c], w);
      V.moved.add(i);
    }
    return want === null ? undefined : toneAt(middle, want);
  }
  /** the bumper between two lines, see PLACE. Seen from outside at 45 degrees: along the car's corner s goes from the middle to the side, d outwards */
  function between(V, xyz, side, lists, list, { smooth: line, beside, ny, bulge, still, whole }) {
    const R = Math.SQRT1_2, sd = (x, z) => [(z - x) * R, (z + x) * R], here = [], n = 60;
    for (let t = 0; t < paint.length; t += 3) { const I = [paint[t], paint[t + 1], paint[t + 2]]; if (I.every((i) => P[3 * i] > 2 && side * P[3 * i + 2] > -0.05) && I.some((i) => P[3 * i + 1] < 1.2) && isBody(I, ext.uvs)) here.push(I.map((i) => ({ i, y: P[3 * i + 1], ...((v) => ({ s: v[0], d: v[1] }))(sd(P[3 * i], side * P[3 * i + 2])) }))); }
    const at = (s, y) => {
      let best = null;
      for (const [a, b, c] of here) {
        const e = (b.s - a.s) * (c.y - a.y) - (c.s - a.s) * (b.y - a.y); if (Math.abs(e) < 1e-12) continue;
        const u = ((s - a.s) * (c.y - a.y) - (c.s - a.s) * (y - a.y)) / e, v = ((b.s - a.s) * (y - a.y) - (s - a.s) * (b.y - a.y)) / e, w = [1 - u - v, u, v]; if (Math.min(...w) < -1e-4) continue;
        const sum = (A, m, k) => w[0] * A[m * a.i + k] + w[1] * A[m * b.i + k] + w[2] * A[m * c.i + k], d = w[0] * a.d + w[1] * b.d + w[2] * c.d;
        if (!best || d > best[0]) best = [d, sum(ext.normals, 3, 0), sum(ext.normals, 3, 1), side * sum(ext.normals, 3, 2), sum(ext.uvs, 2, 0), sum(ext.uvs, 2, 1)];
      }
      return best;
    };
    const knots = line.map(([x, z, top, low]) => [sd(x, z)[0], top, low]), first = beside ? Math.min(...xyz.map((p) => sd(p[0], side * p[2])[0])) - 0.003 : knots[0][0] - 0.01, last = knots.at(-1)[0], step = (last - first) / n;
    const lines = (s) => { let k = 0; while (k < knots.length - 2 && s > knots[k + 1][0]) k++; const [a, b] = [knots[k], knots[k + 1]], t = (s - a[0]) / (b[0] - a[0]); return [a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t]; };
    const fill = (l) => l.map((v, i) => v ?? l.slice(0, i).reverse().find((x) => x != null) ?? l.slice(i).find((x) => x != null)), mix = (a, b, t) => a + (b - a) * t;
    const S0 = Array.from({ length: n + 1 }, (_, i) => first + i * step), T = fill(S0.map((s) => at(s, lines(s)[0]))), B = ny === 'above' ? T : fill(S0.map((s) => at(s, lines(s)[1])));
    const tones = (up) => { const raw = fill(S0.map((s) => { const own = [0.004, 0.008, 0.012, 0.016].map((e) => at(s, lines(s)[up ? 0 : 1] + (up ? e : -e))).map((p) => (p ? texel(p[4], p[5]) : -1)).filter((t) => t >= 0).sort((a, b) => b - a); return own[own.length >> 1]; })); return raw.map((_, i) => { const l = raw.slice(Math.max(0, i - 4), i + 5).sort((a, b) => a - b); return l[l.length >> 1]; }); };
    const even = (l, by) => l.map((_, i) => { const w = l.slice(Math.max(0, i - by), i + by + 1); return w.reduce((a, b) => a + b, 0) / w.length; }), above = beside ? tones(true) : even(tones(true), 4), below = ny === 'above' ? above : beside ? tones(false) : even(tones(false), 4), pick = (l, t) => { const q = Math.min(l.length - 1 - 1e-6, Math.max(0, t) * (l.length - 1)), k = Math.floor(q); return mix(l[k], l[k + 1], q - k); };
    const where = (s, y) => { const q = Math.min(n - 1e-6, Math.max(0, (s - first) / step)), k = Math.floor(q), [top, low] = lines(s); return { k, e: q - k, t: (top - y) / (top - low), top, low }; };
    const toneOf = (s, y) => { const w = where(s, y); return s < first || s > last || y > w.top || y < w.low - (still ? 0.01 : 0) ? null : mix(mix(above[w.k], above[w.k + 1], w.e), mix(below[w.k], below[w.k + 1], w.e), w.t); };
    // Audi's drawn shadows of the edges
    for (let t = 0; t < list.length; t += 3) {
      const I = list.slice(t, t + 3); if (!I.every((i) => V.body[i] && V.p[3 * i] > 2 && side * V.p[3 * i + 2] > -0.05 && V.p[3 * i + 1] < 1.3)) continue;
      const q = I.map((i) => [sd(V.p[3 * i], side * V.p[3 * i + 2])[0], V.p[3 * i + 1]]), uv = I.map((i) => [V.uv[2 * i] * S, (1 - V.uv[2 * i + 1]) * S]), [a, b, c] = uv, d = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]); if (Math.abs(d) < 1e-9 || q.every((p) => p[0] < first) || q.every((p) => p[0] > last)) continue;
      const long = Math.max(...uv.map((p, k) => Math.hypot(p[0] - uv[(k + 1) % 3][0], p[1] - uv[(k + 1) % 3][1]))), slack = Math.min(1, (1.5 * long) / Math.abs(d));
      for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1])) - 2); y <= Math.min(S - 1, Math.max(a[1], b[1], c[1]) + 2); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0])) - 2); x <= Math.min(S - 1, Math.max(a[0], b[0], c[0]) + 2); x++) {
        const px = x + 0.5, py = y + 0.5, u = ((px - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (py - a[1])) / d, v = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / d, w = [1 - u - v, u, v]; if (Math.min(...w) < -slack) continue;
        const tone = toneOf(w.reduce((m, h, k) => m + h * q[k][0], 0), w.reduce((m, h, k) => m + h * q[k][1], 0)), i = y * S + x; if (tone !== null && region[i] === 1) for (let k = 0; k < Math.min(3, ch); k++) data[ch * i + k] = Math.round(tone);
      }
    }
    for (let i = 0; i < V.p.length / 3; i++) {
      const x = V.p[3 * i], y = V.p[3 * i + 1], z = side * V.p[3 * i + 2]; if (!V.body[i] || x < 2 || z < (side > 0 ? 0 : 1e-6)) continue;
      const [s, d] = sd(x, z), w = where(s, y); if (s < first || s > last || y > w.top || y < w.low) continue;
      const value = (c) => mix(mix(T[w.k][c], T[w.k + 1][c], w.e), mix(B[w.k][c], B[w.k + 1][c], w.e), w.t), end = Math.min(1, (last - s) / 0.05), own = V.n.slice(3 * i, 3 * i + 3), N = [value(1), value(2), value(3)];
      if (Array.isArray(ny)) { N[0] = mix(B[w.k][1], B[w.k + 1][1], w.e); N[1] = pick(ny, w.t); N[2] = mix(B[w.k][3], B[w.k + 1][3], w.e); }
      const l = Math.hypot(...N), to = [N[0] / l, N[1] / l, (side * N[2]) / l]; for (let c = 0; c < 3; c++) V.n[3 * i + c] = mix(own[c], to[c], end);
      if (!still) { const D = bulge ? mix(B[w.k][0], B[w.k + 1][0], w.e) + pick(bulge, w.t) : value(0), by = (D - d) * end * R; V.p[3 * i] = x + by; V.p[3 * i + 2] = side * (z + by); }
      V.moved.add(i);
    }
    // a sheet right in front takes the reflector's place, over the seams between Audi's parts, too. It has a small picture of its own in the
    // body's texture, where nothing else is: with the tones just above and just below it, and as smooth between them as the bumper beside it
    const ends = xyz.map((p) => sd(p[0], side * p[2])[0]), s0 = Math.min(...ends), s1 = Math.max(...ends), f0 = whole ? knots[0][0] - 0.03 : still ? first + 0.01 : Math.max(first, s0 - (beside ? 0 : 0.05)), f1 = whole ? last - 0.002 : Math.min(last - (still ? 0.01 : 0.05), s1 + 0.035);
    if (!V.room) {
      const W = 96, H = 24, [rx, ry] = freeRoom(W + 8, H + 8), cols = Array.from({ length: W }, (_, i) => f0 + ((f1 - f0) * (i + 0.5)) / W);
      const rim = (k) => { const raw = fill(cols.map((s) => { const own = [0.001, 0.0025, 0.004].map((e) => at(s, lines(s)[k] + (k ? -e : e))).map((p) => (p ? texel(p[4], p[5]) : -1)).filter((t) => t >= 0).sort((a, b) => a - b); return own[own.length >> 1]; })); return raw.map((_, i) => { const l = raw.slice(Math.max(0, i - 3), i + 4).sort((a, b) => a - b); return l[l.length >> 1]; }); };
      const up = rim(0), down = ny === 'above' ? up : rim(1), A = even(up, still ? 12 : 2), Z = even(down, still ? 12 : 2);
      for (let y = 0; y < H + 8; y++) for (let x = 0; x < W + 8; x++) {
        const i = Math.min(W - 1, Math.max(0, x - 4)), t = Math.min(1, Math.max(0, (y - 4 + 0.5) / H)), s = cols[i], [top, low] = lines(s), next = toneOf(s, top + (low - top) * Math.min(0.999, Math.max(0.001, t))), near = beside ? Math.max(0, 1 - (W - 1 - i) / 12) : 1, o = (ry + y) * S + rx + x;
        for (let k = 0; k < Math.min(3, ch); k++) data[ch * o + k] = Math.round(mix(mix(A[i], Z[i], t), next ?? mix(A[i], Z[i], t), near));
        what[o] = 1;
      }
      V.room = [rx + 4, ry + 4, W, H];
    }
    const [rx, ry, W, H] = V.room, w = whole ? 44 : 20, h = 6, from = V.p.length / 3;
    for (let i = 0; i <= w; i++) for (let j = 0; j <= h; j++) {
      const s = f0 + ((f1 - f0) * i) / w, [top, low] = lines(s), y = top + ((low - top) * j) / h, g = where(s, y), value = (k) => mix(mix(T[g.k][k], T[g.k + 1][k], g.e), mix(B[g.k][k], B[g.k + 1][k], g.e), g.t), own = whole && at(s, y), out = own ? Math.max(0, 1 - (last - s) / 0.08) : 0, N = [value(1), Array.isArray(ny) ? pick(ny, g.t) : value(2), value(3)].map((v, k) => mix(v, own ? own[k + 1] : v, out)), l = Math.hypot(...N), d = mix(bulge ? mix(B[g.k][0], B[g.k + 1][0], g.e) + pick(bulge, g.t) : value(0), own ? own[0] : 0, out) + (model.id === 'AU491' ? 0.008 : 0.004);
      V.p.push((d - s) * R, y, side * Math.max(0, (d + s) * R)); V.n.push(N[0] / l, N[1] / l, (side * N[2]) / l); V.uv.push((rx + (W * i) / w) / S, 1 - (ry + (H * j) / h) / S);
      if (i && j) { const q = from + i * (h + 1) + j, p = q - h - 1; for (const t of [[p - 1, p, q], [p - 1, q, q - 1]]) lists[MAT.PAINT].push(...(side > 0 ? t : [t[0], t[2], t[1]])); }
    }
  }
  /** a corner of w times h texels of the body's texture that no part of the car uses */
  function freeRoom(w, h) {
    const used = new Uint8Array(S * S);
    for (const name of Object.keys(model.meshes)) {
      const m = src.mesh(name);
      for (const { indices } of m.subs) for (let t = 0; t < indices.length; t += 3) {
        const [a, b, c] = [0, 1, 2].map((j) => indices[t + j]).map((i) => [m.uvs[2 * i] * S, (1 - m.uvs[2 * i + 1]) * S]), d = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]), long = Math.max(Math.hypot(b[0] - a[0], b[1] - a[1]), Math.hypot(c[0] - b[0], c[1] - b[1]), Math.hypot(a[0] - c[0], a[1] - c[1])), slack = Math.abs(d) < 1e-6 ? Infinity : (3 * long) / Math.abs(d);
        for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1])) - 3); y <= Math.min(S - 1, Math.max(a[1], b[1], c[1]) + 3); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0])) - 3); x <= Math.min(S - 1, Math.max(a[0], b[0], c[0]) + 3); x++) {
          const u = ((x - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (y - a[1])) / d, v = ((b[0] - a[0]) * (y - a[1]) - (x - a[0]) * (b[1] - a[1])) / d; if (slack === Infinity || Math.min(u, v, 1 - u - v) > -slack) used[y * S + x] = 1;
        }
      }
    }
    const run = new Uint16Array(S);                                     // how many free ones there are above each other
    for (let y = 0; y < S; y++) for (let x = 0, wide = 0; x < S; x++) { const o = y * S + x; run[x] = used[o] || region[o] ? 0 : run[x] + 1; wide = run[x] >= h ? wide + 1 : 0; if (wide >= w) return [x - w + 1, y - h + 1]; }
    throw new Error('reflectors: no room left in the body texture');
  }
  /** the surface that closes its hollow; null where the bumper around is not all painted */
  function patch(xyz, mid) {
    const side = Math.sign(mid[2]), E = edges(xyz.map((p) => [side * p[2], p[1]]), MARGINS), xs = xyz.map((p) => p[0]), x0 = Math.min(...xs) - 0.15;
    const surface = bodyAt(x0, side);
    const Z = (i) => E.from + ((E.to - E.from) * i) / COLS, Y = (z, j) => E.top(z) + (E.low(z) - E.top(z)) * share[j];
    // the rows are where the bumper bends, next to the reflector
    const fine = Array.from({ length: 97 }, (_, k) => surface(E.from, E.top(E.from) + ((E.low(E.from) - E.top(E.from)) * k) / 96)), picked = [0, 96], bent = (v) => [6 * v[0], v[1], v[2], v[3]];
    while (picked.length <= ROWS) {
      let worst = [-1, 0];
      for (let q = 1; q < picked.length; q++) for (let k = picked[q - 1] + 1; k < picked[q]; k++) {
        const [a, b, v] = [picked[q - 1], picked[q], k].map((n) => fine[n] && bent(fine[n])), t = (k - picked[q - 1]) / (picked[q] - picked[q - 1]), off = (a && b && v ? Math.hypot(...v.map((x, c) => x - a[c] - (b[c] - a[c]) * t)) : 0) + 1e-3 * Math.min(k - picked[q - 1], picked[q] - k);
        if (off > worst[0]) worst = [off, k];
      }
      picked.push(worst[1]); picked.sort((a, b) => a - b);
    }
    const share = picked.map((k) => k / 96);
    const row = (i) => { const got = Array.from({ length: ROWS + 1 }, (_, j) => surface(Z(i), Y(Z(i), j))); for (let j = 0; j <= ROWS; j++) got[j] ||= got.slice(0, j).reverse().find(Boolean) || got.slice(j).find(Boolean); return got; };
    if (![0, 0.5, 1].every((f) => [0, 0.5, 1].every((g) => (f === 0.5 && g === 0.5) || surface(E.from + (E.to - E.from) * f, E.top(E.from + (E.to - E.from) * f) * (1 - g) + E.low(E.from + (E.to - E.from) * f) * g)))) return null;
    const L = row(0), R = row(COLS), over = (f) => { const got = Array.from({ length: COLS + 1 }, (_, i) => surface(Z(i), Y(Z(i), f))); return got.map((v, i) => v || got.slice(0, i).reverse().find(Boolean) || got.slice(i).find(Boolean)); }, T = over(0), B = over(ROWS);
    if ([L, R, T, B].some((l) => l.some((v) => !v))) return null;
    // between its four edges (Coons). The texture is the one next to it, stretched to the corner; where it goes on elsewhere, the row is there twice
    const points = [], tris = [], rows = L.flatMap((v, j) => (j && Math.hypot(v[4] - L[j - 1][4], v[5] - L[j - 1][5]) > 0.02 ? [[j, L[j - 1]], [j, v, true]] : [[j, v]])), wide = rows.length;
    for (let i = 0; i <= COLS; i++) rows.forEach(([j, tex, again], r) => {
      const e = Math.max(0, i / COLS - 0.65) / 0.35, a = e * e * (3 - 2 * e), b = share[j], z = Z(i), v = [0, 1, 2, 3].map((k) => (1 - a) * L[j][k] + a * R[j][k] + (1 - b) * T[i][k] + b * B[i][k] - ((1 - a) * (1 - b) * L[0][k] + a * (1 - b) * R[0][k] + (1 - a) * b * L[ROWS][k] + a * b * R[ROWS][k])), n = Math.hypot(v[1], v[2], v[3]);
      points.push([v[0], Y(z, j), side * z, v[1] / n, v[2] / n, (side * v[3]) / n, tex[4], tex[5]]);
      if (i && r && !again) { const q = i * wide + r, p = q - wide, two = [[p - 1, p, q], [p - 1, q, q - 1]]; for (const t of two) tris.push(...(side > 0 ? t : [t[0], t[2], t[1]])); }
    });
    const zs = Array.from({ length: COLS + 1 }, (_, i) => Math.min(E.to - OVER, Math.max(E.from + OVER, Z(i)))), outline = [...zs.map((z) => [side * z, E.top(z) - OVER]), ...[...zs].reverse().map((z) => [side * z, E.low(z) + OVER])];
    return { points, tris, outline, within: [x0, mid[1] - 0.4, side > 0 ? 0 : -9, 9, mid[1] + 0.4, side > 0 ? 9 : 0] };
  }

  /** the reflector as a part of the cladding, whose light it takes on; split: what looks upwards is the paint's */
  function dark(V, p, lists, first) {
    const I = ext.subs.filter((s) => s.mat === MAT.PLASTIC).flatMap((s) => Array.from(s.indices)), split = place.part === 'split', near = [];
    for (let t = 0; t < I.length; t += 3) { const c = [0, 1, 2].map((k) => (P[3 * I[t] + k] + P[3 * I[t + 1] + k] + P[3 * I[t + 2] + k]) / 3), d = Math.hypot(...c.map((v, k) => v - p.mid[k])); near.push([d, I[t], c]); }
    near.sort((a, b) => a[0] - b[0]);
    const i0 = near[0][1], uv = [ext.uvs[2 * i0], ext.uvs[2 * i0 + 1]], ys = p.points.map((q) => q[1]), top = Math.max(...ys);
    for (let t = 0; t < p.points.length; t += 3) {
      const three = p.points.slice(t, t + 3), paintIt = split && three.some((q) => q[4] > 0.075);
      for (const q of three) {
        const N = q.slice(3), flat = Math.hypot(N[0], N[2]), far = Math.abs(q[2]) > 1.2 ? 0 : 1, up = paintIt ? N[1] * (1 + 0.33 * far) : split ? Math.max(-0.05, Math.min(0.08, N[1] - 0.06)) : model.id === 'AU496' ? Math.max(-0.01, 0.12 - 1.8 * (q[1] - (top - 0.078))) : -0.1, side = Math.sqrt(1 - up * up) / flat;
        V.p.push(q[0], q[1], q[2]); V.n.push(N[0] * side, up, N[2] * side); V.uv.push(...(paintIt ? p.uv : uv));
      }
      lists[paintIt ? MAT.PAINT : MAT.PLASTIC].push(first + t, first + t + 1, first + t + 2);
    }
  }
  all.forEach((m, k) => {
    if (!gone[k].size && k) return;
    const L = src.meshLayout(names[k]), dv = new DataView(from.buffer, from.byteOffset, from.byteLength), n = m.positions.length / 3, V = { p: Array.from(m.positions), n: Array.from(m.normals), uv: Array.from(m.uvs) }, lists = {};
    for (const s of m.subs) { const left = s.mat === MAT.REAR && !lists[s.mat] ? Array.from(s.indices).filter((_, i) => !gone[k].has(Math.floor(i / 3))) : Array.from(s.indices); lists[s.mat] = lists[s.mat] ? lists[s.mat].concat(left) : left; }
    if (!k) for (const p of patches) {
      if (p.outline) {
        const body = [], rest = [], I = lists[MAT.PAINT]; for (let t = 0; t < I.length; t += 3) { const v = I.slice(t, t + 3); (isBody(v, V.uv) ? body : rest).push(...v); }
        lists[MAT.PAINT] = rest.concat(cutOut(body, V, p.outline, p.within));
      }
      const first = V.p.length / 3; p.first = first;
      if (place?.gone || place?.smooth) {         // its thin dark edges go with it
        const wide = place.gone ? [0.012, 0.012, 0.012] : [0.05, 0.014, place.beside ? 0.004 : 0.05], at = (i) => [V.p[3 * i], V.p[3 * i + 1], p.side * V.p[3 * i + 2]], box = [0, 1, 2].map((c) => { const l = p.xyz.map((q) => (c === 2 ? p.side * q[2] : q[c])); return [Math.min(...l) - wide[c], Math.max(...l) + Math.max(0.012, c === 1 ? 0 : wide[0])]; }), I = lists[338] || [], left = [];
        for (let t = 0; t < I.length; t += 3) { const c = [0, 1, 2].map((k) => (at(I[t])[k] + at(I[t + 1])[k] + at(I[t + 2])[k]) / 3); if (!box.every(([a, b], k) => c[k] > a && c[k] < b)) left.push(I[t], I[t + 1], I[t + 2]); }
        if (lists[338]) lists[338] = left; continue;
      }
      if (place?.part) { dark(V, p, lists, first); continue; }
      for (const q of p.points) { V.p.push(...q.slice(0, 3)); V.n.push(...q.slice(3, 6)); V.uv.push(...(p.uv || q.slice(6))); }
      for (const t of p.tris) lists[MAT.PAINT].push(first + t);
    }
    if (!k && (/^AU37/.test(model.id) || place?.smooth)) {
      V.moved = new Set(); V.body = new Uint8Array(V.p.length / 3); const I = lists[MAT.PAINT].concat(place && lists[362] || []); for (let t = 0; t < I.length; t += 3) { const v = I.slice(t, t + 3); if (t >= lists[MAT.PAINT].length || isBody(v, V.uv)) for (const i of v) V.body[i] = 1; }
      const body = lists[MAT.PAINT].slice();
      for (const p of patches) {
        if (place) { between(V, p.xyz, p.side, lists, body, place); continue; }
        const uv = smooth(V, p.xyz, p.side, body); if (uv) for (let q = 0; q < p.points.length; q++) { const o = p.first + q; V.uv[2 * o] = uv[0]; V.uv[2 * o + 1] = uv[1]; }
      }
    }
    const count = V.p.length / 3, points = new Uint16Array(8 * count);
    for (let i = 0; i < count; i++) for (let c = 0; c < 8; c++) points[8 * i + c] = i < n && !V.moved?.has(i) ? dv.getUint16(L.base + i * L.stride + 2 * c, true) : toHalf(c < 3 ? V.p[3 * i + c] : c < 6 ? V.n[3 * i + c - 3] : V.uv[2 * i + c - 6]);
    remesh(out, model, names[k], points, lists);
  });
  return { bytes: out, atlas: { ...body, data }, region: what };
}
