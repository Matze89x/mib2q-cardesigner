package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.OwnRows;
import java.io.File;
import java.util.*;
/** The pages in the themes' own layouts, the car's close-up behind if there is one for the page:
 *  Front (b): the chosen line very large, its value below it, the others small above and below.
 *  Silhouette (a): everything on one line across the screen, which is also the slider.
 *  Horizon (c): the lines come up the road from the vanishing point, the chosen one in front. */
public class OwnPage {
    private static final int FRONT = 1, LINE = 2, ROAD = 3, SMALL = 26; private static final float LEFT = 68, MID = 268;
    private static final float[] SEEN = { 1f, .7f, .45f, .25f, 0f }, SEEN_LINE = { 1f, .65f, .5f, .4f, .3f, .2f }, SEEN_ROAD = { 1f, .85f, .62f, .42f, .25f, 0f };
    private static final float[] ROAD_Y = { 380, 262, 196, 150, 118, 100 }, ROAD_Z = { 62, 40, 28, 20, 15, 12 };
    public final int made = OwnTheme.now();
    private final int kind = made, full; private final boolean settings; private final boolean car; private final float line, words, roadX;
    private final EALManager m; private final IWrappedNode3D root; private final Object owner; private IWrappedNode3DImage back, dark, bar, rule, track, fill; private IWrappedNode3DText more; private String said; private final boolean radio; private float moreW;
    private final IWrappedFont small, big; private final Map rows = new HashMap(); private int color;
    private static class Row { IWrappedNode3DText small, big; IWrappedNode3DImage dot; String text; float w, s, x, z; }
    public OwnPage(EALManager m, IWrappedNode3D parent, IWrappedFont font, int screen, Object owner) {
        this.m = m; this.owner = owner; root = m.createNode3D(parent, "own_big", 1024f, 480f, 40); if (root == null) throw new IllegalStateException("no page node");
        full = kind == LINE ? 46 : kind == ROAD ? 62 : 60; small = new WrappedFont(SMALL, font.getFontGroup()); big = new WrappedFont(full, font.getFontGroup());
        settings = screen / 100000 == 11; radio = screen / 100000 == 1 || screen / 100000 == 2; line = settings ? 280f : 396f; words = settings ? 356f : 446f; car = screen == 600044; roadX = settings ? 512f : car ? 226f : 290f;
        String p = "page_" + screen / 100000 + ".png";
        if (new File(OwnTheme.file(p)).exists()) back = OwnList.image(m, root, p, HMIImage.PIXEL_FORMAT_RGB888, 0, owner);
        bar = OwnList.image(m, root, kind == FRONT ? "bar.png" : "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2, owner);
        if (kind != FRONT) { rule = OwnList.image(m, root, "rule.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1, owner); }
        track = OwnList.image(m, root, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2, owner); fill = OwnList.image(m, root, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 3, owner);
        if (kind == FRONT) { bar.setPosition(0f, MID - 58f, 0f); bar.setScale(1f, 112f / bar.getUnscaledHeight(), 1f); }
        if (kind == LINE) { rule.setScale(1024f / rule.getUnscaledWidth(), 2f / rule.getUnscaledHeight(), 1f); rule.setPosition(0f, line, 0f); rule.setOpacity(.4f); }
        if (kind == LINE && !settings) { dark = OwnList.image(m, root, "dark.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0, owner); dark.setScale(1024f / dark.getUnscaledWidth(), 130f / dark.getUnscaledHeight(), 1f); dark.setPosition(0f, 350f, 0f); }
        if (kind == ROAD) { rule.setScale(420f / rule.getUnscaledWidth(), 4f / rule.getUnscaledHeight(), 1f); rule.setPosition(roadX - 210f, 402f, 0f); }
        if (kind != FRONT) bar.setVisible(false);
        OwnTheme.say("big page " + screen + (back == null ? "" : " with picture"));
    }
    public void show(boolean b) { root.setVisible(b); }
    /** while the title comes in front of the list */
    public void fade(float f) { root.setVisible(f > .01f); root.setOpacity(f); }
    public void draw(OwnRows r, float x, float y, int c) {
        root.setVisible(true); root.setOpacity(1f); root.setPosition(-x, -y, 0f);
        if (c != color) { color = c; bar.setModulateColor(EALManager.createColorCode(c)); if (kind == ROAD) rule.setModulateColor(EALManager.createColorCode(c)); }
        for (Iterator i = rows.entrySet().iterator(); i.hasNext();) { // a list may have thousands of lines: only those near the chosen one are kept
            Map.Entry e = (Map.Entry) i.next(); Row o = (Row) e.getValue(); if (!r.text.containsKey(e.getKey())) { gone(o); i.remove(); continue; }
            o.small.setVisible(false); o.big.setVisible(false); o.dot.setVisible(false); }
        boolean slide = r.slider >= 0f || r.check >= 0; int here = Math.round(r.here);
        for (Iterator i = r.text.entrySet().iterator(); i.hasNext();) { Map.Entry e = (Map.Entry) i.next(); row((Integer) e.getKey(), (String) e.getValue(), r); }
        if (kind == LINE) across(r);
        for (Iterator i = r.text.keySet().iterator(); i.hasNext();) { Integer at = (Integer) i.next(); if (kind == FRONT) front(at, r); else if (kind == LINE) along(at, r, slide); else road(at, r); }
        float still = Math.max(0f, 1f - 4f * Math.abs(r.here - here)); Row o = (Row) rows.get(new Integer(here)); float mine = o == null ? 0f : wide(o, o.z);
        String s = r.more; if (r.slider >= 0f) s = Math.round(r.slider * 100f) + " %";
        slider(r, slide, still);
        if (s != null && !s.equals(said)) { said = s; s = OwnPlayer.cut(m, s, small, kind == LINE ? 760f : 440f); if (more == null) more = m.createText3D(root, "own_more", s, small, 4); else more.setText(s, small); moreW = m.getTextWidth(s, small); }
        if (more == null) return;
        more.setVisible(s != null); more.setOpacity(.75f * still); more.setColor(EALManager.createColorCode(-1)); more.setScale(1f, 1f, 1f);
        if (kind == FRONT) more.setPosition(slide ? LEFT + 356f : LEFT, MID + (slide ? 36f : 44f), 0f);
        else if (kind == LINE) { if (settings) more.setPosition(512f - moreW / 2f, words + 42f, 0f); else more.setPosition(512f - moreW / 2f, line - 18f, 0f); }
        else if (radio) more.setPosition(roadX - moreW / 2f, ROAD_Y[0] + 62f, 0f);
        else more.setPosition(roadX + Math.max(mine / 2f + 26f, 0f), ROAD_Y[0], 0f);
    }
    /** Front: below the name. Silhouette: the line. Horizon: the light on the road. */
    private void slider(OwnRows r, boolean on, float still) {
        track.setVisible(on); fill.setVisible(on); if (kind == ROAD) rule.setVisible(!on); if (kind == LINE) { bar.setVisible(!on && r.active != Math.round(r.here)); size(bar, 120f, 4f); bar.setPosition(452f, line - 1f, 0f); }
        if (!on) return;
        float w = r.check >= 0 ? 72f : kind == FRONT ? 340f : kind == LINE ? 700f : 400f, f = r.check >= 0 ? r.check : r.slider;
        float x = kind == FRONT ? LEFT : (kind == LINE ? 512f : roadX) - w / 2f, y = kind == FRONT ? MID + 24f : kind == LINE ? line - 2f : 402f;
        size(track, w, 5f); size(fill, Math.max(1f, w * f), 5f); track.setPosition(x, y, 0f); fill.setPosition(x, y, 0f); track.setOpacity(.25f * still); fill.setOpacity(still);
    }
    private static void size(IWrappedNode3DImage n, float w, float h) { n.setScale(w / n.getUnscaledWidth(), h / n.getUnscaledHeight(), 1f); }
    private void row(Integer at, String text, OwnRows r) {
        Row o = (Row) rows.get(at);
        if (o == null) { o = new Row(); o.small = m.createText3D(root, "own_s", low(text), small, 4); o.big = m.createText3D(root, "own_b", high(text), big, 4); o.dot = OwnList.image(m, root, "dot.png", HMIImage.PIXEL_FORMAT_RGBA8888, 4, owner); if (o.small == null || o.big == null) throw new IllegalStateException("no text"); rows.put(at, o); }
        else if (!text.equals(o.text)) { o.small.setText(low(text), small); o.big.setText(high(text), big); o.text = null; }
        if (o.text == null) { o.text = text; o.w = m.getTextWidth(high(text), big); o.s = m.getTextWidth(low(text), small); }
    }
    /** words that would become too small to read are cut: small beside the chosen one, large as the chosen one */
    private String low(String s) { return OwnPlayer.cut(m, s, small, 440f); }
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
    private void front(Integer at, OwnRows r) {
        float d = at.intValue() - r.here, a = Math.abs(d); if (a >= SEEN.length - 1) return; Row o = (Row) rows.get(at);
        float y = MID + (d < 0 ? -(a < 1f ? 76f * a : 76f + 42f * (a - 1f)) : a < 1f ? 112f * a : 112f + 42f * (a - 1f)), near = Math.max(0f, 1f - a);
        put(o, LEFT, y, SMALL + (fit(o, 440f) - SMALL) * near, between(SEEN, a), at, r, true);
    }
    /** places the words side by side, the chosen place in the middle of the screen */
    private void across(OwnRows r) {
        int k = (int) Math.floor(r.here); float p = r.here - k;
        for (Iterator i = r.text.keySet().iterator(); i.hasNext();) { Integer at = (Integer) i.next(); Row o = (Row) rows.get(at); o.z = 24f + (fit(o, 440f) - 24f) * Math.max(0f, 1f - Math.abs(at.intValue() - r.here)); }
        float x = 512f - p * apart(k), first = x; place(k, x); for (int i = k; i < k + 7; i++) { x += apart(i); place(i + 1, x); } x = first; for (int i = k - 1; i > k - 7; i--) { x -= apart(i); place(i, x); }
    }
    private void place(int i, float x) { Row o = (Row) rows.get(new Integer(i)); if (o != null) o.x = x; }
    private float half(int i) { Row o = (Row) rows.get(new Integer(i)); return o == null ? 40f : wide(o, o.z) / 2f; }
    private float apart(int i) { return half(i) + half(i + 1) + 46f; }
    private void along(Integer at, OwnRows r, boolean slide) {
        Row o = (Row) rows.get(at); float cx = o.x, a = Math.abs(at.intValue() - r.here), wide = wide(o, o.z), edge = Math.min(cx - wide / 2f, 1024f - cx - wide / 2f);
        float seen = between(SEEN_LINE, a) * Math.max(0f, Math.min(1f, (edge + 30f) / 60f)); if (seen <= .01f) return;
        put(o, cx - wide / 2f, words, o.z, seen, at, r, false); boolean on = at.intValue() == r.active; float near = Math.max(0f, 1f - a);
        if (!slide) point(o, cx, line + 1f, (on ? 14f : 8f) + (on ? 4f : 0f) * near, on ? color : 0xffaab0b8, on ? Math.max(seen, .7f) : seen * (1f - near));
    }
    private void road(Integer at, OwnRows r) {
        float d = at.intValue() - r.here; if (d <= -2f || d >= ROAD_Y.length - 1) return; Row o = (Row) rows.get(at); float top = fit(o, car ? 300f : 440f), y, z, seen;
        if (d >= 0f) { y = between(ROAD_Y, d); z = between(ROAD_Z, d); if (z > top) z = top; seen = between(SEEN_ROAD, d); if (d < 1f) z = top + (Math.min(top, ROAD_Z[1]) - top) * d; }
        else { y = ROAD_Y[0] + 74f * Math.min(1f, -d); z = top + (24f - top) * Math.min(1f, -d); seen = d > -1f ? 1f + .6f * d : .4f * (2f + d); }
        float cx = 512f + (roadX - 512f) * (.5f + .5f * Math.min(1f, z / 50f)); if (d < 0f) cx = roadX; put(o, cx - wide(o, z) / 2f, y, z, radio && d < 0f ? Math.max(0f, 1f + 3f * d) : seen, at, r, true);
    }
    private void gone(Row o) { m.destroy(o.small); m.destroy(o.big); m.destroy(o.dot); }
    public void drop() { for (Iterator i = rows.values().iterator(); i.hasNext();) { gone((Row) i.next()); } rows.clear(); m.destroy(more); m.destroy(back); m.destroy(dark); m.destroy(bar); m.destroy(rule); m.destroy(track); m.destroy(fill); m.destroy(root); }
}
