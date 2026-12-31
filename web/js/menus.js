// The own menus (Front, Silhouette, Horizon and the others in DESIGNS): the pictures that show the car, drawn from its 3D model in the chosen look, and the file
// that carries them onto the card together with the MMI's part and the small pictures (data/menus.pack, made from menus/ by menus/build.sh).
// Two of them stand on Audi's floor: that one comes from the user's own copy (menu_background.png), it is not part of this project. Without it (A3) one is drawn.
import { caliperPicture } from './caliper.js';
import { project } from './carpics.js';
import { isGlass, MAT } from './kzb.js';
import { decodePng, encodePng, NATIVE, ownHeader } from './png.js';
import { glowBlur } from './raster.js';

/** the designs in the order one goes through them (as OwnTheme.ORDER): number (as the MMI keeps the choice), letter in the pictures' names, words */
export const DESIGNS = { halo: { no: 9, letter: 'i', label: 'Halo' }, scan: { no: 10, letter: 'j', label: 'Scan' }, tunnel: { no: 11, letter: 'k', label: 'Tunnel' }, above: { no: 12, letter: 'l', label: 'Above' }, front: { no: 1, letter: 'b', label: 'Front' }, silhouette: { no: 2, letter: 'a', label: 'Silhouette' }, horizon: { no: 3, letter: 'c', label: 'Horizon' },
  wheel: { no: 4, letter: 'd', label: 'Wheel' }, night: { no: 5, letter: 'e', label: 'Night' }, letters: { no: 6, letter: 'f', label: 'Letters' }, strips: { no: 7, letter: 'g', label: 'Strips' }, stage: { no: 8, letter: 'h', label: 'Stage' } };
export const H = 480;
/** The MMI's screen: 1024 wide, the A3's 800. Everything below is placed for both: lay(1024's, 800's) lies between the two as the screen does, so a number stands
 *  beside its counterpart. The MMI's part has the same numbers (OwnScreen). menuPictures sets the width; the pictures are drawn in one go, never two widths at once */
let W = 1024;
export const placedFor = (wide) => (big, small) => big + ((small - big) * (1024 - wide)) / 224;
const lay = (big, small) => placedFor(W)(big, small);
/** words in a design's own typeface: all are in one file, each on characters of its own (menus/fonts.py, OwnFont.java); small: for small words */
export const lettering = (s, letter, small) => [...s].map((c) => { const n = c.charCodeAt(0), k = 'abcdefgh'.indexOf({ j: 'c', k: 'b', l: 'b' }[letter] || letter); return k < 0 || n < 0x20 || n > 0x7e ? c : String.fromCharCode(0xe000 + (2 * k + (small ? 1 : 0)) * 0x160 + n - 0x20); }).join('');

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
/** a floor like Audi's under a dark sky, for a car whose own one is not known (the A3): brightest at the horizon and in the middle */
function ownFloor() {
  const width = lay(1154, 902), data = new Uint8Array(width * H), next = chance(5);          // a little unrest, else it shows steps
  for (let y = 0; y < H; y++) for (let x = 0; x < width; x++) data[y * width + x] = Math.floor((y < 68 ? 6 + 56 * (y / 68) ** 1.4 : 42 + 20 * Math.exp((68 - y) / 14)) * Math.exp(-((Math.abs(x - width / 2) / (0.46 * width)) ** 1.3)) + 0.5 + 1.6 * (next() - 0.5));
  return { width, height: H, channels: 1, data };
}
const image = (to) => ({ width: W, height: H, channels: 3, data: Uint8Array.from(to, (v) => Math.round(255 * clamp(v))) });

// ------------------------------------------------------------------ the designs' pictures

/** the car dark on the left, where the words are; most: how dark beside them */
const wordsAt = (x, most) => { const t = x / W; return t < 0.26 ? 1 : t < 0.42 ? 1 - ((t - 0.26) / 0.16) * (1 - most) : t < 0.62 ? most * (1 - (t - 0.42) / 0.2) : 0; };
const words = (to, most) => paint(to, (x) => [0, 0, 0, wordsAt(x, most)]);

function front(camera, size, only) {
  const s = size.half / 1.54, out = blank();
  const cam = { ...lookAt(-66, 3, 6.2 * s, [size.front + 2.34 * s, 0.75 * s * Math.max(1, size.top / (2.2 * s)) ** 1.6, 0]), F: lay(1630, 1400), cx: lay(848, 672), cy: 255 }, drawn = camera.free({ ...cam, materials: camera.grille }, W, H);
  put(out, drawn.data);
  const most = 0.72 - 0.3 * camera.dark; words(out, most);
  return { menu: image(out), lamps: only ? [] : lit('menu', { ...drawn, shade: (x) => (1 - wordsAt(x, most)) ** 2 }, W, H, false, leftOf(camera, cam, size, false)) };
}
/** its settings: the front wheel from close by */
function wheel(camera, size) {
  const s = size.tyre / 0.98, out = blank(), cam = lookAt(-50, 5, 9 * s, [0, 0.8 * s, 0]);
  put(out, camera.free(pinned(cam, lay(2700, 2300), size.wheel, lay(806, 628), 218), W, H).data, 1.1);
  paint(out, (x) => { const t = x / W; return [0, 0, 0, t < 0.3 ? 1 : t < 0.46 ? 1 - ((t - 0.3) / 0.16) * 0.25 : t < 0.72 ? 0.75 * (1 - (t - 0.46) / 0.26) : 0]; });
  return image(out);
}

const SIDE = (size) => lookAt(0, 2, 13, [(size.front + size.rear) / 2, 0.8, 0]), FOOT = 339;
function silhouette(camera, size, floor, only) {
  const out = blank(), drawn = camera.free(whole(camera, SIDE(size), W / 2, FOOT, lay(850, 690), 262), W, H, [MAT.HEADLIGHT_GLASS, MAT.REAR]), car = drawn.data;
  ground(out, floor, 122);
  spot(out, W / 2, 192, lay(472, 372), 130, [0.73, 0.73, 0.73], [[0, 0.5], [0.55, 0.16], [1, 0]]);
  // its reflection on the floor, fading out
  const mirror = new Float32Array(W * H * 4), one = [0, 1, 2, 3].map(() => new Float32Array(W * H));
  for (let y = FOOT; y < H; y++) for (let x = 0; x < W; x++) for (let k = 0; k < 4; k++) one[k][y * W + x] = car[4 * ((2 * FOOT - y - 1) * W + x) + k];
  one.forEach((c, k) => { const soft = glowBlur(c, W, H, 2); for (let i = 0; i < W * H; i++) mirror[4 * i + k] = soft[i] * 0.34 * clamp(1 - (Math.floor(i / W) - FOOT) / 112); });
  put(out, mirror);
  spot(out, W / 2, FOOT, lay(422, 343), 10, [0, 0, 0], [[0, 1], [0.55, 1], [1, 0]]);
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
  const out = blank(), drawn = camera.free(whole(camera, SIDE(size), lay(768, 590), 279, lay(456, 380), 160), W, H, [MAT.HEADLIGHT_GLASS, MAT.REAR]);
  spot(out, lay(768, 590), 215, lay(460, 370), 190, [0.212, 0.212, 0.212], [[0, 1], [1, 0]]); spot(out, lay(768, 590), 279, lay(238, 198), 7, [0, 0, 0], [[0, 1], [0.5, 1], [1, 0]]);
  put(out, drawn.data);
  return { page: image(out), lamps: beside(drawn, 'page_11') };
}

