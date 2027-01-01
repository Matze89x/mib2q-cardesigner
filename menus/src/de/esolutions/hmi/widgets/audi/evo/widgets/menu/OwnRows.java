package de.esolutions.hmi.widgets.audi.evo.widgets.menu;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.OwnCheckboxRendererHigh;
import java.util.*;
/** What one of the MMI's lists holds, as plain words: the lines round the chosen one, where the choice stands (between two lines while it moves), the chosen line's value. */
public class OwnRows {
    public static final int ROUND = 5;
    public int count, focus; /* the line that more and slider belong to; the list may still be on its way there */ public float here; public final Map text = new HashMap(), off = new HashMap();
    /** of the chosen line: words beside it, or 0..1 for a slider, or a switch */
    public String more, often; public float slider = -1f; public int check = -1;
    /** every line in sight that is a switch: 0 or 1 by its number */ public final Map checks = new HashMap();
    /** the line that is in force (the drive mode, the station), -1 if none */
    public int active = -1;
    /** nothing to read only for now: the list is on its way to a line that the MMI has not made yet */ public boolean late;
    private final MenuController menu;
    public OwnRows(MenuController m) { menu = m; }
    /** a press on the right key offers more for the chosen line */
    public boolean options; private String info;
    /** false: this list, or its state just now, is better left to the MMI */
    public boolean read() { return read(false); }
    /** even: also while the running station's own page is open */
    public boolean read(boolean even) {
        boolean b = rows(even); if (b && info != null && (more == null || off.containsKey(new Integer(Math.round(here))))) { more = info; if (off.containsKey(new Integer(Math.round(here)))) { slider = -1f; check = -1; } } return b;
    }
    private boolean rows(boolean even) {
        late = false; text.clear(); off.clear(); checks.clear(); more = null; often = null; slider = -1f; check = -1;
        if (!even && menu instanceof NowPlayingMenuController && ((NowPlayingMenuController) menu).isNowPlayingActive() || menu.isComboBoxMenu() || menu.isSDSActive() || menu.hasMoveItem()) return false; late = true; if (!menu.hasFocusedItem()) return false;
        MenuItemIndex f = menu.getFocusedIndex(); int focus = menu.getFlatIndex(f); if (focus < 0) return false; late = false; this.focus = focus;
        Map seen = new HashMap(); AbstractWidget cursor = menu.getChildOfRole(1); float c = 0f, best = -1f, below = -1f, yb = 0f, yh = 0f; int lo = -1, hi = -1;
        if (cursor instanceof AbstractWidgetController) c = ((AbstractWidgetController) cursor).getY();
        List items = menu.getLayout().getLayoutItems();
        for (int i = 0; i < items.size(); i++) {
            MenuItemMetaData d = (MenuItemMetaData) items.get(i); if (d.widget == null || d.remove) continue;
            int n = menu.getFlatIndex(d.index); if (n < 0) continue; seen.put(new Integer(n), d.widget);
            float y = d.widget.getY() + menu.getMenuItemNoCursorArea(d, true); // upper edges: the cursor grows downwards over a line's second part
            if (!d.widget.isVisible()) continue;
            if (y <= c && (lo < 0 || y > yb)) { lo = n; yb = y; } if (y > c && (hi < 0 || y < yh)) { hi = n; yh = y; }
        }
        here = focus;
        if (lo >= 0 && hi == lo + 1) { float p = lo + (c - yb) / Math.max(1f, yh - yb); if (Math.abs(p - focus) > .2f && Math.abs(p - focus) < 3f) here = p; }
        List all = menu.getChildren(); int n = 0; options = cursor instanceof FocusCursorController && ((FocusCursorController) cursor).shouldShowOptionsIcon(); info = null;
        for (int i = 0; i < all.size(); i++) if (all.get(i) instanceof InfolineController && ((InfolineController) all.get(i)).isVisible() && ((InfolineController) all.get(i)).hasText()) info = ((InfolineController) all.get(i)).getText();
        for (int i = 0; i < all.size(); i++) {
            Object w = all.get(i); if (!menu.isValidMenuItemIndex(new MenuItemIndex(i, 0))) continue;
            boolean list = w instanceof IMenuItemMultiItem; int parts = w instanceof IMenuItemMulti ? ((IMenuItemMulti) w).getSubItemCount() : 1;
            if (!list && parts > 1 && focus >= n && focus < n + parts) return false; // a long text over several lines
            for (int k = Math.max(0, focus - ROUND - n); k < parts && n + k <= focus + ROUND; k++) {
                Integer at = new Integer(n + k); AbstractWidgetController x = (AbstractWidgetController) (!list ? (k == 0 ? w : null) : seen.get(at));
                String s = x == null ? null : name(x); if (s == null && list) s = cell(w, k, seen);
                if (s != null) text.put(at, s); if (x != null && !(x instanceof TouchController)) { CheckboxController b = box(x); if (b != null) checks.put(at, new Integer(on(b))); } if (x != null && !x.isEnabled()) off.put(at, at);
            }
            n += parts;
        }
        count = n; active = menu.getSelectedIndex() == null ? -1 : menu.getFlatIndex(menu.getSelectedIndex()); Object w = seen.get(new Integer(focus)); if (text.get(new Integer(focus)) == null) { late = w == null; return false; } if (w == null) return true; // its name is known, its value comes with it
        if (w instanceof TouchController) { more = ((TouchController) w).getInfoText(); if (more != null && more.trim().length() == 0) more = null; return true; }
        if (w instanceof OwnThemeItem) { more = null; return true; }
        first = text.get(new Integer(focus)); int part = menu.getInitContext().getScreenID() / 100000;
        if ((part == 1 || part == 2) && w instanceof MenuItemController && !labels((AbstractWidgetController) w, 0).isEmpty()) { below((AbstractWidgetController) w, part == 1); return true; }
        return value((AbstractWidgetController) w);
    }
    /** a list's line which the MMI has not built yet: straight from the list's data, in the column that the lines shown take their name from */
    private String cell(Object w, int row, Map seen) {
        if (!(w instanceof de.esolutions.hmi.widgets.audi.evo.widgets.menu.list.ListController)) return null;
        de.esolutions.hmi.widgets.audi.evo.widgets.menu.list.ListController l = (de.esolutions.hmi.widgets.audi.evo.widgets.menu.list.ListController) w; if (l.getDataAccess() == null) return null;
        for (Iterator i = seen.values().iterator(); i.hasNext();) {
            AbstractWidgetController x = (AbstractWidgetController) i.next(); if (x.getParent() != l) continue;
            if (piece(x)) { // a station without a name: its frequency
                List b = labels(x, 0); String often = null; Object o = l.getDataAccess().getRow(row); if (o == null) return null;
                for (int k = 0; k < b.size(); k++) { LabelController t = (LabelController) ((Object[]) b.get(k))[0]; if (t.getModelColumn() < 0) continue; Object c = l.getDataAccess().getCell(o, t.getModelColumn()); String s = c instanceof String ? (String) c : c instanceof de.audi.atip.hmi.model.TextListCell ? ((de.audi.atip.hmi.model.TextListCell) c).getText() : null; if (s == null || s.trim().length() == 0) continue; if (part() != 1 || !often(s.trim())) return s; often = s; }
                return often;
            }
            LabelController t = left(x); if (t == null || t.getModelColumn() < 0) continue;
            Object o = l.getDataAccess().getRow(row), c = o == null ? null : l.getDataAccess().getCell(o, t.getModelColumn());
            if (c instanceof de.audi.atip.hmi.model.IntegerListCell) { int v = ((de.audi.atip.hmi.model.IntegerListCell) c).getValue(); int[] ids = t.getTextIds(); return ids == null || v < 0 || v >= ids.length ? null : menu.getInitContext().getScreenFactory().getText(ids[v]); }
            if (c instanceof String) return (String) c;
            return c instanceof de.audi.atip.hmi.model.TextListCell ? ((de.audi.atip.hmi.model.TextListCell) c).getText() : null;
        }
        return null;
    }
    /** radio and media: what stands below the name; of a station artist and title */
    private void below(AbstractWidgetController w, boolean radio) {
        List l = labels(w, 0); int line = -1; StringBuffer b = new StringBuffer(); LabelController n = station(l, radio);
        for (int i = 0; i < l.size(); i++) {
            Object[] o = (Object[]) l.get(i); String s = words((LabelController) o[0]); int at = ((Integer) o[1]).intValue(); if (radio && s != null && often(s)) often = s; if (o[0] == n) { line = at; continue; }
            if (line < 0 || at == line || s == null || s.equals("-") || s.equals("\u2013") || radio && often(s) || b.length() > 0 && !radio) continue;
            if (b.length() > 0) b.append(" \u2013 "); b.append(s);
        }
        if (b.length() > 0) more = b.toString();
    }
    static String words(LabelController l) { String s = l.getText(); s = s == null ? "" : s.trim(); return s.length() == 0 ? null : s; }
    private static boolean often(String s) { return s.endsWith("MHz") || s.endsWith("kHz"); }
    /** the label with the name: the first with words, for a station rather not the frequency */
    private static LabelController station(List l, boolean radio) {
        LabelController first = null;
        for (int i = 0; i < l.size(); i++) { LabelController c = (LabelController) ((Object[]) l.get(i))[0]; String s = words(c); if (s == null) continue; if (first == null) first = c; if (!radio || !often(s)) return radio && ((Integer) ((Object[]) l.get(i))[1]).intValue() != ((Integer) ((Object[]) l.get(0))[1]).intValue() ? first : c; }
        return first;
    }
    /** all labels of one of a line's layouts (0: in the list, 1: its own page) in reading order, whether they are laid out already or not: {label, number of the row} */
    static List labels(AbstractWidgetController w, int which) {
        List to = new ArrayList(); Object m = w instanceof MultiLayoutContainerController && ((MultiLayoutContainerController) w).hasLayoutChoice(which) ? ((MultiLayoutContainerController) w).getLayoutChoices()[which] : w instanceof LayoutContainerController ? ((LayoutContainerController) w).getLayoutManager() : null;
        cells(m, 0, to); return to;
    }
    private static void cells(Object o, int row, List to) {
        if (o instanceof LabelController) { if (((LabelController) o).isVisible()) to.add(new Object[] { o, new Integer(row) }); return; }
        if (o instanceof LayoutContainerController) { if (((LayoutContainerController) o).isVisible()) cells(((LayoutContainerController) o).getLayoutManager(), row, to); return; }
        if (!(o instanceof de.esolutions.hmi.widgets.audi.evo.gridlayout.GridLayout)) return;
        de.esolutions.hmi.widgets.audi.evo.gridlayout.GridLayout g = (de.esolutions.hmi.widgets.audi.evo.gridlayout.GridLayout) o; Object[] c = g.getCells(); if (c == null) return;
        for (int i = 0; i < c.length; i++) cells(c[i], row * 10 + g.getWidgetConstraints()[i].getRow(), to);
    }
    /** what an empty field to write into asks for; null as soon as something is written or the letters are open */
    private static String search(TouchController t) { String s = t.getEnteredString(); return !t.isSpellerClosed() || s != null && s.length() > 0 ? null : t.getInitialText(); }
    /** a line's name: its leftmost words; lines not shown yet have none, so by their number */
    private String name(AbstractWidgetController w) {
        if (w instanceof TouchController) return search((TouchController) w);
        int id = w instanceof MenuItemController ? ((MenuItemController) w).getLabelId() : -1;
        String s = id <= 0 ? null : menu.getInitContext().getScreenFactory().getText(id); if (s != null && s.trim().length() > 0 && s.indexOf("%1") < 0) return s; // "Software version: %1": the name before it, the value below
        if (s != null) { String n = s.substring(0, s.indexOf("%1")).trim(); if (n.endsWith(":") && n.length() > 1) return n.substring(0, n.length() - 1); }
        LabelController l = piece(w) ? station(labels(w, 0), part() == 1) : null; if (l == null) l = left(w); return l == null ? null : l.getText();
    }
    private int part() { return menu.getInitContext().getScreenID() / 100000; }
    /** a station or a piece of music */
    private boolean piece(AbstractWidgetController w) { int p = part(); return (p == 1 || p == 2) && w instanceof MenuItemController; }
    private static LabelController left(AbstractWidgetController w) {
        if (w instanceof LabelController) { String s = ((LabelController) w).getText(); return s == null || s.trim().length() == 0 ? null : (LabelController) w; }
        LabelController best = null; int x = 0;
        for (Iterator i = w.getChildren().iterator(); i.hasNext();) {
            Object o = i.next(); if (!(o instanceof AbstractWidgetController) || o instanceof ComboBoxController) continue;
            LabelController l = left((AbstractWidgetController) o); int at = ((AbstractWidgetController) o).getX(); if (l != null && (best == null || at < x)) { best = l; x = at; }
        }
        return best;
    }
    /** 1 is on; off is 0 or 2: the MMI's tick fades out from 1 to 2 and in from 0 to 1. Where it fades to: the picture after a press comes before it has got there */
    public static int on(CheckboxController b) {
        float to = b.getCheckMarkState(); try { to = OwnHook.field(CheckboxController.class, "targetCheckMarkState").getFloat(b); } catch (Exception e) { }
        return Math.abs(to - 1f) < .5f ? 1 : 0;
    }
    private static CheckboxController box(AbstractWidgetController w) {
        if (w instanceof CheckboxController) { OwnCheckboxRendererHigh.tell((CheckboxController) w); return (CheckboxController) w; } if (w instanceof ComboBoxController) return null;
        for (Iterator i = w.getChildren().iterator(); i.hasNext();) { Object o = i.next(); CheckboxController b = o instanceof AbstractWidgetController ? box((AbstractWidgetController) o) : null; if (b != null) return b; }
        return null;
    }
    private Object first;
    private boolean value(AbstractWidgetController w) {
        if (w instanceof ComboBoxController) { ComboBoxController b = (ComboBoxController) w; if (b.isOpen() || b.isAnimating()) return false; if (b.getLabel() != null) more = b.getLabel().getText(); return true; }
        if (w instanceof RotaryController) { RotaryController r = (RotaryController) w; int a = r.getMinPosition(), b = r.getMaxPosition(); if (b > a) slider = Math.max(0f, Math.min(1f, (r.getValue() - a) / (float) (b - a))); return true; }
        if (w instanceof CheckboxController) { check = on((CheckboxController) w); return true; }
        if (w instanceof LabelController && w.isVisible()) { String s = ((LabelController) w).getText(); if (s != null && s.trim().length() > 0) { if (!s.equals(first) && more == null) more = first instanceof String && s.startsWith(first + ":") ? s.substring(((String) first).length() + 1).trim() : s; } return true; }
        for (Iterator i = w.getChildren().iterator(); i.hasNext();) { Object o = i.next(); if (o instanceof AbstractWidgetController && !value((AbstractWidgetController) o)) return false; }
        return true;
    }
}
