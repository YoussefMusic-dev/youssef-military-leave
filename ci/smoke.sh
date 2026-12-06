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
adb logcat -d > "$OUT/logcat.txt" 2>&1
if grep -q 'FATAL EXCEPTION' "$OUT/logcat.txt"; then
  grep -A25 'FATAL EXCEPTION' "$OUT/logcat.txt" | head -60
  fail "FATAL EXCEPTION in logcat"
fi
adb exec-out screencap -p > "$OUT/screen.png" 2>/dev/null
echo "RESULT=PASS: $ACT resumed in foreground, pid $PID, no FATAL EXCEPTION" | tee "$OUT/result.txt"