const REAR = { y: 416, width: 352, height: 300 };
/** ASIDE: how far to the right the car stands on the settings' picture; its lamps are the main menu's, moved */
const ASIDE = () => lay(256, 200);
function horizon(camera, size, floor, only) {
  const s = size.half / 1.54, cam = whole(camera, lookAt(90, 9, 11 * s, [0, 0.62 * s, 0]), W / 2, REAR.y, REAR.width, REAR.height);
  const { data, reverse } = camera.free(cam, W, H), standing = (by) => {
    const out = blank(), moved = by ? new Float32Array(4 * W * H) : data;
    if (by) for (let y = 0; y < H; y++) moved.set(data.subarray(4 * y * W, 4 * (y * W + W - by)), 4 * (y * W + by));
    ground(out, floor);
    if (by) paint(out, (x) => [0, 0, 0, 0.8 * (1 - smooth(clamp((x - lay(330, 260)) / lay(330, 250))))]);         // the words' side is calm
    spot(out, W / 2 + by, 417, 210, 21, [0, 0, 0], [[0, 1], [0.4, 1], [1, 0]]);
    put(out, moved);
    return image(out);
  };
  return { menu: standing(0), page: only ? null : standing(ASIDE()), lamps: [...rearLamps(camera, cam), ...(only ? [] : [...reversing('lamp', { data, reverse }, W, H), ...ahead('lamp', cam, size, data)])] };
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
/** the calipers alone, seen by the camera `at` onto the front wheel, w x h: painted, as the 3D car's are only plain ones */
function brakes(camera, size, at, w, h) {
  const { positions: p, subs } = camera.meshes.Tires, [x, y, z] = size.wheel, deep = discDepth(camera.meshes, size.wheel, size.tyre); let R = 0; for (const i of subs.find((s) => s.mat === MAT.RIM).indices) if (p[3 * i] < 0 && p[3 * i + 2] > 0) R = Math.max(R, Math.hypot(p[3 * i] - x, p[3 * i + 1] - y));
  const hub = project([x, y, z - deep], at.eye, at.C, at.F, at.cx, at.cy); return caliperPicture(w, h, hub, (R * at.F) / hub[2], camera.calipers);
}
/** b over a, both with their colours times alpha; into a new one */
const onto = (a, b) => { const o = Float32Array.from(a); for (let i = 0; i < o.length; i += 4) for (let q = 0; q < 4; q++) o[i + q] = b[i + q] + a[i + q] * (1 - b[i + 3]); return o; };
/** Wheel: the front wheel round `cx`, its tyre `d` high, dark up to `from` where the words are */
function rim(camera, size, yaw, cx, d, r, from) {
  const out = blank(), cam = lookAt(yaw, yaw ? 2 : 0, 9 * (size.tyre / 0.987), [size.wheel[0], 0.5, 0]), z = project(size.wheel, cam.eye, cam.C, 1, 0, 0)[2];
  const at = pinned(cam, (d * z) / size.tyre, size.wheel, cx, 240), cut = z + discDepth(camera.meshes, size.wheel, size.tyre);
  // a painted caliper lies between what is behind the wheel's spokes and the wheel
  put(out, camera.calipers ? onto(onto(camera.free({ ...at, bare: true, near: cut }, W, H).data, brakes(camera, size, at, W, H)), camera.free({ ...at, bare: true, far: cut }, W, H).data) : camera.free(at, W, H).data, 1.15);
  paint(out, (x) => { const t = x / W; return [0, 0, 0, t < from ? 1 : t < from + 0.16 ? 1 - (t - from) / 0.16 : t > 0.86 ? 5 * (t - 0.86) : 0]; });
  if (r) scale(out, cx, r);
  return image(out);
}
/** how far behind the front wheel's outside its brake disc lies (a large flat ring in the mesh of the wheels), or where the spokes are over if the car has none there */
function discDepth({ Tires: { positions: p, subs } }, [cx, cy, side], tyre) {
  const flat = new Map(), R = tyre / 2;
  for (const { indices } of subs) for (let i = 0; i < indices.length; i += 3) {
    const v = [indices[i], indices[i + 1], indices[i + 2]]; if (v.some((k) => p[3 * k] > 0 || p[3 * k + 2] < 0)) continue;
    const [a, b, c] = v.map((k) => [(p[3 * k] - cx) / R, (p[3 * k + 1] - cy) / R, (side - p[3 * k + 2]) / R]);
    if (Math.abs(a[2] - b[2]) + Math.abs(a[2] - c[2]) > 0.012 || a[2] < 0.15 || a[2] > 0.45 || [a, b, c].some((q) => Math.hypot(q[0], q[1]) > 0.63)) continue;
    const k = Math.round(a[2] * 50); flat.set(k, (flat.get(k) || 0) + Math.abs((b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1])) / (2 * Math.PI));
  }
  const [at, area] = [...flat].reduce((m, e) => (e[1] > m[1] ? e : m), [0, 0]);
  return R * (area > 0.1 ? at / 50 - 0.025 : 0.3);
}
/**
 * Wheel, the parts that turn: {pictures: {wheel: tyre and rim without the light's direction, blur: the same turning fast, behind: what one sees between the spokes and
 * does not turn (the brake disc and its caliper, not the wheel on the car's other side), over: what stays before them (the light from above, the wing before the tyre, the dark at the words' side)}, places}. All lie round
 * `cx`, 240 on the still picture, and at rest look like it
 */
