package io.github.wrngwrld.mmiobd;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The customizer's page out of the phone itself (Web.java), for the web view of this app only: at 127.0.0.1, and nobody gets an answer without the cookie that the web
 * view was given. What is not in the app (/original/, /look/, /install ...) goes to the car. (A web view does not hand over what a page sends, so there is no way around a server.)
 */
final class Site {
    interface Files { InputStream open(String path) throws IOException; }
    interface Saved { void file(File f); }
    private static final int FIRST = 35080, LAST = 35089;
    private static final Map<String, String> TYPES = Map.of("html", "text/html; charset=utf-8", "js", "text/javascript; charset=utf-8", "css", "text/css; charset=utf-8", "json", "application/json", "woff2", "font/woff2", "png", "image/png", "jpg", "image/jpeg", "svg", "image/svg+xml", "txt", "text/plain; charset=utf-8");
    private final Files files; private final Car car; private final File folder; private final Saved saved; private final ServerSocket server; private final ExecutorService hands = Executors.newCachedThreadPool(); final String key;

    Site(Files files, Car car, File folder, Saved saved) throws IOException {
        this.files = files; this.car = car; this.folder = folder; this.saved = saved; byte[] r = new byte[16]; new SecureRandom().nextBytes(r); StringBuilder s = new StringBuilder("mmi="); for (byte b : r) s.append(String.format(Locale.ROOT, "%02x", b)); key = s.toString();
        ServerSocket x = null; for (int p = FIRST; x == null; p++) try { ServerSocket t = new ServerSocket(); t.setReuseAddress(true); t.bind(new InetSocketAddress(InetAddress.getByAddress(new byte[] { 127, 0, 0, 1 }), p)); x = t; } catch (IOException e) { if (p == LAST) throw e; }     // the first one if possible: the page's settings belong to the port
        server = x; hands.execute(this::accept);
    }
    String origin() { return "http://127.0.0.1:" + server.getLocalPort(); }
    void stop() { try { server.close(); } catch (IOException e) { /* closed */ } hands.shutdownNow(); }
    private void accept() { while (!server.isClosed()) try { Socket s = server.accept(); hands.execute(() -> serve(s)); } catch (IOException | java.util.concurrent.RejectedExecutionException e) { /* the next one, or closed */ } }

    static byte[] all(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); copy(in, o, Long.MAX_VALUE); return o.toByteArray(); }
    /** n bytes, or all until the end */
    private static long copy(InputStream in, OutputStream out, long n) throws IOException { byte[] b = new byte[32768]; long done = 0; int k; while (done < n && (k = in.read(b, 0, (int) Math.min(b.length, n - done))) > 0) { out.write(b, 0, k); done += k; } return done; }
    private static String line(InputStream in) throws IOException { StringBuilder s = new StringBuilder(); int b; while ((b = in.read()) >= 0 && b != '\n') { if (b != '\r') s.append((char) b); if (s.length() > 16000) throw new IOException("long"); } return s.toString(); }
    private static void answer(OutputStream o, int status, String type, byte[] b) throws IOException { head(o, status, type, b.length); o.write(b); }
    private static void head(OutputStream o, int status, String type, long n) throws IOException { o.write(("HTTP/1.1 " + status + " -\r\nContent-Type: " + type + "\r\n" + (n >= 0 ? "Content-Length: " + n + "\r\n" : "") + "Cache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1)); }

    private void serve(Socket s) {
        try (Socket x = s; InputStream in = new BufferedInputStream(x.getInputStream()); OutputStream out = x.getOutputStream()) {
            x.setSoTimeout(180000); String[] q = line(in).split(" "); if (q.length < 3) return; String l, type = null, cookie = ""; long size = 0;
            while (!(l = line(in)).isEmpty()) { int c = l.indexOf(':'); if (c < 0) continue; String v = l.substring(c + 1).trim(); switch (l.substring(0, c).toLowerCase(Locale.ROOT)) { case "content-length": size = Long.parseLong(v); break; case "content-type": type = v; break; case "cookie": cookie = v; break; default: } }
            String path = q[1].split("\\?")[0];
            if (!java.util.Arrays.asList(cookie.split("; ")).contains(key)) { copy(in, new ByteArrayOutputStream(), Math.min(size, 65536)); answer(out, 404, "text/plain", new byte[0]); return; }
            int w = path.indexOf("/web/");
            if (path.startsWith("/app/save/")) save(path.substring(10), in, size, out);
            else if (w >= 0) file(URLDecoder.decode(path.substring(w + 5).replace("+", "%2B"), "UTF-8"), out);
            else toCar(q[0], path, type, in, size, out);
            out.flush();
        } catch (IOException | RuntimeException e) { /* the page has gone on */ }
    }
    private void file(String name, OutputStream out) throws IOException {
        byte[] b; try (InputStream f = name.contains("..") ? null : files.open(name)) { b = f == null ? null : all(f); } catch (IOException e) { b = null; }
        String t = TYPES.get(name.substring(name.lastIndexOf('.') + 1)); answer(out, b == null ? 404 : 200, t == null ? "application/octet-stream" : t, b == null ? new byte[0] : b);
    }
    /** what the page wants to download: it says the name and sends the file */
    private void save(String name, InputStream in, long size, OutputStream out) throws IOException {
        String n = URLDecoder.decode(name, "UTF-8").replaceAll("[^A-Za-z0-9._-]", "_"); if (n.startsWith(".")) n = "_" + n; File f = new File(folder, n); if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("folder");
        boolean whole; try (OutputStream o = new FileOutputStream(f)) { whole = copy(in, o, size) == size; } answer(out, whole ? 200 : 500, "text/plain", new byte[0]); if (whole) saved.file(f);
    }
    private void toCar(String method, String path, String type, InputStream in, long size, OutputStream out) throws IOException {
        HttpURLConnection c = null; boolean begun = false;
        try {
            c = car.open(method, path, 180000); if (type != null) c.setRequestProperty("Content-Type", type);
            if (!method.equals("GET") && !method.equals("HEAD")) { c.setDoOutput(true); c.setFixedLengthStreamingMode(size); try (OutputStream o = c.getOutputStream()) { if (copy(in, o, size) != size) throw new IOException("the page stopped"); } }
            int status = c.getResponseCode(); try (InputStream b = status < 400 ? c.getInputStream() : c.getErrorStream()) { begun = true; head(out, status, c.getContentType() == null ? "text/plain" : c.getContentType(), c.getContentLengthLong()); if (b != null) copy(b, out, Long.MAX_VALUE); }
        } catch (IOException e) { if (begun) throw e; answer(out, 502, "text/plain", "no connection".getBytes(StandardCharsets.US_ASCII)); }
        finally { if (c != null) c.disconnect(); }
    }
}
