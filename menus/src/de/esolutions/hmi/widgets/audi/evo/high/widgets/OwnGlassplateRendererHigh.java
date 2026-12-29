package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.*;
/** The frame round every page's lists: gone. The lists, which the MMI draws into a picture for its glass, are shown as they are, on a soft shade.
 *  While the MMI listens to a voice (numbers beside the lines) its own frame stays. */
public class OwnGlassplateRendererHigh extends GlassplateRendererHigh {
    private static final int[] KEYS = { 239, 445, 926, 927 }; private static int background = -1; private static boolean keys;
    private final GlassplateController plate; private IWrappedNode3D own; private IWrappedNode3DImage shade, page, line; private IWrappedLayer from; private int made;
    public OwnGlassplateRendererHigh(GlassplateController c) { super(c); plate = c; }
    protected void applyProperties(RedrawContextHigh rc) {
        try { behind(); } catch (Throwable t) { OwnTheme.fail("background", t); }
        super.applyProperties(rc);
        try {
            boolean free = OwnTheme.on() && plate.getSCDText() == null && plate.getSdsNumbersVisible() == 0f;
            if (free) free(); else if (own != null) own.setVisible(false);      // not destroyed: the page's picture belongs to the frame too
        } catch (Throwable t) { OwnTheme.fail("frame", t); try { away(); applyVisibility(true); } catch (Throwable x) { OwnTheme.say("while clearing: " + x); } }
    }
    /** the picture behind all pages and the menu key's follow the theme; the MMI keeps pictures by number, so the old ones have to leave its store */
    private void behind() {
        int t = OwnTheme.now(); EALManager m = getEALManager(); if (background < 0) background = t;
        if (keys && own == null) { ((LRUTextureCache) m.getCache(0)).clearBufferIfPossible(); keys = false; for (int i = 0; i < KEYS.length; i++) keys |= m.createTextureDescription(KEYS[i], false, -1).isTextureCached(); }
        if (background == t) return; background = t; keys = true;
        int id = m.getBackgroundImageID(); if (id == -1) return;
        m.setBackgroundImageID(-1); m.updateBackgroundImageNode(this); forget((LRUTextureCache) m.getCache(0), id);
        m.setBackgroundImageID(id); m.updateBackgroundImageNode(this); OwnTheme.say("background " + id);
    }
    /** the dial beside some lists: the page keeps the picture that it was made with */
    private static final Integer DIAL = new Integer(464);
    static void dials(AbstractWidget w, EALManager m) throws Exception {
        Object r = w instanceof IconController ? ((IconController) w).getRenderer() : null, d = r instanceof IconRendererHigh ? OwnHook.get(r, "displayData") : null;
        if (d != null && DIAL.equals(((TextureDescription) d).getCacheKey())) { forget((LRUTextureCache) ((TextureDescription) d).getCache(), DIAL.intValue()); OwnHook.field(r.getClass(), "displayData").set(r, null); OwnTheme.say("dial anew"); }
        java.util.List l = w.getChildren(); if (l != null) for (int i = 0; i < l.size(); i++) if (l.get(i) instanceof AbstractWidget) dials((AbstractWidget) l.get(i), m);
    }
    private static void forget(LRUTextureCache c, int id) {
        try {
            java.lang.reflect.Field f = LRUTextureCache.class.getDeclaredField("texDescrCounter"); f.setAccessible(true);
            Object e = ((java.util.Map) f.get(c)).get(new Integer(id)); if (e == null) return;
            java.lang.reflect.Method d = LRUTextureCache.class.getDeclaredMethod("freeCacheEntry", new Class[] { e.getClass() }); d.setAccessible(true); d.invoke(c, new Object[] { e });
        } catch (Exception x) { OwnTheme.say("background stays: " + x); }
    }
    protected void applyVisibility(boolean b) { super.applyVisibility(b); if (own != null) own.setVisible(b && OwnTheme.on()); }
    private IWrappedLayer layer() { try { return (IWrappedLayer) OwnHook.get(this, "offscreenLayer"); } catch (Exception e) { throw new IllegalStateException("no layer: " + e); } }
    private void free() {
        IWrappedLayer offscreenLayer = layer();
        boolean side = plate.isOptionGlassPlate(); if (offscreenLayer == null && !side) return;
        EALManager m = getEALManager(); float w = plate.getWidth(), h = plate.getHeight();
        if (own == null || from != offscreenLayer) {
            away(); from = offscreenLayer; made = -1;
            own = m.createNode3D(node.getParent(), "own_page", w, h, node.getNodeIndex()); 
            IWrappedTexture t = from == null ? null : from.getViewport().enableOffscreen(); if (t == null && !side) throw new IllegalStateException("no page");
            OwnTheme.say((side ? "side " : "page ") + (int) w + "x" + (int) h + (t == null ? " empty" : ""));
            if (t != null) page = m.createImage3D(own, "own_page_text", t, 1, true, this); if (t != null && page == null) throw new IllegalStateException("no page picture");
            line = OwnList.image(m, own, "line.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2, this);
        }
        if (made != OwnTheme.now()) { made = OwnTheme.now(); m.destroy(shade); shade = OwnList.image(m, own, side ? "side.png" : "page.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0, this); }
        super.applyVisibility(false);
        own.setVisible(true); own.setPosition(node.getX(), node.getY(), 0f); own.setOpacity(plate.getRenderOpacity());
        own.setSize(w, h); own.setClipping(true); shade.setScale(w / shade.getUnscaledWidth(), h / shade.getUnscaledHeight(), 1f); shade.setVisible(side || w < OwnScreen.of(900f, 720f) && !drawn);
        line.setVisible(plate.getSeparatorVisible()); line.setPosition(12f, plate.getSeparatorYPosition(), 0f); line.setScale((w - 24f) / line.getUnscaledWidth(), 1f, 1f);
        if (page != null) page.invalidateObject();
    }
    /** the shade is for the MMI's lists only: b = the page draws its list itself */
    private boolean drawn; public void drawn(boolean b) { drawn = b; if (shade != null) shade.setVisible(plate.isOptionGlassPlate() || plate.getWidth() < OwnScreen.of(900f, 720f) && !b); }
    public void contentChanged() { super.contentChanged(); if (page != null && OwnTheme.on()) page.invalidateObject(); }
    private void away() { EALManager m = getEALManager(); if (own != null && m != null) { m.destroy(page); m.destroy(shade); m.destroy(line); m.destroy(own); } own = null; page = shade = line = null; from = null; }
    public void disconnect() { try { away(); } catch (Throwable t) { OwnTheme.fail("clearing", t); } super.disconnect(); }
}
