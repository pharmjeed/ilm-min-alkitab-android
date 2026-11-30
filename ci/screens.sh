#!/usr/bin/env bash
# Screenshots of the app on the running emulator.
# usage: ci/screens.sh <device-name> <apk> <out-dir>
# Each line of ci/routes.txt is  name|ilm://link[|seconds-to-wait]
set -u
DEV="$1"; APK="$2"; OUT="$3"
PKG=com.pharmjeed.ilmminalkitab
mkdir -p "$OUT"

adb install -r "$APK"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 0

shot() { # name uri wait rotation
  local name="$1" uri="$2" wait="${3:-4}" rot="${4:-0}"
  adb shell settings put system user_rotation "$rot"
  adb shell am force-stop "$PKG"
  adb shell am start -W -a android.intent.action.VIEW -d "$uri" "$PKG/.MainActivity" >/dev/null
  sleep "$wait"
  adb exec-out screencap -p > "$OUT/$DEV-$name.png"
}

while IFS='|' read -r name uri wait; do
  [ -z "${name:-}" ] && continue
  case "$name" in \#*) continue;; esac
  shot "$name" "$uri" "${wait:-4}" 0
done < ci/routes.txt

# landscape shots (phone and tablet both rotate)
while IFS='|' read -r name uri wait; do
  [ -z "${name:-}" ] && continue
  case "$name" in \#*) continue;; esac
  shot "land-$name" "$uri" "${wait:-4}" 1
done < ci/routes-land.txt

adb shell settings put system user_rotation 0
adb logcat -d -s AndroidRuntime:E > "$OUT/crashes.txt" || true
ls -la "$OUT"
