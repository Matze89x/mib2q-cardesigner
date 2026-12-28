package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.graphics.eal.api.IFontGroup;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import java.io.File;
import java.util.*;
/** Each design's own typeface. The MMI loads 15 at most, its own ones included, and after that draws no words at all: so all of ours are in one file
 *  (menus/fonts.py), each on characters of its own from U+E000 on, and a word is put into those before it is drawn. They only have the Latin letters: a word
 *  with any other one is drawn in the MMI's typeface, and so is everything if the file is not there or cannot be read. */
final class OwnFont extends WrappedFont {
    private static final int STEP = 0x160; private static final String RARE = "\u0114\u0115\u0124\u0125\u012c\u0132\u0133\u0138\u013f\u0140\u0149\u014e\u017f\u00ad", MORE = "\u0218\u0219\u021a\u021b\u2013\u2014\u2018\u2019\u201a\u201c\u201d\u201e\u2022\u2026\u20ac";
    private static final Map fonts = new HashMap(); private static IFontGroup all; private static boolean tried; private final int style;
    private OwnFont(int size, IFontGroup g, int style) { super(size, g); this.style = style; }
    /** whose typeface a design has, in the order of OwnTheme.NAMES; ' ': the MMI's */
    private static final String FACES = " bacdefgh cbb";
    private static int place(char c) { return RARE.indexOf(c) >= 0 ? -1 : c >= 0x20 && c < 0x7f ? c - 0x20 : c >= 0xa0 && c < 0x180 ? c - 0xa0 + 95 : MORE.indexOf(c) < 0 ? -1 : 319 + MORE.indexOf(c); }
    private static boolean fits(String s) { for (int i = 0; i < s.length(); i++) if (place(s.charAt(i)) < 0) return false; return true; }
    private static IFontGroup all() {
        if (tried) return all; tried = true; String f = OwnTheme.DIR + "fonts.ttf";
        try { if (new File(f).exists()) { IFontGroup g = new IFontGroup(EALManager.getManager()); if (g.addFont(f) != null) all = g; } OwnTheme.say("typefaces " + (all != null)); } catch (Throwable t) { all = null; OwnTheme.say("no typefaces: " + t); }
        return all;
    }
    /** the design's typeface in this size for these words (null: numbers); like: the MMI's own */
    static synchronized IWrappedFont of(int size, String words, IWrappedFont like) {
        int style = OwnTheme.now() < 1 ? -1 : FACES.charAt(OwnTheme.now()) - 'a'; IFontGroup g = style < 0 || words != null && !fits(words) ? null : all();
        if (g != null) style = 2 * style + (size < 34 ? 1 : 0); else { style = -1; g = like.getFontGroup(); }
        List key = Arrays.asList(new Object[] { new Integer(style), new Integer(size), style < 0 ? (Object) g : "" }); IWrappedFont f = (IWrappedFont) fonts.get(key);
        if (f == null) { f = style < 0 ? new WrappedFont(size, g) : new OwnFont(size, g, style); fonts.put(key, f); } return f;
    }
    /** the words as this typeface has them */
    private static String as(String s, IWrappedFont f) {
        if (!(f instanceof OwnFont) || !fits(s)) return s;
        char[] c = s.toCharArray(); for (int i = 0; i < c.length; i++) c[i] = (char) (0xe000 + ((OwnFont) f).style * STEP + place(c[i])); return new String(c);
    }
    static IWrappedNode3DText text(EALManager m, IWrappedNode3D in, String name, String s, IWrappedFont f, int index) { return m.createText3D(in, name, as(s, f), f, index); }
    static void set(IWrappedNode3DText n, String s, IWrappedFont f) { n.setText(as(s, f), f); }
    static int width(EALManager m, String s, IWrappedFont f) { return m.getTextWidth(as(s, f), f); }
}
