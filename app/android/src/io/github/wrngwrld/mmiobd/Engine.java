package io.github.wrngwrld.mmiobd;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Locale;
import java.util.TreeSet;

/** Between the adapter and the MMI. As long as the MMI asks, its questions go through and the answers are read along; else the app asks by itself. */
final class Engine {
    enum Car { UNKNOWN, SILENT, ANSWERS }
    /** what the screen shows, as it is just now */
    static final class Now { Car car; boolean mmi; int can; final EnumMap<Reading, Double> values = new EnumMap<>(Reading.class), most = new EnumMap<>(Reading.class); }
    private static final class MmiAsks extends IOException { }
    private static long now() { return System.nanoTime() / 1000000L; }

    private Car car = Car.UNKNOWN; private boolean mmi, ready; private volatile boolean front = true; private Link link; private Thread work;
    private final EnumMap<Reading, Double> values = new EnumMap<>(Reading.class), most = new EnumMap<>(Reading.class); private final EnumMap<Reading, Long> heard = new EnumMap<>(Reading.class);
    private final TreeSet<Integer> can = new TreeSet<>(); private final ArrayDeque<String> log = new ArrayDeque<>(); private final long start = now(); private long silentSince = -1; private int round, quiet;

    synchronized void note(String s) { log.add(String.format(Locale.ROOT, "%7.1f  %s", (now() - start) / 1000.0, s)); while (log.size() > 600) log.remove(); }
    synchronized void begin(Link l) {
        end(); link = l; note("adapter connected");
        Thread t = new Thread(() -> { try { while (mine()) turn(); } catch (InterruptedException e) { /* ended */ } }, "engine"); t.setDaemon(true); work = t; t.start();
    }
    synchronized void end() { if (work != null) work.interrupt(); work = null; if (link != null) note("adapter gone"); link = null; ready = false; silentSince = -1; car = Car.UNKNOWN; forget(); }
    private synchronized boolean mine() { return work == Thread.currentThread(); }
    synchronized void forgetMost() { most.clear(); most.putAll(values); }
    private void forget() { values.clear(); heard.clear(); }
    /** is the app on the screen? If not, a parked car is left in peace: see rest() */
    void front(boolean f) { front = f; }
    synchronized void mmi(boolean there) { if (there == mmi) return; mmi = there; ready = false; note(there ? "MMI connected" : "MMI gone"); }
    synchronized Now look() { old(); Now n = new Now(); n.car = car; n.mmi = mmi; n.can = can.size(); n.values.putAll(values); n.most.putAll(most); return n; }

    /** a question of the MMI's: the answer as the adapter gave it */
    String pass(String q) throws IOException, InterruptedException {
        if (!Elm.allowed(q)) { note("refused: " + q.substring(0, Math.min(20, q.length()))); return "?\r"; }
        Link l; synchronized (this) { l = link; } if (l == null) throw new Link.Gone();
        String a = l.ask(q, q.equals("0100") ? 16000 : 5000); read(q, Elm.clean(a, q)); return a;
    }

