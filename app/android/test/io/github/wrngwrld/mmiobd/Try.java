package io.github.wrngwrld.mmiobd;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;

/** On a computer: Try ADAPTERPORT|demo LISTENPORT SECONDS [record]: with the recording's table at the end */
final class Try {
    public static void main(String[] a) throws Exception {
        Engine e = new Engine(); InetAddress here = InetAddress.getLoopbackAddress();
        new Bridge(e, Integer.parseInt(a[1]), () -> new Bridge.Place() { public InetAddress mmi() { return here; } public void bind(DatagramSocket s) { } }).start();
        if (a[0].equals("demo")) e.begin(new Demo());
        else { Thread t = new Thread(() -> { while (true) { try (Socket s = new Socket(here, Integer.parseInt(a[0]))) {
            Asker k = new Asker() { protected void send(byte[] b) throws IOException { s.getOutputStream().write(b); } }; e.begin(k); byte[] b = new byte[7]; int n; while ((n = s.getInputStream().read(b)) > 0) k.received(b, n); k.fail(); } catch (IOException x) { /* again */ }
            e.end(); try { Thread.sleep(500); } catch (InterruptedException x) { return; } } }); t.setDaemon(true); t.start(); }
        boolean tapes = a.length > 3; for (int i = 0; i < Integer.parseInt(a[2]); i++) { Thread.sleep(1000); if (tapes && i == 2) e.record(); Engine.Now n = e.look(); System.out.println(n.car + " mmi " + n.mmi + " can " + n.can + " " + n.values); }
        if (tapes) { Recording r = e.recorded(); System.out.println("== " + r.name(true) + "\n" + r.table() + "=="); }
        System.out.println(e.report());
    }
}
