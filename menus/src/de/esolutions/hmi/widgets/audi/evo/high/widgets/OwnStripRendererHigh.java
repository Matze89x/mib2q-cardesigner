package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.base.widgets.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
/** The strip at the lower edge with what is playing: its one line (closed) and its list (open). The list, which waits below the screen while the strip is closed, is not drawn there. */
public class OwnStripRendererHigh extends ContainerRendererHigh {
    private static final float CLOSED = 431f, MOVING = 400f; private final boolean list;
    public OwnStripRendererHigh(ContainerController c, boolean list) { super(c); this.list = list; }
    private float height() { float y = 0f; for (IWrappedNode3D n = node.getParent(); n != null; n = n.getParent()) y += n.getY(); return y; }
    /** 1: closed, 0: open or far on its way */
    private static float up(float y) { return Math.max(0f, Math.min(1f, (y - MOVING) / (CLOSED - MOVING))); }
    /** the MMI's other way to show it, past applyProperties */
    public void setVisibleDirect(boolean b) {
        if (b && list && OwnTheme.on() && node != null && node.isValid()) try { b = up(height()) < .95f; } catch (Throwable t) { OwnTheme.fail("strip", t); }
        super.setVisibleDirect(b);
    }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc);
        if (OwnTheme.on()) try {
            float y = height(), up = up(y);
            if (list && up >= .95f) node.setVisible(false);
        } catch (Throwable t) { OwnTheme.fail("strip", t); }
    }
    private static void again(AbstractWidgetController w) { if (w != null && w.getRenderer() instanceof OwnStripRendererHigh) { OwnStripRendererHigh r = (OwnStripRendererHigh) w.getRenderer(); if (r.node != null && r.node.isValid()) r.applyProperties(null); } }
    static void place(EntertainmentDrawerContentController c) { again(c.getIcon()); again(c.getMain()); }
}