    private void turn() throws InterruptedException {
        boolean m, r; synchronized (this) { old(); m = mmi; r = ready; }
        if (m) { Thread.sleep(500); return; }
        try { if (r) { silentSince = -1; ask(); } else if (!rest()) setUp(); }
        catch (MmiAsks e) { /* its turn */ }
        catch (Link.Gone e) { Thread.sleep(1000); }
        catch (IOException e) { synchronized (this) { ready = false; } note("no answer"); Thread.sleep(2000); }
    }
    /** The car does not answer and nobody looks: then only the adapter is asked for the voltage, nothing goes to the car, so that it can sleep. Over 13 V its engine runs. After ten minutes not even that */
    private boolean rest() throws IOException, InterruptedException {
        synchronized (this) { if (car != Car.SILENT || front) { silentSince = -1; return false; } if (silentSince < 0) { silentSince = now(); note("resting"); } }
        if (rested()) { Thread.sleep(5000); return true; }
        own("ATRV", 5000); synchronized (this) { Double v = values.get(Reading.VOLTAGE); if (v != null && v > 13) return false; } Thread.sleep(4000); return true;
    }
    /** parked for ten minutes, and nobody looks: the app can end its service */
    synchronized boolean rested() { return silentSince >= 0 && now() - silentSince > 600000L; }
    private String own(String q, long timeout) throws IOException, InterruptedException {
        Link l; synchronized (this) { if (mmi) throw new MmiAsks(); if (link == null || !mine()) throw new Link.Gone(); l = link; }
        String a = Elm.clean(l.ask(q, timeout), q); read(q, a); return a;
    }
    private String own(String q) throws IOException, InterruptedException { return own(q, 5000); }
    /** the car's list of what it can, from this number on; a broken answer is asked for again */
    private boolean tells(int from) throws IOException, InterruptedException { for (int i = 0; i < 3; i++) if (Elm.bytes(own("01" + Elm.hex(from)), from, 4) != null) return true; return false; }
    private void setUp() throws IOException, InterruptedException {
        note("adapter " + own("ATZ")); for (String q : new String[] { "ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0" }) own(q);
        String first = own("0100", 16000);
        if (Elm.bytes(first, 0, 4) == null) { synchronized (this) { car = Car.SILENT; forget(); } note("no car: " + first); own("ATRV"); Thread.sleep(4000); return; }
        String p = own("ATDPN"); if (p.endsWith("6")) { own("ATSH7E0"); if (!tells(0)) own("ATSH7DF"); }
        synchronized (this) { can.clear(); }
        for (int from = 0; from < 0xE0; from += 0x20) { if (!tells(from)) break; synchronized (this) { if (!can.contains(from + 0x20)) break; } }
        synchronized (this) { note("protocol " + p + ", car can " + list()); if (!mmi) ready = !can.isEmpty(); }
    }
    private void ask() throws IOException, InterruptedException {
        Reading r; synchronized (this) { Reading[] all = Arrays.stream(Reading.values()).filter(x -> x.pid < 0 || can.contains(x.pid)).toArray(Reading[]::new); r = all[++round % all.length]; }
        String a = own(r.question());
        if (r.pid >= 0) { if (Elm.bytes(a, r.pid, r.length) != null) quiet = 0; else if (++quiet >= 12) { quiet = 0; synchronized (this) { ready = false; car = Car.SILENT; forget(); } note("car silent: " + a); } }
        Thread.sleep(30);
    }
    /** what an answer says, whoever asked */
    private synchronized void read(String q, String a) {
        if (q.equals("ATRV")) { try { set(Reading.VOLTAGE, Double.parseDouble(a.replaceAll("V$", ""))); } catch (NumberFormatException e) { /* not a number */ } return; }
        if (!q.startsWith("01")) return; int p = Integer.parseInt(q.substring(2), 16);
        if (p % 0x20 == 0) { int[] b = Elm.bytes(a, p, 4); if (b != null) { car = Car.ANSWERS; for (int i = 0; i < 32; i++) if ((b[i / 8] & 0x80 >> i % 8) != 0) can.add(p + i + 1); return; } }
        for (Reading r : Reading.values()) if (r.pid == p) { int[] b = Elm.bytes(a, p, r.length); if (b != null) { car = Car.ANSWERS; set(r, r.number(b)); return; } }
        if (mmi && a.contains("UNABLE")) car = Car.SILENT;
    }
    private void set(Reading r, double v) { values.put(r, v); heard.put(r, now()); Double m = most.get(r); most.put(r, m == null ? v : Math.max(m, v)); }
    /** nothing old stays on the screen */
    private void old() { long t = now(); heard.entrySet().removeIf(e -> { if (t - e.getValue() <= 6000L) return false; values.remove(e.getKey()); return true; }); }
    private String list() { StringBuilder s = new StringBuilder(); for (int i : can) s.append(s.length() > 0 ? " " : "").append(Elm.hex(i)); return s.toString(); }
    synchronized String report() {
        StringBuilder s = new StringBuilder("MMI OBD\ncan: ").append(list()).append('\n');
        for (Reading r : Reading.values()) s.append(r).append(": ").append(text(values.get(r))).append(", max ").append(text(most.get(r))).append('\n');
        return s.append('\n').append(String.join("\n", log)).append('\n').toString();
    }
    private static String text(Double v) { return v == null ? "-" : String.format(Locale.ROOT, "%.2f", v); }
}
