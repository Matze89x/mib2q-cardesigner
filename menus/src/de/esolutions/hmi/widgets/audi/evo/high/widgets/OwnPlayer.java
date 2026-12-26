package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.menu.OwnMenuRendererHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.*;
/** The piece that is playing and the running station's picture, in the themes' own layouts:
 *  Front (b): the cover fills the right side and fades into the black, the words large beside it.
 *  Silhouette (a): the cover stands on the line, which is the progress.
 *  Horizon (c): the cover stands on the road, the progress glows on the floor. */
public class OwnPlayer {
    private static final int FRONT = 1, LINE = 2, ROAD = 3;
    public final int made = OwnTheme.now(); private final int kind = made; private final EALManager m; private final IWrappedNode3D root; private final IWrappedFont big, small;
    private final IWrappedNode3DImage cover, mirror, shade, track, fill, knob; private final Words[] words = { new Words(), new Words(), new Words(), new Words(), new Words() }; private int color;
    private class Words { IWrappedNode3DText n; String is, said; float w; boolean large; }
    public OwnPlayer(EALManager m, IWrappedNode3D parent, IWrappedFont font, Object owner) {
        this.m = m; root = m.createNode3D(parent, "own_player", 1024f, 480f, 41); if (root == null) throw new IllegalStateException("no player node");
        big = new WrappedFont(60, font.getFontGroup()); small = new WrappedFont(28, font.getFontGroup());
        cover = image("white.png", 1, owner); mirror = kind == ROAD ? image("white.png", 1, owner) : null; if (mirror != null) mirror.mirrorY();
        shade = kind == FRONT ? image("cover_left.png", 2, owner) : null;
        track = image("white.png", 2, owner); fill = image("white.png", 3, owner); knob = image("dot.png", 4, owner);
        OwnTheme.say("player");
    }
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
        if (colour != color) { color = colour; fill.setModulateColor(EALManager.createColorCode(colour)); }
        picture(c, t == null); boolean run = t != null && t.progress >= 0f; track.setVisible(run); fill.setVisible(run); knob.setVisible(run && kind == LINE);
        if (t == null) { for (int i = 0; i < words.length; i++) if (words[i].n != null) words[i].n.setVisible(false); return; }
        String a = word(t, 0), b = word(t, 1), d = word(t, 2);
        if (kind == FRONT) {
            put(0, a, 68, 236, 60, 470, 1f, 0); put(1, b, 68, 284, 30, 470, .75f, 0); put(2, d, 68, 322, 24, 470, .5f, 0);
            bar(68, 372, 440, 5, t.progress); put(3, t.gone, 68, 408, 22, 200, .6f, 0); put(4, t.left, 508, 408, 22, 200, .6f, 2);
        } else if (kind == LINE) {
            put(0, a, 512, 394, 44, 640, 1f, 1); put(1, d == null ? b : b + " \u2013 " + d, 512, 434, 26, 760, .7f, 1); put(2, null, 0, 0, 24, 1, 1f, 0);
            bar(82, 330, 860, 3, t.progress); float k = 82f + 860f * Math.max(0f, t.progress); size(knob, 16f, 16f); knob.setPosition(k - 8f, 323.5f, 0f);
            put(3, t.gone, 82, 366, 22, 200, .6f, 0); put(4, t.left, 942, 366, 22, 200, .6f, 2);
        } else {
            put(2, d, 340, 158, 20, 320, .45f, 1); put(1, b, 318, 206, 30, 420, .75f, 1); put(0, a, 300, 288, 60, 500, 1f, 1);
            bar(70, 346, 460, 7, t.progress); put(3, t.gone, 70, 388, 24, 200, .6f, 0); put(4, t.left, 530, 388, 24, 200, .6f, 2);
        }
    }
    private static String word(OwnTitle t, int i) { return t.words.size() > i ? (String) t.words.get(i) : null; }
    private static void size(IWrappedNode3DImage n, float w, float h) { n.setScale(w / n.getUnscaledWidth(), h / n.getUnscaledHeight(), 1f); }
    private void bar(float x, float y, float w, float h, float p) { if (p < 0f) return; size(track, w, h); track.setPosition(x, y, 0f); track.setOpacity(.25f); size(fill, Math.max(1f, w * Math.min(1f, p)), h); fill.setPosition(x, y, 0f); }
    /** where the picture stands: x, y, edge */
    private void picture(IWrappedTexture c, boolean radio) {
        boolean on = c != null && c.getTexture() != null; cover.setVisible(on); if (mirror != null) mirror.setVisible(on); if (shade != null) shade.setVisible(on && !radio); if (!on) return;
        cover.setTexture(c, true, this); if (mirror != null) mirror.setTexture(c, true, this);
        float e = kind == FRONT ? (radio ? 220f : 480f) : kind == LINE ? (radio ? 200f : 230f) : 230f, x = kind == FRONT ? (radio ? 736f : 544f) : kind == LINE ? 512f - e / 2f : 672f, y = kind == FRONT ? (radio ? 130f : 0f) : kind == LINE ? (radio ? 116f : 330f - e) : 106f;
        float w = c.getWidth(), h = c.getHeight(), q = e / Math.max(1f, Math.max(w, h)), dx = (e - w * q) / 2f, dy = kind == FRONT ? (e - h * q) / 2f : e - h * q; // on the line and on the road it stands on its lower edge
        cover.setScale(q, q, 1f); cover.setPosition(x + dx, y + dy, 0f);
        if (kind == FRONT && !radio) { size(shade, 360f, h * q); shade.setPosition(x + dx - 122f, y + dy, 0f); }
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
    public void drop() { for (int i = 0; i < words.length; i++) m.destroy(words[i].n); m.destroy(cover); m.destroy(mirror); m.destroy(shade); m.destroy(track); m.destroy(fill); m.destroy(knob); m.destroy(root); }
}
