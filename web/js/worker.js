// What takes long, off the page's thread, so that the page answers while it is calculated: checksums, the chosen wheels for
// the preview (which the graphics card paints), and building the files. (On the MMI's page Safari runs JavaScript without
// its compiler, many times slower than elsewhere.)
import { BOOT } from './boot.js';
import { atlasMasks, baseCar, bodyTexture, bootFile, buildAll, menuFile, ownMenuPictures, ownMenus } from './build.js';
import { DESIGNS, unpackFiles } from './menus.js';
import { MODELS } from './models.js';
import { sha256 } from './pack.js';

const originals = {};
let wheels, fixed;

/** the meshes with the chosen wheels and bumpers, the body texture with them, and what its texels are */
function prepare({ car, opts }) {
  const carmenu = originals['CARMENU_' + car], base = baseCar(carmenu, MODELS[car], opts, (id) => originals['CARMENU_' + id], wheels);
  self.postMessage({ ready: car, tires: base.car.mesh('Tires'), exterior: base.car.mesh('Exterior'), body: bodyTexture(base.car, base.atlas || undefined), region: atlasMasks(base.car) });
}

async function build({ car, opts }) {
  const model = MODELS[car];
  const built = await buildAll(originals, model, wheels, opts, (log) => self.postMessage({ log }), (step) => self.postMessage({ step }));
  let boot = null;
  if (BOOT[opts.boot]) { self.postMessage({ log: 'boot animation' }); self.postMessage({ step: 'boot' }); boot = await bootFile(originals, model, wheels, opts); }
  const menu = await menuFile(originals, opts);
  if (menu) self.postMessage({ log: 'background of the menus' });
  let own = null;
  if (DESIGNS[opts.menus]) { self.postMessage({ log: 'own menus' }); self.postMessage({ step: 'menus' }); own = await ownMenus(originals, model, wheels, opts, unpackFiles(fixed)); }
  const shas = {};
  for (const [n, b] of Object.entries(built)) shas[n] = await sha256(b);
  self.postMessage({ built, boot, menu, own, shas, bootSha: boot ? await sha256(boot) : '', menuSha: menu ? await sha256(menu) : '', ownSha: own ? await sha256(own) : '' }, [...Object.values(built), ...(boot ? [boot] : []), ...(menu ? [menu] : []), ...(own ? [own] : [])].map((b) => b.buffer));
}

self.onmessage = async ({ data: m }) => {
  try {
    if (m.wheels) wheels = m.wheels;
    if (m.menus) fixed = m.menus;
    if (m.add) Object.assign(originals, m.add);
    if (m.hash) self.postMessage({ hashed: m.id, sha: await sha256(m.hash) });
    if (m.prepare) prepare(m.prepare);
    if (m.design) self.postMessage({ designed: m.design, ...ownMenuPictures(originals, MODELS[m.design.car], wheels, m.design.opts) });
    if (m.build) await build(m.build);
  } catch (err) {
    self.postMessage({ error: String(err && err.message ? err.message : err), of: m.build ? 'build' : m.design ? 'design' : 'preview' });
  }
};
