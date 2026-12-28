#!/usr/bin/env python3
"""The typefaces of the own menus: free ones (OFL) from https://github.com/google/fonts, cut down to what the menus need -> menus/fonts/fonts.ttf
usage: menus/fonts.py DIR_WITH_THE_ORIGINALS          (needs fontTools)
The MMI's program loads 15 typefaces at most, its own ones included, and draws no words at all after that. So all of ours are in ONE file: every design has two
(large and small words), each on STEP characters of its own from U+E000 on, in the order of CHARS. OwnFont.java and lettering() in web/js/menus.js count the same way.
Each one gets its weight and width, only the letters of the Latin languages, capitals as high as in Audi's typeface, and its pairs of letters in the
old table 'kern'. A word with any other letter is drawn in Audi's typeface."""
import sys, os
from fontTools.ttLib import TTFont, newTable
from fontTools.ttLib.tables._k_e_r_n import KernTable_format_0
from fontTools.varLib import instancer
from fontTools import subset
from fontTools.ttLib.scaleUpem import scale_upem
# design's letter: (file, axes, extra space between the letters in thousandths, None or the axes for small words)
FONTS = {'b': ('archivo', {'wdth': 125, 'wght': 380}, 0, {'wdth': 118, 'wght': 420}), 'a': ('mont', {'wght': 300}, 10, {'wght': 400}),
         'c': ('saira', {'wdth': 125, 'wght': 300}, 10, {'wdth': 115, 'wght': 400}), 'd': ('saira', {'wdth': 80, 'wght': 500}, 5, {'wdth': 85, 'wght': 500}),
         'e': ('jost', {'wght': 300}, 30, {'wght': 400}), 'f': ('archivo', {'wdth': 62, 'wght': 800}, 0, {'wdth': 75, 'wght': 600}),
         'g': ('barlowsc', {}, 0, None), 'h': ('sora', {'wght': 350}, -10, {'wght': 400})}
CHARS = list(range(0x20, 0x7f)) + list(range(0xa0, 0x180)) + [0x218, 0x219, 0x21a, 0x21b, 0x2013, 0x2014, 0x2018, 0x2019, 0x201a, 0x201c, 0x201d, 0x201e, 0x2022, 0x2026, 0x20ac]
STEP, EM = 0x160, 1000
CAPS = .7        # of the size, as in Audi's

def pairs(f):
    """{(left, right): units} from the first subtable that knows a pair, for the letters without accents"""
    if 'GPOS' not in f: return {}
    g = f['GPOS'].table; cmap = f.getBestCmap(); names = [cmap[c] for c in range(0x21, 0x7f) if c in cmap]; out = {}
    for i in sorted({i for r in g.FeatureList.FeatureRecord if r.FeatureTag == 'kern' for i in r.Feature.LookupListIndex}):
        for s in g.LookupList.Lookup[i].SubTable:
            s = getattr(s, 'ExtSubTable', s)
            if s.LookupType != 2: continue
            cover = {n: k for k, n in enumerate(s.Coverage.glyphs)}
            for a in names:
                if a not in cover: continue
                if s.Format == 1:
                    for r in s.PairSet[cover[a]].PairValueRecord:
                        if r.SecondGlyph in names and r.Value1: out.setdefault((a, r.SecondGlyph), getattr(r.Value1, 'XAdvance', 0))
                else:
                    row = s.Class1Record[s.ClassDef1.classDefs.get(a, 0)].Class2Record
                    for b in names:
                        v = row[s.ClassDef2.classDefs.get(b, 0)].Value1; v = getattr(v, 'XAdvance', 0) if v else 0
                        if v: out.setdefault((a, b), v)
    return {k: v for k, v in out.items() if abs(v) * 100 > f['head'].unitsPerEm}

