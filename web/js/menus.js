// The own menus (Front, Silhouette, Horizon): the pictures that show the car, drawn from its 3D model in the chosen look, and the file
// that carries them onto the card together with the MMI's part and the small pictures (data/menus.pack, made from menus/ by menus/build.sh).
// Two of them stand on Audi's floor: that one comes from the user's own copy (menu_background.png), it is not part of this project.
import { project } from './carpics.js';
import { MAT } from './kzb.js';
import { decodePng, encodePng, NATIVE, ownHeader } from './png.js';
import { gaussianBlur } from './raster.js';

/** the designs: number (as the MMI's part counts them), letter in the pictures' names, words */
export const DESIGNS = { front: { no: 1, letter: 'b', label: 'Front' }, silhouette: { no: 2, letter: 'a', label: 'Silhouette' }, horizon: { no: 3, letter: 'c', label: 'Horizon' } };
export const W = 1024, H = 480;

const rad = (a) => (a * Math.PI) / 180, clamp = (v, a = 0, b = 1) => (v < a ? a : v > b ? b : v);
const smooth = (t) => t * t * (3 - 2 * t);

/** a camera that looks at `target` from `dist` away: {eye, C} */
function lookAt(yaw, pitch, dist, target) {
  const c = Math.cos(rad(pitch)), b = [c * Math.sin(rad(yaw)), Math.sin(rad(pitch)), c * Math.cos(rad(yaw))];     // back
  const r = [b[2], 0, -b[0]], l = Math.hypot(...r); r.forEach((v, i) => (r[i] = v / l));
  const u = [b[1] * r[2] - b[2] * r[1], b[2] * r[0] - b[0] * r[2], b[0] * r[1] - b[1] * r[0]];
  return { eye: target.map((v, i) => v + dist * b[i]), C: [r[0], u[0], b[0], r[1], u[1], b[1], r[2], u[2], b[2]] };
}

/** the car's size in the model's units: front, rear, half its width, top, front wheel [x, y, z], its diameter */
function sizeOf({ Exterior: e, Tires: t }) {
  const s = { front: 9, rear: -9, half: 0, top: 0 }, w = [9, 9, -9, -9];
  for (let i = 0; i < e.count; i++) { const [x, y, z] = e.positions.subarray(3 * i, 3 * i + 3); s.front = Math.min(s.front, x); s.rear = Math.max(s.rear, x); s.half = Math.max(s.half, z); s.top = Math.max(s.top, y); }
  let side = 0;                          // of the wheels only the front ones
  for (let i = 0; i < t.count; i++) { const [x, y, z] = t.positions.subarray(3 * i, 3 * i + 3); if (x > 0) continue; w[0] = Math.min(w[0], x); w[1] = Math.min(w[1], y); w[2] = Math.max(w[2], x); w[3] = Math.max(w[3], y); side = Math.max(side, z); }
  return { ...s, wheel: [(w[0] + w[2]) / 2, (w[1] + w[3]) / 2, side], tyre: w[3] - w[1] };
}

/** the camera with the whole car `width` pixels wide around x, at most `height` high, its lowest point at y */
function whole(camera, cam, x, y, width, height) {
  const box = [1e9, 1e9, -1e9, -1e9];
  for (const name of ['Exterior', 'Tires']) {
    const { positions: p, count } = camera.meshes[name], low = name === 'Tires' ? 0 : camera.dy;
    for (let i = 0; i < count; i++) { const q = project([p[3 * i], p[3 * i + 1] + low, p[3 * i + 2]], cam.eye, cam.C, 1, 0, 0); for (let k = 0; k < 2; k++) { box[k] = Math.min(box[k], q[k]); box[k + 2] = Math.max(box[k + 2], q[k]); } }
  }
  const F = Math.min(width / (box[2] - box[0]), height / (box[3] - box[1]));
  return { ...cam, F, cx: x - (F * (box[0] + box[2])) / 2, cy: y - F * box[3] };
}
/** the camera with the point p at x, y */
const pinned = (cam, F, p, x, y) => { const q = project(p, cam.eye, cam.C, F, 0, 0); return { ...cam, F, cx: x - q[0], cy: y - q[1] }; };

