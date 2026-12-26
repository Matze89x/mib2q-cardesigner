package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.OwnTheme;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
/** The chosen line of every list. */
public class OwnFocusCursorRendererHigh extends FocusCursorRendererHigh {
    private OwnMark mark;
    public OwnFocusCursorRendererHigh(CursorController c) { super(c); }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc);
        if (controller.getParent() instanceof de.esolutions.hmi.widgets.audi.evo.widgets.menu.MenuController) {
            Object r = ((de.esolutions.hmi.widgets.audi.evo.widgets.menu.MenuController) controller.getParent()).getRenderer();
            if (r instanceof de.esolutions.hmi.widgets.audi.evo.high.widgets.menu.OwnMenuRendererHigh) ((de.esolutions.hmi.widgets.audi.evo.high.widgets.menu.OwnMenuRendererHigh) r).own();
        }
        try {
            if (mark != null && (!OwnTheme.on() || mark.made != OwnTheme.now())) drop();
            if (!OwnTheme.on()) return;
            if (mark == null) mark = new OwnMark(getEALManager(), node, this);
            super.applyVisibility(false); mark.put(controller.getX(), controller.getY(), controller.getWidth(), controller.getHeight(), controller.getRenderOpacity(), rc.getColor(controller.isGrayedOut() ? 2 : controller.getCurrentVisState()),
                controller instanceof FocusCursorController && ((FocusCursorController) controller).shouldShowOptionsIcon());
        } catch (Throwable t) { OwnTheme.fail("cursor", t); try { drop(); super.applyVisibility(true); } catch (Throwable x) { OwnTheme.say("while clearing: " + x); } }
    }
    protected void applyVisibility(boolean b) { super.applyVisibility(b); if (mark != null) mark.show(b); }
    private void drop() { OwnMark o = mark; mark = null; if (o != null && getEALManager() != null) o.drop(); }
    public void disconnect() { try { drop(); } catch (Throwable t) { OwnTheme.fail("clearing", t); } super.disconnect(); }
}
