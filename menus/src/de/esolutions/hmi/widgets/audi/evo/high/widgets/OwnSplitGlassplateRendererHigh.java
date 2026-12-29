package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
/** The box in the middle of the bottom line (what is playing): only its words, on a soft shadow across the screen, while it is closed, the MMI's frame once it is pulled open. */
public class OwnSplitGlassplateRendererHigh extends SplitGlassplateRendererHigh {
    private final SplitGlassplateController box; private IWrappedNode3D words; private IWrappedNode3DImage foot; private float was = -1f; private static OwnSplitGlassplateRendererHigh last;
    public OwnSplitGlassplateRendererHigh(SplitGlassplateController c) { super(c); box = c; }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc); last = this; frame();
    }
    /** another design was chosen */
    static void again() { if (last == null || last.node == null || !last.node.isValid() || last.words == null || !last.words.isVisible()) return; last.plates(); last.frame(); }
    private void plates() { super.applyVisibility(true); }
    private void frame() {
        try {
            if (words == null) { words = getEALManager().createNode3D(node.getParent(), "own_playing", 1f, 1f, node.getNodeIndex() + 1); }
            words.setVisible(true); words.setPosition(node.getX(), node.getY(), 0f); words.setOpacity(node.getOpacity());
            float y = 0f; for (IWrappedNode3D n = node; n != null; n = n.getParent()) y += n.getY();
            if (y != was) { was = y;  OwnTheme.say("box " + box.getWidth() + " wide at " + y); }
            boolean closed = OwnTheme.on() && y > 400f; if (closed) super.applyVisibility(false);
            if (foot == null && closed) { foot = OwnList.image(getEALManager(), node.getParent(), "dark.png", HMIImage.PIXEL_FORMAT_RGBA8888, node.getNodeIndex(), this); foot.setScale(OwnScreen.WIDE / foot.getUnscaledWidth(), 52f / foot.getUnscaledHeight(), 1f); }
            if (foot != null) { float x = 0f; for (IWrappedNode3D n = node; n != null; n = n.getParent()) x += n.getX(); foot.setVisible(closed); foot.setPosition(node.getX() - x, node.getY() - y + 428f, 0f); foot.setOpacity(node.getOpacity()); }
            for (java.util.Iterator i = box.getParent().getChildren().iterator(); i.hasNext();) { Object c = i.next(); if (c instanceof de.esolutions.hmi.widgets.audi.evo.widgets.EntertainmentDrawerContentController) OwnStripRendererHigh.place((de.esolutions.hmi.widgets.audi.evo.widgets.EntertainmentDrawerContentController) c); }
        } catch (Throwable t) { OwnTheme.fail("box", t); }
    }
    protected void applyVisibility(boolean b) { super.applyVisibility(b); if (words != null) words.setVisible(b); if (foot != null && !b) foot.setVisible(false); }
    public void prepareRedrawContextForChildren(RedrawContext rc, AbstractWidget w) { super.prepareRedrawContextForChildren(rc, w); if (words != null) ((RedrawContextHigh) rc).parentNode = words; }
    public void disconnect() { if (words != null && getEALManager() != null) { getEALManager().destroy(words); getEALManager().destroy(foot); } words = null; foot = null; if (last == this) last = null; super.disconnect(); }
}
