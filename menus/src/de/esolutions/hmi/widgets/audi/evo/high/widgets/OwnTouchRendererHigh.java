package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.TouchController;
/** The field to write into, above the stations: empty it is a line like the others (OwnRows.search), with something in it the MMI's own. */
public class OwnTouchRendererHigh extends TouchRendererHigh {
    private final TouchController field;
    public OwnTouchRendererHigh(TouchController c) { super(c); field = c; }
    protected void applyProperties(RedrawContextHigh rc) { super.applyProperties(rc); OwnPlayer.changed(field); }
}
