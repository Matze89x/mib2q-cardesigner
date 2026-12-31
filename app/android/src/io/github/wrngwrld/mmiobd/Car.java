package io.github.wrngwrld.mmiobd;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Network;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** The script on the MMI (wifi_card/server.py): the PIN, and what the page asks of it */
final class Car {
    static final String USUAL = "10.173.189.1:49152";
    static final class Trouble extends Exception { Trouble(String s) { super(s); } }
    private final SharedPreferences kept; private final Wifi wifi; private volatile String key = "";           // the server's cookie: this app knows the PIN
    Car(Context c, Wifi wifi) { kept = c.getSharedPreferences("app", Context.MODE_PRIVATE); this.wifi = wifi; }

    /** address and port as the MMI shows them */
    String address() { return kept.getString("address", USUAL); }
    void address(String s) { String a = s.replace("http://", "").replaceAll("[/ ]", ""); kept.edit().putString("address", a.isEmpty() ? USUAL : a.contains(":") ? a : a + ":49152").apply(); }

    /** over the MMI's Wi-Fi, which has no internet: Android would send it over the mobile network */
    HttpURLConnection open(String method, String path, int timeout) throws IOException {
        URL u = new URL("http://" + address() + path); Network n = u.getHost().startsWith("10.173.189.") ? wifi.network() : null;
        HttpURLConnection c = (HttpURLConnection) (n == null ? u.openConnection() : n.openConnection(u));
        c.setRequestMethod(method); c.setInstanceFollowRedirects(false); c.setUseCaches(false); c.setConnectTimeout(8000); c.setReadTimeout(timeout); c.setRequestProperty("Accept-Encoding", "identity"); c.setRequestProperty("Cookie", key); return c;
    }
    void enter(String pin) throws Trouble {
        HttpURLConnection c = null;
        try {
            c = open("POST", "/", 8000); byte[] b = ("pin=" + pin).getBytes(StandardCharsets.US_ASCII); c.setDoOutput(true); c.setFixedLengthStreamingMode(b.length); c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream o = c.getOutputStream()) { o.write(b); }
            String cookie = c.getHeaderField("Set-Cookie"); int status = c.getResponseCode(); if (status == 303 && cookie != null) { key = cookie.split(";")[0]; return; }
            InputStream in = status < 400 ? c.getInputStream() : c.getErrorStream(); String said = in == null ? "" : new String(Site.all(in), StandardCharsets.UTF_8);
            throw new Trouble(said.contains("Too many") ? Text.of("Zu viele falsche PINs. Bitte das Skript auf dem MMI neu starten.", "Too many wrong PINs. Start the script on the MMI again.") : Text.of("Falsche PIN, bitte noch einmal.", "Wrong PIN, please try again."));
        } catch (java.net.MalformedURLException | IllegalArgumentException e) { throw new Trouble(Text.of("Das ist keine Adresse.", "This is not an address."));
        } catch (IOException e) { throw new Trouble(Text.of("Das MMI antwortet nicht. Ist das Handy im WLAN des Autos, und zeigt das MMI eine PIN?", "The MMI does not answer. Is the phone in the car's Wi-Fi, and does the MMI show a PIN?"));
        } finally { if (c != null) c.disconnect(); }
    }
}