function turning(camera, size, cx, d, from) {
  const D = 2 * Math.ceil(0.515 * d) + 4, m = D / 2, n = D * D, cam = lookAt(0, 0, 9 * (size.tyre / 0.987), [size.wheel[0], 0.5, 0]), F = (d * project(size.wheel, cam.eye, cam.C, 1, 0, 0)[2]) / size.tyre, mark = [MAT.RIM, MAT.RUBBER];
  const at0 = pinned(cam, F, size.wheel, m, m), cut = cam.eye[2] - size.wheel[2] + discDepth(camera.meshes, size.wheel, size.tyre);
  const alone = camera.free({ ...at0, only: camera.calipers ? 'Wheel' : 'Tires', far: cut }, D, D, mark).data, still = camera.free({ ...at0, bare: !!camera.calipers, near: cut, far: cut + size.tyre }, D, D, mark).data, { data: car, lamps: seen } = camera.free(at0, D, D, mark);
  const rest = camera.calipers ? onto(still, brakes(camera, size, at0, D, D)) : still;
  // round the hub: each ring's mean, and how much brighter one side of it is (a rim's spokes even out, the light does not)
  const R = Math.floor(m), N = 1440, polar = (x, y) => [Math.hypot(x, y), Math.floor(((Math.atan2(y, x) / (2 * Math.PI) + 1) % 1) * N)];
  // from outside up to the first bit of the wheel something stands before it
  const edge = new Float32Array(N).fill(R);
  for (let k = 0; k < N; k++) { const a = (2 * Math.PI * (k + 0.5)) / N; for (let r = R - 1; r >= 0; r--) { if (seen[Math.floor(m + r * Math.sin(a)) * D + Math.floor(m + r * Math.cos(a))] > 0.5) break; edge[k] = r; } }
  const covered = new Uint8Array(n);
  for (let i = 0; i < n; i++) { const [r, k] = polar((i % D) + 0.5 - m, Math.floor(i / D) + 0.5 - m); covered[i] = r >= edge[k] - 1.5 ? 1 : 0; }
  const mean = new Float32Array(4 * R), side = [new Float32Array(R), new Float32Array(R), new Float32Array(R)];
  for (let r = 0; r < R; r++) for (let k = 0; k < N; k++) {
    const a = (2 * Math.PI * k) / N, c = Math.cos(a), s = Math.sin(a), x = m + (r + 0.5) * c - 0.5, y = m + (r + 0.5) * s - 0.5, x0 = Math.floor(x), y0 = Math.floor(y), fx = x - x0, fy = y - y0; let l = 0;
    for (let q = 0; q < 4; q++) { const at = (u, v) => (u < 0 || v < 0 || u >= D || v >= D ? 0 : alone[4 * (v * D + u) + q]), v = (at(x0, y0) * (1 - fx) + at(x0 + 1, y0) * fx) * (1 - fy) + (at(x0, y0 + 1) * (1 - fx) + at(x0 + 1, y0 + 1) * fx) * fy; mean[4 * r + q] += v / N; if (q < 3) l += v / 3; }
    side[0][r] += l / N; side[1][r] += (2 * l * c) / N; side[2][r] += (2 * l * s) / N;
  }
  const soft = side.map((v) => v.map((_, r) => { let t = 0, w = 0; for (let k = -18; k <= 18; k++) if (r + k >= 0 && r + k < R) { const g = Math.exp(-((k / 8) ** 2)); t += g * v[r + k]; w += g; } return t / w; }));
  /** the light on the still wheel at x, y from the hub: 1 on the bright side */
  const light = (x, y) => { const r = Math.hypot(x, y) || 1, k = Math.min(R - 1, Math.floor(r)), [l, a, b] = soft.map((v) => v[k]), h = Math.hypot(a, b); return l + h < 1e-4 ? 1 : Math.max(0.3, (l + (a * x + b * y) / r) / (l + h)); };
  const wheel = new Float32Array(4 * n), blur = new Float32Array(4 * n), back = new Float32Array(4 * n), top = new Float32Array(4 * W * H);
  for (let i = 0; i < n; i++) {
    const x = (i % D) + 0.5 - m, y = Math.floor(i / D) + 0.5 - m, r = Math.hypot(x, y), a = alone[4 * i + 3], g = light(x, y), k = Math.max(0, Math.min(R - 2, Math.floor(r - 0.5))), f = clamp(r - 0.5 - k), away = clamp(R - r);
    for (let q = 0; q < 3; q++) { wheel[4 * i + q] = Math.min(a, (1.15 * alone[4 * i + q]) / g); const v = mean[4 * k + q] * (1 - f) + mean[4 * k + 4 + q] * f, [l, p, z] = soft.map((u) => u[k]); blur[4 * i + q] = away * Math.min(1, (1.15 * v * (l + Math.hypot(p, z))) / Math.max(1e-4, l)); }
    back[4 * i + 3] = clamp(d / 2 - 3 - r); for (let q = 0; q < 3; q++) back[4 * i + q] = back[4 * i + 3] * Math.min(1, (1.15 * rest[4 * i + q]) / g);
    wheel[4 * i + 3] = a; blur[4 * i + 3] = away * (mean[4 * k + 3] * (1 - f) + mean[4 * k + 7] * f);
  }
  for (let y = 0, i = 0; y < H; y++) for (let x = 0; x < W; x++, i++) {
    const u = x + 0.5 - cx, v = y + 0.5 - 240; if (Math.hypot(u, v) > R) continue;
    const t = (x + 0.5) / W, dark = t < from ? 1 : t < from + 0.16 ? 1 - (t - from) / 0.16 : t > 0.86 ? 5 * (t - 0.86) : 0, j = Math.floor(v + m) * D + Math.floor(u + m), before = covered[j] ? Math.max(0, alone[4 * j + 3] - seen[j]) : 0, keep = (1 - dark) * (1 - before) * light(u, v);
    for (let q = 0; q < 3; q++) top[4 * i + q] = (1 - dark) * before * Math.min(1, 1.15 * car[4 * j + q]);
    top[4 * i + 3] = 1 - keep;
  }
  const picture = (a, w) => { const out = new Uint8Array(a.length); for (let i = 0; i < a.length; i += 4) if (a[i + 3] > 0.002) { for (let q = 0; q < 3; q++) out[i + q] = Math.round(255 * clamp(a[i + q] / a[i + 3])); out[i + 3] = Math.round(255 * clamp(a[i + 3])); } return { width: w, height: a.length / 4 / w, channels: 4, data: out }; };
  const x0 = Math.max(0, Math.floor(cx - R)), x1 = Math.min(W, Math.ceil(cx + R));
  return { pictures: { wheel: picture(wheel, D), blur: picture(blur, D), behind: picture(back, D), over: cutFrom(top, [x0, 0, x1, H]) }, places: { wheel: [cx, 240], over: [x0, 0] } };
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
const STRIP = () => lay(460, 370);
function strips(camera, size, only) {
  const s = size.half / 1.54, wide = STRIP();
  return PARTS.map((p, no) => {
    const cam = p ? { ...lookAt(p[0], p[1], p[2] * s, [size.front + ((size.rear - size.front) * p[3][0]) / 7.13, size.top * p[3][1], size.half * p[3][2]]), F: p[4] * lay(1, 0.88), cx: wide / 2, cy: 240 }
      : pinned(lookAt(-20, 2, 7 * s, size.wheel), 2900 * lay(1, 0.88) * (0.987 * s / size.tyre), size.wheel, wide / 2, 240);
    const rear = !!p && p[0] > 0, drawn = camera.free({ ...cam, materials: camera.grille }, wide, H, rear ? MAT.REAR : MAT.HEADLIGHT_GLASS), { data } = drawn, out = new Uint8Array(3 * wide * H), bright = p ? p[5] : 1.1;
    for (let i = 0; i < wide * H; i++) for (let k = 0; k < 3; k++) out[3 * i + k] = Math.round(255 * Math.min(1, 0.04 * (1 - data[4 * i + 3]) + data[4 * i + k] * bright) * (1 - 0.92 * clamp((Math.floor(i / wide) - 210) / 230)) * (0.4 + 0.6 * clamp((Math.floor(i / wide) - 20) / 60)));
    return { picture: { width: wide, height: H, channels: 3, data: out }, lamps: only ? [] : lit('strip' + (no + 1), drawn, wide, H, rear, leftOf(camera, cam, size, rear)) };
  });
}

/** the pictures of these, by letter, with their lamps; only: those of the main menu, as the page shows it, without lamps */
const LATER = {
  d: (camera, size, only) => {
    const menu = rim(camera, size, 0, lay(700, 575), lay(545, 470), lay(338, 291), lay(0.36, 0.35)); if (only) return { pictures: { menu } };
    const { pictures, places } = turning(camera, size, lay(700, 575), lay(545, 470), lay(0.36, 0.35));
    return { pictures: { menu, ...pictures, page_11: rim(camera, size, 8, lay(800, 640), lay(670, 560), 0, 0.41) }, places };
  },
  e: (camera, size, only) => {
    const s = size.half / 1.54, mid = size.top * 0.32, low = (x, y) => [0, 0, 0, y < 140 ? 1 - y / 140 : y > 300 ? clamp((y - 300) / 105) : 0];
    const cam = whole(camera, lookAt(-90, 2, 10 * s, [size.front, mid, 0]), W / 2, 400, lay(700, 640), 500), { picture: menu, drawn } = night(camera, cam, 0.6, MAT.HEADLIGHT_GLASS, low);
    if (only) return { pictures: { menu } };
    const back = whole(camera, lookAt(90, 3, 10 * s, [size.rear, mid, 0]), lay(712, 590), 420, lay(700, 500), 520), rear = night(camera, back, 0.6, MAT.REAR, LEFT, [1.1, 0.5, 0.5]);
    return { pictures: { menu, page_11: rear.picture }, lamps: [...lit('menu', drawn, W, H, false, leftOf(camera, cam, size, false)), ...lit('page_11', rear.drawn, W, H, true, leftOf(camera, back, size, true))] };
  },
  f: (camera, size, only) => {
    const out = blank(), mid = (size.front + size.rear) / 2, s = size.half / 1.54, box = [lay(120, 30), 60, lay(904, 770), 460];
    spot(out, W / 2, 200, lay(740, 580), 370, [0.16, 0.16, 0.16], [[0, 1], [1, 0]]);
    const page = out.slice();
    spot(out, W / 2, 390, lay(430, 385), 26, [0, 0, 0], [[0, 1], [0.5, 0.9], [1, 0]]);
    const car = (yaw, mark, ...at) => { const cam = whole(camera, lookAt(yaw, 4, 11 * s, [mid, size.top * 0.28, 0]), ...at), d = camera.free({ ...cam, materials: camera.grille }, W, H, mark); return { cam, drawn: { ...d, data: d.data.map((v, i) => (i % 4 === 3 ? v : Math.min(1, v * 1.1))) } }; };
    const one = car(-42, MAT.HEADLIGHT_GLASS, W / 2, 436, lay(750, 670), 330), pictures = { menu: image(out), car: cutFrom(one.drawn.data, box) };
    if (only) return { pictures };
    const two = car(42, MAT.REAR, lay(745, 575), 400, lay(520, 420), 300);
    spot(page, lay(745, 575), 385, lay(290, 234), 20, [0, 0, 0], [[0, 1], [0.5, 0.9], [1, 0]]); put(page, two.drawn.data);
    return { pictures: { ...pictures, page_11: image(page) }, lamps: [...lit('car', one.drawn, W, H, false, leftOf(camera, one.cam, size, false)).concat(behind('car', camera, one.cam, size)).map((l) => ({ ...l, x: l.x - box[0], y: l.y - box[1] })), ...lit('page_11', two.drawn, W, H, true, leftOf(camera, two.cam, size, true))] };
  },
  g: (camera, size, only) => {
    const s = size.half / 1.54, out = blank(), parts = strips(camera, size, only), pictures = { menu: image(blank()), ...Object.fromEntries(parts.map((p, i) => ['strip' + (i + 1), p.picture])) };
    if (only) return { pictures };
    const cam = { ...lookAt(-62, 4, 7 * s, [size.front + 1.1 * s, size.top * 0.3, 0.33 * size.half]), F: lay(1750, 1400), cx: lay(700, 590), cy: 240 }, drawn = camera.free({ ...cam, materials: camera.grille }, W, H);
    const side = (x) => [0, 0, 0, clamp(1 - (x / W - lay(0.3, 0.4)) / lay(0.28, 0.26))];
    put(out, drawn.data); paint(out, side); paint(out, (x, y) => [0, 0, 0, clamp((y - 340) / 90)], [0, 340, W, H]);
    return { pictures: { ...pictures, page_11: image(out) }, lamps: [...parts.flatMap((p) => p.lamps), ...lit('page_11', { ...drawn, shade: (x) => 1 - side(x)[3] }, W, H, false, leftOf(camera, cam, size, false))] };
  },
};

// ------------------------------------------------------------------ Stage

const BACK = [[0, 0x70], [0.36, 0x42], [0.72, 0x18], [1, 5], [9, 5]].map(([t, v]) => [t, v / 255]);
const FROM = () => lay(384, 300);                     // the car's pictures only cover the right side, from here on
/** the light behind everything; floor: it ends in the dark below the car */
function backdrop(floor) {
  const out = blank();
  paint(out, (x, y) => {
    const t = Math.hypot((x - lay(770, 602)) / lay(560, 438), (y - 190) / 330), i = BACK.findIndex(([s]) => s > t), [a, b] = [BACK[i - 1], BACK[i]], q = (t - a[0]) / (b[0] - a[0]), v = a[1] + (b[1] - a[1]) * q;
    return [v, v, v, 1];
  });
  if (floor) dusk(out);
  return out;
}
const dusk = (to) => paint(to, (x, y) => [0.02, 0.02, 0.02, clamp((y - 340) / 92)]);
/** Stage: the car from another side for every function, beside the list */
function stage(camera, size, only) {
  const s = size.half / 1.54, mid = (size.front + size.rear) / 2, y = size.top * 0.275, L = MAT.HEADLIGHT_GLASS, bright = (v) => 1 + (v - 1) * camera.dark, empty = backdrop(false), from = FROM(), dim = (x) => smooth(clamp((x - from - 8) / lay(210, 170)));
  const near = (yaw, pitch, dist, x, h, z, F, cx) => ({ ...lookAt(yaw, pitch, dist * s, [x, size.top * h + camera.dy, size.half * z]), F: F * lay(1, 0.85), cx: cx + lay(0, -168), cy: 240 });
  const views = [
    [whole(camera, lookAt(-52, 5, 9 * s, [mid, y, 0]), lay(800, 610), 425, lay(900, 700), 360), 1.5, L],
    [near(-90, 3, 8, size.front, 0.275, 0, 2300, 800), 1.5, L],
    [near(-66, 5, 6, size.front + 0.4 * s, 0.3, 0.4, 2500, 750), 1.4, L],
    [pinned(lookAt(-14, 3, 8 * s, size.wheel), (8 * s * lay(500, 425)) / size.tyre, size.wheel, lay(760, 592), 245), 1.4],
    [near(-40, 9, 7, mid - 0.5 * s, 0.55, 0.58, 2300, 760), 1.7],
    [whole(camera, lookAt(-14, 4, 10 * s, [mid - 1, y, 0]), lay(860, 672), 425, lay(1150, 920), 420), 1.5, L],
    [whole(camera, lookAt(-28, 42, 14 * s, [mid, y, 0]), lay(790, 600), 440, lay(760, 600), 400), 1.8],
    [whole(camera, lookAt(50, 6, 9 * s, [mid, y, 0]), lay(760, 590), 425, lay(900, 700), 360), 1.5, MAT.REAR],
    [near(62, 5, 6, size.rear - 0.4 * s, 0.366, 0.4, 2500, 760), 1.5, MAT.REAR]];
  const pictures = { menu: image(backdrop(true)) }, lamps = [];
  views.slice(0, only ? 1 : 9).forEach(([cam, k, mark], i) => {
    const out = empty.slice(), drawn = camera.free({ ...cam, materials: camera.grille }, W, H, mark), { data } = drawn, f = bright(k), rear = mark === MAT.REAR;
    put(out, data.map((v, j) => { const t = dim((j >> 2) % W); return j % 4 === 3 ? v * t : Math.min(1, v * f) * t; }));
    dusk(out);
    const all = image(out), part = new Uint8Array(3 * (W - from) * H);
    for (let r = 0; r < H; r++) part.set(all.data.subarray(3 * (r * W + from), 3 * (r + 1) * W), 3 * r * (W - from));
    pictures['view' + (i + 1)] = { width: W - from, height: H, channels: 3, data: part };
    if (only) return;
    const on = mark ? lit('view' + (i + 1), { ...drawn, shade: dim }, W, H, rear, leftOf(camera, cam, size, rear)).concat(rear ? [] : behind('view' + (i + 1), camera, cam, size)).filter((l) => l.x > from) : [];
    lamps.push(...on.map((l) => ({ ...l, x: l.x - from })));
    if (i === 8) { pictures.page_11 = all; lamps.push(...on.map((l) => ({ ...l, name: l.name.replace(/^view9/, 'page_11') }))); }
  });
  return { pictures, lamps };
}
LATER.h = stage;

// ------------------------------------------------------------------ Halo

/** where the ring of light behind the car meets the floor, on the main menu and on the settings (the MMI's part draws the ring, OwnHalo) */
const HALO = { menu: { floor: 336 }, page: { floor: 318 } };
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
/** the car in little light (dim) with its lamps on, its shadow and its mirror image in a wet floor, which begins at `floor`; wet(y): how much it mirrors there */
function onWet(camera, cam, size, mark, floor, wet, dim) {
  const n = W * H, rear = mark === MAT.REAR, view = { ...cam, materials: camera.grille }, drawn = camera.free(view, W, H, mark), { data, lamps } = drawn, below = mirrored(cam), under = camera.free({ ...below, materials: camera.grille }, W, H, mark);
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
  return { out, data, lamps, drawn, below, softly };
}
/**
 * The car before the ring, for the page `name`: {pictures, lamps}. car: the car in little light with its lamps on, its shadow and its mirror image in the
 * floor; beam1..: what the ring's light adds, white (the MMI's part gives it the function's colour); lamps: the indicators
 */
function before(name, camera, cam, size, mark, only) {
  const n = W * H, rear = mark === MAT.REAR, { floor } = HALO[name], wet = (y) => 0.5 * clamp(1 - (y - floor - 40) / 95) ** 1.2, { out, data, lamps, drawn, below, softly } = onWet(camera, cam, size, mark, floor, wet, 0.62 - 0.2 * paintOf(camera.paint).light);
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
  const one = before('menu', camera, see(-38, 3.6, W / 2, 386, lay(610, 570), 236), size, MAT.HEADLIGHT_GLASS, only), pictures = { menu: { width: 8, height: 8, channels: 3, data: new Uint8Array(192) }, ...one.pictures };
  if (only) return { pictures, places: one.places };
  const two = before('page', camera, see(40, 4, lay(762, 588), 356, lay(440, 370), 190), size, MAT.REAR);
  return { pictures: { ...pictures, ...two.pictures }, places: { ...one.places, ...two.places }, lamps: [...one.lamps, ...two.lamps] };
};

// ------------------------------------------------------------------ Scan: the car as a drawing, made real by a cut of light

/**
 * The car as a line drawing, as free() would see it: {ink: how much of a line is at a pixel, x: where along the car the pixel is, 99 beside it}.
 * Drawn are the edges with a crease, between two materials and on the outline, as far as nothing is in front of them
 */
function drawing(camera, cam, Q = 2) {
  const w = W * Q, h = H * Q, z = new Float32Array(w * h).fill(1e9), at = new Float32Array(w * h).fill(99), ink = new Float32Array(w * h), edges = new Map(), { eye, C } = cam, corner = new Map();
  for (const name of ['Exterior', 'Glas', 'Tires']) {
    const { positions: p, count, subs } = camera.meshes[name], low = name === 'Tires' ? 0 : camera.dy, crease = Math.cos(rad(name === 'Tires' ? 50 : 32)), q = new Float32Array(3 * count), same = new Uint32Array(count);
    for (let i = 0; i < count; i++) {
      const a = p[3 * i] - eye[0], b = p[3 * i + 1] + low - eye[1], c = p[3 * i + 2] - eye[2], d = -(C[2] * a + C[5] * b + C[8] * c);
      q[3 * i] = Q * (cam.cx + (cam.F * (C[0] * a + C[3] * b + C[6] * c)) / d); q[3 * i + 1] = Q * (cam.cy - (cam.F * (C[1] * a + C[4] * b + C[7] * c)) / d); q[3 * i + 2] = d;
      const key = (Math.round(p[3 * i] * 400) + 4096) * 67108864 + (Math.round((p[3 * i + 1] + low) * 400) + 4096) * 8192 + Math.round(p[3 * i + 2] * 400) + 4096; let k = corner.get(key); if (k === undefined) corner.set(key, (k = corner.size)); same[i] = k;
    }
    for (const { mat, indices: I } of subs) for (let t = 0; t + 2 < I.length; t += 3) {
      const [i, j, k] = [I[t], I[t + 1], I[t + 2]], ux = p[3 * j] - p[3 * i], uy = p[3 * j + 1] - p[3 * i + 1], uz = p[3 * j + 2] - p[3 * i + 2], vx = p[3 * k] - p[3 * i], vy = p[3 * k + 1] - p[3 * i + 1], vz = p[3 * k + 2] - p[3 * i + 2];
      let nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx; const l = Math.sqrt(nx * nx + ny * ny + nz * nz); if (l < 1e-9) continue; nx /= l; ny /= l; nz /= l;
      const face = nx * (eye[0] - p[3 * i]) + ny * (eye[1] - p[3 * i + 1] - low) + nz * (eye[2] - p[3 * i + 2]) > 0;
      for (const [a, b] of [[i, j], [j, k], [k, i]]) {
        const A = Math.min(same[a], same[b]), B = Math.max(same[a], same[b]); if (A === B) continue; const e = edges.get(A * 1048576 + B);
        if (!e) edges.set(A * 1048576 + B, { a: [q[3 * a], q[3 * a + 1], q[3 * a + 2]], b: [q[3 * b], q[3 * b + 1], q[3 * b + 2]], nx, ny, nz, face, mat, crease, k: 0.55 });
        else if (e.k === 0.55) { const dot = Math.abs(nx * e.nx + ny * e.ny + nz * e.nz); e.k = face !== e.face && dot < 0.995 ? 1 : dot < e.crease ? 0.6 : mat !== e.mat ? 0.5 : 0; }
      }
      const [ax, ay, az, bx, by, bz, cx, cy, cz] = [q[3 * i], q[3 * i + 1], 1 / q[3 * i + 2], q[3 * j], q[3 * j + 1], 1 / q[3 * j + 2], q[3 * k], q[3 * k + 1], 1 / q[3 * k + 2]], area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax); if (Math.abs(area) < 1e-6) continue;
      const x0 = Math.max(0, Math.floor(Math.min(ax, bx, cx))), x1 = Math.min(w - 1, Math.ceil(Math.max(ax, bx, cx))), y0 = Math.max(0, Math.floor(Math.min(ay, by, cy))), y1 = Math.min(h - 1, Math.ceil(Math.max(ay, by, cy)));
      for (let y = y0; y <= y1; y++) for (let x = x0, o = y * w + x0; x <= x1; x++, o++) {
        const b1 = ((x + 0.5 - ax) * (cy - ay) - (y + 0.5 - ay) * (cx - ax)) / area, b2 = ((bx - ax) * (y + 0.5 - ay) - (by - ay) * (x + 0.5 - ax)) / area, b0 = 1 - b1 - b2; if (b0 < 0 || b1 < 0 || b2 < 0) continue;
        const d = 1 / (b0 * az + b1 * bz + b2 * cz); if (d < z[o]) { z[o] = d; at[o] = d * (b0 * az * p[3 * i] + b1 * bz * p[3 * j] + b2 * cz * p[3 * k]); }
      }
    }
  }
  for (const { a, b, k } of edges.values()) {
    if (!k) continue; const n = Math.ceil(Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1]))) + 1; if (n > 4000) continue;
    for (let s = 0; s <= n; s++) {
      const t = s / n, x = Math.floor(a[0] + (b[0] - a[0]) * t), y = Math.floor(a[1] + (b[1] - a[1]) * t); if (x < 1 || y < 1 || x >= w - 1 || y >= h - 1) continue;
      const o = y * w + x, d = 1 / ((1 - t) / a[2] + t / b[2]); if (d < Math.max(z[o], z[o - 1], z[o + 1], z[o - w], z[o + w]) + 0.012) for (const c of Q > 2 ? [o, o + 1, o + w] : [o]) if (ink[c] < k) ink[c] = k;
    }
  }
  const small = new Float32Array(W * H), x = new Float32Array(W * H);
  for (let v = 0; v < H; v++) for (let u = 0; u < W; u++) { let s = 0, far = 99; for (let b = 0; b < Q; b++) for (let a = 0; a < Q; a++) { const o = (v * Q + b) * w + u * Q + a; s += ink[o]; far = Math.min(far, at[o]); } small[v * W + u] = Math.min(1, (s * 1.25) / (Q * (Q > 2 ? 3 : 1.6))); x[v * W + u] = far; }
  return { ink: small, x };
}
/** into how many slices the car is cut; the MMI's part (OwnScan) has the same number. After the first ones the headlight is whole */
const CUTS = 18;
/** the light of the cut at x0, in white: along the car's skin, a little on the paint before it, and on the floor beside the car. foot: where the cut meets the floor there */
function cutLight(at, cam, size, x0) {
  const n = W * H, core = new Float32Array(n), a = new Float32Array(4 * n), s = size.half / 1.54, p = [0.95, 1.65].map((z) => project([x0, 0, z * size.half], cam.eye, cam.C, cam.F, cam.cx, cam.cy));
  for (let i = 0; i < n; i++) if (at[i] < 50) core[i] = Math.exp(-(((at[i] - x0) / (0.022 * s)) ** 2));
  const long = Math.hypot(p[1][0] - p[0][0], p[1][1] - p[0][1]) || 1;
  for (let y = Math.floor(Math.min(p[0][1], p[1][1])) - 2; y <= Math.max(p[0][1], p[1][1]) + 2; y++) for (let x = Math.floor(Math.min(p[0][0], p[1][0])) - 2; x <= Math.max(p[0][0], p[1][0]) + 2; x++) {
    const i = y * W + x; if (y < 0 || y >= H || x < 0 || x >= W || at[i] < 50) continue;
    const t = ((x + 0.5 - p[0][0]) * (p[1][0] - p[0][0]) + (y + 0.5 - p[0][1]) * (p[1][1] - p[0][1])) / long, d = Math.abs((x + 0.5 - p[0][0]) * (p[1][1] - p[0][1]) - (y + 0.5 - p[0][1]) * (p[1][0] - p[0][0])) / long;
    core[i] = Math.max(core[i], 0.85 * clamp(1.4 - d) * clamp(t / 4 + 1) * clamp(1.3 * (1 - t / long)));
  }
  const near = glowBlur(core, W, H, 5), wide = glowBlur(core, W, H, 20);
  for (let i = 0; i < n; i++) { const skin = at[i] < x0 ? 0.3 * Math.exp((at[i] - x0) / (0.42 * s)) : 0, v = 1 - (1 - clamp(core[i])) * (1 - clamp(1.1 * near[i])) * (1 - clamp(1.7 * wide[i])) * (1 - skin); a.fill(v < 0.006 ? 0 : v, 4 * i, 4 * i + 4); }
  return { a, foot: Math.round((p[0][0] + p[1][0]) / 2 - (p[1][0] - p[0][0]) / 2) };
}
LATER.j = (camera, size, only) => {
  const target = [(size.front + size.rear) / 2, size.top * 0.2, 0], s = size.half / 1.54, plane = (k) => size.front + ((size.rear - size.front) * k) / CUTS;
  const see = (yaw, pitch, ...at) => whole(camera, lookAt(yaw, pitch, 9.5 * s, target), ...at), drawn = (cam) => camera.free({ ...cam, materials: camera.grille }, W, H, MAT.HEADLIGHT_GLASS);
  const paper = (cam, ink, x, y) => { const out = blank(); spot(out, x, y, lay(520, 406), 260, [0.03, 0.036, 0.046], [[0, 1], [0.4, 0.6], [0.7, 0.2], [1, 0]]); for (let i = 0; i < W * H; i++) if (ink[i]) for (let k = 0; k < 3; k++) out[3 * i + k] += (1 - out[3 * i + k]) * 0.72 * ink[i] * [0.62, 0.72, 0.82][k]; return out; };
  const bright = 1.25 - 0.35 * paintOf(camera.paint).light, cam = see(-34, 9, W / 2, 366, lay(760, 680), 296), one = drawn(cam), { ink, x: at } = drawing(camera, cam), pictures = { menu: image(paper(cam, ink, W / 2, 240)) }, places = {};
  for (let k = 1; k <= CUTS; k++) {
    if (only && k > 3) break;
    // the slice before this cut; a little of the one before it as well, so that no line is left between them
    const a = new Float32Array(4 * W * H), lo = plane(k - 1) - (k === 1 ? 9 : 0.03 * s), hi = k === CUTS ? 50 : plane(k);
    for (let i = 0; i < W * H; i++) { const m = one.data[4 * i + 3]; if (!m || at[i] < lo || at[i] > hi) { if (!(k === CUTS && m && at[i] > 50)) continue; } for (let c = 0; c < 3; c++) a[4 * i + c] = Math.min(m, one.data[4 * i + c] * bright); a[4 * i + 3] = m; }
    const p = cutOut('', a, W, H, 0, 0); pictures['part' + k] = p.img; places['part' + k] = [p.x, p.y];
    const { a: light, foot } = cutLight(at, cam, size, plane(k)), l = cutOut('', light, W, H, 0, 0); pictures['cut' + k] = l.img; places['cut' + k] = [l.x, l.y]; places['foot' + k] = [foot, 0];
  }
  if (only) return { pictures, places };
  // the settings: seen from behind, one half drawn, one real
  const other = see(38, 7, lay(748, 596), 352, lay(470, 360), 210), two = camera.free({ ...other, materials: camera.grille }, W, H, MAT.REAR), draft = drawing(camera, other), x0 = size.front + 0.52 * (size.rear - size.front), page = paper(other, draft.ink, lay(748, 596), 230), { a: light } = cutLight(draft.x, { ...other }, size, x0);
  for (let i = 0; i < W * H; i++) { const m = two.data[4 * i + 3]; if (m && draft.x[i] > x0) for (let c = 0; c < 3; c++) page[3 * i + c] = page[3 * i + c] * (1 - m) + Math.min(1, two.data[4 * i + c] * bright); for (let c = 0; c < 3; c++) page[3 * i + c] += (1 - page[3 * i + c]) * light[4 * i] * [0.8, 0.9, 1][c]; }
  return { pictures: { ...pictures, page_11: image(page) }, places, lamps: [...lit('menu', one, W, H, false, leftOf(camera, cam, size, false)), ...behind('menu', camera, cam, size), ...lit('page_11', two, W, H, true, leftOf(camera, other, size, true))] };
};

