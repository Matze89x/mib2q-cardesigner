#!/usr/bin/env node
// The apps' own controls (app/Shared/native.js): they know every setting of the page, and there is a picture of every rim. Usage: node tests/test_native.mjs
import { existsSync, readFileSync } from 'node:fs';
import { MODELS } from '../web/js/models.js';
import { RIMS } from '../web/js/rims.js';
import { OWN } from '../web/js/wheels.js';
const root = new URL('..', import.meta.url).pathname, read = (f) => readFileSync(root + f, 'utf8'), page = read('web/index.html'), app = read('app/Shared/native.js'); let passed = 0, failed = 0;
const check = (name, ok, more = '') => { if (ok) passed++; else { failed++; console.log(`FAIL: ${name} ${more}`); } };
const studio = page.slice(page.indexOf('id="studio"'), page.indexOf('class="package"')), ids = [...studio.matchAll(/<(?:input type="(?:range|checkbox|color)"|div class="(?:seg|swatches)[^"]*") id="(\w+)"/g)].map((m) => m[1]);
check('settings found', ids.length >= 20, ids.length);
for (const id of ids.filter((i) => !['rimOwnBox', 'mirrorOwn'].includes(i))) check(`the apps have the setting ${id}`, app.includes(`'${id}'`));
for (const id of [...app.matchAll(/\$\('(\w+)'\)/g)].map((m) => m[1])) check(`the page has ${id}`, page.includes(`id="${id}"`));
for (const k of [...Object.keys(OWN), ...Object.keys(RIMS), 'a5', ...Object.keys(MODELS)]) check(`a picture of the rim ${k}`, existsSync(root + `app/Shared/rims/${k}.jpg`));
console.log(`native: ${passed} passed, ${failed} failed`); process.exit(failed ? 1 : 0);
