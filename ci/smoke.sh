#!/bin/bash
# Launch smoke test: install the APK, start the main activity, check it stays alive in the foreground with no crash.
set -u
APK="$1"; PKG=com.youssef.leave; ACT=com.youssef.leave/.MainActivity
OUT=smoke-out; mkdir -p "$OUT"
fail() { echo "SMOKE FAIL: $1"; adb logcat -d > "$OUT/logcat.txt" 2>&1; adb exec-out screencap -p > "$OUT/screen.png" 2>/dev/null; echo "RESULT=FAIL: $1" > "$OUT/result.txt"; exit 1; }
adb wait-for-device
adb install -r -g "$APK" || fail "install failed"
adb logcat -c
adb shell am start -W -n "$ACT" > "$OUT/start.txt" 2>&1
cat "$OUT/start.txt"
grep -q 'Status: ok' "$OUT/start.txt" || fail "am start did not report Status: ok"
sleep 10
PID=$(adb shell pidof "$PKG" | tr -d '\r')
[ -n "$PID" ] || fail "process $PKG is not alive after launch"
echo "process alive, pid $PID"
FG=$(adb shell dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity' | head -3 | tr -d '\r')
echo "$FG"
echo "$FG" | grep -q "$ACT" || fail "$ACT is not the resumed activity"
AAPT2=$(find "${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/usr/local/lib/android/sdk}}/build-tools" -name aapt2 | sort | tail -1)
"$AAPT2" dump badging "$APK" > "$OUT/badging.txt" 2>&1
grep -E "^package:|application-label:|application-label-ar|launchable-activity|application-icon" "$OUT/badging.txt" | tee "$OUT/label.txt"
grep -q "^application-label:'Leave permits for soldiers'$" "$OUT/badging.txt" || fail "launcher label is not exactly 'Leave permits for soldiers'"
ICON=$(grep -o "application-icon-640:'[^']*'" "$OUT/badging.txt" | head -1 | sed "s/.*:'//; s/'$//")
[ -n "$ICON" ] && unzip -p "$APK" "$ICON" > "$OUT/launcher-icon-from-apk.${ICON##*.}" 2>/dev/null; echo "icon resource: $ICON"
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell input swipe 540 1800 540 600 300; sleep 2
adb exec-out screencap -p > "$OUT/app-drawer.png"
adb shell uiautomator dump /sdcard/drawer.xml >/dev/null 2>&1; adb shell cat /sdcard/drawer.xml > "$OUT/drawer.xml" 2>/dev/null
if grep -q 'text="Leave permits for soldiers"' "$OUT/drawer.xml"; then echo "launcher app list shows label: Leave permits for soldiers" | tee "$OUT/drawer-label.txt"; else echo "launcher app list: label not found on first drawer page (see app-drawer.png)" | tee "$OUT/drawer-label.txt"; fi
adb shell am start -W -n "$ACT" > /dev/null 2>&1; sleep 3
echo "launch check passed, now driving every screen"
adb logcat -c
python3 ci/drive.py || { echo "SMOKE FAIL: full app drive failed"; cat "$OUT/result.txt"; exit 1; }
cat "$OUT/result.txt"