// ------------------------------------------------------------------ the light: made for the paint

/** what kind of paint it is, each 0..1: {light: silver to white, white, dark: nearly black, deep: a dark, strong colour} */
function paintOf(hex) {
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255), l = 0.3 * r + 0.59 * g + 0.11 * b, top = Math.max(r, g, b), low = Math.min(r, g, b), colour = top ? (top - low) / top : 0, light = smooth(clamp((l - 0.35) / 0.3));
  return { light: light * (1 - colour), white: smooth(clamp((low - 0.72) / 0.2)), dark: 1 - smooth(clamp(top / 0.35)), deep: colour * (1 - light) * smooth(clamp(top / 0.35)) };
}
/**
 * The camera with a light that suits the paint. In the car menu a white car is lit evenly and ends in plain white, which is too much on these dark pages:
 * here light paint gets less light from everywhere and more from the lamps, so that the car's lines are seen, and colours get weaker white reflections
 */
function litFor(camera) {
  const { light, white, dark, deep } = paintOf(camera.paint), m = { ...camera.materials }, p = m[MAT.PAINT], times = (v, f) => v.map((x) => x * f);
  const shine = 1 - 0.45 * light - 0.6 * deep;
  m[MAT.PAINT] = { ...p, ambient: p.ambient.map((x) => x + (Math.min(x, 0.25 + 0.27 * white) - x) * light), diffuse: p.diffuse.map((x) => (x + (0.42 + 0.23 * white - x) * light) * (1 - 0.25 * deep)), cube: times(p.cube, shine) };
  const knee = 0.7;
  return { ...camera, dark, free: (v, ...more) => camera.free({ materials: m, knee, ...v }, ...more),
    /** for a black car from the front: its grille would be lost in the dark */
    grille: Object.fromEntries(Object.entries(m).map(([id, x]) => [id, [MAT.ALU, MAT.PLASTIC, MAT.PLASTIC_DARK].includes(+id) || +id >= 350 ? { ...x, ...Object.fromEntries(['ambient', 'diffuse', 'spec', 'cube'].map((k) => [k, times(x[k], 1 + 0.8 * dark)])) } : x])) };
}

// ------------------------------------------------------------------ painting: Float32Array RGB, 0..1

const blank = () => new Float32Array(3 * W * H);
/** f(x, y) -> [r, g, b, alpha], over what is there; box: only this part */
function paint(to, f, [x0, y0, x1, y1] = [0, 0, W, H]) {
  for (let y = Math.max(0, Math.floor(y0)); y < Math.min(H, y1); y++) for (let x = Math.max(0, Math.floor(x0)); x < Math.min(W, x1); x++) {
    const c = f(x + 0.5, y + 0.5), a = c[3], i = 3 * (y * W + x);
    if (a > 0) for (let k = 0; k < 3; k++) to[i + k] = to[i + k] * (1 - a) + c[k] * a;
  }
}
/** a soft spot. stops: [[distance 0..1, alpha], ...] */
function spot(to, cx, cy, rx, ry, [r, g, b], stops) {
  paint(to, (x, y) => {
    const d = Math.hypot((x - cx) / rx, (y - cy) / ry), n = stops.findIndex(([at]) => d <= at);
    if (n < 0) return [0, 0, 0, stops.at(-1)[1]];
    if (!n) return [r, g, b, stops[0][1]];
    const [p, q] = [stops[n - 1], stops[n]];
    return [r, g, b, p[1] + ((q[1] - p[1]) * (d - p[0])) / (q[0] - p[0])];
  }, [cx - rx, cy - ry, cx + rx, cy + ry]);
}
/** a drawing (colours multiplied with the alpha) over it; bright: how much brighter */
function put(to, data, bright = 1) {
  for (let i = 0; i < W * H; i++) { const a = data[4 * i + 3]; if (a) for (let k = 0; k < 3; k++) to[3 * i + k] = to[3 * i + k] * (1 - a) + Math.min(1, data[4 * i + k] * bright); }
}
/** Audi's floor, moved down by `down` */
function ground(to, { width, height, channels, data }, down = 0) {
  const left = Math.round((width - W) / 2);
  for (let y = down; y < H; y++) for (let x = 0; x < W; x++) { const v = data[channels * (Math.min(height - 1, y - down) * width + x + left)] / 255; to.fill(v, 3 * (y * W + x), 3 * (y * W + x) + 3); }
}
const image = (to) => ({ width: W, height: H, channels: 3, data: Uint8Array.from(to, (v) => Math.round(255 * clamp(v))) });

