#!/usr/bin/env python3
"""The small pictures of the page of gauges (OwnGaugePage.java has the same numbers) -> menus/pictures/gauge_*.png.  usage: menus/gauges.py   (needs Pillow)
All white, the MMI gives them their colour. Drawn four times as large and made small, so the edges are smooth."""
import math, os
from PIL import Image, ImageChops, ImageDraw, ImageFilter
Q, OUT = 4, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'pictures')
SIDE, R, SWEEP = 440, 172, 130            # the ring's picture, its radius, how far it goes to each side of the top
def layer(w=SIDE, h=SIDE):
    m = Image.new('L', (w * Q, h * Q)); return m, ImageDraw.Draw(m)
def small(m): return m.resize((m.width // Q, m.height // Q), Image.LANCZOS)
def save(name, alpha):
    o = Image.new('RGBA', alpha.size, (255, 255, 255, 0)); o.putalpha(alpha); o.save(os.path.join(OUT, name + '.png'), optimize=True)
def at(r, a): t = math.radians(a - 90); return SIDE / 2 * Q + r * Q * math.cos(t), SIDE / 2 * Q + r * Q * math.sin(t)
def arc(d, r, a, b, w, v, round_=True):
    d.arc([(SIDE / 2 - r - w / 2) * Q, (SIDE / 2 - r - w / 2) * Q, (SIDE / 2 + r + w / 2) * Q, (SIDE / 2 + r + w / 2) * Q], a - 90, b - 90, fill=v, width=int(w * Q))
    if round_:
        for e in (a, b): x, y = at(r, e); d.ellipse([x - w * Q / 2, y - w * Q / 2, x + w * Q / 2, y + w * Q / 2], fill=v)
# the dial: the ring that is not lit yet, and its marks
m, d = layer(); arc(d, R, -SWEEP, SWEEP, 7, 46)
for i in range(9): a = -SWEEP + 2 * SWEEP * i / 8; d.line([at(R - 14, a), at(R - (20 if i % 2 else 27), a)], fill=130 if i % 2 else 215, width=2 * Q)
save('gauge_dial', small(m))
# its lit part: a piece from -SWEEP to the top, with its light round it; OwnGaugePage turns it to its place
m, d = layer(); arc(d, R, -SWEEP, 0, 7, 255); core = small(m)
m, d = layer(); arc(d, R, -SWEEP, 0, 12, 255, False); soft = small(m)
glow = ImageChops.add(soft.filter(ImageFilter.GaussianBlur(5)).point(lambda v: int(v * .5)), soft.filter(ImageFilter.GaussianBlur(13)).point(lambda v: int(v * .55)))
save('gauge_arc', ImageChops.lighter(core, glow))
# covers the gap at the bottom, where the lit piece may reach into
m, d = layer(); arc(d, R, SWEEP + 1.6, 360 - SWEEP - 1.6, 52, 255, False); save('gauge_gap', small(m).filter(ImageFilter.GaussianBlur(1)))
# the highest value: a short stroke across the ring, at the top
m, d = layer(24, 24); d.rounded_rectangle([10 * Q, 3 * Q, 14 * Q, 21 * Q], 2 * Q, fill=255); save('gauge_most', small(m))
# the forces: three circles and a cross, 185 the largest
m, d = layer(376, 376); c = 188 * Q
for r, v, w in ((185, 74, 2), (123.3, 40, 1.3), (61.7, 40, 1.3)): d.ellipse([c - r * Q, c - r * Q, c + r * Q, c + r * Q], outline=v, width=int(w * Q))
d.line([3 * Q, c, 373 * Q, c], fill=34, width=Q + 1); d.line([c, 3 * Q, c, 373 * Q], fill=34, width=Q + 1); save('gauge_forces', small(m))
# the shift lights: one that is lit, with its light round it, and one that is not
m, d = layer(58, 37); d.rounded_rectangle([14 * Q, 14 * Q, 44 * Q - 1, 23 * Q - 1], 4.5 * Q, fill=255); core = small(m); save('gauge_lamp', ImageChops.lighter(core, core.filter(ImageFilter.GaussianBlur(5)).point(lambda v: min(255, int(v * .9)))))
m, d = layer(30, 9); d.rounded_rectangle([0, 0, 30 * Q - 1, 9 * Q - 1], 4.5 * Q, fill=255); save('gauge_off', small(m))
m, d = layer(24, 24); d.ellipse([2 * Q, 2 * Q, 22 * Q, 22 * Q], fill=255); save('gauge_ball', small(m))
# the curve: a piece of line with soft edges, and the light below it
m = Image.new('L', (8, 8))
for y, v in enumerate((0, 90, 255, 255, 255, 255, 90, 0)):
    for x in range(8): m.putpixel((x, y), v)
save('gauge_line', m)
# below the curve: even, with a slope on top up or down to the next value; over all of it lies one shade that gets black towards the bottom
save('gauge_fill', Image.new('L', (4, 128), 130))
m = Image.new('L', (256, 256)); ImageDraw.Draw(m).polygon([(0, 255), (255, 0), (255, 255)], fill=130); m = m.resize((64, 64), Image.LANCZOS)
save('gauge_up', m); save('gauge_down', m.transpose(Image.FLIP_LEFT_RIGHT))
m = Image.new('L', (4, 128))
for y in range(128):
    for x in range(4): m.putpixel((x, y), int(238 * (y / 127) ** .8))
save('gauge_shade', m)
