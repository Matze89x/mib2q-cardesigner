package de.esolutions.hmi.widgets.audi.base;
import de.audi.atip.hmi.event.*;
import java.io.*;
import org.dsi.ifc.base.*;
import org.dsi.ifc.carvehiclestates.*;
import org.dsi.ifc.generalvehiclestates.*;
import org.dsi.ifc.global.*;
import org.osgi.framework.*;
import org.osgi.util.tracker.*;
/** The car's lamps as the MMI hears of them, and its speed for the turning wheel. Only listens, to values the MMI's own pages listen to as well; nothing is sent to the car.
 *  Goes wrong on its own: the lamps then stay a fixed picture, the design stays on. With a file record.txt beside the pictures, what was heard is kept in HEARD (lamps only), to see what a car sends. */
public final class OwnLights {
    /** who shows the lamps; called in the drawing thread */
    public interface View { /** left, right: 0 = off; while it flashes from 1 to STEPS = the whole row, it fills from the inside out, and -1 = dark in between */ /* on: the daytime running lights and the tail lamps with them; low, high: the beams, one of them at most */ boolean lights(boolean on, boolean low, boolean high, boolean brake, /* the reverse gear is in */ boolean back, int left, int right); }
    public static final int STEPS = 6; private static final int FILL = 180;
    private static final String HEARD = System.getProperty("own.menu.lights", "/mnt/persist/var/own_lights.txt");
    private static final int MOST = 90000, ENGINE = 60000, ON = 390, ROUND = 780, VALID = 1, AVAILABLE = 2;
    private static boolean started, waiting; private static final java.util.List views = new java.util.ArrayList();
    private static int blink; private static long since; private static boolean brake, low, high, dimmed, night, day, dayThere, dayKnown;
    private OwnLights() { }

    public static synchronized void start() {
        if (started) return; started = true; OwnTheme.now(); if (OwnTheme.silent) return;
        try {
            BundleContext c = AbstractWidget.framework.getBundleCxt();
            new Finder(c, "org.dsi.ifc.carvehiclestates.DSICarVehicleStates", new int[] { 12, 13, 15 }, new Vehicle()); new Finder(c, "org.dsi.ifc.generalvehiclestates.DSIGeneralVehicleStates", new int[] { 5, 16, 20, 22 }, new General());
            if (RECORD) instruments();
            note("start"); Thread t = new Thread("OwnLights") { public void run() { try { for (;;) { sleep(10000); write(); } } catch (InterruptedException e) { } } }; t.setDaemon(true); t.start();
        } catch (Throwable t) { OwnTheme.say("lamps: not listening, " + t); }
    }
    /** fuel and range from the instruments: once, for the page of gauges */
    private static boolean asked;
    private static void instruments() { if (asked) return; asked = true; try { new Finder(AbstractWidget.framework.getBundleCxt(), OwnGauges.KOMBI_NAME, OwnGauges.KOMBI, OwnGauges.kombi()); } catch (Throwable t) { note("no instruments: " + t); }
        try { new Finder(AbstractWidget.framework.getBundleCxt(), OwnGauges.PARK_NAME, OwnGauges.PARK, OwnGauges.park()); } catch (Throwable t) { note("no parking aid: " + t); } }
    /** the service can come late and can come again after a break. (addServiceListener with a filter does nothing in this MMI.) */
    private static final class Finder implements ServiceTrackerCustomizer {
        private final BundleContext c; private final String name; private final int[] what; private final DSIListener to;
        Finder(BundleContext c, String name, int[] what, DSIListener to) { this.c = c; this.name = name; this.what = what; this.to = to; new ServiceTracker(c, name, this).open(); }
        public Object addingService(ServiceReference r) {
            try { Object n = r.getProperty("DEVICE_INSTANCE"); if (n instanceof Integer && ((Integer) n).intValue() != 0) return null;
                Object o = c.getService(r); if (!(o instanceof DSIBase)) return null; ((DSIBase) o).setNotification(what, to); if (to instanceof Vehicle) synchronized (OwnLights.class) { vehicle = (DSIBase) o; if (driver != null) vehicle.setNotification(SPEED, ear); if (RECORD || wanted) vehicle.setNotification(ENGINES, gauges); } note("listening to " + name.substring(name.lastIndexOf('.') + 1)); return o; }
            catch (Throwable t) { OwnTheme.say("lamps: " + t); return null; }
        }
        public void modifiedService(ServiceReference r, Object o) { }
        public void removedService(ServiceReference r, Object o) { note("gone " + name); synchronized (OwnLights.class) { if (vehicle == o) vehicle = null; fast = false; } if (to instanceof Vehicle || to instanceof General) lost(); try { c.ungetService(r); } catch (Throwable t) { } }
    }
    private static synchronized void lost() { blink = 0; brake = low = high = dimmed = night = day = dayThere = dayKnown = back = false; wake(); }

