#!/usr/bin/env node
// app/Shared/rims/*.jpg: a small picture of every rim for the apps to choose from, drawn with the page's own code as in the menu design Wheel. A car's own rims have its
// name (AU492.jpg), all others that of the setting. Needs the cars' original files in files/ and sips (macOS). Usage: tools/make_rim_pictures.mjs
import { existsSync, mkdirSync, readFileSync, writeFileSync, rmSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { deflateSync, crc32 } from 'node:zlib';
import { baseCar, DEFAULTS, optionsFor, pictureCamera } from '../web/js/build.js';
import { menuPictures } from '../web/js/menus.js';
import { MODELS } from '../web/js/models.js';
import { RIMS } from '../web/js/rims.js';
import { OWN } from '../web/js/wheels.js';
const root = fileURLToPath(new URL('..', import.meta.url)), to = root + 'app/Shared/rims/', SIZE = 240, json = (n) => JSON.parse(readFileSync(root + `web/data/${n}.json`));
const parts = { ...json('wheels'), sline: null, rs4: null, sport: {} }, only = process.argv[2]; mkdirSync(to, { recursive: true });
const jobs = [...Object.keys(OWN).map((k) => [k, 'AU492', k]), ...Object.keys(MODELS).map((id) => [id, id, 'a4']), ...Object.entries(RIMS).map(([k, r]) => [k, r.car, 'a4']), ['a5', 'AU493', 'a4']].filter(([n]) => !only || only.split(',').includes(n));
const chunk = (type, data) => { const b = Buffer.concat([Buffer.from(type), data]), n = Buffer.alloc(4), c = Buffer.alloc(4); n.writeUInt32BE(data.length); c.writeUInt32BE(crc32(b)); return Buffer.concat([n, b, c]); };
for (const [name, id, wheels] of jobs) {
  const file = root + `files/CARMENU_${id}.orig.kzb`; if (!existsSync(file)) { console.log(`${name}: no ${file}`); continue; }
  const m = MODELS[id], o = optionsFor(m, { ...DEFAULTS, wheels, calipers: 'none', lowerCm: 0, ...(m.rims?.start ? { rimSize: m.rims.start } : {}) }), p = menuPictures(pictureCamera(baseCar(new Uint8Array(readFileSync(file)), m, o, null, parts), m, o), null, 'd').pictures.d_menu, { width: w, height: h, channels: c, data } = p;
  const [cx, cy, r] = [w === 1024 ? 696 : 576, 240, 222], rows = [];
  for (let y = 0; y < SIZE; y++) { const row = Buffer.alloc(1 + 3 * SIZE); for (let x = 0; x < SIZE; x++) { const k = (2 * r) / SIZE, s = [0, 0, 0]; let n = 0; for (let v = 0; v < k; v++) for (let u = 0; u < k; u++) { const X = Math.floor(cx - r + x * k + u), Y = Math.floor(cy - r + y * k + v); if (X < 0 || Y < 0 || X >= w || Y >= h) { n++; continue; } for (let q = 0; q < 3; q++) s[q] += data[c * (Y * w + X) + q]; n++; } for (let q = 0; q < 3; q++) row[1 + 3 * x + q] = s[q] / n; } rows.push(row); }
  const head = Buffer.alloc(13); head.writeUInt32BE(SIZE, 0); head.writeUInt32BE(SIZE, 4); head[8] = 8; head[9] = 2;
  writeFileSync(to + name + '.png', Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', deflateSync(Buffer.concat(rows))), chunk('IEND', Buffer.alloc(0))]));
  execFileSync('sips', ['-s', 'format', 'jpeg', '-s', 'formatOptions', '82', to + name + '.png', '--out', to + name + '.jpg'], { stdio: 'ignore' }); rmSync(to + name + '.png'); console.log(name, w, h);
}
