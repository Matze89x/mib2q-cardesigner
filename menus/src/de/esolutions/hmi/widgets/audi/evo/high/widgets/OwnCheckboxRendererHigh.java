package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.menu.OwnMenuRendererHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.CheckboxController;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.*;
/** A switch in a list. Some settings, the navigation's for one, answer a press only after a while. The MMI then draws the switch alone, not its list: our large list has to hear of it. */
public class OwnCheckboxRendererHigh extends CheckboxRendererHigh {
    private final CheckboxController box; private int last = -1;
    public OwnCheckboxRendererHigh(CheckboxController c) { super(c); box = c; }
    /** lists make their lines when they are shown, past our page makers: so each switch gets this class when our list comes across it */
    public static void tell(CheckboxController c) { if (c.getRenderer() != null && c.getRenderer().getClass() == CheckboxRendererHigh.class) try { OwnPages.dress(c); } catch (Exception e) { OwnTheme.say("switch: " + e); } }
    protected void applyProperties(RedrawContextHigh rc) {
        super.applyProperties(rc);
        int now = OwnRows.on(box) + (box.isEnabled() ? 2 : 0); if (now == last) return; last = now; // once for a change, not with each picture of Audi's tick
        for (AbstractWidget w = box.getParent(); w != null; w = w.getParent()) if (w instanceof MenuController) { Object r = ((MenuController) w).getRenderer(); if (r instanceof OwnMenuRendererHigh) ((OwnMenuRendererHigh) r).own(); return; }
    }
}
