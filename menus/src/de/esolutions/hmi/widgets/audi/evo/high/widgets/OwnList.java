package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.AbstractPlaceholderMenuController;
import java.util.*;
/** A turning list of words: the chosen one large on a fixed line, the others smaller above and below, a bar in the function's colour on the edge. */
class OwnList {
    float mid = 222, up = 64, down = 62, step = 37, left = 52; int smallSize = 24, bigSize = 50;
    private static final float[] SEEN = { 1f, .85f, .6f, .36f, 0f };
    final int made = OwnTheme.now(); boolean flat, road; float grow = 1f; /* 0: the chosen line is no larger than the others */ float gap = 40; final IWrappedNode3D root; private final EALManager m; private final Object owner;
    IWrappedNode3DImage bar; private IWrappedFont small, big; private final Map rows = new IdentityHashMap(); private int color;
    private static class Row { IWrappedNode3DText small, big; String text; float w1; }

    OwnList(EALManager m, IWrappedNode3D parent, int index, String name, Object owner) {
        this.m = m; this.owner = owner; if (parent == null) throw new IllegalStateException("no parent for " + name);
        root = m.createNode3D(parent, "own_" + name, 1024f, 480f, index); if (root == null) throw new IllegalStateException("no node " + name);
    }
    IWrappedNode3DImage image(String name, int format, int index) { return image(m, root, name, format, index, owner); }
    static IWrappedNode3DImage image(EALManager m, IWrappedNode3D parent, String name, int format, int index, Object owner) {
        IWrappedNode3DImage n = m.createImage3D(parent, "own_" + name, m.createTextureDescription(new HMIImage(OwnTheme.file(name), format), null, false), index, true, owner);
        if (n == null) throw new IllegalStateException("no picture " + name);
        return n;
    }
    /** Horizon: the lines come up the road, the chosen one in front on a light in the function's colour; left = its middle */
    private static final float[] ROAD_Y = { 380, 288, 230, 189, 160, 140 }, ROAD_Z = { 46, 34, 26, 20, 16, 13 }, ROAD_SEEN = { 1f, .85f, .62f, .42f, .25f, 0f };
    void road(float middle) { road = true; left = middle; smallSize = 26; bigSize = 46; bar = image("rule.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1); bar.setScale(360f / bar.getUnscaledWidth(), 4f / bar.getUnscaledHeight(), 1f); bar.setPosition(middle - 180f, 398f, 0f); }
    private static float between(float[] v, float a) { if (a >= v.length - 1) return v[v.length - 1]; int k = (int) a; return v[k] + (v[k + 1] - v[k]) * (a - k); }
    private void onRoad(RedrawContextHigh rc, AbstractPlaceholderMenuController.PlaceholderItemEntry s, float d, boolean locking) {
        if (Math.abs(d) < .5f) tint(rc, s);
        if (d <= -2f || d >= ROAD_Y.length - 1) return; Row r = words(s); if (r == null) return; float y, z, seen;
        if (d >= 0f) { y = between(ROAD_Y, d); z = between(ROAD_Z, d); seen = between(ROAD_SEEN, d); } else { y = ROAD_Y[0] + 68f * Math.min(1f, -d); z = bigSize + (22f - bigSize) * Math.min(1f, -d); seen = d > -1f ? 1f + .6f * d : .4f * (2f + d); }
        z = Math.min(z, 400f * smallSize / Math.max(1f, r.w1)); show(s, r, z, left - r.w1 * z / smallSize / 2f, y, seen, locking, true);
    }
    void bar(String name) { bar = image(name, HMIImage.PIXEL_FORMAT_RGBA8888, 1); bar.setPosition(0f, mid - 45f, 0f); }
    void drop() {
        for (Iterator i = rows.values().iterator(); i.hasNext();) { Row r = (Row) i.next(); m.destroy(r.small); m.destroy(r.big); }
        rows.clear(); m.destroy(bar); m.destroy(root);
    }
    /** the MMI only hands out the entries its ring has room for: from one of them the view's start is known, the others follow */
    void draw(IWrappedFont font, List slots, AbstractPlaceholderMenuController.Cursor cursor, float bounce, RedrawContextHigh rc, boolean locking) {
        if (small == null) { small = new WrappedFont(smallSize, font.getFontGroup()); big = new WrappedFont(bigSize, font.getFontGroup()); }
        for (Iterator i = rows.values().iterator(); i.hasNext();) { Row r = (Row) i.next(); r.small.setVisible(false); r.big.setVisible(false); }
        for (int i = 0; i < slots.size(); i++) {
            AbstractPlaceholderMenuController.Slot s = (AbstractPlaceholderMenuController.Slot) slots.get(i);
            if (s.getItemEntry() == null || !s.isEnabled()) continue;
            AbstractPlaceholderMenuController.PlaceholderItemEntry x = s.getItemEntry(), y, mid = cursor.getTargetItemEntry();
            float start = x.getPosition() - s.getPosition() + (cursor.isVisible() || mid == null ? cursor.getCurrentPosition() + bounce : mid.getPosition() - x.getPosition() + s.getPosition());
            // entries can stand further apart than one row (the MMI leaves room for hidden ones), so rows are counted, not positions
            for (int n = 0; n < 50 && (y = x.getNextIteratedEntry(false)) != null; n++) x = y;
            List all = new ArrayList();
            for (int n = 0; n < 50 && x != null; n++, x = x.getNextIteratedEntry(true)) if (x.isVisible()) all.add(x);
            float here = 0f;
            for (int n = 0; n < all.size(); n++) {
                float p = pos(all, n);
                if (start <= p) { here = n == 0 ? start - p : n - (p - start) / Math.max(.001f, p - pos(all, n - 1)); break; }
                here = n + Math.min(1f, start - p);
            }
            if (flat) { across(rc, all, here, locking); return; }
            if (road) { for (int n = 0; n < all.size(); n++) onRoad(rc, (AbstractPlaceholderMenuController.PlaceholderItemEntry) all.get(n), n - here, locking); return; }
            for (int n = 0; n < all.size(); n++) row(rc, (AbstractPlaceholderMenuController.PlaceholderItemEntry) all.get(n), n - here, locking);
            return;
        }
    }
    private static float pos(List l, int n) { return ((AbstractPlaceholderMenuController.PlaceholderItemEntry) l.get(n)).getPosition(); }
    /** side by side: every word as wide as it is, the chosen one in the middle with the line below it */
    private void across(RedrawContextHigh rc, List all, float here, boolean locking) {
        int k = all.size(); float[] at = new float[k], w = new float[k]; float x = 0f, mid = 0f;
        for (int n = 0; n < k; n++) {
            Row r = words((AbstractPlaceholderMenuController.PlaceholderItemEntry) all.get(n)); float near = Math.max(0f, 1f - Math.abs(n - here));
            w[n] = r == null ? 0f : r.w1 * (1f + near * ((float) bigSize / smallSize - 1f)); x += n == 0 ? 0f : (w[n - 1] + w[n]) / 2f + gap; at[n] = x;
        }
        int lo = Math.max(0, Math.min(k - 1, (int) Math.floor(here))), hi = Math.min(k - 1, lo + 1); float f = Math.max(0f, Math.min(1f, here - lo));
        mid = at[lo] + (at[hi] - at[lo]) * f; float line = w[lo] + (w[hi] - w[lo]) * f;
        for (int n = 0; n < k; n++) {
            AbstractPlaceholderMenuController.PlaceholderItemEntry s = (AbstractPlaceholderMenuController.PlaceholderItemEntry) all.get(n); Row r = words(s); if (r == null) continue;
            float d = Math.abs(n - here), c = left + at[n] - mid, near = Math.max(0f, 1f - d), seen = d < 1f ? 1f - .3f * d : Math.max(.25f, .7f - .12f * (d - 1f));
            if (d < .5f) tint(rc, s);
            if (c + w[n] / 2f < 0f || c - w[n] / 2f > 1024f) continue;
            float edge = Math.min(c - w[n] / 2f, 1024f - c - w[n] / 2f); if (edge < 40f) seen *= Math.max(0f, (edge + w[n] * .8f) / (40f + w[n] * .8f));   // a long word may stand half outside
            show(s, r, near, c - w[n] / 2f, this.mid, seen, locking);
        }
        if (bar != null) { float b = line + 24f; bar.setScale(b / bar.getUnscaledWidth(), 3f / bar.getUnscaledHeight(), 1f); bar.setPosition(left - b / 2f, this.mid + 15f, 0f); }
    }
    private void tint(RedrawContextHigh rc, AbstractPlaceholderMenuController.PlaceholderItemEntry s) {
        if (bar == null) return;
        int[] own = s.getItem().getColorIndices(), all = rc.getActiveColorPlate();
        int c = own != null && own.length > 0 && all != null && all.length > own[0] ? all[own[0]] : rc.getColor(0);
        if (c != color) { color = c; bar.setModulateColor(EALManager.createColorCode(c)); }
    }
    private Row words(AbstractPlaceholderMenuController.PlaceholderItemEntry s) {
        String text = s.getLabelText(); if (text == null) return null;
        Row r = (Row) rows.get(s);
        if (r == null) {
            r = new Row(); r.text = text; r.small = m.createText3D(root, "own_s", text, small, 2); r.big = m.createText3D(root, "own_b", text, big, 2);
            if (r.small == null || r.big == null) throw new IllegalStateException("no text");
            r.small.setVisible(false); r.big.setVisible(false); rows.put(s, r); r.w1 = m.getTextWidth(text, small);
        } else if (!text.equals(r.text)) { r.small.setText(text, small); r.big.setText(text, big); r.text = text; r.w1 = m.getTextWidth(text, small); }
        return r;
    }
    private void show(AbstractPlaceholderMenuController.PlaceholderItemEntry s, Row r, float near, float x, float y, float seen, boolean locking) { show(s, r, smallSize + (bigSize - smallSize) * near * grow, x, y, seen, locking, near > .5f); }
    private void show(AbstractPlaceholderMenuController.PlaceholderItemEntry s, Row r, float size, float x, float y, float seen, boolean locking, boolean large) {
        if (!s.isEnabled() || locking && s.getItem().isLockable()) seen *= .5f;
        large &= size > (smallSize + bigSize) / 2f; float scale = size / (large ? bigSize : smallSize);
        IWrappedNode3DText n = large ? r.big : r.small;
        n.setScale(scale, scale, 1f); n.setPosition(x, y, 0f); n.setOpacity(seen); n.setColor(EALManager.createColorCode(-1)); n.setVisible(true);
    }
    private void row(RedrawContextHigh rc, AbstractPlaceholderMenuController.PlaceholderItemEntry s, float d, boolean locking) {
        float a = Math.abs(d);
        if (a < .5f) tint(rc, s);
        if (a >= SEEN.length - 1) return; Row r = words(s); if (r == null) return;
        float near = Math.max(0f, 1f - a), side = d < 0 ? -(a < 1f ? up * a : up + step * (a - 1f)) : (a < 1f ? down * a : down + step * (a - 1f));
        int k = (int) a; float seen = SEEN[k] + (SEEN[k + 1] - SEEN[k]) * (a - k);
        show(s, r, near, left, mid + side, seen, locking);
    }
}
