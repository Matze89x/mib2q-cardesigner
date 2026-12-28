// The own menus (Front, Silhouette, Horizon and the others in DESIGNS): the pictures that show the car, drawn from its 3D model in the chosen look, and the file
// that carries them onto the card together with the MMI's part and the small pictures (data/menus.pack, made from menus/ by menus/build.sh).
// Two of them stand on Audi's floor: that one comes from the user's own copy (menu_background.png), it is not part of this project.
import { project } from './carpics.js';
import { isGlass, MAT } from './kzb.js';
import { decodePng, encodePng, NATIVE, ownHeader } from './png.js';
import { glowBlur } from './raster.js';

/** the designs: number (as the MMI's part counts them), letter in the pictures' names, words */
export const DESIGNS = { front: { no: 1, letter: 'b', label: 'Front' }, silhouette: { no: 2, letter: 'a', label: 'Silhouette' }, horizon: { no: 3, letter: 'c', label: 'Horizon' },
  wheel: { no: 4, letter: 'd', label: 'Wheel' }, night: { no: 5, letter: 'e', label: 'Night' }, letters: { no: 6, letter: 'f', label: 'Letters' }, strips: { no: 7, letter: 'g', label: 'Strips' }, stage: { no: 8, letter: 'h', label: 'Stage' }, halo: { no: 9, letter: 'i', label: 'Halo' } };
export const W = 1024, H = 480;
/** words in a design's own typeface: all are in one file, each on characters of its own (menus/fonts.py, OwnFont.java); small: for small words */
export const lettering = (s, letter, small) => [...s].map((c) => { const n = c.charCodeAt(0), k = 'abcdefgh'.indexOf(letter); return k < 0 || n < 0x20 || n > 0x7e ? c : String.fromCharCode(0xe000 + (2 * k + (small ? 1 : 0)) * 0x160 + n - 0x20); }).join('');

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
const wordsAt = (x, most) => { const t = x / W; return t < 0.26 ? 1 : t < 0.42 ? 1 - ((t - 0.26) / 0.16) * (1 - most) : t < 0.62 ? most * (1 - (t - 0.42) / 0.2) : 0; };
const words = (to, most) => paint(to, (x) => [0, 0, 0, wordsAt(x, most)]);

function front(camera, size, only) {
  const s = size.half / 1.54, out = blank();
  const cam = { ...lookAt(-66, 3, 6.2 * s, [size.front + 2.34 * s, 0.75 * s * Math.max(1, size.top / (2.2 * s)) ** 1.6, 0]), F: 1630, cx: 848, cy: 255 }, drawn = camera.free({ ...cam, materials: camera.grille }, W, H);
  put(out, drawn.data);
  const most = 0.72 - 0.3 * camera.dark; words(out, most);
  return { menu: image(out), lamps: only ? [] : lit('menu', { ...drawn, shade: (x) => (1 - wordsAt(x, most)) ** 2 }, W, H, false, leftOf(camera, cam, size, false)) };
}
/** its settings: the front wheel from close by */
function wheel(camera, size) {
  const s = size.tyre / 0.98, out = blank(), cam = lookAt(-50, 5, 9 * s, [0, 0.8 * s, 0]);
  put(out, camera.free(pinned(cam, 2700, size.wheel, ...NEAR), W, H).data, 1.1);
  paint(out, (x) => { const t = x / W; return [0, 0, 0, t < 0.3 ? 1 : t < 0.46 ? 1 - ((t - 0.3) / 0.16) * 0.25 : t < 0.72 ? 0.75 * (1 - (t - 0.46) / 0.26) : 0]; });
  return image(out);
}

const SIDE = (size) => lookAt(0, 2, 13, [(size.front + size.rear) / 2, 0.8, 0]), FOOT = 339;
function silhouette(camera, size, floor, only) {
  const out = blank(), drawn = camera.free(whole(camera, SIDE(size), 512, FOOT, 850, 262), W, H, [MAT.HEADLIGHT_GLASS, MAT.REAR]), car = drawn.data;
  ground(out, floor, 122);
  spot(out, 512, 192, 472, 130, [0.73, 0.73, 0.73], [[0, 0.5], [0.55, 0.16], [1, 0]]);
  // its reflection on the floor, fading out
  const mirror = new Float32Array(W * H * 4), one = [0, 1, 2, 3].map(() => new Float32Array(W * H));
  for (let y = FOOT; y < H; y++) for (let x = 0; x < W; x++) for (let k = 0; k < 4; k++) one[k][y * W + x] = car[4 * ((2 * FOOT - y - 1) * W + x) + k];
  one.forEach((c, k) => { const soft = glowBlur(c, W, H, 2); for (let i = 0; i < W * H; i++) mirror[4 * i + k] = soft[i] * 0.34 * clamp(1 - (Math.floor(i / W) - FOOT) / 112); });
  put(out, mirror);
  spot(out, 512, FOOT, 422, 10, [0, 0, 0], [[0, 1], [0.55, 1], [1, 0]]);
  put(out, car);
  paint(out, (x, y) => [0, 0, 0, clamp((y - 330) / 93)], [0, 330, W, H]);
  return { menu: image(out), lamps: only ? [] : beside(drawn) };
}
/** the car from its left side: only that side's indicators are seen, the front one on the left */
const beside = (drawn, name = 'menu') => {
  const part = (rear) => ({ ...drawn, lamps: drawn.lamps.map((v, i) => ((i % W < W * 0.6) === rear ? 0 : v)) }), one = [lit(name, part(false), W, H, false, () => true), lit(name, part(true), W, H, true, () => true)].flat();
  return one.map((l, i) => (one.findIndex((m) => m.name === l.name) < i ? { ...l, name: l.name + '2' } : l));
};
/** its settings: smaller, on the right */
function silhouetteSmall(camera, size) {
  const out = blank(), drawn = camera.free(whole(camera, SIDE(size), 768, 279, 456, 160), W, H, [MAT.HEADLIGHT_GLASS, MAT.REAR]);
  spot(out, 768, 215, 460, 190, [0.212, 0.212, 0.212], [[0, 1], [1, 0]]); spot(out, 768, 279, 238, 7, [0, 0, 0], [[0, 1], [0.5, 1], [1, 0]]);
  put(out, drawn.data);
  return { page: image(out), lamps: beside(drawn, 'page_11') };
}

const REAR = { x: 512, y: 416, width: 352, height: 300 };
/** ASIDE: how far to the right the car stands on the settings' picture; its lamps are the main menu's, moved */
const ASIDE = 256;
function horizon(camera, size, floor, only) {
  const s = size.half / 1.54, cam = whole(camera, lookAt(90, 9, 11 * s, [0, 0.62 * s, 0]), REAR.x, REAR.y, REAR.width, REAR.height);
  const { data } = camera.free(cam, W, H), at = (by) => {
    const out = blank(), moved = by ? new Float32Array(4 * W * H) : data;
    if (by) for (let y = 0; y < H; y++) moved.set(data.subarray(4 * y * W, 4 * (y * W + W - by)), 4 * (y * W + by));
    ground(out, floor);
    if (by) paint(out, (x) => [0, 0, 0, 0.8 * (1 - smooth(clamp((x - 330) / 330)))]);         // the words' side is calm
    spot(out, 512 + by, 417, 210, 21, [0, 0, 0], [[0, 1], [0.4, 1], [1, 0]]);
    put(out, moved);
    return image(out);
  };
  return { menu: at(0), page: only ? null : at(ASIDE), lamps: rearLamps(camera, cam) };
}
// ------------------------------------------------------------------ Wheel, Night, Letters, Strips

