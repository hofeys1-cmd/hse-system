#!/usr/bin/env bash
# تست دود ابری: نصب اپ، ورود با حساب ادمین روی امولاتور و گرفتن اسکرین‌شات از داشبورد
set -u
APK=app/build/outputs/apk/debug/app-debug.apk

echo "== Install APK =="
adb install -r "$APK"

echo "== Grant notification permission =="
adb shell pm grant ir.hse.system android.permission.POST_NOTIFICATIONS || true

echo "== Launch app =="
adb shell am start -n ir.hse.system/.MainActivity
sleep 15
adb exec-out screencap -p > screenshot-login.png

echo "== Process / top activity =="
adb shell pidof ir.hse.system || true
adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" || true

adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb pull /sdcard/ui.xml ui-dump.xml >/dev/null 2>&1 || true

echo "== UI login test =="
python3 .github/scripts/ui_login.py || true

echo "== Logcat errors =="
adb logcat -d -t 400 *:E | grep -i "ir.hse.system\|AndroidRuntime" || true

echo "== Logcat warnings (sync/app) =="
adb logcat -d -t 1500 *:W | grep -iE "SyncEngine|ir.hse.system|PERMISSION_DENIED|UNAUTHENTICATED" | tail -40 || true
