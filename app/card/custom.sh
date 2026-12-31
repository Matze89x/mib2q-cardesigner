#!/bin/sh
# Puts the page of OBD values onto an MMI that has the customizer's own menus of v1.10-beta2 or newer: only their program is exchanged and
# obd.txt laid beside it, the look and Audi's files are not touched. mod/a4obd/MODE: install or restore (the program from before).
# M.I.B.: "Run Custom Script". Everything is logged to a4obd_log.txt on the card. QNX 6.5 /bin/sh is ksh (pdksh): portable subset only.
set -u
PATH=/proc/boot:/bin:/usr/bin:/usr/sbin:/sbin:/mnt/app/armle/bin:/mnt/app/armle/usr/bin:$PATH; export PATH
unset LD_PRELOAD
case $0 in */*) D=${0%/*} ;; *) D=. ;; esac
CARD=$(cd "$D/.." && pwd) || exit 1
can_write() { ( : > "$1/.a4obd_test" ) 2>/dev/null && rm -f "$1/.a4obd_test"; }
if ! can_write "$CARD"; then
    for m in "$CARD" /fs/sda0 /fs/sdb0 /net/mmx/fs/sda0 /net/mmx/fs/sdb0; do
        [ -d "$m/mod/a4obd" ] || continue
        mount -uw "$m" 2>/dev/null
        can_write "$m" && { CARD=$m; break; }
    done
fi
P=$CARD/mod/a4obd; BK=$CARD/a4obd_backup; LOG=$CARD/a4obd_log.txt
LSD=${A4_LSD:-/mnt/app/eso/hmi/lsd}; VAR=${A4_OWNKEEP:-/mnt/persist/var}; J=$LSD/jars/own_menus.jar; PICS=$LSD/own_menus
NEW=@NEW@
KNOWN="@KNOWN@"
say() { echo "$*"; ( echo "$*" >> "$LOG" ) 2>/dev/null; }
fail() { say "FAILED: $*"; say "The menus are as they were."; exit 1; }
flush() { ${A4_SYNC:-sync} 2>/dev/null; return 0; }
MODE=$(cat "$P/MODE" 2>/dev/null)
case $MODE in *restore*) MODE=restore ;; *install*) MODE=install ;; *) MODE= ;; esac
say ""; say "=== OBD page: $MODE $(date 2>/dev/null)"
[ -n "$MODE" ] || fail "mod/a4obd/MODE must say install or restore"
can_write "$CARD" || fail "the card cannot be written"
mp=${A4_MP:-}
if [ -z "$mp" ]; then
    for c in "$CARD/apps/sbin/beta/micropython" /fs/sda0/apps/sbin/beta/micropython /fs/sdb0/apps/sbin/beta/micropython "$(command -v micropython 2>/dev/null)"; do
        [ -n "$c" ] && [ -f "$c" ] && { mp=$c; break; }
    done
fi
[ -n "$mp" ] || fail "micropython from M.I.B. not found on the card"
sha() { "$mp" "$P/sha256.py" "$1" 2>/dev/null; }
known() { case " $KNOWN " in *" $1 "*) return 0 ;; esac; return 1; }
[ -n "${A4_LSD:-}" ] || { mount -uw /mnt/app 2>/dev/null; mount -uw /mnt/persist 2>/dev/null; }

# what the menus have written down since the last time (own_menus/record.txt is there): onto the card
if [ -f "$VAR/own_lights.txt" ] && ( cat "$VAR/own_lights.txt" >> "$CARD/a4obd_record.txt" ) 2>/dev/null; then rm -f "$VAR/own_lights.txt"; say "the menus' record: a4obd_record.txt on the card"; fi

[ -f "$J" ] && [ -d "$PICS" ] || fail "the customizer's own menus are not installed. Install v1.10-beta8 with them first"
now=$(sha "$J"); [ -n "$now" ] || fail "$J cannot be read"

# swap FILE SHA: that one takes the program's place; checked before and after
swap() {
    [ "$(sha "$1")" = "$2" ] || { ERR="$1 is damaged or missing"; return 1; }
    rm -f "$J.new"; cat "$1" > "$J.new" 2>/dev/null; chmod 644 "$J.new" 2>/dev/null; flush
    [ "$(sha "$J.new")" = "$2" ] || { rm -f "$J.new"; ERR="the new program did not verify (no space?)"; return 1; }
    mv -f "$J.new" "$J" || { rm -f "$J.new"; ERR="$J could not be replaced"; return 1; }
    flush; [ "$(sha "$J")" = "$2" ] || { rm -f "$J"; flush; ERR="did not verify in its place; it is deleted, the menus are Audi's. Install your look again"; return 1; }
}
if [ "$MODE" = install ]; then
    if [ "$now" != "$NEW" ]; then
        known "$now" || fail "the own menus on this MMI are not of v1.10-beta2 to beta8. Install v1.10-beta8 first"
        mkdir -p "$BK" 2>/dev/null; cat "$J" > "$BK/own_menus.jar" 2>/dev/null; flush
        [ "$(sha "$BK/own_menus.jar")" = "$now" ] || fail "the present program could not be saved to the card"
    fi
    ( echo auto > "$PICS/obd.txt" ) 2>/dev/null || fail "$PICS cannot be written"
    [ -f "$PICS/record.txt" ] || ( echo obd > "$PICS/record.txt" ) 2>/dev/null
    chmod 644 "$PICS/obd.txt" "$PICS/record.txt" 2>/dev/null
    if [ "$now" != "$NEW" ]; then swap "$P/own_menus.jar" "$NEW" || { rm -f "$PICS/obd.txt"; say "FAILED: $ERR"; exit 1; }; fi
    WORD="DONE: Performance has a page of OBD values. Restart the MMI, then open the app on the phone."
else
    if [ "$now" = "$NEW" ]; then b=$(sha "$BK/own_menus.jar"); known "$b" || fail "the program from before is not on this card. Installing your look with the customizer brings it back too"
        swap "$BK/own_menus.jar" "$b" || { say "FAILED: $ERR"; exit 1; }; fi
    rm -f "$PICS/obd.txt"; [ "$(cat "$PICS/record.txt" 2>/dev/null)" = obd ] && rm -f "$PICS/record.txt"
    WORD="DONE: the menus are as before. Restart the MMI."
fi
say "Saving: please wait ${A4_WAIT:-20} seconds, do not restart yet."; flush; sleep "${A4_WAIT:-20}"; flush
say "$WORD"; exit 0
