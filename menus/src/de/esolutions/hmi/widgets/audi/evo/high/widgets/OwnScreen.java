package de.esolutions.hmi.widgets.audi.evo.high.widgets;
/** The MMI's screen: 1024 wide, the A3's 800 (a line of its own in lamps.txt). Everything of ours is placed for both: of(1024's, 800's) lies between the two as the
 *  screen does. web/js/menus.js, which draws the pictures, has the same numbers */
final class OwnScreen {
    static final float WIDE = OwnLamps.screen(), MID = WIDE / 2f;
    static float of(float big, float small) { return big + (small - big) * (1024f - WIDE) / 224f; }
    private OwnScreen() { }
}
