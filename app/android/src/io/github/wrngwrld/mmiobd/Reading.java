package io.github.wrngwrld.mmiobd;

/** What the app can show. The same values and questions as in the iPhone app (Core/Elm.swift) and on the MMI's page (menus/src, OwnObd.java) */
enum Reading {
    INTAKE(0x0F, 1), COOLANT(0x05, 1), OIL(0x5C, 1), TIMING(0x0E, 1), BOOST(0x0B, 1), RPM(0x0C, 2), VOLTAGE(-1, 0);
    /** the number of the standard value (service 01), -1: the adapter tells it by itself */
    final int pid, length;
    Reading(int pid, int length) { this.pid = pid; this.length = length; }
    String question() { return pid < 0 ? "ATRV" : "01" + Elm.hex(pid); }
    /** the bytes as a number: °C, °, bar absolute, 1/min */
    double number(int[] b) {
        switch (this) { case TIMING: return b[0] / 2.0 - 64; case BOOST: return b[0] / 100.0; case RPM: return (b[0] * 256 + b[1]) / 4.0; default: return b[0] - 40; }
    }
}
