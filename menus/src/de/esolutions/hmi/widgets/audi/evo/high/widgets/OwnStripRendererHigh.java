package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.base.widgets.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
/** The strip at the lower edge with what is playing: its one line (closed) and its list (open). Silhouette has its own words down there, so the closed line stands at the top beside the title;
 *  the list, which waits below the screen while the strip is closed, is not drawn there (it can leave a dark bar over the page). */
public class OwnStripRendererHigh extends ContainerRendererHigh {
    private static final float CLOSED = 431f, MOVING = 400f; private final boolean list;
    public OwnStripRendererHigh(ContainerController c, boolean list) { super(c); this.list = list; }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc);
        if (OwnTheme.on()) try {
            float y = 0f; for (IWrappedNode3D n = node.getParent(); n != null; n = n.getParent()) y += n.getY();
            float up = Math.max(0f, Math.min(1f, (y - MOVING) / (CLOSED - MOVING)));
            if (list) { if (up >= .95f) node.setVisible(false); return; }
            if (!OwnTheme.NAMES[OwnTheme.now()].equals("a") || up == 0f) return;
            if (up > .5f) node.setPosition(node.getX() + 188f, node.getY() - y + 20f, 0f);
            node.setOpacity(node.getOpacity() * Math.abs(2f * up - 1f));
        } catch (Throwable t) { OwnTheme.fail("strip", t); }
    }
    private static void again(AbstractWidgetController w) { if (w != null && w.getRenderer() instanceof OwnStripRendererHigh) { OwnStripRendererHigh r = (OwnStripRendererHigh) w.getRenderer(); if (r.node != null && r.node.isValid()) r.applyProperties(null); } }
    static void place(EntertainmentDrawerContentController c) { again(c.getIcon()); again(c.getMain()); }
}
