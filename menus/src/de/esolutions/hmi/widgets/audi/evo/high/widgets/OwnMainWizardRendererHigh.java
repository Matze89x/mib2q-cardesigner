package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
/** Own main menu. The knob, the choice and what a press does stay with the MMI, only the drawing is new. In the MMI's own design the car's lamps come on top. */
public class OwnMainWizardRendererHigh extends MainWizardRendererHigh {
    private final MainWizardController menu; private OwnList list; private OwnLamps lamps; private OwnGaugePage gauges;
    public OwnMainWizardRendererHigh(MainWizardController c) { super(c); menu = c; }
    public void render(RedrawContext rc) {
        OwnLights.start();
        if (OwnTheme.on()) try { if (over != null) overDrop(); draw((RedrawContextHigh) rc); return; } catch (Throwable t) { fail(t); }
        if (list != null) try { drop(); } catch (Throwable t) { fail(t); }
        super.render(rc);
        if (!given) try { over((RedrawContextHigh) rc); } catch (Throwable t) { giveUp(t); }
    }
    public void inOutPositionChanged() {
        if (OwnTheme.on()) try { fade(); return; } catch (Throwable t) { fail(t); }
        super.inOutPositionChanged(); if (!given) try { overFade(); } catch (Throwable t) { giveUp(t); }
    }
    // ---- the MMI's own menu: only the car's lamps, over its picture of the car, which stands still. If that goes wrong, just without them.
    // That menu is a project of its own over the layer of all screens (130), so the lamps need a layer too: over the menu, below all messages (190)
    private static final int LAYER = 185; private static boolean given; private IWrappedLayer top; private IWrappedNode3D over; private OwnLamps overLamps;
    private void giveUp(Throwable t) { given = true; OwnTheme.say("no lamps in the MMI's menu: " + t); try { overDrop(); } catch (Throwable x) { OwnTheme.say("while clearing: " + x); } }
    private void overDrop() { if (overLamps != null) overLamps.drop(); overLamps = null; IWrappedNode3D n = over; over = null; if (n != null) getEALManager().destroy(n); IWrappedLayer l = top; top = null; if (l != null) getEALManager().destroy(l); }
    private void over(RedrawContextHigh rc) {
        if (!menu.shouldRender()) { overFade(); return; }
        if (over == null) {
            if (!OwnLamps.has("menu") || !isLTR()) { given = true; return; }
            int wide = OwnLamps.screen(); top = getEALManager().createLayer("own_lamps", LAYER, wide, 480); if (top == null) throw new IllegalStateException("no layer"); over = getEALManager().createNode3D(top.getNode(), "own_lamps", wide, 480f, 0); if (over == null) throw new IllegalStateException("no node");
            overLamps = new OwnLamps(getEALManager(), this) { boolean seen() { return over != null && !OwnTheme.on() && menu.shouldRender() && menu.getInOutPosition() > 0f; } AbstractWidgetController page() { return menu; } };
            overLamps.add(over, "menu", 1, 0f, 0f); OwnTheme.say("lamps in the MMI's menu");
        }
        if (menu.getInOutPosition() > 0f) overLamps.show(); overFade();
    }
    private void overFade() {
        if (over == null) return; float f = Math.max(0f, menu.getInOutPosition() * 4f - 3f); boolean on = f > 0f && menu.shouldRender() && Math.abs(menu.getMainWizardScaling() - 1f) < .001f;
        over.setVisible(on); top.getMainNode().setVisible(on); top.getNode().setVisible(on); top.getViewport().setVisible(on); if (on) { over.setPosition(menu.getX(), menu.getY(), 0f); over.setOpacity(f * menu.getRenderOpacity() * (1f - menu.getMainWizardDarkening())); }
    }
    public void disconnect() { try { drop(); overDrop(); } catch (Throwable t) { OwnTheme.fail("clearing", t); } super.disconnect(); }
    private void fail(Throwable t) { OwnTheme.fail("main menu", t); try { drop(); } catch (Throwable x) { OwnTheme.say("while clearing: " + x); } }
    private void drop() { OwnGaugePage g = gauges; gauges = null; if (g != null) g.drop(); if (lamps != null) lamps.drop(); lamps = null; OwnList l = list; list = null; if (l != null) l.drop(); }
    private void fade() {
        if (list == null) return;
        float f = menu.getInOutPosition(); list.root.setVisible(f > 0f && menu.shouldRender()); list.open(f);
        list.root.setOpacity(f * menu.getRenderOpacity() * (1f - menu.getMainWizardDarkening()) * (gauges == null ? 1f : 1f - gauges.seen()));
    }
    private void draw(RedrawContextHigh rc) {
        if (!menu.shouldRender()) { fade(); return; }
        if (list != null && list.made != OwnTheme.now()) drop();
        if (list == null) {
            list = new OwnList(getEALManager(), rc.parentNode, rc.getCalculatedNodeIndex(menu.getDepth()), "menu", this);
            IWrappedNode3DImage all = list.image("menu.png", HMIImage.PIXEL_FORMAT_RGB888, 0); list.bar("bar.png"); IWrappedNode3DImage car = null; String t = OwnTheme.NAMES[OwnTheme.now()];
            if (t.equals("a")) { list.flat = true; list.left = OwnScreen.MID; list.mid = 402; list.smallSize = 23; list.bigSize = 40; list.gap = 44; }
            if (t.equals("c")) { list.flat = true; list.left = OwnScreen.MID; list.mid = 48; list.smallSize = 23; list.bigSize = 30; list.gap = 38; }
            if (t.equals("d")) list.arc(OwnScreen.of(700f, 575f), OwnScreen.of(338f, 291f), "arc.png"); if (t.equals("d")) { list.page = menu; list.wheel(); }
            if (t.equals("e")) { list.flat = true; list.left = OwnScreen.MID; list.mid = 402; list.smallSize = 23; list.bigSize = 42; list.gap = 44; }
            if (t.equals("f")) { car = list.image("car.png", HMIImage.PIXEL_FORMAT_RGBA8888, 4); list.letters(car); }
            if (t.equals("g")) list.strips();
            if (t.equals("h")) list.stage();
            if (t.equals("i")) { OwnPage.size(all, OwnScreen.WIDE, 480f); list.halo(); }
            if (t.equals("j")) list.scan();
            if (t.equals("k")) { OwnPage.size(all, OwnScreen.WIDE, 480f); list.page = menu; list.tunnel(); }
            if (t.equals("l")) { list.above(list.image("grain.png", HMIImage.PIXEL_FORMAT_RGBA8888, 3)); }
            // the car with its lamps off, and these on top of it; Strips and Stage have them on their single pictures
            lamps = new OwnLamps(getEALManager(), this) { boolean seen() { return list != null && menu.shouldRender() && menu.getInOutPosition() > 0f; } AbstractWidgetController page() { return menu; } };
            lamps.add(list.root, t.equals("c") ? "lamp" : "menu", t.equals("j") || t.equals("k") ? 5 : 1, 0f, 0f); list.lamps = lamps; if (car != null) lamps.add(list.root, "car", 5, OwnScreen.of(120f, 30f), 34f); if (t.equals("l")) lamps.add(list.root, "car", 6, 0f, 0f);
            OwnTheme.say("main menu");
        }
        if (lamps != null && menu.getInOutPosition() > 0f) lamps.show();
        fade(); list.draw(getInheritedFont(), menu.getSlots(), menu.getFocusCursor(), menu.isBouncing() ? menu.getBounceOffset() : 0f, rc, menu.isLockingActive()); gauges(rc);
    }
    /** the page of gauges over the menu, from the press on its entry until it has gone again */
    private void gauges(RedrawContextHigh rc) {
        OwnGaugeItem g = OwnGaugeItem.of(menu); if (g == null || gauges == null && !g.open()) return;
        if (gauges == null) gauges = new OwnGaugePage(getEALManager(), rc.parentNode, rc.getCalculatedNodeIndex(menu.getDepth()) + 1, getInheritedFont(), menu, g);
        if (gauges.gone()) { OwnGaugePage p = gauges; gauges = null; p.drop(); } else gauges.draw(OwnList.color(rc, menu.getFocusCursor().getTargetItemEntry()), menu.getInOutPosition() * menu.getRenderOpacity() * (1f - menu.getMainWizardDarkening()));
        fade();
    }
}