/** RGBA picture of a drawing (colours multiplied with the alpha), only the part [x0, y0, x1, y1] */
function cutFrom(data, [x0, y0, x1, y1]) {
  const w = x1 - x0, h = y1 - y0, out = new Uint8Array(4 * w * h);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const i = 4 * ((y + y0) * W + x + x0), o = 4 * (y * w + x), a = data[i + 3];
    if (a) { for (let k = 0; k < 3; k++) out[o + k] = Math.round(255 * Math.min(1, data[i + k] / a)); out[o + 3] = Math.round(255 * a); }
  }
  return { width: w, height: h, channels: 4, data: out };
}
/** marks on an arc round x, 240, `r` away: the knob's scale; every fifth is longer */
function scale(to, cx, r) {
  for (let k = -34; k <= 34; k++) {
    const a = rad(k * 1.5), long = k % 5 ? 6 : 11, c = Math.cos(a), s = Math.sin(a), x0 = cx - (r - 8) * c, y0 = 240 + (r - 8) * s, x1 = cx - (r - 8 - long) * c, y1 = 240 + (r - 8 - long) * s;
    const seen = Math.abs(k) < 4 ? 0 : 0.5 * (1 - Math.abs(k) / 40) * clamp((y0 - 76) / 40) * clamp((430 - y0) / 20);
    if (seen) paint(to, (x, y) => { const t = clamp(((x - x0) * (x1 - x0) + (y - y0) * (y1 - y0)) / (long * long)); return [1, 1, 1, seen * clamp(1.25 - Math.hypot(x - x0 - t * (x1 - x0), y - y0 - t * (y1 - y0)))]; }, [Math.min(x0, x1) - 2, Math.min(y0, y1) - 2, Math.max(x0, x1) + 2, Math.max(y0, y1) + 2]);
  }
}
/** Wheel: the front wheel round `cx`, its tyre `d` high, dark up to `from` where the words are */
function rim(camera, size, yaw, cx, d, r, from) {
  const out = blank(), cam = lookAt(yaw, yaw ? 2 : 0, 9 * (size.tyre / 0.987), [size.wheel[0], 0.5, 0]), z = project(size.wheel, cam.eye, cam.C, 1, 0, 0)[2];
  put(out, camera.free(pinned(cam, (d * z) / size.tyre, size.wheel, cx, 240), W, H).data, 1.15);
  paint(out, (x) => { const t = x / W; return [0, 0, 0, t < from ? 1 : t < from + 0.16 ? 1 - (t - from) / 0.16 : t > 0.86 ? 5 * (t - 0.86) : 0]; });
  if (r) scale(out, cx, r);
  return image(out);
}
/** Night: the car nearly dark, its lamps lit. mark: whose lamps */
function night(camera, cam, bright, mark, shade, tint = [1, 1, 1]) {
  const out = blank(), drawn = camera.free({ ...cam, materials: camera.grille }, W, H, mark), { data, lamps } = drawn, lit = [0, 1, 2].map(() => new Float32Array(W * H));
  bright *= 0.45 + 0.55 * camera.dark;
  put(out, data.map((v, i) => (i % 4 === 3 ? v : v * bright)));
  for (let i = 0; i < W * H; i++) if (lamps[i]) for (let k = 0; k < 3; k++) lit[k][i] = Math.min(1, data[4 * i + k] * 1.6 * tint[k]) * lamps[i];
  const near = lit.map((c) => glowBlur(c, W, H, 5)), far = lit.map((c) => glowBlur(c, W, H, 17));
  for (let i = 0; i < W * H; i++) for (let k = 0; k < 3; k++) { const v = Math.max(out[3 * i + k], lit[k][i]), g = 0.45 * near[k][i] + 0.6 * far[k][i]; out[3 * i + k] = v + g * (1 - v); }
  paint(out, shade);
  return { picture: image(out), drawn };
}
/** the headlights are lit where they are bright; the rear lamps where they are red */
const LEFT = (x) => { const t = x / W; return [0, 0, 0, t < 0.3 ? 1 : t < 0.58 ? 1 - (t - 0.3) / 0.28 : 0]; };

/** Strips: the parts of the car that the functions stand on; [yaw, pitch, distance, where (front, height, side) in the car's sizes, focal length, brightness] */
const PARTS = [[-58, 5, 6, [0.5, 0.3, 0.62], 2300, 1.1], [-38, 6, 6, [2.9, 0.62, 0.72], 2300, 1.3], [-90, 2, 6, [0, 0.29, 0], 2300, 1.3], null, [68, 2, 6, [6.93, 0.2, 0.49], 2900, 1.3], [55, 6, 6, [6.68, 0.38, 0.52], 2300, 1.2]];
const STRIP = 460;
function strips(camera, size, only) {
  const s = size.half / 1.54;
  return PARTS.map((p, no) => {
    const cam = p ? { ...lookAt(p[0], p[1], p[2] * s, [size.front + ((size.rear - size.front) * p[3][0]) / 7.13, size.top * p[3][1], size.half * p[3][2]]), F: p[4], cx: STRIP / 2, cy: 240 }
      : pinned(lookAt(-20, 2, 7 * s, size.wheel), 2900 * (0.987 * s / size.tyre), size.wheel, STRIP / 2, 240);
    const rear = !!p && p[0] > 0, drawn = camera.free({ ...cam, materials: camera.grille }, STRIP, H, rear ? MAT.REAR : MAT.HEADLIGHT_GLASS), { data } = drawn, out = new Uint8Array(3 * STRIP * H), bright = p ? p[5] : 1.1;
    for (let i = 0; i < STRIP * H; i++) for (let k = 0; k < 3; k++) out[3 * i + k] = Math.round(255 * Math.min(1, 0.04 * (1 - data[4 * i + 3]) + data[4 * i + k] * bright) * (1 - 0.92 * clamp((Math.floor(i / STRIP) - 210) / 230)) * (0.4 + 0.6 * clamp((Math.floor(i / STRIP) - 20) / 60)));
    return { picture: { width: STRIP, height: H, channels: 3, data: out }, lamps: only ? [] : lit('strip' + (no + 1), drawn, STRIP, H, rear, leftOf(camera, cam, size, rear)) };
  });
}

/** the pictures of these, by letter, with their lamps; only: those of the main menu, as the page shows it, without lamps */
const LATER = {
  d: (camera, size, only) => ({ pictures: { menu: rim(camera, size, 0, 700, 545, 338, 0.36), ...(only ? {} : { page_11: rim(camera, size, 8, 800, 670, 0, 0.41) }) } }),
  e: (camera, size, only) => {
    const s = size.half / 1.54, mid = size.top * 0.32, low = (x, y) => [0, 0, 0, y < 140 ? 1 - y / 140 : y > 300 ? clamp((y - 300) / 105) : 0];
    const cam = whole(camera, lookAt(-90, 2, 10 * s, [size.front, mid, 0]), 512, 400, 700, 500), { picture: menu, drawn } = night(camera, cam, 0.6, MAT.HEADLIGHT_GLASS, low);
    if (only) return { pictures: { menu } };
    const back = whole(camera, lookAt(90, 3, 10 * s, [size.rear, mid, 0]), 712, 420, 700, 520), rear = night(camera, back, 0.6, MAT.REAR, LEFT, [1.1, 0.5, 0.5]);
    return { pictures: { menu, page_11: rear.picture }, lamps: [...lit('menu', drawn, W, H, false, leftOf(camera, cam, size, false)), ...lit('page_11', rear.drawn, W, H, true, leftOf(camera, back, size, true))] };
  },
  f: (camera, size, only) => {
    const out = blank(), mid = (size.front + size.rear) / 2, s = size.half / 1.54, box = [120, 60, 904, 460];
    spot(out, 512, 200, 740, 370, [0.16, 0.16, 0.16], [[0, 1], [1, 0]]);
    const page = out.slice();
    spot(out, 512, 390, 430, 26, [0, 0, 0], [[0, 1], [0.5, 0.9], [1, 0]]);
    const car = (yaw, mark, ...at) => { const cam = whole(camera, lookAt(yaw, 4, 11 * s, [mid, size.top * 0.28, 0]), ...at), d = camera.free({ ...cam, materials: camera.grille }, W, H, mark); return { cam, drawn: { ...d, data: d.data.map((v, i) => (i % 4 === 3 ? v : Math.min(1, v * 1.1))) } }; };
    const one = car(-42, MAT.HEADLIGHT_GLASS, 512, 436, 750, 330), pictures = { menu: image(out), car: cutFrom(one.drawn.data, box) };
    if (only) return { pictures };
    const two = car(42, MAT.REAR, 745, 400, 520, 300);
    spot(page, 745, 385, 290, 20, [0, 0, 0], [[0, 1], [0.5, 0.9], [1, 0]]); put(page, two.drawn.data);
    return { pictures: { ...pictures, page_11: image(page) }, lamps: [...lit('car', one.drawn, W, H, false, leftOf(camera, one.cam, size, false)).concat(behind('car', camera, one.cam, size)).map((l) => ({ ...l, x: l.x - box[0], y: l.y - box[1] })), ...lit('page_11', two.drawn, W, H, true, leftOf(camera, two.cam, size, true))] };
  },
  g: (camera, size, only) => {
    const s = size.half / 1.54, out = blank(), parts = strips(camera, size, only), pictures = { menu: image(blank()), ...Object.fromEntries(parts.map((p, i) => ['strip' + (i + 1), p.picture])) };
    if (only) return { pictures };
    const cam = { ...lookAt(-62, 4, 7 * s, [size.front + 1.1 * s, size.top * 0.3, 0.33 * size.half]), F: 1750, cx: 700, cy: 240 }, drawn = camera.free({ ...cam, materials: camera.grille }, W, H);
    put(out, drawn.data); paint(out, LEFT); paint(out, (x, y) => [0, 0, 0, clamp((y - 340) / 90)], [0, 340, W, H]);
    return { pictures: { ...pictures, page_11: image(out) }, lamps: [...parts.flatMap((p) => p.lamps), ...lit('page_11', { ...drawn, shade: (x) => 1 - LEFT(x)[3] }, W, H, false, leftOf(camera, cam, size, false))] };
  },
};