    private static final class Vehicle implements DSICarVehicleStatesListener {
        private String before = "";
        public void updateDynamicVehicleInfoMidFrequentViewOptions(DynamicVehicleInfoMidFrequentViewOptions v, int ok) { try {
            if (v.daytimeRunningLightIsActive != null && v.daytimeRunningLightIsActive.state == 2) synchronized (OwnLights.class) { dayThere = true; }          // 2: the car has it
            note("can " + ok + " blink " + s(v.blinkingState) + " brake " + s(v.driverIsBraking) + " low " + s(v.lowBeamHeadlightIsActive) + " high " + s(v.highBeamHeadlightIsActive) + " fog " + s(v.fogLightFrontIsActive) + " rearfog " + s(v.fogLightRearIsActive) + " day " + s(v.daytimeRunningLightIsActive));
            } catch (Throwable t) { OwnTheme.say("lamps: " + t); } }
        public void updateDynamicVehicleInfoHighFrequentViewOptions(DynamicVehicleInfoHighFrequentViewOptions v, int ok) { try { note("can " + ok + " brakepressure " + s(v.brakePressure)); if (RECORD) OwnGauges.can(v); } catch (Throwable t) { OwnTheme.say("lamps: " + t); } }
        public void updateDynamicVehicleInfoMidFrequent(DynamicVehicleInfoMidFrequent v, int ok) { try {
            count++; if (ok != VALID || v == null) { note("not valid " + ok); return; }
            OwnGauges.mid(v);
            String now = "blink " + v.blinkingState + " brake " + b(v.driverIsBraking) + " low " + b(v.lowBeamHeadlightIsActive) + " high " + b(v.highBeamHeadlightIsActive) + " fog " + b(v.fogLightFrontIsActive) + " rearfog " + b(v.fogLightRearIsActive) + " day " + b(v.daytimeRunningLightIsActive) + " lane " + b(v.highwayBlinkingState);
            if (now.equals(before)) return; before = now; note(now);
            synchronized (OwnLights.class) { told |= v.daytimeRunningLightIsActive || v.lowBeamHeadlightIsActive || v.highBeamHeadlightIsActive; int k = v.blinkingState & 3; if (k != 0 && blink == 0) since = System.currentTimeMillis(); blink = k; brake = v.driverIsBraking; low = v.lowBeamHeadlightIsActive; high = v.highBeamHeadlightIsActive; day = v.daytimeRunningLightIsActive; dayKnown |= day || dayThere && (low || high); }
            wake(); } catch (Throwable t) { OwnTheme.say("lamps: " + t); } }
        public void asyncException(int a, String s, int c) { note("error " + a + " " + s); }
        public void updateOilLevelViewOption(CarViewOption var1, int var2) { }
        public void updateOilLevelData(OilLevelData var1, int var2) { }
        public void updateVINViewOption(CarViewOption var1, int var2) { }
        public void updateVINData(String var1, int var2) { }
        public void updateKeyViewOption(CarViewOption var1, int var2) { }
        public void updateKeyData(KeyData var1, int var2) { }
        public void updateDrvSchoolSystem(boolean var1, int var2) { }
        public void updateVehicleInfoViewOptions(VehicleInfoViewOptions var1, int var2) { }
        /** the speed; comes only while somebody wants to know (drive) */
        public void updateDynamicVehicleInfoHighFrequent(DynamicVehicleInfoHighFrequent v, int ok) { try {
            if (this == gauges) { OwnGauges.high(v, ok); return; }
            CarBCSpeed s = v == null ? null : v.vehicleSpeed; boolean is = ok == VALID && s != null && s.speedValue >= 0f && s.speedValue < 500f; if (!heardSpeed) { heardSpeed = true; note("speed comes, " + ok + (s == null ? " none" : " unit " + s.speedUnit + " state " + s.speedValueState)); }
            synchronized (OwnLights.class) { fast = is; if (is) kmh = s.speedUnit == 0 ? s.speedValue : 1.609f * s.speedValue; } go(); } catch (Throwable t) { OwnTheme.say("speed: " + t); } }
        public void updateSemiStaticVehicleDataViewOptions(SemiStaticDataViewOptions var1, int var2) { }
        public void updateSemiStaticVehicleData(SemiStaticVehicleData v, int ok) { if (this == gauges) OwnGauges.most(v, ok); }
        public void updateDynamicVehicleInfoSCR(DynamicVehicleInfoSCR var1, int var2) { }
    }
    private static final class General implements DSIGeneralVehicleStatesListener {
        public void updateDimmedHeadlight(boolean on, int ok) { note("dimmed " + b(on) + " " + ok); if (ok == VALID) { synchronized (OwnLights.class) { dimmed = on; } wake(); } }
        public void updateReverseGear(boolean on, int ok) { note("reverse " + b(on) + " " + ok); if (ok == VALID) { synchronized (OwnLights.class) { long t = System.currentTimeMillis(); if (on && !back) over(t); if (!on && back) out = t; back = on; } wake(); } }
        public void asyncException(int a, String s, int c) { note("error " + a + " " + s); }
        public void updateAirbagData(AirbagData var1, int var2) { }
        public void updateTankInfo(TankInfo var1, int var2) { }
        public void updateAcousticParkingSystem(boolean var1, int var2) { }
        public void updateVehicleStandstill(boolean on, int ok) { if (ok == VALID) { synchronized (OwnLights.class) { rolls = !on; } go(); } }
        public void updateCarVelocityThreshold(boolean var1, int var2) { }
        public void updateTVVelocityThreshold(boolean var1, int var2) { }
        public void updateHDDVelocityThreshold(boolean var1, int var2) { }
        public void updateBrowserSlideShowVelocityThreshold(boolean var1, int var2) { }
        public void updateBrowserBordBookVelocityThreshold(boolean var1, int var2) { }
        public void updateBrowserTravelAgentVelocityThreshold(boolean var1, int var2) { }
        public void updateBrowserWebVelocityThreshold(boolean var1, int var2) { }
        public void updateBWSVelocityThreshold(boolean var1, int var2) { }
        public void updateRadiotextVelocityThreshold(boolean var1, int var2) { }
        /** the display's night design, which the map follows, too. Some cars (a real A4) tell brakes and indicators but never their headlights: there it stands for the low beams */
        public void updateDisplayDayNightDesign(boolean on, int ok) { note("night " + b(on) + " " + ok); if (ok == VALID) { synchronized (OwnLights.class) { night = on; } wake(); } }
        public void updateBTBondingVelocityThreshold(boolean var1, int var2) { }
        public void updateMessagingVelocityThreshold(boolean var1, int var2) { }
        public void updateDestinationInputVelocityThreshold(boolean var1, int var2) { }
        public void updateDSSSViewOption(CarViewOption var1, int var2) { }
        public void updateServiceKeyData(byte[] var1, int var2) { }
        public void updateServiceKeyViewOption(CarViewOption var1, int var2) { }
        public void updatePersonalizationStatus(boolean var1, int var2, int var3) { }
        public void updateTLOViewOptions(TLOViewOptions var1, int var2) { }
        public void updateEmergencyAssistVolLowering(int var1, int var2) { }
        public void updateParkingBrake(boolean var1, int var2) { }
        public void updateAppConnectTrigger(int var1, int var2) { }
        public void updateSTPState(int var1, int var2) { }
        public void updateAutomaticGearShiftTransMode(int var1, int var2) { }
    }
    private static String s(CarViewOption o) { return o == null ? "-" : o.state + "/" + o.reason; }
    private static int b(boolean x) { return x ? 1 : 0; }

