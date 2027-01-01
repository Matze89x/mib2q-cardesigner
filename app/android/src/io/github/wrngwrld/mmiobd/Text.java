package io.github.wrngwrld.mmiobd;

import java.util.Locale;

/** German or English, as the MMI's menus */
final class Text {
    private static boolean de() { return Locale.getDefault().getLanguage().equals("de"); }
    static String of(String de, String en) { return de() ? de : en; }
    static String name(Reading r) {
        switch (r) { case INTAKE: return of("Ansaugluft", "Intake air"); case COOLANT: return of("Kühlmittel", "Coolant"); case OIL: return of("Motoröl", "Engine oil"); case TIMING: return of("Zündwinkel", "Ignition timing");
            case BOOST: return of("Saugrohrdruck", "Manifold pressure"); case RPM: return of("Drehzahl", "Engine speed"); case TORQUE: return of("Drehmoment", "Torque"); case CHARGE_AIR: return of("Ladeluft", "Charge air"); case SPEED: return of("Geschwindigkeit", "Speed"); case AIR: return of("Luftmasse", "Air mass"); case FILL: return of("Zylinderfüllung", "Cylinder filling"); default: return of("Bordspannung", "Voltage"); }
    }
    static String unit(Reading r) { switch (r) { case TIMING: return "°"; case BOOST: return "bar abs."; case RPM: return of("/min", "rpm"); case VOLTAGE: return "V"; case TORQUE: return "Nm"; case SPEED: return "km/h"; case AIR: return "g/s"; case FILL: return "%"; default: return "°C"; } }
    static String number(Reading r, Double v) { return v == null ? "–" : String.format(de() ? Locale.GERMAN : Locale.ENGLISH, "%." + r.digits() + "f", v); }
}
