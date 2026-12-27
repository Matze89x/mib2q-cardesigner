package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.MainWizardController;
/** Own main menu. The knob, the choice and what a press does stay with the MMI, only the drawing is new. */
public class OwnMainWizardRendererHigh extends MainWizardRendererHigh {
    private final MainWizardController menu; private OwnList list; private OwnLamps lamps;
    public OwnMainWizardRendererHigh(MainWizardController c) { super(c); menu = c; }
    public void render(RedrawContext rc) {
        OwnLights.start();
        if (OwnTheme.on()) try { draw((RedrawContextHigh) rc); return; } catch (Throwable t) { fail(t); }
        if (list != null) try { drop(); } catch (Throwable t) { fail(t); }
        super.render(rc);
    }
    public void inOutPositionChanged() {
        if (OwnTheme.on()) try { fade(); return; } catch (Throwable t) { fail(t); }
        super.inOutPositionChanged();
    }
    public void disconnect() { try { drop(); } catch (Throwable t) { OwnTheme.fail("clearing", t); } super.disconnect(); }
    private void fail(Throwable t) { OwnTheme.fail("main menu", t); try { drop(); } catch (Throwable x) { OwnTheme.say("while clearing: " + x); } }
    private void drop() { if (lamps != null) lamps.drop(); lamps = null; OwnList l = list; list = null; if (l != null) l.drop(); }
    private void fade() {
        if (list == null) return;
        float f = menu.getInOutPosition(); list.root.setVisible(f > 0f && menu.shouldRender());
        list.root.setOpacity(f * menu.getRenderOpacity() * (1f - menu.getMainWizardDarkening()));
    }
    private void draw(RedrawContextHigh rc) {
        if (!menu.shouldRender()) { fade(); return; }
        if (list != null && list.made != OwnTheme.now()) drop();
        if (list == null) {
            list = new OwnList(getEALManager(), rc.parentNode, rc.getCalculatedNodeIndex(menu.getDepth()), "menu", this);
            list.image("menu.png", HMIImage.PIXEL_FORMAT_RGB888, 0); list.bar("bar.png"); IWrappedNode3DImage car = null; String t = OwnTheme.NAMES[OwnTheme.now()];
            if (t.equals("a")) { list.flat = true; list.left = 512; list.mid = 402; list.smallSize = 23; list.bigSize = 40; list.gap = 44; }
            if (t.equals("c")) { list.flat = true; list.left = 512; list.mid = 48; list.smallSize = 23; list.bigSize = 30; list.gap = 38; }
            if (t.equals("d")) list.arc(700f, 338f, "arc.png");
            if (t.equals("e")) { list.flat = true; list.left = 512; list.mid = 402; list.smallSize = 23; list.bigSize = 42; list.gap = 44; }
            if (t.equals("f")) { car = list.image("car.png", HMIImage.PIXEL_FORMAT_RGBA8888, 4); list.letters(car); }
            if (t.equals("g")) list.strips();
            if (t.equals("h")) list.stage();
            // the car with its lamps off, and these on top of it; Strips and Stage have them on their single pictures
            lamps = new OwnLamps(getEALManager(), this) { boolean seen() { return list != null && menu.shouldRender() && menu.getInOutPosition() > 0f; } AbstractWidgetController page() { return menu; } };
            lamps.add(list.root, t.equals("c") ? "lamp" : "menu", 1, 0f, 0f); list.lamps = lamps; if (car != null) lamps.add(list.root, "car", 5, 120f, 34f);
            OwnTheme.say("main menu");
        }
        if (lamps != null && menu.getInOutPosition() > 0f) lamps.show();
        fade(); list.draw(getInheritedFont(), menu.getSlots(), menu.getFocusCursor(), menu.isBouncing() ? menu.getBounceOffset() : 0f, rc, menu.isLockingActive());
    }
}
