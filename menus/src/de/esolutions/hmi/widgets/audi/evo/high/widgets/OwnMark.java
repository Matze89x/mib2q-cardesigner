package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
/** What marks a line of a list: a bar and a soft glow in the function's colour (or what the theme's pictures make of it), three dots where a press on the right key offers more. */
class OwnMark {
    private final EALManager m; private final IWrappedNode3D own; private final IWrappedNode3DImage bar, glow, more; private int color; final int made = OwnTheme.now();
    OwnMark(EALManager m, IWrappedNode3D beside, Object owner) {
        this.m = m; if (beside.getParent() == null) throw new IllegalStateException("cursor without a page");
        own = m.createNode3D(beside.getParent(), "own_cursor", 1f, 1f, beside.getNodeIndex());
        glow = OwnList.image(m, own, "glow.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0, owner); bar = OwnList.image(m, own, "mark.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1, owner);
        more = OwnList.image(m, own, "more.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2, owner);
    }
    void show(boolean b) { own.setVisible(b); }
    void put(float x, float y, float w, float h, float seen, int c, boolean dots) {
        own.setVisible(true); own.setPosition(x, y, 0f); own.setOpacity(seen);
        bar.setScale(4f / bar.getUnscaledWidth(), h / bar.getUnscaledHeight(), 1f); glow.setScale(w / glow.getUnscaledWidth(), h / glow.getUnscaledHeight(), 1f);
        more.setVisible(dots); more.setPosition(w - 22f, (h - more.getUnscaledHeight()) / 2f, 0f);
        if (c != color) { color = c; int k = EALManager.createColorCode(c); bar.setModulateColor(k); glow.setModulateColor(k); more.setModulateColor(k); }
    }
    void drop() { m.destroy(bar); m.destroy(glow); m.destroy(more); m.destroy(own); }
}
