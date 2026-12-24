#!/usr/bin/env bash
# Uses the release app on a virtual phone, with a person in front of the camera. It fails when the app closes.
set -u
APK="$1"
APP=com.aayanrehman.realphotostudio
OUT=qa
mkdir -p $OUT

adb install -r "$APK" || exit 1
adb logcat -b all -c || true

look() { adb exec-out screencap -p > "$OUT/$1.png"; }

check() {
    sleep "$2"
    look "$1"
    if [ -z "$(adb shell pidof $APP | tr -d '\r')" ] || adb logcat -b crash -d | grep -qE "Process: $APP|>>> $APP <<<"; then
        echo "The app closed: $1"
        adb logcat -b crash -d | tail -n 120
        exit 1
    fi
    echo "The app is open: $1"
}

# Taps the first thing with this text. The live camera never rests, so use it only on quiet screens.
tap() {
    local spot=""
    for _ in 1 2 3 4; do
        adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
        spot=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | tr '\n' ' ')
        [ -n "$spot" ] && break
        sleep 2
    done
    if [ -z "$spot" ]; then
        echo "Not found on the screen: $1"
        look "missing"
        exit 1
    fi
    set -- $spot
    adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2))
    sleep 2
}

restart() {
    adb shell am force-stop $APP
    adb shell am start -W -n "$APP/.MainActivity" > /dev/null
    sleep 4
}

adb shell am start -W -n "$APP/.MainActivity"
check "1-first-screen" 8
for permission in CAMERA RECORD_AUDIO; do adb shell pm grant $APP android.permission.$permission; done

adb shell am start -W -a android.media.action.STILL_IMAGE_CAMERA -n "$APP/.MainActivity" > /dev/null
check "2-photo" 25
adb shell input keyevent KEYCODE_VOLUME_UP
check "3-photo-taken" 10

restart
tap "Find my pose"
tap "Scan this place"
check "4-scan" 15

restart
tap "Find my pose"
check "5-poses" 1
# This pose uses the back camera, and the person is there.
tap "1 person"
tap "Selfie"
adb shell input swipe 540 1900 540 900 300
sleep 2
tap "Mirror selfie"
check "6-pose" 1
tap "Guide me"
check "7-guided" 30

# A selfie pose opens the front camera.
restart
tap "Find my pose"
tap "Hold the jacket"
tap "Guide me"
check "8-front-camera" 12

adb shell am start -W -a android.media.action.VIDEO_CAMERA -n "$APP/.MainActivity" > /dev/null
check "9-video" 10

# A failed ML part does not always close the app.
adb logcat -d > "$OUT/log.txt"
if grep -E "Invalid component registrar|Could not instantiate com\.google|NoSuchMethodError|NoClassDefFoundError|UnsatisfiedLinkError" "$OUT/log.txt"; then
    echo "A part of the photo guide did not start"
    exit 1
fi
echo "All screens are open"
