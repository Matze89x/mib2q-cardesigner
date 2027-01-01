package io.github.wrngwrld.mmiobd;

/** What the app can show. The same values and questions as in the iPhone app (Core/Elm.swift) and on the MMI's page (menus/src, OwnObd.java) */
enum Reading {
    INTAKE(0x0F, 1), COOLANT(0x05, 1), OIL(0x5C, 1), TIMING(0x0E, 1), BOOST(0x0B, 1), RPM(0x0C, 2), VOLTAGE(-1, 0), TORQUE(0x62, 1), CHARGE_AIR(0x77, 3),
    /** these are only asked for while a recording runs, and not shown. Engines without an air mass meter (an S3) tell how full their cylinders are: 100 % is 1.184 g of air for a litre */
    SPEED(0x0D, 1), AIR(0x10, 2), FILL(0x43, 2);
    boolean recorded() { return this == SPEED || this == AIR || this == FILL; }
    int digits() { return this == BOOST ? 2 : this == TIMING || this == VOLTAGE || this == AIR ? 1 : 0; }
    /** the number of the standard value (service 01), -1: the adapter tells it by itself */
    final int pid, length;
    Reading(int pid, int length) { this.pid = pid; this.length = length; }
    String question() { return pid < 0 ? "ATRV" : "01" + Elm.hex(pid); }
    /** the bytes as a number: °C, °, bar absolute, 1/min; the torque in % of what the engine says is its most. Charge air: behind the cooler, if that is told */
    double number(int[] b) {
        switch (this) { case TIMING: return b[0] / 2.0 - 64; case BOOST: return b[0] / 100.0; case RPM: return (b[0] * 256 + b[1]) / 4.0; case TORQUE: return b[0] - 125; case SPEED: return b[0]; case AIR: return (b[0] * 256 + b[1]) / 100.0; case FILL: return (b[0] * 256 + b[1]) * 100 / 255.0; case CHARGE_AIR: return b[(b[0] & 2) != 0 ? 2 : 1] - 40; default: return b[0] - 40; }
    }
}
