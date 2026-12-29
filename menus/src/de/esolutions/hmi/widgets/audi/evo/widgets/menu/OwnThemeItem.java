package de.esolutions.hmi.widgets.audi.evo.widgets.menu;
import de.audi.atip.hmi.event.KeyEvent;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.CompositeRendererHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.LabelController;
import java.util.*;
/**
 * "Design: ..." in the MMI's settings. A press opens the list of the designs: they are lines of the same menu, hidden until then, and
 * while they show, the others are hidden. A press on one takes it at once, and the list stays, to look at the next; the back key closes it.
 */
public class OwnThemeItem extends MenuItemController {
    private static final int PRESS = 17, BACK = 15, ID = 1199901;
    /** the design this line is for; -1: the line that opens the list */
    private final int design; private final OwnThemeItem opener;
    private LabelController label;
    // of the opener
    private final List designs = new ArrayList(), hidden = new ArrayList(); private boolean open, back; private MenuItemIndex chosen;
    private OwnThemeItem(int design, OwnThemeItem opener) {
        this.design = design; this.opener = opener == null ? this : opener;
        setRenderer(new CompositeRendererHigh(this)); setBitmaps(new int[] { 39, 39, 39, 39 });
        setGlassplateInsetsBottom(6); setGlassplateInsetsTop(7); setInternalID(ID + 1 + design); setType(4);
    }
    /** below the first two lines (language, brightness) */
    public static void add(MenuController m) {
        OwnThemeItem x = new OwnThemeItem(-1, null);
        int at = 0, seen = 0; List l = m.getChildren(); for (int i = 0; i < l.size() && seen < 2; i++) if (l.get(i) instanceof MenuItemController) { seen++; at = i + 1; }
        m.addWithPosition(x, at); int[] all = OwnTheme.all();
        for (int i = 0; i < all.length; i++) { OwnThemeItem d = new OwnThemeItem(all[i], x); d.setVisibleOnCurrentStage(false); x.designs.add(d); m.addWithPosition(d, at + 1 + i); }
    }
    /** the line that opens the list, not one of the designs */
    boolean opens() { return design < 0; }
    protected void autoSetup() {
        super.autoSetup(); label = null;
        for (Iterator i = getChildren().iterator(); i.hasNext() && label == null;) { Object o = i.next(); if (o instanceof LabelController) label = (LabelController) o; }
        write();
    }
    private void write() { if (label != null) label.setText(design < 0 ? "Design: " + OwnTheme.word() : OwnTheme.WORDS[design] + (design == 0 && !OwnTheme.on() ? "  \u2022" : "")); } // our lists mark the chosen one, the MMI's does not
    private static void dirty(AbstractWidget w) { w.setCompositesDirty(true); List l = w.getChildren(); if (l != null) for (Iterator i = l.iterator(); i.hasNext();) dirty((AbstractWidget) i.next()); }
    private MenuController menu() { return (MenuController) getParent(); }
    private MenuItemIndex place(Object line) { return new MenuItemIndex(menu().getChildren().indexOf(line), 0); }
    private OwnThemeItem current() { for (int i = 0; i < designs.size(); i++) if (((OwnThemeItem) designs.get(i)).design == OwnTheme.now()) return (OwnThemeItem) designs.get(i); return (OwnThemeItem) designs.get(0); }
    private void lines(boolean show) {
        if (show) { List l = menu().getChildren(); for (int i = 0; i < l.size(); i++) { AbstractWidget w = (AbstractWidget) l.get(i); if (w instanceof IMenuItem && !designs.contains(w) && w.isVisibleOnCurrentStage()) hidden.add(w); } }
        for (int i = 0; i < hidden.size(); i++) ((AbstractWidget) hidden.get(i)).setVisibleOnCurrentStage(!show);
        for (int i = 0; i < designs.size(); i++) ((AbstractWidget) designs.get(i)).setVisibleOnCurrentStage(show);
        if (!show) hidden.clear(); open = show;
    }
    private void open() {
        MenuController m = menu(); chosen = m.getSelectedIndex(); lines(true); OwnThemeItem c = current();
        m.setSelectedIndex(place(c)); m.focusItemImmediately(place(c)); m.refreshAllItems(); redraw(); OwnTheme.say("designs open");
    }
    private void close() {
        MenuController m = menu(); lines(false); write(); m.setSelectedIndex(chosen); m.focusItemImmediately(place(this)); m.refreshAllItems(); redraw(); OwnTheme.say("designs closed");
    }
    private void take(OwnThemeItem d) {
        if (d.design == OwnTheme.now()) return;
        OwnTheme.choose(d.design); de.esolutions.hmi.widgets.audi.evo.high.widgets.OwnStatusbarRendererHigh.again(top()); names(); menu().setSelectedIndex(place(d)); redraw();
    }
    private AbstractWidget top() { AbstractWidget top = this; while (top.getParent() != null) top = top.getParent(); return top; }
    private void redraw() { dirty(top()); triggerRepaint(); }
    private void names() { write(); for (int i = 0; i < designs.size(); i++) ((OwnThemeItem) designs.get(i)).write(); }
    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode(); if (e.isConsumed() || k != PRESS && (k != BACK || !opener.open)) { super.keyPressed(e); return; }
        e.consume(); if (k == BACK) { opener.back = true; opener.close(); } else if (design < 0) open(); else opener.take(this);
    }
    /** the back key's second half would else leave the page */
    public void keyReleased(KeyEvent e) {
        if (e.getKeyCode() == BACK && opener.back) { opener.back = false; e.consume(); return; } super.keyReleased(e);
    }
    /** the page was left with the list open: next time it is as always */
    public void disconnecting() { if (design < 0) { back = false; if (open) { lines(false); menu().setSelectedIndex(chosen); } } super.disconnecting(); }
}
