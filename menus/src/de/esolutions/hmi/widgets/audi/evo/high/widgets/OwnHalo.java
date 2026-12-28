package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
/** Halo: a ring of light on a wet floor with the car before it. The bright part of the ring moves with the knob, and with it the light on the car (seven pictures,
 *  one fades into the next), all in the function's colour. Around a cover it is only the ring; there the bright part shows how far the piece has played. */
final class OwnHalo {
    /** x, y, radius, where it meets the floor (0: no floor); the cars stand there in web/js/menus.js */
    static final float[] MENU = { OwnScreen.MID, 196, 180, 336 }, PAGE = { OwnScreen.of(762, 588), OwnScreen.of(204, 212), OwnScreen.of(150, 132), 318 }, COVER = { OwnScreen.of(768, 598), 214, OwnScreen.of(166, 146), 0 }, CAR = { OwnScreen.of(640, 610), OwnScreen.of(204, 216), OwnScreen.of(172, 160), 336 };
    private static final int BEAMS = 7; private static final float R = 180f, HALF = 256f;
    private final EALManager m; private final Object owner; private final IWrappedNode3D root, wet; private final float x, y, r, floor; private final String name;
    private final Ring up, down; private final IWrappedNode3DImage glow, pool, dark, fade; private final IWrappedNode3DImage[] beams = new IWrappedNode3DImage[BEAMS]; private IWrappedNode3DImage car, black; private int color = 1;
    /** the ring itself, faint, and its bright part, which turns round the middle */
    private final class Ring {
        final IWrappedNode3D in, turn; final IWrappedNode3DImage ring, light, hot;
        Ring(IWrappedNode3D parent, int index, float cx, float cy) {
            in = node(parent, index); in.setPosition(cx, cy, 0f); ring = image(in, "ring.png", 0); turn = node(in, 1); light = image(turn, "light_ring.png", 0); hot = image(turn, "hot.png", 1);
            place(ring); place(light); place(hot); ring.setOpacity(.2f);
        }
        private void place(IWrappedNode3DImage n) { n.setScale(r / R, r / R, 1f); n.setPosition(-HALF * r / R, -HALF * r / R, 0f); }
        void drop() { m.destroy(hot); m.destroy(light); m.destroy(ring); m.destroy(turn); m.destroy(in); }
    }
    OwnHalo(EALManager m, IWrappedNode3D parent, int index, String name, float[] at, Object owner) {
        this.m = m; this.owner = owner; this.name = name; x = at[0]; y = at[1]; r = at[2]; floor = at[3]; root = node(parent, index);
        float side = name == null ? OwnScreen.WIDE : 0f; // behind the 3D car it moves with the page: larger than the screen, so no edge is seen
        if (floor > 0f) { /* a cover lies below its ring */ black = image(root, "white.png", 0); black.setModulateColor(EALManager.createColorCode(0xff000000)); OwnPage.size(black, OwnScreen.WIDE + 2f * side, 480f + 2f * side); black.setPosition(-side, -side, 0f); }
        glow = image(root, "glow.png", 1); up = new Ring(root, 2, x, y);
        if (floor > 0f) {
            dark = image(root, "white.png", 3); dark.setModulateColor(EALManager.createColorCode(0xff000000)); OwnPage.size(dark, OwnScreen.WIDE + 2f * side, 480f - floor + side); dark.setPosition(-side, floor, 0f);
            wet = m.createNode3D(root, "own_wet", OwnScreen.WIDE, 480f - floor, 4); if (wet == null) throw new IllegalStateException("no floor"); wet.setClipping(true); wet.setPosition(0f, floor, 0f); wet.setOpacity(.5f);
            pool = image(wet, "glow.png", 0); down = new Ring(wet, 1, x, floor - y); fade = image(root, "fade.png", 5); OwnPage.size(fade, OwnScreen.WIDE, 480f - floor); fade.setPosition(0f, floor, 0f);
        } else { dark = null; wet = null; pool = null; down = null; fade = null; }
        if (name != null) { car = image(root, name + "_car.png", 6); at(car, name + "_car"); }
        OwnTheme.say("halo " + name);
    }
    private IWrappedNode3D node(IWrappedNode3D in, int index) { IWrappedNode3D n = m.createNode3D(in, "own_halo", OwnScreen.WIDE, 480f, index); if (n == null) throw new IllegalStateException("no halo node"); return n; }
    private IWrappedNode3DImage image(IWrappedNode3D in, String file, int index) { return OwnList.image(m, in, file, HMIImage.PIXEL_FORMAT_RGBA8888, index, owner); }
    private static void at(IWrappedNode3DImage n, String name) { int[] p = OwnLamps.at(name); n.setPosition(p[0], p[1], 0f); }
    /** a: where the light is, 0 right, 90 top, 180 left; c: its colour; open: 0 to 1 while the page comes, the light runs to its place */
    void set(float a, int c, float open) {
        float b = a + 150f * (1f - open) * (1f - open); double t = Math.toRadians(b); float lx = x + r * (float) Math.cos(t), ly = y - r * (float) Math.sin(t), w = r * 3.6f, h = r * 2.7f;
        up.turn.setRotationZ(b - 90f); OwnPage.size(glow, w, h); glow.setPosition(lx * .6f + x * .4f - w / 2f, ly * .6f + y * .4f - h / 2f, 0f); glow.setOpacity(.5f * open);
        if (down != null) { down.turn.setRotationZ(-90f - b); OwnPage.size(pool, w, h); pool.setPosition(lx * .6f + x * .4f - w / 2f, floor - (ly * .6f + y * .4f) - h / 2f, 0f); pool.setOpacity(.5f * open); }
        if (name != null) {
            float k = Math.max(0f, Math.min(1f, (180f - a) / 180f)) * (BEAMS - 1);
            for (int i = 0; i < BEAMS; i++) {
                float near = Math.max(0f, 1f - Math.abs(i - k)) * open; if (near > .01f && beams[i] == null) { beams[i] = image(root, name + "_beam" + (i + 1) + ".png", 7); at(beams[i], name + "_beam" + (i + 1)); beams[i].setModulateColor(EALManager.createColorCode(color)); }
                if (beams[i] != null) { beams[i].setVisible(near > .01f); beams[i].setOpacity(near); }
            }
        }
        if (c == color) return; color = c; int q = EALManager.createColorCode(c); glow.setModulateColor(q); tint(up, q); if (down != null) { pool.setModulateColor(q); tint(down, q); }
        for (int i = 0; i < BEAMS; i++) if (beams[i] != null) beams[i].setModulateColor(q);
    }
    private static void tint(Ring g, int q) { g.ring.setModulateColor(q); g.light.setModulateColor(q); }
    /** from one colour to the next */
    static int mix(int a, int b, float f) { int o = 0; for (int s = 0; s < 32; s += 8) { int p = a >>> s & 255, q = b >>> s & 255; o |= Math.round(p + (q - p) * f) << s; } return o; }
    /** with the page: how large, where, how much of it is seen */
    void follow(float s, float dx, float dy, float seen) { root.setScale(s, s, 1f); root.setPosition(dx, dy, 0f); root.setOpacity(seen); }
    void show(boolean b) { root.setVisible(b); }
    void drop() { for (int i = 0; i < BEAMS; i++) m.destroy(beams[i]); m.destroy(car); up.drop(); if (down != null) { down.drop(); m.destroy(pool); m.destroy(wet); m.destroy(dark); m.destroy(fade); } m.destroy(glow); m.destroy(black); m.destroy(root); }
}