    // ---- the speed, for whoever turns a wheel with it; the MMI sends it often, so only while that is on the screen
    /** drive: called in the drawing thread when the car starts to move */
    public interface Driver { void drive(); }
    private static final int SPEED = 14; private static final int[] ENGINES = { SPEED, 17 }; private static final Vehicle ear = new Vehicle(), /* the engine's values, for OwnGauges */ gauges = new Vehicle(); private static boolean wanted;
    /** the page of gauges was opened: from now on its values come (in the test versions they always do) */
    static synchronized void gauges() { if (wanted) return; wanted = true; instruments(); if (!RECORD && vehicle != null) try { vehicle.setNotification(ENGINES, gauges); } catch (RuntimeException t) { OwnTheme.say("gauges: " + t); } }
    private static DSIBase vehicle; private static Driver driver; private static float kmh; private static boolean fast, rolls, back, heardSpeed, going;
    public static void listen(Driver d) { synchronized (OwnLights.class) { if (driver == d) return; boolean was = driver != null; driver = d; if (!was && vehicle != null) try { vehicle.setNotification(SPEED, ear); } catch (RuntimeException t) { OwnTheme.say("speed: " + t); } } }
    public static void deaf(Driver d) { synchronized (OwnLights.class) { if (driver != d) return; driver = null; fast = false; if (vehicle != null) try { vehicle.clearNotification(SPEED, ear); } catch (RuntimeException t) { OwnTheme.say("speed: " + t); } } }
    /** km/h. A car that only tells whether it stands counts as slow while it does not */
    public static synchronized float speed() { return fast ? (kmh < .5f ? 0f : kmh) : rolls ? 20f : 0f; }
    /** the reverse gear is in */
    public static synchronized boolean back() { return back; }
    /** The camera or the parking aid comes over the screen with the reverse gear, a moment before the gear is told or after it, and stays on for a while. A page that is left calls left(), and
     *  asks when it is there again: was it only covered by them? Whoever drives on for longer than STAY has been somewhere else since */
    private static final long STAY = 60000L; private static long left, out; private static boolean covered;
    public static synchronized void left() { left = System.currentTimeMillis(); covered = back || parks; }
    /** one of them has come just after a page was left: it is what covers it */
    private static void over(long t) { if (left != 0L && Math.abs(t - left) <= 3000L) covered = true; }
    /** the parking aid or the camera is on the screen, also with their button and without the reverse gear */
    private static boolean parks;
    static synchronized void parks(boolean on) { if (on == parks) return; long t = System.currentTimeMillis(); if (on) over(t); else out = t; parks = on; }
    public static synchronized boolean covered() { boolean was = covered && (back || parks || Math.abs(System.currentTimeMillis() - out) <= STAY); covered = false; left = 0L; return was; }
    private static synchronized void go() {
        if (driver == null || going || speed() <= 0f) return; EventDispatcher d = AbstractWidget.framework.getHMIService().getEventDispatcher(); if (d == null) return;
        going = true; try { d.postEvent(new RunnableEvent(new Runnable() { public void run() { Driver to; synchronized (OwnLights.class) { going = false; to = driver; } if (to != null) to.drive(); } })); } catch (RuntimeException t) { going = false; throw t; }
    }

