package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.MainWizardController;
/** Own main menu. The knob, the choice and what a press does stay with the MMI, only the drawing is new. */
public class OwnMainWizardRendererHigh extends MainWizardRendererHigh implements OwnLights.View {
    private final MainWizardController menu; private OwnList list; private IWrappedNode3DImage[] lamps; private int lit;
    /** Horizon: the car with every lamp off, and these on top of it: tail, brake, then the steps of left and of right, with their places: x and y in lamps.txt, a line for each (web/js/menus.js draws and places them) */
    private static final String[] LAMP = { "lamp_tail.png", "lamp_brake.png", "lamp_left1.png", "lamp_left2.png", "lamp_left3.png", "lamp_left4.png", "lamp_left5.png", "lamp_left6.png", "lamp_right1.png", "lamp_right2.png", "lamp_right3.png", "lamp_right4.png", "lamp_right5.png", "lamp_right6.png" };
    private static int[][] places() {
        java.util.Properties p = new java.util.Properties(); try { java.io.FileInputStream f = new java.io.FileInputStream(OwnTheme.DIR + "lamps.txt"); try { p.load(f); } finally { f.close(); } } catch (java.io.IOException e) { throw new RuntimeException("lamps.txt: " + e); }
        int[][] at = new int[LAMP.length][]; for (int i = 0; i < at.length; i++) { String s = p.getProperty(LAMP[i].substring(0, LAMP[i].length() - 4)); int k = s.indexOf(' '); at[i] = new int[] { Integer.parseInt(s.substring(0, k)), Integer.parseInt(s.substring(k + 1).trim()) }; } return at;
    }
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
    /** OwnLights asks, in the drawing thread; false = not on the screen, ask again when it is */
    public boolean lights(boolean tail, boolean brake, int left, int right) {
        if (list == null || lamps == null || !menu.shouldRender() || menu.getInOutPosition() <= 0f) { OwnLights.hide(this); return false; }
        int now = (tail ? 1 : 0) | (brake ? 2 : 0) | (left > 0 ? 2 << left : 0) | (right > 0 ? 2 << OwnLights.STEPS + right : 0); if (now == lit) return true;
        lit = now; for (int i = 0; i < lamps.length; i++) lamps[i].setVisible((now >> i & 1) != 0); menu.setCompositesDirty(true); menu.triggerRepaint(); return true;
    }
    private void drop() { OwnLights.hide(this); if (lamps != null) for (int i = 0; i < lamps.length; i++) if (lamps[i] != null) getEALManager().destroy(lamps[i]); lamps = null; OwnList l = list; list = null; if (l != null) l.drop(); }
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
            list.image("menu.png", HMIImage.PIXEL_FORMAT_RGB888, 0); list.bar("bar.png"); String t = OwnTheme.NAMES[OwnTheme.now()];
            if (t.equals("a")) { list.flat = true; list.left = 512; list.mid = 402; list.smallSize = 23; list.bigSize = 40; list.gap = 44; }
            if (t.equals("c")) { list.flat = true; list.left = 512; list.mid = 48; list.smallSize = 23; list.bigSize = 30; list.gap = 38; }
            if (t.equals("c")) { lit = 1; int[][] place = places(); lamps = new IWrappedNode3DImage[LAMP.length]; for (int i = 0; i < LAMP.length; i++) { lamps[i] = list.image(LAMP[i], HMIImage.PIXEL_FORMAT_RGBA8888, 1); lamps[i].setPosition(place[i][0], place[i][1], 0f); lamps[i].setVisible(i == 0); } }
            if (t.equals("d")) list.arc(700f, 338f, "arc.png");
            if (t.equals("e")) { list.flat = true; list.left = 512; list.mid = 402; list.smallSize = 23; list.bigSize = 42; list.gap = 44; }
            if (t.equals("f")) list.letters(list.image("car.png", HMIImage.PIXEL_FORMAT_RGBA8888, 4));
            if (t.equals("g")) list.strips();
            if (t.equals("h")) list.stage();
            OwnTheme.say("main menu");
        }
        if (lamps != null && menu.getInOutPosition() > 0f) OwnLights.show(this);
        fade(); list.draw(getInheritedFont(), menu.getSlots(), menu.getFocusCursor(), menu.isBouncing() ? menu.getBounceOffset() : 0f, rc, menu.isLockingActive());
    }
}
