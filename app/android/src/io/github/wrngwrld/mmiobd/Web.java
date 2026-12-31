package io.github.wrngwrld.mmiobd;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The customizer's page: the one that came with the app, or a newer one from GitHub, as in the iPhone app (Web.swift). Nearly everything is in the page (designs, cars, building
 * a look). A page that needs something new of the app itself says so in app/android/needs.txt: then the app has to be installed again.
 */
final class Web implements Site.Files {
    static final int APP = 1;                                // what app/android/needs.txt is compared with: one more when a page needs new Java code
    static final String PROJECT = "wrngwrld/mmi-car-customizer";
    enum State { ASKING, OFFLINE, CURRENT, THERE, NEEDS_APP, LOADING, FAILED }
    volatile State state = State.ASKING; volatile String found = "", say = ""; private volatile String version; final String own; private volatile File folder;          // null: the app's own
    private final SharedPreferences kept; private final AssetManager assets; private final File pages; private boolean busy;

    Web(Context c) {
        kept = c.getSharedPreferences("app", Context.MODE_PRIVATE); assets = c.getAssets(); pages = new File(c.getFilesDir(), "page"); String s = ""; try (InputStream i = assets.open("web-version.txt")) { s = new String(Site.all(i), StandardCharsets.UTF_8).trim(); } catch (IOException e) { /* unknown */ } own = version = s;
        // a fetched page counts only if it is newer than the app's own: the app itself may have been installed anew since
        String v = kept.getString("page", null); if (v == null) return; Version there = Version.of(v); File f = new File(pages, v); if (there != null && there.compareTo(mine(own)) > 0 && new File(f, "index.html").isFile()) { version = v; folder = f; } else back();
    }
    private static Version mine(String s) { Version v = Version.of(s); return v == null ? Version.NONE : v; }
    String version() { return version; }
    boolean fetched() { return folder != null; }
    /** test versions too: as long as nobody has chosen, if this is one */
    boolean betas() { return kept.getBoolean("betas", mine(version).beta()); }
    void betas(boolean b) { kept.edit().putBoolean("betas", b).apply(); look(); }
    /** the page that came with the app again */
    void back() { kept.edit().remove("page").apply(); folder = null; version = own; delete(pages); }
    private static void delete(File f) { File[] l = f.listFiles(); if (l != null) for (File x : l) delete(x); if (f.exists() && !f.delete()) f.deleteOnExit(); }
    @Override public InputStream open(String path) throws IOException { File f = folder; return f == null ? assets.open("web/" + path) : new FileInputStream(new File(f, path)); }

    private static byte[] get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(20000); c.setUseCaches(false);
        try { if (c.getResponseCode() != 200) throw new IOException(Text.of("GitHub antwortet mit ", "GitHub answered ") + c.getResponseCode() + "."); try (InputStream i = c.getInputStream()) { return Site.all(i); } } finally { c.disconnect(); }
    }
    private static byte[] raw(String tag, String path) throws IOException { return get("https://raw.githubusercontent.com/" + PROJECT + "/" + tag + "/" + android.net.Uri.encode(path, "/")); }
    private static String text(byte[] b) { return new String(b, StandardCharsets.UTF_8); }
    private synchronized boolean take() { if (busy) return false; busy = true; return true; }
    private synchronized void leave() { busy = false; }
    private void run(Runnable r) { new Thread(() -> { if (!take()) return; try { r.run(); } finally { leave(); } }, "web").start(); }
    private static void rest(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** is there a newer version? */
    void look() { run(() -> {
        state = State.ASKING;
        for (int attempt = 0; attempt < 3; attempt++) {      // the internet in a car comes and goes
            if (attempt > 0) rest(4000);
            try {
                JSONArray all = new JSONArray(text(get("https://api.github.com/repos/" + PROJECT + "/releases?per_page=30"))); Version best = mine(version); boolean betas = betas(), any = false;
                for (int i = 0; i < all.length(); i++) { JSONObject o = all.getJSONObject(i); Version v = Version.of(o.getString("tag_name")); if (v != null && !o.getBoolean("draft") && (betas || !v.beta()) && v.compareTo(best) > 0) { best = v; any = true; } }
                if (!any) { state = State.CURRENT; return; }
                int needs = 1; try { needs = Integer.parseInt(text(raw(best.name, "app/android/needs.txt")).trim()); } catch (IOException | NumberFormatException e) { /* no such file: from before there was one */ }
                found = best.name; state = needs > APP ? State.NEEDS_APP : State.THERE; return;
            } catch (IOException | JSONException e) { /* once more */ }
        }
        state = State.OFFLINE;
    }); }
    /** fetches the version that was found. Every file is compared with its checksum in the project, and only when all are there the app changes to it */
    void fetch() { String tag = found; run(() -> {
        say = Text.of("Wird geladen …", "Downloading …"); state = State.LOADING; File fresh = new File(pages, "new");
        try {
            delete(fresh); JSONObject t = new JSONObject(text(get("https://api.github.com/repos/" + PROJECT + "/git/trees/" + tag + "?recursive=1"))); JSONArray tree = t.getJSONArray("tree"); List<String[]> list = new ArrayList<>(); boolean index = false;
            for (int i = 0; i < tree.length(); i++) { JSONObject o = tree.getJSONObject(i); String p = o.getString("path"); if (!o.getString("type").equals("blob") || !p.startsWith("web/") || p.contains("..")) continue; list.add(new String[] { p, o.getString("sha") }); index |= p.equals("web/index.html"); }
            if (t.getBoolean("truncated") || !index) throw new IOException(Text.of("Die Dateiliste ist nicht vollständig.", "The list of files is not complete."));
            int n = 0; for (String[] f : list) {
                byte[] d = null; for (int attempt = 0; attempt < 3 && d == null; attempt++) { if (attempt > 0) rest(2000); try { d = raw(tag, f[0]); if (!sum(d).equals(f[1])) d = null; } catch (IOException e) { /* once more */ } }
                if (d == null) throw new IOException(f[0] + Text.of(" kam nicht vollständig an.", " did not arrive whole."));
                File to = new File(fresh, f[0].substring(4)), in = to.getParentFile(); if (in != null && !in.isDirectory() && !in.mkdirs()) throw new IOException(in.getName()); try (OutputStream o = new FileOutputStream(to)) { o.write(d); }
                n++; say = Text.of("Datei " + n + " von " + list.size(), "Downloading " + n + " of " + list.size());
            }
            File place = new File(pages, tag); if (!place.equals(folder)) delete(place); if (!fresh.renameTo(place)) throw new IOException(tag);
            kept.edit().putString("page", tag).apply(); folder = place; version = tag; File[] old = pages.listFiles(); if (old != null) for (File f : old) if (!f.equals(place)) delete(f); state = State.CURRENT;
        } catch (IOException | JSONException e) { delete(fresh); say = String.valueOf(e.getMessage()); state = State.FAILED; }
    }); }
    /** a file's name in git */
    private static String sum(byte[] d) {
        try { MessageDigest h = MessageDigest.getInstance("SHA-1"); h.update(("blob " + d.length + "\0").getBytes(StandardCharsets.US_ASCII)); StringBuilder s = new StringBuilder(); for (byte b : h.digest(d)) s.append(String.format(Locale.ROOT, "%02x", b)); return s.toString(); } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
