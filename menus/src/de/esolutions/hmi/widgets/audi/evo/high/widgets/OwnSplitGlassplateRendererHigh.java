package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
/** The box in the middle of the bottom line (what is playing): only its words while it is closed, the MMI's frame once it is pulled open. */
public class OwnSplitGlassplateRendererHigh extends SplitGlassplateRendererHigh {
    private final SplitGlassplateController box; private IWrappedNode3D words; private float was = -1f;
    public OwnSplitGlassplateRendererHigh(SplitGlassplateController c) { super(c); box = c; }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc);
        try {
            if (words == null) { words = getEALManager().createNode3D(node.getParent(), "own_playing", 1f, 1f, node.getNodeIndex()); }
            words.setVisible(true); words.setPosition(node.getX(), node.getY(), 0f); words.setOpacity(node.getOpacity());
            float y = 0f; for (IWrappedNode3D n = node; n != null; n = n.getParent()) y += n.getY();
            if (y != was) { was = y; OwnTheme.say("box " + box.getWidth() + " wide at " + y); }
            if (OwnTheme.on() && y > 400f) super.applyVisibility(false);
            for (java.util.Iterator i = box.getParent().getChildren().iterator(); i.hasNext();) { Object c = i.next(); if (c instanceof de.esolutions.hmi.widgets.audi.evo.widgets.EntertainmentDrawerContentController) OwnStripRendererHigh.place((de.esolutions.hmi.widgets.audi.evo.widgets.EntertainmentDrawerContentController) c); }
        } catch (Throwable t) { OwnTheme.fail("box", t); }
    }
    protected void applyVisibility(boolean b) { super.applyVisibility(b); if (words != null) words.setVisible(b); }
    public void prepareRedrawContextForChildren(RedrawContext rc, AbstractWidget w) { super.prepareRedrawContextForChildren(rc, w); if (words != null) ((RedrawContextHigh) rc).parentNode = words; }
    public void disconnect() { if (words != null && getEALManager() != null) getEALManager().destroy(words); words = null; super.disconnect(); }
}
