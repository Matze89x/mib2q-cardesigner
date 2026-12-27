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
/** line: turns amber from the inside out, and is dark between the flashes; edge: the light's outer end, only dark then */
const GUIDES = { AU491: A4, AU492: A4, AU496: A4, AU493: A5, AU494: A5, AU495: A5,
  AU276: { size: 1024, line: at(455, 370, 4, [[[84, 368], [800, 274], [808, 310], [90, 402]]]), edge: [] },
  AU426: { size: 2048, line: at(840, 1165, 2, [[[74, 338], [104, 268], [924, 248], [956, 302]]]), edge: [] },
  AU736: { size: 2048, line: at(1155, 680, 2, [[[248, 246], [294, 256], [349, 802], [314, 808], [298, 745]], [[312, 814], [349, 808], [396, 1204], [391, 1238], [348, 1198], [340, 1165]]]), edge: [] } };

const made = new Map();
/** {size, data}: like the body texture, 1 where the line is and 2 where the edge is; null: a car without */
export function guideOf(id) {
  const g = GUIDES[id];
  if (!g) return null;
  if (!made.has(g)) {
    const { size } = g, data = new Uint8Array(size * size), one = (polys, v) => {
      const m = fillTriangles(new Uint8Array(size * size), size, size, polys.flatMap((p) => triangles(p).flat(2)));
      for (let i = 0; i < m.length; i++) if (m[i]) data[i] = v;
    };
    one(g.edge, 2); one(g.line, 1);
    made.set(g, { size, data });
  }
  return made.get(g);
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
