package de.esolutions.hmi.widgets.audi.base;
import java.io.*;
import java.util.*;
/** Which look is on: 0 = the MMI's own, 1.. = NAMES. Anything that goes wrong switches back to 0 until the next start. */
public final class OwnTheme {
    public static final String DIR = System.getProperty("own.menu.dir", new File("/over/own.txt").exists() ? "/over/" : "/mnt/app/eso/hmi/lsd/own_menus/");
    public static final String[] NAMES = { "Audi", "b", "a", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l" };
    /** the words of the entry in the settings, the same in every language */
    public static final String[] WORDS = { "Audi", "Front", "Silhouette", "Horizon", "Wheel", "Night", "Letters", "Strips", "Stage", "Halo", "Scan", "Tunnel", "Above" };
    public static final int FRONT = 1, LINE = 2, ROAD = 3, WHEEL = 4, NIGHT = 5, LETTERS = 6, STRIPS = 7, STAGE = 8, HALO = 9, SCAN = 10, TUNNEL = 11, ABOVE = 12;
    /** in this order the entry in the settings goes through them; the numbers stay, the choice is kept as one */
    private static final int[] ORDER = { 0, HALO, SCAN, TUNNEL, ABOVE, FRONT, LINE, ROAD, WHEEL, NIGHT, LETTERS, STRIPS, STAGE };
    /** a design is only there if its pictures are */
    private static boolean there(int t) { return t == 0 || new File(DIR + NAMES[t] + "_menu.png").exists(); }
    private static int only = -1;
    /** no design is there (the A3, whose screen is smaller): everything stays the MMI's, only the car's lamps come into its main menu */
    public static synchronized boolean lampsOnly() { if (only < 0) { only = 1; for (int i = 1; i < NAMES.length; i++) if (there(i)) only = 0; } return only == 1; }
    /** where the choice is kept over a restart */
    private static final String KEPT = System.getProperty("own.menu.state", "/mnt/persist/var/own_theme.txt");
    private static int theme = -1; private static Properties set;
    private OwnTheme() { }
    public static void say(String s) { System.err.println("OWNMENU " + s); }
    public static synchronized Properties set() {
        if (set == null) { set = new Properties(); FileInputStream f = null;
            try { f = new FileInputStream(new File(KEPT).exists() ? KEPT : DIR + "own.txt"); set.load(f); } catch (Throwable t) { say("no settings"); } finally { if (f != null) try { f.close(); } catch (IOException e) { } } }
        return set;
    }
    /** Starts in a row that did not last CALM ms: from the third on the MMI's own look comes up, until a design is chosen again in the settings. */
    private static final int TRIES = 3; private static final long CALM = Long.getLong("own.menu.calm", 45000L).longValue();
    private static int number(String key, int or) { try { return Integer.parseInt(set().getProperty(key, String.valueOf(or)).trim()); } catch (Throwable t) { return or; } }
    public static int now() { if (theme < 0) begin(); return theme; }
    private static synchronized void begin() {
        if (theme >= 0) return;
        if ("swdl".equals(System.getProperty("RUN_MODE"))) { theme = 0; silent = true; say("software update, off"); return; }
        int want = number("theme", HALO), bad = number("starts", 0); if (want < 0 || want >= NAMES.length || !there(want)) want = 0;
        if (bad >= TRIES) { theme = 0; silent = true; say("off after " + bad + " starts that broke off"); return; }
        theme = want;
        keep(want, bad + 1);
        Thread t = new Thread("OwnTheme") { public void run() { try { sleep(CALM); } catch (InterruptedException e) { return; } synchronized (OwnTheme.class) { keep(chosen, 0); } } }; chosen = want; t.setDaemon(true); t.start();
    }
    private static int chosen;
    /** nothing of ours at all: software update, or too many starts that broke off */
    static boolean silent; public static boolean silent() { return silent; }
    public static boolean on() { return now() > 0; }
    public static synchronized void choose(int t) { theme = t < 0 || t >= NAMES.length ? 0 : t; chosen = theme; say("theme " + NAMES[theme]); keep(theme, 0); }
    public static void next() { int k = 0; while (ORDER[k] != now()) k++; do k = (k + 1) % ORDER.length; while (!there(ORDER[k])); choose(ORDER[k]); }
    public static String word() { return WORDS[now()]; }
    /** first beside the file, then in its place, so that a cut in between leaves the old one */
    private static void keep(int which, int starts) {
        FileOutputStream f = null; Properties p = new Properties(); p.setProperty("theme", String.valueOf(which)); p.setProperty("starts", String.valueOf(starts)); File there = new File(KEPT), fresh = new File(KEPT + ".new");
        try { f = new FileOutputStream(fresh); p.store(f, null); f.getFD().sync(); f.close(); f = null; if (!fresh.renameTo(there)) { there.delete(); if (!fresh.renameTo(there)) throw new IOException("not renamed"); } say("kept " + which + " " + starts); }
        catch (Throwable t) { say("choice not kept: " + t); } finally { if (f != null) try { f.close(); } catch (IOException e) { } }
    }
    /** a picture of the themes: the one made for this theme, else the common one */
    public static String file(String name) { String f = DIR + NAMES[now()] + "_" + name; return new File(f).exists() ? f : DIR + name; }
    public static void fail(String where, Throwable t) { theme = 0; say("gives up in " + where + ", the MMI's own look takes over: " + t); t.printStackTrace(); }
    static String picture(String path) {
        if (path == null || !on()) return null;
        int b = path.lastIndexOf('/'), a = b > 0 ? path.lastIndexOf('/', b - 1) : -1; if (a < 0) return null;
        String name = "_" + path.substring(a + 1, b) + "_" + path.substring(b + 1), f = DIR + NAMES[now()] + name;
        if (!new File(f).exists() && now() >= WHEEL) f = DIR + NAMES[FRONT] + name;        // the later designs share these with Front
        return new File(f).exists() ? f : null;
    }
}