// ------------------------------------------------------------------ Stage

const BACK = [[0, 0x70], [0.36, 0x42], [0.72, 0x18], [1, 5], [9, 5]].map(([t, v]) => [t, v / 255]);
const FROM = 384;                     // the car's pictures only cover the right side, from here on
/** the light behind everything; floor: it ends in the dark below the car */
function backdrop(floor) {
  const out = blank();
  paint(out, (x, y) => {
    const t = Math.hypot((x - 770) / 560, (y - 190) / 330), i = BACK.findIndex(([s]) => s > t), [a, b] = [BACK[i - 1], BACK[i]], q = (t - a[0]) / (b[0] - a[0]), v = a[1] + (b[1] - a[1]) * q;
    return [v, v, v, 1];
  });
  if (floor) dusk(out);
  return out;
}
const dusk = (to) => paint(to, (x, y) => [0.02, 0.02, 0.02, clamp((y - 340) / 92)]);
/** Stage: the car from another side for every function, beside the list */
function stage(camera, size, only) {
  const s = size.half / 1.54, mid = (size.front + size.rear) / 2, y = size.top * 0.275, L = MAT.HEADLIGHT_GLASS, bright = (v) => 1 + (v - 1) * camera.dark, empty = backdrop(false);
  const near = (yaw, pitch, dist, x, h, z, F, cx) => ({ ...lookAt(yaw, pitch, dist * s, [x, size.top * h + camera.dy, size.half * z]), F, cx, cy: 240 });
  const views = [
    [whole(camera, lookAt(-52, 5, 9 * s, [mid, y, 0]), 800, 425, 900, 360), 1.5, L],
    [near(-90, 3, 8, size.front, 0.275, 0, 2300, 800), 1.5, L],
    [near(-66, 5, 6, size.front + 0.4 * s, 0.3, 0.4, 2500, 750), 1.4, L],
    [pinned(lookAt(-14, 3, 8 * s, size.wheel), (8 * s * 500) / size.tyre, size.wheel, 760, 245), 1.4],
    [near(-40, 9, 7, mid - 0.5 * s, 0.55, 0.58, 2300, 760), 1.7],
    [whole(camera, lookAt(-14, 4, 10 * s, [mid - 1, y, 0]), 860, 425, 1150, 420), 1.5, L],
    [whole(camera, lookAt(-28, 42, 14 * s, [mid, y, 0]), 790, 440, 760, 400), 1.8],
    [whole(camera, lookAt(50, 6, 9 * s, [mid, y, 0]), 760, 425, 900, 360), 1.5, MAT.REAR],
    [near(62, 5, 6, size.rear - 0.4 * s, 0.366, 0.4, 2500, 760), 1.5, MAT.REAR]];
  const pictures = { menu: image(backdrop(true)) }, lamps = [];
  views.slice(0, only ? 1 : 9).forEach(([cam, k, mark], i) => {
    const out = empty.slice(), drawn = camera.free({ ...cam, materials: camera.grille }, W, H, mark), { data } = drawn, f = bright(k), rear = mark === MAT.REAR;
    put(out, data.map((v, j) => { const t = smooth(clamp(((j >> 2) % W - 392) / 210)); return j % 4 === 3 ? v * t : Math.min(1, v * f) * t; }));
    dusk(out);
    const all = image(out), part = new Uint8Array(3 * (W - FROM) * H);
    for (let r = 0; r < H; r++) part.set(all.data.subarray(3 * (r * W + FROM), 3 * (r + 1) * W), 3 * r * (W - FROM));
    pictures['view' + (i + 1)] = { width: W - FROM, height: H, channels: 3, data: part };
    if (only) return;
    const on = mark ? lit('view' + (i + 1), { ...drawn, shade: (x) => smooth(clamp((x - 392) / 210)) }, W, H, rear, leftOf(camera, cam, size, rear)).concat(rear ? [] : behind('view' + (i + 1), camera, cam, size)).filter((l) => l.x > FROM) : [];
    lamps.push(...on.map((l) => ({ ...l, x: l.x - FROM })));
    if (i === 8) { pictures.page_11 = all; lamps.push(...on.map((l) => ({ ...l, name: l.name.replace(/^view9/, 'page_11') }))); }
  });
  return { pictures, lamps };
}
LATER.h = stage;

// ------------------------------------------------------------------ Halo

/** the ring of light behind the car, on the main menu and on the settings: x, y, its radius, and where it meets the floor (the MMI's part has the same numbers, OwnHalo) */
const HALO = { menu: { x: 512, y: 196, r: 180, floor: 336 }, page: { x: 762, y: 204, r: 150, floor: 318 } };
/** from how many sides its light is drawn, left over the top to right; the MMI's part fades from one to the next */
const BEAMS = 7;
/** a room that is dark but for what f(direction) says, as the six faces of a reflection */
function room(f) {
  const S = 256, at = [(s, t) => [1, -t, -s], (s, t) => [-1, -t, s], (s, t) => [s, 1, t], (s, t) => [s, -1, -t], (s, t) => [s, -t, 1], (s, t) => [-s, -t, -1]];
  return at.map((d) => { const o = new Uint8Array(S * S); for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) { const v = d((2 * (x + 0.5)) / S - 1, (2 * (y + 0.5)) / S - 1), l = Math.hypot(...v); o[y * S + x] = Math.round(255 * clamp(f(v[0] / l, v[1] / l, v[2] / l))); } return o; });
}
/** the camera that sees the car's mirror image in the wet floor */
const mirrored = (cam) => ({ ...cam, eye: [cam.eye[0], -cam.eye[1], cam.eye[2]], C: cam.C.map((v, i) => (i > 2 && i < 6 ? -v : v)) });
/** what the ring throws on the car when it is brightest at the angle a (0: right, 90: top, 180: left) */
function beam(camera, cam, a) {
  const C = cam.C, dir = (r, u, b) => [0, 1, 2].map((i) => C[3 * i] * r + C[3 * i + 1] * u + C[3 * i + 2] * b), axis = dir(0, 0, 1), c = Math.cos(rad(a)), s = Math.sin(rad(a)), to = dir(c, s, 0);
  const cube = room((x, y, z) => {
    const b = x * axis[0] + y * axis[1] + z * axis[2], along = (x * to[0] + y * to[1] + z * to[2]) / Math.max(1e-6, Math.sqrt(1 - b * b));      // how near to the bright part
    const band = Math.exp(-(((b + 0.3) / 0.2) ** 2)) + 0.6 * Math.exp(-(((b - 0.45) / 0.14) ** 2));                                          // the ring behind the car, and one in front of it
    return y < -0.05 ? 0 : 0.9 * band * (0.05 + 0.95 * Math.exp(-(((1 - along) / 0.42) ** 2)));
  });
  const materials = Object.fromEntries(Object.entries(camera.materials).map(([id, x]) => {
    const v = +id === MAT.PAINT ? 1 : x.window ? 0.4 : Math.min(0.8, 0.12 + Math.max(...x.cube));
    return [id, { ...x, ambient: [0, 0, 0], diffuse: Array(3).fill(isGlass(+id) ? 0 : 0.3), spec: [0, 0, 0], cube: Array(3).fill(v) }];
  }));
  const pos = dir(c * 7, s * 5 + 1.5, -4.5).map((v, i) => v + cam.target[i]);
  return { materials, cube, lights: [{ pos, color: [1, 1, 1], att: 1 }, { pos, color: [0, 0, 0], att: 0 }] };
}
/**
 * The car before the ring, for the page `name`: {pictures, lamps}. car: the car in little light with its lamps on, its shadow and its mirror image in the
 * floor; beam1..: what the ring's light adds, white (the MMI's part gives it the function's colour); lamps: the indicators
 */
