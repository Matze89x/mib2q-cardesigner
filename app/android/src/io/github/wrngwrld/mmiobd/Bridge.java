package io.github.wrngwrld.mmiobd;

import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** The adapter's place in the MMI's Wi-Fi. The MMI connects to the phone (its firewall lets that out); so that it knows where, the phone says so on a few UDP ports that the firewall lets in. */
final class Bridge {
    /** the way to the MMI, null while the phone is not in its Wi-Fi */
    interface Place { InetAddress mmi(); void bind(DatagramSocket s) throws IOException; }
    interface Find { Place place(); }
    private static final int FIRST = 49153, LAST = 49162;
    private final Engine engine; private final int port; private final Find find; private volatile ServerSocket server; private Socket client;
    Bridge(Engine engine, int port, Find find) { this.engine = engine; this.port = port; this.find = find; }

    synchronized void start() {
        if (server != null) return;
        try { ServerSocket s = new ServerSocket(); s.setReuseAddress(true); s.bind(new InetSocketAddress(port)); server = s; run("bridge", () -> accept(s)); run("call", () -> call(s)); }
        catch (IOException e) { engine.note("listener: " + e); }
    }
    synchronized void stop() { ServerSocket s = server; server = null; close(s); drop(client); }
    private static void run(String name, Runnable r) { Thread t = new Thread(r, name); t.setDaemon(true); t.start(); }
    private static void close(java.io.Closeable c) { if (c != null) try { c.close(); } catch (IOException e) { /* closed */ } }

    private void accept(ServerSocket s) {
        while (server == s) try {
            Socket c = s.accept(); InetAddress from = c.getInetAddress(); Place p = find.place();
            if (!from.isLoopbackAddress() && (p == null || !from.equals(p.mmi()))) { close(c); continue; }         // nobody but the MMI
            c.setTcpNoDelay(true); c.setKeepAlive(true); Socket was; synchronized (this) { was = client; client = c; } close(was);     // the newest counts: an MMI that has started anew leaves its old connection behind
            engine.mmi(true); run("mmi", () -> serve(c));
        } catch (IOException e) { if (server == s) try { Thread.sleep(1000); } catch (InterruptedException x) { return; } }
    }
    private void serve(Socket c) {
        try (InputStream in = c.getInputStream()) {
            StringBuilder line = new StringBuilder(); int b;
            while ((b = in.read()) >= 0) {
                if (b != '\r') { if (b > 32) line.append((char) b); if (line.length() > 200) break; continue; }
                String q = line.toString().toUpperCase(Locale.ROOT); line.setLength(0); c.getOutputStream().write((engine.pass(q) + ">").getBytes(StandardCharsets.ISO_8859_1));
            }
        } catch (IOException | InterruptedException e) { /* gone, it comes again */ }
        drop(c);
    }
    private synchronized void drop(Socket c) { close(c); if (c != null && c == client) { client = null; engine.mmi(false); } }
    private void call(ServerSocket s) {
        byte[] b = ("a4obd " + port).getBytes(StandardCharsets.US_ASCII);
        while (server == s) {
            boolean alone; synchronized (this) { alone = client == null; } Place p = alone ? find.place() : null;
            if (p != null) try (DatagramSocket u = new DatagramSocket()) { p.bind(u); for (int i = FIRST; i <= LAST; i++) u.send(new DatagramPacket(b, b.length, p.mmi(), i)); } catch (IOException e) { /* the Wi-Fi is just going */ }
            try { Thread.sleep(2000); } catch (InterruptedException e) { return; }
        }
    }
}
