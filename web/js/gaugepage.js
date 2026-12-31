// The Performance pages of the own menus as a picture for the page, with made-up values. Places and sizes as in the MMI's part (OwnGaugePage.java), which draws the real ones.
import { placedFor, lettering } from './menus.js';

export const GAUGE_PAGES = ['Boost', 'At a glance', 'G-forces', 'Range and fuel', 'The last 30 seconds'], WITH_CAR = 2;        // the page with the car from above, which the design Above has
const WHITE = '#e9ebee', GREY = '#8b9098', DIM = '#6d727a', RED = '#f50537', SWEEP = 130, rad = (a) => (a * Math.PI) / 180;

/** the curve: seconds and boost in bar */
const RUN = [[0, -0.55], [2.5, -0.5], [4.6, 0.62], [7.4, 0.6], [8.1, -0.75], [12, -0.6], [14.4, 1.3], [18.6, 1.41], [19.1, 0.3], [21.2, 1.16], [30, 1.24]];
let pictures = null;
/** the small pictures (menus/gauges.py) from the package that goes to the MMI */
export async function gaugePictures(files) {
  const names = ['dial', 'arc', 'gap', 'most', 'forces', 'ball', 'lamp', 'off'];
  const all = await Promise.all(names.map((n) => createImageBitmap(new Blob([files[`gauge_${n}.png`]], { type: 'image/png' }))));
  pictures = Object.fromEntries(names.map((n, i) => [n, all[i]]));
}
const tints = new Map();
function tinted(name, color = RED) {
  const key = name + color; if (tints.has(key)) return tints.get(key);
  const img = pictures[name], c = new OffscreenCanvas(img.width, img.height), g = c.getContext('2d'); g.drawImage(img, 0, 0);
  g.globalCompositeOperation = 'multiply'; g.fillStyle = color; g.fillRect(0, 0, img.width, img.height); g.globalCompositeOperation = 'destination-in'; g.drawImage(img, 0, 0); tints.set(key, c); return c;
}