    // ---- showing
    public static void show(View v) { synchronized (OwnLights.class) { if (views.contains(v)) return; views.add(v); } wake(); }
    public static synchronized void hide(View v) { views.remove(v); }
    /** asks the drawing thread for one look at the lamps; one at a time */
    private static void wake() { post(0L); }
    private static synchronized void post(long in) {
        if (views.isEmpty() || waiting) return; EventDispatcher d = AbstractWidget.framework.getHMIService().getEventDispatcher(); if (d == null) return;
        RunnableEvent e = new RunnableEvent(new Runnable() { public void run() { synchronized (OwnLights.class) { waiting = false; } look(); } });
        waiting = true; try { if (in > 0L) d.postEvent(e, in); else d.postEvent(e); } catch (RuntimeException t) { waiting = false; throw t; }
    }
    private static void look() {
        View[] all; synchronized (OwnLights.class) { all = (View[]) views.toArray(new View[views.size()]); } boolean on, l, h, b, r, seen = false; int k, step; long next;
        // a car that reports every flash and one that only says "indicating" look the same: a flash begins when the value comes and never lasts longer than ON
        synchronized (OwnLights.class) { k = blink; long at = k == 0 ? 0L : Math.max(0L, System.currentTimeMillis() - since) % ROUND; step = k == 0 || at >= ON ? 0 : at >= FILL ? STEPS : 1 + (int) (at * (STEPS - 1) / FILL); next = step == 0 ? ROUND - at : step == STEPS ? ON - at : (long) step * FILL / (STEPS - 1) + 1 - at; b = brake; r = back; h = high; l = !h && (low || dimmed || night && !told); on = h || l || day || night || !dayKnown; /* "off" counts only from a car that has said "on" before, or that says it has this lamp and has told of its headlights (a real S3: all off with the light switch at 0): a real A4 never tells. night: the parking lights */ }
        for (int i = 0; i < all.length; i++) try { seen |= all[i].lights(on, l, h, b, r, (k & 1) == 0 ? 0 : step == 0 ? -1 : step, (k & 2) == 0 ? 0 : step == 0 ? -1 : step); } catch (Throwable x) { OwnTheme.say("lamps: " + x); hide(all[i]); }
        if (seen && k != 0) post(Math.max(10L, next));
    }

