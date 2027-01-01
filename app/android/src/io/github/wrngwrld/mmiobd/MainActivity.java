package io.github.wrngwrld.mmiobd;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class MainActivity extends Activity {
    static final int GREEN = 0xFF34C759, ORANGE = 0xFFFF9F0A;
    private final Handler main = new Handler(Looper.getMainLooper()); private SharedPreferences kept; private ObdService service; private FrameLayout root; private boolean begun, shown, wantDemo;
    private TextView[] steps; private TextView how; private Button settings; private LinearLayout nearby; private Dial dial; private final List<ValueView> values = new ArrayList<>(); private View own; private String listed = ""; private Look look; private ScrollView engine; private LinearLayout tabs; private final TextView[] tab = new TextView[2]; private int at;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); kept = getSharedPreferences("app", MODE_PRIVATE); begun = kept.getBoolean("begun", false); wantDemo = getIntent().getBooleanExtra("demo", false) || b != null && b.getBoolean("demo"); if (wantDemo) begun = true;
        engine = new ScrollView(this); engine.setFillViewport(true); root = new FrameLayout(this); engine.addView(root); look = new Look(this); FrameLayout both = new FrameLayout(this); both.addView(look); both.addView(engine);
        View fade = new View(this); fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[] { Color.BLACK, 0 })); both.addView(fade, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24), Gravity.BOTTOM));       // what scrolls ends softly above the tabs
        LinearLayout all = new LinearLayout(this); all.setOrientation(LinearLayout.VERTICAL); all.setBackgroundColor(Color.BLACK); all.addView(both, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1)); all.addView(tabs()); setContentView(all);
        all.setOnApplyWindowInsetsListener((v, i) -> {
            if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets x = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()); v.setPadding(x.left, x.top, x.right, x.bottom); tabs.setVisibility(i.isVisible(WindowInsets.Type.ime()) ? View.GONE : View.VISIBLE); }
            else v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom()); return i; });
        turn(b != null ? b.getInt("tab") : wantDemo ? 1 : 0);
        if (begun) values(); else welcome();
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean("demo", service != null && service.demo); b.putInt("tab", at); }
    @Override protected void onDestroy() { super.onDestroy(); look.end(); }
    @Override protected void onActivityResult(int code, int result, Intent i) { look.result(code, result, i); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (at == 0 && look.back()) return; if (at == 1) turn(0); else super.onBackPressed(); }

    /** a capsule in the middle, as in the iPhone app; no bar across the screen */
    private View tabs() {
        LinearLayout pill = new LinearLayout(this); pill.setBackground(capsule(0xFF1C1C1E)); pill.setPadding(dp(4), dp(4), dp(4), dp(4)); String[] what = { Text.of("Aussehen", "Look"), Text.of("Motorwerte", "Engine values") }; int[] sign = { R.drawable.brush, R.drawable.gauge };
        for (int i = 0; i < 2; i++) {
            int n = i; TextView t = Ui.title(this, what[i], 14); t.setSingleLine(); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(48)); t.setPadding(dp(18), 0, dp(20), 0); t.setCompoundDrawablePadding(dp(8)); android.graphics.drawable.Drawable d = getDrawable(sign[i]).mutate(); d.setBounds(0, 0, dp(20), dp(20)); t.setCompoundDrawablesRelative(d, null, null, null);
            t.setOnClickListener(v -> turn(n)); pill.addView(t); tab[i] = t;
        }
        tabs = new LinearLayout(this); tabs.setGravity(Gravity.CENTER); tabs.setPadding(dp(16), dp(6), dp(16), dp(10)); tabs.addView(pill); return tabs;
    }
    private GradientDrawable capsule(int colour) { GradientDrawable g = new GradientDrawable(); g.setColor(colour); g.setCornerRadius(dp(28)); return g; }
    private void turn(int n) {
        at = n; look.setVisibility(n == 0 ? View.VISIBLE : View.GONE); engine.setVisibility(n == 1 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < 2; i++) { boolean on = i == n; tab[i].setTextColor(on ? Color.WHITE : 0xFFA0A0A5); tab[i].setCompoundDrawableTintList(ColorStateList.valueOf(on ? 0xFFFF3B4E : 0xFFA0A0A5)); tab[i].setBackground(new RippleDrawable(ColorStateList.valueOf(0x30FFFFFF), capsule(on ? 0xFF3A3A3D : 0), capsule(Color.WHITE))); tab[i].setSelected(on); }
    }
    private final ServiceConnection line = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) { service = ((ObdService.Here) b).service(); service.front(true); if (begun) go(); }
        @Override public void onServiceDisconnected(ComponentName n) { service = null; }
    };
    @Override protected void onStart() { super.onStart(); shown = true; bindService(new Intent(this, ObdService.class), line, BIND_AUTO_CREATE); main.post(draw); }
    @Override protected void onStop() { super.onStop(); shown = false; main.removeCallbacks(draw); if (service != null) service.front(false); service = null; unbindService(line); }

    // ---- permissions

    private static String[] needed() { return Build.VERSION.SDK_INT >= 31 ? new String[] { Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT } : new String[] { Manifest.permission.ACCESS_FINE_LOCATION }; }
    private boolean may() { for (String p : needed()) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false; return true; }
    private void ask() { List<String> l = new ArrayList<>(List.of(needed())); if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS); requestPermissions(l.toArray(new String[0]), 1); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (begun) go(); }
    private void begin() { begun = true; kept.edit().putBoolean("begun", true).apply(); values(); if (may()) go(); else ask(); }
    private void go() { if (service == null || !shown) return; if (wantDemo) { wantDemo = false; service.demo(true); } service.begin(this, may()); }

    // ---- the screens

    private int dp(float x) { return Ui.dp(this, x); }
    private TextView text(String s, float size, int colour) { return Ui.text(this, s, size, colour); }
    private LinearLayout column() { return Ui.column(this); }
    private static LinearLayout.LayoutParams wide(int top) { return Ui.wide(top); }
    private Button button(String s, Runnable r) { return Ui.button(this, s, Dial.ACCENT, r); }
    private void welcome() {
        LinearLayout l = column(); l.setGravity(Gravity.CENTER_VERTICAL); TextView t = text(Text.of("Motorwerte\nauf dem MMI", "Engine values\non the MMI"), 38, Color.WHITE); t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); l.addView(t);
        String[] all = { Text.of("OBD-Adapter in die Buchse im Fußraum stecken, Zündung an.", "Plug the OBD adapter into the socket in the footwell, ignition on."), Text.of("Handy mit dem WLAN des MMI verbinden. Fragt es wegen fehlendem Internet nach: verbunden bleiben.", "Connect the phone to the MMI's Wi-Fi. If it asks because there is no internet: stay connected."), Text.of("Auf dem MMI „Performance“ öffnen.", "Open “Performance” on the MMI.") };
        for (int i = 0; i < 3; i++) { LinearLayout r = new LinearLayout(this); r.setBaselineAligned(false); TextView n = text("" + (i + 1), 17, Dial.ACCENT); n.setTypeface(Typeface.DEFAULT_BOLD); r.addView(n, new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT)); r.addView(text(all[i], 17, Color.WHITE)); l.addView(r, wide(dp(24))); }
        l.addView(text(Text.of("Die App liest nur. Fehler löschen oder etwas umstellen kann sie nicht.", "The app only reads. It cannot clear faults or change anything."), 15, Dial.FAINT), wide(dp(28))); l.addView(button(Text.of("Adapter suchen", "Look for the adapter"), this::begin), wide(dp(36))); show(l);
    }
    private void show(View v) { root.removeAllViews(); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels, dp(520)), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL); root.addView(v, p); }

    private void values() {
        values.clear(); LinearLayout l = column(), top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); steps = new TextView[3];
        for (int i = 0; i < 3; i++) {
            steps[i] = text("", 15, Color.WHITE); steps[i].setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Math.min(steps[i].getTextSize(), dp(19))); steps[i].setSingleLine(); top.addView(steps[i]);
            if (i < 2) { View v = new View(this); v.setBackgroundColor(Dial.LINE); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(1), 1); p.setMargins(dp(8), 0, dp(8), 0); top.addView(v, p); }
        }
        TextView more = text("⋮", 24, Color.WHITE); more.setGravity(Gravity.CENTER); more.setContentDescription(Text.of("Mehr", "More")); more.setOnClickListener(this::menu); top.addView(more, new LinearLayout.LayoutParams(dp(48), dp(48))); ((LinearLayout.LayoutParams) more.getLayoutParams()).rightMargin = dp(-16); l.addView(top);
        how = text("", 15, Dial.FAINT); l.addView(how, wide(dp(2))); settings = button("", this::settings); settings.setVisibility(View.GONE); l.addView(settings, wide(dp(12))); nearby = new LinearLayout(this); nearby.setOrientation(LinearLayout.VERTICAL); l.addView(nearby, wide(dp(8)));
        dial = new Dial(this); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); p.gravity = Gravity.CENTER_HORIZONTAL; p.topMargin = dp(16); l.addView(dial, p);
        tape = Ui.button(this, "", 0xFF2C2C2E, this::record); tape.setCompoundDrawablePadding(dp(10)); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); q.gravity = Gravity.CENTER_HORIZONTAL; q.topMargin = dp(16); l.addView(tape, q);
        taped = text("", 15, 0xFFFF6B78); taped.setGravity(Gravity.CENTER); taped.setMinHeight(dp(48)); taped.setPadding(dp(16), 0, dp(16), 0); taped.setOnClickListener(v -> { java.io.File f = Files.last(this); if (f != null) startActivity(Files.share(this, f)); }); l.addView(taped, new LinearLayout.LayoutParams(q)); ((LinearLayout.LayoutParams) taped.getLayoutParams()).topMargin = 0;
        l.addView(pair(new ValueView(this, Reading.COOLANT, 130), new ValueView(this, Reading.OIL, 150)), wide(dp(20))); l.addView(pair(fourth = new ValueView(this, Reading.TIMING, 0), new ValueView(this, Reading.VOLTAGE, 0)), wide(dp(16)));
        own = pair(new ValueView(this, Reading.BOOST, 3), new ValueView(this, Reading.RPM, 8000)); l.addView(own, wide(dp(12))); torque = pair(new ValueView(this, Reading.TORQUE, 500), null); l.addView(torque, wide(dp(12))); show(l);
    }
    private ValueView fourth; private View torque; private Button tape; private TextView taped; private boolean tapes; private String trouble = "";
    private void record() { if (service == null) return; if (service.engine.look().records >= 0) trouble = service.keep(); else { trouble = ""; service.engine.record(); } state(); }
    /** the button, and the last recording below it */
    private void tape(Engine.Now n) {
        boolean on = n.records >= 0, can = on || n.car == Engine.Car.ANSWERS; long s = n.records / 1000; set(tape, on ? Text.of("Aufnahme beenden", "Stop recording") + String.format(java.util.Locale.ROOT, "  %d:%02d", s / 60, s % 60) : Text.of("Aufnahme starten", "Start recording"));
        if (on != tapes || tape.getCompoundDrawablesRelative()[0] == null) { tapes = on; GradientDrawable d = new GradientDrawable(); d.setShape(on ? GradientDrawable.RECTANGLE : GradientDrawable.OVAL); if (on) d.setCornerRadius(dp(2)); d.setColor(on ? Color.WHITE : 0xFFFF3B4E); d.setSize(dp(14), dp(14)); tape.setCompoundDrawablesRelativeWithIntrinsicBounds(d, null, null, null); tape.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), capsule(on ? Dial.ACCENT : 0xFF2C2C2E), null)); }
        tape.setEnabled(can); tape.setAlpha(can ? 1 : .45f); boolean there = !on && Files.last(this) != null; taped.setVisibility(there || !trouble.isEmpty() && !on ? View.VISIBLE : View.GONE); set(taped, !trouble.isEmpty() ? trouble : Text.of("Letzte Aufnahme teilen", "Share the last recording"));
    }
    private View pair(ValueView a, ValueView b) { LinearLayout l = new LinearLayout(this); for (ValueView v : new ValueView[] { a, b }) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1); if (v != a) p.leftMargin = dp(24); l.addView(v == null ? new View(this) : v, p); if (v != null) values.add(v); } return l; }

    private void menu(View at) {
        if (service == null) return; PopupMenu m = new PopupMenu(this, at); m.getMenu().add(0, 1, 0, Text.of("Höchstwerte zurücksetzen", "Reset highest values")); m.getMenu().add(0, 2, 0, Text.of("Beispielwerte ohne Adapter", "Example values, no adapter")).setCheckable(true).setChecked(service.demo);
        m.getMenu().add(0, 3, 0, Text.of("Anderen Adapter suchen", "Look for another adapter")); m.getMenu().add(0, 4, 0, Text.of("Protokoll teilen", "Share the log"));
        m.setOnMenuItemClickListener(i -> {
            if (service == null) return true;
            switch (i.getItemId()) {
                case 1: service.engine.forgetMost(); break;
                case 2: boolean d = !service.demo; service.demo(d); if (!d) { if (may()) go(); else ask(); } break;
                case 3: service.demo(false); if (may()) { go(); service.adapter.forget(); } else ask(); break;
                default: startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "MMI").putExtra(Intent.EXTRA_TEXT, "Android " + Build.VERSION.RELEASE + ", " + Build.MANUFACTURER + " " + Build.MODEL + "\n" + service.engine.report()), null));
            } return true;
        }); m.show();
    }
    private void settings() {
        if (may() && service != null && service.adapter.state != Adapter.State.OFF) { service.adapter.forget(); return; }
        if (!may()) { boolean again = false; for (String p : needed()) again |= shouldShowRequestPermissionRationale(p); if (again) ask(); else startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); }
        else startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }

    private final Runnable draw = new Runnable() { @Override public void run() { if (!shown) return; if (service != null && dial != null) { try { state(); } finally { main.postDelayed(this, 200); } } else main.postDelayed(this, 200); } };
    /** the way of the values, one after the other, and what the first that is missing waits for */
    private void state() {
        Engine.Now n = service.engine.look(); Adapter a = service.adapter; int[] is = new int[3]; String[] say = new String[3]; boolean open = false, other = false;
        if (service.demo) say[0] = Text.of("Beispielwerte", "Example values"); else if (!may()) { is[0] = 2; say[0] = Text.of("Ohne Bluetooth-Erlaubnis geht es nicht", "It does not work without the Bluetooth permission"); open = true; }
        else switch (a.state) {
            case OFF: is[0] = 2; say[0] = Text.of("Bluetooth ist aus", "Bluetooth is off"); open = true; break;
            case SEARCHING: say[0] = Text.of("Wird gesucht", "Looking for it") + (Build.VERSION.SDK_INT < 31 ? Text.of(". Dafür muss der Standort eingeschaltet sein", ". Location has to be switched on for that") : ""); break;
            case AGAIN: other = a.waits(); say[0] = Text.of("Verbindet neu", "Connecting again"); break;
            case CONNECTING: other = a.waits(); say[0] = Text.of("Wartet auf ", "Waiting for ") + a.name + (a.pairing() ? Text.of(". Die PIN ist meist 1234 oder 0000", ". The PIN is mostly 1234 or 0000") : ""); break;
            default: is[0] = 1; say[0] = a.name;
        }
        is[1] = n.car == Engine.Car.ANSWERS ? 1 : n.car == Engine.Car.SILENT ? 2 : 0; say[1] = n.car == Engine.Car.SILENT ? Text.of("Auto antwortet nicht. Zündung an?", "The car does not answer. Ignition on?") : Text.of("Auto wird gefragt", "Asking the car"); is[2] = n.mmi ? 1 : 0; say[2] = Text.of("Jetzt auf dem MMI „Performance“ öffnen", "Now open “Performance” on the MMI");
        String[] what = { "Adapter", Text.of("Auto", "Car"), "MMI" }; String first = Text.of("Das MMI zeigt die Werte an", "The MMI shows the values");
        for (int i = 2; i >= 0; i--) { set(steps[i], (is[i] == 1 ? "✓ " : is[i] == 2 ? "! " : "○ ") + what[i]); steps[i].setTextColor(is[i] == 1 ? GREEN : is[i] == 2 ? ORANGE : Color.WHITE); if (is[i] != 1) first = say[i]; }
        set(how, first); settings.setVisibility(open || other ? View.VISIBLE : View.GONE); if (other) set(settings, Text.of("Anderen Adapter suchen", "Look for another adapter")); if (open) set(settings, may() ? Text.of("Bluetooth einschalten", "Switch Bluetooth on") : Text.of("Bluetooth erlauben", "Allow Bluetooth"));
        near(!service.demo && a.state == Adapter.State.SEARCHING ? a.found : Map.of()); dial.show(n.values.get(Reading.INTAKE), n.most.get(Reading.INTAKE)); for (ValueView v : values) v.show(n.values.get(v.what), n.most.get(v.what));
        tape(n); fourth.what = n.diesel ? Reading.CHARGE_AIR : Reading.TIMING; torque.setVisibility(n.torque && !n.mmi ? View.VISIBLE : View.GONE);
        own.setVisibility(n.mmi ? View.GONE : View.VISIBLE);                       // the MMI hears of these two by itself and does not ask
    }
    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
    private void near(Map<String, String> found) {
        String now = found.toString(); if (now.equals(listed)) return; listed = now; nearby.removeAllViews(); if (found.isEmpty()) return; nearby.addView(text(Text.of("Nicht dabei? In der Nähe sind:", "Not found? Nearby are:"), 15, Dial.FAINT)); int n = 0;
        for (Map.Entry<String, String> e : found.entrySet()) { if (n++ == 12) break; TextView t = text(e.getValue(), 17, Dial.ACCENT); t.setMinHeight(dp(48)); t.setGravity(Gravity.CENTER_VERTICAL); t.setOnClickListener(v -> { if (service != null) service.adapter.choose(e.getKey()); }); nearby.addView(t); }
    }
}
