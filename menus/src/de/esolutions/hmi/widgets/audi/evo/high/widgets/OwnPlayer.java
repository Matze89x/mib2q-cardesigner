package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.menu.OwnMenuRendererHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.*;
/** The piece that is playing and the running station's picture, in the themes' own layouts:
 *  Front (b): the cover fills the right side and fades into the black, the words large beside it.
 *  Silhouette (a): the cover stands on the line, which is the progress.
 *  Horizon (c): the cover stands on the road, the progress glows on the floor.
 *  Wheel (d): the cover in the place of the wheel, the progress runs round it. Night (e): as Front.
 *  Stage (h): the cover fills the right side, in the radio too, the title on the height of every list's chosen line.
 *  Letters (f): the title huge behind the cover. Strips (g): the cover is the middle strip. */
public class OwnPlayer {
    private static final int FRONT = 1, LINE = 2, ROAD = 3, WHEEL = 4, LETTERS = 6, STRIPS = 7, STAGE = 8, DOTS = 25;
    public final int made = OwnTheme.now(); private final int kind = made == OwnTheme.NIGHT ? FRONT : made; private final EALManager m; private final IWrappedNode3D root; private final IWrappedFont big, small;
    private final IWrappedNode3DImage cover, mirror, shade, track, fill, knob; private final Words[] words = { new Words(), new Words(), new Words(), new Words(), new Words() }; private int color;
    private class Words { IWrappedNode3DText n; String is, said; float w; boolean large; }
    public OwnPlayer(EALManager m, IWrappedNode3D parent, IWrappedFont font, Object owner) {
        this.m = m; root = m.createNode3D(parent, "own_player", 1024f, 480f, 41); if (root == null) throw new IllegalStateException("no player node");
        big = new WrappedFont(60, font.getFontGroup()); small = new WrappedFont(28, font.getFontGroup());
        cover = image("white.png", 1, owner); mirror = kind == ROAD ? image("white.png", 1, owner) : null; if (mirror != null) mirror.mirrorY();
        shade = kind == FRONT || kind == STAGE ? image("cover_left.png", 2, owner) : null;
        track = image("white.png", 2, owner); fill = image("white.png", 3, owner); knob = image("dot.png", 4, owner);
        if (kind == WHEEL) { ring = new IWrappedNode3DImage[DOTS]; for (int i = 0; i < DOTS; i++) { ring[i] = image("dot.png", 3, owner); double a = Math.toRadians(24. - 48. * i / (DOTS - 1)); size(ring[i], 8f, 8f); ring[i].setPosition(800f - 395f * (float) Math.cos(a) - 4f, 240f + 395f * (float) Math.sin(a) - 4f, 0f); } }
        if (kind == STRIPS) { wide = OwnList.image(m, root, "wide.png", HMIImage.PIXEL_FORMAT_RGB888, 0, owner); wide.setOpacity(.3f); }
        if (kind == STAGE) { wide = image("white.png", 0, owner); wide.setModulateColor(EALManager.createColorCode(0xff000000)); size(wide, 1024f, 480f); mark = image("white.png", 2, owner); size(mark, 5f, 68f); mark.setPosition(0f, 206f, 0f); }
        if (kind == STRIPS) { top = image("dark.png", 2, owner); top.mirrorY(); size(top, 1024f, 90f); }        // the heading stands over the cover
        OwnTheme.say("player");
    }
    private IWrappedNode3DImage[] ring; private IWrappedNode3DImage wide, top, mark;
    private IWrappedNode3DImage image(String name, int index, Object owner) { return OwnList.image(m, root, name, HMIImage.PIXEL_FORMAT_RGBA8888, index, owner); }
    /** a part of a page has changed that the page draws; true: the part itself is not to be seen */
    static boolean changed(AbstractWidget w) {
        if (!OwnTheme.on()) return false;
        for (AbstractWidget p = w.getParent(); p != null; p = p.getParent()) if (p instanceof MenuController) { Object r = ((MenuController) p).getRenderer(); if (!(r instanceof OwnMenuRendererHigh)) return false; ((OwnMenuRendererHigh) r).own(); return ((OwnMenuRendererHigh) r).drawn(); }
        return false;
    }
    public void show(boolean b) { root.setVisible(b); }
    /** t: the piece, null for the radio, where the page itself has the words and only the picture is wanted */
    public void draw(OwnTitle t, IWrappedTexture c, float x, float y, int colour) {
        root.setVisible(true); root.setPosition(-x, -y, 0f); float seen = t == null ? 1f : t.seen; root.setOpacity(seen);
        if (colour != color) { color = colour; fill.setModulateColor(EALManager.createColorCode(colour)); if (mark != null) mark.setModulateColor(EALManager.createColorCode(colour)); }
        if (wide != null) wide.setVisible(t != null); if (mark != null) mark.setVisible(t != null); picture(c, t == null); boolean run = t != null && t.progress >= 0f; ring(run, run ? t.progress : 0f); run &= kind != WHEEL; track.setVisible(run); fill.setVisible(run); knob.setVisible(run && kind == LINE);
        if (t == null) { for (int i = 0; i < words.length; i++) if (words[i].n != null) words[i].n.setVisible(false); return; }
        String a = word(t, 0), b = word(t, 1), d = word(t, 2);
        if (kind == FRONT) {
            put(0, a, 68, 236, 60, 470, 1f, 0); put(1, b, 68, 284, 30, 470, .75f, 0); put(2, d, 68, 322, 24, 470, .5f, 0);
            bar(68, 372, 440, 5, t.progress); put(3, t.gone, 68, 408, 22, 200, .6f, 0); put(4, t.left, 508, 408, 22, 200, .6f, 2);
        } else if (kind == STAGE) {
            put(0, a, 68, 256, 46, 400, 1f, 0); put(1, b, 68, 302, 27, 400, .8f, 0); put(2, d, 68, 336, 24, 400, .55f, 0); bar(68, 392, 340, 4, t.progress); put(3, t.gone, 68, 426, 22, 160, .7f, 0); put(4, t.left, 408, 426, 22, 180, .7f, 2);
        } else if (kind == LINE) {
            put(0, a, 512, 378, 44, 640, 1f, 1); put(1, d == null ? b : b + " \u2013 " + d, 512, 416, 26, 760, .7f, 1); put(2, null, 0, 0, 24, 1, 1f, 0);
            bar(82, 318, 860, 3, t.progress); float k = 82f + 860f * Math.max(0f, t.progress); size(knob, 16f, 16f); knob.setPosition(k - 8f, 311.5f, 0f);
            put(3, t.gone, 82, 354, 22, 200, .6f, 0); put(4, t.left, 942, 354, 22, 200, .6f, 2);
        } else if (kind == WHEEL) {
            put(0, a, 375, 236, 48, 330, 1f, 2); put(1, b, 375, 274, 27, 330, .75f, 2); put(2, d, 375, 308, 22, 320, .5f, 2); put(3, t.gone, 424, 414, 22, 120, .6f, 2); put(4, t.left, 424, 92, 22, 120, .6f, 2);
        } else if (kind == LETTERS) {
            huge(a); put(0, null, 0, 0, 60, 1, 1f, 0); put(1, b, 512, 398, 28, 620, .9f, 1); put(2, null, 0, 0, 24, 1, 1f, 0); bar(182, 414, 660, 4, t.progress); put(3, t.gone, 166, 421, 22, 110, .6f, 2); put(4, t.left, 858, 421, 22, 110, .6f, 0);
        } else if (kind == STRIPS) {
            put(0, a, 512, 362, 38, 330, 1f, 1); put(1, b, 512, 391, 24, 330, .75f, 1); put(2, null, 0, 0, 24, 1, 1f, 0); bar(342, 402, 340, 4, t.progress); put(3, t.gone, 342, 426, 20, 160, .6f, 0); put(4, t.left, 682, 426, 20, 160, .6f, 2);
        } else {
            put(2, d, 340, 158, 20, 320, .45f, 1); put(1, b, 318, 206, 30, 420, .75f, 1); put(0, a, 300, 288, 60, 500, 1f, 1);
            bar(70, 346, 460, 7, t.progress); put(3, t.gone, 70, 388, 24, 200, .6f, 0); put(4, t.left, 530, 388, 24, 200, .6f, 2);
        }
    }
    /** Wheel: the scale round the cover fills up from below */
    private void ring(boolean run, float p) {
        if (ring == null) return; int n = run ? Math.round(p * DOTS) : 0, c = EALManager.createColorCode(color), w = EALManager.createColorCode(-1);
        for (int i = 0; i < DOTS; i++) { ring[i].setVisible(run); ring[i].setModulateColor(i < n ? c : w); ring[i].setOpacity(i < n ? 1f : .25f); }
    }
    private IWrappedNode3DText title; private String said; private float titleW; private int titleZ; private static final int[] SIZES = { OwnList.HUGE, 120, 76 };
    private void huge(String s) {
        if (s == null) { if (title != null) title.setVisible(false); return; }
        if (!s.equals(said)) {
            said = s; float w = m.getTextWidth(s, small) / 28f; int k = 0; while (k < SIZES.length - 1 && w * SIZES[k] > 960f) k++; titleZ = SIZES[k]; IWrappedFont f = new WrappedFont(titleZ, small.getFontGroup()); String x = cut(m, s, f, 980f);
            m.destroy(title); title = m.createText3D(root, "own_title", x, f, 0); if (title == null) throw new IllegalStateException("no title"); titleW = m.getTextWidth(x, f);
        }
        float z = Math.min(210f, titleZ * 900f / Math.max(1f, titleW)), q = z / titleZ; title.setScale(q, q, 1f); title.setPosition(512f - titleW * q / 2f, 74f + z * .72f, 0f); title.setColor(EALManager.createColorCode(color)); title.setVisible(true);
    }
    private static String word(OwnTitle t, int i) { return t.words.size() > i ? (String) t.words.get(i) : null; }
    private static void size(IWrappedNode3DImage n, float w, float h) { n.setScale(w / n.getUnscaledWidth(), h / n.getUnscaledHeight(), 1f); }
    private void bar(float x, float y, float w, float h, float p) { if (p < 0f) return; size(track, w, h); track.setPosition(x, y, 0f); track.setOpacity(.25f); size(fill, Math.max(1f, w * Math.min(1f, p)), h); fill.setPosition(x, y, 0f); }
    /** where the picture stands: x, y, edge */
    private void picture(IWrappedTexture c, boolean radio) {
        boolean on = c != null && c.getTexture() != null && !(radio && (kind == WHEEL || kind == LETTERS)); if (radio && title != null) title.setVisible(false); cover.setVisible(on); if (mirror != null) mirror.setVisible(on); if (shade != null) shade.setVisible(on && (!radio || kind == STAGE || made == OwnTheme.NIGHT)); if (!on) return;
        cover.setTexture(c, true, this); if (mirror != null) mirror.setTexture(c, true, this);
        boolean small = radio && made != OwnTheme.NIGHT; float e = kind == FRONT ? (small ? 220f : 480f) : kind == LINE ? (radio ? 200f : 230f) : 230f, x = kind == FRONT ? (small ? 736f : 544f) : kind == LINE ? 512f - e / 2f : 672f, y = kind == FRONT ? (small ? 130f : 0f) : kind == LINE ? (radio ? 110f : 318f - e) : 106f;
        boolean full = kind == FRONT && !small || kind == STAGE; if (kind == STAGE) { e = 480f; x = 544f; y = 0f; }
        if (kind == WHEEL) { e = 330f; x = 612f; y = 75f; } if (kind == LETTERS) { e = 214f; x = 405f; y = 152f; } if (kind == STRIPS) { e = 340f; x = 342f; y = -20f; }
        float w = c.getWidth(), h = c.getHeight(), q = e / Math.max(1f, Math.max(w, h)), dx = (e - w * q) / 2f, dy = kind == FRONT || kind == STAGE ? (e - h * q) / 2f : e - h * q; // on the line and on the road it stands on its lower edge
        cover.setScale(q, q, 1f); cover.setPosition(x + dx, y + dy, 0f);
        if (full) { size(shade, 360f, h * q); shade.setPosition(x + dx - 122f, y + dy, 0f); }
        if (mirror != null) { mirror.setScale(q, q, 1f); mirror.setPosition(x + dx, y + e + 3f, 0f); mirror.setOpacity(.16f); }
    }
    /** words with their base line at y; at = 0: from x on, 1: round x, 2: up to x; smaller if too long, and cut if that is not enough */
    private void put(int i, String s, float x, float y, float z, float wide, float seen, int at) {
        Words o = words[i]; if (s == null) { if (o.n != null) o.n.setVisible(false); return; }
        boolean large = z > 30f; float full = large ? 60f : 28f, least = large ? .52f : .8f; IWrappedFont f = large ? big : small;
        if (!s.equals(o.is)) { o.is = s; o.said = cut(m, s, f, wide / (z * least) * full); if (o.n == null) o.n = m.createText3D(root, "own_words", o.said, f, 5); else o.n.setText(o.said, f); if (o.n == null) throw new IllegalStateException("no words"); o.w = m.getTextWidth(o.said, f); o.n.setColor(EALManager.createColorCode(-1)); }
        float q = Math.min(z / full, wide / Math.max(1f, o.w)); o.n.setScale(q, q, 1f); o.n.setPosition(x - o.w * q * at / 2f, y, 0f); o.n.setOpacity(seen); o.n.setVisible(true);
    }
    static String cut(EALManager m, String s, IWrappedFont f, float wide) {
        wide = Math.min(wide, 1000f); // the MMI draws no wider words
        if (m.getTextWidth(s, f) <= wide) return s; int a = 0, b = s.length();
        while (b - a > 1) { int k = (a + b) / 2; if (m.getTextWidth(s.substring(0, k).trim() + "\u2026", f) <= wide) a = k; else b = k; }
        return s.substring(0, a).trim() + "\u2026";
    }
    public void drop() { m.destroy(title); m.destroy(wide); m.destroy(top); m.destroy(mark); if (ring != null) for (int i = 0; i < DOTS; i++) m.destroy(ring[i]); for (int i = 0; i < words.length; i++) m.destroy(words[i].n); m.destroy(cover); m.destroy(mirror); m.destroy(shade); m.destroy(track); m.destroy(fill); m.destroy(knob); m.destroy(root); }
}
