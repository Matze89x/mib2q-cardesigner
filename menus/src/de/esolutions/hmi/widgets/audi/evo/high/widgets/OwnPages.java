package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.audi.atip.hmi.*;
import de.audi.atip.hmi.view.*;
import de.audi.tghu.fwhmi.*;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.widgets.IRenderer;
import de.esolutions.hmi.widgets.audi.evo.*;
import de.esolutions.hmi.widgets.audi.evo.high.RendererFactoryHigh;
import de.esolutions.hmi.widgets.audi.evo.high.widgets.menu.*;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
import de.esolutions.hmi.widgets.audi.evo.widgets.menu.*;
import java.lang.reflect.Field;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import java.net.URL;
import java.util.*;
import org.osgi.framework.*;
import org.osgi.util.tracker.*;
/** Stands before one of the MMI's page makers (HMIBundle): lets it make the page and gives the page's widgets our drawing classes before it is shown. */
public final class OwnPages implements HMIBundle {
    private static final int SETTINGS = 1100040;
    private static boolean started; private static HMIRegistry registry; private static int dressed;
    private final HMIBundle mmi;
    private OwnPages(HMIBundle b) { mmi = b; }

    /** called with each picture the MMI names, until the MMI is far enough */
    public static synchronized void start() {
        if (started) return;
        try {
            Object s = AbstractWidget.framework.getHMIService(); if (!(s instanceof FwHMI) || ((FwHMI) s).getHMIRegistry() == null) return;
            started = true; OwnTheme.now(); if (OwnTheme.silent()) return;
            registry = ((FwHMI) s).getHMIRegistry(); BundleContext c = AbstractWidget.framework.getBundleCxt(); final BundleContext bc = c; stand();
            new ServiceTracker(c, "de.audi.atip.hmi.HMIBundle", new ServiceTrackerCustomizer() {
                public Object addingService(ServiceReference r) { stand(); return r; }
                public void modifiedService(ServiceReference r, Object o) { }
                public void removedService(ServiceReference r, Object o) { }
            }).open();
            Runnable later = new Runnable() { public void run() { lower(); } }; AbstractWidget.hmiService.getEventDispatcher().postEvent(new de.audi.atip.hmi.event.RunnableEvent(true, later));
            OwnTheme.say("pages: ours from here on");
        } catch (Throwable t) { started = true; OwnTheme.fail("start", t); }
    }
    /** also asked with each page: a page maker can come late or anew */
    private static void stand() {
        try {
            Hashtable all = (Hashtable) OwnHook.field(HMIRegistry.class, "allHmiBundles").get(registry);
            for (Enumeration e = all.elements(); e.hasMoreElements();) { HMIBundle[] l = (HMIBundle[]) e.nextElement(); for (int i = 0; i < l.length; i++) { HMIBundle b = l[i]; if (b != null && !(b instanceof OwnPages)) l[i] = new OwnPages(b); } }
            Object t = AbstractWidget.framework.getHMITerminalRegistry().getTerminal(0); if (t != null) { Field f = OwnHook.field(t.getClass(), "rendererFactory"); if (f.get(t) != null && f.get(t).getClass() == RendererFactoryHigh.class) { f.set(t, new Maker()); OwnTheme.say("pages: maker"); } }
        } catch (Throwable t) { OwnTheme.fail("pages", t); }
    }
    /** the box at the lower edge: the MMI fetches it past us, once */
    private static boolean lower, status; private static int strips;
    private static void lower() {
        try {
            Object t = AbstractWidget.framework.getHMITerminalRegistry().getTerminal(0); if (t == null) return;
            if (!status) { Object bar = ((HMITerminalImpl) t).getWidgetRegistry().getStatusbarGapEventHandler(); if (bar instanceof AbstractWidget) { status = true; int n = dressed; dress((AbstractWidget) bar); OwnTheme.say("dressed status: " + (dressed - n)); } }
            Object d = OwnHook.get(t, "drawerManager"), box = d == null ? null : OwnHook.get(d, "entertainmentDrawer"); if (box == null) return;
            // what can stand in it comes with the page makers, one after another
            List l = (List) OwnHook.get(d, "entertainmentDrawerContent"); int k = l == null ? 0 : l.size();
            if (k != strips) { strips = k; for (int i = 0; i < k; i++) if (l.get(i) instanceof EntertainmentDrawerContentController) { EntertainmentDrawerContentController c = (EntertainmentDrawerContentController) l.get(i); all(c); strip(c.getIcon(), false); strip(c.getMain(), true); } OwnTheme.say("dressed strips: " + k); }
            if (lower) return; lower = true; int n = dressed; all((AbstractWidget) box); OwnTheme.say("dressed lower: " + (dressed - n) + (((AbstractWidgetController) box).isConnected() ? " late" : ""));
        } catch (Throwable t) { lower = true; OwnTheme.fail("lower box", t); }
    }
    private static void strip(AbstractWidgetController w, boolean list) throws Exception {
        if (!(w instanceof ContainerController) || w.getRenderer() == null || w.getRenderer().getClass() != ContainerRendererHigh.class) return;
        IRenderer r = w.getRenderer(), o = new OwnStripRendererHigh((ContainerController) w, list); OwnHook.copy(r, o); OwnHook.field(w.getClass(), "renderer").set(w, o);
    }
    /** what the MMI makes without a page */
    private static final class Maker extends RendererFactoryHigh {
        public CompositeRenderer createMenuRenderer(MenuController c) { return new OwnMenuRendererHigh(c); }
        public CursorRenderer createFocusCursorRenderer(CursorController c) { return new OwnFocusCursorRendererHigh(c); }
        public CursorRenderer createSelectionCursorRenderer(CursorController c) { return new OwnSelectionCursorRendererHigh(c); }
        public GlassplateRenderer createGlassplateRenderer(GlassplateController c) { return new OwnGlassplateRendererHigh(c); }
    }
    /** exactly the MMI's class, not one that already is something more */
    private static IRenderer ours(AbstractWidget w, IRenderer r) {
        Class k = r.getClass();
        if (k == CarViewerRendererHigh.class) return new OwnCarViewerRendererHigh((CarViewerController) w);
        if (k == MenuRendererHigh.class) return new OwnMenuRendererHigh((MenuController) w);
        if (k == FocusCursorRendererHigh.class) return new OwnFocusCursorRendererHigh((CursorController) w);
        if (k == SelectionCursorRendererHigh.class) return new OwnSelectionCursorRendererHigh((CursorController) w);
        if (k == CheckboxRendererHigh.class) return new OwnCheckboxRendererHigh((CheckboxController) w);
        if (k == GlassplateRendererHigh.class) return new OwnGlassplateRendererHigh((GlassplateController) w);
        if (k == OptionDrawerGlassplateRendererHigh.class) return new OwnOptionPlateRendererHigh((GlassplateController) w);
        if (k == TitleBarRendererHigh.class) return new OwnTitleBarRendererHigh((TitleBarWidget) w);
        if (k == CoverStackRendererKanziHigh.class) return new OwnCoverStackRendererKanziHigh((CoverStackController) w);
        if (k == ProgressBarRendererHigh.class) return new OwnProgressBarRendererHigh((ProgressBarController) w);
        if (k == TouchRendererHigh.class) return new OwnTouchRendererHigh((TouchController) w);
        if (k == RotaryBigRendererHigh.class) return new OwnRotaryBigRendererHigh((RotaryController) w);
        if (k == MainWizardRendererHigh.class) return new OwnMainWizardRendererHigh((MainWizardController) w);
        if (k == SelectionMenuRendererHigh.class) return new OwnSelectionMenuRendererHigh((SelectionMenuController) w);
        if (k == SplitGlassplateRendererHigh.class) return new OwnSplitGlassplateRendererHigh((SplitGlassplateController) w);
        if (k == StatusbarRendererHigh.class) return new OwnStatusbarRendererHigh((StatusbarControllerHigh) w);
        return null;
    }
    public static void dress(AbstractWidget x) throws Exception {
        if (!(x instanceof AbstractWidgetController)) return; AbstractWidgetController w = (AbstractWidgetController) x;
        IRenderer r = w.getRenderer(), o = r == null ? null : ours(w, r); if (o == null) return;
        OwnHook.copy(r, o); OwnHook.field(w.getClass(), "renderer").set(w, o); dressed++;
        if (w.getRenderer() != o) throw new IllegalStateException("not taken by " + w.getClass().getName());
    }
    private static void all(AbstractWidget w) throws Exception {
        dress(w); List l = w.getChildren(); if (l != null) for (int i = 0; i < l.size(); i++) if (l.get(i) instanceof AbstractWidget) all((AbstractWidget) l.get(i));
    }
    private static Object ready(Object o, String what) {
        lower(); if (o == null) return null; stand(); int n = dressed; long t = System.currentTimeMillis();
        try {
            if (o instanceof Object[]) { Object[] l = (Object[]) o; for (int i = 0; i < l.length; i++) if (l[i] instanceof AbstractWidget) all((AbstractWidget) l[i]); }
            else if (o instanceof List) { for (Iterator i = ((List) o).iterator(); i.hasNext();) { Object x = i.next(); if (x instanceof AbstractWidget) all((AbstractWidget) x); } }
            else if (o instanceof AbstractWidget) all((AbstractWidget) o);
        } catch (Throwable x) { OwnTheme.fail("dressing " + what, x); }
        if (dressed != n) OwnTheme.say("dressed " + what + ": " + (dressed - n) + " in " + (System.currentTimeMillis() - t) + " ms");
        return o;
    }
    public Screen getScreen(int n, int t) {
        Screen s = (Screen) ready(mmi.getScreen(n, t), String.valueOf(n));
        if (n == SETTINGS && s != null) try { OwnThemeItem.add(menu((AbstractWidget) s)); OwnTheme.say("entry in the settings"); } catch (Throwable x) { OwnTheme.say("no entry in the settings: " + x); x.printStackTrace(); }
        if (s instanceof AbstractWidgetController) try { MainWizardController w = wizard((AbstractWidget) s); if (w != null) { OwnGaugeItem.add((AbstractWidgetController) s, w); OwnTheme.say("gauges in the main menu"); } } catch (Throwable x) { OwnTheme.say("no gauges in the main menu: " + x); x.printStackTrace(); }
        return s;
    }
    private static MainWizardController wizard(AbstractWidget w) {
        if (w instanceof MainWizardController) return (MainWizardController) w;
        List l = w.getChildren(); if (l != null) for (Iterator i = l.iterator(); i.hasNext();) { MainWizardController m = wizard((AbstractWidget) i.next()); if (m != null) return m; }
        return null;
    }
    private static MenuController menu(AbstractWidget w) {
        if (w instanceof MenuController) return (MenuController) w;
        List l = w.getChildren(); if (l != null) for (Iterator i = l.iterator(); i.hasNext();) { MenuController m = menu((AbstractWidget) i.next()); if (m != null) return m; }
        return null;
    }
    public IDrawerController[] getSelectionDrawers(int n) { return (IDrawerController[]) ready(mmi.getSelectionDrawers(n), "left " + getId()); }
    public IDrawerController[] getOptionDrawers(int n) { return (IDrawerController[]) ready(mmi.getOptionDrawers(n), "right " + getId()); }
    public List getEntertainmentDrawerContent(int n) { return (List) ready(mmi.getEntertainmentDrawerContent(n), "bottom " + getId()); }
    public IDrawerController getEntertainmentDrawer(int n) { return (IDrawerController) ready(mmi.getEntertainmentDrawer(n), "bottom " + getId()); }
    public IPartialPopupController[] getPartialPopupStubs(int n) { return mmi.getPartialPopupStubs(n); }
    public IPartialPopupController getPartialPopup(int a, int b) { return (IPartialPopupController) ready(mmi.getPartialPopup(a, b), "popup " + a); }
    public String getSkin() { return mmi.getSkin(); }
    public int getId() { return mmi.getId(); }
    public URL getKzbUrlFromClassloader(int n) { return mmi.getKzbUrlFromClassloader(n); }
    public URL getKzbUrlFromClassloader(String s) { return mmi.getKzbUrlFromClassloader(s); }
    public URL getImageUrlFromClassloader(int n) { return mmi.getImageUrlFromClassloader(n); }
    public URL getImageUrlFromClassloader(int a, int b) { return mmi.getImageUrlFromClassloader(a, b); }
    public String getImagePath(int a, int b) { return mmi.getImagePath(a, b); }
    public String getKzbPath(String s) { return mmi.getKzbPath(s); }
    public String getKzbPath(int a, int b) { return mmi.getKzbPath(a, b); }
    public String getText(int n) { return mmi.getText(n); }
    public HMIConditionBank getConditionBank() { return mmi.getConditionBank(); }
    public String toString() { return mmi.toString(); }
}