// ------------------------------------------------------------------ the designs' pictures

const NEAR = [806, 218];              // Front's settings: where the front wheel stands
/** the car dark on the left, where the words are; most: how dark beside them */
const words = (to, most) => paint(to, (x) => { const t = x / W; return [0, 0, 0, t < 0.26 ? 1 : t < 0.42 ? 1 - ((t - 0.26) / 0.16) * (1 - most) : t < 0.62 ? most * (1 - (t - 0.42) / 0.2) : 0]; });

function front(camera, size) {
  const s = size.half / 1.54, out = blank();
  put(out, camera.free({ ...lookAt(-66, 3, 6.2 * s, [size.front + 2.34 * s, 0.75 * s * Math.max(1, size.top / (2.2 * s)) ** 1.6, 0]), F: 1630, cx: 848, cy: 255, materials: camera.grille }, W, H).data);
  words(out, 0.72 - 0.3 * camera.dark);
  return image(out);
}
/** its settings: the front wheel from close by */
function wheel(camera, size) {
  const s = size.tyre / 0.98, out = blank(), cam = lookAt(-50, 5, 9 * s, [0, 0.8 * s, 0]);
  put(out, camera.free(pinned(cam, 2700, size.wheel, ...NEAR), W, H).data, 1.1);
  paint(out, (x) => { const t = x / W; return [0, 0, 0, t < 0.3 ? 1 : t < 0.46 ? 1 - ((t - 0.3) / 0.16) * 0.25 : t < 0.72 ? 0.75 * (1 - (t - 0.46) / 0.26) : 0]; });
  return image(out);
}

const SIDE = (size) => lookAt(0, 2, 13, [(size.front + size.rear) / 2, 0.8, 0]), FOOT = 339;
function silhouette(camera, size, floor) {
  const out = blank(), car = camera.free(whole(camera, SIDE(size), 512, FOOT, 850, 262), W, H).data;
  ground(out, floor, 122);
  spot(out, 512, 192, 472, 130, [0.7, 0.73, 0.77], [[0, 0.5], [0.55, 0.16], [1, 0]]);
  // its reflection on the floor, fading out
  const mirror = new Float32Array(W * H * 4), one = [0, 1, 2, 3].map(() => new Float32Array(W * H));
  for (let y = FOOT; y < H; y++) for (let x = 0; x < W; x++) for (let k = 0; k < 4; k++) one[k][y * W + x] = car[4 * ((2 * FOOT - y - 1) * W + x) + k];
  one.forEach((c, k) => { const soft = gaussianBlur(c, W, H, 2); for (let i = 0; i < W * H; i++) mirror[4 * i + k] = soft[i] * 0.34 * clamp(1 - (Math.floor(i / W) - FOOT) / 112); });
  put(out, mirror);
  spot(out, 512, FOOT, 422, 10, [0, 0, 0], [[0, 1], [0.55, 1], [1, 0]]);
  put(out, car);
  paint(out, (x, y) => [0, 0, 0, clamp((y - 330) / 93)], [0, 330, W, H]);
  return image(out);
}
/** its settings: smaller, higher up */
function silhouetteSmall(camera, size) {
  const out = blank();
  spot(out, 512, 190, 620, 190, [0.2, 0.212, 0.231], [[0, 1], [1, 0]]);
  put(out, camera.free(whole(camera, SIDE(size), 512, 263, 600, 185), W, H).data);
  return image(out);
}

