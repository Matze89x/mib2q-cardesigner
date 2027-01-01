package io.github.wrngwrld.mmiobd;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/** Holds everything together and goes on while another app is on the screen. Ends by itself when the car is parked or no adapter comes for ten minutes */
public final class ObdService extends Service {
    final class Here extends Binder { ObdService service() { return ObdService.this; } }
    private static final long IDLE = 600000L;
    final Engine engine = new Engine(); Adapter adapter; private Wifi wifi; private Bridge bridge; private PowerManager.WakeLock awake; boolean demo, begun; private boolean front; private long alone; private final Handler main = new Handler(Looper.getMainLooper());

    @Override public void onCreate() {
        SharedPreferences p = getSharedPreferences("app", MODE_PRIVATE); adapter = new Adapter(this, engine, p, there -> { if (demo) return; if (there) engine.begin(adapter); else engine.end(); });
        wifi = new Wifi(this); wifi.start(); bridge = new Bridge(engine, 35000, wifi); awake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mmiobd:mmi"); awake.setReferenceCounted(false); alone = System.nanoTime(); main.post(tick);
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("run", Text.of("Verbindung", "Connection"), NotificationManager.IMPORTANCE_LOW));
    }
    @Override public IBinder onBind(Intent i) { return new Here(); }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "end".equals(i.getAction())) { end(); return START_NOT_STICKY; }
        Notification n = new Notification.Builder(this, "run").setSmallIcon(R.drawable.note).setContentTitle("MMI").setContentText(Text.of("Liest die Motorwerte", "Reads the engine's values")).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
            .addAction(new Notification.Action.Builder(null, Text.of("Beenden", "Stop"), PendingIntent.getService(this, 1, new Intent(this, ObdService.class).setAction("end"), PendingIntent.FLAG_IMMUTABLE)).build()).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE); else startForeground(1, n); return START_NOT_STICKY;
    }
    /** from the screen, which has the permissions by now */
    void begin(Context c, boolean bluetooth) { c.startForegroundService(new Intent(c, ObdService.class)); begun = true; bridge.start(); if (bluetooth && !demo) adapter.start(); }
    private void end() { keep(); begun = false; demo = false; adapter.stop(); engine.end(); bridge.stop(); if (awake.isHeld()) awake.release(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }
    /** ends the recording and keeps it as the last one; "": kept or nothing there, else what went wrong */
    String keep() { Recording t = engine.recorded(); if (t == null) return ""; if (t.empty()) return Text.of("Es kamen keine Werte", "No values came"); try { Files.keep(this, t.name(demo), t.table()); return ""; } catch (java.io.IOException e) { return String.valueOf(e.getMessage()); } }
    void demo(boolean d) { if (d == demo) return; keep(); demo = d; engine.end(); if (d) engine.begin(new Demo()); else if (adapter.state == Adapter.State.CONNECTED) engine.begin(adapter); }
    void front(boolean f) { front = f; engine.front(f); alone = System.nanoTime(); }
    private final Runnable tick = new Runnable() { @Override public void run() {
        Engine.Now n = engine.look(); if (n.records > Recording.MOST) keep(); if (n.mmi || n.records >= 0) { if (!awake.isHeld()) awake.acquire(4 * 3600000L); } else if (awake.isHeld()) awake.release();
        if (front || n.mmi || adapter.state == Adapter.State.CONNECTED) alone = System.nanoTime();
        if (begun && !front && (engine.rested() || System.nanoTime() - alone > IDLE * 1000000L)) end();
        main.postDelayed(this, 2000);
    } };
    @Override public void onDestroy() { main.removeCallbacksAndMessages(null); keep(); adapter.stop(); engine.end(); bridge.stop(); wifi.stop(); if (awake.isHeld()) awake.release(); }
}
