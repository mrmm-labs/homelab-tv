#!/usr/bin/env bash
# Install Homelab TV on the TV and allow it to draw over other apps.
# Usage: TV_HOST=192.0.2.10 scripts/install.sh              # install, keep your screensaver as it is
#        TV_HOST=192.0.2.10 scripts/install.sh --dashboard-only   # also make the dashboard the TV's screensaver
# Env:   ADB=/path/to/adb (default: adb), APK=/path/to/app-release.apk
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.0.2.10 $0}"
ADB="${ADB:-adb}"
SERIAL="$TV_HOST:5555"
PKG=dev.homelabtv
adb() { "$ADB" -s "$SERIAL" "$@"; }
"$ADB" connect "$SERIAL" >/dev/null
APK="${APK:-$HERE/../app/build/outputs/apk/release/app-release.apk}"
BEFORE=/data/local/tmp/homelab-tv-screensaver-before
[ -f "$APK" ] || { echo "no $APK: build first (tools/docker-build.sh)" >&2; exit 1; }

OUT="$(adb install -r "$APK" 2>&1)"
echo "$OUT"
case "$OUT" in *Success*) ;; *) echo "install failed" >&2; exit 1 ;; esac

# Draw the critical-alert card, and the dashboard's turn, over other apps.
adb shell "appops set $PKG SYSTEM_ALERT_WINDOW allow"
if [ "${1:-}" = --dashboard-only ]; then
  # Remember the screensaver the TV had, once, so uninstall.sh can put it back.
  adb shell "[ -f $BEFORE ] || settings get secure screensaver_components > $BEFORE; echo previous screensaver: \$(cat $BEFORE)"
  adb shell "settings put secure screensaver_components $PKG/.HomelabDream; settings put secure screensaver_enabled 1"
fi
adb shell "am start -n $PKG/.DashboardActivity" >/dev/null
echo "Installed. Next: copy config.example.json to config.json, edit it, run scripts/setup.sh (or use Settings on the TV)."
