#!/usr/bin/env bash
# Runs on the Android emulator in CI:
#  1. instrumented UI tests of the debug build (with screenshots);
#  2. a smoke test of the exact release APK (minified and signed) that users install.
set -euo pipefail

APKS=${APKS:-apks}
OUT=${OUT:-device-output}
DEBUG_PKG=io.github.korrozyf.mychecklists.debug
RELEASE_PKG=io.github.korrozyf.mychecklists
UI="python3 tools/ui.py"
mkdir -p "$OUT/shots"

adb wait-for-device
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

echo "== Instrumented tests (debug build)"
adb install -r -g "$APKS/app-debug.apk"
adb install -r -g "$APKS/app-debug-androidTest.apk"
set +e
adb shell am instrument -w -r "$DEBUG_PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee "$OUT/instrumentation.txt"
set -e
for f in $(adb shell run-as "$DEBUG_PKG" ls files/shots 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as "$DEBUG_PKG" cat "files/shots/$f" > "$OUT/shots/$f"
done
STATUS=0
if ! grep -q "^OK (" "$OUT/instrumentation.txt"; then
  echo "::error::Instrumented tests failed"
  adb logcat -d > "$OUT/logcat-instrumentation.txt" || true
  STATUS=1
fi

RELEASE_APK=$(ls "$APKS"/mychecklists-*.apk 2>/dev/null | head -n 1 || true)
if [ -z "$RELEASE_APK" ]; then
  echo "No signed release APK available: smoke test skipped"
  exit $STATUS
fi

echo "== Release smoke test: $RELEASE_APK"
adb logcat -c || true
adb install -r -g "$RELEASE_APK"
adb shell am start -W -n "$RELEASE_PKG/.ui.MainActivity"
$UI wait text "New checklist" 30
adb exec-out screencap -p > "$OUT/shots/20-release-home.png"
$UI tap text "New checklist"
adb shell input text "Groceries"
$UI tap text "Save"
$UI tap class "android.widget.EditText"
adb shell input text "Milk"
$UI tap desc "Add item"
adb shell input text "Eggs"
$UI tap desc "Add item"
$UI tap text "Milk"
$UI wait text "Checked (1)"
adb shell input keyevent 111 || true
adb exec-out screencap -p > "$OUT/shots/21-release-checklist.png"

echo "== Persistence after restart"
adb shell am force-stop "$RELEASE_PKG"
adb shell am start -W -n "$RELEASE_PKG/.ui.MainActivity"
$UI wait text "1/2 checked" 30
$UI tap text "Groceries"
$UI wait text "Checked (1)"
adb exec-out screencap -p > "$OUT/shots/22-release-after-restart.png"

echo "== In-app language switch (English -> French) and persistence"
$UI tap desc "Back"
$UI tap desc "Settings"
$UI tap text "Français"
$UI wait text "Paramètres" 30
adb exec-out screencap -p > "$OUT/shots/23-release-settings-french.png"
adb shell am force-stop "$RELEASE_PKG"
adb shell am start -W -n "$RELEASE_PKG/.ui.MainActivity"
$UI wait text "Nouvelle checklist" 30
adb exec-out screencap -p > "$OUT/shots/24-release-home-french.png"

adb logcat -d -b crash > "$OUT/crash-log.txt" || true
if grep -q "$RELEASE_PKG" "$OUT/crash-log.txt"; then
  echo "::error::The release build crashed"
  cat "$OUT/crash-log.txt"
  exit 1
fi
echo "Release smoke test passed"
exit $STATUS