/** which: place in GAUGE_PAGES; letter: the design's; shift: the shift lights' engine speed, 0: none; shine: soft light; car: { img, x, y } from the design Above, already a canvas */
export function drawGauges(g, which, wide, letter, shine, car = null, shift = 0) {
  const f = placedFor(wide), left = f(40, 28), right = wide - left, column = f(230, 170), mid = wide / 2;
  g.fillStyle = '#000'; g.fillRect(0, 0, wide, 480);
  const word = (s, x, y, size, side, color) => {
    g.font = `${size}px 'Own menus', Archivo, sans-serif`; g.fillStyle = color; g.textAlign = 'left'; s = lettering(s, letter, size < 34);
    const w = g.measureText(s).width; g.fillText(s, side < 0 ? x : side === 0 ? x - w / 2 : x - w, y); return w;
  };
  const number = (s, x, y, size, side, unit = '') => {
    const small = Math.max(17, Math.floor((size * 2) / 5)); let to = x;
    if (unit && side > 0) to -= word(unit, x, y, small, 1, GREY) + 7;
    const w = word(s, to, y, size, side, WHITE); if (unit && side < 0) word(unit, x + w + 7, y, small, -1, GREY);
  };
  const value = (name, now, unit, part, most, x, y, side) => {
    word(name, x, y, 18, side, GREY); number(now, x, y + 46, 46, side, unit); const run = side < 0 ? Math.min(column, wide - x - 26) : column, x0 = side < 0 ? x : x - run;
    if (part !== null) { g.fillStyle = '#2a2d33'; g.fillRect(x0, y + 60, run, 4); g.fillStyle = RED; g.fillRect(x0, y + 60, run * part, 4); }
    if (most) word(`max ${most} ${unit}`, x, y + 84, 17, side, GREY);
  };
  const gear = (x, y, side) => { word('Gear', x, y, 18, side, GREY); number('4', x, y + 88, 96, side); };
  const ring = (cx, cy, radius, part, most, now, places, full, name, unit, both = false) => {          // both: 0 at the top, -1 bar at the left end; the lit part begins there
    const large = radius > 120, k = radius / 172, h = 220 * k, put = (img, x = -h, y = -h, s = k) => g.drawImage(img, x, y, img.width * s, img.height * s), a = -SWEEP + 2 * SWEEP * part;
    shine(g, cx, cy, radius * 1.3, radius * 1.3, [245, 5, 55], 0.28); g.save(); g.translate(cx, cy); put(pictures.dial);
    for (const [x, turn] of [[-h, Math.min(0, a)], [0, a]]) { if (x === 0 ? a <= 0 : both) continue; g.save(); g.beginPath(); g.rect(x, -h, h, 2 * h); g.clip(); g.rotate(rad(turn)); put(tinted('arc')); g.restore(); }
    put(tinted('gap', '#000')); const q = large ? 1 : 0.7; g.rotate(rad(-SWEEP + 2 * SWEEP * most)); put(pictures.most, -12 * q, -radius - 12 * q, q); g.restore();
    number(now, cx, cy + (large ? 24 : 17), large ? 88 : 40, 0); word(unit, cx, cy + (large ? 54 : 36), large ? 21 : 17, 0, GREY); word(name, cx, cy + radius * (large ? 0.8 : 0.84), large ? 21 : 17, 0, WHITE);
    for (let i = 0; i < 5; i++) { const b = rad(-SWEEP + (i * SWEEP) / 2 - 90), d = radius - (large ? 44 : i === 2 ? 27 : i % 4 === 0 ? 29 : 33); word(both ? ['-1.0', '-0.5', '0', (full / 2).toFixed(1), full.toFixed(1)][i] : ((full * i) / 4).toFixed(places), cx + d * Math.cos(b), cy + d * Math.sin(b) + (large ? 5 : i % 4 === 0 ? 3 : 4), large ? 15 : 13, 0, GREY); }
  };
  const forces = (cx, cy, r, x, y, withCar) => {
    const k = r / 185, ball = (img, px, py, q) => g.drawImage(img, px - 12 * q, py - 12 * q, 24 * q, 24 * q); shine(g, cx, cy, r * 1.25, r * 1.25, [245, 5, 55], 0.28);
    g.drawImage(pictures.forces, cx - 188 * k, cy - 188 * k, pictures.forces.width * k, pictures.forces.height * k);
    if (withCar && car) { const z = 250 / f(520, 416); g.save(); g.translate(cx, cy); g.rotate(-Math.PI / 2); g.scale(z, z); g.drawImage(car.img, car.x - f(300, 226), car.y - 230); g.restore(); }
    for (let i = 0; i < 7; i++) { const b = 0.55 + (0.45 * i) / 7; g.globalAlpha = 0.12 + (0.5 * i) / 7; ball(tinted('ball'), cx + x * r * b, cy + y * r * b * b, (0.2 + (0.5 * i) / 7) * Math.max(0.6, k)); } g.globalAlpha = 1;
    shine(g, cx + x * r, cy + y * r, 45, 45, [245, 5, 55], 1); ball(pictures.ball, cx + x * r, cy + y * r, Math.max(0.65, k)); if (withCar) word('1 g', cx + 8, cy - r + 20, 15, -1, DIM);
    const s = (v) => Math.max(0, v).toFixed(2); number(s(-y), cx, cy - r - 9, 18, 0); number(s(y), cx, cy + r + 21, 18, 0); number(s(-x), cx - r - 10, cy + 6, 18, 1); number(s(x), cx + r + 10, cy + 6, 18, -1);
  };
  const power = (x, y) => value('Power', '236', 'hp', 236 / 400, '281', x, y, -1), torque = (x, y) => value('Torque', '385', 'Nm', 385 / 500, '412', x, y, -1);

  const low = (y) => y + (shift ? 11 : 0), less = (v) => v * (shift ? 0.955 : 1);   // room for the shift lights
  if (which === 0) { ring(mid, low(205), less(172), 0.5 + 1.24 / 4, 0.5 + 1.41 / 4, '1.24', 1, 2, 'Boost', 'bar', true); power(left, 52); torque(left, 212); value('Engine speed', '4310', 'rpm', 4310 / 6000, '5520', right, 52, 1); gear(right, 212, 1); }
  else if (which === 1) { const x = f(300, 236), y = wide - x; ring(x, low(112), less(92), 0.5 + 1.24 / 4, 0.5 + 1.41 / 4, '1.24', 1, 2, 'Boost', 'bar', true); ring(y, low(112), less(92), 0.59, 0.703, '236', 0, 400, 'Power', 'hp'); ring(x, 318, 92, 0.77, 0.824, '385', 0, 500, 'Torque', 'Nm'); forces(y, 318, 78, 0.24, 0.38, false); }
  else if (which === WITH_CAR) { forces(mid, low(212), less(168), 0.24, 0.38, true); value('G-force', '0.45', 'g', null, '0.71', right, 52, 1); gear(right, 212, 1); value('Boost', '1.24', 'bar', 0.62, '1.41', left, 52, -1); power(left, 212); }
  else if (which === 3) { ring(mid, low(205), less(172), 0.675, 0.73, '540', 0, 800, 'Range', 'km'); value('Consumption', '6.8', 'l/100', 0.34, '', left, 52, -1); value('Average', '5.9', 'l/100', 0.295, '', left, 212, -1); value('Gearbox oil', '78', '°C', 0.6, '', right, 52, 1); gear(right, 212, 1); }
  else {
    const x = f(810, 604), w = f(690, 505), h = 262, y = 132, at = (s) => { const i = RUN.findIndex(([t]) => t >= s) || 1, [t0, a] = RUN[i - 1], [t1, b] = RUN[i], k = (s - t0) / (t1 - t0); return (a + (b - a) * k * k * (3 - 2 * k) + 1) / 4; };
    g.font = `62px 'Own menus', Archivo, sans-serif`; const wide62 = g.measureText(lettering('-0.00', letter, false)).width; g.font = `24px 'Own menus', Archivo, sans-serif`; const two = left + Math.max(f(270, 218), wide62 + g.measureText(lettering('bar', letter, true)).width + 31);
    word('Boost', left, 42, 18, -1, RED); word('Torque', two, 42, 18, -1, '#c3c8ce'); number('1.24', left, 98, 62, -1, 'bar'); number('385', two, 98, 62, -1, 'Nm');
    for (let i = 0; i < 5; i++) { g.fillStyle = i === 3 ? '#50555d' : '#1c1f24'; g.fillRect(left, y + (h * i) / 4, w, 1); word(i === 3 ? '0' : (3 - i).toFixed(1), left + w + 9, y + (h * i) / 4 + 5, 15, -1, DIM); }
    const line = (much, off) => { g.beginPath(); for (let i = 0; i <= 120; i++) g.lineTo(left + (w * i) / 120, y + h * (1 - (off + much * at((30 * i) / 120)))); };
    line(1, 0); g.lineTo(left + w, y + h); g.lineTo(left, y + h); const fade = g.createLinearGradient(0, y, 0, y + h); fade.addColorStop(0, 'rgba(245,5,55,.5)'); fade.addColorStop(1, 'rgba(245,5,55,0)'); g.fillStyle = fade; g.fill();
    g.lineJoin = 'round'; line(1.12, 0.08); g.strokeStyle = 'rgba(170,176,184,.7)'; g.lineWidth = 1.5; g.stroke(); line(1, 0); g.strokeStyle = RED; g.lineWidth = 3; g.stroke(); const end = y + h * (1 - at(30)); g.drawImage(pictures.ball, left + w - 7.2, end - 7.2, 14.4, 14.4);
    word('30 s ago', left, y + h + 21, 15, -1, DIM); word('now', left + w, y + h + 21, 15, 1, DIM); power(x, 42); value('Engine speed', '4310', 'rpm', 4310 / 6000, '5520', x, 172, -1); gear(x, 302, -1);
  }
  if (shift) { const n = 12, part = 4310 / shift, lit = part >= 1 ? n : Math.max(0, Math.ceil(((part - 0.6) / 0.4) * n)); for (let i = 0; i < n; i++) { const x = mid - 224 + i * 38; g.drawImage(tinted('off', '#1c1f24'), x, 9); if (i < lit) g.drawImage(tinted('lamp', part >= 1 ? '#4aa3ff' : i < 6 ? '#35d06a' : i < 10 ? '#ffb020' : '#ff2038'), x - 14, -5); } }
  for (let i = 0; i < GAUGE_PAGES.length; i++) { g.globalAlpha = i === which ? 0.92 : 0.22; g.drawImage(pictures.ball, mid + (i - (GAUGE_PAGES.length - 1) / 2) * 20 - 4, 427, 8, 8); } g.globalAlpha = 1;
}