const REAR = { x: 512, y: 439, width: 372, height: 318 };
function horizon(camera, size, floor) {
  const out = blank(), s = size.half / 1.54, cam = whole(camera, lookAt(90, 9, 11 * s, [0, 0.62 * s, 0]), REAR.x, REAR.y, REAR.width, REAR.height);
  ground(out, floor);
  spot(out, 512, 440, 220, 22, [0, 0, 0], [[0, 1], [0.4, 1], [1, 0]]);
  put(out, camera.free(cam, W, H).data);
  return { menu: image(out), lamps: rearLamps(camera, cam) };
}
/** Audi's floor as a cover for the left part of pages on which the MMI draws the car itself */
function cover(floor) {
  const rgb = blank(), data = new Uint8Array(4 * W * H); ground(rgb, floor);
  for (let i = 0; i < W * H; i++) { const a = 0.96 * (1 - smooth(clamp(((i % W) - 420) / 480))); if (a) { for (let k = 0; k < 3; k++) data[4 * i + k] = Math.round(255 * rgb[3 * i + k]); data[4 * i + 3] = Math.round(255 * a); } }
  return { width: W, height: H, channels: 4, data };
}

// ------------------------------------------------------------------ Horizon's rear lamps, lit: layers over the picture

export const STEPS = 6;                       // the indicator fills from the inside out, OwnLights.STEPS in the MMI's part
const Z = 2;                                  // drawn at twice the size

