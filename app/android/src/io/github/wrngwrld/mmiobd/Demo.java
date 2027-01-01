package io.github.wrngwrld.mmiobd;

import java.util.Locale;

/** An adapter that is not there, in a car that is made up: to see the app and the way to the MMI without one */
final class Demo implements Link {
    private final long t0 = System.nanoTime();
    private static String one(double v) { return Elm.hex(Math.max(0, Math.min(255, (int) v))); }
    @Override public synchronized String ask(String line, long timeout) throws InterruptedException {
        Thread.sleep(40); double t = (System.nanoTime() - t0) / 1e9;
        switch (line) {
            case "ATZ": return "ELM327 v1.5\r\r"; case "ATRV": return String.format(Locale.ROOT, "%.1fV\r\r", 14.1 + 0.1 * Math.sin(t / 5)); case "ATDPN": return "A6\r\r";
            case "0100": return "41 00 BE 3F A8 13\r\r"; case "0120": return "41 20 80 00 00 01\r\r"; case "0140": return "41 40 40 00 00 10\r\r";
            case "010F": return "41 0F " + one(71 + 9 * Math.sin(t / 7)) + "\r\r"; case "0105": return "41 05 " + one(40 + Math.min(92, 70 + t / 2)) + "\r\r"; case "015C": return "41 5C " + one(40 + Math.min(101, 64 + t / 2)) + "\r\r";
            case "010E": return "41 0E " + one(128 + 2 * (15 + 12 * Math.sin(t * 1.1))) + "\r\r"; case "010B": return "41 0B " + one(130 + 95 * Math.sin(t / 3)) + "\r\r";
            case "010C": int r = (int) (4 * (2600 + 1500 * Math.sin(t / 3))); return "41 0C " + Elm.hex(r / 256) + " " + Elm.hex(r % 256) + "\r\r";
            case "010D": return "41 0D " + one(70 + 40 * Math.sin(t / 3)) + "\r\r"; case "0110": int g = (int) (100 * (90 + 70 * Math.sin(t / 3))); return "41 10 " + Elm.hex(g / 256) + " " + Elm.hex(g % 256) + "\r\r";
            default: return line.startsWith("AT") ? "OK\r\r" : "NO DATA\r\r";
        }
    }
}
