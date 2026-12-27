package de.esolutions.hmi.widgets.audi.evo.widgets.menu;
import de.audi.atip.hmi.event.KeyEvent;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.CompositeRendererHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.LabelController;
import java.util.*;
/** "Design: ..." in the MMI's settings: every press takes the next look, at once. */
public class OwnThemeItem extends MenuItemController {
    private static final int PRESS = 17;
    private LabelController label;
    /** below the first two lines (language, brightness) */
    public static void add(MenuController m) {
        OwnThemeItem x = new OwnThemeItem(); x.setRenderer(new CompositeRendererHigh(x)); x.setBitmaps(new int[] { 39, 39, 39, 39 });
        x.setGlassplateInsetsBottom(6); x.setGlassplateInsetsTop(7); x.setInternalID(1199901); x.setType(4);
        int at = 0, seen = 0; List l = m.getChildren(); for (int i = 0; i < l.size() && seen < 2; i++) if (l.get(i) instanceof MenuItemController) { seen++; at = i + 1; }
        m.addWithPosition(x, at);
    }
    protected void autoSetup() {
        super.autoSetup(); label = null;
        for (Iterator i = getChildren().iterator(); i.hasNext() && label == null;) { Object o = i.next(); if (o instanceof LabelController) label = (LabelController) o; }
        write();
    }
    private void write() { if (label != null) label.setText("Design: " + OwnTheme.word()); }
    private static void dirty(AbstractWidget w) { w.setCompositesDirty(true); List l = w.getChildren(); if (l != null) for (Iterator i = l.iterator(); i.hasNext();) dirty((AbstractWidget) i.next()); }
    public void keyPressed(KeyEvent e) {
        if (e.isConsumed() || e.getKeyCode() != PRESS) { super.keyPressed(e); return; }
        e.consume(); OwnTheme.next(); de.esolutions.hmi.widgets.audi.evo.high.widgets.OwnStatusbarRendererHigh.again(); write();
        AbstractWidget top = this; while (top.getParent() != null) top = top.getParent();
        dirty(top); triggerRepaint();
    }
}
