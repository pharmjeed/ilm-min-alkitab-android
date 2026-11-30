#!/usr/bin/env bash
# Screenshots of the app on the running emulator.
# usage: ci/screens.sh <device-name> <apk> <out-dir>
# Every ci/routes*.txt (not routes-land*) line is  name|ilm://link?ci=1[|seconds-to-wait]
# Every ci/routes-land*.txt line is the same, shot rotated to landscape.
set -u
DEV="$1"; APK="$2"; OUT="$3"
PKG=com.pharmjeed.ilmminalkitab
mkdir -p "$OUT"

adb install -r "$APK" </dev/null
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS </dev/null || true
adb shell settings put system accelerometer_rotation 0 </dev/null

shot() { # name uri wait rotation
  local name="$1" uri="$2" wait="${3:-4}" rot="${4:-0}"
  adb shell settings put system user_rotation "$rot" </dev/null
  adb shell am force-stop "$PKG" </dev/null
  adb shell am start -W -a android.intent.action.VIEW -d "$uri" "$PKG/.MainActivity" </dev/null >/dev/null
  sleep "$wait"
  adb exec-out screencap -p </dev/null > "$OUT/$DEV-$name.png"
}

run_file() { # file prefix rotation
  while IFS='|' read -r name uri wait <&3; do
    [ -z "${name:-}" ] && continue
    case "$name" in \#*) continue;; esac
    shot "$2$name" "$uri" "${wait:-4}" "$3"
  done 3< "$1"
}

for f in ci/routes*.txt; do
  case "$f" in ci/routes-land*) continue;; esac
  run_file "$f" "" 0
done
for f in ci/routes-land*.txt; do
  [ -f "$f" ] && run_file "$f" "land-" 1
done

adb shell settings put system user_rotation 0 </dev/null
adb logcat -d -s AndroidRuntime:E </dev/null > "$OUT/crashes.txt" || true
ls -la "$OUT"
