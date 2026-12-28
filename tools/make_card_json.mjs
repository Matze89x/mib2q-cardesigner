#!/usr/bin/env node
// web/data/card.json: what the page needs to put this version on a Wi-Fi card without the internet, as the iPhone app does. The list of files (wifi_card/files.txt),
// the ones that are not part of the page, and the version. Usage: node tools/make_card_json.mjs v1.9-beta23       writes it, before that version is tagged
//                                                                node tools/make_card_json.mjs --check [VERSION]  is it up to date (and of that version)?
import { readFileSync, writeFileSync } from 'node:fs';
const root = new URL('..', import.meta.url).pathname, at = root + 'web/data/card.json', [a, b] = process.argv.slice(2);
const files = readFileSync(root + 'wifi_card/files.txt', 'utf8').split('\n').filter((l) => l && l[0] !== '#').map((l) => l.split(' '));
const text = (version) => JSON.stringify({ version, files: files.filter(([f]) => f.startsWith('web/')).map(([f, to]) => [f.slice(4), to]),
  scripts: Object.fromEntries(files.filter(([f]) => !f.startsWith('web/')).map(([f, to]) => [to, readFileSync(root + f, 'utf8')])) }, null, 1) + '\n';
if (a === '--check') {
  const is = readFileSync(at, 'utf8'), { version } = JSON.parse(is);
  if (is !== text(version) || (b && b !== version)) { console.error(`web/data/card.json is of ${version} or not up to date: node tools/make_card_json.mjs ${b || version}`); process.exit(1); }
} else if (/^v\d+(\.\d+){1,2}(-beta\d+)?$/.test(a || '')) writeFileSync(at, text(a));
else { console.error('which version?'); process.exit(1); }
