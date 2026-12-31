package io.github.wrngwrld.mmiobd;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.JsResult;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** The first tab. In the car: the PIN that the MMI shows. Anywhere else: the customizer with the files from one's own backup */
final class Look extends FrameLayout {
    static final int PICK = 11, SAVE = 12; private static final int GROUND = Color.BLACK;       // the page's own background
    private final Activity app; private final Wifi wifi; private final Car car; private final Web web; private final Handler main = new Handler(Looper.getMainLooper());
    private Site site; private WebView page; private LinearLayout frame; private ScrollView start; private EditText pin, address; private TextView trouble, news, newsText, version; private LinearLayout newer; private Button connect, home, update; private Switch betas; private boolean asking, quiet;
    private ValueCallback<Uri[]> picking; private File toSave;

    Look(Activity a) { super(a); app = a; wifi = new Wifi(a); wifi.start(); car = new Car(a, wifi); web = new Web(a); start(); web.look(); main.post(draw); }
    void end() { main.removeCallbacksAndMessages(null); close(); wifi.stop(); web.end(); }
    /** the whole app, from GitHub. Android wants to be told once that this app may install one */
    private void renew() {
        if (app.getPackageManager().canRequestPackageInstalls()) { web.fetch(); return; }
        say(l("Android fragt einmal, ob MMI Apps installieren darf. Bitte erlauben, zurückgehen und noch einmal auf „Aktualisieren“ tippen.", "Android asks once whether MMI may install apps. Please allow it, go back and tap Update again."), () -> { try { app.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.getPackageName()))); } catch (ActivityNotFoundException e) { browse(Uri.parse("https://github.com/" + Web.PROJECT + "/releases/tag/" + web.found)); } });
    }
    private int dp(float x) { return Ui.dp(app, x); }
    private static String l(String de, String en) { return Text.of(de, en); }

    // ---- the first screen

    private void start() {
        LinearLayout c = Ui.column(app); c.addView(Ui.title(app, l("Dein Look\nauf dem MMI", "Your look\non the MMI"), 38), Ui.wide(dp(24)));
        newer = new LinearLayout(app); newer.setOrientation(LinearLayout.VERTICAL); newer.setBackground(Ui.round(app, Ui.PANEL)); newer.setPadding(dp(18), dp(16), dp(18), dp(18)); newer.setVisibility(GONE);
        news = Ui.title(app, "", 20); newer.addView(news); newsText = Ui.text(app, "", 16, Dial.FAINT); newer.addView(newsText, Ui.wide(dp(8)));
        TextView what = Ui.text(app, l("Was ist neu?", "What's new"), 16, Color.WHITE); what.setPaintFlags(what.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG); what.setGravity(Gravity.CENTER_VERTICAL); what.setMinHeight(dp(48)); what.setOnClickListener(v -> browse(Uri.parse("https://github.com/" + Web.PROJECT + "/releases/tag/" + web.found))); newer.addView(what);
        update = Ui.button(app, "", Dial.ACCENT, this::renew); newer.addView(update, Ui.wide(dp(4))); c.addView(newer, Ui.wide(dp(28)));

        c.addView(Ui.title(app, l("Im Auto", "In the car"), 22), Ui.wide(dp(28)));
        c.addView(Ui.text(app, l("Das Skript auf dem MMI starten, das Handy mit dem WLAN des Autos verbinden und die PIN eingeben, die das MMI zeigt. Fragt das Handy wegen fehlendem Internet nach: verbunden bleiben.", "Start the script on the MMI, connect the phone to the car's Wi-Fi, and enter the PIN that the MMI shows. If the phone asks because there is no internet: stay connected."), 16, Dial.FAINT), Ui.wide(dp(10)));
        pin = field("PIN", InputType.TYPE_CLASS_NUMBER, 22); pin.setFilters(new InputFilter[] { new InputFilter.LengthFilter(4) }); pin.setImeOptions(EditorInfo.IME_ACTION_GO); pin.setOnEditorActionListener((v, i, e) -> { connect(); return true; }); c.addView(pin, Ui.wide(dp(14)));
        TextView other = Ui.text(app, l("Andere Adresse", "Another address"), 16, Dial.FAINT); other.setGravity(Gravity.CENTER_VERTICAL); other.setMinHeight(dp(48)); c.addView(other);
        address = field(Car.USUAL, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, 17); address.setText(car.address()); address.setVisibility(car.address().equals(Car.USUAL) ? GONE : VISIBLE); other.setOnClickListener(v -> address.setVisibility(address.getVisibility() == GONE ? VISIBLE : GONE)); c.addView(address);
        trouble = Ui.text(app, "", 16, MainActivity.ORANGE); trouble.setVisibility(GONE); c.addView(trouble, Ui.wide(dp(10)));
        connect = Ui.button(app, l("Verbinden", "Connect"), Dial.ACCENT, this::connect); c.addView(connect, Ui.wide(dp(10)));

        c.addView(Ui.rule(app), Ui.ruled(app)); c.addView(Ui.title(app, l("Ohne Auto", "Without the car"), 22), Ui.wide(dp(24)));
        c.addView(Ui.text(app, l("Zu Hause einen Look mit den Dateien aus dem eigenen Backup bauen. Im Auto dann über die Seite „Tools“ senden.", "Build a look at home with the files from your own backup. In the car, send it from the Tools page."), 16, Dial.FAINT), Ui.wide(dp(10)));
        home = Ui.button(app, l("Customizer öffnen", "Open the customizer"), 0xFF333333, () -> open(false)); c.addView(home, Ui.wide(dp(14)));

        c.addView(Ui.rule(app), Ui.ruled(app)); version = Ui.text(app, "", 14, Dial.FAINT); c.addView(version, Ui.wide(dp(20)));
        betas = new Switch(app); betas.setText(l("Testversionen anbieten", "Offer test versions")); betas.setTextSize(14); betas.setTextColor(Dial.FAINT); betas.setMinHeight(dp(48)); betas.setChecked(web.betas()); betas.setOnCheckedChangeListener((v, on) -> { if (!quiet) web.betas(on); }); c.addView(betas, Ui.wide(0));
        FrameLayout f = new FrameLayout(app); f.addView(c, new LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels, dp(520)), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL)); start = new ScrollView(app); start.addView(f); addView(start);
    }
    private EditText field(String hint, int type, float size) { EditText e = new EditText(app); e.setHint(hint); e.setInputType(type); e.setTextSize(size); e.setTextColor(Color.WHITE); e.setHintTextColor(0xFF808080); e.setBackground(Ui.round(app, Ui.PANEL)); e.setPadding(dp(16), dp(13), dp(16), dp(13)); e.setSingleLine(); return e; }
    private final Runnable draw = new Runnable() { @Override public void run() { if (page == null) state(); main.postDelayed(this, 250); } };
    private static void set(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
    private void state() {
        Web.State s = web.state; boolean offer = s == Web.State.THERE || s == Web.State.FAILED, busy = s == Web.State.LOADING || s == Web.State.CONFIRM; Version v = Version.of(web.found); String test = v != null && v.beta() ? l(", eine Testversion,", ", a test version,") : "";
        newer.setVisibility(offer || busy ? VISIBLE : GONE); newer.getChildAt(2).setVisibility(offer ? VISIBLE : GONE); update.setVisibility(offer ? VISIBLE : GONE); set(news, s == Web.State.FAILED ? l("Kein Update", "No update") : l("Update verfügbar", "Update available"));
        set(newsText, s == Web.State.CONFIRM ? l("Android fragt jetzt, ob die App aktualisiert werden soll.", "Android now asks whether to update the app.") : busy ? web.say : s == Web.State.FAILED ? web.say + l(" Es hat sich nichts geändert.", " Nothing has changed.") : web.found + test + l(" ist da, hier läuft ", " is there, this is ") + web.version + l(". Die ganze App mit Customizer, etwa ", ". The whole app with the customizer, about ") + Math.max(1, Math.round(web.size / 1e6)) + l(" MB von GitHub. Einstellungen und Dateien bleiben.", " MB from GitHub. Your settings and files stay."));
        set(update, s == Web.State.FAILED ? l("Noch einmal", "Try again") : l("Aktualisieren", "Update"));
        set(version, "Version " + (web.version.isEmpty() ? "?" : web.version) + ". " + (s == Web.State.ASKING ? l("Sucht nach Updates …", "Looking for updates …") : s == Web.State.OFFLINE ? l("GitHub war für die Update-Suche nicht erreichbar.", "GitHub was not reached to look for updates.") : s == Web.State.CURRENT ? l("Sie ist aktuell.", "It is up to date.") : ""));
        quiet = true; betas.setChecked(web.betas()); quiet = false; betas.setEnabled(!busy);
        boolean go = pin.length() == 4 && !asking && !busy; connect.setEnabled(go); connect.setAlpha(go ? 1 : 0.4f); home.setEnabled(!busy); home.setAlpha(busy ? 0.4f : 1); set(connect, asking ? l("Verbindet …", "Connecting …") : l("Verbinden", "Connect"));
    }
    private void trouble(String s) { trouble.setText(s); trouble.setVisibility(s.isEmpty() ? GONE : VISIBLE); }
    private void connect() {
        if (pin.length() != 4 || asking) return; asking = true; trouble(""); String p = pin.getText().toString(); car.address(address.getText().toString()); address.setText(car.address()); app.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(), 0);
        new Thread(() -> { String e = null; try { car.enter(p); } catch (Car.Trouble x) { e = x.getMessage(); } String said = e; main.post(() -> { asking = false; if (said == null) { pin.setText(""); open(true); } else trouble(said); }); }, "pin").start();
    }
    private void browse(Uri u) { try { app.startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException e) { say(u.toString(), null); } }

    // ---- the page

    @SuppressLint("SetJavaScriptEnabled")
    private void open(boolean inCar) {
        if (page != null) return;
        try { site = new Site(web, car, new File(app.getCacheDir(), "save"), f -> main.post(() -> save(f))); } catch (IOException e) { trouble(String.valueOf(e.getMessage())); return; }
        if ((app.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) WebView.setWebContentsDebuggingEnabled(true);
        frame = new LinearLayout(app); frame.setOrientation(LinearLayout.VERTICAL); frame.setBackgroundColor(GROUND); TextView bar = Ui.text(app, "‹  " + (inCar ? l("Mit dem Auto verbunden", "Connected to the car") : l("Ohne Auto", "Without the car")), 16, Color.WHITE); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(20), 0, dp(20), 0); bar.setOnClickListener(v -> close()); frame.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        page = new WebView(app); page.setBackgroundColor(GROUND); WebSettings s = page.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(false); s.setAllowContentAccess(true); s.setMediaPlaybackRequiresUserGesture(false); s.setUserAgentString(s.getUserAgentString() + " MMI-App");      // what the page knows this app by: web/js/car.js
        page.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                Uri u = r.getUrl(); if (site == null || !u.toString().startsWith(site.origin() + "/")) { if ("https".equals(u.getScheme()) || "http".equals(u.getScheme())) browse(u); return true; }
                if ("/".equals(u.getPath())) { main.post(() -> { close(); trouble(l("Das Skript auf dem MMI wurde neu gestartet: Bitte die neue PIN eingeben.", "The script on the MMI was started again: enter the new PIN.")); }); return true; } return false;
            }
            /** the phone was short of memory: back to the first screen. The page's settings are kept */
            @Override public boolean onRenderProcessGone(WebView w, RenderProcessGoneDetail d) { if (w == page) { close(); trouble(l("Dem Handy ging der Speicher aus. Bitte noch einmal öffnen, die Einstellungen sind noch da.", "The phone ran out of memory. Please open it again, your settings are kept.")); } return true; }
        });
        page.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> done, FileChooserParams p) {
                if (picking != null) picking.onReceiveValue(null); picking = done; Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
                try { app.startActivityForResult(i, PICK); } catch (ActivityNotFoundException e) { picking = null; return false; } return true;
            }
            @Override public boolean onJsAlert(WebView w, String u, String m, JsResult r) { say(m, r::confirm); return true; }
            @Override public boolean onJsConfirm(WebView w, String u, String m, JsResult r) { new AlertDialog.Builder(app).setMessage(m).setPositiveButton("OK", (d, i) -> r.confirm()).setNegativeButton(l("Abbrechen", "Cancel"), (d, i) -> r.cancel()).setOnCancelListener(d -> r.cancel()).show(); return true; }
        });
        CookieManager.getInstance().setAcceptCookie(true); frame.addView(page, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1)); addView(frame); start.setVisibility(GONE); trouble("");
        app.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);          // a phone that goes to sleep while it builds or sends would break it off
        // the folder's name as on the page of the test versions: worker.js then has the MMI show what the car says about its lamps
        String origin = site.origin(); WebView w = page; CookieManager.getInstance().setCookie(origin, site.key + "; Path=/; HttpOnly; SameSite=Strict", ok -> w.loadUrl(origin + "/develop/web/index.html" + (inCar ? "?car" : "")));
    }
    private void close() {
        if (picking != null) { picking.onReceiveValue(null); picking = null; } if (site != null) site.stop(); site = null; if (page == null) return;
        WebView w = page; page = null; removeView(frame); frame.removeView(w); w.destroy(); frame = null; start.setVisibility(VISIBLE); app.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    /** the back key: true if there was something to go back from */
    boolean back() { if (page == null) return false; if (page.canGoBack()) page.goBack(); else close(); return true; }
    private void say(String m, Runnable done) { new AlertDialog.Builder(app).setMessage(m).setPositiveButton("OK", null).setOnDismissListener(d -> { if (done != null) done.run(); }).show(); }

    /** a finished package, a report, a picture: the person says where to */
    private void save(File f) {
        toSave = f; String n = f.getName(), type = n.endsWith(".zip") ? "application/zip" : n.endsWith(".jpg") ? "image/jpeg" : n.endsWith(".png") ? "image/png" : "application/octet-stream";
        try { app.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE, n), SAVE); } catch (ActivityNotFoundException e) { say(String.valueOf(e.getMessage()), null); }
    }
    void result(int code, int result, Intent i) {
        Uri one = result == Activity.RESULT_OK && i != null ? i.getData() : null;
        if (code == PICK && picking != null) {
            ClipData c = result == Activity.RESULT_OK && i != null ? i.getClipData() : null; Uri[] all = null; if (c != null) { all = new Uri[c.getItemCount()]; for (int k = 0; k < all.length; k++) all[k] = c.getItemAt(k).getUri(); } else if (one != null) all = new Uri[] { one }; picking.onReceiveValue(all); picking = null;
        } else if (code == SAVE && toSave != null) {
            File f = toSave; toSave = null; if (one == null) { drop(f); return; }
            new Thread(() -> { String e = null; try (InputStream in = new FileInputStream(f); OutputStream o = app.getContentResolver().openOutputStream(one)) { if (o == null) throw new IOException("?"); byte[] b = new byte[65536]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); } catch (IOException | SecurityException x) { e = String.valueOf(x.getMessage()); } drop(f); String said = e == null ? l("Gespeichert: ", "Saved: ") + f.getName() : l("Nicht gespeichert: ", "Not saved: ") + e; main.post(() -> android.widget.Toast.makeText(app, said, android.widget.Toast.LENGTH_LONG).show()); }, "save").start();
        }
    }
    private static void drop(File f) { if (!f.delete()) f.deleteOnExit(); }
}
