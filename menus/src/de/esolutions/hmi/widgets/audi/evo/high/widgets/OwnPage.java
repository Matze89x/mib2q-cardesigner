package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.OwnRows;
import java.io.File;
import java.util.*;
/** Every page's list, in all designs at the same place and with the same behaviour: at the left, the chosen line large in the middle, its value below it,
 *  the others small above and below, switches beside their names. At the right the car, or what the MMI shows there.
 *  A design has its own picture in the settings (page_11.png) and its own way to mark the chosen line:
 *  Front: a bar at the edge. Silhouette: a line across the screen, which the car stands on. Horizon: a light on the road below the word.
 *  Wheel: the knob's scale at the edge, the lines lie on an arc. Night: only the chosen line is bright, with a line below it.
 *  Letters: larger, in the page's colour. Strips: a lit band. Stage: a short bar, the words smaller. Scan: an upright cut of light beside the words. Tunnel: a frame of light round the line. Above: the light of a headlight on it. Halo: a ray of light below the word, to the car or the ring around the station's picture. */
public class OwnPage {
    private static final int FRONT = 1, LINE = 2, ROAD = 3, WHEEL = 4, NIGHT = 5, LETTERS = 6, STRIPS = 7, STAGE = 8, HALO = 9, SCAN = 10, TUNNEL = 11, ABOVE = 12, SMALL = 26; private static final float WIDE = OwnScreen.of(440f, 325f), MOST = OwnScreen.of(400f, 300f), UNDER = 278; static final float LEFT = 68; /* the sign of the left menu stands before it */
    private static final float[] SEEN = { 1f, .7f, .45f, .25f, 0f }, SEEN_NIGHT = { 1f, .42f, .26f, .14f, 0f };
    public final int made = OwnTheme.now(); private final int full; private final boolean below;
    private final EALManager m; private final IWrappedNode3D root; private final Object owner; private IWrappedNode3DImage back, bar, line, glow, key; private final IWrappedNode3DImage track, fill;
    private IWrappedNode3DText more; private String said; private final IWrappedFont like; private final Map rows = new HashMap(); private int color; private final OwnLamps lamps; private final AbstractWidgetController page;
    private static class Row { IWrappedNode3DText small, big; IWrappedNode3DImage dot; final IWrappedNode3DImage[] sw = new IWrappedNode3DImage[2]; String text; float w, s; }
    public OwnPage(EALManager m, IWrappedNode3D parent, IWrappedFont font, int screen, Object owner, final AbstractWidgetController page) {
        this.page = page;        this.m = m; this.owner = owner; root = m.createNode3D(parent, "own_big", OwnScreen.WIDE, 480f, 42); /* over the station's picture (OwnPlayer) */ if (root == null) throw new IllegalStateException("no page node");
        full = made == LETTERS ? 84 : made == STAGE ? 48 : 60; like = font; below = made == LINE || made == ROAD || made == NIGHT || made == HALO || made == SCAN;
        lamps = new OwnLamps(m, owner) { boolean seen() { return page.shouldRender() && root.isVisible(); } AbstractWidgetController page() { return page; } };
        if (screen / 100000 == 11 && new File(OwnTheme.file("page_11.png")).exists()) { back = OwnList.image(m, root, "page_11.png", HMIImage.PIXEL_FORMAT_RGB888, 0, owner); lamps.add(root, made == ROAD ? "lamp" : "page_11", 1, made == ROAD ? OwnScreen.of(256f, 200f) : 0f, 0f); }
        if (made == HALO && screen / 100000 == 11) { halo = new OwnHalo(m, root, 1, "page", OwnHalo.PAGE, owner); lamps.add(root, "page_11", 2, 0f, 0f); }
        kind = screen / 100000;
        if (made == HALO && screen == 600044) { // drive select: over the MMI's background (0), behind its 3D car (110)
            layer = m.createLayer("own_ring", 105, OwnLamps.screen(), 480); if (layer == null) throw new IllegalStateException("no layer"); behind = this; halo = new OwnHalo(m, layer.getNode(), 0, null, OwnHalo.CAR, owner);
        }
        if (made == LINE) { line = image("rule.png", 1); size(line, 1500f, 2f); line.setPosition(-440f, UNDER + 1f, 0f); line.setOpacity(.35f); }
        if (made == ROAD || made == STRIPS || made >= HALO) glow = image(made == ROAD || made == HALO ? "light.png" : made == TUNNEL ? "round.png" : made == ABOVE ? "cone.png" : made == SCAN ? "i_glow.png" : "glow.png", 1);
        if (made == WHEEL) bar = image("arc_page.png", 2); else if (made != LETTERS && made != TUNNEL) bar = image(made == HALO ? "ray.png" : "white.png", 2);
        track = image("white.png", 2); fill = image("white.png", 3);
        OwnTheme.say("big page " + screen + (back == null ? "" : " with picture"));
    }
    private IWrappedNode3DImage image(String name, int index) { return OwnList.image(m, root, name, HMIImage.PIXEL_FORMAT_RGBA8888, index, owner); }
    private IWrappedLayer layer; /** the ring behind the MMI's 3D car goes with its page */
    public void ring(boolean b) { if (layer == null) return; if (b) b = follow(); layer.getMainNode().setVisible(b); layer.getNode().setVisible(b); layer.getViewport().setVisible(b); }
    private static OwnPage behind;
    /** the MMI moves, zooms and darkens the car when a page comes or something slides in beside it: the ring does the same. False: there is no car just now */
    private boolean follow() {
        try {
            Car3DResourceHandler car = m.getCar3DResourceHandler(); if (car == null || !car.isVisible() || car.getMode() != 1) return false;
            float seen = OwnCar.num(car, "opacity") * OwnCar.num(car, "skinOpacity"), s = OwnCar.num(car, "scale");
            halo.follow(s, OwnCar.num(car, "transX") + OwnCar.num(car, "smallStageTransXDS"), OwnCar.num(car, "transY") + OwnCar.num(car, "smallStageTransYDS"), seen); return seen > .01f;
        } catch (Exception e) { OwnTheme.say("the ring stays: " + e); return true; }
    }
    /** the car has changed */
    static void moved() { OwnPage p = behind; if (p != null && p.layer != null) p.ring(p.page.shouldRender() && p.root.isVisible()); }
    private final int kind; private OwnHalo halo; /** the light on the settings' car swings to and fro with the list, however long that is */
    private static float swing(float here) { float t = (here * 24f) % 300f; if (t < 0f) t += 300f; return 165f - (t > 150f ? 300f - t : t); }
    private boolean options; private int of = -1; private String value; private float slider = -1f; /* the value below the chosen line, and which line it is of */
    /** while the title comes in front of the list */
    public void fade(float f) { root.setVisible(f > .01f); root.setOpacity(f); ring(f > .01f); if (key != null) { key.setVisible(options && f > .01f); key.setOpacity(f); } }
    public void draw(OwnRows r, float x, float y, int c) {
        root.setVisible(true); root.setOpacity(1f); root.setPosition(-x, -y, 0f); lamps.show();
        if (c != color) { color = c; int k = EALManager.createColorCode(c); if (bar != null) bar.setModulateColor(k); if (glow != null) glow.setModulateColor(k); }
        if (halo != null) halo.set(swing(r.here), c, 1f); ring(page.shouldRender());
        for (Iterator i = rows.entrySet().iterator(); i.hasNext();) { // a list may have thousands of lines: only those near the chosen one are kept
            Map.Entry e = (Map.Entry) i.next(); Row o = (Row) e.getValue(); if (!r.text.containsKey(e.getKey())) { gone(o); i.remove(); continue; } hide(o); }
        if (of < 0 || Math.abs(r.here - r.focus) < .25f || Math.abs(r.here - of) >= .25f) { of = r.focus; value = r.more; slider = r.slider; } // turning: the old line keeps its value until it has left
        boolean slide = slider >= 0f; float still = Math.max(0f, 1f - 4f * Math.abs(r.here - of)), two = value != null || slide ? still : 0f, wide = 0f;
        for (Iterator i = r.text.entrySet().iterator(); i.hasNext();) { Map.Entry e = (Map.Entry) i.next(); Integer at = (Integer) e.getKey(); Row o = row(at, (String) e.getValue()); float w = put(o, at, r, two), near = Math.max(0f, 1f - Math.abs(at.intValue() - r.here)); wide += w * near; }
        mark(wide, two, slide ? 1f - still : 1f);
        track.setVisible(slide); fill.setVisible(slide);
        if (slide) { float at = below ? UNDER + 13f : 270f; float run = OwnScreen.of(340f, 235f); size(track, run, 5f); size(fill, Math.max(1f, run * slider), 5f); track.setPosition(LEFT, at, 0f); fill.setPosition(LEFT, at, 0f); track.setOpacity(.25f * still); fill.setOpacity(still); }
        String s = slide ? Math.round(slider * 100f) + " %" : value;
        if (s != null && !s.equals(said)) { said = s; IWrappedFont small = OwnFont.of(SMALL, s, like); s = OwnPlayer.cut(m, s, small, WIDE); if (more == null) more = OwnFont.text(m, root, "own_more", s, small, 4); else OwnFont.set(more, s, small); }
        if (more != null) { more.setVisible(s != null); more.setOpacity(.75f * still); more.setColor(EALManager.createColorCode(-1)); more.setPosition(slide ? LEFT + OwnScreen.of(356f, 249f) : LEFT, slide ? (below ? UNDER + 25f : 282f) : below ? UNDER + 32f : 288f, 0f); }
        if (key == null && r.options) key = OwnList.image(m, root.getParent(), "more.png", HMIImage.PIXEL_FORMAT_RGBA8888, 43, owner);
        options = r.options; if (key != null) { key.setPosition(OwnScreen.WIDE - 20f - key.getUnscaledWidth() - x, 240f - key.getUnscaledHeight() / 2f - y, 0f); key.setOpacity(1f); key.setVisible(options); key.setModulateColor(EALManager.createColorCode(color)); }
    }
    /** how the design marks the chosen line; wide: its words, two: 1 if there is something below them, seen: less while a slider stands in the same place */
    private void mark(float wide, float two, float seen) {
        if (made == FRONT || made == STAGE) { float h = (made == STAGE ? 56f : 84f) + 28f * two; size(bar, made == STAGE ? 5f : 6f, h); bar.setPosition(0f, 240f - h / 2f, 0f); }
        else if (made == WHEEL) bar.setPosition(-12f, 240f - bar.getUnscaledHeight() / 2f, 0f); /* its long marks end before the sign of the left menu */
        else if (made == SCAN) { size(bar, 2f, 300f); bar.setPosition(LEFT - 26f, 104f, 0f); bar.setOpacity(.85f); size(glow, 150f, 420f); glow.setPosition(LEFT - 100f, 44f, 0f); glow.setOpacity(.5f); }
        else if (made == TUNNEL) { glow.setPosition(LEFT - 46f, 170f - 8f * two, 0f); size(glow, OwnScreen.of(520f, 392f), 128f + 34f * two); } /* a frame of light round it */
        else if (made == ABOVE) { float h = 48f + 28f * two; size(bar, 4f, h); bar.setPosition(LEFT - 24f, 240f - h / 2f, 0f); size(glow, OwnScreen.of(620f, 484f), 210f); glow.setPosition(0f, 135f, 0f); glow.setOpacity(.8f); }
        else if (made == STRIPS) { float h = 100f + 28f * two; size(bar, 4f, h); bar.setPosition(0f, 240f - h / 2f, 0f); size(glow, OwnScreen.of(620f, 484f), h); glow.setPosition(0f, 240f - h / 2f, 0f); glow.setOpacity(.6f); }
        else if (made == HALO) { float to = halo != null && layer == null ? OwnScreen.of(545f, 400f) : kind == 1 ? OwnScreen.of(626f, 470f) : 0f; if (to > 0f) { size(bar, to - 36f, 24f); bar.setPosition(36f, UNDER - 11f, 0f); } else { size(bar, -(wide + 150f), 24f); bar.setPosition(wide + 150f, UNDER - 11f, 0f); } bar.setOpacity(seen); size(glow, wide + 200f, 90f); glow.setPosition(LEFT - 100f, UNDER - 60f, 0f); glow.setOpacity(.3f * seen); }
        else if (below) {
            size(bar, Math.max(1f, wide), 3f); bar.setPosition(LEFT, UNDER, 0f); bar.setOpacity(seen);
            if (glow != null) { size(glow, wide + 160f, 60f); glow.setPosition(LEFT - 80f, UNDER - 26f, 0f); glow.setOpacity(.75f * seen); }
        }
    }
    static void size(IWrappedNode3DImage n, float w, float h) { n.setScale(w / n.getUnscaledWidth(), h / n.getUnscaledHeight(), 1f); }
    private static void hide(Row o) { o.small.setVisible(false); o.big.setVisible(false); o.dot.setVisible(false); for (int i = 0; i < 2; i++) if (o.sw[i] != null) o.sw[i].setVisible(false); }
    /** words that are too long are cut: small beside the chosen one, large as the chosen one */
    private Row row(Integer at, String text) {
        Row o = (Row) rows.get(at); if (o != null && text.equals(o.text)) return o;
        IWrappedFont small = OwnFont.of(SMALL, text, like), big = OwnFont.of(full, text, like); String low = OwnPlayer.cut(m, text, small, WIDE), high = OwnPlayer.cut(m, text, big, WIDE * full / 32f);
        if (o == null) { // unseen until it has its place: else it flashes in the upper left corner
            o = new Row(); o.small = OwnFont.text(m, root, "own_s", low, small, 4); o.big = OwnFont.text(m, root, "own_b", high, big, 4); o.dot = image("dot.png", 4); if (o.small == null || o.big == null) throw new IllegalStateException("no text"); hide(o); rows.put(at, o);
        } else { OwnFont.set(o.small, low, small); OwnFont.set(o.big, high, big); }
        o.text = text; o.w = OwnFont.width(m, high, big); o.s = OwnFont.width(m, low, small); return o;
    }
    private static float between(float[] v, float a) { if (a >= v.length - 1) return v[v.length - 1]; int k = (int) a; return v[k] + (v[k + 1] - v[k]) * (a - k); }
    private static float in(float v) { return Math.max(0f, Math.min(1f, v)); }
    /** a line in its place; returns how wide its words are */
    private float put(Row o, Integer at, OwnRows r, float two) {
        float d = at.intValue() - r.here, a = Math.abs(d), near = Math.max(0f, 1f - a); if (a >= SEEN.length - 1) return 0f; Integer check = (Integer) r.checks.get(at);
        float z = SMALL + (Math.min(full, full * ((made == LETTERS ? OwnScreen.of(330f, 270f) : made == FRONT ? OwnScreen.of(350f, 280f) : made == TUNNEL ? OwnScreen.of(384f, 288f) : MOST) - (check == null ? 0f : 40f)) / Math.max(1f, o.w)) - SMALL) * near, lift = below ? 0f : two, up = 180f - 14f * lift, first = 322f + 34f * two, mid = 240f + z * .35f - 15f * lift; // the middle: with a value below it a little higher
        if (below) mid = Math.min(mid, UNDER - 16f);
        float y = d < 0f ? (a < 1f ? mid + (up - mid) * a : up - 42f * (a - 1f)) : a < 1f ? mid + (first - mid) * a : first + 42f * (a - 1f), x = LEFT + (made == WHEEL ? 5f * a * a : 0f);
        float seen = between(made == NIGHT ? SEEN_NIGHT : SEEN, a) * in((y - 104f) / 20f) * in((434f - y) / 14f); if (r.off.containsKey(at)) seen *= .5f;
        boolean b = z > (SMALL + full) / 2f; IWrappedNode3DText n = b ? o.big : o.small; float q = z / (b ? full : SMALL), w = (b ? o.w : o.s) * q;
        n.setScale(q, q, 1f); n.setPosition(x, y, 0f); n.setOpacity(seen); n.setColor(EALManager.createColorCode(made == LETTERS && b && color != 0 ? color : -1)); n.setVisible(seen > .01f);
        if (at.intValue() == r.active) { size(o.dot, 12f, 12f); o.dot.setPosition(x + w + 14f, y - z * .36f - 6f, 0f); o.dot.setModulateColor(EALManager.createColorCode(color)); o.dot.setOpacity(seen); o.dot.setVisible(seen > .01f); }
        if (check != null) { // on or off, beside the name, on every line that has it
            int k = check.intValue(); if (o.sw[k] == null) o.sw[k] = image("switch" + k + ".png", 4);
            float h = 18f + 12f * near; size(o.sw[k], h * 150f / 78f, h); o.sw[k].setPosition(x + w + 18f, y - z * .36f - h / 2f, 0f); o.sw[k].setOpacity(seen); o.sw[k].setVisible(seen > .01f);
        }
        return w;
    }
    private void gone(Row o) { m.destroy(o.small); m.destroy(o.big); m.destroy(o.dot); m.destroy(o.sw[0]); m.destroy(o.sw[1]); }
    public void drop() { if (behind == this) behind = null; lamps.drop(); if (halo != null) halo.drop(); IWrappedLayer l = layer; layer = null; if (l != null) m.destroy(l); for (Iterator i = rows.values().iterator(); i.hasNext();) gone((Row) i.next()); rows.clear(); m.destroy(key); m.destroy(more); m.destroy(bar); m.destroy(line); m.destroy(glow); m.destroy(track); m.destroy(fill); m.destroy(back); m.destroy(root); }
}
