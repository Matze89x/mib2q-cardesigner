package de.esolutions.hmi.widgets.audi.evo.high.widgets;
import de.esolutions.hmi.widgets.audi.base.*;
import de.esolutions.hmi.widgets.audi.base.eal.*;
import de.esolutions.hmi.widgets.audi.evo.high.RedrawContextHigh;
import de.esolutions.hmi.widgets.audi.evo.widgets.AbstractPlaceholderMenuController;
import java.util.*;
/** A turning list of words: the chosen one large on a fixed line, the others smaller above and below, a bar in the function's colour on the edge. */
class OwnList {
    float mid = 261, up = 78, down = 54, step = 42, left = OwnScreen.of(68f, 48f), room = OwnScreen.of(345f, 285f); /* for the chosen word */ int smallSize = 26, bigSize = 60; /* the same places as on the pages (OwnPage) */
    private static final float[] SEEN = { 1f, .7f, .45f, .25f, 0f };
    final int made = OwnTheme.now(); boolean flat, road; float grow = 1f; /* 0: the chosen line is no larger than the others */ float gap = 40; final IWrappedNode3D root; private final EALManager m; private final Object owner;
    OwnLamps lamps; de.esolutions.hmi.widgets.audi.base.widgets.AbstractWidgetController page; IWrappedNode3DImage bar; private IWrappedFont like; private final Map rows = new IdentityHashMap(); private int color, layer = 2; /* the words' */
    private static class Row { IWrappedNode3DText small, big, huge; IWrappedFont low, high; String text; float w1, hugeW; int hugeZ; IWrappedNode3D strip, on; IWrappedNode3DImage pic; int no; }

