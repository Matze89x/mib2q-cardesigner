package de.esolutions.hmi.widgets.audi.evo.widgets;
import de.audi.atip.hmi.event.*;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.CompositeRendererHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.MenuItemController;
import java.lang.reflect.*;
import java.util.*;
/** "Performance" in the main menu of the own designs: a press lays the page of gauges over the menu (OwnGaugePage draws it). There the knob goes through its pages, a press
 *  forgets the highest values, the back key and the menu key close it. In the MMI's own design the entry is not there. */
public final class OwnGaugeItem extends MenuItemController implements PlaceholderMenuItem {
    private static final int PRESS = 17, BACK = 15, MENU = 30; private static final Map all = new WeakHashMap();
    private final PlaceholderMenuItem first; private final MainWizardController menu; private AbstractWidgetController screen; private boolean open; private int page, forgot;
    private OwnGaugeItem(MainWizardController menu, PlaceholderMenuItem first) { this.menu = menu; this.first = first; setRenderer(new CompositeRendererHigh(this)); setColorIndices(first.getColorIndices()); setWidgetID(-1); setInternalID(1199950); }
    /** second in the main menu, behind the car. All entries are made anew, as each knows its place by number */
    public static void add(AbstractWidgetController screen, MainWizardController m) throws Exception {
        if (all.containsKey(m)) return; List items = (List) OwnHook.get(m, "allItems"); if (items.isEmpty()) return;
        OwnGaugeItem x = new OwnGaugeItem(m, (PlaceholderMenuItem) items.get(0)); m.add(x); // the MMI puts it last
        List order = new ArrayList(items); order.remove(x); order.add(1, x); items.clear(); m.itemEntries.clear(); ((Map) OwnHook.get(m, "itemEntryMap")).clear(); for (int i = 0; i < order.size(); i++) m.addItem((PlaceholderMenuItem) order.get(i));
        screen.addWithPosition(x.new Keys(), 0); x.screen = screen; all.put(m, x);
    }
    /** the entry of this main menu, null if it has none */
    public static OwnGaugeItem of(MainWizardController m) { return (OwnGaugeItem) all.get(m); }
    public boolean open() { return open && OwnTheme.on(); }
    /** the page that is on: 0.. , and how often the highest values were forgotten */
    public int page() { return page; } public int forgot() { return forgot; }
    /** the first page depends on what the car tells */
    public void page(int p) { page = p; }
    /** how many pages there are; set by what draws them */
    public int pages = 1;
    private void open(boolean b) { open = b; if (b) { OwnGauges.open(); filter(); } OwnTheme.say("gauges " + (b ? "open" : "closed")); again(); }
    /** The menu key goes past all widgets: only a screen's filter can keep it, which is there for messages. Ours keeps it while the page is open and closes the page */
    private void filter() {
        try {
            Field f = OwnHook.field(screen.getClass(), "keyConsumptionStrategy"); final Object old = f.get(screen); if (old != null && Proxy.isProxyClass(old.getClass())) return;
            f.set(screen, Proxy.newProxyInstance(f.getType().getClassLoader(), new Class[] { f.getType() }, new InvocationHandler() {
                public Object invoke(Object me, Method m, Object[] a) throws Throwable {
                    if (m.getName().equals("doesHKFilterContainsKey") && ((Integer) a[0]).intValue() == MENU && open()) { open(false); return Boolean.TRUE; }
                    if (m.getName().equals("equals")) return me == a[0] ? Boolean.TRUE : Boolean.FALSE;
                    if (old != null) return m.invoke(old, a); Class c = m.getReturnType(); if (c == boolean.class) return Boolean.FALSE; if (c == int.class) return new Integer(0); return c == String.class ? "OwnGaugeItem" : null;
                }
            }));
        } catch (Throwable t) { OwnTheme.say("the menu key does not close the gauges: " + t); }
    }
    private void again() { menu.setCompositesDirty(true); menu.triggerRepaint(); }

    // ---- the entry
    public String getLabelText() { return "Performance"; }
    public boolean isVisible() { return OwnTheme.on() && super.isVisible(); }
    public int getSubItemCount() { return 0; } public boolean isMultiItem() { return false; } public boolean isSubItem() { return false; } public boolean isSubSelection() { return false; }
    public void itemFocused() { }
    public Object getIconData(int i) { return first.getIconData(i); }
    public AbstractWidgetController getWidget() { return this; }
    public boolean isLockable() { return false; }
    public boolean isSelected() { return false; }
    public void keyPressed(KeyEvent e) { if (e.getKeyCode() == PRESS) { if (!open) open(true); keys = PRESS; e.consume(); } }
    public void keyReleased(KeyEvent e) { } public void keyTurned(WheelButtonEvent e) { } public void keyMoved(JoystickEvent e) { }
    /** the main menu was left with the page open: it is open again after the reverse gear's camera or parking aid, not after a page that somebody went to */
    public void disconnecting() { if (open) OwnLights.left(); open = false; keys = 0; super.disconnecting(); }
    protected void afterConnected() { super.afterConnected(); if (OwnLights.covered() && OwnTheme.on()) open(true); }

    /** the key whose press was ours: its release is, too */
    private int keys;
    /** Stands before the menu, unseen: a screen hands what the driver does from one widget to the next until one takes it. */
    private final class Keys extends MenuItemController {
        Keys() { setRenderer(new CompositeRendererHigh(this)); setInternalID(1199951); setVisibleOnCurrentStage(false); }
        public void keyPressed(KeyEvent e) {
            if (!open() || e.isConsumed()) return; int k = e.getKeyCode(); if (k != PRESS && k != BACK) return;
            keys = k; e.consume(); if (k == BACK) open(false); else { OwnGauges.forget(); forgot++; again(); }
        }
        public void keyReleased(KeyEvent e) { if (keys != 0 && e.getKeyCode() == keys) { keys = 0; e.consume(); } }
        public void keyTurned(WheelButtonEvent e) {
            if (!open() || e.isConsumed()) return; e.consume(); int n = Math.abs(e.getClickCount()); if (n == 0) return; // while the MMI is busy it tells several clicks at once
            boolean on = menu.getTerminal() == null || terminal.getLayout().getRotationalDirection(e.getDirection()) == (AbstractWidget.framework.getLanguageMgr().isLeftToRightOrientation() ? 1 : 2);
            int to = Math.max(0, Math.min(pages - 1, page + (on ? n : -n))); if (to != page) { page = to; again(); }
        }
        /** pushed down, the knob opens the list of stations or tracks everywhere: here, too. The other directions would open the hidden menu's drawers */
        public void keyMoved(JoystickEvent e) { if (open() && e.getDirection() != JoystickEvent.JOYSTICK_S) e.consume(); }
    }
}
