package io.github.wrngwrld.mmiobd;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** One question at a time: collects the adapter's bytes until ">" */
abstract class Asker implements Link {
    private final Object turn = new Object(), lock = new Object(); private final StringBuilder text = new StringBuilder(); private boolean waiting, gone; private String answer;
    /** the bytes to the adapter */
    protected abstract void send(byte[] b) throws IOException, InterruptedException;
    @Override public String ask(String line, long timeout) throws IOException, InterruptedException {
        synchronized (turn) {
            synchronized (lock) { text.setLength(0); answer = null; gone = false; waiting = true; }
            try {
                send((line + "\r").getBytes(StandardCharsets.US_ASCII)); long end = System.nanoTime() + timeout * 1000000L;
                synchronized (lock) {
                    while (answer == null) { if (gone) throw new Gone(); long left = (end - System.nanoTime()) / 1000000L; if (left <= 0) throw new IOException("no answer"); lock.wait(left); }
                    return answer;
                }
            } finally { synchronized (lock) { waiting = false; } }
        }
    }
    void received(byte[] b, int n) {
        synchronized (lock) {
            if (!waiting || answer != null) return;                 // an answer that came too late
            text.append(new String(b, 0, n, StandardCharsets.ISO_8859_1)); int end = text.indexOf(">");
            if (end >= 0) answer = text.substring(0, end); else if (text.length() > 2000) gone = true; else return;
            lock.notifyAll();
        }
    }
    void fail() { synchronized (lock) { gone = true; lock.notifyAll(); } }
}