// ------------------------------------------------------------------ Tunnel: frames of light that come towards one

/** where all lines meet, the frame of the chosen function: how far away it is, how far apart they are (the MMI's part, OwnTunnel, has the same numbers) */
const TUNNEL = { get x() { return lay(560, 442); }, y: 182, get F() { return lay(780, 640); }, depth: 9, gap: 5, up: 1.74, side: 1.2 };
/** a frame `d` away in white, its line `wide` pixels, with its mirror image in the wet floor: [picture's numbers, x, y], x and y from where all lines meet */
function frameOf(d, wide, vx = TUNNEL.side) {
  const { F, up } = TUNNEL, q = F / d, hw = 3.6 * q, top = -(3.3 - up) * q, floor = up * q, mx = vx * q, r = 0.7 * q, room = 46, X = Math.floor(mx - hw - room), Y = Math.floor(top - room), w = Math.ceil(2 * hw) + 2 * room, h = Math.ceil(2 * (floor - top)) + 2 * room, line = new Float32Array(w * h), below = new Float32Array(w * h);
  /** how far a point is from the frame: a box with round corners at the top */
  const far = (x, y) => { const ax = Math.abs(x - mx), ay = y - top; if (ax > hw - r && ay < r) return Math.abs(Math.hypot(ax - hw + r, r - ay) - r); return ay < 0 ? Math.hypot(Math.max(0, ax - hw + r), ay) : Math.min(Math.abs(ax - hw), Math.abs(ay)); };
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const x = X + i + 0.5, y = Y + j + 0.5; if (y <= floor) line[j * w + i] = clamp(wide / 2 + 0.5 - far(x, y)); else below[j * w + i] = clamp(wide / 2 + 0.5 - far(x, 2 * floor - y)) * 0.55 * Math.exp(-(y - floor) / (0.9 * (floor - top))); }
  const near = glowBlur(line, w, h, 5), soft = glowBlur(line, w, h, 17), wet = glowBlur(below, w, h, 2.6), wetter = glowBlur(below, w, h, 15), a = new Float32Array(4 * w * h);
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const o = j * w + i, dark = Y + j + 0.5 > floor ? 0.45 : 1, v = 1 - (1 - line[o]) * (1 - clamp(0.85 * near[o] * dark)) * (1 - clamp(0.95 * soft[o] * dark)) * (1 - clamp(wet[o])) * (1 - clamp(1.2 * wetter[o])); a.fill(v < 0.006 ? 0 : v, 4 * o, 4 * o + 4); }
  const c = cutOut('', a, w, h, X, Y); return [c.img, c.x, c.y];
}
/** one stroke of the marks on the road, z metres beside the eye, two metres long, with its middle as far away as the chosen frame. It points to where all lines
 * meet, so that the same picture, smaller, is right for every other stroke (OwnList.roll) */
