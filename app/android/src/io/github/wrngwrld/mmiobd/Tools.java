package io.github.wrngwrld.mmiobd;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/** Pictures of the MMI's screen, what is installed, files from home, logs, restart. The Tools page (web/tools.html) does it, ../Shared/tools.js speaks for it */
final class Tools {
    interface Host { void zip(String what); void browse(Uri u); void closed(); }
    private static final int SHOWN = 12; private final Activity app; private final Car car; private final Host host; private final boolean waits; private final Dialog all; private final LinearLayout in; private final ScrollView scroll; private final FrameLayout root; private Page page; private JSONObject now; private final Handler main = new Handler(Looper.getMainLooper());
    // one after the other: the script on the MMI answers one question at a time
    private final ExecutorService hand = Executors.newSingleThreadExecutor(); private final Map<String, Bitmap> pictures = new HashMap<>(); private final Map<String, List<ImageView>> waiting = new HashMap<>(); private boolean withShots, parts, every; private Dialog viewer, paper; private TextView paperText; private String reading = "", seen = "";

    Tools(Activity a, Car car, boolean waits, Host host) {
        app = a; this.car = car; this.host = host; this.waits = waits; all = full(); root = new FrameLayout(a); LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); l.addView(bar("Tools", all)); scroll = new ScrollView(a); scroll.setVerticalScrollBarEnabled(false); in = new LinearLayout(a); in.setOrientation(LinearLayout.VERTICAL); in.setPadding(dp(16), 0, dp(16), dp(32)); FrameLayout mid = new FrameLayout(a); mid.addView(in, new FrameLayout.LayoutParams(Math.min(a.getResources().getDisplayMetrics().widthPixels, dp(600)), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL)); scroll.addView(mid); l.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1)); root.addView(l); fill(); all.setContentView(inset(root)); all.setOnDismissListener(d -> { hand.shutdownNow(); if (viewer != null) viewer.dismiss(); if (paper != null) paper.dismiss(); if (page != null) page.end(); page = null; host.closed(); }); all.show();
    }
    void page(Page p) { page = p; root.addView(p, 0, new FrameLayout.LayoutParams(dp(2), dp(2))); p.setAlpha(0.01f); }
    Page page() { return page; } void end() { all.dismiss(); }
    private int dp(float x) { return Ui.dp(app, x); } private static String l(String de, String en) { return Text.of(de, en); }
    private Dialog full() { Dialog d = new Dialog(app, R.style.App); if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK)); return d; }
    private View inset(View v) { v.setFitsSystemWindows(true); return v; }
    private LinearLayout bar(String title, Dialog d) { LinearLayout b = new LinearLayout(app); b.setGravity(Gravity.CENTER_VERTICAL); b.setPadding(dp(8), dp(4), dp(12), dp(4)); ImageView i = Controls.sign(app, R.drawable.back, Color.WHITE, 44); i.setScaleType(ImageView.ScaleType.CENTER); i.setContentDescription(l("Zurück", "Back")); i.setBackground(Controls.press(null)); i.setOnClickListener(v -> d.dismiss()); b.addView(i); TextView t = Ui.title(app, title, 19); t.setPadding(dp(6), 0, 0, 0); b.addView(t, Controls.rest()); return b; }
    private ImageView end(LinearLayout bar, int sign, String name, Runnable go) { ImageView i = Controls.sign(app, sign, Color.WHITE, 44); i.setScaleType(ImageView.ScaleType.CENTER); i.setContentDescription(name); i.setBackground(Controls.press(null)); i.setOnClickListener(v -> go.run()); bar.addView(i); return i; }

    void heard(JSONObject o) { now = o; JSONObject r = o.optJSONObject("reading"); if (paperText != null && r != null && r.optString("name").equals(reading)) Controls.set(paperText, r.optString("text")); String s = o.toString().replaceAll("\"reading\":\\{.*?\\}", ""); if (s.equals(seen)) return; seen = s; int y = scroll.getScrollY(); fill(); scroll.post(() -> scroll.scrollTo(0, y)); }
    private void fill() {
        in.removeAllViews();
        if (now == null || !now.optBoolean("ready")) { boolean away = now != null && now.optBoolean("away"); if (!away) in.addView(new ProgressBar(app), Ui.wide(dp(120))); TextView t = Ui.text(app, away ? l("Das MMI antwortet nicht. Ist das Handy im WLAN des Autos, und läuft das Skript noch?", "The MMI does not answer. Is the phone in the car's Wi-Fi, and is the script still running?") : waits ? l("Das MMI schickt noch die Dateien deines Autos. Danach geht es hier weiter.", "The MMI is still sending your car's files. This goes on afterwards.") : "", 16, Dial.FAINT); t.setGravity(Gravity.CENTER); in.addView(t, Ui.wide(dp(24))); return; }
        boolean odd = now.optBoolean("odd"), ours = now.optBoolean("ours"), taking = now.optBoolean("taking"), able = now.optBoolean("able") && !now.optBoolean("asking"); JSONArray shots = now.optJSONArray("shots"); int n = shots == null ? 0 : shots.length();

        LinearLayout c = part(l("Auf dem MMI", "On the MMI")); View s = Ui.said(app, odd ? R.drawable.warn : ours ? R.drawable.brush : R.drawable.ok, odd ? MainActivity.ORANGE : ours ? 0xFFFF3B4E : MainActivity.GREEN, now.optString("state"), 16.5f); s.setPadding(dp(18), dp(16), dp(18), dp(16)); Controls.add(c, s); List<JSONObject> p = Controls.list(now, "parts");
        if (!p.isEmpty()) { LinearLayout r = Controls.tap(app, 0, l("Einzelne Anzeigen", "Each screen"), "", true, () -> { parts = !parts; again(); }); r.getChildAt(2).setRotation(parts ? 90 : 0); Controls.add(c, r); if (parts) for (JSONObject x : p) { LinearLayout w = Controls.row(app); w.setMinimumHeight(dp(44)); w.addView(Ui.text(app, x.optString("name"), 15, Color.WHITE), Controls.rest()); w.addView(Ui.text(app, x.optString("state"), 15, x.optBoolean("mine") ? Color.WHITE : Controls.SOFT)); Controls.add(c, w); } }
        in.addView(Controls.foot(app, l("Version auf der Karte: ", "Version on the card: ") + now.optString("version") + l(". Stand beim Start des Skripts.", ". As it was when the script was started.")));

        c = part(l("Bildschirmfotos", "Screenshots"));
        if (taking) { LinearLayout w = Controls.row(app); ProgressBar b = new ProgressBar(app, null, android.R.attr.progressBarStyleHorizontal); b.setMax(Math.max(1, now.optInt("wanted"))); b.setProgress(now.optInt("taken")); b.setProgressTintList(android.content.res.ColorStateList.valueOf(Dial.ACCENT)); w.addView(b, Controls.rest()); TextView t = Ui.text(app, now.optInt("taken") + l(" von ", " of ") + now.optInt("wanted"), 15, Controls.SOFT); t.setPadding(dp(12), 0, dp(12), 0); w.addView(t); Button stop = Ui.button(app, "Stop", Controls.FIELD, () -> page.call("stop")); stop.setTextSize(15); w.addView(stop); Controls.add(c, w); }
        else { Controls.add(c, Controls.tap(app, R.drawable.camera, l("Ein Bild aufnehmen", "Take one picture"), null, able, () -> page.call("shoot", false))); Controls.add(c, Controls.tap(app, R.drawable.many, l("20 Bilder, alle 5 Sekunden", "20 pictures, one every 5 seconds"), null, able, () -> page.call("shoot", true))); }
        if (n > 0) { HorizontalScrollView h = new HorizontalScrollView(app); h.setHorizontalScrollBarEnabled(false); h.setPadding(dp(14), dp(14), dp(4), dp(14)); h.setClipToPadding(false); LinearLayout w = new LinearLayout(app); h.addView(w); for (int i = 0; i < n && (every || i < SHOWN); i++) { String name = shots.optString(i); ImageView v = new ImageView(app); GradientDrawable g = new GradientDrawable(); g.setColor(0xFF2C2C2E); g.setCornerRadius(dp(10)); v.setBackground(g); v.setClipToOutline(true); v.setScaleType(ImageView.ScaleType.CENTER_CROP); v.setContentDescription(l("Bildschirmfoto ", "Screenshot ") + number(name)); v.setOnClickListener(x -> show(name)); picture(name, v); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(dp(172), dp(86)); q.rightMargin = dp(10); w.addView(v, q); } Controls.add(c, h); if (n > SHOWN && !every) Controls.add(c, Controls.tap(app, 0, l("Alle " + n + " anzeigen", "Show all " + n), "", true, () -> { every = true; again(); })); }
        String said = now.optString("shotSays"); in.addView(Controls.foot(app, said.isEmpty() ? l("Tippen, dann am MMI durch die Menüs gehen. Vor dem Teilen auf Namen, Telefonnummern und Orte achten.", "Tap, then go through the menus on the MMI. Look for names, phone numbers and places before you share one.") : said));

        JSONObject look = now.optJSONObject("look"); c = part(l("Von zu Hause mitgebracht", "Brought from home")); job(c, look, "look", R.drawable.box, l("Fertigen Look installieren", "Install a ready-made look"), l("Auf dem MMI installieren", "Install on the MMI")); in.addView(Controls.foot(app, look.optBoolean("ready") || look.optBoolean("done") ? l("Lass die Zündung an, bis das MMI neu gestartet ist.", "Leave the ignition on until the MMI has restarted.") : l("Das Zip, das der Customizer zu Hause gebaut hat.", "The zip that the customizer built at home.")));
        c = Controls.card(app); in.addView(c, Ui.wide(dp(16))); job(c, now.optJSONObject("update"), "card", R.drawable.card, l("Karte aus Datei aktualisieren", "Update the card from a file"), l("Auf die Karte spielen", "Put it on the card")); in.addView(Controls.foot(app, l("Die Datei a4carmenu-wifi-card-….zip von GitHub. Dein Look bleibt, wie er ist.", "The file a4carmenu-wifi-card-….zip from GitHub. Your look stays as it is.")));

        c = part(l("Protokolle", "Logs")); List<JSONObject> logs = Controls.list(now, "logs"); if (logs.isEmpty()) { LinearLayout w = Controls.row(app); w.addView(Ui.text(app, l("Noch keine", "None yet"), 16, Controls.SOFT)); Controls.add(c, w); } for (JSONObject x : logs) Controls.add(c, Controls.tap(app, 0, x.optString("label"), x.optString("size"), true, () -> read(x)));

        JSONObject report = now.optJSONObject("report"); c = part(l("Etwas stimmt nicht?", "Something wrong?")); LinearLayout w = Controls.row(app); Switch k = Controls.toggle(app); k.setText(l("Mit Bildschirmfotos", "With the screenshots")); k.setTextSize(16.5f); k.setTextColor(Color.WHITE); k.setMinHeight(dp(48)); k.setChecked(withShots && n > 0); k.setEnabled(n > 0); k.setAlpha(n > 0 ? 1 : 0.4f); k.setOnCheckedChangeListener((v, on) -> withShots = on); w.addView(k, Controls.rest()); Controls.add(c, w);
        Controls.add(c, Controls.tap(app, R.drawable.share, l("Bericht sichern", "Save a report"), null, !report.optBoolean("busy"), () -> page.call("report", withShots))); Controls.add(c, Controls.tap(app, R.drawable.warn, l("Problem auf GitHub melden", "Report it on GitHub"), "", true, () -> host.browse(Uri.parse("https://github.com/" + Web.PROJECT + "/issues")))); in.addView(Controls.foot(app, report.optString("says").isEmpty() ? l("Zustand und Protokolle in einer Datei.", "Status and logs in one file.") : report.optString("says")));

        c = Controls.card(app); in.addView(c, Ui.wide(dp(24))); LinearLayout r = Controls.tap(app, R.drawable.power, l("MMI neu starten", "Restart the MMI"), null, !now.optBoolean("restarting"), () -> new AlertDialog.Builder(app).setMessage(l("MMI neu starten?", "Restart the MMI?")).setPositiveButton(l("Neu starten", "Restart"), (d, i) -> page.call("restart")).setNegativeButton(l("Abbrechen", "Cancel"), null).show()); ((TextView) r.getChildAt(1)).setTextColor(0xFFFF453A); Controls.add(c, r); in.addView(Controls.foot(app, now.optString("restart").isEmpty() ? l("Ton und Navigation sind etwa eine Minute weg. Danach das Skript neu starten, um wiederzukommen.", "Sound and navigation are gone for about a minute. To come back, run the script again.") : now.optString("restart")));
    }
    private void again() { int y = scroll.getScrollY(); fill(); scroll.post(() -> scroll.scrollTo(0, y)); }
    private LinearLayout part(String name) { in.addView(Controls.head(app, name)); LinearLayout c = Controls.card(app); in.addView(c, Ui.wide(0)); return c; }
    private void job(LinearLayout c, JSONObject j, String what, int sign, String name, String go) {
        String says = j.optString("says"); if (j.optBoolean("done")) { View s = Ui.said(app, R.drawable.ok, MainActivity.GREEN, says, 16); s.setPadding(dp(18), dp(16), dp(18), dp(16)); Controls.add(c, s); return; }
        Controls.add(c, Controls.tap(app, sign, name, null, !j.optBoolean("busy"), () -> host.zip(what))); if (!says.isEmpty()) { TextView t = Ui.text(app, says, 15, j.optBoolean("bad") ? MainActivity.ORANGE : Controls.SOFT); t.setPadding(dp(18), dp(12), dp(18), dp(12)); Controls.add(c, t); }
        if (j.optBoolean("ready")) { LinearLayout w = new LinearLayout(app); w.setPadding(dp(14), dp(12), dp(14), dp(14)); w.addView(Ui.button(app, go, Dial.ACCENT, () -> page.call("put", what)), Controls.rest()); Controls.add(c, w); }
    }

    // ---- pictures
    private static String number(String name) { return name.substring(0, 4).replaceFirst("^0+(?=\\d)", ""); }
    private void picture(String name, ImageView v) {
        Bitmap b = pictures.get(name); if (b != null) { v.setImageBitmap(b); return; } List<ImageView> w = waiting.get(name); if (w != null) { w.add(v); return; } w = new ArrayList<>(); w.add(v); waiting.put(name, w);
        hand.execute(() -> { Bitmap got = null; HttpURLConnection c = null; try { c = car.open("GET", "/tools/shot/" + name, 60000); if (c.getResponseCode() == 200) try (InputStream i = c.getInputStream()) { byte[] all = Site.all(i); got = BitmapFactory.decodeByteArray(all, 0, all.length); } } catch (IOException e) { /* it is asked for again when it is seen again */ } finally { if (c != null) c.disconnect(); } Bitmap x = got; main.post(() -> { List<ImageView> to = waiting.remove(name); if (x == null) return; pictures.put(name, x); if (to != null) for (ImageView i : to) i.setImageBitmap(x); }); });
    }
    private void show(String first) {
        if (viewer != null) return; viewer = full(); LinearLayout l = new LinearLayout(app); l.setOrientation(LinearLayout.VERTICAL); LinearLayout b = bar("", viewer); TextView title = (TextView) b.getChildAt(1); ImageView v = new ImageView(app); String[] at = { first }; Runnable draw = () -> { title.setText(l("Bild ", "Picture ") + number(at[0])); v.setImageDrawable(null); v.setTag(at[0]); picture(at[0], v); };
        end(b, R.drawable.share, l("Sichern", "Save"), () -> page.call("saveShot", at[0]));
        end(b, R.drawable.trash, l("Löschen", "Delete"), () -> new AlertDialog.Builder(app).setMessage(l("Dieses Bild von der Karte löschen?", "Delete this picture from the card?")).setPositiveButton(l("Löschen", "Delete"), (d, i) -> { String old = at[0]; String to = beside(old, 1); if (to == null) to = beside(old, -1); pictures.remove(old); page.call("removeShot", old); if (to == null) viewer.dismiss(); else { at[0] = to; draw.run(); } }).setNegativeButton(l("Abbrechen", "Cancel"), null).show());
        l.addView(b); GestureDetector g = new GestureDetector(app, new GestureDetector.SimpleOnGestureListener() { @Override public boolean onDown(MotionEvent e) { return true; } @Override public boolean onFling(MotionEvent a, MotionEvent c, float x, float y) { if (Math.abs(x) < Math.abs(y)) return false; String to = beside(at[0], x < 0 ? 1 : -1); if (to != null) { at[0] = to; draw.run(); } return true; } }); v.setOnTouchListener((x, e) -> g.onTouchEvent(e)); l.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1)); draw.run(); viewer.setContentView(inset(l)); viewer.setOnDismissListener(d -> viewer = null); viewer.show();
    }
    private String beside(String name, int by) { JSONArray s = now.optJSONArray("shots"); for (int i = 0; s != null && i < s.length(); i++) if (s.optString(i).equals(name)) return i + by >= 0 && i + by < s.length() ? s.optString(i + by) : null; return null; }

    // ---- logs
    private void read(JSONObject log) {
        reading = log.optString("name"); paper = full(); LinearLayout l = new LinearLayout(app); l.setOrientation(LinearLayout.VERTICAL); LinearLayout b = bar(log.optString("label"), paper); TextView t = Ui.text(app, "…", 12, 0xFFDDDDDD); t.setTypeface(android.graphics.Typeface.MONOSPACE); t.setTextIsSelectable(true); t.setPadding(dp(18), dp(8), dp(18), dp(24));
        end(b, R.drawable.share, l("Teilen", "Share"), () -> app.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "MMI " + log.optString("label")).putExtra(Intent.EXTRA_TEXT, t.getText().toString()), null))); l.addView(b); ScrollView s = new ScrollView(app); s.addView(t); l.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1)); paperText = t; t.addOnLayoutChangeListener((v, x, y, z, h, x1, y1, z1, h1) -> { if (h - y != h1 - y1) s.post(() -> s.fullScroll(View.FOCUS_DOWN)); }); paper.setContentView(inset(l)); paper.setOnDismissListener(d -> { paper = null; paperText = null; reading = ""; }); paper.show(); page.call("read", reading);
    }
}
