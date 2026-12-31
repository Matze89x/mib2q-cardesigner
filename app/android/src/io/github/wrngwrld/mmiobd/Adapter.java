package io.github.wrngwrld.mmiobd;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothSocket;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** The OBD adapter over Bluetooth LE, or over the classic one with a serial port. Tried order: the one of last time, then the first that is called like one (LE at once, the classic ones after six seconds), else the person chooses. Everything but ask() on the main thread */
@SuppressLint("MissingPermission") final class Adapter extends Asker {
    enum State { OFF, AGAIN, SEARCHING, CONNECTING, CONNECTED }
    interface Changed { void now(boolean there); }
    private static final String KEPT = "adapter"; private static final String[] NAMES = { "vlink", "obd", "icar", "elm", "veepeak", "vgate" };
    /** services of adapters: Vgate iCar Pro and vLinker, then the usual ones of others */
    private static final List<UUID> SERVICES = Arrays.asList(UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2"), of("18f0"), of("fff0"), of("ffe0"));
    private static final UUID TELL = of("2902"), SERIAL = of("1101");
    private static UUID of(String s) { return UUID.fromString("0000" + s + "-0000-1000-8000-00805f9b34fb"); }

    private final Context context; private final Engine engine; private final SharedPreferences kept; private final Handler main = new Handler(Looper.getMainLooper()); private final BluetoothAdapter radio; private final Changed changed;
    State state = State.OFF; String name = ""; final LinkedHashMap<String, String> found = new LinkedHashMap<>();
    /** of those found: the ones with classic Bluetooth, and the ones that did not answer in this search */
    private final Set<String> classic = new HashSet<>(), tried = new HashSet<>(); private volatile BluetoothSocket socket;
    private BluetoothGatt gatt; private volatile BluetoothGattCharacteristic write; private BluetoothGattCharacteristic notify; private boolean scanning, on; private int tries;

    Adapter(Context c, Engine e, SharedPreferences p, Changed ch) { context = c; engine = e; kept = p; changed = ch; BluetoothManager m = c.getSystemService(BluetoothManager.class); radio = m == null ? null : m.getAdapter(); }
    private final BroadcastReceiver power = new BroadcastReceiver() { @SuppressWarnings("deprecation") @Override public void onReceive(Context c, Intent i) {
        if (BluetoothDevice.ACTION_FOUND.equals(i.getAction())) { BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE); if (d != null) old(d, i.getStringExtra(BluetoothDevice.EXTRA_NAME)); return; }
        int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0); if (s == BluetoothAdapter.STATE_ON) look(); else if (s == BluetoothAdapter.STATE_TURNING_OFF || s == BluetoothAdapter.STATE_OFF) { scanning = false; lost(); state = State.OFF; } } };
    /** only with the permissions */
    void start() { if (!on) { on = true; IntentFilter f = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED); f.addAction(BluetoothDevice.ACTION_FOUND); context.registerReceiver(power, f); } look(); }
    void stop() { if (on) { on = false; context.unregisterReceiver(power); } main.removeCallbacksAndMessages(null); quiet(); lost(); }
    void forget() { kept.edit().remove(KEPT).remove("classic").apply(); tried.clear(); since = -1; lost(); look(); }
    void choose(String address) { if (state != State.SEARCHING) return; BluetoothDevice d = radio.getRemoteDevice(address); if (classic.contains(address)) serial(d, found.get(address)); else connect(d, found.get(address)); }

    private void look() {
        if (!on || radio == null || !radio.isEnabled() || state == State.CONNECTED || state == State.CONNECTING) return;
        String k = kept.getString(KEPT, null);
        // one that the phone still knows: comes about as soon as it is near. After a restart of the phone it has to be seen first
        if (k != null) { BluetoothDevice d = radio.getRemoteDevice(k); if (kept.getBoolean("classic", false)) { serial(d, kept.getString("name", "OBD")); return; } if (d.getType() != BluetoothDevice.DEVICE_TYPE_UNKNOWN) { connect(d, kept.getString("name", "OBD")); return; } }
        found.clear(); classic.clear(); if (scanning || radio.getBluetoothLeScanner() == null) return; scanning = true; state = State.SEARCHING; since = -1;
        radio.getBluetoothLeScanner().startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scan);
        for (BluetoothDevice d : radio.getBondedDevices()) old(d, null); radio.startDiscovery(); main.removeCallbacks(first); main.postDelayed(first, 6000);
    }
    private void quiet() { if (scanning && radio.isEnabled() && radio.getBluetoothLeScanner() != null) radio.getBluetoothLeScanner().stopScan(scan); scanning = false; main.removeCallbacks(first); if (on && radio.isEnabled()) radio.cancelDiscovery(); }
    private final ScanCallback scan = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult r) { main.post(() -> seen(r)); }
        @Override public void onScanFailed(int e) { main.post(() -> { engine.note("bluetooth: scan failed " + e); scanning = false; state = State.AGAIN; main.postDelayed(Adapter.this::look, 10000); }); }
    };
    private void seen(ScanResult r) {
        if (state != State.SEARCHING) return; BluetoothDevice d = r.getDevice(); String n = d.getName(); if (n == null && r.getScanRecord() != null) n = r.getScanRecord().getDeviceName();
        if (n == null || found.containsKey(d.getAddress()) && !classic.remove(d.getAddress())) return; String k = kept.getString(KEPT, null), low = n.toLowerCase(Locale.ROOT);
        if (d.getAddress().equals(k)) { connect(d, n); return; }
        if (k == null) for (String s : NAMES) if (low.contains(s)) { connect(d, n); return; }
        found.put(d.getAddress(), n);
    }
    // ---- classic Bluetooth
    /** one that is paired already or was found near */
    private void old(BluetoothDevice d, String named) {
        String n = d.getName() != null ? d.getName() : named; if (state != State.SEARCHING || n == null || d.getType() != BluetoothDevice.DEVICE_TYPE_CLASSIC && d.getType() != BluetoothDevice.DEVICE_TYPE_DUAL || found.containsKey(d.getAddress())) return;
        found.put(d.getAddress(), n); classic.add(d.getAddress());
    }
    /** no LE adapter so far: a classic one that is called like one, each once in a search */
    private final Runnable first = new Runnable() { @Override public void run() {
        if (state != State.SEARCHING || kept.getString(KEPT, null) != null) return;
        for (String a : classic) { String low = found.get(a).toLowerCase(Locale.ROOT); if (!tried.contains(a)) for (String s : NAMES) if (low.contains(s)) { serial(radio.getRemoteDevice(a), found.get(a)); return; } }
        if (!radio.isDiscovering()) radio.startDiscovery(); main.postDelayed(this, 6000);
    } };
    /** waiting for one for more than ten seconds: another may be plugged in by now */
    private long since = -1;
    boolean waits() { long t = android.os.SystemClock.elapsedRealtime(); if (since < 0) since = t; return t - since > 10000; }
    /** a classic one for the first time: Android may ask for its PIN */
    boolean pairing() { return state == State.CONNECTING && socket != null && !kept.getBoolean("classic", false); }
    private void serial(BluetoothDevice d, String n) {
        quiet(); name = n; state = State.CONNECTING; tried.add(d.getAddress());
        try { BluetoothSocket s = d.createRfcommSocketToServiceRecord(SERIAL); socket = s; Thread t = new Thread(() -> read(s, d), "serial"); t.setDaemon(true); t.start(); } catch (IOException e) { again("no serial port: " + e.getMessage()); }
    }
    private void read(BluetoothSocket s, BluetoothDevice d) {
        String why = "disconnected";
        try {
            s.connect(); main.post(() -> { if (s != socket) return; engine.note("bluetooth: " + name + ", classic"); state = State.CONNECTED; kept.edit().putString(KEPT, d.getAddress()).putString("name", name).putBoolean("classic", true).apply(); changed.now(true); });
            byte[] b = new byte[256]; int n; while ((n = s.getInputStream().read(b)) > 0) received(b, n);
        } catch (IOException e) { why = "classic, " + e.getMessage(); }
        String w = why; main.post(() -> { if (s == socket) again(w); });
    }

    private void connect(BluetoothDevice d, String n) {
        quiet(); name = n == null ? "OBD" : n; state = State.CONNECTING; boolean known = d.getAddress().equals(kept.getString(KEPT, null));
        // the first time at once, with an end after 30 s; later it waits until the adapter is there
        gatt = d.connectGatt(context, known && tries > 0, calls, BluetoothDevice.TRANSPORT_LE); tries++;
    }
    private void lost() {
        boolean was = state == State.CONNECTED; fail(); write = null; notify = null; if (gatt != null) { gatt.disconnect(); gatt.close(); gatt = null; } if (state == State.CONNECTED) since = -1; BluetoothSocket s = socket; socket = null; if (s != null) try { s.close(); } catch (IOException e) { /* closed */ } if (!scanning) state = radio != null && radio.isEnabled() ? State.AGAIN : State.OFF; if (was) { tries = 0; changed.now(false); }
    }
    private void again(String why) { engine.note("bluetooth: " + why); lost(); main.postDelayed(this::look, 1000); }

    private final BluetoothGattCallback calls = new BluetoothGattCallback() {
        private void run(BluetoothGatt g, Runnable r) { main.post(() -> { if (g == gatt) r.run(); }); }
        @Override public void onConnectionStateChange(BluetoothGatt g, int status, int now) {
            run(g, () -> { if (now == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) { engine.note("bluetooth: " + name); g.discoverServices(); } else if (now == BluetoothProfile.STATE_DISCONNECTED) again("disconnected " + status); });
        }
        @Override public void onServicesDiscovered(BluetoothGatt g, int status) { run(g, () -> talk(g)); }
        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
            run(g, () -> { if (status != BluetoothGatt.GATT_SUCCESS) { again("no notifications " + status); return; } if (state == State.CONNECTED) return;
                state = State.CONNECTED; kept.edit().putString(KEPT, g.getDevice().getAddress()).putString("name", name).putBoolean("classic", false).apply(); changed.now(true); });
        }
        @SuppressWarnings("deprecation") @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) { if (android.os.Build.VERSION.SDK_INT < 33) { byte[] b = c.getValue(); if (b != null) received(b, b.length); } }
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] b) { received(b, b.length); }
    };
    private static int rank(BluetoothGattService s) { int i = SERVICES.indexOf(s.getUuid()); return i < 0 ? 99 : i; }
    private static BluetoothGattCharacteristic with(BluetoothGattService s, int what) { for (BluetoothGattCharacteristic c : s.getCharacteristics()) if ((c.getProperties() & what) != 0) return c; return null; }
    @SuppressWarnings("deprecation") private void talk(BluetoothGatt g) {
        if (notify != null) return; List<BluetoothGattService> all = new ArrayList<>(g.getServices()); all.sort((a, b) -> rank(a) - rank(b)); StringBuilder s = new StringBuilder("services"); for (BluetoothGattService x : all) s.append(' ').append(x.getUuid()); engine.note(s.toString());
        for (BluetoothGattService x : all) {
            BluetoothGattCharacteristic n = with(x, BluetoothGattCharacteristic.PROPERTY_NOTIFY | BluetoothGattCharacteristic.PROPERTY_INDICATE), w = with(x, BluetoothGattCharacteristic.PROPERTY_WRITE | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE); if (n == null || w == null) continue;
            BluetoothGattDescriptor d = n.getDescriptor(TELL); if (d == null) continue;
            w.setWriteType((w.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ? BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT : BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
            engine.note("talks over " + x.getUuid() + ": " + n.getUuid() + " / " + w.getUuid()); notify = n; write = w; g.setCharacteristicNotification(n, true);
            d.setValue((n.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE); if (!g.writeDescriptor(d)) again("notifications refused"); return;
        }
        kept.edit().remove(KEPT).apply(); again("not an OBD adapter");
    }
    /** a question is never longer than the 20 bytes that always go through at once */
    @SuppressWarnings("deprecation") @Override protected void send(byte[] b) throws IOException, InterruptedException {
        BluetoothSocket s = socket; if (s != null) { s.getOutputStream().write(b); return; }
        for (int i = 0; i < 30; i++) { BluetoothGatt g = gatt; BluetoothGattCharacteristic w = write; if (g == null || w == null) throw new Gone(); w.setValue(b); if (g.writeCharacteristic(w)) return; Thread.sleep(20); }      // the one before is still on its way
        throw new IOException("bluetooth busy");
    }
}
