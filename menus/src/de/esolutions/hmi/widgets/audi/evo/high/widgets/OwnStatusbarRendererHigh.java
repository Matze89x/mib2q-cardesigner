package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
/** The bottom line with clock and signs: in our designs without the MMI's plates to the left and right (OwnSplitGlassplateRendererHigh has a soft shadow in their place). The designs keep everything of theirs above FLOOR. */
public class OwnStatusbarRendererHigh extends StatusbarRendererHigh {
    private static OwnStatusbarRendererHigh last; private IWrappedNode3D words; public static final float FLOOR = 430f;
    public OwnStatusbarRendererHigh(StatusbarControllerHigh c) { super(c); }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc); last = this;
        try {
            if (words == null) words = getEALManager().createNode3D(node.getParent(), "own_status", 1f, 1f, node.getNodeIndex());
            words.setVisible(true); words.setPosition(0f, 0f, 0f); /* what stands on the bar has its places on the screen, not on the bar */ words.setOpacity(node.getOpacity());
            plates();
        } catch (Throwable t) { OwnTheme.fail("status", t); }
    }
    private void plates() { super.applyVisibility(!OwnTheme.on()); }
    /** another design was chosen on the page top */
    public static void again(AbstractWidget top) { try { if (last != null && last.words != null && last.node != null && last.node.isValid()) last.plates(); OwnSplitGlassplateRendererHigh.again(); if (last != null) OwnGlassplateRendererHigh.dials(top, last.getEALManager()); } catch (Throwable t) { OwnTheme.fail("status", t); } }
    protected void applyVisibility(boolean b) { super.applyVisibility(b && !OwnTheme.on()); if (words != null) words.setVisible(b); }
    public void prepareRedrawContextForChildren(RedrawContext rc, AbstractWidget w) { super.prepareRedrawContextForChildren(rc, w); if (words != null) ((RedrawContextHigh) rc).parentNode = words; }
    public void disconnect() { if (last == this) last = null; if (words != null && getEALManager() != null) getEALManager().destroy(words); words = null; super.disconnect(); }
}
