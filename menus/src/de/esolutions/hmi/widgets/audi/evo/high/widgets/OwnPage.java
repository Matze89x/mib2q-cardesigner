package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.OwnRows;
import java.io.File;
import java.util.*;
/** The pages in the themes' own layouts, the car's close-up behind if there is one for the page:
 *  Front (b): the chosen line very large, its value below it, the others small above and below.
 *  Silhouette (a): everything on one line across the screen, which is also the slider.
 *  Horizon (c): the lines come up the road from the vanishing point, the chosen one in front.
 *  Wheel (d): round the rim. Night (e): as Front, beside the car's lamps. Letters (f): the chosen line huge behind the car.
 *  Stage (h): the list always on the same height at the left, what it is about large at the right: the value, the station.
 *  Strips (g): bands across the car; stations and music as upright strips with the cover in the middle one. */
public class OwnPage {
    private static final int FRONT = 1, LINE = 2, ROAD = 3, WHEEL = 4, LETTERS = 6, STRIPS = 7, STAGE = 8, SMALL = 26; private static final float LEFT = 68;
    private static final float[] SEEN = { 1f, .7f, .45f, .25f, 0f }, SEEN_LINE = { 1f, .65f, .5f, .4f, .3f, .2f }, SEEN_ROAD = { 1f, .8f, .55f, .33f, 0f, 0f };
    private static final float[] ROAD_Y = { 352, 254, 196, 152, 120, 96 }, ROAD_Z = { 62, 38, 29, 24, 21, 19 };
    public final int made = OwnTheme.now();
    private final int kind = made == OwnTheme.NIGHT ? FRONT : made, full; private final boolean settings; private final boolean car; private final float line, words, roadX, mid;
    private final EALManager m; private final IWrappedNode3D root; private final Object owner; private IWrappedNode3DImage back, dark, bar, rule, track, fill; private IWrappedNode3DText more; private String said; private final boolean radio; private float moreW;
    private final IWrappedFont small, big; private final Map rows = new HashMap(); private int color;
    private static class Row { IWrappedNode3DText small, big; IWrappedNode3DImage dot, gap; IWrappedNode3DText huge; float hugeW; int hugeZ; String text; float w, s, x, z; }
    private IWrappedNode3D lit; private IWrappedNode3DImage bright, front; private boolean upright;
    public OwnPage(EALManager m, IWrappedNode3D parent, IWrappedFont font, int screen, Object owner) {
        this.m = m; this.owner = owner; root = m.createNode3D(parent, "own_big", 1024f, 480f, 40); if (root == null) throw new IllegalStateException("no page node");
        full = kind == LINE ? 46 : kind == ROAD ? 62 : kind == WHEEL ? 48 : kind == STRIPS ? 50 : kind == STAGE ? 46 : 60; small = new WrappedFont(SMALL, font.getFontGroup()); big = new WrappedFont(full, font.getFontGroup());
        settings = screen / 100000 == 11; radio = screen / 100000 == 1 || screen / 100000 == 2; line = settings ? 280f : 366f; words = settings ? 356f : 414f; car = screen == 600044; mid = kind == LINE && car ? 392f : 512f; roadX = settings ? 512f : car ? 212f : 290f;
        String p = "page_" + screen / 100000 + ".png";
        String own = part(settings, radio); if (own != null) p = own; else if (made >= OwnTheme.WHEEL) p = "none"; upright = kind == STRIPS && radio;
        if (new File(OwnTheme.file(p)).exists()) back = OwnList.image(m, root, p, HMIImage.PIXEL_FORMAT_RGB888, 0, owner);
        bar = OwnList.image(m, root, kind == FRONT ? "bar.png" : kind == WHEEL ? "arc_page.png" : "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2, owner);
        if (kind != FRONT) { rule = OwnList.image(m, root, "rule.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1, owner); }
        track = OwnList.image(m, root, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2, owner); fill = OwnList.image(m, root, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 3, owner);
        if (kind == FRONT) { bar.setPosition(0f, 198f, 0f); }
        if (kind == LINE) { rule.setScale(2f * mid / rule.getUnscaledWidth(), 2f / rule.getUnscaledHeight(), 1f); rule.setPosition(0f, line, 0f); rule.setOpacity(.4f); }
        if (kind == LINE && !settings) { dark = OwnList.image(m, root, "dark.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0, owner); dark.setScale(2f * mid / dark.getUnscaledWidth(), 130f / dark.getUnscaledHeight(), 1f); dark.setPosition(0f, 326f, 0f); }
        if (kind == ROAD) { float wide = car ? 340f : 420f; rule.setScale(wide / rule.getUnscaledWidth(), 4f / rule.getUnscaledHeight(), 1f); rule.setPosition(roadX - wide / 2f, 374f, 0f); }
        if (kind != FRONT) bar.setVisible(false);
        if (kind >= WHEEL) later();
        OwnTheme.say("big page " + screen + (back == null ? "" : " with picture"));
    }
    private boolean options; public void show(boolean b) { root.setVisible(b); if (key != null) key.setVisible(b && options); }
    /** while the title comes in front of the list */
    public void fade(float f) { root.setVisible(f > .01f); root.setOpacity(f); if (key != null) { key.setVisible(options && f > .01f); key.setOpacity(f); } }
    public void draw(OwnRows r, float x, float y, int c) {
        root.setVisible(true); root.setOpacity(1f); root.setPosition(-x, -y, 0f);
        if (c != color) { color = c; bar.setModulateColor(EALManager.createColorCode(c)); if (kind == STRIPS && bright != null && back == null) bright.setModulateColor(EALManager.createColorCode(c)); if (kind == ROAD) rule.setModulateColor(EALManager.createColorCode(c)); }
        for (Iterator i = rows.entrySet().iterator(); i.hasNext();) { // a list may have thousands of lines: only those near the chosen one are kept
            Map.Entry e = (Map.Entry) i.next(); Row o = (Row) e.getValue(); if (!r.text.containsKey(e.getKey())) { gone(o); i.remove(); continue; }
            o.small.setVisible(false); o.big.setVisible(false); o.dot.setVisible(false); if (o.huge != null) o.huge.setVisible(false); if (o.gap != null) o.gap.setVisible(false); }
        boolean slide = r.slider >= 0f || r.check >= 0; int here = Math.round(r.here); two = r.more != null || slide ? Math.max(0f, 1f - 4f * Math.abs(r.here - here)) : 0f;
        for (Iterator i = r.text.entrySet().iterator(); i.hasNext();) { Map.Entry e = (Map.Entry) i.next(); row((Integer) e.getKey(), (String) e.getValue(), r); }
        if (kind == LINE) across(r); if (kind == STRIPS) stack(r);
        for (Iterator i = r.text.keySet().iterator(); i.hasNext();) { Integer at = (Integer) i.next(); if (kind == FRONT) front(at, r); else if (kind == LINE) along(at, r, slide); else if (kind == ROAD) road(at, r); else if (kind == WHEEL) round(at, r); else if (kind == LETTERS) letters(at, r); else if (upright) strip(at, r); else if (kind == STRIPS) band(at, r); }
        float still = Math.max(0f, 1f - 4f * Math.abs(r.here - here)); Row o = (Row) rows.get(new Integer(here)); float mine = o == null ? 0f : wide(o, o.z);
        String s = r.more; if (r.slider >= 0f) s = Math.round(r.slider * 100f) + " %";
        if (kind == STAGE) { boolean set = value(r, still); if (back != null) back.setOpacity(set ? 0f : still); if (set) { s = null; slide = false; } under = (s != null || slide ? 40f : 0f) * still; for (Iterator i = r.text.keySet().iterator(); i.hasNext();) stage((Integer) i.next(), r); }
        if (kind == FRONT) { float h = 84f + 28f * two; bar.setScale(1f, h / bar.getUnscaledHeight(), 1f); bar.setPosition(0f, 240f - h / 2f, 0f); }
        slider(r, slide, still);
        if (s != null && !s.equals(said)) { said = s; s = OwnPlayer.cut(m, s, small, kind == LINE ? Math.min(760f, 2f * mid - 140f) : kind == LETTERS ? 320f : kind == WHEEL || upright ? 330f : kind == STAGE ? 350f : 440f); if (more == null) more = m.createText3D(root, "own_more", s, small, 4); else more.setText(s, small); moreW = m.getTextWidth(s, small); }
        if (key == null && r.options) key = image(root.getParent(), "more.png", HMIImage.PIXEL_FORMAT_RGBA8888, 42); options = r.options; if (key != null) { key.setPosition(1004f - key.getUnscaledWidth() - x, 240f - key.getUnscaledHeight() / 2f - y, 0f); key.setOpacity(1f); key.setVisible(options); key.setModulateColor(EALManager.createColorCode(color)); }
        if (more == null) return;
        more.setVisible(s != null); more.setOpacity(.75f * still); more.setColor(EALManager.createColorCode(-1)); more.setScale(1f, 1f, 1f);
        if (kind == FRONT) more.setPosition(slide ? LEFT + 356f : LEFT, 246f + (slide ? 36f : 42f), 0f);
        else if (kind == WHEEL) more.setPosition(ARC_X - (car ? ASIDE : 0f) - moreW, 240f + (slide ? 66f : 52f), 0f);
        else if (kind == STAGE) more.setPosition(slide && r.slider >= 0f ? LEFT + 356f : LEFT, slide ? 280f : 296f, 0f);
        else if (kind == LETTERS) more.setPosition(512f - moreW / 2f, slide ? 408f : 418f, 0f);
        else if (upright) more.setPosition(512f - moreW / 2f, 414f, 0f);
        else if (kind == STRIPS) more.setPosition(slide && r.slider >= 0f ? LEFT + 356f : LEFT, slide ? 278f : 280f, 0f);
        else if (kind == LINE) { if (settings) more.setPosition(mid - moreW / 2f, words + 42f, 0f); else more.setPosition(mid - moreW / 2f, line - 18f, 0f); }
        else if (radio) more.setPosition(roadX - moreW / 2f, ROAD_Y[0] + 54f, 0f);
        else more.setPosition(roadX + Math.max(mine / 2f + 26f, 0f), ROAD_Y[0], 0f);
    }
    /** Front: below the name. Silhouette: the line. Horizon: the light on the road. */
    private void slider(OwnRows r, boolean on, float still) {
        track.setVisible(on); fill.setVisible(on); if (kind == ROAD) rule.setVisible(!on); if (kind == LINE) { bar.setVisible(!on && r.active != Math.round(r.here)); size(bar, 120f, 4f); bar.setPosition(mid - 60f, line - 1f, 0f); }
        if (!on) return;
        float w = r.check >= 0 ? 72f : kind == FRONT ? 340f : kind == LINE ? 700f : 400f, f = r.check >= 0 ? r.check : r.slider;
        if ((kind == WHEEL || kind == LETTERS) && r.check < 0) w = 260f; if ((kind == STRIPS || kind == STAGE) && r.check < 0) w = 340f;
        float x = kind == WHEEL ? ARC_X - (car ? ASIDE : 0f) - w : kind == FRONT || kind == STRIPS || kind == STAGE ? LEFT : (kind == LINE ? mid : kind == LETTERS ? 512f : roadX) - w / 2f, y = kind == WHEEL ? 272f : kind == LETTERS ? 420f : kind == STRIPS || kind == STAGE ? 270f : kind == FRONT ? 270f : kind == LINE ? line - 2f : 374f;
        size(track, w, 5f); size(fill, Math.max(1f, w * f), 5f); track.setPosition(x, y, 0f); fill.setPosition(x, y, 0f); track.setOpacity(.25f * still); fill.setOpacity(still);
    }
    private static void size(IWrappedNode3DImage n, float w, float h) { n.setScale(w / n.getUnscaledWidth(), h / n.getUnscaledHeight(), 1f); }
    private void row(Integer at, String text, OwnRows r) {
        Row o = (Row) rows.get(at);
        if (o == null) { o = new Row(); o.small = m.createText3D(root, "own_s", low(text), small, 4); o.big = m.createText3D(root, "own_b", high(text), big, 4); o.dot = OwnList.image(m, root, "dot.png", HMIImage.PIXEL_FORMAT_RGBA8888, 4, owner); if (o.small == null || o.big == null) throw new IllegalStateException("no text"); o.small.setVisible(false); o.big.setVisible(false); o.dot.setVisible(false); rows.put(at, o); } // unseen until it has its place: else it flashes in the upper left corner
        else if (!text.equals(o.text)) { o.small.setText(low(text), small); o.big.setText(high(text), big); m.destroy(o.huge); o.huge = null; o.text = null; }
        if (o.text == null) { o.text = text; o.w = m.getTextWidth(high(text), big); o.s = m.getTextWidth(low(text), small); }
    }
    /** words that would become too small to read are cut: small beside the chosen one, large as the chosen one */
    private String low(String s) { return OwnPlayer.cut(m, s, small, kind == WHEEL ? 330f : kind == LETTERS ? 290f : upright ? 372f : kind == STAGE ? (radio ? 480f : 380f) : 440f); }
    private String high(String s) { return OwnPlayer.cut(m, s, big, 440f * full / 32f); }
    private static float between(float[] v, float a) { if (a >= v.length - 1) return v[v.length - 1]; int k = (int) a; return v[k] + (v[k + 1] - v[k]) * (a - k); }
    /** the chosen line's size, smaller if the words would be wider than that */
    private float fit(Row o, float wide) { return Math.min(full, full * wide / Math.max(1f, o.w)); }
    /** how wide the words are at size z, in the font that put() takes for it */
    private float wide(Row o, float z) { return z > (SMALL + full) / 2f ? o.w * z / full : o.s * z / SMALL; }
    private void put(Row o, float x, float y, float z, float seen, Integer at, OwnRows r, boolean dot) {
        if (r.off.containsKey(at)) seen *= .5f; o.x = x; o.z = z; boolean b = z > (SMALL + full) / 2f; IWrappedNode3DText n = b ? o.big : o.small; float q = z / (b ? full : SMALL);
        n.setScale(q, q, 1f); n.setPosition(x, y, 0f); n.setOpacity(seen); n.setColor(EALManager.createColorCode(-1)); n.setVisible(seen > .01f);
        if (dot && at.intValue() == r.active) { point(o, x + (b ? o.w : o.s) * q + 14f + 6f, y - z * .36f, 12f, color, seen); }
    }
    private static void point(Row o, float cx, float cy, float d, int c, float seen) { size(o.dot, d, d); o.dot.setPosition(cx - d / 2f, cy - d / 2f, 0f); o.dot.setModulateColor(EALManager.createColorCode(c)); o.dot.setOpacity(seen); o.dot.setVisible(seen > .01f); }
    private float two; // 1: the chosen line has something below it
    private void front(Integer at, OwnRows r) {
        float d = at.intValue() - r.here, a = Math.abs(d); if (a >= SEEN.length - 1) return; Row o = (Row) rows.get(at);
        float near = Math.max(0f, 1f - a), z = SMALL + (fit(o, 440f) - SMALL) * near, up = 180f - 14f * two, first = 322f + 34f * two; // the middle: with a value below it a little higher
        float mid = 240f + z * .35f - 15f * two, y = d < 0f ? (a < 1f ? mid + (up - mid) * a : up - 42f * (a - 1f)) : a < 1f ? mid + (first - mid) * a : first + 42f * (a - 1f);
        put(o, LEFT, y, z, between(SEEN, a) * Math.max(0f, Math.min(1f, (y - 104f) / 20f)) * Math.max(0f, Math.min(1f, (434f - y) / 14f)), at, r, true);
    }
    /** places the words side by side, the chosen place in the middle of the screen */
    private void across(OwnRows r) {
        int k = (int) Math.floor(r.here); float p = r.here - k;
        for (Iterator i = r.text.keySet().iterator(); i.hasNext();) { Integer at = (Integer) i.next(); Row o = (Row) rows.get(at); o.z = 24f + (Math.min(settings ? full : 40f, fit(o, 440f)) - 24f) * Math.max(0f, 1f - Math.abs(at.intValue() - r.here)); }
        float x = mid - p * apart(k), first = x; place(k, x); for (int i = k; i < k + 7; i++) { x += apart(i); place(i + 1, x); } x = first; for (int i = k - 1; i > k - 7; i--) { x -= apart(i); place(i, x); }
    }
    private void place(int i, float x) { Row o = (Row) rows.get(new Integer(i)); if (o != null) o.x = x; }
    private float half(int i) { Row o = (Row) rows.get(new Integer(i)); return o == null ? 40f : wide(o, o.z) / 2f; }
    private float apart(int i) { return half(i) + half(i + 1) + 46f; }
    private void along(Integer at, OwnRows r, boolean slide) {
        Row o = (Row) rows.get(at); float cx = o.x, a = Math.abs(at.intValue() - r.here), wide = wide(o, o.z), edge = Math.min(cx - wide / 2f, 2f * mid - cx - wide / 2f);
        float seen = between(SEEN_LINE, a) * Math.max(0f, Math.min(1f, (edge + 30f) / 60f)); if (seen <= .01f) return;
        put(o, cx - wide / 2f, words, o.z, seen, at, r, false); boolean on = at.intValue() == r.active; float near = Math.max(0f, 1f - a);
        if (!slide) point(o, cx, line + 1f, (on ? 14f : 8f) + (on ? 4f : 0f) * near, on ? color : 0xffaab0b8, on ? Math.max(seen, .7f) : seen * (1f - near));
    }
    private void road(Integer at, OwnRows r) {
        float d = at.intValue() - r.here; if (d <= -2f || d >= ROAD_Y.length - 1) return; Row o = (Row) rows.get(at); float top = fit(o, car ? 270f : 440f), y, z, seen;
        if (d >= 0f) { y = between(ROAD_Y, d); z = between(ROAD_Z, d); float next = Math.min(ROAD_Z[1], top * .72f); z = Math.min(z, next); seen = between(SEEN_ROAD, d); if (d < 1f) z = top + (next - top) * d; }
        else { y = ROAD_Y[0] + 60f * Math.min(1f, -d); z = top + (24f - top) * Math.min(1f, -d); seen = d > -1f ? 1f + .6f * d : .4f * (2f + d); }
        float cx = 512f + (roadX - 512f) * (.5f + .5f * Math.min(1f, z / 50f)); if (d < 0f) cx = roadX; put(o, cx - wide(o, z) / 2f, y, z, radio && d < 0f ? Math.max(0f, 1f + 3f * d) : seen, at, r, true);
    }
    // ---- Wheel, Letters, Strips
    /** the design's own picture for a page: settings, or radio and media */
    private String part(boolean settings, boolean radio) {
        if (!settings && !radio) return null;
        switch (made) { case OwnTheme.WHEEL: return "rim.png"; case OwnTheme.NIGHT: return settings ? "rear.png" : "front.png"; case LETTERS: return "menu.png"; case STRIPS: return "wide.png"; default: return null; }
    }
    private static final float ARC_CX = 800f, ARC_R = 395f, ARC_X = ARC_CX - ARC_R - 30f, ASIDE = 34f;
    private IWrappedNode3DImage image(IWrappedNode3D in, String name, int format, int index) { return OwnList.image(m, in, name, format, index, owner); }
    private void later() {
        rule.setVisible(false);
        if (kind == STAGE) { bar.setVisible(true); size(bar, 5f, 68f); bar.setPosition(0f, 206f, 0f); dark = image(root, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0); dark.setModulateColor(EALManager.createColorCode(0xff000000)); size(dark, 1024f, 480f); dark.setVisible(false); if (settings) { back = image(root, "view9.png", HMIImage.PIXEL_FORMAT_RGB888, 0); back.setPosition(1024f - back.getUnscaledWidth(), 0f, 0f); } return; }
        if (kind == WHEEL) { bar.setVisible(true); bar.setPosition(ARC_CX - ARC_R + 6f - (car ? ASIDE : 0f), 240f - bar.getUnscaledHeight() / 2f, 0f); if (back == null && !car) { front = image(root, "arc_line.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1); front.setPosition(ARC_CX - ARC_R + 6f, 0f, 0f); } }
        if (kind == LETTERS && back != null) { front = image(root, settings ? "rear.png" : "car.png", HMIImage.PIXEL_FORMAT_RGBA8888, 5); front.setScale(.76f, .76f, 1f); front.setPosition(213f, 98f, 0f); }
        if (kind == STRIPS) {
            lit = m.createNode3D(root, "own_lit", 1024f, 140f, 1); if (lit == null) throw new IllegalStateException("no band"); lit.setClipping(true); bar.setVisible(true);
            if (back != null) { back.setOpacity(.42f); dark = image(root, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0); dark.setModulateColor(EALManager.createColorCode(0xff000000)); size(dark, 1024f, 480f); back.setNodeIndex(1); lit.setNodeIndex(2); bright = image(lit, "wide.png", HMIImage.PIXEL_FORMAT_RGB888, 0); if (!upright) front = image(root, "shade.png", HMIImage.PIXEL_FORMAT_RGBA8888, 3); }
            else { bright = image(lit, "glow.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0); bright.setOpacity(.6f); }
            bar.setNodeIndex(3); track.setNodeIndex(4); fill.setNodeIndex(5);
        }
    }
    private static final float[] ARC_SEEN = { 1f, .65f, 0f };
    private void round(Integer at, OwnRows r) {
        float d = at.intValue() - r.here, a = Math.abs(d); float[] seen = ARC_SEEN; if (a >= seen.length - 1) return; Row o = (Row) rows.get(at);
        float near = Math.max(0f, 1f - a), z = 23f + (fit(o, car ? 270f : 300f) - 23f) * near, w = wide(o, z); double t = Math.toRadians(13.5f * d);
        float x = ARC_CX - ARC_R * (float) Math.cos(t) - 14f - 16f * near - w - (car ? ASIDE : 0f), y = 240f + ARC_R * (float) Math.sin(t) + z * .35f - 6f * two * near + (d > 0f ? 16f * two * Math.min(1f, d) : 0f);
        float s = between(seen, a) * Math.max(0f, Math.min(1f, (440f - y) / 10f)); put(o, x, y, z, s, at, r, false); if (at.intValue() == r.active) point(o, x - 18f, y - z * .36f, 12f, color, s);
    }
    private static final float TALL = OwnStatusbarRendererHigh.FLOOR; private IWrappedNode3DImage key; // the right key offers more
    private float under; private IWrappedNode3DText word, unit; private String shown; private IWrappedNode3D filled; private IWrappedNode3DImage ticks, ticksOn; private IWrappedNode3DImage[] sw; private float wordW, unitW; private int wordZ;
    /** a picture stands at the right (OwnPlayer): it wants black round it */
    public void picture(boolean b) { shot = b; if (kind == STAGE) dark.setVisible(b); if (made == OwnTheme.NIGHT && back != null) back.setVisible(!b); } private boolean shot;
    private void stage(Integer at, OwnRows r) {
        float d = at.intValue() - r.here, a = Math.abs(d), y = 240f + OwnList.away(d) + (d > 0f ? under * Math.min(1f, d) : 0f), near = Math.max(0f, 1f - a); if (a >= STAGE_SEEN.length - 1) return; Row o = (Row) rows.get(at);
        float z = SMALL + (fit(o, car ? 320f : radio ? 350f : 380f) - SMALL) * near, seen = between(STAGE_SEEN, a) * Math.max(0f, Math.min(1f, (y - 88f) / 20f)) * Math.max(0f, Math.min(1f, (424f - y) / 14f)); if (seen > .01f) put(o, LEFT, y + z * .35f, z, seen, at, r, true);
    }
    private static final float[] STAGE_SEEN = { 1f, .8f, .5f, .26f, .12f, 0f }; private static final float RIGHT = 956f;
    /** Stage: what the chosen line is set to, large at the right; false: there is nothing, or it is too long for that */
    private boolean value(OwnRows r, float still) {
        String s = null, u = null; int z = 84; boolean on = r.check >= 0 && settings, bar = r.slider >= 0f && settings;
        if (on) { } else if (bar) { s = String.valueOf(Math.round(r.slider * 100f)); u = "%"; z = OwnList.HUGE; } else if (settings) s = r.more;
        else if (radio && !shot && r.often != null) { int k = r.often.lastIndexOf(' '); s = k < 0 ? r.often : r.often.substring(0, k).trim(); u = k < 0 ? null : r.often.substring(k + 1); z = OwnList.HUGE; }
        if (s != null && m.getTextWidth(s, small) * 34f / SMALL > 430f) s = null;
        if (sw == null && on) { sw = new IWrappedNode3DImage[2]; for (int i = 0; i < 2; i++) { sw[i] = image(root, "switch" + i + ".png", HMIImage.PIXEL_FORMAT_RGBA8888, 3); sw[i].setPosition(RIGHT - sw[i].getUnscaledWidth(), 240f - sw[i].getUnscaledHeight() / 2f, 0f); } }
        if (sw != null) for (int i = 0; i < 2; i++) { sw[i].setVisible(on && i == r.check); sw[i].setOpacity(still); }
        if (ticks == null && bar) { ticks = image(root, "ticks.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2); filled = m.createNode3D(root, "own_filled", 460f, 30f, 3); if (filled == null) throw new IllegalStateException("no scale"); filled.setClipping(true); ticksOn = image(filled, "ticks.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0); ticks.setPosition(RIGHT - 460f, 338f, 0f); filled.setPosition(RIGHT - 460f, 338f, 0f); }
        if (ticks != null) { ticks.setVisible(bar); filled.setVisible(bar); ticks.setOpacity(.35f * still); filled.setOpacity(still); if (bar) filled.setSize(Math.max(1f, 3f + 457f * r.slider), 30f); }
        String all = s == null ? null : s + "|" + u + "|" + z;
        if (all != null && !all.equals(shown)) {
            shown = all; m.destroy(word); m.destroy(unit); unit = null; unitW = 0f; wordZ = z; IWrappedFont f = new WrappedFont(z, small.getFontGroup()); word = m.createText3D(root, "own_value", s, f, 3); if (word == null) throw new IllegalStateException("no value"); wordW = m.getTextWidth(s, f);
            if (u != null) { IWrappedFont g = new WrappedFont(56, small.getFontGroup()); unit = m.createText3D(root, "own_unit", u, g, 3); if (unit == null) throw new IllegalStateException("no unit"); unitW = m.getTextWidth(u, g) + 14f; }
        }
        if (word != null) { word.setVisible(s != null); if (unit != null) unit.setVisible(s != null); }
        if (s != null) {
            float q = Math.min(1f, 430f / (wordW + unitW)), y = bar ? 296f : 240f + wordZ * q * .35f; word.setScale(q, q, 1f); word.setPosition(RIGHT - (wordW + unitW) * q, y, 0f); word.setOpacity(still); word.setColor(EALManager.createColorCode(-1));
            if (unit != null) { unit.setScale(q, q, 1f); unit.setPosition(RIGHT - (unitW - 14f) * q, y, 0f); unit.setOpacity(.65f * still); unit.setColor(EALManager.createColorCode(-1)); }
        }
        return on || s != null;
    }
    private static final int[] SIZES = { OwnList.HUGE, 120, 76 };
    private void letters(Integer at, OwnRows r) {
        float d = at.intValue() - r.here, a = Math.abs(d); Row o = (Row) rows.get(at); if (a >= 2f) return;
        // its neighbours at the lower edge, on the left and on the right
        float side = Math.max(0f, 1f - 2f * Math.abs(a - 1f)); if (side > 0f) { put(o, d < 0f ? LEFT : 956f - o.s * 24f / SMALL, 418f, 24f, .6f * side, at, r, false); }
        if (a >= .7f) return; float seen = 1f - a / .7f; if (r.off.containsKey(at)) seen *= .5f;
        if (o.huge == null) {
            int k = 0; while (k < SIZES.length - 1 && o.s * SIZES[k] / SMALL > 960f) k++; o.hugeZ = SIZES[k]; WrappedFont f = new WrappedFont(o.hugeZ, small.getFontGroup()); String s = OwnPlayer.cut(m, o.text, f, 980f);
            o.huge = m.createText3D(root, "own_h", s, f, 4); if (o.huge == null) throw new IllegalStateException("no text"); o.hugeW = m.getTextWidth(s, f);
        }
        // the MMI's own car stands in front of nothing: there the word is smaller, above it on the left
        boolean small = !settings && !radio; float z = Math.min(small ? 96f : 200f, o.hugeZ * (small ? 460f : 900f) / Math.max(1f, o.hugeW)), q = z / o.hugeZ; o.huge.setScale(q, q, 1f); o.huge.setPosition((small ? LEFT : 512f - o.hugeW * q / 2f) + d * 420f, (small ? 90f : 74f) + z * .72f, 0f);
        o.huge.setColor(EALManager.createColorCode(settings ? 0xffe9eaec : color)); o.huge.setOpacity(seen); o.huge.setVisible(true); if (at.intValue() == r.active) point(o, two > 0f ? 512f - moreW / 2f - 18f : 512f, 410f, 10f, color, seen);
    }
    /** the bands' or strips' places along the way: x = the middle, z = how large, the chosen one in the middle of the screen */
    private void stack(OwnRows r) {
        int k = (int) Math.floor(r.here); float p = r.here - k, mid = upright ? 512f : 240f, x = mid - p * (tall(k, r) + tall(k + 1, r) + 10f) / 2f, first = x; Row o = (Row) rows.get(new Integer(k)); if (o != null) o.x = x;
        for (int i = k; i < k + 5; i++) { x += (tall(i, r) + tall(i + 1, r) + 10f) / 2f; o = (Row) rows.get(new Integer(i + 1)); if (o != null) o.x = x; }
        x = first; for (int i = k - 1; i > k - 5; i--) { x -= (tall(i, r) + tall(i + 1, r) + 10f) / 2f; o = (Row) rows.get(new Integer(i)); if (o != null) o.x = x; }
        float h = upright ? 340f : 140f, a = mid - h / 2f; lit.setSize(upright ? h : 1024f, upright ? TALL : h); lit.setPosition(upright ? a : 0f, upright ? 0f : a, 0f);
        if (back != null) bright.setPosition(upright ? -a : 0f, upright ? 0f : -a, 0f); else size(bright, car ? 440f : 1024f, h);
        if (upright) { size(bar, h, 4f); bar.setPosition(a, TALL - 4f, 0f); } else { size(bar, 4f, h); bar.setPosition(0f, a, 0f); }
    }
    private float tall(int i, OwnRows r) { float near = Math.max(0f, 1f - Math.abs(i - r.here)); return upright ? 122f + 218f * near : 56f + 84f * near; }
    /** the dark line after a band or strip */
    private void gap(Row o, Integer at, OwnRows r) {
        float e = o.x + tall(at.intValue(), r) / 2f; if (o.gap == null) { o.gap = image(root, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 3); o.gap.setModulateColor(EALManager.createColorCode(back != null ? 0xff000000 : -1)); o.gap.setOpacity(back != null ? 1f : .15f); }
        if (upright) { size(o.gap, 5f, TALL); o.gap.setPosition(e, 0f, 0f); } else { size(o.gap, car ? 440f : 1024f, back != null ? 5f : 1f); o.gap.setPosition(0f, e, 0f); } o.gap.setVisible(e > (upright ? 0f : 60f) && e < (upright ? 1024f : 432f));
    }
    private void band(Integer at, OwnRows r) {
        float a = Math.abs(at.intValue() - r.here); Row o = (Row) rows.get(at); if (a >= 4f) return; gap(o, at, r); float near = Math.max(0f, 1f - a), z = 26f + (fit(o, car ? 340f : 460f) - 26f) * near;
        float seen = (.6f + .4f * near) * Math.max(0f, Math.min(1f, (o.x - 84f) / 20f)) * Math.max(0f, Math.min(1f, (418f - o.x) / 14f)); if (seen > .01f) put(o, LEFT, o.x + z * .35f - 14f * two * near, z, seen, at, r, true);
    }
    private void strip(Integer at, OwnRows r) {
        float a = Math.abs(at.intValue() - r.here); Row o = (Row) rows.get(at); if (a >= 4f) return; gap(o, at, r); float turned = Math.max(0f, 1f - 2f * Math.max(0f, 1f - a)), big = Math.max(0f, 1f - 2f * a);
        float edge = Math.min(o.x, 1024f - o.x); turned *= Math.max(0f, Math.min(1f, (edge - 10f) / 30f));
        if (turned > .01f) { put(o, o.x + 9f, 408f, 24f, .8f * turned, at, r, false); o.small.setRotationZ(-90f); if (at.intValue() == r.active) point(o, o.x, 419f, 10f, color, turned); }
        else if (big > .01f) { float z = fit(o, 300f), mid = o.x; o.small.setRotationZ(0f); put(o, mid - wide(o, z) / 2f, r.more == null ? 394f : 384f, z, big, at, r, false); if (at.intValue() == r.active) point(o, mid + wide(o, z) / 2f + 16f, (r.more == null ? 394f : 384f) - z * .36f, 10f, color, big); }
    }
    private void gone(Row o) { m.destroy(o.huge); m.destroy(o.gap); m.destroy(o.small); m.destroy(o.big); m.destroy(o.dot); }
    public void drop() { for (Iterator i = rows.values().iterator(); i.hasNext();) { gone((Row) i.next()); } rows.clear(); m.destroy(word); m.destroy(unit); m.destroy(ticksOn); m.destroy(filled); m.destroy(ticks); if (sw != null) { m.destroy(sw[0]); m.destroy(sw[1]); } m.destroy(key); m.destroy(bright); m.destroy(lit); m.destroy(front); m.destroy(more); m.destroy(back); m.destroy(dark); m.destroy(bar); m.destroy(rule); m.destroy(track); m.destroy(fill); m.destroy(root); }
}
