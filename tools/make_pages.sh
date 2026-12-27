#!/bin/sh
# The project's web page: what is on main, and below develop/ what is on develop, marked as such.
# usage: tools/make_pages.sh <new folder> [main's commit] [develop's commit]
set -e
out=$1 main=${2:-origin/main} develop=${3:-origin/develop}
[ -n "$out" ] && [ ! -e "$out" ] || { echo "usage: $0 <new folder> [main] [develop]" >&2; exit 1; }
mkdir -p "$out/develop"
git archive "$main" | tar -x -C "$out"
git archive "$develop" | tar -x -C "$out/develop"
sha=$(git rev-parse --short "$develop")
mark="<p style=\"position:fixed;left:0;bottom:0;z-index:99;margin:0;padding:4px 10px;background:#b3121d;color:#fff;font:600 12px/1.4 sans-serif;pointer-events:none\">develop $sha: not finished</p>"
page="$out/develop/web/index.html"
sed "s|<title>|<meta name=\"robots\" content=\"noindex\"><title>develop: |; s|^</body>|$mark</body>|" "$page" > "$page.new"
mv "$page.new" "$page"
grep -q "develop $sha" "$page" && grep -q "<title>develop: " "$page" && [ -f "$out/web/index.html" ] || { echo "the page is not complete" >&2; exit 1; }
touch "$out/.nojekyll"
