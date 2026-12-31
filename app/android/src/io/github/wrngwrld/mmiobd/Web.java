package io.github.wrngwrld.mmiobd;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.content.res.AssetManager;
import android.os.Build;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The customizer's page, which comes with the app, and updates of the whole app: there is one version for both. The new APK comes from the release on GitHub, is compared with the
 * checksum that GitHub gives for it, and handed to Android, which asks the user and only takes one signed with the same key.
 */
final class Web implements Site.Files {
    static final String PROJECT = "wrngwrld/mmi-car-customizer"; private static final String DONE = "io.github.wrngwrld.mmiobd.INSTALLED";
    enum State { ASKING, OFFLINE, CURRENT, THERE, LOADING, CONFIRM, FAILED }
    volatile State state = State.ASKING; volatile String found = "", say = ""; volatile long size; final String version;
    private volatile String apk = "", sum = ""; private final Context app; private final SharedPreferences kept; private final AssetManager assets; private final File load; private boolean busy;
    private final BroadcastReceiver installed = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { answer(i); } };

    Web(Context c) {
        app = c; kept = c.getSharedPreferences("app", Context.MODE_PRIVATE); assets = c.getAssets(); load = new File(c.getCacheDir(), "update.apk"); String s = ""; try (InputStream i = assets.open("web-version.txt")) { s = new String(Site.all(i), StandardCharsets.UTF_8).trim(); } catch (IOException e) { /* unknown */ } version = s;
        delete(new File(c.getFilesDir(), "page")); kept.edit().remove("page").apply(); delete(load);      // up to v1.10-beta11 the page was updated without the app
        IntentFilter f = new IntentFilter(DONE); if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(installed, f, Context.RECEIVER_NOT_EXPORTED); else c.registerReceiver(installed, f);
    }
    void end() { app.unregisterReceiver(installed); }
    private static Version mine(String s) { Version v = Version.of(s); return v == null ? Version.NONE : v; }
    /** test versions too: as long as nobody has chosen, if this is one */
    boolean betas() { return kept.getBoolean("betas", mine(version).beta()); }
    void betas(boolean b) { kept.edit().putBoolean("betas", b).apply(); look(); }
    private static void delete(File f) { File[] l = f.listFiles(); if (l != null) for (File x : l) delete(x); if (f.exists() && !f.delete()) f.deleteOnExit(); }
    @Override public InputStream open(String path) throws IOException { return assets.open("web/" + path); }

    private static HttpURLConnection ask(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(20000); c.setUseCaches(false);
        if (c.getResponseCode() != 200) { int n = c.getResponseCode(); c.disconnect(); throw new IOException(Text.of("GitHub antwortet mit ", "GitHub answered ") + n + "."); } return c;
    }
    private synchronized boolean take() { if (busy) return false; busy = true; return true; }
    private synchronized void leave() { busy = false; }
    private void run(Runnable r) { new Thread(() -> { if (!take()) return; try { r.run(); } finally { leave(); } }, "web").start(); }
    private static void rest(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** is there a newer version? Only one that has its APK: that comes a few minutes after the release */
    void look() { run(() -> {
        state = State.ASKING;
        for (int attempt = 0; attempt < 3; attempt++) {      // the internet in a car comes and goes
            if (attempt > 0) rest(4000);
            try {
                HttpURLConnection c = ask("https://api.github.com/repos/" + PROJECT + "/releases?per_page=30"); JSONArray all; try (InputStream i = c.getInputStream()) { all = new JSONArray(new String(Site.all(i), StandardCharsets.UTF_8)); } finally { c.disconnect(); }
                Version best = mine(version); boolean betas = betas(), any = false;
                for (int i = 0; i < all.length(); i++) {
                    JSONObject o = all.getJSONObject(i); Version v = Version.of(o.getString("tag_name")); if (v == null || o.getBoolean("draft") || (v.beta() && !betas) || v.compareTo(best) <= 0) continue;
                    JSONArray files = o.getJSONArray("assets"); for (int k = 0; k < files.length(); k++) { JSONObject a = files.getJSONObject(k); if (!a.getString("name").endsWith(".apk")) continue; best = v; any = true; found = v.name; apk = a.getString("browser_download_url"); size = a.getLong("size"); sum = a.isNull("digest") ? "" : a.optString("digest"); break; }
                }
                state = any ? State.THERE : State.CURRENT; return;
            } catch (IOException | JSONException e) { /* once more */ }
        }
        state = State.OFFLINE;
    }); }
    /** loads the APK and hands it to Android */
    void fetch() { run(() -> {
        say = Text.of("Wird geladen …", "Downloading …"); state = State.LOADING;
        try {
            MessageDigest h = MessageDigest.getInstance("SHA-256"); long n = 0; HttpURLConnection c = ask(apk);
            try (InputStream i = c.getInputStream(); OutputStream o = new FileOutputStream(load)) { byte[] b = new byte[65536]; for (int k; (k = i.read(b)) > 0; ) { o.write(b, 0, k); h.update(b, 0, k); n += k; say = Text.of("Wird geladen … ", "Downloading … ") + (size > 0 ? Math.min(100, 100 * n / size) : 0) + " %"; } } finally { c.disconnect(); }
            StringBuilder s = new StringBuilder("sha256:"); for (byte b : h.digest()) s.append(String.format(Locale.ROOT, "%02x", b));
            if (n != size || (sum.startsWith("sha256:") && !sum.contentEquals(s))) throw new IOException(Text.of("Die Datei kam nicht vollständig an.", "The file did not arrive whole."));
            install();
        } catch (IOException | NoSuchAlgorithmException | RuntimeException e) { delete(load); say = String.valueOf(e.getMessage()); state = State.FAILED; }
    }); }
    private void install() throws IOException {
        PackageInstaller p = app.getPackageManager().getPackageInstaller(); PackageInstaller.SessionParams q = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); q.setAppPackageName(app.getPackageName()); int id = p.createSession(q);
        try (PackageInstaller.Session s = p.openSession(id)) {
            try (InputStream i = new FileInputStream(load); OutputStream o = s.openWrite("app", 0, load.length())) { byte[] b = new byte[65536]; for (int k; (k = i.read(b)) > 0; ) o.write(b, 0, k); s.fsync(o); }
            state = State.CONFIRM; s.commit(PendingIntent.getBroadcast(app, id, new Intent(DONE).setPackage(app.getPackageName()), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
        }
        delete(load);
    }
    /** what Android says: ask the user first, or what became of it. After a good one the app is closed and is the new one */
    @SuppressWarnings("deprecation")
    private void answer(Intent i) {
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) { Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT); if (ask != null) app.startActivity(ask); return; }
        if (s == PackageInstaller.STATUS_SUCCESS) { state = State.CURRENT; return; }
        if (s == PackageInstaller.STATUS_FAILURE_ABORTED) { state = State.THERE; return; }
        say = s == PackageInstaller.STATUS_FAILURE_CONFLICT || s == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ? Text.of("Android nimmt diese Datei nicht an.", "Android does not take this file.") : Text.of("Die Installation hat nicht geklappt.", "The installation did not work."); String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE); if (m != null) say += " (" + m + ")"; state = State.FAILED;
    }
}
