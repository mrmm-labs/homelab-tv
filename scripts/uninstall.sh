#!/usr/bin/env bash
# Put the previous screensaver back and remove Homelab TV.
# Usage: TV_HOST=192.0.2.10 scripts/uninstall.sh
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
: "${TV_HOST:?set TV_HOST to the TV IP address, e.g. TV_HOST=192.0.2.10 $0}"
ADB="${ADB:-adb}"
SERIAL="$TV_HOST:5555"
PKG=dev.homelabtv
adb() { "$ADB" -s "$SERIAL" "$@"; }
"$ADB" connect "$SERIAL" >/dev/null
BEFORE=/data/local/tmp/homelab-tv-screensaver-before
adb shell "if [ -f $BEFORE ]; then c=\$(cat $BEFORE); if [ \"\$c\" = null ] || [ -z \"\$c\" ]; then settings delete secure screensaver_components; else settings put secure screensaver_components \"\$c\"; fi; rm -f $BEFORE; fi; pm uninstall $PKG; echo screensaver: \$(settings get secure screensaver_components)"