/** [{name, x, y, img}]: tail lights, brake lights, the steps of the left and of the right indicator */
function rearLamps(camera, cam) {
  const x0 = REAR.x - REAR.width / 2 - 8, y0 = REAR.y - REAR.height - 8, w = Z * (REAR.width + 16), h = Z * (REAR.height + 16), n = w * h;
  const { data, lamps: rear } = camera.free({ ...cam, F: cam.F * Z, cx: Z * (cam.cx - x0), cy: Z * (cam.cy - y0) }, w, h, MAT.REAR);
  const parts = components(rear, w, h), middle = parts.filter((p) => p.x0 < w / 2 && p.x1 > w / 2 && p.y1 < h / 2);
  // the two main lamps: the largest part of each side
  const main = [0, 1].map((side) => parts.filter((p) => (p.x0 + p.x1 < w) === !side && !middle.includes(p)).sort((a, b) => b.n - a.n)[0]).filter(Boolean);
  const red = new Float32Array(n), r = new Float32Array(n), own = new Uint8Array(n), third = new Float32Array(n);
  for (const p of [...main, ...middle]) for (const i of p.at) {
    r[i] = data[4 * i]; red[i] = clamp((data[4 * i] - Math.max(data[4 * i + 1], data[4 * i + 2]) - 0.06) / 0.14);
    if (main.includes(p)) own[i] = 1; else third[i] = 1;
  }
  // the row of the indicator's lights along the lamp's upper edge, and how far from the car's middle each pixel is
  const row = new Float32Array(n), reach = [1e9, 0];
  for (const p of main) {
    const top = new Float32Array(w).fill(-1);
    for (const i of p.at) { const x = i % w, y = Math.floor(i / w); if (top[x] < 0 || y < top[x]) top[x] = y; }
    for (let x = p.x0 + 6; x <= p.x1 - 6; x++) {
      let sum = 0, k = 0; for (let q = Math.max(p.x0, x - 7); q <= Math.min(p.x1, x + 7); q++) if (top[q] >= 0) { sum += top[q]; k++; }
      if (!k) continue;
      const y = sum / k + 8, d = Math.abs(x - w / 2); reach[0] = Math.min(reach[0], d); reach[1] = Math.max(reach[1], d);
      for (let q = Math.floor(y - 5); q <= y + 5; q++) if (q >= 0 && q < h) row[q * w + x] = Math.max(row[q * w + x], clamp(2.6 - Math.abs(q + 0.5 - y)));
    }
  }
  const boxes = main.map((p) => grown(p, 24, w, h)), strip = blurIn(row, w, h, 0.7, boxes), bright = main.flatMap((p) => p.at).filter((i) => red[i] > 0.8).map((i) => r[i]).sort((a, b) => a - b), full = bright[Math.floor(0.92 * bright.length)] || 1;
  // lit in red are the bright parts of the lens; its facets in between stay dark, and so does the indicator's row
  const lens = new Float32Array(n), high = new Float32Array(n), detail = new Float32Array(n);
  for (const p of main) for (const i of p.at) { lens[i] = red[i] * Math.max(0.1, clamp((r[i] / full - 0.5) / 0.2)); detail[i] = clamp(r[i] / full, 0, 1.15); }
  for (const p of middle) for (const i of p.at) { high[i] = red[i]; detail[i] = clamp(r[i] / full, 0, 1.15); }
  const soft = blurIn(lens, w, h, 0.8, boxes), above = blurIn(high, w, h, 1.2, middle.map((p) => grown(p, 24, w, h)));
  /** of(i): the light at a pixel; within: the part of the drawing that has any (grown by the room for the light around it) */
  const layer = (of, lo, hi, gain, glow, colour, power, { x0: ax, y0: ay, x1: ex, y1: ey }, room) => {
    const X = Math.floor(ax / Z) - room, Y = Math.floor(ay / Z) - room, bw = Math.ceil((ex + 1) / Z) + room - X, bh = Math.ceil((ey + 1) / Z) + room - Y, m = bw * bh;
    const out = new Float32Array(4 * m), shine = new Float32Array(m), big = new Float32Array(m), at = new Float32Array(m);
    for (let y = ay; y <= ey; y++) for (let x = ax; x <= ex; x++) {
      const i = y * w + x, v = of(i, x); if (!v) continue;
      const o = (Math.floor(y / Z) - Y) * bw + Math.floor(x / Z) - X; big[o] += v / (Z * Z); at[o] += (clamp(detail[i] * gain) * v) / (Z * Z);
    }
    for (let o = 0; o < m; o++) if (big[o]) for (let k = 0; k < 3; k++) out[4 * o + k] = big[o] * lo[k] + at[o] * (hi[k] - lo[k]);
    for (const [sigma, much] of glow) { const b = gaussianBlur(big, bw, bh, sigma); for (let i = 0; i < m; i++) shine[i] += much * b[i]; }
    for (let i = 0; i < m; i++) { const g = clamp(shine[i] * power, 0, 0.85), left = 1 - big[i]; if (g) { for (let k = 0; k < 3; k++) out[4 * i + k] += g * colour[k] * left; } out[4 * i + 3] = big[i] + 0.55 * g * left; }
    return { a: out, w: bw, h: bh, x: X + x0, y: Y + y0 };
  };
  const cut = (name, l, box) => cutOut(name, l.a, l.w, l.h, l.x, l.y, box), join = (list) => list.reduce((a, b) => ({ x0: Math.min(a.x0, b.x0), y0: Math.min(a.y0, b.y0), x1: Math.max(a.x1, b.x1), y1: Math.max(a.y1, b.y1) }));
  const lamps = join(boxes), dark = (i) => clamp(soft[i]) * (1 - 0.75 * strip[i]);
  const out = [cut('tail', layer((i) => 0.95 * dark(i), [0.75, 0.03, 0.03], [1, 0.15, 0.12], 1, [[3, 0.5], [26, 1.2]], [1, 0.1, 0.07], 0.62, lamps, 60)),
    cut('brake', layer((i) => clamp(dark(i) + above[i]), [0.95, 0.05, 0.03], [1, 0.62, 0.5], 0.95, [[3, 0.8], [12, 0.8], [34, 1.1]], [1, 0.1, 0.07], 1.25, join([lamps, ...middle.map((p) => grown(p, 24, w, h))]), 80))];
  for (const [side, name] of ['left', 'right'].entries()) {
    const steps = [];
    for (let k = 1; k <= STEPS; k++) {
      const to = reach[0] + ((reach[1] - reach[0]) * k) / STEPS;
      steps.push(layer((i, x) => strip[i] && strip[i] * clamp((to - Math.abs(x - w / 2)) / 4 + 0.5), [1, 0.66, 0.1], [1, 0.66, 0.1], 1, [[2.5, 0.9], [9, 1.1], [24, 1]], [1, 0.45, 0.02], 1.1, boxes[side], 50));
    }
    const box = bounds(steps.at(-1).a, steps[0].w, steps[0].h);                          // all steps in the same place
    steps.forEach((s, k) => out.push(cut(name + (k + 1), s, box)));
  }
  return out;
}
/** a part's box with room around it */
const grown = (p, by, w, h) => ({ x0: Math.max(0, p.x0 - by), y0: Math.max(0, p.y0 - by), x1: Math.min(w - 1, p.x1 + by), y1: Math.min(h - 1, p.y1 + by) });
/** gaussianBlur, only in these boxes; elsewhere there is nothing */
function blurIn(src, w, h, sigma, boxes) {
  const out = new Float32Array(w * h);
  for (const { x0, y0, x1, y1 } of boxes) {
    const bw = x1 - x0 + 1, bh = y1 - y0 + 1, part = new Float32Array(bw * bh);
    for (let y = 0; y < bh; y++) part.set(src.subarray((y + y0) * w + x0, (y + y0) * w + x1 + 1), y * bw);
    const b = gaussianBlur(part, bw, bh, sigma);
    for (let y = 0; y < bh; y++) out.set(b.subarray(y * bw, (y + 1) * bw), (y + y0) * w + x0);
  }
  return out;
}
/** connected parts of a mask, gaps of up to three pixels bridged: [{x0, y0, x1, y1, n, at: [pixels]}] */
function components(mask, w, h) {
  const seen = new Uint8Array(w * h), out = [];
  for (let s = 0; s < w * h; s++) {
    if (seen[s] || mask[s] <= 0.5) continue;
    const at = [s], p = { x0: w, y0: h, x1: 0, y1: 0, at }; seen[s] = 1;
    for (let q = 0; q < at.length; q++) {
      const x = at[q] % w, y = Math.floor(at[q] / w); p.x0 = Math.min(p.x0, x); p.x1 = Math.max(p.x1, x); p.y0 = Math.min(p.y0, y); p.y1 = Math.max(p.y1, y);
      for (let b = Math.max(0, y - 4); b <= Math.min(h - 1, y + 4); b++) for (let a = Math.max(0, x - 4); a <= Math.min(w - 1, x + 4); a++) { const i = b * w + a; if (!seen[i] && mask[i] > 0.5) { seen[i] = 1; at.push(i); } }
    }
    p.n = at.length; if (p.n > 30) out.push(p);
  }
  return out;
}
const strength = (a, i) => Math.max(a[4 * i], a[4 * i + 1], a[4 * i + 2], a[4 * i + 3]);
function bounds(a, w, h) {
  let [x0, y0, x1, y1] = [w, h, 0, 0];
  for (let i = 0; i < w * h; i++) if (strength(a, i) > 1 / 255) { const x = i % w, y = Math.floor(i / w); x0 = Math.min(x0, x); x1 = Math.max(x1, x + 1); y0 = Math.min(y0, y); y1 = Math.max(y1, y + 1); }
  return x1 > x0 ? [x0, y0, x1, y1] : [0, 0, 1, 1];
}
function cutOut(name, a, w, h, left, top, [x0, y0, x1, y1] = bounds(a, w, h)) {
  const width = x1 - x0, height = y1 - y0, data = new Uint8Array(4 * width * height);
  for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
    const i = (y + y0) * w + x + x0, o = 4 * (y * width + x), s = Math.min(1, strength(a, i));
    if (s > 0) { for (let k = 0; k < 3; k++) data[o + k] = Math.round(255 * clamp(a[4 * i + k] / s)); data[o + 3] = Math.round(255 * s); }
  }
  return { name: 'lamp_' + name, x: x0 + left, y: y0 + top, img: { width, height, channels: 4, data } };
}

