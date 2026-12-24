#!/usr/bin/env bash
# Opens the release app on a virtual phone. It fails when the app closes.
set -u
APK="$1"
APP=com.aayanrehman.realphotostudio

adb install -r "$APK" || exit 1
adb logcat -b all -c || true

check() {
    sleep "$2"
    if [ -z "$(adb shell pidof $APP | tr -d '\r')" ] || adb logcat -b crash -d | grep -q "Process: $APP"; then
        echo "The app closed: $1"
        adb logcat -b crash -d | tail -n 80
        exit 1
    fi
    echo "The app is open: $1"
}

adb shell am start -W -n "$APP/.MainActivity"
check "first screen" 15

adb shell pm grant $APP android.permission.CAMERA
adb shell am start -W -a android.media.action.STILL_IMAGE_CAMERA -n "$APP/.MainActivity"
check "camera" 25

# A failed ML part does not always close the app.
if adb logcat -d | grep -E "Invalid component registrar|Could not instantiate com\.google"; then
    echo "A part of the photo guide did not start"
    exit 1
fi