function before(name, camera, cam, size, mark, only) {
  const n = W * H, rear = mark === MAT.REAR, view = { ...cam, materials: camera.grille }, drawn = camera.free(view, W, H, mark), { data, lamps } = drawn, below = mirrored(cam), under = camera.free({ ...below, materials: camera.grille }, W, H, mark);
  const { floor } = HALO[name], wet = (y) => 0.5 * clamp(1 - (y - floor - 40) / 95) ** 1.2, dim = 0.62 - 0.2 * paintOf(camera.paint).light;
  /** four numbers a pixel, made soft: the floor is not a mirror */
  const softly = (d) => { const o = new Float32Array(4 * n); for (let k = 0; k < 4; k++) { const c = new Float32Array(n); for (let i = 0; i < n; i++) c[i] = d[4 * i + k]; const g = glowBlur(c, W, H, 1.6); for (let i = 0; i < n; i++) o[4 * i + k] = g[i]; } return o; };
  const out = new Float32Array(4 * n), over = (i, r, g, b, a) => { const o = 4 * i, q = 1 - a; out[o] = out[o] * q + r; out[o + 1] = out[o + 1] * q + g; out[o + 2] = out[o + 2] * q + b; out[o + 3] = out[o + 3] * q + a; };
  const image = softly(under.data), C = cam.C;
  for (let i = 0; i < n; i++) {
    const y = Math.floor(i / W) + 0.5, x = (i % W) + 0.5; if (y < floor - 20) continue;
    const w = wet(y) * dim; if (image[4 * i + 3]) over(i, image[4 * i] * w, image[4 * i + 1] * w, image[4 * i + 2] * w, image[4 * i + 3] * 0.9);
    // the shadow: where the floor is under the car, dark, and softly beside it
    const a = (x - cam.cx) / cam.F, b = (cam.cy - y) / cam.F, d = [0, 1, 2].map((k) => C[3 * k] * a + C[3 * k + 1] * b - C[3 * k + 2]), t = -cam.eye[1] / d[1]; if (!(t > 0)) continue;
    const X = cam.eye[0] + t * d[0], Z = cam.eye[2] + t * d[2], far = Math.hypot(Math.max(0, size.front + 0.35 - X, X - size.rear + 0.35), Math.max(0, Math.abs(Z) - size.half * 0.8));
    over(i, 0, 0, 0, 0.92 * Math.exp(-((far / 0.3) ** 2)));
  }
  for (let i = 0; i < n; i++) if (data[4 * i + 3]) over(i, data[4 * i] * dim, data[4 * i + 1] * dim, data[4 * i + 2] * dim, data[4 * i + 3]);
  // its lamps are on
  const tint = rear ? [0.62, 0.25, 0.25] : [1, 1, 1], lit3 = [0, 1, 2].map((k) => { const c = new Float32Array(n); for (let i = 0; i < n; i++) if (lamps[i]) c[i] = Math.min(1, data[4 * i + k] * 1.6 * tint[k]) * lamps[i]; return c; }), near = lit3.map((c) => glowBlur(c, W, H, 4)), wide = lit3.map((c) => glowBlur(c, W, H, 15));
  for (let i = 0; i < n; i++) { const g = [0, 1, 2].map((k) => clamp((rear ? 0.6 : 1) * (0.4 * near[k][i] + 0.6 * wide[k][i]))), top = Math.max(...g); for (let k = 0; k < 3; k++) { const v = Math.max(out[4 * i + k], lit3[k][i]); out[4 * i + k] = v + g[k] * (1 - v); } out[4 * i + 3] = Math.max(out[4 * i + 3], out[4 * i + 3] + 0.5 * top * (1 - out[4 * i + 3])); }
  const { x, y, img } = cutOut('', out, W, H, 0, 0), pictures = { [name + '_car']: img }, places = { [name + '_car']: [x, y] };
  for (let k = only ? 1 : 0; k < (only ? 2 : BEAMS); k++) {                  // only: the light the page's picture shows
    const light = beam(camera, cam, 180 - (180 * k) / (BEAMS - 1)), up = camera.free({ ...cam, ...light, knee: 0 }, W, H).data, down = softly(camera.free({ ...below, ...light, knee: 0 }, W, H).data), a = new Float32Array(4 * n);
    for (let i = 0; i < n; i++) {
      const at = Math.floor(i / W) + 0.5, own = data[4 * i + 3], v = 1 - Math.exp(-1.5 * up[4 * i]), m = at < floor ? 0 : (1 - Math.exp(-1.5 * down[4 * i])) * wet(at) * 1.3 * (1 - own), q = clamp(0.94 * v + m) * (1 - 0.85 * lamps[i]);
      a.fill(q, 4 * i, 4 * i + 4);
    }
    const c = cutOut('', a, W, H, 0, 0); pictures[`${name}_beam${k + 1}`] = c.img; places[`${name}_beam${k + 1}`] = [c.x, c.y];
  }
  return { pictures, places, lamps: only ? [] : lit(name === 'page' ? 'page_11' : 'menu', drawn, W, H, rear, leftOf(camera, cam, size, rear)).concat(rear ? [] : behind('menu', camera, cam, size)) };
}
LATER.i = (camera, size, only) => {
  const s = size.half / 1.54, target = [(size.front + size.rear) / 2, size.top * 0.28, 0], see = (yaw, pitch, ...at) => ({ ...whole(camera, lookAt(yaw, pitch, 9.5 * s, target), ...at), target });
  const one = before('menu', camera, see(-38, 3.6, 512, 386, 610, 236), size, MAT.HEADLIGHT_GLASS, only), pictures = { menu: { width: 8, height: 8, channels: 3, data: new Uint8Array(192) }, ...one.pictures };
  if (only) return { pictures, places: one.places };
  const two = before('page', camera, see(40, 4, 762, 356, 440, 190), size, MAT.REAR);
  return { pictures: { ...pictures, ...two.pictures }, places: { ...one.places, ...two.places }, lamps: [...one.lamps, ...two.lamps] };
};

// ------------------------------------------------------------------ Horizon's rear lamps, lit: layers over the picture

export const STEPS = 6;                       // the indicator fills from the inside out, OwnLights.STEPS in the MMI's part
const Z = 2;                                  // drawn at twice the size

