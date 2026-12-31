package io.github.wrngwrld.mmiobd;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/** The settings that ../Shared/native.js describes, as rows of rounded cards. What the page changes afterwards goes through refresh(), so that nothing jumps under a finger */
final class Controls {
    interface Set { void to(String id, Object value); }
    static final int CARD = 0xFF1C1C1E, FIELD = 0xFF3A3A3D, SOFT = 0xFFA0A0A5, RULE = 0xFF333336;
    private final Activity app; private final Set set; private final Map<String, Consumer<JSONObject>> live = new HashMap<>(); private static final Map<String, Bitmap> RIMS = new HashMap<>();
    Controls(Activity a, Set s) { app = a; set = s; }
    private int dp(float x) { return Ui.dp(app, x); }
    static List<JSONObject> list(JSONObject o, String name) { JSONArray a = o == null ? null : o.optJSONArray(name); List<JSONObject> l = new ArrayList<>(); for (int i = 0; a != null && i < a.length(); i++) l.add(a.optJSONObject(i)); return l; }

    // ---- cards and rows, for Tools and the other screens too
    static LinearLayout card(Activity a) { LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); GradientDrawable g = new GradientDrawable(); g.setColor(CARD); g.setCornerRadius(Ui.dp(a, 20)); l.setBackground(g); l.setClipToOutline(true); return l; }
    static void add(LinearLayout card, View row) { Activity a = (Activity) card.getContext(); if (card.getChildCount() > 0) { View r = new View(a); r.setBackgroundColor(RULE); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 0.6f))); p.leftMargin = p.rightMargin = Ui.dp(a, 18); card.addView(r, p); } card.addView(row, Ui.wide(0)); }
    static LinearLayout row(Activity a) { LinearLayout l = new LinearLayout(a); l.setGravity(Gravity.CENTER_VERTICAL); l.setMinimumHeight(Ui.dp(a, 56)); l.setPadding(Ui.dp(a, 18), Ui.dp(a, 6), Ui.dp(a, 18), Ui.dp(a, 6)); return l; }
    static LinearLayout.LayoutParams rest() { return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1); }
    static TextView head(Activity a, String s) { TextView t = Ui.title(a, s, 15); t.setTextColor(SOFT); t.setPadding(Ui.dp(a, 18), Ui.dp(a, 22), Ui.dp(a, 18), Ui.dp(a, 8)); return t; }
    static TextView foot(Activity a, String s) { TextView t = Ui.text(a, s, 13.5f, 0xFF8E8E93); t.setPadding(Ui.dp(a, 18), Ui.dp(a, 8), Ui.dp(a, 18), 0); return t; }
    static Drawable press(Drawable under) { return new RippleDrawable(ColorStateList.valueOf(0x28FFFFFF), under, under == null ? new android.graphics.drawable.ColorDrawable(Color.WHITE) : null); }
    static ImageView sign(Activity a, int what, int colour, float size) { ImageView i = new ImageView(a); i.setImageResource(what); i.setImageTintList(ColorStateList.valueOf(colour)); i.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, size), Ui.dp(a, size))); return i; }
    /** a line to tap: a sign, words, and what stands at its end */
    static LinearLayout tap(Activity a, int sign, String name, String end, boolean on, Runnable go) {
        LinearLayout l = row(a); if (sign != 0) { ImageView i = sign(a, sign, Color.WHITE, 22); ((LinearLayout.LayoutParams) i.getLayoutParams()).rightMargin = Ui.dp(a, 16); l.addView(i); } l.addView(Ui.text(a, name, 16.5f, Color.WHITE), rest()); if (end != null) { l.addView(Ui.text(a, end, 15, SOFT)); l.addView(sign(a, R.drawable.next, 0xFF6E6E73, 22)); }
        l.setBackground(press(null)); l.setEnabled(on); l.setAlpha(on ? 1 : 0.4f); if (on) l.setOnClickListener(v -> go.run()); return l;
    }
    static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
