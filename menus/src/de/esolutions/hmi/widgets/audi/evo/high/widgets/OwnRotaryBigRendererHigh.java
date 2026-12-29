package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.LabelController;
import de.esolutions.hmi.widgets.audi.evo.widgets.RotaryController;
import java.util.List;
/** The dial on the pages for brightness, bass and so on: the value as a large number above a line, which ends where the MMI's words for less and more stand.
 *  The dials with pictures, colours or distances in them stay the MMI's. */
public class OwnRotaryBigRendererHigh extends RotaryBigRendererHigh {
    private static final float W = 400f, Y = 163f, CX = 127f;   // the MMI places the dial by its corner
    private final RotaryController dial; private IWrappedNode3D own; private IWrappedNode3DImage track, fill, knob; private IWrappedNode3DText number; private IWrappedFont font; private String said; private int made; private boolean middle, mine;
    public OwnRotaryBigRendererHigh(RotaryController c) { super(c); dial = c; }
    public void setShowMedialPosition(boolean b) { super.setShowMedialPosition(b); middle = b; }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc);
        try {
            if (own != null && made != OwnTheme.now()) drop();
            mine = OwnTheme.on() && getRotaryType() == ROTARY_BIG_TYPE_DEFAULT && dial.getMaxPosition() > dial.getMinPosition() && dial.getScaleFactor() == 1f;
            if (!mine) { if (own != null) { drop(); super.applyVisibility(true); } return; }
            draw(rc);
        } catch (Throwable t) { mine = false; OwnTheme.fail("dial", t); try { drop(); super.applyVisibility(true); } catch (Throwable x) { OwnTheme.say("while clearing: " + x); } }
    }
    private void draw(RedrawContextHigh rc) {
        EALManager m = getEALManager();
        if (own == null) {
            made = OwnTheme.now(); own = m.createNode3D(node.getParent(), "own_dial", 1f, 1f, node.getNodeIndex()); if (own == null) throw new IllegalStateException("no dial node");
            track = OwnList.image(m, own, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0, this); fill = OwnList.image(m, own, "white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1, this); knob = OwnList.image(m, own, "dot.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2, this);
            font = OwnFont.of(72, null, getInheritedFont()); said = null; OwnTheme.say("dial at " + dial.getX() + " " + dial.getY() + ", " + dial.getMinPosition() + " to " + dial.getMaxPosition() + " by " + dial.getStep() + " middle " + dial.getMedPositon() + (middle ? " shown" : ""));
        }
        super.applyVisibility(false); own.setVisible(true); own.setPosition(node.getX() + CX, node.getY(), 0f); own.setOpacity(node.getOpacity());
        int lo = dial.getMinPosition(), hi = dial.getMaxPosition(), v = Math.max(lo, Math.min(hi, dial.getValue())), mid = middle ? dial.getMedPositon() : lo, step = Math.max(1, dial.getStep()), n = Math.round((v - mid) / (float) step);
        float a = W * (mid - lo) / (hi - lo) - W / 2f, b = W * (v - lo) / (hi - lo) - W / 2f, x = Math.min(a, b), w = Math.max(1f, Math.abs(b - a));
        boolean theirs = written(); float at = theirs ? Y + 12f : Y;   // their unit reaches further down
        size(track, W, 4f); track.setPosition(-W / 2f, at, 0f); track.setOpacity(.25f); size(fill, w, 4f); fill.setPosition(x, at, 0f);
        size(knob, 18f, 18f); knob.setPosition(b - 9f, at + 2f - 9f, 0f); int c = EALManager.createColorCode(color()); fill.setModulateColor(c); knob.setModulateColor(c);
        String s = middle ? (n > 0 ? "+" + n : String.valueOf(n)) : Math.round(100f * (v - lo) / (hi - lo)) + " %";
        if (theirs) s = "";
        if (number == null) number = OwnFont.text(m, own, "own_number", s, font, 2); else if (!s.equals(said)) OwnFont.set(number, s, font);
        said = s; number.setColor(EALManager.createColorCode(-1)); number.setPosition(-OwnFont.width(m, s, font) / 2f, 128f, 0f);
    }
    /** Whether the page writes the value there itself, with its unit: the speed warning, the parking heater, a trailer's top speed. Hidden words count, too: at "off" they are gone. */
    private boolean written() {
        List l = dial.getParent() == null ? null : dial.getParent().getChildren();
        for (int i = 0; l != null && i < l.size(); i++) if (l.get(i) instanceof LabelController) {
            LabelController w = (LabelController) l.get(i); float x = w.getX() + w.getWidth() / 2f - dial.getX() - CX, y = w.getY() + w.getHeight() / 2f - dial.getY();
            if (Math.abs(x) < 40f && y > 60f && y < Y + 10f) return true;
        }
        return false;
    }
    /** the function's colour, as the chosen line of the lists has it: the second of the page's palette that is not a grey, else white */
    private int color() {
        int[] all = getInitContext().getScreen().getCurrentColorPalette(); if (palette == null) { StringBuffer b = new StringBuffer("palette"); for (int i = 0; all != null && i < all.length; i++) b.append(' ').append(Integer.toHexString(all[i])); OwnTheme.say(palette = b.toString()); }
        for (int i = 0; all != null && i < all.length; i++) { int r = all[i] >> 16 & 255, g = all[i] >> 8 & 255, b = all[i] & 255; if (Math.max(r, Math.max(g, b)) > 150 && Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 90) return all[i]; }
        return -1;
    }
    private String palette;
    private static void size(IWrappedNode3DImage n, float w, float h) { n.setScale(w / n.getUnscaledWidth(), h / n.getUnscaledHeight(), 1f); }
    protected void applyVisibility(boolean b) { super.applyVisibility(b && !mine); if (own != null) own.setVisible(b); }
    private void drop() { EALManager m = getEALManager(); IWrappedNode3D o = own; own = null; if (o == null || m == null) return; m.destroy(number); m.destroy(track); m.destroy(fill); m.destroy(knob); m.destroy(o); number = null; }
    public void disconnect() { try { drop(); } catch (Throwable t) { OwnTheme.fail("clearing", t); } super.disconnect(); }
}
