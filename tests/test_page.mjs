// Click test of the page in Chrome: choosing, building, another car, a picture to share, lost graphics memory; and the page as the
// car gives it to the phone (wifi_card/server.py), from the PIN to the order for the installer.
// And is the preview what the MMI will show? See exact_view.js.
//   npm install --no-save puppeteer-core && node tests/test_page.mjs [page | exact | car]
// Needs Chrome (another place: CHROME=/path), python3 and Audi's files in files/ (make_files.sh). Not part of tests/all.sh.
import { spawn, execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { MODELS } from '../web/js/models.js';
import { cpSync, existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { extname, join, normalize } from 'node:path';
import puppeteer from 'puppeteer-core';

const ROOT = new URL('..', import.meta.url).pathname, ONLY = process.argv[2];
const CHROME = process.env.CHROME || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const T = mkdtempSync(join(tmpdir(), 'a4page'));
let pass = 0, fail = 0;
const check = (what, ok, info = '') => { if (ok) pass++; else { fail++; console.log('FAIL:', what, info); } };
const wait = (ms) => new Promise((ok) => setTimeout(ok, ms));
const sha = (b) => createHash('sha256').update(b).digest('hex');

const browser = await puppeteer.launch({ executablePath: CHROME, headless: 'new', protocolTimeout: 600000,
  args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--host-resolver-rules=MAP mmi.test 127.0.0.1'] });

/** a tab with some helpers; errors in the page are failures. from: the browser, or a context with settings of its own */
async function tab(view, from = browser) {
  const p = await from.newPage();
  p.setDefaultTimeout(180000);
  await p.setViewport(view);
  await p.evaluateOnNewDocument(() => { window.lost = 0; addEventListener('webglcontextlost', () => { window.lost++; }, true); });          // how often the graphics memory was taken away
  p.on('pageerror', (e) => check('no error in the page', false, e.message));
  p.on('dialog', (d) => d.accept());
  await p.evaluateOnNewDocument(() => {                    // counts what the worker is asked to prepare
    const post = Worker.prototype.postMessage;
    window.orders = 0;
    Worker.prototype.postMessage = function (m, ...more) { if (m.prepare) window.orders++; return post.call(this, m, ...more); };
  });
  await (await p.createCDPSession()).send('Browser.setDownloadBehavior', { behavior: 'allow', downloadPath: join(T, 'downloads') });
  return Object.assign(p, {
    text: (id) => p.$eval('#' + id, (e) => e.textContent),
    /** until the preview shows what was chosen, with the pictures below it */
    async ready() { await wait(600); await p.waitForFunction(() => window.a4 && document.body.classList.contains('loaded') && document.getElementById('busy').hidden); await wait(1500); },
    async tap(selector) { await p.$eval(selector, (e) => e.click()); await p.ready(); },
    async slide(id, v) { await p.$eval('#' + id, (e, x) => { e.value = x; e.dispatchEvent(new Event('input', { bubbles: true })); }, v); await p.ready(); },
    /** what is to be seen: the 3D views and the pictures of the other screens, as checksums */
    async seen() {
      const all = await p.evaluate(() => {
        const q = window.a4.preview, was = q.viewName, c = Object.assign(document.createElement('canvas'), { width: 600, height: 400 });
        const views = ['driveSelect', 'carMenu', 'orbit'].map((v) => { q.viewName = v; q.snapshot(c.getContext('2d'), 0, 0, 600, 400); return c.toDataURL(); });
        q.viewName = was; q.draw();
        return [...views, ...[...document.querySelectorAll('#pics canvas')].map((x) => x.toDataURL())];
      });
      return all.map((x) => sha(x).slice(0, 8));
    },
  });
}

// ------------------------------------------------------------------ on a computer

async function serve() {
  const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.woff2': 'font/woff2' };
  const server = createServer((q, r) => {
    const path = join(ROOT, normalize(decodeURIComponent(q.url.split('?')[0])).replace(/\/$/, '/index.html'));
    try { let b = readFileSync(path); if (path.endsWith('card.json')) b = Buffer.from(JSON.stringify({ ...JSON.parse(b), version: 'v9.9' })); /* a finished version */ r.writeHead(200, { 'Content-Type': TYPES[extname(path)] || 'application/octet-stream' }).end(q.method === 'HEAD' ? '' : b); } catch { r.writeHead(404).end(); }
  }).listen(0, '127.0.0.1');
  await new Promise((ok) => server.on('listening', ok));
  return { url: `http://localhost:${server.address().port}/web/?repo`, close: () => server.close() };
}

async function page() {
  const { url, close } = await serve(), p = await tab({ width: 1300, height: 1200 });
  await p.goto(url); await p.ready();

  // choosing: every choice is to be seen in the 3D views and in the main menu's picture
  let was = await p.seen();
  const changed = async (what, fresh = [0, 3]) => { const now = await p.seen(); check(`${what} is to be seen`, fresh.every((i) => now[i] !== was[i]), now.join()); was = now; };
  check('starts with 20 inch', await p.text('rimOut') === '20″', await p.text('rimOut'));
  await p.tap('#swatches [data-v="#1f4f9a"]'); await changed('paint');
  await p.tap('#blackOptic'); await changed('chrome trim');
  await p.tap('#mirrors [data-v=alu]'); await changed('aluminium mirror caps');
  check('own colour of the caps only when chosen', await p.evaluate(() => document.querySelector('#mirrorOwn').hidden));
  await p.tap('#mirrors [data-v=own]'); await changed('mirror caps in an own colour');
  check('own colour of the caps to choose', await p.evaluate(() => !document.querySelector('#mirrorOwn').hidden));
  for (const v of ['yspoke', 'blade', 'fork', 'a4']) { await p.tap(`#wheels [data-v=${v}]`); await changed(v); }
  for (const v of ['a5', 'rQ2', 'rQ5', 'rQ7']) { await p.tap(`#otherRims [data-v=${v}]`); await changed(v); check(`${v} is named`, /Audi's rim of the/.test(await p.text('wheelsHint'))); }
  await p.slide('rimSize', 23); await changed('23 inch');
  for (const v of ['sline', 's', 'rs4']) { await p.tap(`#bumpers [data-v=${v}]`); await changed(v); }
  await p.evaluate(() => { window.a4.preview.orbit.yaw = 60; }); was = await p.seen(); await p.tap('#reflectors'); await changed('no rear reflectors', [2]);
  await p.evaluate(() => { window.a4.preview.orbit.pitch = 40; }); was = await p.seen(); await p.tap('#glassRoof'); await changed('panoramic roof', [2]);
  await p.slide('lowerCm', 30); check('down to the ground, and no further', await p.text('lowerOut') === '17 cm, on the ground', await p.text('lowerOut')); await changed('lowered');
  await p.slide('windowTint', 0.95); await changed('tint', [0]);
  await p.$eval('#compare', (e) => e.dispatchEvent(new PointerEvent('pointerdown'))); await wait(1500);
  check('stock is another car', (await p.seen()).every((v, i) => v !== was[i]));
  await p.$eval('#compare', (e) => e.dispatchEvent(new PointerEvent('pointerup'))); await p.ready();
  check('and then the own one again', (await p.seen()).join() === was.join());

  // faster than the worker: it gets the last choice only, and that is what is seen
  const quick = (...clicks) => p.evaluate((list) => { const from = window.orders; for (const x of list) document.querySelector(x).click(); return from; }, clicks);
  { const seen = (id) => p.$eval(id, (e) => !e.hidden && e.offsetHeight > 0);
    check('calipers offered behind an own rim only', await seen('#calipersField') === false); await p.tap('#wheels [data-v=star]'); await p.ready(); check('calipers offered behind the new rim', await seen('#calipersField'));
    await p.tap('#calipers [data-v=red]'); check('red calipers chosen', await p.evaluate(() => JSON.parse(localStorage.getItem('a4carmenu.opts')).calipers === 'red'));
    await p.tap('#rimColours [data-v=black]'); check('the switch for the polished faces comes with a rim colour', await seen('#rimPolishField')); await p.tap('#rimColours [data-v=stock]'); check('and goes with it', await seen('#rimPolishField') === false); await p.tap('#calipers [data-v=grey]'); await p.tap('#wheels [data-v=a4]'); await p.ready(); }
  let orders = await quick('#wheels [data-v=fork]', '#wheels [data-v=rotor]', '#wheels [data-v=a4]', '#wheels [data-v=yspoke]'); await p.ready();
  orders = await p.evaluate((n) => window.orders - n, orders); check('four rims at once: the first and the last are made', orders === 2, orders);
  const yspoke = await p.seen();
  await quick('#wheels [data-v=fork]', '#wheels [data-v=yspoke]'); await p.ready();
  check('away and back at once: the same rim again', (await p.seen()).join() === yspoke.join());
  orders = await p.evaluate(() => { const from = window.orders, s = document.getElementById('gloss'); for (const v of [0.2, 0.4, 0.6, 0.75]) { s.value = v; s.dispatchEvent(new Event('input', { bubbles: true })); } return window.orders - from; });
  check('the worker is not asked for the gloss', orders === 0, orders);
  await quick('#otherRims [data-v=rQ7]'); await p.ready();
  check('and the rims from before', (await p.seen()).join() === was.join());

  // the phone takes the graphics memory back and returns it
  await p.evaluate(() => { window.lose = window.a4.preview.gl.getExtension('WEBGL_lose_context'); window.lose.loseContext(); }); await wait(800);
  await p.evaluate(() => window.lose.restoreContext()); await wait(800); await p.ready();
  check('graphics memory lost and back: the same pictures', (await p.seen()).join() === was.join());
  const box = await (await p.$('#gl')).boundingBox(), yaw = () => p.evaluate(() => window.a4.preview.orbit.yaw), from = await yaw();
  await p.mouse.move(box.x + 300, box.y + 300); await p.mouse.down(); await p.mouse.move(box.x + 420, box.y + 300, { steps: 4 }); await p.mouse.up();
  check('turning turns once', Math.abs(await yaw() - from + 48) < 1, await yaw() - from);

  // building; another car chosen meanwhile does not get into the package
  const built = () => p.waitForFunction(() => !document.getElementById('done').hidden || document.getElementById('logBox').open);
  await p.click('#build'); await p.select('#model', 'AU736'); await built();
  let info = await p.text('zipInfo');
  check('package', /a4carmenu-avant-1f4f9a.*: A4 Avant, .*chrome trim, mirror caps #8a0f12, Q7 rims, 23 inch, RS4 bumpers, no rear reflectors, panoramic roof, 17 cm lower/.test(info), info || await p.text('log'));
  await p.ready();

  // the own menus: drawn with this car in it, and in the package; the picture goes with the switch
  const drawn = () => p.waitForFunction(() => !document.getElementById('menusBox').hidden && /of 12\)$/.test(document.getElementById('menusCaption').textContent));
  await p.select('#model', 'AU492'); await p.ready();
  const menus = {};
  for (const d of ['halo', 'scan', 'tunnel', 'above', 'front', 'silhouette', 'horizon', 'wheel', 'night', 'letters', 'strips', 'stage']) { if (d === 'halo') await p.tap('#menus'); else await p.tap('#menusNext'); await drawn(); menus[d] = await p.$eval('#menusCanvas', (c) => c.toDataURL()); }
  check('twelve designs', new Set(Object.values(menus)).size === 12, Object.keys(menus).join());
  if (process.env.SHOTS) for (const [d, u] of Object.entries(menus)) (await import('node:fs')).writeFileSync(`${process.env.SHOTS}/${d}.png`, Buffer.from(u.split(',')[1], 'base64'));
  await p.tap('#swatches [data-v="#8a0f12"]'); await drawn(); check('the own menu has the paint', await p.$eval('#menusCanvas', (c) => c.toDataURL()) !== menus.stage);
  await p.click('#build'); await built(); info = await p.text('zipInfo');
  check('own menus in the package', /, own menus/.test(info) && /[0-9a-f]{64}  own_menus.pack/.test(await p.text('log')), info || await p.text('log'));
  const inside = await p.evaluate(async () => { const { unzipSync } = await import('./vendor/fflate.js'), all = unzipSync(new Uint8Array(await (await fetch(document.getElementById('download').href)).arrayBuffer())); return new TextDecoder('latin1').decode(all[Object.keys(all).find((n) => n.endsWith('own_menus.pack'))]).split('\n\n')[0]; });
  check('a finished version does not keep what the lamps say', /^own\.txt \d+$/m.test(inside) && !inside.includes('record.txt') && !inside.includes('obd.txt') && !inside.includes('shift.txt'), inside.slice(0, 300));
  await p.select('#model', 'AU373'); await p.ready(); await drawn(); check('the A3: a menu in its width', await p.$eval('#menusCanvas', (c) => c.width) === 800);
  if (process.env.SHOTS) for (let k = 0; k < 12; k++) { writeFileSync(`${process.env.SHOTS}/a3_${k}.png`, Buffer.from((await p.$eval('#menusCanvas', (c) => c.toDataURL())).split(',')[1], 'base64')); await p.tap('#menusNext'); await drawn(); }
  await p.select('#model', 'AU492'); await p.ready(); await drawn();
  // the pages of gauges in place of the main menu, and back
  const gauges = {}, shown = (i) => p.waitForFunction((k) => new RegExp(`^Performance: .*\\(${k} of 5\\)$`).test(document.getElementById('menusCaption').textContent), {}, i + 1), canvas = () => p.$eval('#menusCanvas', (c) => c.toDataURL()), menu = await canvas();
  await p.tap('#menusGauges'); for (let i = 0; i < 5; i++) { await shown(i); gauges[i] = await canvas(); await p.tap('#menusPage'); }
  check('five pages of gauges, each another picture', new Set([menu, ...Object.values(gauges)]).size === 6); await shown(0);
  await p.select('#model', 'AU373'); await p.ready(); await p.waitForFunction(() => document.getElementById('menusCanvas').width === 800); check('the gauges in the A3\'s width, still the first page', /^Performance: Boost/.test(await p.text('menusCaption')));
  await p.select('#model', 'AU492'); await p.ready(); await p.tap('#menusGauges'); await drawn(); check('and back in the main menu', await canvas() === menu);
  await p.tap('#menus'); check('no own menus: no picture', await p.$eval('#menusBox', (e) => e.hidden));

  // the other cars have their own sizes, tints and choices
  const names = () => p.$$eval('#bumpers button', (l) => l.filter((b) => !b.hidden).map((b) => b.textContent).join());
  check('A4: its four bumpers', await names() === 'Standard,S line,S4,RS4', await names());
  for (const [id, size, tint, kinds] of [['AU736', '22″', '0.6', 'Standard,SQ7'], ['AU494', '20″', '0.3', 'Standard,S5,RS5'], ['AU276', '19″', '0.6', 'Standard,SQ2'], ['AU496', '20″', '0.6', ''], ['AU371', '18″', '0', 'Standard,S3,RS3'], ['AU370', '18″', '0', 'Standard,S3,RS3']]) {
    await p.select('#model', id); await p.ready();
    check(`${id}: its own choices`, await p.text('rimOut') === size && await p.$eval('#windowTint', (e) => e.min) === tint && (kinds ? await names() === kinds : await p.$eval('#bumpersField', (e) => e.hidden)), `${await p.text('rimOut')} ${await names()}`);
  }
  // the S and RS models of another car: loaded when chosen; an RS stays an RS where there is one
  await p.select('#model', 'AU371'); await p.ready(); was = await p.seen();
  for (const v of ['s', 'rs']) { await p.tap(`#bumpers [data-v=${v}]`); await changed('A3 sedan ' + v); }
  await p.select('#model', 'AU494'); await p.ready(); check('RS3 to RS5', await p.$eval('#bumpers button.on', (e) => e.textContent) === 'RS5');
  await p.select('#model', 'AU492'); await p.ready(); check('RS5 to RS4', await p.$eval('#bumpers button.on', (e) => e.textContent) === 'RS4');
  await p.select('#model', 'AU736'); await p.ready(); check('no RS Q7: Audi\'s own', await p.$eval('#bumpers button.on', (e) => e.textContent) === 'Standard');
  await p.tap('#bumpers [data-v=s]'); await p.click('#build'); await built(); info = await p.text('zipInfo'); check('SQ7 in the package', /SQ7 bumpers/.test(info), info || await p.text('log')); await p.tap('#bumpers [data-v=a4]');
  // until the new car is ready the last one stays; never one in the other's paint
  const both = await p.evaluate(async () => {
    const c = document.getElementById('gl'), m = document.getElementById('model'), busy = document.getElementById('busy'), seen = [c.toDataURL()];
    m.value = 'AU276'; m.dispatchEvent(new Event('change'));
    for (let still = 0; still < 40;) { await new Promise((ok) => setTimeout(ok, 25)); const now = c.toDataURL(); if (now !== seen.at(-1)) { seen.push(now); still = 0; } else if (busy.hidden) still++; }
    return seen.length;
  });
  check('from one car to the next without anything in between', both === 2, both + ' pictures');
  await p.ready(); await p.tap('#wheels [data-v=a4]'); await p.tap('#swatches [data-v="#f6f6f4"]');
  await p.click('#build'); await built(); info = await p.text('zipInfo');
  check('a white Q2', /a4carmenu-q2-f6f6f4/.test(info), info + await p.text('log'));
  const width = await p.$eval('#gl', (c) => c.width);
  await p.click('#share'); await wait(3000);
  const files = existsSync(join(T, 'downloads')) ? readdirSync(join(T, 'downloads')) : [];
  check('a picture to share', files.join() === 'mmi-q2-f6f6f4.jpg', files.join());
  check('the preview has its size again', width === await p.$eval('#gl', (c) => c.width));

  // what is remembered, also from older versions
  await p.reload(); await p.ready(); check('kept: car and paint', await p.$eval('#model', (e) => e.value) === 'AU276' && await p.text('paintHex') === 'White');
  for (const [wheels, size] of [['rotor', '20″'], ['a4', '19″']]) {
    await p.evaluate((w) => { localStorage.setItem('a4carmenu.car', 'AU492'); localStorage.setItem('a4carmenu.opts', JSON.stringify({ wheels: w, paint: '#000000' })); }, wheels);
    await p.reload(); await p.ready(); check(`settings of v1.3, ${wheels}`, await p.text('rimOut') === size, await p.text('rimOut'));
  }
  await p.setViewport({ width: 390, height: 844, isMobile: true, hasTouch: true }); await wait(800);
  check('nothing is wider than a phone', await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
  await p.close(); close();
}

// ------------------------------------------------------------------ is it what the MMI will show?

async function exact() {
  const { url, close } = await serve();
  const LOOKS = [{ paint: '#000000' }, { paint: '#8a0f12', gloss: 0.3, wheels: 'a4', lowerCm: 0, mirrors: 'alu', rimColour: 'bronze' }, { paint: '#1f4f9a', blackOptic: false, mirrors: 'own', mirrorColour: '#ffcc00', wheels: 'star', calipers: 'red' }, { paint: '#f6f6f4', gloss: 0.9, reflectors: false }];
  const cars = [...readdirSync(ROOT + 'files').flatMap((f) => /^CARMENU_(AU\d+)\.orig\.kzb$/.exec(f)?.[1] || []).entries()].filter(([, id]) => !process.env.CARS || process.env.CARS.includes(id));      // CARS=AU493,AU494: only these
  // three cars at the same time, each with settings of its own
  const some = async () => { const own = await browser.createBrowserContext(), p = await tab({ width: 1300, height: 1000 }, own); while (cars.length) await one(p, ...cars.shift()); await own.close(); };
  const one = async (p, k, id) => {
    // the last look with the car's sportiest bumpers
    const looks = (id === 'AU492' ? LOOKS : [LOOKS[k % 4], LOOKS[(k + 1) % 4]]).map((l, i, all) => (i === all.length - 1 ? { ...l, bumpers: MODELS[id].kinds?.at(-1) || 'a4' } : l));
    // (again: Chrome can take the graphics memory away in between, when the computer has a lot to do; then nothing that was drawn counts)
    for (const look of looks) for (let again = 0, lost = true; lost; again++) {
      await p.goto(url); await p.waitForFunction(() => window.a4); await p.evaluate((c, o) => { localStorage.setItem('a4carmenu.car', c); localStorage.setItem('a4carmenu.opts', JSON.stringify(o)); }, id, look);
      await p.reload(); await p.ready();
      // the first time the browser may not have stored all files yet, and the page takes a car that it has whole: then once more
      if (await p.$eval('#model', (e) => e.value) !== id && again < 3) { console.log(`${id}: not stored yet, once more`); continue; }
      const { points, strip, ...r } = await p.evaluate(async (car, small, k0) => {
        const T = await import('../tests/exact_view.js'), B = await import('./js/build.js'), { viewsFor } = await import('./js/carpics.js'), { MODELS } = await import('./js/models.js');
        const q = window.a4.preview, m = MODELS[car], get = async (n) => new Uint8Array(await (await fetch(`../files/${n}.orig.kzb`)).arrayBuffer());
        const json = async (n) => (await fetch(`data/${n}.json`)).json(), out = {}, W = 1024, H = 480, views = ['driveSelect', 'carMenu'];
        const bytes = await get('CARMENU_' + car), shot = (v, k = 1) => { const [w, h] = [W / k, H / k], x = Object.assign(document.createElement('canvas'), { width: w, height: h }).getContext('2d'); q.viewName = v; q.snapshot(x, 0, 0, w, h); return x.getImageData(0, 0, w, h).data; };
        for (const v of views) { const [mine, audis, points] = T.audisProgram(q, bytes, car, v, W, H); out['Audi ' + v] = T.compare(mine, audis, 2); if (v === 'driveSelect') out.points = points; }
        // with the first look every page of the car menu, half as large; not the one whose lamps only the preview lights up
        const select = document.getElementById('page'), at = select.value, names = [...select.options].map((x) => x.value).filter((n) => n !== 'AmbientlightWizard'), k = small ? 2 : 1;
        const turned = Object.fromEntries((small ? names : [at]).map((n) => { select.value = n; select.dispatchEvent(new Event('change')); return [n, shot('carMenu', k)]; }));
        const before = shot('driveSelect'), o = B.optionsFor(m, { ...B.DEFAULTS, ...JSON.parse(localStorage.getItem('a4carmenu.opts')) });
        const base = B.baseCar(bytes, m, o, null, { ...await json('wheels'), sline: null, rs4: await json('rs4'), sport: m.sport?.[o.bumpers] ? { [`${car}-${o.bumpers}`]: await json(`sport/${car}-${o.bumpers}`) } : {} });
        if (small) {                                           // the other screens' pictures: the page draws them on the graphics card, the build without one
          const cameras = [q.photographer(base.car, viewsFor(m, o.bumpers), o.blackOptic), B.pictureCamera(base, m, o)];
          for (const [f, name] of Object.entries(m.fileOf)) if (f !== 'CARMENU') Object.assign(out, T.pictures(B.pictures(await get(name), m, f), cameras, m, o));
          if (car === 'AU492' || m.screen) {                // the lamps on the 3D car, in three of its places
            const { PAGES, menuPictures } = await import('./js/menus.js'), chip = B.chipCamera(base, m, o), few = (c) => ({ ...c, pages: c.pages.filter((p) => ['drive', 'Wischerwechsel', '0_Default_Position'].some((n) => p.names.includes(n))) });
            out['menus pages'] = chip ? T.menus(...[chip, cameras[1]].map((c) => menuPictures(few(c), null, PAGES))) : { mean: 99, over: 1 };
          }
          {                                           // the own menus: two designs with each car, all with the A4 Avant, on the graphics chip and without it
            const { menuPictures, LETTERS } = await import('./js/menus.js'), { decodePng } = await import('./js/png.js'), floor = m.screen ? null : decodePng(new Uint8Array(await (await fetch('../files/menu_background.png')).arrayBuffer())), chip = B.chipCamera(base, m, o);
            if (chip && (await import('./js/guides.js')).guideOf(car).strip) {        // the Q models' rear indicator, marked in the texture: the same strip both ways
              const strip = (c) => { const { pictures: all, places } = menuPictures(c, floor, 'e'), p = all.e_page_11_left; let n = 0; for (let i = 0; i < p.width * p.height; i++) n += p.data[4 * i + 3] > 128; return [n, p.width, p.height, ...places.e_page_11_left]; };
              out.strip = [chip, cameras[1]].map(strip);
            }
            for (const l of car === 'AU492' ? LETTERS : [LETTERS[k0 % LETTERS.length], LETTERS[(k0 + 4) % LETTERS.length]]) out['menus ' + l] = chip ? T.menus(...[chip, cameras[1]].map((c) => menuPictures(c, floor, l))) : { mean: 99, over: 1 };
          }
        }
        const show = T.fileView(q, await B.buildCarmenu(bytes, m, o, base), car, at);
        out['file driveSelect'] = T.compare(before, shot('driveSelect'), 6);
        for (const [n, was] of Object.entries(turned)) { show(n); out['file page ' + n] = T.compare(was, shot('carMenu', k), 6); }
        return out;
      }, id, look === looks[0], k);
      lost = await p.evaluate(() => window.lost > 0 || window.a4.preview.gl.isContextLost());
      if (lost && again < 3) { console.log(`${id}: the graphics memory was taken away, once more`); continue; }
      check(`${id}: all of it drawn`, !lost); lost = false;
      if (strip) check(`${id}: the rear indicator is the same with and without the graphics chip`, strip[1][0] > 300 && strip[0].every((v, i) => Math.abs(v - strip[1][i]) <= (i ? 6 : 0.1 * strip[1][0])), JSON.stringify(strip));
      const shown = await p.$eval('#model', (e) => e.value); check(`${id}: the page shows this car`, shown === id, shown);
      // seen in what the MMI hands to its graphics chip for these two cars
      const want = { AU492: { body: '18.2 -6.4 134.5', glass: '-20 9 26' }, AU736: { body: '34.2 23.1 41', glass: '0 0 80' } }[id];
      if (want) check(`${id}: drive select's reflections are looked up from where the MMI does`, points.body === want.body && points.glass === want.glass, JSON.stringify(points));
      for (const [what, { mean, over, what: part = '' }] of Object.entries(r)) {
        // a page: the body's colours have coarser steps in the file, which shows where the car is large (the Q5's AdBlue page: 1.2 %)
        const [most, share] = what.startsWith('Audi') ? [0.01, 0.0005] : what.startsWith('menus') ? [5, 0.03] : what.startsWith('picture') ? [4, 0.025] : what.startsWith('file page') ? [0.6, 0.03] : [0.6, 0.01];
        if (process.env.VERBOSE) console.log(id, look.paint, what, mean.toFixed(4), (100 * over).toFixed(3) + ' %', part);
        check(`${id} ${JSON.stringify(look)}: ${what.startsWith('Audi') ? "the preview's program draws what Audi's own draws" : what.startsWith('menus') ? 'the graphics chip draws the own menus as the build does without it' : what.startsWith('picture') ? 'the built picture looks like the one on the page' : 'the finished file looks like the preview'} (${what})`, mean < most && over < share, `mean ${mean.toFixed(3)}, ${(100 * over).toFixed(2)} % differ`);
      }
    }
  };
  await Promise.all([some(), some(), some()]);
  close();
}

// ------------------------------------------------------------------ in the car

async function car() {
  const dirs = Object.fromEntries(['card', 'backup', 'look', 'unit', 'boots'].map((n) => { mkdirSync(join(T, n), { recursive: true }); return [n, join(T, n)]; }));
  execFileSync(ROOT + 'tools/make_wifi_card.sh', [dirs.card, 'v9.9']);
  for (const f of readdirSync(ROOT + 'files')) {
    if (f.endsWith('.orig.kzb')) { cpSync(ROOT + 'files/' + f, join(dirs.unit, f.replace('.orig', ''))); if (/_AU49[12]\./.test(f)) cpSync(ROOT + 'files/' + f, join(dirs.backup, f.replace('.orig', ''))); }
    if (f === 'menu_background.png') cpSync(ROOT + 'files/' + f, join(dirs.backup, f));          // custom.sh has saved it
    if (f.endsWith('.canim')) cpSync(ROOT + 'files/' + f, join(dirs.boots, f));
  }
  const port = 49100 + Math.floor(Math.random() * 50);
  const start = () => spawn('python3', ['-u', ROOT + 'wifi_card/server.py', '127.0.0.1', port, 600, join(dirs.card, 'mod/a4carmenu/web'), dirs.backup, dirs.look, dirs.unit, dirs.boots]);
  let server = start(), out = ''; server.stdout.on('data', (d) => { out += d; });
  let ended = new Promise((ok) => server.on('exit', ok));
  while (!/PIN: \d+/.test(out)) await wait(100);
  const p = await tab({ width: 390, height: 844, isMobile: true, hasTouch: true });
  await p.goto(`http://mmi.test:${port}/`);
  const login = async (pin) => { await p.type('input', pin); await Promise.all([p.waitForNavigation(), p.click('button')]); };
  await login('0'); check('wrong PIN', /Wrong PIN/.test(await p.$eval('body', (e) => e.textContent)));
  await p.evaluate(() => localStorage.setItem('a4carmenu.opts', JSON.stringify({ light: '#4f86d8', lightStrength: 1 })));
  await login(/PIN: (\d+)/.exec(out)[1]);

  // the script is started again: the pages still open go back to the PIN by themselves
  for (const page of ['index.html?car', 'tools.html']) {
    if (page === 'tools.html') await p.goto(`http://mmi.test:${port}/web/tools.html`);
    await p.waitForFunction(() => (document.getElementById('tools') ? !document.getElementById('tools').hidden : window.a4));
    out = ''; writeFileSync(join(dirs.look, 'server.on'), page);            // as custom.sh does it: the old one ends when it sees this
    await ended; server = start(); server.stdout.on('data', (d) => { out += d; }); ended = new Promise((ok) => server.on('exit', ok));
    while (!/PIN: \d+/.test(out)) await wait(100);
    check('back to the PIN: ' + page, await p.waitForFunction(() => location.pathname === '/' && document.querySelector('input'), { timeout: 20000 }).then(() => true, () => false), p.url());
    await login(/PIN: (\d+)/.exec(out)[1]);
  }

  // another car while the first one is still loading: its bar stays, and its files arrive
  // (it can be there before this looks: then the page is loaded again)
  for (let k = 0; k < 5 && !await p.waitForFunction(() => !document.getElementById('loadBar').hidden, { timeout: 10000 }).then(() => true, () => false); k++) await p.reload();
  await p.select('#model', 'AU276');
  await p.waitForFunction(() => document.getElementById('carState').textContent.includes('AU276'));
  check('the bar shows the car that was chosen last', !await p.$eval('#loadBar', (e) => e.hidden));
  await p.ready(); await p.waitForFunction(() => !document.getElementById('carState').textContent); await p.ready();
  check('its originals are in the backup', ['CARMENU', 'MAINWIZARD', 'MEKKA_COMPASS', 'OPS'].every((n) => sha(readFileSync(join(dirs.backup, n + '_AU276.kzb'))) === sha(readFileSync(`${ROOT}files/${n}_AU276.orig.kzb`))));
  // the same page inside the app, which is newer than the card: the card's update goes along with the look
  const older = async (v, id = 'update') => { writeFileSync(join(dirs.card, 'mod/a4carmenu/VERSION'), v + '\n'); await p.reload(); await p.waitForFunction((e) => window.a4 && !document.getElementById(e).hidden && /card/.test(document.getElementById(e).textContent), { timeout: 60000 }, id); return p.text(id === 'update' ? 'updateText' : id); };
  cpSync(ROOT + 'web/data/card.json', join(dirs.card, 'mod/a4carmenu/web/data/card.json'));                 // on the phone, not on the card
  const asApp = await p.evaluateOnNewDocument(() => { const get = window.fetch; window.fetch = async (u, o) => { const r = await get(u, o); return u === 'data/card.json' ? new Response(JSON.stringify({ ...await r.json(), version: 'v9.9' })) : r; }; });
  await p.goto(`http://mmi.test:${port}/web/index.html?car&app`);
  check('app: a card from before has to be updated once', /Update the card once/.test(await older('v1.9-beta22')) && await p.$eval('.betas', (e) => e.hidden));
  // the update is on its way: nothing is installed until the new PIN is there
  await p.ready(); await p.evaluate(() => { const X = window.XMLHttpRequest; window.sentLooks = 0; window.XMLHttpRequest = class extends X { open(m, u) { if (/^\/look\//.test(u)) window.sentLooks++; this.held = /^\/update\//.test(u); super.open(m, u); } send(b) { if (!this.held) super.send(b); } }; });
  await p.$eval('#updateGo', (e) => e.click()); await p.$eval('#build', (e) => e.click()); await wait(500);
  check('app: no look while the card is being updated', /^FAILED: The card is being updated/.test(await p.text('log')) && await p.evaluate(() => window.sentLooks) === 0 && !await p.$eval('#build', (e) => e.disabled), await p.text('log'));
  check('app: a newer card gets it with the look', /by itself with the next look/.test(await older('v1.9-beta23', 'online')) && await p.$eval('#update', (e) => e.hidden), await p.text('online'));
  // an A3 whose parking aid belongs to another mod: it stays, the other screens get the look
  writeFileSync(join(dirs.unit, 'OPS_AU373.kzb'), "another mod's");
  await p.select('#model', 'AU373'); await p.waitForFunction(() => /^Parking aid: changed by another mod/.test(document.getElementById('carState').textContent)); await p.ready();
  check("another mod's file: the page says so, the other pictures are there", !await p.$eval('#stays', (e) => e.hidden) && !/Parking aid/.test(await p.text('pics')) && /Main menu/.test(await p.text('pics')));
  if (process.env.SHOTS) { await p.$eval('#pics', (e) => e.scrollIntoView()); await wait(1500); await p.screenshot({ path: process.env.SHOTS + '/stays.png' }); }
  await p.click('#build'); await p.waitForFunction(() => !document.getElementById('sent').hidden || document.getElementById('logBox').open);
  check("another mod's file: sent", !await p.$eval('#sent', (e) => e.hidden), await p.text('log'));
  await ended;
  const part = readFileSync(join(dirs.look, 'order.txt'), 'utf8');
  { const list = existsSync(join(dirs.look, 'update.txt')) ? readFileSync(join(dirs.look, 'update.txt'), 'utf8').trim().split('\n').map((l) => l.split(' ')) : [], of = JSON.parse(readFileSync(ROOT + 'web/data/card.json', 'utf8'));
    check('app: the whole card has arrived with the look', list.length === of.files.length + Object.keys(of.scripts).length && readFileSync(join(dirs.look, 'version.txt'), 'utf8') === 'v9.9\n'
      && list.every(([n, h]) => sha(readFileSync(join(dirs.look, n))) === h) && of.files.every(([f, to]) => list.find((l) => l[2] === to)?.[1] === sha(readFileSync(`${ROOT}web/${f}`))) && list.find((l) => l[2] === 'custom.sh')[1] === sha(readFileSync(ROOT + 'sd_package/mod/custom.sh')), list.length); }
  await p.removeScriptToEvaluateOnNewDocument(asApp.identifier);
  check("another mod's file: not in the order", part.startsWith('CAR AU373') && part.trim().endsWith('DO install end') && (part.match(/^MSHA /gm) || []).length === 3 && !part.includes('OPS'), part);
  out = ''; server = start(); server.stdout.on('data', (d) => { out += d; }); ended = new Promise((ok) => server.on('exit', ok));
  while (!/PIN: \d+/.test(out)) await wait(100);
  await p.goto(`http://mmi.test:${port}/`); await login(/PIN: (\d+)/.exec(out)[1]);
  await p.waitForFunction(() => window.a4); await p.select('#model', 'AU276'); await p.ready(); await p.waitForFunction(() => !document.getElementById('carState').textContent); await p.ready();
  check('nothing half copied is left', !readdirSync(dirs.backup).some((f) => f.endsWith('.new')), readdirSync(dirs.backup).join());
  await p.tap('#otherRims [data-v=rQ7]'); await p.waitForFunction(() => /Q7 on your car/.test(document.getElementById('wheelsHint').textContent)); await p.ready();
  await p.tap('#swatches [data-v="#f6f6f4"]'); await p.tap('#boot [data-v=quattro]'); await p.tap('#menus'); await p.tap('#obd'); await p.tap('#shift [data-v=diesel]'); check('shift lights: the diesel\'s speed, and a slider for another', await p.$eval('#shiftRow', (e) => !e.hidden) && await p.text('shiftOut') === '4200 rpm');
  check('no choice of light', await p.$('#lights') === null);
  await p.click('#build'); await p.waitForFunction(() => !document.getElementById('sent').hidden || document.getElementById('logBox').open);
  check('sent', !await p.$eval('#sent', (e) => e.hidden), await p.text('log'));
  await ended;
  const order = readFileSync(join(dirs.look, 'order.txt'), 'utf8').trim().split('\n'), sums = order.filter((l) => l.startsWith('MSHA ')).map((l) => l.split(' ').slice(1));
  check('the order', order[0] === 'CAR AU276' && order.at(-1) === 'DO install end' && sums.length === 4, order.join(' | '));
  check('the files are those of the order', sums.every(([n, h]) => sha(readFileSync(join(dirs.look, n + '.mod.kzb'))) === h) && order.includes('BSHA boot ' + sha(readFileSync(join(dirs.look, 'boot.canim')))));
  check('the own menus', order.includes('OWNSHA own ' + sha(readFileSync(join(dirs.look, 'own_menus.pack')))), order.join(' | '));
  check('the shift lights go along', /^shift\.txt 5$/m.test(readFileSync(join(dirs.look, 'own_menus.pack')).toString('latin1').split('\n\n')[0]));
  check('OBD values switched on: the menus wait for the app', /^obd\.txt 5$/m.test(readFileSync(join(dirs.look, 'own_menus.pack')).toString('latin1').split('\n\n')[0]));
  check('a test version on the card: the MMI keeps what the lamps say', /^record\.txt 2$/m.test(readFileSync(join(dirs.look, 'own_menus.pack')).toString('latin1').split('\n\n')[0]));
  check('a light kept from v1.5-beta5 is dropped', !order.some((l) => l.startsWith('MENUSHA')) && !readdirSync(dirs.look).includes('menu_background.mod.png'), order.join(' | '));

  // a ready-made look on the Tools page: the allroad's, whose parking aid is the Avant's file; then the A3's without its parking aid
  for (const [id, names] of [['AU496', ['MEKKA_COMPASS_AU496', 'OPS_AU492', 'ARA_AU496', 'CARMENU_AU496', 'MAINWIZARD_AU496']], ['AU373', ['MEKKA_COMPASS_AU373', 'CARMENU_AU373', 'MAINWIZARD_AU373']]]) {
    const { zipSync } = await import('../web/vendor/fflate.js'), zip = join(T, id + '.zip');
    writeFileSync(zip, zipSync(Object.fromEntries(names.map((n) => [`mod/a4carmenu/${n}.mod.kzb`, new Uint8Array(readFileSync(`${ROOT}files/${n}.orig.kzb`))])), { level: 0 }));
    out = ''; server = start(); server.stdout.on('data', (d) => { out += d; }); ended = new Promise((ok) => server.on('exit', ok));
    while (!/PIN: \d+/.test(out)) await wait(100);
    await p.goto(`http://mmi.test:${port}/`); await login(/PIN: (\d+)/.exec(out)[1]); await p.goto(`http://mmi.test:${port}/web/tools.html`);
    await p.waitForFunction(() => !document.getElementById('tools').hidden);
    await (await p.$('#lookzip')).uploadFile(zip); await p.waitForFunction(() => document.getElementById('lookState').textContent);
    check(`ready-made look, ${id}: taken`, !await p.$eval('#lookPut', (e) => e.hidden), await p.text('lookState'));
    await p.click('#lookPut'); await p.waitForFunction(() => /on its way|Not installed/.test(document.getElementById('lookState').textContent));
    check(`ready-made look, ${id}: sent`, /on its way/.test(await p.text('lookState')), await p.text('lookState'));
    await ended; const got = readFileSync(join(dirs.look, 'order.txt'), 'utf8');
    check(`ready-made look, ${id}: the order`, got.startsWith('CAR ' + id) && (got.match(/^MSHA (\S+)/gm) || []).map((l) => l.slice(5)).sort().join() === [...names].sort().join(), got);
  }
  await p.close();
}

try {
  if (!ONLY || ONLY === 'page') await page();
  if (!ONLY || ONLY === 'exact') await exact();
  if (!ONLY || ONLY === 'car') await car();
} catch (e) { check('ran to the end', false, e.stack); }
await browser.close();
rmSync(T, { recursive: true, force: true });
console.log(`page: ${pass} passed, ${fail} failed`);
process.exit(fail ? 1 : 0);
