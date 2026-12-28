#!/bin/sh
# The own menus' part for the MMI -> web/data/menus.pack (own_menus.jar and the pictures that are the same for every car).
# usage: LSD_JAR=/path/to/lsd.jar JAVA_HOME=/path/to/jdk8 menus/build.sh
# LSD_JAR: the classes of the MMI's own program (lsd.jxe of MU1329, unpacked). They are only needed to compile against, they are Audi's
# and not part of this project. JDK 8: the last one that writes classes for the MMI's Java 1.4.
set -eu
cd "$(dirname "$0")/.."
: "${LSD_JAR:?the classes of the MMI}" "${JAVA_HOME:?a JDK 8}"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
mkdir "$T/classes" "$T/pack"
find menus/src -name '*.java' > "$T/files"
"$JAVA_HOME/bin/javac" -nowarn -source 1.4 -target 1.4 -cp "$LSD_JAR" -d "$T/classes" "@$T/files" 2> "$T/log" || { cat "$T/log"; exit 1; }
python3 - "$T/classes" "$T/pack/own_menus.jar" <<'P'
# the same source gives the same file: names in order, one date for all
import os, sys, zipfile
root, out = sys.argv[1:]
names = sorted(os.path.relpath(os.path.join(d, f), root) for d, _, fs in os.walk(root) for f in fs)
with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as z:
    for n in ['META-INF/MANIFEST.MF'] + names:
        z.writestr(zipfile.ZipInfo(n, (2027, 1, 1, 0, 0, 0)), b'Manifest-Version: 1.0\r\n\r\n' if n.startswith('META') else open(os.path.join(root, n), 'rb').read(), zipfile.ZIP_DEFLATED)
P
cp menus/pictures/*.png menus/fonts/*.ttf "$T/pack/"
node --input-type=module -e '
import { readdirSync, readFileSync, writeFileSync } from "node:fs";
const { packFiles } = await import(process.argv[1] + "/web/js/menus.js"), d = process.argv[2] + "/";
writeFileSync("web/data/menus.pack", packFiles(Object.fromEntries(readdirSync(d).map((n) => [n, new Uint8Array(readFileSync(d + n))]))));' "$PWD" "$T/pack"
ls -l web/data/menus.pack