function stroke(z) {
  const { F, up, depth } = TUNNEL, near = F / (depth - 1), far = F / (depth + 1), y0 = up * far - 6, X = Math.floor(Math.min(z * near, z * far)) - 8, w = Math.ceil(Math.abs(z) * (near - far)) + 18, h = Math.ceil(up * (near - far)) + 14, a = new Float32Array(4 * w * h);
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
    const q = (y0 + j + 0.5) / up; const v = clamp(0.075 * q + 0.5 - Math.abs(X + i + 0.5 - z * q)) * clamp((q - far) * up + 0.5) * clamp((near - q) * up + 0.5); if (v > 0.006) a.fill(v, 4 * (j * w + i), 4 * (j * w + i) + 4);
  }
  const c = cutOut('', a, w, h, X, Math.round(y0)); return [c.img, c.x, c.y];
}
LATER.k = (camera, size, only) => {
  const { x, y, F, up, side } = TUNNEL, s = size.half / 1.54, n = W * H, pictures = {}, places = {}, lamps = [];
  /** the car in the tunnel: end: which end of it is seen; at: where all lines meet */
  const car = (end, at, vx, mark) => {
    const eye = [end * (Math.abs(end > 0 ? size.rear : size.front) + 6.2 * s), up * s, vx * s], back = lookAt(90 * end, 0, 1, [0, 0, 0]);
    const cam = { eye, C: back.C, F, cx: at, cy: y }, w = (v) => 0.45 * clamp(1 - (v - 392) / 80) ** 1.2, { out, data, lamps: on, drawn, below, softly } = onWet(camera, cam, size, mark, 330, w, 0.8 - 0.25 * paintOf(camera.paint).light);
    // the frames' light on its paint: lines over it and beside it
    const cube = room((a, b, c) => { if (b < 0.03) return 0; const t = Math.min(3.2 / b, 3.6 / Math.max(1e-6, Math.abs(c))), d = ((((a * t + 2.5 * TUNNEL.gap + 100 * TUNNEL.gap) % TUNNEL.gap) + TUNNEL.gap) % TUNNEL.gap) - TUNNEL.gap / 2; return Math.exp(-((d / 0.3) ** 2)) * Math.min(1, 9 / t); });
    const materials = Object.fromEntries(Object.entries(camera.materials).map(([id, m]) => [id, { ...m, ambient: [0, 0, 0], diffuse: [0, 0, 0], spec: [0, 0, 0], cube: Array(3).fill(+id === MAT.PAINT ? 1 : m.window ? 0.5 : Math.min(0.8, 0.12 + Math.max(...m.cube))) }])), none = { pos: [0, 5, 0], color: [0, 0, 0], att: 0 };
    const shine = camera.free({ ...cam, materials, cube, lights: [none, none], knee: 0 }, W, H).data, one = new Float32Array(n), a = new Float32Array(4 * n); for (let i = 0; i < n; i++) one[i] = shine[4 * i]; const g = glowBlur(one, W, H, 1.3);
    for (let i = 0; i < n; i++) if (data[4 * i + 3]) a.fill(clamp(0.8 * g[i]) * data[4 * i + 3] * (1 - 0.9 * on[i]), 4 * i, 4 * i + 4);
    return { out, beam: a, drawn, cam };
  };
  const put1 = (name, [img, X, Y]) => { pictures[name] = img; places[name] = [X, Y]; }, cut = (a) => { const c = cutOut('', a, W, H, 0, 0); return [c.img, c.x, c.y]; };
  const one = car(1, x, side, MAT.REAR); pictures.menu = { width: 8, height: 8, channels: 3, data: new Uint8Array(192) };
  put1('mark1', stroke(side - 2.15)); put1('mark2', stroke(side + 2.15)); if (!only) lamps.push(...ahead('menu', one.cam, size, one.drawn.data));
  put1('car', cut(one.out)); put1('beam', cut(one.beam)); put1('frame', frameOf(TUNNEL.depth, 3.4)); put1('small', frameOf(TUNNEL.depth / 0.32, 1.5));
  if (only) return { pictures, places };
  lamps.push(...lit('menu', one.drawn, W, H, true, leftOf(camera, one.cam, size, true)));
  // the settings: the car comes out of the tunnel
  const page = blank(), px = lay(830, 640), two = car(-1, px, 1.1, MAT.HEADLIGHT_GLASS);
  spot(page, px, y, 200, 120, [0.5, 0.6, 0.72], [[0, 0.3], [0.5, 0.12], [1, 0]]);
  for (let k = 9; k >= 0; k--) { const d = 10 + 4.4 * k, [img, X, Y] = frameOf(d, Math.max(1.2, 26 / d), -1.1), v = k ? 0.6 * (14 / d) ** 0.9 : 0.8; for (let j = 0; j < img.height; j++) for (let i = 0; i < img.width; i++) { const u = X + px + i, q = Y + y + j; if (u < 0 || u >= W || q < 0 || q >= H) continue; const a = (img.data[4 * (j * img.width + i) + 3] / 255) * v, o = 3 * (q * W + u); for (let c = 0; c < 3; c++) page[o + c] += (1 - page[o + c]) * a * [0.74, 0.86, 1][c]; } }
  for (let i = 0; i < n; i++) { const a = two.out[4 * i + 3], b = two.beam[4 * i]; for (let c = 0; c < 3; c++) { const v = page[3 * i + c] * (1 - a) + Math.min(1, two.out[4 * i + c]); page[3 * i + c] = v + (1 - v) * b * 0.8 * [0.74, 0.86, 1][c]; } }
  paint(page, (u, v) => [0, 0, 0, Math.max(clamp((lay(560, 420) - u) / lay(90, 70)), clamp((v - 440) / 34))]); pictures.page_11 = image(page);
  lamps.push(...lit('page_11', { ...two.drawn, shade: (u) => clamp((u - lay(500, 370)) / lay(60, 50)) }, W, H, false, leftOf(camera, two.cam, size, false)));
  return { pictures, places, lamps };
};

