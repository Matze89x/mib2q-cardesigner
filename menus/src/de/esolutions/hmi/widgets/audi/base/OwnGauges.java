package de.esolutions.hmi.widgets.audi.base;
import java.lang.reflect.*;
import org.dsi.ifc.base.*;
import org.dsi.ifc.carkombi.*;
import org.dsi.ifc.carvehiclestates.*;
import org.dsi.ifc.global.*;
/** Test versions only: which of the engine's values (boost, power, torque, g-forces, temperatures) a car gives the MMI, for a page of gauges. Only listens; writes from .. to
 *  within five seconds into the lamps' record, and shows nothing. The speed is left out on purpose: nobody needs to pass that on. */
final class OwnGauges {
    private static final String[] NAMES = { "rpm", "boost%", "boostabs", "power", "torque", "along", "across", "pedal", "powermeter", "gear", "gearboxoil", "oil", "coolant" };
    private static final int GEAR = 9, GEARBOX = 10, OIL = 11, WATER = 12, EVERY = 5000;
    private static final float[] lo = new float[NAMES.length], hi = new float[NAMES.length], now = new float[NAMES.length]; private static final boolean[] has = new boolean[NAMES.length];
    private static int n, state; private static long next; private static String before = "";
    private OwnGauges() { }

    static synchronized void high(DynamicVehicleInfoHighFrequent v, int ok) {
        n++; state = ok; if (v != null) { float[] a = { v.engineSpeed, v.relChargingAirPressure, v.absChargingAirPressure, v.currentOutputPower, v.currentTorque, v.longitudinalAcceleration, v.lateralAcceleration, v.acceleratorPosition, v.powermeter }; for (int i = 0; i < a.length; i++) put(i, a[i]); }
        line();
    }
    static synchronized void mid(DynamicVehicleInfoMidFrequent v) { put(GEAR, v.currentGear); put(GEARBOX, v.gearboxOilTemperature); }
    private static void put(int i, float x) { if (!has[i]) { has[i] = true; lo[i] = hi[i] = x; } now[i] = x; lo[i] = Math.min(lo[i], x); hi[i] = Math.max(hi[i], x); }
    private static void line() {
        long t = System.currentTimeMillis(); if (t < next && next - t <= EVERY) return; next = t + EVERY;
        StringBuffer s = new StringBuffer(); for (int i = 0; i < NAMES.length; i++) if (has[i]) { s.append(' ').append(NAMES[i]).append(' ').append(text(lo[i])); if (hi[i] != lo[i]) s.append("..").append(text(hi[i])); lo[i] = hi[i] = now[i]; }
        String a = s.toString(); if (!a.equals(before)) OwnLights.engine("engine " + state + " x" + n + a); before = a; n = 0;
    }
    private static String text(float x) { return x == (int) x ? "" + (int) x : "" + Math.round(x * 100f) / 100f; }

    static void can(DynamicVehicleInfoHighFrequentViewOptions v) { OwnLights.engine("engine can rpm " + s(v.engineSpeed) + " boost% " + s(v.relChargingAirPressure) + " boostabs " + s(v.absChargingAirPressure) + " power " + s(v.currentOutputPower) + " torque " + s(v.currentTorque) + " along " + s(v.longitudinalAcceleration) + " across " + s(v.lateralAcceleration) + " pedal " + s(v.acceleratorPosition) + " powermeter " + s(v.powermeter)); }
    static void most(SemiStaticVehicleData v, int ok) { OwnLights.engine("engine most " + ok + (v == null ? " none" : " boost " + v.maxChargingAirPressure + " power " + v.maxOutputPower + " torque " + v.maxTorque + " size " + v.engineDisplacement)); }
    private static String s(CarViewOption o) { return o == null ? "-" : o.state + "/" + o.reason; }

    /** the instruments' temperatures. Their listener has more than a hundred methods, two of them matter */
    static final int[] KOMBI = { 63, 64 }; static final String KOMBI_NAME = "org.dsi.ifc.carkombi.DSICarKombi";
    static DSIListener kombi() {
        return (DSIListener) Proxy.newProxyInstance(DSICarKombiListener.class.getClassLoader(), new Class[] { DSICarKombiListener.class }, new InvocationHandler() {
            public Object invoke(Object me, Method m, Object[] a) {
                String w = m.getName(); if (w.equals("equals")) return me == a[0] ? Boolean.TRUE : Boolean.FALSE; if (w.equals("hashCode")) return new Integer(System.identityHashCode(me)); if (w.equals("toString")) return "OwnGauges";
                try { int i = w.equals("updateBCOilTemperatureValue") ? OIL : w.equals("updateBCCoolantTemperature") ? WATER : -1;
                    if (i >= 0) { CarBCTemperature t = (CarBCTemperature) a[0]; if (t != null) synchronized (OwnGauges.class) { if (!has[i]) OwnLights.engine("engine " + NAMES[i] + " comes, " + a[1] + " " + t); put(i, t.temperatureValue); } } }
                catch (Throwable t) { OwnTheme.say("gauges: " + t); } return null;
            }
        });
    }
}
