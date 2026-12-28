package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.SelectionMenuController;
/** The menu behind the left key: the same list as in the main menu, a second one for sub menus beside it (Silhouette: below it), the first one is darker then. */
public class OwnSelectionMenuRendererHigh extends SelectionMenuRendererHigh {
    private final SelectionMenuController menu; private OwnList list, sub; private boolean line, road;
    public OwnSelectionMenuRendererHigh(SelectionMenuController c) { super(c); menu = c; }
    public void render(RedrawContext rc) {
        if (OwnTheme.on()) try { draw((RedrawContextHigh) rc); return; } catch (Throwable t) { OwnTheme.fail("left menu", t); try { drop(); } catch (Throwable x) { OwnTheme.say("while clearing: " + x); } }
        if (list != null) try { drop(); } catch (Throwable t) { OwnTheme.fail("left menu", t); }
        super.render(rc);
    }
    public void disconnect() { try { drop(); } catch (Throwable t) { OwnTheme.fail("clearing", t); } super.disconnect(); }
    private void drop() { OwnList l = list, s = sub; list = sub = null; if (s != null) s.drop(); if (l != null) l.drop(); }
    /** Silhouette: side by side at the bottom, as in the main menu; a sub menu takes the place and moves the first row up */
    private static void row(OwnList l) { l.flat = true; l.left = OwnScreen.MID; l.mid = 402; l.smallSize = 23; l.bigSize = 38; l.gap = 44; }
    private void draw(RedrawContextHigh rc) {
        try { OwnHook.call(this, SelectionMenuRendererHigh.class, "getFont"); } catch (Exception e) { throw new IllegalStateException("no font: " + e); }      // the controller measures its words with it
        float f = menu.isConnected() && menu.shouldRender() ? menu.getInOutPosition() : 0f;
        if (f <= 0f) { if (list != null) list.root.setVisible(false); return; }
        if (list != null && list.made != OwnTheme.now()) drop();
        if (list == null) {
            list = new OwnList(getEALManager(), rc.parentNode, rc.getCalculatedNodeIndex(menu.getDepth()), "left", this); String t = OwnTheme.NAMES[OwnTheme.now()]; line = t.equals("a") || t.equals("e"); road = t.equals("c"); if (!line && !road) { list.smallSize = 26; list.bigSize = 46; list.up = list.down = 62; list.step = 48; } 
            list.image("shade.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0); if (road) list.road(OwnScreen.of(290f, 215f)); else { if (line) row(list); list.bar(line ? "white.png" : "bar_left.png"); }
            sub = new OwnList(getEALManager(), list.root, 3, "sub", this); IWrappedNode3DImage d = sub.image("white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0); d.setScale(OwnScreen.WIDE / d.getUnscaledWidth(), 480f / d.getUnscaledHeight(), 1f); d.setModulateColor(EALManager.createColorCode(0xff000000)); d.setOpacity(.6f); if (line) { row(sub); sub.bar("white.png"); } else if (road) { sub.road(OwnScreen.of(740f, 585f)); } else { sub.left = OwnScreen.of(400, 340); sub.room = OwnScreen.of(345f, 300f); sub.bigSize = 36; sub.up = 54; sub.down = 52; } OwnTheme.say("left menu");
        }
        float s = Math.max(0f, Math.min(1f, menu.getSubPosition())), b = menu.isBouncing() ? menu.getBounceOffset() : 0f;
        list.root.setVisible(true); list.root.setOpacity(f); list.root.setPosition(line || road ? 0f : -60f * (1f - f), line ? 50f * (1f - f) : 0f, 0f); if (line) list.mid = 402f - 74f * s; if (!line && !road) list.grow = 1f - s;
        boolean open = s > 0f;
        list.draw(getInheritedFont(), menu.getSlots(), menu.getFocusCursor().isVisible() || !open ? menu.getFocusCursor() : menu.getSelectionCursor(), open ? 0f : b, rc, false);
        sub.root.setVisible(open); sub.root.setOpacity(s);
        if (open) sub.draw(getInheritedFont(), menu.getSubSlots(), menu.getSubFocusCursor(), b, rc, false);
    }
}
