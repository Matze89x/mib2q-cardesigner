package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import java.util.*;
/** The lit lamps over the pictures that show the car, switched as the car's own (OwnLights). lamps.txt says which there are and where they lie in their
 *  picture: DESIGN_PICTURE_LAMP=x y, a line for each (web/js/menus.js draws and places them), with a third number if the lamp fills: 1 to the right, -1 to the left. */
abstract class OwnLamps implements OwnLights.View {
    /** dark: takes the light out of the headlight in the picture while no beam is on; out: the same for the rear lamps while neither they nor the brakes are lit; tail: the daytime running lights and the tail lamps; low and high: the beams; brake; reverse: the reversing lights; left and right: lit while it flashes; left_off: what is dark all the time it indicates, left_dim: the same while a beam is on; left1 to left6: Horizon's steps */
    private static final int TAIL = 0, BRAKE = 1, FLASH = 2, OFF = 3, STEP = 4, LOW = 5, HIGH = 6, DARK = 7, DIM = 8, BACK = 9, OUT = 10; private static Properties places;
    private static final class Lamp { IWrappedNode3DImage n; IWrappedNode3D window; int what, step, fill; boolean right; float x, y, w, h; IWrappedNode3D in; int s; float lo = -9999f, hi = 9999f; }
    private final EALManager m; private final Object owner; private final List lamps = new ArrayList(); private String now = "";
    OwnLamps(EALManager m, Object owner) { this.m = m; this.owner = owner; }
    /** is the page on the screen? */
    abstract boolean seen(); abstract AbstractWidgetController page();
    private static synchronized Properties places() {
        if (places == null) { Properties p = new Properties(); try { java.io.FileInputStream f = new java.io.FileInputStream(OwnTheme.DIR + "lamps.txt"); try { p.load(f); } finally { f.close(); } } catch (java.io.IOException e) { OwnTheme.say("no lamps: " + e); } places = p; }
        return places;
    }
    /** the lamps of the picture of that name, over `in`, where that picture lies at dx, dy */
    void add(IWrappedNode3D in, String picture, int index, float dx, float dy) { for (int i = 0; i < 4; i++) add(i, in, picture, index, dx, dy); }
    /** a quarter of them: loading all takes the MMI a moment */
    void add(int part, IWrappedNode3D in, String picture, int index, float dx, float dy) {
        if (part == 0) { one(in, picture + "_dark", index, dx, dy, DARK, false, 0); one(in, picture + "_out", index, dx, dy, OUT, false, 0); one(in, picture + "_tail", index, dx, dy, TAIL, false, 0); one(in, picture + "_tail2", index, dx, dy, TAIL, false, 0); one(in, picture + "_low", index, dx, dy, LOW, false, 0); }
        else if (part == 1) { one(in, picture + "_high", index, dx, dy, HIGH, false, 0); one(in, picture + "_brake", index, dx, dy, BRAKE, false, 0); one(in, picture + "_brake2", index, dx, dy, BRAKE, false, 0); one(in, picture + "_reverse", index + 1, dx, dy, BACK, false, 0); }
        else {
            int k = part - 2; String side = picture + (k == 0 ? "_left" : "_right"); one(in, side + "_off", index, dx, dy, OFF, k == 1, 0); one(in, side + "_off2", index, dx, dy, OFF, k == 1, 0); one(in, side + "_dim", index, dx, dy, DIM, k == 1, 0); one(in, side, index + 1, dx, dy, FLASH, k == 1, 0);
            if (place(side + OwnLights.STEPS) == null) one(in, side + "2", index + 1, dx, dy, FLASH, k == 1, 0); else for (int i = 1; i <= OwnLights.STEPS; i++) one(in, side + i, index + 1, dx, dy, STEP, k == 1, i);
        }
    }
    /** are there any for that picture in this design? */
    static boolean has(String picture) { return place(picture + "_tail") != null; }
    /** where a picture of this design lies */
    static int[] at(String name) { String s = place(name); if (s == null) throw new IllegalStateException("no place for " + name); StringTokenizer t = new StringTokenizer(s); return new int[] { Integer.parseInt(t.nextToken()), Integer.parseInt(t.nextToken()) }; }
    /** how wide the MMI's screen is: 1024, the A3's 800 (a line of its own in lamps.txt) */
    static int screen() { return Integer.parseInt(places().getProperty("screen", "1024").trim()); }
    private static String place(String name) { return places().getProperty(OwnTheme.NAMES[OwnTheme.now()] + "_" + name, places().getProperty(name)); }
    /** the name of the lamps on one of the MMI's pages with the 3D car, the same in every design; null: none are seen there */
    static String page(String name) { return places().getProperty("page_" + name); }
    private void one(IWrappedNode3D in, String name, int index, float dx, float dy, int what, boolean right, int step) {
        String s = place(name); if (s == null) return; StringTokenizer t = new StringTokenizer(s); Lamp l = new Lamp(); l.in = in; l.what = what; l.right = right; l.step = step; l.x = Integer.parseInt(t.nextToken()) + dx; l.y = Integer.parseInt(t.nextToken()) + dy; l.fill = t.hasMoreTokens() ? Integer.parseInt(t.nextToken()) : 0;
        if (l.fill != 0) { l.window = m.createNode3D(in, "own_window", 1f, 1f, index); if (l.window == null) throw new IllegalStateException("no window"); l.window.setClipping(true); }
        l.n = OwnList.image(m, l.window != null ? l.window : in, name + ".png", HMIImage.PIXEL_FORMAT_RGBA8888, l.window != null ? 0 : index, owner); l.w = l.n.getUnscaledWidth(); l.h = l.n.getUnscaledHeight();
        if (l.window == null) l.n.setPosition(l.x, l.y, 0f); lamps.add(l); set(l, true, false, false, false, false, 0, 0);
    }
    private static void set(Lamp l, boolean tail, boolean low, boolean high, boolean brake, boolean back, int left, int right) {
        int s = l.right ? right : left; boolean on = l.what == DARK ? !low && !high : l.what == OUT ? !tail && !brake : l.what == TAIL ? tail : l.what == LOW ? low : l.what == HIGH ? high : l.what == BRAKE ? brake : l.what == BACK ? back : l.what == OFF ? s != 0 && !low && !high : l.what == DIM ? s != 0 && (low || high) : l.what == STEP ? s == l.step : s > 0;
        l.s = on ? s : 0; if (l.window != null) on = window(l); l.n.setVisible(on);
    }
    /** the part of the lamp that is lit so far, as far as its picture is seen */
    private static boolean window(Lamp l) {
        float w = l.w * l.s / OwnLights.STEPS, a = Math.max(l.lo, l.x + (l.fill > 0 ? 0f : l.w - w)), b = Math.min(l.hi, l.x + (l.fill > 0 ? w : l.w)); boolean on = l.s > 0 && b > a; l.window.setVisible(on);
        if (on) { l.window.setSize(b - a, l.h); l.window.setPosition(a, l.y, 0f); l.n.setPosition(l.x - a, 0f, 0f); } return on;
    }
    /** only this part of the picture is seen: a window inside another one is not cut by it */
    void limit(IWrappedNode3D in, float lo, float hi) {
        for (int i = 0; i < lamps.size(); i++) { Lamp l = (Lamp) lamps.get(i); if (l.in == in && l.window != null && (l.lo != lo || l.hi != hi)) { l.lo = lo; l.hi = hi; l.n.setVisible(window(l)); } }
    }
    void show() { if (!lamps.isEmpty()) OwnLights.show(this); }
    /** OwnLights asks, in the drawing thread; false = not on the screen, ask again when it is */
    public boolean lights(boolean tail, boolean low, boolean high, boolean brake, boolean back, int left, int right) {
        if (lamps.isEmpty() || !seen()) { OwnLights.hide(this); return false; }
        String to = tail + " " + low + " " + high + " " + brake + " " + back + " " + left + " " + right + " " + lamps.size(); if (to.equals(now)) return true;
        now = to; for (int i = 0; i < lamps.size(); i++) set((Lamp) lamps.get(i), tail, low, high, brake, back, left, right);
        page().setCompositesDirty(true); page().triggerRepaint(); return true;
    }
    void drop() { OwnLights.hide(this); for (int i = 0; i < lamps.size(); i++) { Lamp l = (Lamp) lamps.get(i); m.destroy(l.n); m.destroy(l.window); } lamps.clear(); }
}