/** a full pill with a round knob: Material's own track of this age is a thin line */
    static Switch toggle(Activity a) {
        Switch w = new Switch(a); int h = Ui.dp(a, 30), wide = Ui.dp(a, 52), in = Ui.dp(a, 3); android.graphics.drawable.StateListDrawable t = new android.graphics.drawable.StateListDrawable(); for (int i = 0; i < 2; i++) { GradientDrawable g = new GradientDrawable(); g.setColor(i == 0 ? Dial.ACCENT : 0xFF48484B); g.setCornerRadius(h); g.setSize(wide, h); t.addState(i == 0 ? new int[] { android.R.attr.state_checked } : new int[0], g); }
        GradientDrawable k = new GradientDrawable(); k.setShape(GradientDrawable.OVAL); k.setColor(Color.WHITE); k.setSize(h - 2 * in, h - 2 * in); w.setTrackTintList(null); w.setThumbTintList(null); w.setTrackDrawable(t); w.setThumbDrawable(new android.graphics.drawable.InsetDrawable(k, in)); w.setSwitchMinWidth(wide); w.setSplitTrack(false); w.setBackground(null); return w;
    }

    // ---- the settings
    /** changes only when rows come or go: then the group is built anew */
    static String shape(JSONObject group) {
        StringBuilder s = new StringBuilder(group.optString("id")); for (JSONObject p : list(group, "sections")) { s.append('|').append(p.optString("id")); for (JSONObject o : list(p, "settings")) { s.append(';').append(o.optString("id")).append(o.has("own")); for (JSONObject c : list(o, "choices")) s.append(',').append(c.optString("v")).append(c.optString("picture")); } } return s.toString();
    }
    LinearLayout build(JSONObject group) {
        live.clear(); LinearLayout all = new LinearLayout(app); all.setOrientation(LinearLayout.VERTICAL);
        for (JSONObject p : list(group, "sections")) {
            List<JSONObject> settings = list(p, "settings"); String title = p.optString("title"), first = settings.get(0).optString("kind"); TextView chosen = null;
            if (!title.isEmpty()) { LinearLayout h = new LinearLayout(app); h.addView(head(app, title), rest()); if (first.equals("dots") || first.equals("rims")) { chosen = head(app, ""); h.addView(chosen); } all.addView(h); }
            LinearLayout card = card(app); for (JSONObject o : settings) { View v = one(o); if (v != null) add(card, v); } LinearLayout.LayoutParams w = Ui.wide(title.isEmpty() ? dp(18) : 0); all.addView(card, w);
            TextView below = foot(app, ""); all.addView(below); TextView at = chosen; live.put("/" + p.optString("id"), n -> { String b = n.optString("below"); set(below, b); below.setVisibility(b.isEmpty() ? View.GONE : View.VISIBLE); if (at != null) { JSONObject s = list(n, "settings").get(0), c = on(s), own = s.optJSONObject("own"); set(at, c != null ? c.optString("label") : own != null && own.optBoolean("on") ? own.optString("colour").toUpperCase(java.util.Locale.ROOT) : ""); } });
        }
        refresh(group); return all;
    }
    void refresh(JSONObject group) { for (JSONObject p : list(group, "sections")) { Consumer<JSONObject> c = live.get("/" + p.optString("id")); if (c != null) c.accept(p); for (JSONObject o : list(p, "settings")) { Consumer<JSONObject> k = live.get(o.optString("id")); if (k != null) k.accept(o); } } }
    private static JSONObject on(JSONObject s) { for (JSONObject c : list(s, "choices")) if (c.optBoolean("on")) return c; return null; }
    private View one(JSONObject o) { switch (o.optString("kind")) { case "toggle": return toggle(o); case "slider": return slider(o); case "pick": return pick(o); case "dots": return dots(o); case "rims": return rims(o); default: return null; } }

    private View toggle(JSONObject o) {
        String id = o.optString("id"); LinearLayout l = row(app); Switch w = toggle(app); w.setText(o.optString("name")); w.setTextSize(16.5f); w.setTextColor(Color.WHITE); w.setMinHeight(dp(48)); boolean[] quiet = { false }; l.addView(w, rest());
        w.setOnCheckedChangeListener((v, on) -> { if (!quiet[0]) set.to(id, on); }); live.put(id, n -> { quiet[0] = true; w.setChecked(n.optBoolean("on")); quiet[0] = false; w.setEnabled(!n.optBoolean("off")); w.setAlpha(n.optBoolean("off") ? 0.4f : 1); }); return l;
    }
    private View slider(JSONObject o) {
        String id = o.optString("id"); LinearLayout l = new LinearLayout(app); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(18), dp(12), dp(18), dp(10)); LinearLayout h = new LinearLayout(app); h.addView(Ui.text(app, o.optString("name"), 16.5f, Color.WHITE), rest()); TextView value = Ui.text(app, "", 16, SOFT); h.addView(value); l.addView(h);
        SeekBar b = new SeekBar(app); b.setContentDescription(o.optString("name")); b.setPadding(dp(11), 0, dp(11), 0); b.setThumbOffset(dp(11)); GradientDrawable thumb = new GradientDrawable(); thumb.setShape(GradientDrawable.OVAL); thumb.setColor(Color.WHITE); thumb.setSize(dp(22), dp(22)); b.setThumb(thumb); b.setSplitTrack(false); b.setProgressTintList(ColorStateList.valueOf(Dial.ACCENT)); b.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF8A8A8E)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)); l.addView(b, p);
        double[] of = { 0, 1 }; long[] mine = { 0 }; boolean[] held = { false };
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int n, boolean me) { if (me) { mine[0] = System.currentTimeMillis(); set.to(id, String.valueOf(Math.round((of[0] + n * of[1]) * 10000) / 10000.0).replaceAll("\\.0$", "")); } }
            @Override public void onStartTrackingTouch(SeekBar s) { held[0] = true; } @Override public void onStopTrackingTouch(SeekBar s) { held[0] = false; mine[0] = System.currentTimeMillis(); }
        });
        live.put(id, n -> { set(value, n.optString("text")); of[0] = n.optDouble("low", 0); of[1] = Math.max(1e-4, n.optDouble("step", 1)); b.setMax((int) Math.round((n.optDouble("high", 1) - of[0]) / of[1])); if (!held[0] && System.currentTimeMillis() - mine[0] > 200) b.setProgress((int) Math.round((n.optDouble("value", 0) - of[0]) / of[1])); }); return l;
    }
    private View pick(JSONObject o) {
        String id = o.optString("id"); LinearLayout all = new LinearLayout(app); all.setOrientation(LinearLayout.VERTICAL); LinearLayout l = row(app); l.addView(Ui.text(app, o.optString("name"), 16.5f, Color.WHITE), rest()); TextView value = Ui.text(app, "", 16, SOFT); value.setSingleLine(); value.setEllipsize(TextUtils.TruncateAt.END); value.setMaxWidth(dp(190)); l.addView(value); l.addView(sign(app, R.drawable.down, SOFT, 22)); l.setBackground(press(null)); all.addView(l); JSONObject[] now = { o };
        l.setOnClickListener(v -> { PopupMenu m = new PopupMenu(app, value, Gravity.END); List<JSONObject> c = list(now[0], "choices"); for (int i = 0; i < c.size(); i++) m.getMenu().add(1, i, i, c.get(i).optString("label")).setChecked(c.get(i).optBoolean("on")).setEnabled(!c.get(i).optBoolean("off")); m.getMenu().setGroupCheckable(1, true, true); m.setOnMenuItemClickListener(i -> { set.to(id, c.get(i.getItemId()).optString("v")); return true; }); m.show(); });
        JSONObject own = o.optJSONObject("own"); View[] drop = { null };
        if (own != null) { LinearLayout r = row(app); r.addView(Ui.text(app, Text.of("Eigene Farbe", "Own colour"), 16.5f, Color.WHITE), rest()); drop[0] = own(own, r); r.addView(drop[0], new LinearLayout.LayoutParams(dp(44), dp(44))); add(all, r); }
        live.put(id, n -> { now[0] = n; JSONObject c = on(n), w = n.optJSONObject("own"); set(value, c == null ? "" : c.optString("label")); l.setContentDescription(n.optString("name") + ", " + value.getText()); if (drop[0] != null && w != null) ((Dot) drop[0]).show(w.optString("colour"), false); }); return all;
    }
    private View own(JSONObject own, View row) {
        Dot d = new Dot(app, true); String id = own.optString("id"); d.show(own.optString("colour"), own.optBoolean("on")); d.setContentDescription(Text.of("Eigene Farbe", "Own colour")); d.setOnClickListener(v -> Colour.ask(app, d.colour, c -> { d.show(c, d.on); set.to(id, c); })); if (row != null) { row.setBackground(press(null)); row.setOnClickListener(v -> d.performClick()); } return d;
    }
    private View dots(JSONObject o) {
        String id = o.optString("id"); List<JSONObject> c = list(o, "choices"); JSONObject own = o.optJSONObject("own"); int n = c.size() + (own != null ? 1 : 0), across = n > 7 ? 6 : 7; LinearLayout all = new LinearLayout(app); all.setOrientation(LinearLayout.VERTICAL); all.setPadding(dp(12), dp(12), dp(12), dp(12)); LinearLayout line = null; List<Dot> dots = new ArrayList<>(); Dot last = null;
        for (int i = 0; i < (n + across - 1) / across * across; i++) {
            if (i % across == 0) { line = new LinearLayout(app); all.addView(line, Ui.wide(i == 0 ? 0 : dp(4))); } View v;
            if (i < c.size()) { Dot d = new Dot(app, false); String k = c.get(i).optString("v"); d.setContentDescription(c.get(i).optString("label")); d.setOnClickListener(x -> set.to(id, k)); dots.add(d); v = d; } else if (i == c.size() && own != null) v = last = (Dot) own(own, null); else v = new View(app);
            line.addView(v, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        Dot end = last; live.put(id, x -> { List<JSONObject> k = list(x, "choices"); for (int i = 0; i < dots.size() && i < k.size(); i++) dots.get(i).show(k.get(i).optString("colour"), k.get(i).optBoolean("on")); JSONObject w = x.optJSONObject("own"); if (end != null && w != null) end.show(w.optString("colour"), w.optBoolean("on")); }); return all;
    }
    private View rims(JSONObject o) {
        String id = o.optString("id"); HorizontalScrollView s = new HorizontalScrollView(app); s.setHorizontalScrollBarEnabled(false); s.setClipToPadding(false); s.setPadding(dp(10), dp(14), dp(10), dp(12)); LinearLayout line = new LinearLayout(app); s.addView(line); List<Rim> rims = new ArrayList<>();
        for (JSONObject c : list(o, "choices")) { Rim r = new Rim(app, picture(c.optString("picture")), c.optString("label")); String v = c.optString("v"); r.setOnClickListener(x -> set.to(id, v)); rims.add(r); line.addView(r, new LinearLayout.LayoutParams(dp(112), ViewGroup.LayoutParams.WRAP_CONTENT)); }
        boolean[] first = { true };
        live.put(id, n -> { List<JSONObject> k = list(n, "choices"); for (int i = 0; i < rims.size() && i < k.size(); i++) { Rim r = rims.get(i); r.show(k.get(i).optBoolean("on"), k.get(i).optBoolean("off")); if (first[0] && k.get(i).optBoolean("on")) { first[0] = false; s.post(() -> s.scrollTo(r.getLeft() + r.getWidth() / 2 - (s.getWidth() - s.getPaddingLeft()) / 2, 0)); } } }); return s;
    }
    private Bitmap picture(String name) { Bitmap b = RIMS.get(name); if (b == null) try (InputStream in = app.getAssets().open("shared/rims/" + name + ".jpg")) { b = BitmapFactory.decodeStream(in); RIMS.put(name, b); } catch (IOException e) { return null; } return b; }

    /** a colour to choose; round: one's own, with all the colours around it */
    private static final class Dot extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final boolean round; private final Drawable none; String colour = ""; boolean on;
        Dot(Activity a, boolean round) { super(a); this.round = round; none = a.getDrawable(R.drawable.none).mutate(); setFocusable(true); }
        void show(String c, boolean is) { if (c.equals(colour) && is == on) return; colour = c; on = is; setSelected(is); invalidate(); }
        @Override protected void onDraw(Canvas g) {
            float d = getResources().getDisplayMetrics().density, x = getWidth() / 2f, y = getHeight() / 2f, r = 20 * d;
            if (colour.isEmpty()) { int k = Math.round(17 * d); none.setTint(on ? Dial.ACCENT : 0xFF8A8A8E); none.setBounds((int) x - k, (int) y - k, (int) x + k, (int) y + k); none.draw(g); return; }
            if (round) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setShader(new android.graphics.SweepGradient(x, y, new int[] { 0xFFFF3B30, 0xFFFFCC00, 0xFF34C759, 0xFF32ADE6, 0xFF5856D6, 0xFFFF2D55, 0xFFFF3B30 }, null)); g.drawCircle(x, y, 15.5f * d, p); p.setShader(null); }
            p.setStyle(Paint.Style.FILL); p.setColor(Color.parseColor(colour)); float in = round ? 11 * d : on ? 15 * d : 19 * d; g.drawCircle(x, y, in, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x38FFFFFF); g.drawCircle(x, y, in - d / 2, p);
            if (on) { p.setStrokeWidth(2.5f * d); p.setColor(Dial.ACCENT); g.drawCircle(x, y, r, p); }
        }
    }
    private static final class Rim extends LinearLayout {
        private final ImageView image; private final TextView name; private final GradientDrawable ring = new GradientDrawable(); private final int w;
        Rim(Activity a, Bitmap b, String label) {
            super(a); setOrientation(VERTICAL); setGravity(Gravity.CENTER_HORIZONTAL); setFocusable(true); w = Ui.dp(a, 3); image = new ImageView(a); ring.setShape(GradientDrawable.OVAL); image.setForeground(ring); int in = Ui.dp(a, 5);
            if (b != null) { android.graphics.drawable.Drawable d = round(a, b); image.setImageDrawable(d); } image.setPadding(in, in, in, in); addView(image, new LayoutParams(Ui.dp(a, 100), Ui.dp(a, 100)));
            name = Ui.text(a, label, 12.5f, SOFT); name.setGravity(Gravity.CENTER); name.setSingleLine(); name.setEllipsize(TextUtils.TruncateAt.END); name.setPadding(in, Ui.dp(a, 6), in, 0); addView(name, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)); setContentDescription(label);
        }
        private static Drawable round(Activity a, Bitmap b) {
            return new Drawable() {
                private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final android.graphics.BitmapShader s = new android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
                @Override public void draw(Canvas g) { android.graphics.Rect r = getBounds(); android.graphics.Matrix m = new android.graphics.Matrix(); m.setScale(r.width() / (float) b.getWidth(), r.height() / (float) b.getHeight()); m.postTranslate(r.left, r.top); s.setLocalMatrix(m); p.setShader(s); g.drawCircle(r.exactCenterX(), r.exactCenterY(), r.width() / 2f, p); }
                @Override public void setAlpha(int x) { p.setAlpha(x); } @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); } @SuppressWarnings("deprecation") @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; } @Override public int getIntrinsicWidth() { return b.getWidth(); } @Override public int getIntrinsicHeight() { return b.getHeight(); }
            };
        }
        void show(boolean on, boolean off) { ring.setStroke(w, on ? Dial.ACCENT : 0); image.invalidate(); name.setTextColor(on ? Color.WHITE : SOFT); setSelected(on); setEnabled(!off); setAlpha(off ? 0.35f : 1); }
    }
}
