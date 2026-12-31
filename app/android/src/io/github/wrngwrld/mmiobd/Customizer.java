package io.github.wrngwrld.mmiobd;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.SubMenu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** The customizer: the car stays on top, below it one group of settings at a time. The page (web/) draws the car and builds the files, ../Shared/native.js speaks for it */
@SuppressLint("ViewConstructor")
final class Customizer extends LinearLayout {
    interface Host { void leave(); void files(); void tools(boolean waits); }
    private final Activity app; private final Host host; private final boolean inCar; private Page page; private final Controls controls; private JSONObject now; private String group = "paint", shape = "";
    private final TextView car; private final Button send; private final FrameLayout stage, below; private final LinearLayout side, tabs, chips; private final ImageView half, eye; private final ScrollView scroll; private final TextView note; private LinearLayout rows; private Dialog sheet; private LinearLayout inSheet; private boolean menus, boots, open;

    Customizer(Activity a, boolean inCar, Host host) {
        super(a); app = a; this.host = host; this.inCar = inCar; setOrientation(VERTICAL); setBackgroundColor(Color.BLACK); controls = new Controls(a, (id, v) -> page.call("set", id, v));
        LinearLayout bar = new LinearLayout(a); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(8), dp(4), dp(16), dp(4)); bar.addView(round(R.drawable.back, l("Zurück", "Back"), 0, host::leave)); car = Ui.title(a, "", 19); car.setSingleLine(); car.setGravity(Gravity.CENTER_VERTICAL); car.setMinHeight(dp(48)); car.setPadding(dp(6), 0, dp(6), 0); car.setCompoundDrawablePadding(dp(2)); android.graphics.drawable.Drawable d = a.getDrawable(R.drawable.down).mutate(); d.setTint(Controls.SOFT); d.setBounds(0, 0, dp(22), dp(22)); car.setCompoundDrawablesRelative(null, null, d, null); car.setBackground(Controls.press(null)); car.setOnClickListener(this::cars);
        bar.addView(car); bar.addView(new View(a), new LayoutParams(0, 1, 1)); bar.addView(round(R.drawable.more, l("Mehr", "More"), 0, null)); bar.getChildAt(3).setOnClickListener(this::more); send = Ui.button(a, inCar ? l("Übertragen", "Install") : l("Paket", "Package"), Dial.ACCENT, this::sending); send.setTextSize(15.5f); send.setMinHeight(0); send.setMinimumHeight(dp(42)); send.setMinWidth(0); send.setMinimumWidth(0); send.setPadding(dp(18), 0, dp(18), 0); send.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), pill(Dial.ACCENT), null)); bar.addView(send, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42))); addView(bar);
        LinearLayout both = new LinearLayout(a); addView(both, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1)); stage = new FrameLayout(a); both.addView(stage); side = new LinearLayout(a); side.setOrientation(VERTICAL); both.addView(side);
        half = round(R.drawable.half, l("Halten: Audis Original", "Hold: Audi's original"), 0xB02C2C2E, null); half.setOnTouchListener((v, e) -> { if (e.getAction() == MotionEvent.ACTION_DOWN) page.call("stock", true); else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) page.call("stock", false); return true; });
        eye = round(R.drawable.eye, l("Ansicht", "View"), 0xB02C2C2E, null); eye.setOnClickListener(this::views); chips = new LinearLayout(a); chips.setPadding(dp(12), 0, 0, dp(14)); for (String[] c : new String[][] { { "Design", "menusNext" }, { "Performance", "menusGauges" }, { l("Seite", "Page"), "menusPage" } }) { TextView t = Ui.title(a, c[0], 14); t.setGravity(Gravity.CENTER); t.setPadding(dp(14), 0, dp(14), 0); t.setBackground(Controls.press(pill(0xB02C2C2E))); t.setOnClickListener(v -> page.call("go", c[1])); LayoutParams p = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)); p.rightMargin = dp(8); chips.addView(t, p); }
        tabs = new LinearLayout(a); tabs.setBackground(pill(Controls.CARD)); tabs.setPadding(dp(3), dp(3), dp(3), dp(3)); LayoutParams t = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)); t.setMargins(dp(16), dp(8), dp(16), 0); side.addView(tabs, t);
        below = new FrameLayout(a); scroll = new ScrollView(a); scroll.setVerticalScrollBarEnabled(false); LinearLayout in = new LinearLayout(a); in.setOrientation(VERTICAL); in.setPadding(dp(16), 0, dp(16), dp(28)); note = Controls.foot(a, ""); in.addView(note); scroll.addView(in); below.addView(scroll); side.addView(below, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1)); arrange(); draw();
    }
    void page(Page p) {
        page = p; stage.addView(p); for (int i = 0; i < 2; i++) { View f = new View(app); f.setBackground(new GradientDrawable(i == 0 ? GradientDrawable.Orientation.TOP_BOTTOM : GradientDrawable.Orientation.BOTTOM_TOP, new int[] { Color.BLACK, 0 })); stage.addView(f, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32), i == 0 ? Gravity.TOP : Gravity.BOTTOM)); }
        FrameLayout.LayoutParams h = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.BOTTOM | Gravity.START), e = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.BOTTOM | Gravity.END); h.setMargins(dp(12), 0, 0, dp(12)); e.setMargins(0, 0, dp(12), dp(12)); stage.addView(half, h); stage.addView(eye, e); stage.addView(chips, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START)); draw();
    }
    Page page() { return page; }
    void end() { if (sheet != null) sheet.dismiss(); if (page != null) page.end(); }
    private int dp(float x) { return Ui.dp(app, x); } private static String l(String de, String en) { return Text.of(de, en); }
    private GradientDrawable pill(int colour) { GradientDrawable g = new GradientDrawable(); g.setColor(colour); g.setCornerRadius(dp(24)); return g; }
    private ImageView round(int sign, String name, int colour, Runnable go) { ImageView i = Controls.sign(app, sign, Color.WHITE, 44); i.setScaleType(ImageView.ScaleType.CENTER); i.setContentDescription(name); i.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30FFFFFF), colour == 0 ? null : pill(colour), pill(Color.WHITE))); if (go != null) i.setOnClickListener(v -> go.run()); return i; }

    /** the car above its settings, or beside them on a phone held across */
    private void arrange() {
        android.content.res.Configuration c = getResources().getConfiguration(); boolean across = c.screenWidthDp > c.screenHeightDp && c.screenHeightDp < 600; LinearLayout both = (LinearLayout) stage.getParent(); both.setOrientation(across ? HORIZONTAL : VERTICAL); boolean there = ready();
        stage.setLayoutParams(across ? new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, there ? 1 : 0.001f) : new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, there ? dp(Math.max(230, Math.min(420, c.screenHeightDp * 0.31f))) : dp(1))); side.setLayoutParams(across ? new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1) : new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
    }
    @Override protected void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); arrange(); }
    private boolean ready() { return now != null && now.optBoolean("ready"); }

    // ---- what the page says
    void heard(JSONObject o) {
        now = o; draw(); if (sheet != null) fill(); if (!ready()) return;
        // what was just chosen is seen on top; what was taken away is not
        boolean m = o.optBoolean("menus"), b = o.optBoolean("boots"); if (open && group.equals("menu")) { if (b != boots) page.call("stage", b ? "boot" : m ? "menus" : "car"); else if (m != menus) page.call("stage", m ? "menus" : "car"); } menus = m; boots = b; open = true;
    }
    private void draw() {
        boolean there = ready(); String id = now == null ? "" : now.optString("car"); for (JSONObject c : Controls.list(now, "cars")) if (c.optString("id").equals(id)) Controls.set(car, c.optString("label")); car.setVisibility(now == null ? INVISIBLE : VISIBLE); send.setEnabled(there); send.setAlpha(there ? 1 : 0.4f);
        boolean was = tabs.getVisibility() == VISIBLE; tabs.setVisibility(there ? VISIBLE : GONE); if (was != there || shape.isEmpty()) arrange(); String on = there ? now.optString("stage") : ""; half.setVisibility(on.equals("car") ? VISIBLE : GONE); eye.setVisibility(there ? VISIBLE : GONE); chips.setVisibility(on.equals("menus") ? VISIBLE : GONE); if (there) chips.getChildAt(2).setVisibility(now.optBoolean("gauges") ? VISIBLE : GONE);
        LinearLayout in = (LinearLayout) scroll.getChildAt(0); note.setVisibility(GONE);
        if (!there) { String s = "loading " + (now == null ? "" : now.optJSONArray("files") + "" + now.optJSONObject("loading") + now.optString("says")); if (!s.equals(shape)) { shape = s; if (rows != null) in.removeView(rows); rows = waiting(); in.addView(rows, 0, Ui.wide(0)); } return; }
        List<JSONObject> groups = Controls.list(now, "groups"); JSONObject mine = groups.get(0); for (JSONObject g : groups) if (g.optString("id").equals(group)) mine = g; tabs(groups);
        String s = Controls.shape(mine); if (!s.equals(shape)) { boolean other = !shape.startsWith(group + "|"); shape = s; if (rows != null) in.removeView(rows); rows = controls.build(mine); in.addView(rows, 0, Ui.wide(0)); if (other) scroll.scrollTo(0, 0); } else controls.refresh(mine);
        String n = (now.optString("note") + " " + now.optString("says")).trim(); Controls.set(note, n); note.setVisibility(n.isEmpty() ? GONE : VISIBLE);
    }
    private void tabs(List<JSONObject> groups) {
        if (tabs.getChildCount() != groups.size()) { tabs.removeAllViews(); for (JSONObject g : groups) { String id = g.optString("id"); TextView t = Ui.title(app, g.optString("name"), 14.5f); t.setSingleLine(); t.setGravity(Gravity.CENTER); t.setTag(id); t.setOnClickListener(v -> turn(id)); tabs.addView(t, new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1)); } }
        for (int i = 0; i < tabs.getChildCount(); i++) { TextView t = (TextView) tabs.getChildAt(i); boolean on = t.getTag().equals(group); if (t.isSelected() != on || t.getBackground() == null) { t.setSelected(on); t.setTextColor(on ? Color.WHITE : Controls.SOFT); t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x28FFFFFF), pill(on ? Controls.FIELD : 0), pill(Color.WHITE))); } }
    }
    void turn(String id) { group = id; if (id.equals("menu") && now.optBoolean("menus")) page.call("stage", "menus"); else if (!now.optString("stage").equals("car")) page.call("stage", "car"); draw(); }

    // ---- before the car is there: in the car its files come from the MMI, at home from one's own backup
    private LinearLayout waiting() {
        LinearLayout c = new LinearLayout(app); c.setOrientation(VERTICAL); c.setPadding(dp(8), dp(20), dp(8), 0); if (now == null) { ProgressBar p = new ProgressBar(app); LayoutParams w = Ui.wide(dp(80)); c.addView(p, w); return c; } String says = now.optString("says"); boolean stopped = now.optBoolean("stopped"); JSONObject b = now.optJSONObject("loading");
        c.addView(Ui.title(app, stopped ? l("Laden abgebrochen", "Loading stopped") : inCar ? l("Dein Auto wird geladen", "Your car is on its way") : l("Originaldateien laden", "Load the original files"), 24));
        if (inCar) {
            if (!stopped) c.addView(Ui.text(app, l("Das MMI schickt die Dateien deines Autos an dieses Handy. Das dauert etwa eine Minute.", "The MMI sends your car's files to this phone. It takes about a minute."), 16, Dial.FAINT), Ui.wide(dp(12))); if (b != null && !stopped) c.addView(track(b), Ui.wide(dp(20))); if (!says.isEmpty()) c.addView(Ui.text(app, says, 16, stopped ? MainActivity.ORANGE : Dial.FAINT), Ui.wide(dp(16)));
            if (stopped) c.addView(Ui.button(app, l("Noch einmal", "Try again"), Dial.ACCENT, () -> { now = null; draw(); page.reload(); }), Ui.wide(dp(20)));
        } else {
            c.addView(Ui.text(app, l("Oben dein Auto wählen, dann seine Dateien aus dem Ordner a4carmenu_backup deiner Karte. Sie bleiben auf diesem Handy.", "Choose your car above, then its files from the folder a4carmenu_backup of your card. They stay on this phone."), 16, Dial.FAINT), Ui.wide(dp(12))); c.addView(Ui.button(app, l("Dateien auswählen", "Choose files"), Dial.ACCENT, host::files), Ui.wide(dp(20)));
            for (JSONObject f : Controls.list(now, "files")) { String is = f.optString("is"); boolean ok = is.equals("ok"), bad = is.equals("bad"); LinearLayout r = new LinearLayout(app); r.setGravity(Gravity.CENTER_VERTICAL); ImageView i = Controls.sign(app, ok ? R.drawable.ok : bad ? R.drawable.warn : R.drawable.open, ok ? MainActivity.GREEN : bad ? MainActivity.ORANGE : 0xFF6E6E73, 18); r.addView(i); TextView t = Ui.text(app, f.optString("text"), 14, bad ? MainActivity.ORANGE : Dial.FAINT); t.setPadding(dp(12), 0, 0, 0); r.addView(t, Controls.rest()); c.addView(r, Ui.wide(dp(12))); }
        } return c;
    }
    private View track(JSONObject b) {
        LinearLayout c = new LinearLayout(app); c.setOrientation(VERTICAL); ProgressBar p = new ProgressBar(app, null, android.R.attr.progressBarStyleHorizontal); p.setMax(1000); p.setProgress((int) (1000 * b.optDouble("part", 0))); p.setProgressTintList(ColorStateList.valueOf(Dial.ACCENT)); c.addView(p, Ui.wide(0)); LinearLayout r = new LinearLayout(app); r.addView(Ui.text(app, b.optString("text"), 14, Dial.FAINT), Controls.rest()); r.addView(Ui.text(app, b.optString("more"), 14, Dial.FAINT)); c.addView(r, Ui.wide(dp(4))); return c;
    }

    // ---- menus
    private void cars(View at) { PopupMenu m = new PopupMenu(app, at); List<JSONObject> c = Controls.list(now, "cars"); for (int i = 0; i < c.size(); i++) m.getMenu().add(1, i, i, c.get(i).optString("label")).setChecked(c.get(i).optString("id").equals(now.optString("car"))); m.getMenu().setGroupCheckable(1, true, true); m.setOnMenuItemClickListener(i -> { page.call("set", "model", c.get(i.getItemId()).optString("id")); return true; }); m.show(); }
    private void more(View at) {
        PopupMenu m = new PopupMenu(app, at); boolean there = ready(); List<Runnable> does = new ArrayList<>(); item(m.getMenu(), does, l("Bild teilen", "Share a picture"), there, () -> page.call("go", "share"));
        if (inCar) { item(m.getMenu(), does, "Tools", true, () -> host.tools(!ready())); item(m.getMenu(), does, l("Audis Originale zurück", "Put Audi's originals back"), there, this::sending); }
        else { item(m.getMenu(), does, l("Dateien hinzufügen", "Add files"), true, host::files); item(m.getMenu(), does, l("Andere Dateien verwenden", "Use other files"), there, () -> page.call("go", "forget")); }
        item(m.getMenu(), does, l("Zurücksetzen", "Reset"), there, () -> new AlertDialog.Builder(app).setMessage(l("Alles auf Anfang?", "Start over?")).setPositiveButton(l("Zurücksetzen", "Reset"), (d, i) -> page.call("go", "reset")).setNegativeButton(l("Abbrechen", "Cancel"), null).show()); m.setOnMenuItemClickListener(i -> { does.get(i.getItemId()).run(); return true; }); m.show();
    }
    private void item(Menu m, List<Runnable> does, String name, boolean on, Runnable go) { m.add(0, does.size(), does.size(), name).setEnabled(on); does.add(go); }
    private void view(String v) { page.call("stage", "car"); page.call("set", "views", v); }
    private void views(View at) {
        PopupMenu m = new PopupMenu(app, at, Gravity.END); List<Runnable> does = new ArrayList<>(); item(m.getMenu(), does, l("Rundum drehen", "Turn it freely"), true, () -> view("orbit")); SubMenu d = m.getMenu().addSubMenu(0, 900, 1, "Drive Select"); for (String s : new String[] { "comfort", "efficiency", "dynamic" }) item(d, does, Character.toUpperCase(s.charAt(0)) + s.substring(1), true, () -> { view("driveSelect"); page.call("set", "mode", s); });
        SubMenu c = m.getMenu().addSubMenu(0, 901, 2, l("Car-Menü", "Car menu")); for (JSONObject p : Controls.list(now, "pages")) item(c, does, p.optString("label"), true, () -> { view("carMenu"); page.call("set", "page", p.optString("id")); }); item(m.getMenu(), does, l("Andere Anzeigen", "Other screens"), true, () -> page.call("stage", "pics"));
        if (now.optBoolean("menus")) item(m.getMenu(), does, l("Eigene Menüs", "Own menus"), true, () -> page.call("stage", "menus")); if (now.optBoolean("boots")) item(m.getMenu(), does, l("Startanimation", "Boot animation"), true, () -> page.call("stage", "boot")); m.setOnMenuItemClickListener(i -> { if (i.getItemId() < 900) does.get(i.getItemId()).run(); return i.getItemId() < 900; }); m.show();
    }

    // ---- building the files and sending them to the MMI, or packing them for the SD card
    private void sending() { inSheet = new LinearLayout(app); inSheet.setOrientation(VERTICAL); inSheet.setPadding(dp(24), dp(12), dp(24), dp(28)); fill(); sheet = Ui.sheet(app, inSheet); sheet.setOnDismissListener(d -> { sheet = null; inSheet = null; }); boolean busy = now.optBoolean("building"); sheet.setCancelable(!busy); }
    private void fill() {
        boolean busy = now.optBoolean("building"), done = !now.optString("done").isEmpty() && !busy; String sent = now.optString("sent"), failed = now.optString("failed"), name = car.getText().toString(); if (sheet != null) sheet.setCancelable(!busy); LinearLayout c = inSheet; c.removeAllViews();
        if (!sent.isEmpty()) { c.addView(said(R.drawable.ok, MainActivity.GREEN, sent, 20)); c.addView(Ui.text(app, l("Das MMI prüft jede Datei und installiert sie, das siehst du auf seiner Anzeige. Danach startet es von selbst neu. Lass so lange die Zündung an. Steht dort FAILED, nicht neu starten, sondern die Meldung lesen.", "The MMI checks every file and installs it; you can follow it on its screen. Then it restarts by itself. Leave the ignition on until then. If it says FAILED, don't restart: read the message."), 16, Dial.FAINT), Ui.wide(dp(14))); }
        else {
            c.addView(Ui.title(app, inCar ? l("Übertragen", "Install") : l("Paket", "Package"), 22)); c.addView(Ui.text(app, inCar ? l("Look für den " + name + " auf dem MMI installieren. Lass die Zündung an, bis das MMI neu gestartet ist. Es dauert ein bis drei Minuten.", "Install this look for the " + name + " on the MMI. Leave the ignition on until the MMI has restarted. It takes one to three minutes.") : l("Baut ein Paket für die SD-Karte. Im Auto kannst du es auch über „Tools“ senden.", "Builds a package for the SD card. In the car you can also send it from Tools."), 16, Dial.FAINT), Ui.wide(dp(10)));
            if (now.optJSONObject("bar") != null) c.addView(track(now.optJSONObject("bar")), Ui.wide(dp(18))); if (!failed.isEmpty()) c.addView(said(R.drawable.warn, MainActivity.ORANGE, l("Hat nicht geklappt: ", "It did not work: ") + failed, 16), Ui.wide(dp(14))); if (done) c.addView(Ui.text(app, now.optString("done"), 14, Dial.FAINT), Ui.wide(dp(14)));
            Button b = Ui.button(app, done ? l("Paket sichern", "Save the package") : busy ? l("Wird gebaut …", "Building …") : inCar ? l("Jetzt installieren", "Install now") : l("Paket bauen", "Build the package"), Dial.ACCENT, () -> page.call("go", done ? "download" : "build")); b.setEnabled(!busy); b.setAlpha(busy ? 0.4f : 1); c.addView(b, Ui.wide(dp(20)));
            if (inCar) {
                JSONObject u = now.optJSONObject("update"); if (u != null) { LinearLayout k = Controls.card(app); ((GradientDrawable) k.getBackground()).setColor(0xFF2C2C2E); k.setPadding(dp(18), dp(14), dp(18), dp(14)); k.addView(Ui.text(app, u.optString("text"), 15, Color.WHITE)); if (!u.optString("button").isEmpty()) { Button g = Ui.button(app, u.optString("button"), Controls.FIELD, () -> page.call("go", "updateGo")); boolean on = !u.optBoolean("off") && !busy; g.setEnabled(on); g.setAlpha(on ? 1 : 0.4f); g.setTextSize(15); k.addView(g, Ui.wide(dp(12))); } c.addView(k, Ui.wide(dp(18))); }
                else if (!now.optString("online").isEmpty()) c.addView(Ui.text(app, now.optString("online"), 14, Dial.FAINT), Ui.wide(dp(14)));
                TextView r = Ui.text(app, l("Audis Originale zurück", "Put Audi's originals back"), 16, Color.WHITE); r.setGravity(Gravity.CENTER); r.setMinHeight(dp(52)); r.setBackground(Controls.press(null)); r.setEnabled(!busy); r.setAlpha(busy ? 0.4f : 1); r.setOnClickListener(v -> new AlertDialog.Builder(app).setMessage(l("Audis Originale auf allen Anzeigen wiederherstellen? Das MMI startet danach neu.", "Put Audi's originals back on all screens? The MMI restarts afterwards.")).setPositiveButton(l("Originale zurück", "Put them back"), (d, i) -> page.call("go", "restore")).setNegativeButton(l("Abbrechen", "Cancel"), null).show()); c.addView(r, Ui.wide(dp(8)));
            }
        }
        String log = now.optString("log"); if (!log.isEmpty() && !busy) { TextView t = Ui.text(app, l("Protokoll", "Log"), 15, Controls.SOFT); t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(dp(48)); t.setOnClickListener(v -> { t.setOnClickListener(null); t.setTypeface(android.graphics.Typeface.MONOSPACE); t.setTextSize(11); t.setTextIsSelectable(true); t.setText(log); }); c.addView(t, Ui.wide(dp(6))); }
    }
    private View said(int sign, int colour, String s, float size) { return Ui.said(app, sign, colour, s, size); }
}