/** [{name, x, y, img}]: tail lights, brake lights, the steps of the left and of the right indicator */
function rearLamps(camera, cam) {
  const x0 = REAR.x - REAR.width / 2 - 8, y0 = REAR.y - REAR.height - 8, w = Z * (REAR.width + 16), h = Z * (REAR.height + 16), n = w * h;
  const { data, lamps: rear, strip: marked } = camera.free({ ...cam, F: cam.F * Z, cx: Z * (cam.cx - x0), cy: Z * (cam.cy - y0) }, w, h, MAT.REAR);
  const parts = components(rear, w, h), middle = parts.filter((p) => p.x0 < w / 2 && p.x1 > w / 2 && p.y1 < h / 2);
  // the two main lamps: the largest part of each side
  const main = [0, 1].map((side) => parts.filter((p) => (p.x0 + p.x1 < w) === !side && !middle.includes(p)).sort((a, b) => b.n - a.n)[0]).filter(Boolean);
  const red = new Float32Array(n), r = new Float32Array(n), own = new Uint8Array(n), third = new Float32Array(n);
  for (const p of [...main, ...middle]) for (const i of p.at) {
    r[i] = data[4 * i]; red[i] = clamp((data[4 * i] - Math.max(data[4 * i + 1], data[4 * i + 2]) - 0.06) / 0.14);
    if (main.includes(p)) own[i] = 1; else third[i] = 1;
  }
  // the row of the indicator's lights, along the lamp's upper edge or where it is marked (guides.js), and how far from the car's middle each pixel is
  const row = new Float32Array(n), reach = [1e9, 0];
  if (marked) for (const p of main) for (const i of p.at) if (marked[i]) { row[i] = marked[i]; if (marked[i] > 0.5) { const d = Math.abs((i % w) - w / 2); reach[0] = Math.min(reach[0], d); reach[1] = Math.max(reach[1], d); } }
  if (!marked) for (const p of main) {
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
    for (const [sigma, much] of glow) { const b = glowBlur(big, bw, bh, sigma); for (let i = 0; i < m; i++) shine[i] += much * b[i]; }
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
/** glowBlur, only in these boxes; elsewhere there is nothing */
function blurIn(src, w, h, sigma, boxes) {
  const out = new Float32Array(w * h);
  for (const { x0, y0, x1, y1 } of boxes) {
    const bw = x1 - x0 + 1, bh = y1 - y0 + 1, part = new Float32Array(bw * bh);
    for (let y = 0; y < bh; y++) part.set(src.subarray((y + y0) * w + x0, (y + y0) * w + x1 + 1), y * bw);
    const b = glowBlur(part, bw, bh, sigma);
    for (let y = 0; y < bh; y++) out.set(b.subarray(y * bw, (y + 1) * bw), (y + y0) * w + x0);
  }
  return out;
}
/** connected parts of a mask, gaps of up to three pixels bridged: [{x0, y0, x1, y1, n, at: [pixels]}] */
function components(mask, w, h) {
  const on = new Uint8Array(w * h), open = new Uint8Array(w * h), out = [];
  for (let i = 0; i < w * h; i++) if (mask[i] > 0.5) on[i] = open[i] = 1;
  for (let s = 0; s < w * h; s++) {
    if (open[s] === 0) continue;
    const at = [s], p = { x0: w, y0: h, x1: 0, y1: 0, at }; open[s] = 0;
    for (let q = 0; q < at.length; q++) {
      const c = at[q], x = c % w, y = (c - x) / w; if (x < p.x0) p.x0 = x; if (x > p.x1) p.x1 = x; if (y < p.y0) p.y0 = y; if (y > p.y1) p.y1 = y;
      // in the middle of a part its neighbours reach whatever it could reach
      const r = x > 0 && y > 0 && x < w - 1 && y < h - 1 && on[c - 1] && on[c + 1] && on[c - w] && on[c + w] && on[c - w - 1] && on[c - w + 1] && on[c + w - 1] && on[c + w + 1] ? 1 : 4;
      const a0 = Math.max(0, x - r), a1 = Math.min(w - 1, x + r), b1 = Math.min(h - 1, y + r);
      for (let b = Math.max(0, y - r); b <= b1; b++) for (let i = b * w + a0, end = b * w + a1; i <= end; i++) if (open[i] !== 0) { open[i] = 0; at.push(i); }
    }
    p.n = at.length; if (p.n > 30) out.push(p);
  }
  return out;
}
const strength = (a, i) => Math.max(a[4 * i], a[4 * i + 1], a[4 * i + 2], a[4 * i + 3]);
function bounds(a, w, h) {
  let [x0, y0, x1, y1] = [w, h, 0, 0]; const least = 1 / 255;
  for (let y = 0, o = 0; y < h; y++) for (let x = 0; x < w; x++, o += 4) if (a[o + 3] > least || a[o] > least || a[o + 1] > least || a[o + 2] > least) { if (x < x0) x0 = x; if (x >= x1) x1 = x + 1; if (y < y0) y0 = y; y1 = y + 1; }
  return x1 > x0 ? [x0, y0, x1, y1] : [0, 0, 1, 1];
}
function cutOut(name, a, w, h, left, top, [x0, y0, x1, y1] = bounds(a, w, h)) {
  const width = x1 - x0, height = y1 - y0, data = new Uint8Array(4 * width * height);
  for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
    const i = (y + y0) * w + x + x0; if (a[4 * i + 3] === 0 && a[4 * i] === 0 && a[4 * i + 1] === 0 && a[4 * i + 2] === 0) continue;
    const o = 4 * (y * width + x), s = Math.min(1, strength(a, i));
    if (s > 0) { for (let k = 0; k < 3; k++) data[o + k] = Math.round(255 * clamp(a[4 * i + k] / s)); data[o + 3] = Math.round(255 * s); }
  }
  return { name: 'lamp_' + name, x: x0 + left, y: y0 + top, img: { width, height, channels: 4, data } };
}

// ------------------------------------------------------------------ the other pictures' lamps, lit: one layer for each side's indicator, one for the brake lights

/**
 * [{name, x, y, fill, img}] for a picture that shows the car. drawn: what camera.free() returned for it, `lamps` being the glass of the lamps in it, w x h large.
 * far: how much stronger the high beams' light around the lamps is than usual. shade(x): how much of the picture is seen there, where it fades into the dark. rear: they are the rear lamps. left(x): whether what stands there is on the car's left. As on the real car (A4 with matrix LED): at the front the indicator is the
 * upper line of the daytime running light and fills from the inside out (fill: 1 = to the right); as long as it indicates, all of the daytime running light
 * on that side is out (_off: the whole glass, unlit; with only the line dark it looked cut out), with a beam on its line is only a weaker white (_dim). alone: the indicator is a light of its own, and not lit with the others; hook: guides.js. At the rear it is a thin line along the lamp's upper edge (A4, A5) or
 * where guides.js has marked it (strip: Q2, Q5, Q7)
 */
function lit(name, { data, lamps, line: guide, edge, strip, ribbed, hook, alone, shade, far = 1.6 }, w, h, rear, left) {
  const out = [], sides = [[], []], level = (i) => data[4 * i] - 0.5 * (data[4 * i + 1] + data[4 * i + 2]);
  // (behind also the small ones: the third brake light is a thin line)
  for (const p of components(lamps, w, h)) if (rear || p.n > 60) sides[left((p.x0 + p.x1) / 2) ? 0 : 1].push(p);
  // from the side a reflector in the bumper can be all that is seen of its half
  if (rear) { const best = sides.flat().reduce((p, q) => (p && p.n >= q.n ? p : q), null), low = (p) => p.n < 0.35 * best.n && p.y0 > best.y1 + 0.5 * (best.y1 - best.y0); sides.forEach((all, k) => (sides[k] = all.filter((p) => !low(p)))); }
  // where the front indicator is: marked in Audi's picture of the headlight (guides.js). Its frame has a bit of the same picture in places: that is
  // darker, or not connected with the line
  const shown = (own, map) => {
    const at = own.flatMap((p) => p.at).filter((i) => map[i] > 0.5), grey = (i) => (data[4 * i] + data[4 * i + 1] + data[4 * i + 2]) / 3, out = new Float32Array(w * h);
    const full = Float32Array.from(at, grey).sort()[Math.floor(0.8 * at.length)] || 1, how = (i) => map[i] * (ribbed ? 1 : clamp((grey(i) / full - 0.45) / 0.2)), mask = new Float32Array(w * h);
    for (const p of own) for (const i of p.at) mask[i] = how(i);
    const found = components(mask, w, h), most = Math.max(0, ...found.map((p) => p.n));                     // (the Q7's is in two parts)
    for (const p of found) if (p.n > 0.35 * most) for (const i of new Set(p.at.flatMap((i) => [i, i - 1, i + 1, i - w, i + w]))) out[i] = mask[i] || 0;          // with its soft edge
    // seen from the side there is hardly anything of it (the Q7's far one): that little has to do, a pixel wider
    if (!most) for (const i of at) for (const k of [0, -1, 1, -w, w]) out[i + k] = 1;
    return out;
  };
  /** part(p, full) -> how much of pixel i is lit */
  const layer = (of, which, part, core, glow, more, soft) => {
    if (!of.length) return;
    const room = glow ? Math.max(60, Math.ceil(soft ? 3 * soft[1] : 0)) : 2, b = of.reduce((a, p) => ({ x0: Math.min(a.x0, p.x0), y0: Math.min(a.y0, p.y0), x1: Math.max(a.x1, p.x1), y1: Math.max(a.y1, p.y1) })), X = b.x0 - room, Y = b.y0 - room, bw = b.x1 - b.x0 + 1 + 2 * room, bh = b.y1 - b.y0 + 1 + 2 * room;
    const on = new Float32Array(bw * bh), a = new Float32Array(4 * bw * bh);
    for (const p of of) {
      const bright = rear ? Float32Array.from(p.at, level).sort() : [1], full = bright[Math.floor(0.95 * bright.length)]; if (full < 0.08) continue;
      const how = part(p, full); for (const i of p.at) on[(Math.floor(i / w) - Y) * bw + (i % w) - X] = lamps[i] * how(i);
    }
    const [s0, s1, v0, v1, most] = soft || [2.5, 12, 0.8, 1.8, 0.8], near = glow && glowBlur(on, bw, bh, s0), far = glow && glowBlur(on, bw, bh, s1);
    for (let i = 0; i < bw * bh; i++) {
      if (on[i] === 0 && (!glow || (near[i] <= 0 && far[i] <= 0))) continue;                    // (most of it is empty)
      const x = (i % bw) + X, y = Math.floor(i / bw) + Y; if (x < 0 || x >= w || y < 0 || y >= h) continue;                                     // nothing past the picture's edge
      const g = glow ? clamp(v0 * near[i] + v1 * far[i], 0, most) * (1 - on[i]) : 0;
      const c = typeof core === 'function' ? core(y * w + x) : core;
      for (let k = 0; k < 3; k++) a[4 * i + k] = on[i] * c[k] + (g ? g * glow[k] : 0);
      a[4 * i + 3] = on[i] + 0.6 * g;
    }
    if (more?.shade) for (let i = 0; i < 4 * bw * bh; i++) a[i] *= more.shade(((i >> 2) % bw) + X);
    const c = cutOut('', a, bw, bh, X, Y); if (c.img.width > 1) out.push({ ...c, ...(more?.fill && { fill: more.fill }), name: `${name}_${which}` });
  };
  /** how far below the rear lamp's upper edge a pixel is */
  const line = (p) => {
    const n = p.x1 - p.x0 + 1, top = new Float32Array(n).fill(-1);
    for (let x = 0; x < n; x++) for (let y = p.y0; y <= p.y1 && top[x] < 0; y++) if (lamps[y * w + x + p.x0] > 0.5) top[x] = y;
    // single columns that begin lower, at a gap or a reflection, follow their neighbours
    const even = top.map((t, x) => { const near = [...top.subarray(Math.max(0, x - 6), x + 7)].filter((v) => v >= 0).sort((q, r) => q - r); return near.length ? near[near.length >> 1] : p.y0; });
    return (i) => Math.floor(i / w) - even[(i % w) - p.x0];
  };
  sides.forEach((all, k) => {
    // the reflectors in the rear bumper are red too, but no lamps: they are below the lamp itself, the largest part
    const main = all.reduce((a, b) => (a && a.n >= b.n ? a : b), null), side = k ? 'right' : 'left', fill = (k === 0) !== rear ? 1 : -1;
    sides[k] = all = rear ? all.filter((p) => p === main || p.y1 < main.y0) : all; const own = rear ? all.filter((p) => p === main) : all;
    const upper = (p) => {
      const down = line(p), tall = p.y1 - p.y0 + 1, from = Math.max(1, 0.1 * tall), to = from + Math.max(1.6, 0.13 * tall);
      return (i) => clamp(Math.min(down(i) - from + 1, to - down(i)));
    };
    if (!rear) { const [on, end] = [guide, edge].map((m) => shown(own, m)), unlit = (i) => [0.27, 0.27, 0.28].map((v, k) => v * data[4 * i + k]);
      layer(own, side + '_off', () => (i) => (alone ? on[i] : hook ? 1 - end[i] : 1), unlit);
      layer(own, side + '_dim', () => (i) => 0.9 * on[i], alone ? unlit : [0.6, 0.67, 0.76]); layer(own, side, () => (i) => on[i], [1, 0.6, 0.06], [1, 0.4, 0.02], { fill }); return; }
    layer(own, side, strip ? () => (i) => clamp(1.3 * strip[i]) : upper, [1, 0.6, 0.06], [1, 0.4, 0.02], { fill });
  });
  // the daytime running lights with the tail lamps, and the beams: the bright parts of the headlight's glass, with more or less light around it
  if (rear) layer(sides.flat(), 'tail', (p, full) => (i) => 0.75 * clamp((level(i) / full - 0.45) / 0.25), [0.9, 0.07, 0.05], [1, 0.08, 0.05], { shade }, [2, 9, 0.4, 0.7, 0.4]);
  else if (sides.flat().length) {
    const all = sides.flat(), grey = (i) => (data[4 * i] + data[4 * i + 1] + data[4 * i + 2]) / 3, [line3, ends, r] = [sides.map((own) => shown(own, guide)), sides.map((own) => shown(own, edge)), Math.sqrt(Math.max(...all.map((p) => p.n)))], white = [1, 1, 1], cold = [0.78, 0.88, 1];
    const mark = (i) => Math.max(line3[0][i], line3[1][i], ends[0][i], ends[1][i]);
    const glass = (from, over = 0.3, wash = 0) => (p) => { const full = Float32Array.from(p.at, grey).sort()[Math.floor(0.95 * p.n)] || 1; return (i) => { const v = Math.max(wash, clamp((grey(i) / full - from) / over)); return alone ? v * (1 - mark(i)) : Math.max(v, mark(i)); }; };
    // Audi's picture of the headlight is a lit one: without beams it is dark but for the daytime running light, else all stages look alike.
    // The daytime running light is all that is bright in it: on the A4 the upper line, the outer end and the lower bar with its notch (a real car's, as its owner says); the A3's is marked
    layer(all, 'dark', () => () => 0.74, [0, 0, 0], null, { shade });
    layer(all, 'tail', alone ? (p) => { const v = glass(0.6)(p); return (i) => 0.75 * v(i); } : hook ? () => mark : (p) => { const v = glass(0.74, 0.14)(p), m = new Float32Array(w * h); for (const i of p.at) m[i] = v(i);
      // single specks in the lenses are no light: the smaller the weaker, without a hard limit (the graphics chip draws them a little differently)
      const found = components(m, w, h), most = Math.max(0, ...found.map((q) => q.n)), o = new Float32Array(w * h); for (const q of found) { const how = clamp((q.n - Math.max(30, 0.03 * most)) / (0.12 * most)); for (const i of q.at) for (const k of [0, -1, 1, -w, w]) o[i + k] = Math.max(o[i + k], how * (m[i + k] || 0)); }
      return (i) => o[i];
    }, white, cold, { shade }, [Math.max(1.5, 0.03 * r), Math.max(4, 0.14 * r), 0.7, 1.1, 0.7]);
    layer(all, 'low', glass(0.35, 0.45), white, cold, { shade }, [Math.max(2, 0.05 * r), Math.max(6, 0.27 * r), 0.7, 1.3, 0.6]);
    layer(all, 'high', glass(0.2, 0.45, 0.3), white, cold, { shade }, [far * Math.max(2, 0.055 * r), Math.max(10, 0.5 * r), 0.55 * far, 1.3 * far, 0.8]);
  }
  if (rear) layer(sides.flat(), 'brake', (p, full) => (i) => clamp((level(i) / full - 0.3) / 0.25), [1, 0.3, 0.2], [1, 0.08, 0.05], { shade }, [4, 17, 1.2, 2.6, 0.92]);
  return out;
}
/**
 * The rear lamp of a car that is seen from the front, at an angle: hardly more than its edge. Tail lamp (tail2) and brake light, with the brake light's glow
 * behind the car. Nothing if it is not seen at all
 */
function behind(name, camera, cam, size) {
  const n = W * H, { data, lamps } = camera.free({ ...cam, materials: camera.grille }, W, H, MAT.REAR), red = lamps.map((v, i) => v * clamp((data[4 * i] - Math.max(data[4 * i + 1], data[4 * i + 2]) - 0.02) / 0.08));
  const main = components(red, W, H).reduce((p, q) => (p && p.n >= q.n ? p : q), null); if (!main || main.n < 12) return [];
  const lens = new Float32Array(n); for (const i of main.at) lens[i] = clamp(1.6 * red[i]);
  const bell = (v) => Math.exp(-v * v), C = cam.C, edge = size.half * 0.8, seen = clamp((main.n - 30) / 60);       // hardly anything of it (A5): hardly any light
  const layer = (which, core, much, soft, floor) => {
    const a = new Float32Array(4 * n), over = (i, c, v) => { if (v <= 0) return; for (let k = 0; k < 3; k++) a[4 * i + k] = a[4 * i + k] * (1 - v) + c[k] * v; a[4 * i + 3] = a[4 * i + 3] * (1 - v) + v; };
    if (floor) for (let i = 0; i < n; i++) {                                 // on the ground behind the car
      const free = 1 - data[4 * i + 3]; if (free <= 0) continue; const x = ((i % W) + 0.5 - cam.cx) / cam.F, y = (cam.cy - Math.floor(i / W) - 0.5) / cam.F, d = [0, 1, 2].map((k) => C[3 * k] * x + C[3 * k + 1] * y - C[3 * k + 2]), t = -cam.eye[1] / d[1]; if (!(t > 0)) continue;
      const X = cam.eye[0] + t * d[0], Z = cam.eye[2] + t * d[2]; if (X > size.rear - 0.3) over(i, [1, 0.07, 0.04], floor * free * bell(Math.max(0, Math.abs(Z) - edge * 0.7) / 0.45) * bell((X - size.rear - 0.15) / 0.7));
    }
    for (const [far, strong] of soft) { const g = glowBlur(lens, W, H, far); for (let i = 0; i < n; i++) over(i, [1, 0.08, 0.05], clamp(g[i] * strong, 0, 0.75)); }
    for (let i = 0; i < n; i++) over(i, core, lens[i] * much);
    if (seen < 1) for (let i = 0; i < 4 * n; i++) a[i] *= seen;
    return cutOut(`${name}_${which}`, a, W, H, 0, 0);
  };
  return [{ ...layer('tail2', [0.9, 0.08, 0.05], 0.7, [[3, 0.8]], 0), name: `${name}_tail2` }, { ...layer('brake', [1, 0.3, 0.2], 1, [[4, 2.6], [15, 5]], 0.5), name: `${name}_brake` }];
}
/** seen from the front the car's left is on the right, past its middle; from behind it is the other way round */
const leftOf = (camera, cam, size, rear) => { const x = project([rear ? size.rear : size.front, size.top * 0.3, 0], cam.eye, cam.C, cam.F, cam.cx, cam.cy)[0]; return (at) => (rear ? at < x : at > x); };

/** a lamp drawn Q times as large, back in the MMI's pixels and only as large as there is something */
function shrunk({ name, x, y, fill, img: { width, height, data: d } }, Q, dx, dy) {
  const x0 = Math.floor(x / Q), y0 = Math.floor(y / Q), W0 = Math.ceil((x + width) / Q) - x0, H0 = Math.ceil((y + height) / Q) - y0, a = new Float32Array(4 * W0 * H0);
  for (let j = 0; j < height; j++) for (let i = 0; i < width; i++) { const p = 4 * (j * width + i); if (d[p + 3] === 0) continue; const o = 4 * ((Math.floor((y + j) / Q) - y0) * W0 + Math.floor((x + i) / Q) - x0), v = d[p + 3] / 255 / (Q * Q); for (let k = 0; k < 3; k++) a[o + k] += (d[p + k] / 255) * v; a[o + 3] += v; }
  return { ...cutOut(name, a, W0, H0, x0 + dx, y0 + dy), name, ...(fill && { fill }) };
}

// ------------------------------------------------------------------ Audi's own main menu: only the lamps, over its picture of the car

/**
 * [{name, x, y, fill, img}], x and y on the screen: the light in front and the tail lamp ('tail': on while the car's lights are), the brake light, which from
 * this side is little more than its glow behind the car, and the indicators in front. The car in Audi's menu stands still, so they fit to the pixel
 */
function overAudi(camera, size) {
  if (!camera.menu) return [];
  const Q = 3, M = 44, { w: pw, h: ph, at, alone, ...view } = camera.menu, w = Q * (pw + 2 * M), h = Q * (ph + 2 * M), cam = { ...view, F: Q * view.F, cx: Q * (view.cx + M), cy: Q * (view.cy + M) };
  const drawn = camera.free({ ...cam, materials: camera.grille }, w, h), { data } = drawn, red = camera.free(cam, w, h, MAT.REAR).lamps, n = w * h, line = drawn.line || new Float32Array(n);
  /** where the ground is seen at a pixel: [x along the car, z across] */
  const ground = (x, y) => { const a = (x - cam.cx) / cam.F, b = (cam.cy - y) / cam.F, C = cam.C, d = [0, 1, 2].map((i) => C[3 * i] * a + C[3 * i + 1] * b - C[3 * i + 2]), k = -cam.eye[1] / d[1]; return k > 0 ? [cam.eye[0] + k * d[0], cam.eye[2] + k * d[2]] : [99, 99]; };
  const bell = (v) => Math.exp(-v * v), grey = (i) => (data[4 * i] + data[4 * i + 1] + data[4 * i + 2]) / 3;
  /** parts: [[how much of a pixel is lit, its colour, its glow's, how far (pixels) and how strong, true: only the glow]]; floor(x, z) -> [r, g, b, alpha] behind the car */
  const layer = (name, parts, floor = null) => {
    const a = new Float32Array(4 * n), over = (i, [r, g, b], v) => { if (v <= 0) return; a[4 * i] = a[4 * i] * (1 - v) + r * v; a[4 * i + 1] = a[4 * i + 1] * (1 - v) + g * v; a[4 * i + 2] = a[4 * i + 2] * (1 - v) + b * v; a[4 * i + 3] = a[4 * i + 3] * (1 - v) + v; };
    if (floor) for (let i = 0; i < n; i++) { const free = 1 - data[4 * i + 3]; if (free > 0) { const [x, z] = ground((i % w) + 0.5, Math.floor(i / w) + 0.5), c = floor(x, z); over(i, c, c[3] * free); } }
    for (const [on, core, glow, far, strong, soft] of parts) { const g = glowBlur(on, w, h, far * Q); for (let i = 0; i < n; i++) { over(i, glow, clamp(g[i] * strong, 0, 0.6)); if (!soft) over(i, core, clamp(on[i])); } }
    return small({ ...cutOut(name, a, w, h, 0, 0, [0, 0, w, h]), name });
  };
  const small = (l) => shrunk(l, Q, at[0] - M, at[1] - M);
  // the lamps only: the same material is on a roof rail (Q7) and on reflectors too
  const only = (mask, parts) => { const o = new Float32Array(n); for (const p of parts) for (const i of p.at) o[i] = mask[i]; return o; }, all = components(red, w, h);
  const lens = only(red.map((v, i) => v * clamp((data[4 * i] - Math.max(data[4 * i + 1], data[4 * i + 2]) - 0.04) / 0.12)), all.length ? [all.reduce((p, q) => (p.n >= q.n ? p : q))] : []);
  const heads = components(drawn.lamps, w, h).filter((p) => p.at.some((i) => line[i] > 0.5)), glass = only(drawn.lamps, heads), bright = new Float32Array(n);
  for (const p of heads) { const full = Float32Array.from(p.at, grey).sort()[Math.floor(0.95 * p.n)]; for (const i of p.at) bright[i] = glass[i] * clamp((grey(i) / full - 0.45) / 0.4); }
  const edge = size.half * 0.8, day = alone ? new Float32Array(n) : line.map((v, i) => clamp(v + drawn.edge[i]));               // what is white with the car's lights on
  const side = leftOf(camera, cam, size, false), turn = lit('menu', drawn, w, h, false, side).filter((l) => /_(left|right)/.test(l.name)).map(small);   // the other lights are drawn here
  // where the beams come from: the middle of each headlight, and how large it is there
  const groups = []; for (const p of [...heads].sort((q, r) => r.n - q.n)) { const x = p.at.reduce((s, i) => s + (i % w), 0) / p.n, y = p.at.reduce((s, i) => s + Math.floor(i / w), 0) / p.n; if (!groups.some((g) => Math.hypot(g.x - x, g.y - y) < 45 * Q)) groups.push({ x: x / Q - M, y: y / Q - M, r: Math.sqrt(p.n) / Q }); }
  /** a beam: the lenses lit (glow: how much light is around them) and light on the ground, `far` metres in front of the car. In the MMI's pixels: it is soft, and wider than the car's picture */
  const beam = (name, far, strong, glow) => {
    const wide = pw + 2 * M + 200, high = ph + 2 * M + 60, a = new Float32Array(4 * wide * high), over = (i, v) => { for (let k = 0; k < 3; k++) a[4 * i + k] = a[4 * i + k] * (1 - v) + [0.86, 0.94, 1][k] * v; a[4 * i + 3] = a[4 * i + 3] * (1 - v) + v; };
    for (let y = 0; y < high; y++) for (let x = 0; x < wide; x++) {
      const i = y * wide + x, [gx, gz] = ground(Q * (x + 0.5), Q * (y + 0.5)), u = size.front + 0.1 - gx; let car = 0;
      if (x < pw + 2 * M && y < ph + 2 * M) for (let k = 0; k < Q * Q; k++) car += data[4 * ((Q * y + Math.floor(k / Q)) * w + Q * x + (k % Q)) + 3] / (Q * Q);
      if (u > 0 && gx > -90) over(i, 0.3 * strong * (1 - car) * clamp(u / 0.35) * bell((1.4 * u) / far) * Math.exp(-((Math.abs(gz) / (size.half * (0.95 + 0.12 * u))) ** 4)));
      for (const g of groups.slice(0, 2)) { const d = Math.hypot(x + 0.5 - M - g.x, y + 0.5 - M - g.y) / g.r; over(i, clamp(1.3 * bell(d / 0.24) + 0.45 * glow * bell(d / 0.8) + (glow > 1 ? 0.28 * bell(d / 1.6) : 0))); }
    }
    return { ...cutOut(name, a, wide, high, at[0] - M, at[1] - M), name };
  };
  return [
    ...(alone ? [] : [layer('menu_dark', [[glass.map((v, i) => 0.74 * v), [0, 0, 0], [0, 0, 0], 1, 0]])]),
    layer('menu_tail', [[lens.map((v) => 0.55 * v), [0.95, 0.1, 0.07], [1, 0.08, 0.05], 3, 0.8], [day.map((v, i) => Math.max(0.9 * v, alone ? 0.6 * bright[i] : drawn.hook ? 0 : 0.9 * bright[i])), [1, 1, 1], [0.78, 0.88, 1], 2, 1.1], [day.map((v, i) => Math.max(v, drawn.hook ? 0 : bright[i])), [1, 1, 1], [0.78, 0.88, 1], 7, 2.6, true]]),
    beam('menu_low', 1.5, 0.55, 1), beam('menu_high', 3.4, 1, 1.7),
    layer('menu_brake', [[lens, [1, 0.2, 0.13], [1, 0.08, 0.05], 5, 2.2]], (x, z) => [1, 0.07, 0.04, 0.62 * bell(Math.max(0, Math.abs(z) - edge * 0.7) / 0.45) * (x > size.rear - 0.3 ? bell((x - size.rear - 0.15) / 0.7) : 0)]),
    ...turn,
  ];
}

// ------------------------------------------------------------------ the 3D car in Audi's own pages: drive select and the car menu

/**
 * {lamps: [{name, x, y, fill, img}], places: {page_NAME: [the lamps' picture there]}}. On each page the car stands still in a place of its own once it has moved
 * there: for each place the lamps that are seen, p0, p1 .. in front and p0r, p1r .. at the rear, x and y on the screen
 */
function overPages(camera, size) {
  const Q = 4, M = 38, lamps = [], places = {}, { Exterior: body, Glas: glass } = camera.meshes;
  /** where the lamps are on the screen: [x0, y0, x1, y1] */
  const area = (cam, mesh, mat, rear) => {
    const b = [1e9, 1e9, -1e9, -1e9];
    for (const s of mesh.subs) if (s.mat === mat) for (const i of s.indices) {
      const x = mesh.positions[3 * i]; if (rear ? x < 0.55 * size.rear : x > 0.45 * size.front) continue;
      const p = project([x, mesh.positions[3 * i + 1] + camera.dy, mesh.positions[3 * i + 2]], cam.eye, cam.C, cam.F, cam.cx, cam.cy); if (p[2] < 0.1) return null;
      b[0] = Math.min(b[0], p[0]); b[1] = Math.min(b[1], p[1]); b[2] = Math.max(b[2], p[0]); b[3] = Math.max(b[3], p[1]);
    }
    return b;
  };
  camera.pages.forEach(({ names, ...view }, k) => {
    let any = false;
    for (const rear of [false, true]) {
      if (rear ? view.eye[0] < 0.75 * size.rear : view.eye[0] > 0.7 * size.front) continue;                 // that end is turned away
      const b = area(view, rear ? body : glass, rear ? MAT.REAR : MAT.HEADLIGHT_GLASS, rear); if (!b) continue;
      const x0 = Math.floor(Math.max(0, b[0] - M)), y0 = Math.floor(Math.max(0, b[1] - M)), x1 = Math.ceil(Math.min(camera.wide, b[2] + M)), y1 = Math.ceil(Math.min(H, b[3] + M)); if (x1 - x0 < M + 3 || y1 - y0 < M + 3) continue;
      const cam = { eye: view.eye, C: view.C, F: Q * view.F, cx: Q * (view.cx - x0), cy: Q * (view.cy - y0) }, w = Q * (x1 - x0), h = Q * (y1 - y0);
      const drawn = camera.free(rear ? cam : { ...cam, materials: camera.grille }, w, h, rear ? MAT.REAR : MAT.HEADLIGHT_GLASS, 1);
      for (const l of lit(`p${k}${rear ? 'r' : ''}`, { ...drawn, far: 2.2 }, w, h, rear, leftOf(camera, cam, size, rear))) { any = true; lamps.push(shrunk(l, Q, x0, y0)); }
    }
    if (any) for (const n of names) places['page_' + n] = [`Audi_p${k}`];
  });
  return { lamps, places };
}

// ------------------------------------------------------------------ all of them, and the file for the card

/** the pictures of these designs (letters): {pictures: {name: image}, places: {a lamp's name: [x, y in its picture, and 1 or -1 if it fills to the right or to the left]}}. camera: from pictureCamera; floor: Audi's background, a decoded picture; only: just the main menus */
export function menuPictures(camera, floor, designs = 'abcdefghi', only = false) {
  const size = sizeOf(camera.meshes), pictures = {}, places = {};
  camera = litFor(camera);
  const take = (l, all, lamps = [], at = {}) => {
    for (const [n, p] of Object.entries(at)) places[`${l}_${n}`] = p;
    for (const [n, p] of Object.entries(all)) if (p) pictures[`${l}_${n}`] = p;
    for (const { name, x, y, fill, img } of lamps) { pictures[`${l}_${name}`] = img; places[`${l}_${name}`] = fill ? [x, y, fill] : [x, y]; }
  };
  if ((designs === LAMPS || designs.includes('b')) && !only) take('Audi', {}, overAudi(camera, size));          // with the first design
  if (designs === PAGES) { const { lamps, places: at } = overPages(camera, size); take('Audi', {}, lamps); Object.assign(places, at); }
  if (designs === LAMPS || designs === PAGES) return { pictures, places };
  if (designs.includes('b')) { const { menu, lamps } = front(camera, size, only); take('b', { menu, page_11: only ? null : wheel(camera, size) }, lamps); }
  if (designs.includes('a')) { const { menu, lamps } = silhouette(camera, size, floor, only), small = only ? { lamps: [] } : silhouetteSmall(camera, size); take('a', { menu, page_11: small.page }, [...lamps, ...small.lamps]); }
  if (designs.includes('c')) { const { menu, page, lamps } = horizon(camera, size, floor, only); take('c', { menu, page_11: page }, lamps); }
  for (const l of designs) if (LATER[l]) { const { pictures: all, lamps, places: at } = LATER[l](camera, size, only); take(l, all, lamps, at); }
  return { pictures, places };
}

const text = (s) => new TextEncoder().encode(s);
/**
 * One file with everything the MMI needs: a line "NAME SIZE" for each file, an empty line, then their bytes one after another (sd_package/mod/a4carmenu/sha256.py
 * takes it apart). design: a key of DESIGNS, the one it starts with; fixed: {name: bytes}, the jar and the pictures that are the same for every car
 */
export async function menusFile(camera, floor, design, fixed, screen) {
  const pages = await menuPart(camera, null, PAGES);
  if (design === LAMPS) return menusPack([await menuPart(camera, null, LAMPS), pages], design, fixed, screen);
  const parts = [pages], picture = decodePng(floor);
  for (const l of LETTERS) parts.push(await menuPart(camera, picture, l));
  return menusPack(parts, design, fixed);
}
export const LETTERS = 'bacdefghi';
/** in place of a letter: no design, only the car's lamps for Audi's own main menu (the A3, whose screen is 800 wide: the designs are made for 1024) */
export const LAMPS = 'lamps';
/** the lamps over the 3D car in Audi's drive select and car menu, a part of its own for every car */
export const PAGES = 'pages';
/** one design (or LAMPS, PAGES): {files: {name: PNG}, places} */
export async function menuPart(camera, floor, letter) {
  const { pictures, places } = menuPictures(camera, floor, letter), files = {};
  for (const [name, img] of Object.entries(pictures)) files[name + '.png'] = await encodePng(img, ownHeader(img), Infinity, NATIVE);
  return { files, places };
}
/** the parts as the file for the card. design LAMPS: the parts with the lamps only; screen: how wide the MMI's is */
export function menusPack(parts, design, fixed, screen = 1024) {
  if (design === LAMPS) fixed = Object.fromEntries(['own_menus.jar', 'record.txt'].filter((n) => fixed[n]).map((n) => [n, fixed[n]]));
  const files = Object.assign({ ...fixed }, ...parts.map((p) => p.files)), places = Object.assign({}, ...parts.map((p) => p.places));
  files['lamps.txt'] = text(Object.entries(places).map(([n, at]) => `${n}=${at.join(' ')}\n`).join('') + (screen === 1024 ? '' : `screen=${screen}\n`));
  files['own.txt'] = text(`theme=${design === LAMPS ? 0 : DESIGNS[design].no}\n`);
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
