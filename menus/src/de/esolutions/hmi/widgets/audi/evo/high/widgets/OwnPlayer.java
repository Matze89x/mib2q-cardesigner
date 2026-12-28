package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.menu.OwnMenuRendererHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.*;
/** The piece that is playing and the running station's picture, in all designs alike: a cover fills the right side and fades into the black, the words large
 *  beside it. A station's logo, which is wider than high, stands there whole. */
public class OwnPlayer {
    public final int made = OwnTheme.now(); private final EALManager m; private final IWrappedNode3D root; private final IWrappedFont like;
    private final IWrappedNode3DImage cover, shade, behind, track, fill; private final Words[] words = { new Words(), new Words(), new Words(), new Words(), new Words() }; private int color;
    private static class Words { IWrappedNode3DText n; String is, said; float w; }
    public OwnPlayer(EALManager m, IWrappedNode3D parent, IWrappedFont font, Object owner) {
        this.m = m; this.owner = owner; root = m.createNode3D(parent, "own_player", OwnScreen.WIDE, 480f, 41); if (root == null) throw new IllegalStateException("no player node");
        like = font;
        behind = image("white.png", 0); behind.setModulateColor(EALManager.createColorCode(0xff000000)); OwnPage.size(behind, OwnScreen.WIDE, 480f); cover = image("white.png", 1); shade = image(made == OwnTheme.HALO ? "mask.png" : "cover_left.png", 2); if (made == OwnTheme.HALO) halo = new OwnHalo(m, root, 3, null, OwnHalo.COVER, owner); track = image("white.png", 2); fill = image("white.png", 3);
        OwnTheme.say("player");
    }
    private OwnHalo halo; /* the cover is round, the ring of light around it shows how far the piece has played */
    private final Object owner; private IWrappedNode3DImage image(String name, int index) { return OwnList.image(m, root, name, HMIImage.PIXEL_FORMAT_RGBA8888, index, owner); }
    /** a part of a page has changed that the page draws; true: the part itself is not to be seen */
    static boolean changed(AbstractWidget w) {
        if (!OwnTheme.on()) return false;
        for (AbstractWidget p = w.getParent(); p != null; p = p.getParent()) if (p instanceof MenuController) { Object r = ((MenuController) p).getRenderer(); if (!(r instanceof OwnMenuRendererHigh)) return false; ((OwnMenuRendererHigh) r).own(); return ((OwnMenuRendererHigh) r).drawn(); }
        return false;
    }
    public void show(boolean b) { root.setVisible(b); }
    /** t: the piece, null for the radio, where the page itself has the words and only the picture is wanted */
    public void draw(OwnTitle t, IWrappedTexture c, float x, float y, int colour) {
        root.setVisible(true); root.setPosition(-x, -y, 0f); root.setOpacity(t == null ? 1f : t.seen);
        if (colour != color) { color = colour; fill.setModulateColor(EALManager.createColorCode(colour)); }
        picture(c, t == null); if (halo != null) { halo.show(t != null || c != null && c.getTexture() != null); halo.set(t != null && t.progress >= 0f ? 90f - 360f * Math.min(1f, t.progress) : 60f, colour, 1f); } boolean run = t != null && t.progress >= 0f; track.setVisible(run); fill.setVisible(run);
        if (t == null) { for (int i = 0; i < words.length; i++) if (words[i].n != null) words[i].n.setVisible(false); return; }
        float left = OwnPage.LEFT, wide = OwnScreen.of(440f, 345f), words = OwnScreen.of(470f, 355f); put(0, word(t, 0), left, 236, 60, words, 1f, 0); put(1, word(t, 1), left, 284, 30, words, .75f, 0); put(2, word(t, 2), left, 322, 24, words, .5f, 0);
        put(3, t.gone, left, 408, 22, 200, .6f, 0); put(4, t.left, left + wide, 408, 22, 200, .6f, 2); if (!run) return;
        OwnPage.size(track, wide, 5f); track.setPosition(left, 372f, 0f); track.setOpacity(.25f); OwnPage.size(fill, Math.max(1f, wide * Math.min(1f, t.progress)), 5f); fill.setPosition(left, 372f, 0f);
    }
    private static String word(OwnTitle t, int i) { return t.words.size() > i ? (String) t.words.get(i) : null; }
    private void picture(IWrappedTexture c, boolean radio) {
        boolean on = c != null && c.getTexture() != null; float w = on ? c.getWidth() : 1f, h = on ? c.getHeight() : 1f; boolean whole = radio && w > 1.2f * h; cover.setVisible(on); shade.setVisible(on && !whole); behind.setVisible(on && (!whole || halo != null)); if (!on) return;
        cover.setTexture(c, true, this); boolean round = halo != null; float mid = OwnHalo.COVER[0], e = round ? whole ? OwnScreen.of(236f, 208f) : OwnScreen.of(312f, 274f) : whole ? OwnScreen.of(360f, 300f) : OwnScreen.of(480f, 430f), x = round ? mid - e / 2f : whole ? OwnScreen.of(612f, 470f) : OwnScreen.WIDE - e, q = e / Math.max(1f, Math.max(w, h)), dx = (e - w * q) / 2f, y = (round ? 214f : whole ? 240f : OwnScreen.of(240f, 215f)) - h * q / 2f;
        cover.setScale(q, q, 1f); cover.setPosition(x + dx, y, 0f); if (round) { float s = OwnScreen.of(340f, 299f); OwnPage.size(shade, s, s); shade.setPosition(mid - s / 2f, 214f - s / 2f, 0f); return; } OwnPage.size(shade, 360f, h * q); shade.setPosition(x + dx - 122f, y, 0f);
    }
    /** words with their base line at y; at = 0: from x on, 1: round x, 2: up to x; smaller if too long, and cut if that is not enough */
    private void put(int i, String s, float x, float y, float z, float wide, float seen, int at) {
        Words o = words[i]; if (s == null) { if (o.n != null) o.n.setVisible(false); return; }
        boolean large = z > 30f; float full = large ? 60f : 28f, least = large ? .52f : .8f; IWrappedFont f = OwnFont.of(large ? 60 : 28, s, like);
        if (!s.equals(o.is)) { o.is = s; o.said = cut(m, s, f, wide / (z * least) * full); if (o.n == null) o.n = OwnFont.text(m, root, "own_words", o.said, f, 5); else OwnFont.set(o.n, o.said, f); if (o.n == null) throw new IllegalStateException("no words"); o.w = OwnFont.width(m, o.said, f); o.n.setColor(EALManager.createColorCode(-1)); }
        float q = Math.min(z / full, wide / Math.max(1f, o.w)); o.n.setScale(q, q, 1f); o.n.setPosition(x - o.w * q * at / 2f, y, 0f); o.n.setOpacity(seen); o.n.setVisible(true);
    }
    static String cut(EALManager m, String s, IWrappedFont f, float wide) {
        wide = Math.min(wide, 1000f); // the MMI draws no wider words
        if (OwnFont.width(m, s, f) <= wide) return s; int a = 0, b = s.length();
        while (b - a > 1) { int k = (a + b) / 2; if (OwnFont.width(m, s.substring(0, k).trim() + "\u2026", f) <= wide) a = k; else b = k; }
        return s.substring(0, a).trim() + "\u2026";
    }
    public void drop() { if (halo != null) halo.drop(); for (int i = 0; i < words.length; i++) m.destroy(words[i].n); m.destroy(cover); m.destroy(behind); m.destroy(shade); m.destroy(track); m.destroy(fill); m.destroy(root); }
}
