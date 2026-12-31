# MMI OBD, the app for iPhone and Android

Engine values that the MMI does not hear of (intake air, coolant, engine oil, ignition timing, voltage), from an OBD adapter with Bluetooth LE
to the page *Performance* of the own menus. **A draft: tried with made-up values only, with no real adapter and in no car yet.**

    adapter in the car  --Bluetooth LE-->  phone  --the MMI's Wi-Fi-->  Performance

- It only reads: `Elm.allowed` lets nothing through but standard questions (service 01) and what sets the adapter up.
- The phone calls the MMI on UDP 49153 to 49162, only in the MMI's own Wi-Fi (10.173.189.x); the MMI then connects to the phone on TCP 35000 and speaks the ELM327's commands.
- With the car parked and the app in the background nothing is sent to the car, and after ten minutes nothing at all.

The customizer switches the page on: *OBD values in Performance*, below *Install own menus* (from v1.10-beta9). It lays `obd.txt` with `auto` beside the menus.

**iPhone**, build: `xcodegen generate`, open `Obd.xcodeproj`, choose your team and iPhone, run. `Core/` is the part without a screen;
`swift run obdtry demo 35000 60` runs it on a Mac.

**Android** (`android/`, Android 8 or newer): plain Java without libraries, the same behaviour. `android/build.sh` makes `build/MMI-OBD-VERSION.apk` with nothing but Android's SDK and
a JDK. A service keeps it running while another app is on the screen; it ends by itself after ten minutes with the car parked or without an adapter. `android/test/` has a trial for a computer.
It also takes adapters with classic Bluetooth (a serial port). Tried in Android's emulator with made-up adapters of both kinds.