// ------------------------------------------------------------------ all of them, and the file for the card

/** the pictures of these designs (letters): {pictures: {name: image}, places: {lamp: [x, y]}}. camera: from pictureCamera; floor: Audi's background, a decoded picture; only: just the main menus */
export function menuPictures(camera, floor, designs = 'abc', only = false) {
  const size = sizeOf(camera.meshes), pictures = {}, places = {};
  camera = litFor(camera);
  if (designs.includes('b')) { pictures.b_menu = front(camera, size); if (!only) pictures.b_page_11 = wheel(camera, size); }
  if (designs.includes('a')) { pictures.a_menu = silhouette(camera, size, floor); if (!only) pictures.a_page_11 = silhouetteSmall(camera, size); }
  if (designs.includes('c')) {
    const { menu, lamps } = horizon(camera, size, floor);
    pictures.c_menu = menu; if (!only) pictures.c_shade = cover(floor);
    for (const { name, x, y, img } of lamps) { pictures['c_' + name] = img; places[name] = [x, y]; }
  }
  return { pictures, places };
}

const text = (s) => new TextEncoder().encode(s);
/**
 * One file with everything the MMI needs: a line "NAME SIZE" for each file, an empty line, then their bytes one after another (sd_package/mod/a4carmenu/sha256.py
 * takes it apart). design: a key of DESIGNS, the one it starts with; fixed: {name: bytes}, the jar and the pictures that are the same for every car
 */