    /** the car has said of a light in front that it is on */ private static boolean told;

    // ---- what was heard
    private static final StringBuffer heard = new StringBuffer(); private static final long T0 = System.currentTimeMillis(); private static long size = -1; private static int count, noted;
    static final boolean RECORD = new File(OwnTheme.DIR + "record.txt").exists();
    private static void note(String s) { if (RECORD) synchronized (heard) { if (heard.length() < 8000) heard.append(System.currentTimeMillis() - T0).append(' ').append(s).append('\n'); } }
    /** the engine's values leave room for the lamps */
    static void engine(String s) { if (size < ENGINE) note(s); }
    static void always(String s) { note(s); }
    /** at most every ten seconds, only if there is something new, and never more than MOST bytes in all */
    private static void write() {
        String s; synchronized (heard) { if (!RECORD || heard.length() == 0 || size > MOST) return; if (count != noted) { heard.append(System.currentTimeMillis() - T0).append(" messages ").append(count).append('\n'); noted = count; } s = heard.toString(); heard.setLength(0); }
        FileOutputStream f = null; try { File there = new File(HEARD); size = there.length(); if (size > MOST) return; f = new FileOutputStream(HEARD, true); f.write(s.getBytes()); size += s.length(); }
        catch (Throwable t) { size = MOST + 1; OwnTheme.say("lamps: not kept, " + t); } finally { if (f != null) try { f.close(); } catch (IOException e) { } }
    }
}