// ------------------------------------------------------------------ Above: the car from above, its lights on the road

/** numbers that look like chance, the same every time */
function chance(seed) { let a = seed; return () => { a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
/** the car from above with its nose to the right (way 1) or to the left (-1), its middle at x, y: {floor, car, beam, lamps: the lights on the road and on the car} */
function fromAbove(camera, size, way, x, y, long, only) {
  const n = W * H, s = size.half / 1.54, mid = (size.front + size.rear) / 2, cam = whole(camera, lookAt(way > 0 ? 180 : 0, 89.9, 14 * s, [mid, 0, 0]), x, y, long, 400); cam.cy += y - project([mid, 0.6 * s, 0], cam.eye, cam.C, cam.F, cam.cx, cam.cy)[1];
  const see = (mark) => camera.free({ ...cam, materials: camera.grille }, W, H, mark), { data, lamps: eyes } = see(MAT.HEADLIGHT_GLASS), P = (a, b, c) => project([a, b, c], cam.eye, cam.C, cam.F, cam.cx, cam.cy);
  const p = paintOf(camera.paint), much = 0.42 + 0.4 * (1 - p.dark) + 0.35 * p.light;      // black paint stays dark, all others keep their colour
  const car = new Float32Array(4 * n), mask = new Float32Array(n), floor = blank(); for (let i = 0; i < n; i++) mask[i] = data[4 * i + 3];
  const edge = glowBlur(mask, W, H, 1.1), in3 = glowBlur(mask, W, H, 3.2), shadow = glowBlur(mask, W, H, 9);
  for (let i = 0; i < n; i++) if (mask[i]) { const rim = 0.32 * clamp(edge[i] - in3[i]) * mask[i]; const l = Math.max(data[4 * i], data[4 * i + 1], data[4 * i + 2]); for (let c = 0; c < 3; c++) car[4 * i + c] = Math.min(mask[i], (much * data[4 * i + c]) / (0.45 + l) + rim); car[4 * i + 3] = mask[i]; }
  for (let i = 0; i < n; i++) { const u = (i % W) + 0.5, v = Math.floor(i / W) + 0.5, g = 0.052 * Math.exp(-(((u - x) / lay(480, 375)) ** 2 + ((v - y) / 215) ** 2)) * (1 - 0.9 * clamp(1.15 * shadow[Math.max(0, i - 5 * W)])) * clamp((474 - v) / 44); floor[3 * i] = 0.85 * g; floor[3 * i + 1] = 0.95 * g; floor[3 * i + 2] = 1.12 * g; }
  // the sky's two bands of light on its paint
  const materials = Object.fromEntries(Object.entries(camera.materials).map(([id, m]) => [id, { ...m, ambient: [0, 0, 0], diffuse: [0, 0, 0], spec: [0, 0, 0], cube: Array(3).fill(+id === MAT.PAINT ? 1 : m.window ? 0.5 : Math.min(0.8, 0.12 + Math.max(...m.cube))) }])), none = { pos: [0, 5, 0], color: [0, 0, 0], att: 0 };
  const shine = camera.free({ ...cam, materials, knee: 0, lights: [none, none], cube: room((a, b, c) => (b > 0 ? 0.8 * Math.exp(-(((c / b - 0.5) / 0.16) ** 2)) + 0.45 * Math.exp(-(((c / b + 0.62) / 0.1) ** 2)) : 0)) }, W, H).data, beam = new Float32Array(4 * n);
  for (let i = 0; i < n; i++) if (mask[i]) beam.fill(clamp(0.8 * shine[4 * i]) * mask[i], 4 * i, 4 * i + 4);
  const place = (name, a) => { const c = cutOut('', a, W, H, 0, 0); return { name, x: c.x, y: c.y, img: c.img }; }, white = (f, tint = [1, 1, 1]) => { const a = new Float32Array(4 * n); for (let v = 0, i = 0; v < H; v++) for (let u = 0; u < W; u++, i++) { const l = clamp(f(u + 0.5, v + 0.5, i)); if (l > 0.006) { for (let c = 0; c < 3; c++) a[4 * i + c] = l * tint[c]; a[4 * i + 3] = l; } } return a; };
  const front = [-1, 1].map((k) => P(size.front + 0.3 * s, 0.6 * s, k * 0.7 * size.half * 0.63)), rear = [-1, 1].map((k) => P(size.rear - 0.12 * s, 0.8 * s, k * 0.62 * size.half * 0.8)), fade = (v) => clamp((474 - v) / 44);
  const cone = (spread, far, much, wide) => white((u, v, i) => { let l = 0; for (const [ex, ey] of front) { const dx = way * (u - ex) + 6, dy = v - ey, r = Math.hypot(dx, dy) + 1e-3; if (dx <= 0) continue; const ang = (Math.atan2(dy, dx) * 180) / Math.PI, soft = clamp(r / 26); l += much * Math.exp(-(Math.abs(ang / spread) ** 2.6)) * soft / (1 + (r / far) ** 2.2) + wide * Math.exp(-((ang / 40) ** 2)) * soft / (1 + (r / 130) ** 2); } return l * fade(v) * (1 - 0.9 * mask[i]); }, [1, 0.985, 0.95]);
  const lampOn = (map, sigma, more) => { const a = Float32Array.from(map), b = glowBlur(a, W, H, 4), c = glowBlur(a, W, H, sigma); return (u, v, i) => 1 - (1 - a[i]) * (1 - clamp(1.2 * b[i])) * (1 - clamp(more * c[i])); };
  const tails = see(MAT.REAR).lamps, end = P(size.rear, 0.5 * s, 0)[0], red = Float32Array.from(tails, (v, i) => (way * ((i % W) - end) < 0.12 * long ? v : 0));
  const behind2 = (far, much, tint = [1, 0.07, 0.05]) => white((u, v, i) => { let l = 0; for (const [ex, ey] of rear) { const dx = way * (ex - u) + 4, dy = v - ey; if (dx <= 0) continue; l += Math.exp(-(Math.abs((Math.atan2(dy, dx) * 180) / Math.PI / 62) ** 3)) * clamp(dx / 14) / (1 + (Math.hypot(dx, dy) / far) ** 2); } return much * l * fade(v) * (1 - 0.9 * mask[i]); }, tint);
  if (only) return { floor, car, beam, lamps: [place('low', cone(14, 300, 0.36, 0.06)), place('tail', behind2(34, 0.5))], top: [place('tail', white(lampOn(eyes, 14, 2.2)))] };
  const spots = (k) => { const z = k * size.half, at = [[...P(size.front + 0.45 * s, 0.5 * s, z * 0.66), 27], [...P(size.rear - 0.3 * s, 0.7 * s, z * 0.68), 27]]; return white((u, v, i) => { let l = 0; for (const [a, b, , r] of at.map((q) => [q[0], q[1] + Math.sign(q[1] - y) * 6, 0, q.at(-1)])) l += 0.95 / (1 + (Math.hypot(u - a, v - b) / r) ** 2.4); return l > 0.02 ? l * fade(v) * (1 - 0.8 * mask[i]) : 0; }, [1, 0.55, 0.03]); };
  const mirror = (k) => { const [a, b] = P(-1.02 * s, 1.1 * s, k * size.half * 0.97); return white((u, v, i) => (Math.hypot(u - a, v - b) > 40 ? 0 : 0.9 / (1 + (Math.hypot(u - a, v - b) / 7) ** 2.6)) * (mask[i] ? 1 : 0.6), [1, 0.55, 0.03]); };
  return { floor, car, beam,
    lamps: [place('tail', (() => { const a = cone(24, 90, 0.16, 0.1), b = behind2(34, 0.5); for (let i = 0; i < 4 * n; i++) a[i] = Math.max(a[i], b[i]); return a; })()), place('low', cone(14, 300, 0.36, 0.06)), place('high', cone(9.5, 460, 0.5, 0.07)), place('brake', behind2(64, 0.95)), place('reverse', behind2(90, 0.62, [0.94, 0.97, 1])), place('left', spots(1)), place('right', spots(-1))],
    top: [place('tail', white(lampOn(eyes, 14, 2.2))), place('tail2', white(lampOn(red, 9, 0.9), [1, 0.08, 0.06])), place('brake', white(lampOn(red, 12, 2.6), [1, 0.16, 0.1])), place('left', mirror(1)), place('right', mirror(-1))] };
}
LATER.l = (camera, size, only) => {
  const pictures = {}, places = {}, lamps = [], add = (name, a) => { const c = cutOut('', a, W, H, 0, 0); pictures[name] = c.img; places[name] = [c.x, c.y]; };
  const one = fromAbove(camera, size, 1, lay(300, 226), 230, lay(520, 416), only); pictures.menu = image(one.floor); add('car', one.car); add('beam', one.beam);
  // the road's grain: dark specks over the light on it, so nothing of it is seen in the dark
  const next = chance(7), GX = 512, GY = 240, grain = { width: GX, height: GY, channels: 4, data: new Uint8Array(4 * GX * GY) }; for (let i = 0; i < GX * GY; i++) { const v = next(); grain.data[4 * i + 3] = [0, 0, 28, 28, 64, 64, 104, 150][Math.floor(v * 8)]; } pictures.grain = grain;
  for (const l of one.lamps) lamps.push({ ...l, name: 'menu_' + l.name }); for (const l of one.top) lamps.push({ ...l, name: 'car_' + l.name });
  if (only) return { pictures, places, lamps };
  const two = fromAbove(camera, size, -1, lay(800, 616), 230, lay(430, 340)), page = two.floor; for (let i = 0; i < W * H; i++) { const a = two.car[4 * i + 3], b = two.beam[4 * i]; for (let c = 0; c < 3; c++) { const v = page[3 * i + c] * (1 - a) + two.car[4 * i + c]; page[3 * i + c] = v + (1 - v) * b * [0.5, 0.58, 0.68][c]; } }
  pictures.page_11 = image(page); const join = (a, b, name) => { const A = [a, b].filter(Boolean); if (A.length < 2) return { ...A[0], name }; const o = new Float32Array(4 * W * H); for (const { x, y, img } of A) for (let v = 0; v < img.height; v++) for (let u = 0; u < img.width; u++) { const p = 4 * (v * img.width + u), q = 4 * ((v + y) * W + u + x), k = img.data[p + 3] / 255, l = 1 - k; for (let c = 0; c < 3; c++) o[q + c] = o[q + c] * l + (img.data[p + c] / 255) * k; o[q + 3] = o[q + 3] * l + k; } const c = cutOut('', o, W, H, 0, 0); return { name, x: c.x, y: c.y, img: c.img }; };
  for (const w of ['tail', 'low', 'high', 'brake', 'reverse', 'left', 'right']) { const f = (l, k) => l.find((q) => q.name === k); lamps.push(join(f(two.lamps, w), f(two.top, w), 'page_11_' + w)); }
  lamps.push({ ...two.top.find((q) => q.name === 'tail2'), name: 'page_11_tail2' });
  return { pictures, places, lamps };
};

// ------------------------------------------------------------------ Horizon's rear lamps, lit: layers over the picture

export const STEPS = 6;                       // the indicator fills from the inside out, OwnLights.STEPS in the MMI's part
const Z = 2;                                  // drawn at twice the size

/** [{name, x, y, img}]: tail lights, brake lights, the steps of the left and of the right indicator */
function rearLamps(camera, cam) {
  const x0 = W / 2 - REAR.width / 2 - 8, y0 = REAR.y - REAR.height - 8, w = Z * (REAR.width + 16), h = Z * (REAR.height + 16), n = w * h;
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
  const out = [cut('out', layer((i) => 0.62 * Math.max(red[i], above[i]), [0, 0, 0], [0, 0, 0], 1, [], [0, 0, 0], 0, join([lamps, ...middle.map((p) => grown(p, 24, w, h))]), 2)),
    cut('tail', layer((i) => 0.95 * dark(i), [0.75, 0.03, 0.03], [1, 0.15, 0.12], 1, [[3, 0.5], [26, 1.2]], [1, 0.1, 0.07], 0.62, lamps, 60)),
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
function lit(name, { data, lamps, line: guide, edge, reverse, strip, ribbed, hook, alone, shade, far = 1.6 }, w, h, rear, left) {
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
  // the lens is bright red in Audi's picture: with the lamps out (light switch at 0) it is dark, or it would look lit
  if (rear) layer(sides.flat(), 'out', () => () => 0.62, [0, 0, 0], null, { shade });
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
    // the smaller the lamp in the picture, the more light around it: else its high beam looks like the low one
    const small = clamp((75 - r) / 40), s1 = Math.max(10, 0.5 * r), s2 = s1 + (Math.max(s1, 24) - s1) * small;
    layer(all, 'high', glass(0.2, 0.45, 0.3), white, cold, { shade }, [far * Math.max(2 + 2 * small, 0.055 * r), s2, 0.55 * far * (1 + small), 1.3 * far * (s2 / s1) ** 1.5, 0.8 + 0.1 * small]);
  }
  if (rear) layer(sides.flat(), 'brake', (p, full) => (i) => clamp((level(i) / full - 0.3) / 0.25), [1, 0.3, 0.2], [1, 0.08, 0.05], { shade }, [4, 17, 1.2, 2.6, 0.92]);
  if (rear) out.push(...reversing(name, { data, reverse, shade }, w, h));
  return out;
}
/** the reversing lights, white, with a little light around them; nothing if they are not seen. drawn: as for lit() */
function reversing(name, { data, reverse, shade }, w, h) {
  const box = [w, h, -1, -1]; let n = 0; if (reverse) for (let i = 0; i < w * h; i++) if (reverse[i] > 0.02) { const x = i % w, y = Math.floor(i / w); n += reverse[i]; box[0] = Math.min(box[0], x); box[1] = Math.min(box[1], y); box[2] = Math.max(box[2], x); box[3] = Math.max(box[3], y); }
  if (n < 6) return [];
  // its size without how far apart the two are: their surface
  const r = Math.sqrt(n / 2), s0 = Math.max(1.2, 0.1 * r), s1 = Math.max(4, 0.55 * r), room = Math.ceil(3 * s1), X = box[0] - room, Y = box[1] - room, bw = box[2] + 1 + room - X, bh = box[3] + 1 + room - Y, on = new Float32Array(bw * bh), a = new Float32Array(4 * bw * bh);
  for (let y = box[1]; y <= box[3]; y++) for (let x = box[0]; x <= box[2]; x++) on[(y - Y) * bw + x - X] = clamp(reverse[y * w + x]);
  const near = glowBlur(on, bw, bh, s0), far = glowBlur(on, bw, bh, s1);
  for (let i = 0; i < bw * bh; i++) {
    const x = (i % bw) + X, y = Math.floor(i / bw) + Y; if (x < 0 || x >= w || y < 0 || y >= h || (on[i] === 0 && near[i] + far[i] <= 0.002)) continue;
    const o = 4 * (y * w + x), grey = Math.max(data[o], data[o + 1], data[o + 2]), v = on[i] * (0.86 + 0.14 * clamp(2 * grey)), g = clamp(0.6 * near[i] + 1.1 * far[i], 0, 0.75) * (1 - on[i]), k = shade ? shade(x) : 1;
    a[4 * i] = k * (v + 0.86 * g); a[4 * i + 1] = k * (v + 0.93 * g); a[4 * i + 2] = k * (v + g); a[4 * i + 3] = k * (on[i] + 0.7 * g);
  }
  const c = cutOut('', a, bw, bh, X, Y); return c.img.width > 1 ? [{ ...c, name: name + '_reverse' }] : [];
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
/**
 * Seen from behind, the beams are what they light: the road before the car (the high beam reaches further), and for the high beam the air over it, too.
 * data: what camera.free() returned for the car, which stands before it
 */
function ahead(name, cam, size, data) {
  const { eye, C } = cam, s = size.half / 1.54, up = C[4] >= 0 ? 1 : -1;
  return [['low', 0.5, 15, 2.2, 0], ['high', 0.9, 60, 2.9, 0.62]].map(([which, much, reach, wide, haze]) => {
    const a = new Float32Array(4 * W * H), [hx, hy] = project([size.front - 45 * s, 0.7 * s, 0], eye, C, cam.F, cam.cx, cam.cy), wideAs = cam.F / 780;
    for (let i = 0; i < W * H; i++) {
      const free = 1 - data[4 * i + 3]; if (free <= 0) continue; const u = (i % W) + 0.5, v = Math.floor(i / W) + 0.5, x = (u - cam.cx) / cam.F, y = (cam.cy - v) / cam.F, d = [0, 1, 2].map((k) => C[3 * k] * x + C[3 * k + 1] * y - C[3 * k + 2]); let l = 0;
      if (up * d[1] < -0.004) { const t = -eye[1] / d[1], far = (size.front - eye[0] - t * d[0]) / s, z = Math.abs(eye[2] + t * d[2]) / s; if (far > -3) l = much * Math.exp(-((z / (wide + 0.035 * Math.max(0, far))) ** 3)) * smooth(clamp((far + 3) / 8)) / (1 + (Math.max(0, far) / reach) ** 2) * clamp((-d[1] * up - 0.004) / 0.012); }
      if (haze) l = 1 - (1 - l) * (1 - haze * (0.6 * Math.exp(-(((u - hx) / (62 * wideAs)) ** 2 + ((v - hy) / (34 * wideAs)) ** 2)) + 0.4 * Math.exp(-(((u - hx) / (170 * wideAs)) ** 2 + ((v - hy) / (80 * wideAs)) ** 2))));
      l *= free; if (l > 0.006) { a[4 * i] = 0.93 * l; a[4 * i + 1] = 0.97 * l; a[4 * i + 2] = l; a[4 * i + 3] = l; }
    }
    return { ...cutOut('', a, W, H, 0, 0), name: `${name}_${which}` };
  });
}
/** seen from the front the car's left is on the right, past its middle; from behind it is the other way round */
const leftOf = (camera, cam, size, rear) => { const x = project([rear ? size.rear : size.front, size.top * 0.3, 0], cam.eye, cam.C, cam.F, cam.cx, cam.cy)[0]; return (at) => (rear ? at < x : at > x); };

/** a lamp drawn Q times as large, back in the MMI's pixels and only as large as there is something */
function shrunk({ name, x, y, fill, img: { width, height, data: d } }, Q, dx, dy) {
  const x0 = Math.floor(x / Q), y0 = Math.floor(y / Q), W0 = Math.ceil((x + width) / Q) - x0, H0 = Math.ceil((y + height) / Q) - y0, a = new Float32Array(4 * W0 * H0);
  for (let j = 0; j < height; j++) for (let i = 0; i < width; i++) { const p = 4 * (j * width + i); if (d[p + 3] === 0) continue; const o = 4 * ((Math.floor((y + j) / Q) - y0) * W0 + Math.floor((x + i) / Q) - x0), v = d[p + 3] / 255 / (Q * Q); for (let k = 0; k < 3; k++) a[o + k] += (d[p + k] / 255) * v; a[o + 3] += v; }
  return { ...cutOut(name, a, W0, H0, x0 + dx, y0 + dy), name, ...(fill && { fill }) };
}

/** a lamp's picture without what is hidden by the pictures over it: [{img, x, y, turn, scale}], x and y on the screen */
function covered(lamp, over = []) {
  const { x, y, img } = lamp; let data = null;
  for (const { img: p, x: px, y: py, turn = 0, scale: [sx, sy] = [1, 1] } of over) {
    const c = Math.cos((turn * Math.PI) / 180), s = Math.sin((turn * Math.PI) / 180), n = p.channels || 4; if (n !== 4 && n !== 2) continue;
    for (let j = 0; j < img.height; j++) for (let i = 0; i < img.width; i++) {
      const o = 4 * (j * img.width + i); if (!img.data[o + 3]) continue;
      const u = x + i + 0.5 - px, v = y + j + 0.5 - py, a = Math.floor((u * c + v * s) / sx), b = Math.floor((v * c - u * s) / sy); if (a < 0 || b < 0 || a >= p.width || b >= p.height) continue;
      const hides = p.data[n * (b * p.width + a) + n - 1]; if (!hides) continue;
      data ||= new Uint8Array(img.data); data[o + 3] = Math.round((data[o + 3] * (255 - hides)) / 255);
    }
  }
  return data ? { ...lamp, img: { ...img, data } } : lamp;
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
    layer('menu_reverse', [], (x, z) => [0.9, 0.95, 1, 0.42 * bell(Math.max(0, Math.abs(z) - edge * 0.7) / 0.5) * (x > size.rear - 0.3 ? bell((x - size.rear - 0.15) / 1) : 0)]),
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
      for (const l of lit(`p${k}${rear ? 'r' : ''}`, { ...drawn, far: 2.2 }, w, h, rear, leftOf(camera, cam, size, rear))) { any = true; lamps.push(covered(shrunk(l, Q, x0, y0), view.over)); }
    }
    if (any) for (const n of names) places['page_' + n] = [`Audi_p${k}`];
  });
  return { lamps, places };
}

// ------------------------------------------------------------------ all of them, and the file for the card

/** the pictures of these designs (letters): {pictures: {name: image}, places: {a lamp's name: [x, y in its picture, and 1 or -1 if it fills to the right or to the left]}}. camera: from pictureCamera; floor: Audi's background, a decoded picture; only: just the main menus */
export function menuPictures(camera, floor, designs = 'abcdefghijkl', only = false) {
  W = camera.wide || 1024; floor ||= ownFloor();
  const size = sizeOf(camera.meshes), pictures = {}, places = {};
  camera = litFor(camera);
  const take = (l, all, lamps = [], at = {}) => {
    for (const [n, p] of Object.entries(at)) places[`${l}_${n}`] = p;
    for (const [n, p] of Object.entries(all)) if (p) pictures[`${l}_${n}`] = p;
    for (const { name, x, y, fill, img } of lamps) { pictures[`${l}_${name}`] = img; places[`${l}_${name}`] = fill ? [x, y, fill] : [x, y]; }
  };
  if (designs !== PAGES && designs.includes('b') && !only) take('Audi', {}, overAudi(camera, size));          // with the first design
  if (designs === PAGES) { const { lamps, places: at } = overPages(camera, size); take('Audi', {}, lamps); Object.assign(places, at); }
  if (designs === PAGES) return { pictures, places };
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
  const parts = [await menuPart(camera, null, PAGES)], picture = floor && decodePng(floor);
  for (const l of LETTERS) parts.push(await menuPart(camera, picture, l));
  return menusPack(parts, design, fixed, screen);
}
export const LETTERS = 'bacdefghijkl';
/** the lamps over the 3D car in Audi's drive select and car menu, a part of its own for every car */
export const PAGES = 'pages';
/** one design (or PAGES): {files: {name: PNG}, places} */
export async function menuPart(camera, floor, letter) {
  const { pictures, places } = menuPictures(camera, floor, letter), files = {};
  for (const [name, img] of Object.entries(pictures)) files[name + '.png'] = await encodePng(img, ownHeader(img), Infinity, NATIVE);
  return { files, places };
}
/** the parts as the file for the card. screen: how wide the MMI's is */
export function menusPack(parts, design, fixed, screen = 1024) {
  const files = Object.assign({ ...fixed }, ...parts.map((p) => p.files)), places = Object.assign({}, ...parts.map((p) => p.places));
  files['lamps.txt'] = text(Object.entries(places).map(([n, at]) => `${n}=${at.join(' ')}\n`).join('') + (screen === 1024 ? '' : `screen=${screen}\n`));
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
