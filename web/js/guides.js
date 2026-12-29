// Where the indicators really are, looked up for every model in Audi's own training booklets (A4: SSP 646, Q2: 654, Q5: 657, Q7: 634) and for the A5 and the A3 in films.
// Where the front indicator is in each headlight: marked once in the picture Audi's body texture has of it (both headlights use the same
// one), so that it is right from every side. Looking for the brightest line in the finished drawing only worked for the A4 and the Q5.
import { fillTriangles } from './raster.js';

const at = (x, y, k, polys) => polys.map((p) => p.map(([a, b]) => [x + a / k, y + b / k]));
const A4 = { size: 2048,
  line: at(1100, 1390, 2, [[[32, 280], [640, 178], [1180, 108], [1221, 113], [1208, 190], [1130, 193], [700, 244], [92, 334]]]),
  edge: at(1100, 1390, 2, [[[1130, 190], [1211, 188], [1163, 470], [1147, 486], [1094, 484]]]) };
const A5 = { size: 2048,
  line: at(600, 1060, 2, [[[46, 219], [125, 185], [480, 157], [900, 121], [1008, 120], [1006, 148], [966, 154], [480, 187], [125, 215]]]),
  edge: at(600, 1060, 2, [[[970, 150], [1008, 146], [998, 301], [965, 301]]]) };
const A3 = { size: 2048, line: [[[713, 1126], [726, 1146], [740, 1270], [761, 1400], [787, 1567], [779, 1600], [759, 1490], [739, 1375], [719, 1235], [712, 1150]]], ribbed: true, hook: true,
  edge: [[[787, 1567], [779, 1600], [863, 1488], [863, 1440], [852, 1306], [828, 1306], [839, 1486]]] };
/** line: turns amber from the inside out, and is dark between the flashes; edge: the light's outer end, only dark then; alone: the indicator is a
 *  light of its own (the Q2's bar, the Q7's ribbed band below the daytime running light), so it is not lit with the car's lights;
 *  ribbed: it is unevenly bright in Audi's picture, all that is marked belongs to it;
 *  hook: the edge is the daytime running light's other arm (A3): lit with the car's lights, and it stays on while the indicator flashes */
const GUIDES = { AU491: A4, AU492: A4, AU496: A4, AU493: A5, AU494: A5, AU495: A5, AU370: A3, AU371: A3, AU373: A3, AU375: A3,
  AU276: { size: 1024, line: at(455, 370, 4, [[[84, 368], [800, 274], [808, 310], [90, 402]]]), edge: [], alone: true },
  AU426: { size: 2048, line: at(840, 1165, 2, [[[74, 338], [104, 268], [924, 248], [956, 302]]]), edge: [] },
  AU736: { size: 2048, line: at(1155, 680, 2, [[[301, 297], [325, 325], [379, 787], [351, 787]], [[356, 830], [378, 846], [421, 1198], [396, 1198]]]), edge: [], alone: true, ribbed: true } };

/** the rear indicators, marked in the coloured texture: the clear band below (Q5), the ribbed one in the lower half (Q7), the bent one below the lens (Q2).
 *  In the A4 and the A5 it is the row of lights along the lamp's upper edge, which is found without a mark (menus.js) */
const REAR = {
  AU276: { size: 1024, line: [[[333, 592], [502, 590], [642, 534], [642, 549], [502, 611], [323, 613]]] },
  AU426: { size: 512, line: [[[101, 437], [127, 410], [143, 402], [173, 398], [305, 390], [482, 385], [470, 400], [305, 405], [150, 415], [122, 436]]] },
  AU736: { size: 512, line: [[[101, 283], [135, 283], [137, 281], [263, 280], [248, 294], [137, 294], [135, 292], [103, 292]], [[278, 280], [454, 280], [441, 294], [278, 294]]] } };

/** the reversing lights, marked in the coloured texture. From the same booklets (Q5 and Q7: in the bumper; Q2: the inner end of the clear strip, the rest is the
 *  rear fog light), for the A5 and the A3 from photos of the real cars */
const BACK4 = { size: 512, polys: [[[273, 269], [378, 270], [366, 286], [275, 287]]] }, BACK5 = { size: 512, polys: [[[322, 253], [345, 241], [440, 239], [444, 246], [432, 252]]] };
const BACK3 = { size: 512, polys: [[[299, 385], [341, 384], [346, 389], [345, 400], [303, 404]], [[353, 384], [392, 384], [390, 394], [354, 400]]] };
const BACK = { AU492: BACK4, AU496: BACK4, AU491: { size: 512, polys: [[[305, 289], [401, 277], [390, 290], [375, 297], [306, 303]]] }, AU493: BACK5, AU494: BACK5, AU495: BACK5, AU371: BACK3, AU375: BACK3,
  AU373: { size: 512, polys: [[[287, 394], [408, 391], [300, 422]]] }, AU370: { size: 512, polys: [[[349, 353], [405, 352], [443, 356], [443, 360], [405, 363], [349, 363]]] },
  AU276: { size: 1024, polys: [[[421, 623], [490, 623], [498, 639], [421, 639]]] }, AU426: { size: 512, polys: [[[154, 479], [194, 476], [194, 487], [154, 489]]] }, AU736: { size: 512, polys: [[[244, 363], [302, 361], [302, 377], [244, 378]]] } };

const made = new Map();
/** {size, data, rear}: like the body texture, 1 where the line is and 2 where the edge is; rear: the same for the coloured texture, 3 where the rear indicator is
 *  (strip: whether it is marked; if not it is along the upper edge) and 4 where the reversing light is; null: a car without */
export function guideOf(id) {
  const g = GUIDES[id];
  if (!g) return null;
  if (!made.has(id)) {
    const map = (size, parts) => {
      const data = new Uint8Array(size * size);
      for (const [polys, v] of parts) { const m = fillTriangles(new Uint8Array(size * size), size, size, polys.flatMap((p) => triangles(p).flat(2))); for (let i = 0; i < m.length; i++) if (m[i]) data[i] = v; }
      return { size, data };
    }, r = REAR[id], b = BACK[id];
    made.set(id, { ...map(g.size, [[g.edge, 2], [g.line, 1]]), rear: map(b.size, [[r?.line || [], 3], [b.polys, 4]]), strip: !!r, alone: !!g.alone, ribbed: !!g.ribbed, hook: !!g.hook });
  }
  return made.get(id);
}

/** a simple polygon as triangles (ear clipping) */
function triangles(poly) {
  const p = [...poly], out = [], cross = (a, b, c) => (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
  const turn = Math.sign(p.reduce((n, a, i) => { const b = p[(i + 1) % p.length]; return n + a[0] * b[1] - b[0] * a[1]; }, 0));
  while (p.length > 3) {
    const i = p.findIndex((b, k) => {
      const a = p.at(k - 1), c = p[(k + 1) % p.length];
      return cross(a, b, c) * turn > 0 && !p.some((q) => q !== a && q !== b && q !== c && [[a, b], [b, c], [c, a]].every(([u, v]) => cross(u, v, q) * turn >= 0));
    });
    if (i < 0) throw new Error('not a simple polygon');
    out.push([p.at(i - 1), p[i], p[(i + 1) % p.length]]); p.splice(i, 1);
  }
  return [...out, p];
}
