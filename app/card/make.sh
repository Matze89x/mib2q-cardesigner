#!/bin/sh
# The card that puts the OBD page onto an MMI with own menus: app/build/obd-card.zip, from web/data/menus.pack.  usage: app/card/make.sh
set -eu
cd "$(dirname "$0")/../.."; T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; mkdir -p "$T/mod/a4obd" app/build
jar() { node --input-type=module -e 'import { readFileSync, writeFileSync } from "node:fs"; const { unpackFiles } = await import(process.cwd() + "/web/js/menus.js"); writeFileSync(process.argv[2], unpackFiles(new Uint8Array(readFileSync(process.argv[1])))["own_menus.jar"])' "$1" "$2"; }
jar web/data/menus.pack "$T/mod/a4obd/own_menus.jar"
known=; for n in 2 3 4 5 6 7 8; do git show "v1.10-beta$n:web/data/menus.pack" > "$T/p"; jar "$T/p" "$T/j"; known="$known $(shasum -a 256 "$T/j" | cut -d' ' -f1)"; done; rm "$T/p" "$T/j"
sed -e "s/@NEW@/$(shasum -a 256 "$T/mod/a4obd/own_menus.jar" | cut -d' ' -f1)/" -e "s/@KNOWN@/${known# }/" app/card/custom.sh > "$T/mod/custom.sh"
cp sd_package/mod/command.sh "$T/mod/"; cp sd_package/mod/a4carmenu/sha256.py "$T/mod/a4obd/"; echo install > "$T/mod/a4obd/MODE"; chmod 755 "$T/mod/custom.sh" "$T/mod/command.sh"
rm -f app/build/obd-card.zip; (cd "$T" && zip -qrX - mod) > app/build/obd-card.zip; ls -l app/build/obd-card.zip
