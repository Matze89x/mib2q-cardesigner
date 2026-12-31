#!/bin/sh
# Host test of the card: app/card/test.sh [SHELL]
set -u
cd "$(dirname "$0")/../.."; SH=${1:-/bin/sh}; T=$(mktemp -d); trap 'chmod -R u+w "$T"; rm -rf "$T"' EXIT; Z=$PWD/app/build/obd-card.zip; ok=0; bad=0
check() { if [ "$2" = "$3" ]; then ok=$((ok+1)); else bad=$((bad+1)); echo "FAIL: $1 (got $2, want $3)"; fi; }
git show v1.10-beta8:web/data/menus.pack > "$T/p"; node --input-type=module -e 'import { readFileSync, writeFileSync } from "node:fs"; const { unpackFiles } = await import(process.cwd() + "/web/js/menus.js"); writeFileSync(process.argv[2], unpackFiles(new Uint8Array(readFileSync(process.argv[1])))["own_menus.jar"])' "$T/p" "$T/b8.jar"
export A4_LSD=$T/lsd A4_OWNKEEP=$T/var A4_WAIT=0 A4_MP=$(command -v python3); J=$T/lsd/jars/own_menus.jar; Q=$T/lsd/own_menus; N=$T/card/mod/a4obd/own_menus.jar
fresh() { chmod -R u+w "$T" ; rm -rf "$T/lsd" "$T/var" "$T/card"; mkdir -p "$T/lsd/jars" "$Q" "$T/var" "$T/card"; (cd "$T/card" && unzip -qo "$Z"); cp "$T/b8.jar" "$J"; echo pic > "$Q/a.png"; }
run() { echo "$1" > "$T/card/mod/a4obd/MODE"; "$SH" "$T/card/mod/${2:-custom.sh}" > "$T/out" 2>&1; echo $?; }
is() { cmp -s "$1" "$2" && echo yes || echo no; }; all() { (cd "$T/lsd" && find . -type f | sort | tr '\n' ' '); }
fresh; check "install" "$(run install)" 0; check "the new program" "$(is "$J" "$N")" yes; check "obd.txt" "$(cat "$Q/obd.txt")" auto; check "record" "$(cat "$Q/record.txt")" obd; check "saved" "$(is "$T/card/a4obd_backup/own_menus.jar" "$T/b8.jar")" yes
echo "1 obd car" > "$T/var/own_lights.txt"; check "again" "$(run install command.sh)" 0; check "backup stays" "$(is "$T/card/a4obd_backup/own_menus.jar" "$T/b8.jar")" yes; check "record on the card" "$(cat "$T/card/a4obd_record.txt") $(ls "$T/var" | wc -l | tr -d ' ')" "1 obd car 0"
check "restore" "$(run restore)" 0; check "as before" "$(is "$J" "$T/b8.jar") $(all)" "yes ./jars/own_menus.jar ./own_menus/a.png "; check "restore twice" "$(run restore)" 0
no() { check "$1: rc" "$(run "${2:-install}")" 1; check "$1: says why" "$(grep -c FAILED "$T/out")" 1; }
fresh; echo 1.9 > "$J"; no "another version"; check "another version stays" "$(cat "$J") $(all)" "1.9 ./jars/own_menus.jar ./own_menus/a.png "
fresh; rm "$J"; no "no own menus"; check "nothing made" "$(all)" "./own_menus/a.png "
fresh; printf x >> "$N"; no "damaged on the card"; check "damaged: as before" "$(is "$J" "$T/b8.jar") $(ls "$Q" | grep -c obd)" "yes 0"
fresh; chmod a-w "$T/lsd/jars"; no "read-only"; chmod u+w "$T/lsd/jars"; check "read-only: as before" "$(is "$J" "$T/b8.jar")" yes
fresh; run install > /dev/null; rm -r "$T/card/a4obd_backup"; no "restore without the saved one" restore; check "it stays" "$(is "$J" "$N")" yes
fresh; echo 1 > "$Q/record.txt"; run install > /dev/null; run restore > /dev/null; check "somebody else's record.txt stays" "$(cat "$Q/record.txt")" 1
fresh; no "no mode" nonsense
echo "$SH: $ok passed, $bad failed"; [ $bad = 0 ]