    OwnList(EALManager m, IWrappedNode3D parent, int index, String name, Object owner) {
        this.m = m; this.owner = owner; if (parent == null) throw new IllegalStateException("no parent for " + name);
        root = m.createNode3D(parent, "own_" + name, OwnScreen.WIDE, 480f, index); if (root == null) throw new IllegalStateException("no node " + name);
    }
    IWrappedNode3DImage image(String name, int format, int index) { return image(m, root, name, format, index, owner); }
    private IWrappedNode3D[] ons = {}; private IWrappedNode3D group(IWrappedNode3D in, int index) { IWrappedNode3D n = m.createNode3D(in, "own_on", OwnScreen.WIDE, 480f, index); if (n == null) throw new IllegalStateException("no group"); return n; }
    static IWrappedNode3DImage image(EALManager m, IWrappedNode3D parent, String name, int format, int index, Object owner) {
        IWrappedNode3DImage n = m.createImage3D(parent, "own_" + name, m.createTextureDescription(new HMIImage(OwnTheme.file(name), format), null, false), index, true, owner);
        if (n == null) throw new IllegalStateException("no picture " + name);
        return n;
    }
    /** Horizon: the lines come up the road, the chosen one in front on a light in the function's colour; left = its middle */
    private static final float[] ROAD_Y = { 352, 266, 212, 170, 138, 112 }, ROAD_Z = { 46, 34, 28, 24, 21, 19 }, ROAD_SEEN = { 1f, .8f, .55f, .33f, 0f, 0f };
    void road(float middle) { road = true; left = middle; smallSize = 26; bigSize = 46; bar = image("rule.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1); bar.setScale(360f / bar.getUnscaledWidth(), 4f / bar.getUnscaledHeight(), 1f); bar.setPosition(middle - 180f, 370f, 0f); }
    private static float between(float[] v, float a) { if (a >= v.length - 1) return v[v.length - 1]; int k = (int) a; return v[k] + (v[k + 1] - v[k]) * (a - k); }
    private void onRoad(RedrawContextHigh rc, AbstractPlaceholderMenuController.PlaceholderItemEntry s, float d, boolean locking) {
        if (Math.abs(d) < .5f) tint(rc, s);
        if (d <= -2f || d >= ROAD_Y.length - 1) return; Row r = words(s); if (r == null) return; float y, z, seen;
        if (d >= 0f) { y = between(ROAD_Y, d); z = between(ROAD_Z, d); seen = between(ROAD_SEEN, d); } else { y = ROAD_Y[0] + 68f * Math.min(1f, -d); z = bigSize + (22f - bigSize) * Math.min(1f, -d); seen = d > -1f ? 1f + .6f * d : .4f * (2f + d); }
        z = Math.min(z, 400f * smallSize / Math.max(1f, r.w1)); show(s, r, z, left - r.w1 * z / smallSize / 2f, y, seen, locking, true);
    }
    // ---- Wheel: round the rim; Letters: one word, huge, behind the car; Strips: every function on its own part of the car
    private static final int ARC = 1, LETTERS = 2, STRIPS = 3, STAGE = 4, HALO = 5, SCAN = 6, TUNNEL = 7, ABOVE = 8; private int way; private IWrappedNode3DImage[] views = {}; private float cx, radius; private IWrappedNode3DImage[] dots = {};
    void arc(float x, float r, String mark) { way = ARC; cx = x; radius = r; smallSize = 23; bigSize = 46; m.destroy(bar); bar = image(mark, HMIImage.PIXEL_FORMAT_RGBA8888, 1); bar.setPosition(x - r + 6f, 240f - bar.getUnscaledHeight() / 2f, 0f); }
    // the wheel turns: with the knob, and with the car. The brake disc behind it (behind.png), its own light and the wing before it (over.png) stay where they are; fast, the spokes run into each other (blur.png)
    private static final float STEP = 45f, FRAME = 7f, MORE = 4f, ROUND = 360f / 2.1f / 3600f; /* degrees for a line, in one picture of 50 ms (a rim of 15 spokes looks the same every 24: from 12 on it would seem to turn back), and for a km/h in 1 ms: a tyre is about 2.1 m round */
    private IWrappedNode3D turn; private IWrappedNode3DImage wheel, blur; private float pace, turned, line; private OwnLights.Driver driver;
    void wheel() {
        layer = 8; int[] c = OwnLamps.at("wheel"), o = OwnLamps.at("over"); turn = m.createNode3D(root, "own_turn", 1f, 1f, 2); if (turn == null) throw new IllegalStateException("no wheel"); turn.setPosition(c[0], c[1], 0f);
        wheel = image(m, turn, "wheel.png", HMIImage.PIXEL_FORMAT_RGBA8888, 0, owner); wheel.setPosition(-wheel.getUnscaledWidth() / 2f, -wheel.getUnscaledHeight() / 2f, 0f);
        IWrappedNode3DImage disc = image("behind.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1); disc.setPosition(c[0] - disc.getUnscaledWidth() / 2f, c[1] - disc.getUnscaledHeight() / 2f, 0f); more.add(disc);
        blur = image("blur.png", HMIImage.PIXEL_FORMAT_RGBA8888, 3); blur.setPosition(c[0] - blur.getUnscaledWidth() / 2f, c[1] - blur.getUnscaledHeight() / 2f, 0f); blur.setVisible(false);
        IWrappedNode3DImage over = image("over.png", HMIImage.PIXEL_FORMAT_RGBA8888, 4); over.setPosition(o[0], o[1], 0f); more.add(over);
        driver = new OwnLights.Driver() { public void drive() { if (!gone && !rolling) try { if (root.isVisible()) { at = 0L; spin(); page.triggerRepaint(); } else OwnLights.deaf(this); } catch (Throwable t) { still(t); } } };
    }
    private void still(Throwable t) { OwnTheme.say("the wheel stands still: " + t); rolling = true; OwnLights.deaf(driver); }
    /** the MMI turns a picture anticlockwise for more degrees: so it rolls to the left, where the car's front is; with the knob its left edge goes along with the words */
    private void spin() {
        long t = System.currentTimeMillis(); float dt = at == 0L ? 0f : Math.min(100f, t - at), v = OwnLights.speed(); at = t; pace += (v - pace) * (1f - (float) Math.exp(-dt / 250f)); if (v == 0f && pace < .4f) pace = 0f;
        float a = pace * ROUND * dt, k = Math.min(1f, dt / 50f), b = Math.max(0f, Math.min(1f, (pace - 8f) / 24f)); if (a > FRAME * k) a = k * (FRAME + MORE * (1f - (float) Math.exp((FRAME - a / k) / 20f))); turned = (turned + (OwnLights.back() ? -a : a)) % 360f;
        turn.setRotationZ(turned - STEP * line); b = .86f * b * b * (3f - 2f * b); blur.setVisible(b > .01f); blur.setOpacity(b); wheel.setOpacity(1f - b);
        if (pace == 0f && v == 0f || rolling || gone) return; de.audi.atip.hmi.event.EventDispatcher d = AbstractWidget.framework.getHMIService().getEventDispatcher(); if (d == null) return;
        rolling = true; d.postEvent(new de.audi.atip.hmi.event.RunnableEvent(new Runnable() { public void run() { rolling = false; if (!gone) try { if (root.isVisible()) { spin(); page.triggerRepaint(); } else { pace = 0f; OwnLights.deaf(driver); } } catch (Throwable t) { still(t); } } }), pace > 40f ? 50L : 33L);
    }
    void letters(IWrappedNode3DImage car) { way = LETTERS; car.setPosition(OwnScreen.of(120f, 30f), 34f, 0f); m.destroy(bar); bar = image("white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 5); size(bar, 50f, 3f); }
    void strips() { way = STRIPS; smallSize = 23; bigSize = 48; m.destroy(bar); bar = image("white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 9); }
    private static void size(IWrappedNode3DImage n, float w, float h) { n.setScale(w / n.getUnscaledWidth(), h / n.getUnscaledHeight(), 1f); }
    private static AbstractPlaceholderMenuController.PlaceholderItemEntry entry(List l, int n) { return (AbstractPlaceholderMenuController.PlaceholderItemEntry) l.get(n); }
    private static final float[] ARC_SEEN = { 1f, .7f, .4f, 0f };
    private void onArc(RedrawContextHigh rc, List all, float here, boolean locking) {
        if (turn != null) { line = here; if (!rolling) { OwnLights.listen(driver); at = 0L; spin(); } else turn.setRotationZ(turned - STEP * line); }
        for (int n = 0; n < all.size(); n++) {
            float d = n - here, a = Math.abs(d); if (a >= 3f) continue; AbstractPlaceholderMenuController.PlaceholderItemEntry s = entry(all, n); Row r = words(s); if (r == null) continue; if (a < .5f) tint(rc, s);
            float near = Math.max(0f, 1f - a), z = smallSize + (Math.min(bigSize, smallSize * OwnScreen.of(290f, 222f) / Math.max(1f, r.w1)) - smallSize) * near, w = r.w1 * z / smallSize; double t = Math.toRadians(15f * d);
            show(s, r, z, cx - radius * (float) Math.cos(t) - 14f - 12f * near - w, 240f + radius * (float) Math.sin(t) + z * .35f, between(ARC_SEEN, a), locking, near > .5f);
        }
    }
    private void letters(RedrawContextHigh rc, List all, float here, boolean locking) {
        int k = all.size();
        if (dots.length != k) { for (int i = 0; i < dots.length; i++) m.destroy(dots[i]); dots = new IWrappedNode3DImage[k]; for (int i = 0; i < k; i++) { dots[i] = image("white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 4); size(dots[i], 50f, 3f); dots[i].setPosition(OwnScreen.MID + (i - k / 2f) * 62f + 6f, 420f, 0f); dots[i].setOpacity(.22f); } }
        bar.setPosition(OwnScreen.MID + (here - k / 2f) * 62f + 6f, 420f, 0f);
        for (int n = 0; n < k; n++) {
            float d = n - here, a = Math.abs(d); if (a >= .7f) continue; AbstractPlaceholderMenuController.PlaceholderItemEntry s = entry(all, n); Row r = words(s); if (r == null) continue; if (a < .5f) tint(rc, s);
            if (r.huge == null) { r.hugeZ = r.w1 * HUGE / smallSize > OwnScreen.of(960f, 750f) ? 120 : HUGE; IWrappedFont huge = OwnFont.of(r.hugeZ, r.text, like); r.huge = OwnFont.text(m, root, "own_h", r.text, huge, 2); if (r.huge == null) throw new IllegalStateException("no text"); r.hugeW = OwnFont.width(m, r.text, huge); }
            float z = Math.min(MOST, r.hugeZ * OwnScreen.of(940f, 735f) / Math.max(1f, r.hugeW)), q = z / r.hugeZ, seen = 1f - a / .7f; if (!s.isEnabled() || locking && s.getItem().isLockable()) seen *= .5f;
            r.huge.setScale(q, q, 1f); r.huge.setPosition(OwnScreen.MID - r.hugeW * q / 2f + d * 420f, TOP + z * .72f, 0f); r.huge.setOpacity(seen); r.huge.setColor(EALManager.createColorCode(color(rc, s))); r.huge.setVisible(true);
        }
    }
    static final int HUGE = 180; static final float MOST = 250f, TOP = 44f;
    private static final float WIDE = OwnScreen.of(440f, 350f), GAP = 5f, TALL = 430f;
    private void strips(RedrawContextHigh rc, List all, float here, boolean locking) {
        int k = all.size(); here = Math.max(0f, Math.min(k - 1f, here)); float slim = k < 2 ? 0f : (OwnScreen.WIDE - WIDE - GAP * (k - 1)) / (k - 1), x = 0f;
        for (int n = 0; n < k; n++) {
            AbstractPlaceholderMenuController.PlaceholderItemEntry s = entry(all, n); Row r = words(s); float near = Math.max(0f, 1f - Math.abs(n - here)), w = slim + (WIDE - slim) * near; if (r == null) { x += w + GAP; continue; }
            if (r.strip == null || r.no != n) { gone(r); r.no = n; r.strip = m.createNode3D(root, "own_strip", w, TALL, 1); if (r.strip == null) throw new IllegalStateException("no strip"); r.strip.setClipping(true); r.pic = image(m, r.strip, "strip" + (n % 6 + 1) + ".png", HMIImage.PIXEL_FORMAT_RGB888, 0, owner); r.on = group(r.strip, 1); lamps.add(r.on, "strip" + (n % 6 + 1), 0, 0f, 0f); }
            r.strip.setVisible(true); r.strip.setSize(w, TALL); r.strip.setPosition(x, 0f, 0f); r.pic.setPosition((w - r.pic.getUnscaledWidth()) / 2f, 0f, 0f); r.pic.setOpacity(.55f + .45f * near); r.on.setPosition((w - r.pic.getUnscaledWidth()) / 2f, 0f, 0f); lamps.limit(r.on, (r.pic.getUnscaledWidth() - w) / 2f, (r.pic.getUnscaledWidth() + w) / 2f); r.on.setOpacity(.55f + .45f * near);
            float seen = !s.isEnabled() || locking && s.getItem().isLockable() ? .5f : 1f, a = Math.max(0f, 1f - 2f * near), b = Math.max(0f, 2f * near - 1f);
            r.small.setRotationZ(-90f); r.small.setPosition(x + w / 2f + 8f, 412f, 0f); r.small.setOpacity(.85f * seen * a); r.small.setColor(EALManager.createColorCode(-1)); r.small.setVisible(a > .01f);
            r.big.setPosition(x + 26f, 398f, 0f); r.big.setOpacity(seen * b); r.big.setColor(EALManager.createColorCode(-1)); r.big.setVisible(b > .01f);
            if (near >= .5f) { tint(rc, s); size(bar, w, 4f); bar.setPosition(x, TALL - 4f, 0f); }
            x += w + GAP;
        }
    }
    /** Stage: the list always stands on the same height at the left, the rest of the screen shows the car, from another side for every function */
    void stage() { way = STAGE; smallSize = 26; bigSize = 46; m.destroy(bar); bar = image("white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 3); size(bar, 5f, 68f); bar.setPosition(0f, 206f, 0f); views = new IWrappedNode3DImage[9]; ons = new IWrappedNode3D[9]; }
    private static final float[] STAGE_SEEN = { 1f, .8f, .5f, .26f, .12f, 0f };
    /** how far from the chosen line's middle a line stands */
    static float away(float d) { float a = Math.abs(d), y = a < 1f ? 62f * a : 62f + 48f * (a - 1f); return d < 0f ? -y : y; }
    private void stage(RedrawContextHigh rc, List all, float here, boolean locking) {
        int k = all.size(); here = Math.max(0f, Math.min(k - 1f, here));
        for (int n = 0; n < views.length; n++) {
            float near = 0f; for (int i = n; i < k; i += views.length) near = Math.max(near, 1f - Math.abs(i - here));
            if (near > 0f && views[n] == null) { views[n] = image("view" + (n + 1) + ".png", HMIImage.PIXEL_FORMAT_RGB888, 1); views[n].setPosition(OwnScreen.WIDE - views[n].getUnscaledWidth(), 0f, 0f); ons[n] = group(root, 2); ons[n].setPosition(OwnScreen.WIDE - views[n].getUnscaledWidth(), 0f, 0f); lamps.add(ons[n], "view" + (n + 1), 0, 0f, 0f); }
            if (views[n] != null) { views[n].setVisible(near > .01f); views[n].setOpacity(Math.min(1f, 1.5f * near)); ons[n].setVisible(near > .01f); ons[n].setOpacity(Math.min(1f, 1.5f * near)); }
        }
        for (int n = 0; n < k; n++) {
            float d = n - here, a = Math.abs(d), y = 240f + away(d); AbstractPlaceholderMenuController.PlaceholderItemEntry s = entry(all, n); if (a < .5f) tint(rc, s); if (a >= STAGE_SEEN.length - 1 || y < 16f || y > 424f) continue;
            Row r = words(s); if (r == null) continue; float near = Math.max(0f, 1f - a), z = smallSize + (Math.min(bigSize, smallSize * OwnScreen.of(330f, 270f) / Math.max(1f, r.w1)) - smallSize) * near;
            show(s, r, z, left, y + z * .35f, between(STAGE_SEEN, a), locking, near > .5f);
        }
    }
    /** Halo: the car before the ring of light. The chosen function's name stands on the wet floor like a sign made of light: wide capitals, their shine in the
     *  function's colour and their mirror image; the ones beside it small, at places of their own */
    private OwnHalo halo; private float open = 1f, angle = 90f; private int light = -1;
    private static final float[] SIDE_SEEN = { 1f, .6f, .26f, 0f }; private IWrappedNode3DImage shine;
    void halo() { way = HALO; smallSize = 16; bigSize = 34; m.destroy(bar); bar = null; shine = image("glow.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2); halo = new OwnHalo(m, root, 1, "menu", OwnHalo.MENU, owner); }
    void open(float f) { if (halo != null && f != open) { open = f; halo.set(angle, light, f); } }
    private void halo(RedrawContextHigh rc, List all, float here, boolean locking) {
        int k = all.size(); if (k > 0) { here = Math.max(0f, Math.min(k - 1f, here)); int lo = (int) here, hi = Math.min(k - 1, lo + 1); light = OwnHalo.mix(color(rc, entry(all, lo)), color(rc, entry(all, hi)), here - lo); angle = k < 2 ? 90f : 165f - 150f * here / (k - 1); halo.set(angle, light, open); }
        shine.setVisible(false); float[] at = new float[k], w = new float[k], big = new float[k];
        for (int n = 0; n < k; n++) { // far enough apart for long names, the chosen one in the middle
            Row r = words(entry(all, n)); float near = Math.max(0f, 1f - Math.abs(n - here)), g = OwnScreen.of(170f, 140f) + OwnScreen.of(100f, 70f) * Math.max(0f, Math.min(1f, 1.5f - Math.abs(n - .5f - here))); near = near * near * (3f - 2f * near);
            big[n] = near; w[n] = r == null ? 0f : r.w1 * (1f + (Math.min(bigSize, smallSize * OwnScreen.of(420f, 380f) / Math.max(1f, r.w1)) / smallSize - 1f) * near); at[n] = n == 0 ? 0f : at[n - 1] + Math.max(g, (w[n - 1] + w[n]) / 2f + 48f);
        }
        if (k == 0) return; int low = (int) here, high = Math.min(k - 1, low + 1); float mid = at[low] + (at[high] - at[low]) * (here - low);
        for (int n = 0; n < k; n++) {
            float a = Math.abs(n - here), near = big[n], x = OwnScreen.MID + at[n] - mid - w[n] / 2f, edge = Math.min(x, OwnScreen.WIDE - x - w[n]), seen = between(SIDE_SEEN, a) * Math.max(0f, Math.min(1f, edge / 30f)); if (a >= SIDE_SEEN.length - 1) continue; AbstractPlaceholderMenuController.PlaceholderItemEntry s = entry(all, n); Row r = words(s); if (r == null) continue;
            float z = smallSize * w[n] / Math.max(1f, r.w1), y = 421f + 5f * near; show(s, r, z, x, y, seen, locking, near > .5f); if (a >= .5f) continue; float lit = 2f * near - 1f;
            OwnPage.size(shine, w[n] + 220f, 120f); shine.setPosition(x - 110f, y - 72f, 0f); shine.setOpacity(.55f * lit); shine.setModulateColor(EALManager.createColorCode(light)); shine.setVisible(true);
            if (r.huge == null) { r.huge = OwnFont.text(m, root, "own_m", r.text, r.high, 2); if (r.huge == null) throw new IllegalStateException("no text"); }
            float q = z / bigSize; r.huge.setScale(q, -q * .65f, 1f); r.huge.setPosition(x, y + 5f, 0f); r.huge.setOpacity(.2f * lit * (s.isEnabled() ? 1f : .5f)); r.huge.setColor(EALManager.createColorCode(OwnHalo.mix(light, -1, .35f))); r.huge.setVisible(true);
        }
    }
    // ---- Scan: the car is a drawing, up to the cut of light it is real. The cut goes along it with the knob, over the name of the chosen function
    private static final int CUTS = 18, LEAST = 3; /* as in web/js/menus.js; after the first ones the headlight is whole */
    private IWrappedNode3DImage[] parts = {}, cuts = {}; private IWrappedNode3DImage rule; private float[] foot;
    void scan() {
        way = SCAN; smallSize = 20; bigSize = 38; gap = 40; m.destroy(bar); bar = null; parts = new IWrappedNode3DImage[CUTS]; cuts = new IWrappedNode3DImage[CUTS]; foot = new float[CUTS]; for (int i = 0; i < CUTS; i++) foot[i] = OwnLamps.at("foot" + (i + 1))[0];
        rule = image("white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 5); rule.setModulateColor(EALManager.createColorCode(0xff8c99a6)); rule.setOpacity(.5f); size(rule, foot[CUTS - 1] - foot[LEAST - 1] + 60f, 1f); rule.setPosition(foot[LEAST - 1] - 30f, 391f, 0f); tick = image("white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 6); size(tick, 3f, 14f); shine = image("i_glow.png", HMIImage.PIXEL_FORMAT_RGBA8888, 5); OwnPage.size(shine, 90f, 46f);
    }
    private IWrappedNode3DImage tick;
    /** which cut stands for the function n of k */
    private static int cut(int n, int k) { return k < 2 ? CUTS / 2 : LEAST + Math.round((CUTS - 1f - LEAST) * n / (k - 1)); }
    private void scan(RedrawContextHigh rc, List all, float here, boolean locking) {
        int k = all.size(); if (k == 0) return; float h = Math.max(0f, Math.min(k - 1f, here)); int lo = (int) h, hi = Math.min(k - 1, lo + 1); float g = cut(lo, k) + (cut(hi, k) - cut(lo, k)) * (h - lo);
        light = OwnHalo.mix(color(rc, entry(all, lo)), color(rc, entry(all, hi)), h - lo); int q = EALManager.createColorCode(light);
        for (int i = 0; i < CUTS; i++) {
            float seen = Math.max(0f, Math.min(1f, g - i)), near = Math.max(0f, 1f - Math.abs(i + 1 - g));
            if (seen > 0f && parts[i] == null) parts[i] = put("part" + (i + 1), 1); if (parts[i] != null) { parts[i].setVisible(seen > 0f); parts[i].setOpacity(seen); }
            if (near > .01f && cuts[i] == null) cuts[i] = put("cut" + (i + 1), 4); if (cuts[i] != null) { cuts[i].setVisible(near > .01f); if (near > .01f) { cuts[i].setOpacity(near); cuts[i].setModulateColor(q); } }
        }
        float x = between(foot, g - 1f); tick.setPosition(x - 1.5f, 379f, 0f); tick.setModulateColor(q); shine.setPosition(x - 45f, 363f, 0f); shine.setModulateColor(q); shine.setOpacity(.8f);
        // the name stands below its mark, as far as it has room there
        float room = 60f; for (int n = lo; n <= hi; n++) { Row r = words(entry(all, n)); if (r != null) room = Math.max(room, 50f + r.w1 * bigSize / smallSize / 2f); } left = Math.max(room, Math.min(OwnScreen.WIDE - room, x)); mid = 430f; across(rc, all, here, locking);
    }
    private IWrappedNode3DImage put(String name, int index) { IWrappedNode3DImage n = image(name + ".png", HMIImage.PIXEL_FORMAT_RGBA8888, index); int[] p = OwnLamps.at(name); n.setPosition(p[0], p[1], 0f); return n; }
    // ---- Tunnel: every function is a frame of light round the way. The chosen one stands round the car, the next ones wait further on and come towards one with the knob
    private static final float MEET_X = OwnScreen.of(560f, 442f), MEET_Y = 182f, RAYS = OwnScreen.of(780f, 640f), FAR = 9f, APART = 5f; private static final int FRAMES = 10; /* as in web/js/menus.js */
    private final IWrappedNode3DImage[] frames = new IWrappedNode3DImage[FRAMES], distant = new IWrappedNode3DImage[FRAMES]; private IWrappedNode3DImage beam; private int[] at1, at2; private final int[][] at3 = new int[2][];
    // the way goes on for a moment after the knob: thin frames and the marks on the road rush by, always forwards, and stand still again
    private static final int STROKES = 7; private static final float ROLL = 520f; private final IWrappedNode3DImage[] own = new IWrappedNode3DImage[2], strokes = new IWrappedNode3DImage[2 * STROKES]; private float way0, goal = 7f, before = -1f; private long at; private boolean rolling, gone;
    private void roll() {
        long t = System.currentTimeMillis(); float dt = at == 0L ? 0f : Math.min(80f, t - at); at = t; way0 += (goal - way0) * (1f - (float) Math.exp(-dt / ROLL)); if (goal - way0 < .012f) way0 = goal; float f = way0 - (float) Math.floor(way0);
        for (int i = 0; i < FRAMES; i++) frame(frames, distant, i, i - f, i == 0 ? .34f * Math.max(0f, 1f - 1.5f * f) * (f > 0f ? 1f : 0f) : .34f * (float) Math.sqrt(FAR / (FAR + APART * (i - f))) * Math.min(1f, FRAMES - 1f - i + f), 0xffb8ccdc);
        for (int i = 0; i < STROKES; i++) { // each reaches from one metre before its middle to one behind it
            float d = FAR + APART * (i + .5f - f), z = (1f / (d - 1f) - 1f / (d + 1f)) / (1f / (FAR - 1f) - 1f / (FAR + 1f)), k = RAYS * (1f / (d + 1f) - z / (FAR + 1f)), seen = .5f * (float) Math.sqrt(FAR / d) * Math.min(1f, (STROKES - .5f - i + f) / 2f);
            for (int e = 0; e < 2; e++) { int j = 2 * i + e; if (strokes[j] == null) strokes[j] = image("mark" + (e + 1) + ".png", HMIImage.PIXEL_FORMAT_RGBA8888, 2);
                strokes[j].setScale(z, z, 1f); strokes[j].setPosition(MEET_X + at3[e][0] * z + (e == 0 ? -.95f : 3.35f) * k, MEET_Y + at3[e][1] * z + 1.74f * k, 0f); strokes[j].setOpacity(seen); }
        }
        beam.setOpacity(.72f + .28f * (float) Math.cos(2d * Math.PI * f)); // the frames' light runs over the paint
        if (way0 >= goal || rolling || gone) return; de.audi.atip.hmi.event.EventDispatcher d = AbstractWidget.framework.getHMIService().getEventDispatcher(); if (d == null) { way0 = goal; return; }
        rolling = true; d.postEvent(new de.audi.atip.hmi.event.RunnableEvent(new Runnable() { public void run() { rolling = false; if (!gone) try { if (root.isVisible()) { roll(); page.triggerRepaint(); } else { way0 = goal; at = 0L; } } catch (Throwable t) { OwnTheme.say("the way stands still: " + t); gone = true; } } }), 33L);
    }
    /** a frame of light, d frames behind the chosen one's place */
    private void frame(IWrappedNode3DImage[] near, IWrappedNode3DImage[] far, int i, float d, float seen, int c) {
        float s = FAR / (FAR + APART * d); boolean big = s > .45f || far == null; if (big && near[i] == null) near[i] = image("frame.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2); if (!big && far[i] == null) far[i] = image("small.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2);
        IWrappedNode3DImage on = big ? near[i] : far[i], off = far == null ? null : big ? far[i] : near[i]; if (off != null) off.setVisible(false); on.setVisible(seen > .01f); if (seen <= .01f) return;
        int[] p = big ? at1 : at2; float z = big ? s : s / .32f; on.setScale(z, z, 1f); on.setPosition(MEET_X + p[0] * z, MEET_Y + p[1] * z, 0f); on.setOpacity(seen); on.setModulateColor(EALManager.createColorCode(c));
    }
    private final List more = new ArrayList();
    void tunnel() { way = TUNNEL; smallSize = 25; bigSize = 54; m.destroy(bar); bar = null; at1 = OwnLamps.at("frame"); at2 = OwnLamps.at("small"); at3[0] = OwnLamps.at("mark1"); at3[1] = OwnLamps.at("mark2"); shine = image("i_glow.png", HMIImage.PIXEL_FORMAT_RGBA8888, 1); size(shine, 380f, 230f); shine.setPosition(MEET_X - 190f, MEET_Y - 115f, 0f); shine.setOpacity(.6f); more.add(put("car", 3)); beam = put("beam", 4); }
    private static final float[] TUNNEL_Y = { 0f, 54f, 90f, 118f, 140f }, TUNNEL_Z = { 0f, 25f, 19f, 15f, 12f }, TUNNEL_SEEN = { 1f, .66f, .42f, .24f, 0f };
    private void tunnel(RedrawContextHigh rc, List all, float here, boolean locking) {
        int k = all.size(); if (k == 0) return; float h = Math.max(0f, Math.min(k - 1f, here)); int lo = (int) h, hi = Math.min(k - 1, lo + 1); light = OwnHalo.mix(color(rc, entry(all, lo)), color(rc, entry(all, hi)), h - lo); int q = EALManager.createColorCode(light); shine.setModulateColor(q); beam.setModulateColor(q);
        // the chosen function's frame, and the one that comes for it or goes
        float f = h - lo; frame(own, null, 0, -f, Math.max(0f, 1f - 1.25f * f), color(rc, entry(all, lo))); if (f > 0f) frame(own, null, 1, 1f - f, f, color(rc, entry(all, hi))); else if (own[1] != null) own[1].setVisible(false);
        if (before >= 0f && Math.abs(h - before) > .001f) goal = Math.min(way0 + 12f, goal + 4f * Math.abs(h - before)); else goal = (float) Math.ceil(goal - .001f); before = h; if (!rolling) roll();
        for (int n = 0; n < k; n++) { // the next ones below, as in all lists
            float d = n - here, a = Math.abs(d); if (d <= -2f || d >= TUNNEL_Y.length - 1) continue; AbstractPlaceholderMenuController.PlaceholderItemEntry s = entry(all, n); Row r = words(s); if (r == null) continue; float most = Math.min(bigSize, smallSize * OwnScreen.of(262f, 212f) / Math.max(1f, r.w1)), y, z, seen;
            if (d >= 0f) { y = between(TUNNEL_Y, d); z = d < 1f ? most + (TUNNEL_Z[1] - most) * d : between(TUNNEL_Z, d); seen = between(TUNNEL_SEEN, d); } else { y = -58f * Math.min(1f, a) - 36f * Math.max(0f, a - 1f); z = most + (24f - most) * Math.min(1f, a); seen = a < 1f ? 1f - .65f * a : .35f * (2f - a); }
            show(s, r, z, OwnScreen.of(60f, 40f), 262f + y, seen, locking, a < .5f);
        }
    }
    // ---- Above: the car's own headlights shine on the list, which lies on the road before it
    void above(IWrappedNode3DImage grain) { way = ABOVE; layer = 8; left = OwnScreen.of(640, 500); smallSize = 26; bigSize = 58; size(grain, OwnScreen.WIDE, 480f); m.destroy(bar); bar = image("white.png", HMIImage.PIXEL_FORMAT_RGBA8888, 7); size(bar, 4f, 48f); bar.setPosition(left - 26f, 206f, 0f); shine = image("i_glow.png", HMIImage.PIXEL_FORMAT_RGBA8888, 2); size(shine, OwnScreen.of(620f, 480f), 300f); shine.setPosition(OwnScreen.of(520f, 405f), 80f, 0f); shine.setOpacity(.3f); more.add(put("car", 4)); beam = put("beam", 5); }
    private void above(RedrawContextHigh rc, List all, float here, boolean locking) {
        int k = all.size(); if (k == 0) return; float h = Math.max(0f, Math.min(k - 1f, here)); int lo = (int) h, hi = Math.min(k - 1, lo + 1); int q = EALManager.createColorCode(OwnHalo.mix(color(rc, entry(all, lo)), color(rc, entry(all, hi)), h - lo)); shine.setModulateColor(q); beam.setModulateColor(q);
        for (int n = 0; n < k; n++) {
            float d = n - here, a = Math.abs(d), y = 230f + away(d); AbstractPlaceholderMenuController.PlaceholderItemEntry s = entry(all, n); if (a < .5f) tint(rc, s); if (a >= SEEN.length - 1 || y < 30f || y > 424f) continue; Row r = words(s); if (r == null) continue;
            float near = Math.max(0f, 1f - a), z = smallSize + (Math.min(bigSize, smallSize * OwnScreen.of(330f, 275f) / Math.max(1f, r.w1)) - smallSize) * near; show(s, r, z, left, y + z * .35f, between(SEEN, a), locking, near > .5f);
        }
    }
    static String capitals(String s) { for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '\u00df' || s.charAt(i) > 0x24f) return s; return s.toUpperCase(); }
    /** wide capitals; a script whose letters belong together stays as it is */
    static String wide(String s) {
        StringBuffer o = new StringBuffer(); for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c > 0x24f) return s; if (i > 0) o.append(' '); o.append(c == '\u00df' ? "S S" : String.valueOf(Character.toUpperCase(c))); } return o.toString();
    }
    private void gone(Row r) { m.destroy(r.pic); m.destroy(r.on); m.destroy(r.strip); r.pic = null; r.on = null; r.strip = null; }
    void bar(String name) { bar = image(name, HMIImage.PIXEL_FORMAT_RGBA8888, 1); bar.setPosition(0f, 240f - bar.getUnscaledHeight() / 2f, 0f); }
    void drop() {
        if (turn != null) { gone = true; OwnLights.deaf(driver); m.destroy(wheel); m.destroy(blur); m.destroy(turn); }
        for (Iterator i = rows.values().iterator(); i.hasNext();) { Row r = (Row) i.next(); gone(r); m.destroy(r.small); m.destroy(r.big); m.destroy(r.huge); }
        for (int i = 0; i < dots.length; i++) m.destroy(dots[i]);
        for (int i = 0; i < views.length; i++) { m.destroy(views[i]); m.destroy(ons[i]); }
        for (int i = 0; i < parts.length; i++) { m.destroy(parts[i]); m.destroy(cuts[i]); } gone = true; for (int i = 0; i < FRAMES; i++) { m.destroy(frames[i]); m.destroy(distant[i]); } for (int i = 0; i < strokes.length; i++) m.destroy(strokes[i]); m.destroy(own[0]); m.destroy(own[1]); m.destroy(rule); m.destroy(tick); m.destroy(beam); for (int i = 0; i < more.size(); i++) m.destroy((IWrappedNode3DImage) more.get(i));
        if (halo != null) halo.drop(); m.destroy(shine); rows.clear(); m.destroy(bar); m.destroy(root);
    }
    /** the MMI only hands out the entries its ring has room for: from one of them the view's start is known, the others follow */
    void draw(IWrappedFont font, List slots, AbstractPlaceholderMenuController.Cursor cursor, float bounce, RedrawContextHigh rc, boolean locking) {
        like = font;
        for (Iterator i = rows.values().iterator(); i.hasNext();) { Row r = (Row) i.next(); r.small.setVisible(false); r.big.setVisible(false); if (r.huge != null) r.huge.setVisible(false); if (r.strip != null) r.strip.setVisible(false); }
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
            if (way != 0) { if (way == ARC) onArc(rc, all, here, locking); else if (way == LETTERS) letters(rc, all, here, locking); else if (way == STRIPS) strips(rc, all, here, locking); else if (way == HALO) halo(rc, all, here, locking); else if (way == SCAN) scan(rc, all, here, locking); else if (way == TUNNEL) tunnel(rc, all, here, locking); else if (way == ABOVE) above(rc, all, here, locking); else stage(rc, all, here, locking); return; }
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
            if (c + w[n] / 2f < 0f || c - w[n] / 2f > OwnScreen.WIDE) continue;
            float edge = Math.min(c - w[n] / 2f, OwnScreen.WIDE - c - w[n] / 2f); if (edge < 40f) seen *= Math.max(0f, (edge + w[n] * .8f) / (40f + w[n] * .8f));   // a long word may stand half outside
            show(s, r, near, c - w[n] / 2f, this.mid, seen, locking);
        }
        if (bar != null) { float b = line + 24f; bar.setScale(b / bar.getUnscaledWidth(), 3f / bar.getUnscaledHeight(), 1f); bar.setPosition(left - b / 2f, this.mid + 15f, 0f); }
    }
    private void tint(RedrawContextHigh rc, AbstractPlaceholderMenuController.PlaceholderItemEntry s) {
        if (bar == null) return;
        int c = color(rc, s); if (c != color) { color = c; bar.setModulateColor(EALManager.createColorCode(c)); }
    }
    static int color(RedrawContextHigh rc, AbstractPlaceholderMenuController.PlaceholderItemEntry s) {
        int[] own = s.getItem().getColorIndices(), all = rc.getActiveColorPlate();
        return own != null && own.length > 0 && all != null && all.length > own[0] ? all[own[0]] : rc.getColor(0);
    }
    private void fonts(Row r) { r.low = OwnFont.of(smallSize, r.text, like); r.high = OwnFont.of(bigSize, r.text, like); }
    private Row words(AbstractPlaceholderMenuController.PlaceholderItemEntry s) {
        String text = s.getLabelText(); if (text == null) return null; if (way == HALO) text = wide(text); else if (way == LETTERS) text = capitals(text);
        Row r = (Row) rows.get(s);
        if (r == null) {
            r = new Row(); r.text = text; fonts(r); r.small = OwnFont.text(m, root, "own_s", text, r.low, layer); r.big = OwnFont.text(m, root, "own_b", text, r.high, layer);
            if (r.small == null || r.big == null) throw new IllegalStateException("no text");
            r.small.setVisible(false); r.big.setVisible(false); rows.put(s, r); r.w1 = OwnFont.width(m, text, r.low);
        } else if (!text.equals(r.text)) { r.text = text; fonts(r); OwnFont.set(r.small, text, r.low); OwnFont.set(r.big, text, r.high); m.destroy(r.huge); r.huge = null; r.w1 = OwnFont.width(m, text, r.low); }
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
        float z = smallSize + (Math.min(bigSize, smallSize * room / Math.max(1f, r.w1)) - smallSize) * near; show(s, r, z, left, mid + side - (bigSize - z) * .35f * near, seen, locking, near > .5f);
    }
}