export async function menusFile(camera, floor, design, fixed) {
  const { pictures, places } = menuPictures(camera, decodePng(floor)), files = { ...fixed };
  for (const [name, img] of Object.entries(pictures)) files[name + '.png'] = await encodePng(img, ownHeader(img), Infinity, NATIVE);
  files['lamps.txt'] = text(Object.entries(places).map(([n, at]) => `${n}=${at.join(' ')}\n`).join(''));
  files['own.txt'] = text(`theme=${DESIGNS[design].no}\n`);
  return packFiles(files);
}

/** {name: bytes} as one file */
export function packFiles(files) {
  const names = Object.keys(files).sort(), head = text(names.map((n) => `${n} ${files[n].length}\n`).join('') + '\n');
  const out = new Uint8Array(names.reduce((n, k) => n + files[k].length, head.length)); let at = head.length;
  out.set(head); for (const n of names) { out.set(files[n], at); at += files[n].length; }
  return out;
}
/** and back */
export function unpackFiles(pack) {
  const names = [], out = {};
  let at = 0;
  for (;;) {
    const end = pack.indexOf(10, at), line = new TextDecoder().decode(pack.subarray(at, end));
    at = end + 1;
    if (!line) break;
    names.push(line.split(' '));
  }
  for (const [n, size] of names) { out[n] = pack.slice(at, at + +size); at += +size; }
  if (at !== pack.length) throw new Error('the pack of the own menus is damaged');
  return out;
}