def make(src, axes, space):
    f = TTFont(src)
    if 'fvar' in f: f = instancer.instantiateVariableFont(f, {a.axisTag: axes.get(a.axisTag, a.defaultValue) for a in f['fvar'].axes})
    have = f.getBestCmap(); lost = [hex(c) for c in CHARS if c not in have]
    kern = pairs(f); o = subset.Options(); o.layout_features = []; o.hinting = False; o.notdef_outline = True; o.name_IDs = [0, 13, 14]; o.drop_tables += ['GPOS', 'GSUB', 'GDEF', 'STAT', 'DSIG', 'MVAR', 'meta']
    s = subset.Subsetter(o); s.populate(unicodes=CHARS); s.subset(f)
    g = f['glyf']; H = g[f.getBestCmap()[ord('H')]]; em = round(H.yMax / CAPS); more = round(em * space / 1000)
    for n, (w, l) in f['hmtx'].metrics.items():
        if w: f['hmtx'].metrics[n] = (w + more, l)
    n = f.getBestCmap()[0x20]; w, l = f['hmtx'].metrics[n]; f['hmtx'].metrics[n] = (max(w, round(em * .25)), l)          # words of a narrow typeface would stick together
    f['head'].unitsPerEm = em
    who = f['name'].getDebugName(0); scale_upem(f, EM); q = EM / em
    return f, {k: round(v * q) for k, v in kern.items()}, who, lost

one, kerns, whos = None, {}, []
def add(f, kern, style):
    """its glyphs into the one file, under names of their own"""
    global one
    new = {n: '.notdef' if n == '.notdef' else f's{style}.{n}' for n in f.getGlyphOrder()}; cmap = f.getBestCmap()
    if one is None: one = f; glyphs, widths, one.order = {}, {}, ['.notdef']; one.all = (glyphs, widths, {}); glyphs['.notdef'] = f['glyf']['.notdef']; widths['.notdef'] = f['hmtx']['.notdef']
    glyphs, widths, chars = one.all
    for n in f.getGlyphOrder():
        if n == '.notdef': continue
        g = f['glyf'][n]
        if g.isComposite():
            for c in g.components: c.glyphName = new[c.glyphName]
        glyphs[new[n]] = g; widths[new[n]] = f['hmtx'][n]; one.order.append(new[n])
    for i, c in enumerate(CHARS):
        if c in cmap: chars[0xe000 + style * STEP + i] = new[cmap[c]]
    for (a, b), v in kern.items(): kerns[new[a], new[b]] = v

for k, (l, (n, axes, space, small)) in enumerate(sorted(FONTS.items())):
    for j, (ax, sp) in enumerate(((axes, space), (axes if small is None else small, max(space, 0)))):
        f, kern, who, lost = make(f'{sys.argv[1]}/{n}.ttf', ax, sp); add(f, kern, 2 * k + j)
        if who not in whos: whos.append(who)
        print(l, 'small' if j else 'large', n, len(kern), 'pairs', 'without ' + ' '.join(lost) if lost else '')
glyphs, widths, chars = one.all; order = one.order
one.setGlyphOrder(order); one['glyf'].glyphs = glyphs; one['glyf'].glyphOrder = order; one['hmtx'].metrics = widths
from fontTools.ttLib.tables._c_m_a_p import CmapSubtable
t = CmapSubtable.newSubtable(4); t.platformID, t.platEncID, t.language, t.cmap = 3, 1, 0, dict(chars); one['cmap'].tables = [t]
k = KernTable_format_0(); k.coverage = 1; k.version = 0; k.tupleIndex = None; k.apple = False; k.kernTable = kerns; t = newTable('kern'); t.version = 0; t.kernTables = [k]; one['kern'] = t
if len(kerns) > 10900: raise SystemExit(f'{len(kerns)} pairs do not fit')
one['hhea'].ascent, one['hhea'].descent, one['hhea'].lineGap = 950, -300, 0; one['post'].formatType = 3.0
# changed typefaces have a name of their own; the copyrights and the licence stay in the file
one['name'].setName('; '.join(whos), 0, 3, 1, 0x409)
for i, s in ((1, 'Own menus'), (2, 'Regular'), (4, 'Own menus'), (6, 'OwnMenus')): one['name'].setName(s, i, 3, 1, 0x409)
one['head'].modified = one['head'].created; one.recalcTimestamp = False
out = os.path.dirname(os.path.abspath(__file__)) + '/fonts/fonts.ttf'; one.save(out); print(os.path.getsize(out), 'bytes', len(order), 'glyphs', len(kerns), 'pairs')
