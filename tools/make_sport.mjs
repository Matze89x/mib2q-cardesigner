// The S and RS models for the 3D model of every car (web/data/sport/CAR-KIND.json), made here from outlines measured on photos of the real cars.
//   node tools/make_sport.mjs files [CAR-KIND ...]
// files: the folder with Audi's original car menu files (CARMENU_*.orig.kzb). The data holds only what was made here, and which of Audi's
// triangles it takes the place of. web/js/sport.js puts it in.
import { mkdirSync, writeFileSync } from 'node:fs';
import { carOf, Parts, packed } from './sport/kit.mjs';
import { SETS } from './sport/sets.mjs';

const [files = 'files', ...only] = process.argv.slice(2);
mkdirSync('web/data/sport', { recursive: true });
for (const [name, make] of Object.entries(SETS)) {
  if (only.length && !only.includes(name)) continue;
  const C = carOf(name.split('-')[0], files, name.split('-')[1]), K = new Parts(), d = make(C, K), { json, says } = packed(C, { parts: K.list, ...d });
  writeFileSync(`web/data/sport/${name}.json`, json); console.log(name, says, `${Math.round(json.length / 1000)} kB`);
}
