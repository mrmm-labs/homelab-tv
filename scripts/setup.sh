#!/usr/bin/env bash
# Push config.json to the TV. The file is written into the app's private storage through its content provider,
# so passwords and tokens never appear on a command line.
# Usage: TV_HOST=192.0.2.10 scripts/setup.sh [path/to/config.json]     (default: ./config.json next to the repo)
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.0.2.10 $0}"
ADB="${ADB:-adb}"
SERIAL="$TV_HOST:5555"
PKG=dev.homelabtv
adb() { "$ADB" -s "$SERIAL" "$@"; }
"$ADB" connect "$SERIAL" >/dev/null
FILE="${1:-$HERE/../config.json}"
STAGE=/data/local/tmp/homelab-tv-config.json
[ -f "$FILE" ] || { echo "no file $FILE (copy config.example.json to config.json and edit it)" >&2; exit 1; }
python3 -c 'import json, sys; json.load(open(sys.argv[1]))' "$FILE" || { echo "$FILE is not valid JSON" >&2; exit 1; }
adb shell "pm path $PKG" | grep -q package: || { echo "Homelab TV is not on the TV: run scripts/install.sh first" >&2; exit 1; }
adb push "$FILE" "$STAGE" >/dev/null
RESULT="$(adb shell "content write --uri content://$PKG.config/config.json < $STAGE; content call --uri content://$PKG.config --method apply; rm -f $STAGE")"
echo "$RESULT"
case "$RESULT" in *applied*) ;; *) echo "the TV did not accept the config" >&2; exit 1 ;; esac
adb shell "am start -n $PKG/.DashboardActivity" >/dev/null
echo "Sent. The dashboard is open on the TV."
