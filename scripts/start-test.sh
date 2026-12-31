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

# Scrolls down until this text is on the screen, then taps it. For the long list of poses.
tap_below() {
    for _ in 1 2 3 4 5 6; do
        adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
        adb shell cat /sdcard/ui.xml | grep -qE "(text|content-desc)=\"$1\"" && break
        adb shell input swipe 540 1700 540 1200 400
        sleep 2
    done
    tap "$1"
}

# The number of the camera that is open now.
camera_now() { adb shell dumpsys media.camera | tr -d '\r' | grep -A3 "Active Camera Clients" | grep -oE "Camera ID: [0-9]+" | head -1 | grep -oE "[0-9]+"; }

# Compares the open camera with the back camera. The photo mode always opens the back camera.
lens() {
    local open=""
    # The camera needs a moment to open.
    for _ in $(seq 15); do open=$(camera_now); [ -n "$open" ] && break; sleep 1; done
    echo "The app uses camera ${open:-none}. The back camera is ${BACK:-none}"
    [ -n "$open" ] && [ -n "$BACK" ] || { echo "Wrong camera: no number"; exit 1; }
    if [ "$1" = back ] && [ "$open" != "$BACK" ]; then echo "Wrong camera: this pose must open the back camera"; exit 1; fi
    if [ "$1" = front ] && [ "$open" = "$BACK" ]; then echo "Wrong camera: this pose must open the front camera"; exit 1; fi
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
sleep 6
look "2-assistant"
check "2-photo" 19
BACK=$(camera_now)
adb shell input keyevent KEYCODE_VOLUME_UP
check "3-photo-taken" 10
# The trained model must measure the live picture and the photo.
adb logcat -d -s Tune | tail -n 12
adb logcat -d -s Tune | grep -q "PHOTO \[" || { echo "Wrong light: the model did not measure the photo"; exit 1; }
adb logcat -d -s Tune | grep -q "IDEAS " || { echo "Wrong light: no ideas for this place"; exit 1; }

# Uses one of the light ideas. The live picture and the photo must get its settings.
adb shell am force-stop $APP
adb logcat -b main -c || true
adb shell am start -W -a android.media.action.STILL_IMAGE_CAMERA -n "$APP/.MainActivity" > /dev/null
for _ in $(seq 40); do adb logcat -d -s Tune | grep -q "IDEAS " && break; sleep 0.5; done
sleep 1
look "3-ideas"
# The list is above the zoom buttons. Its place is a little different when an idea has more settings.
for y in 1420 1340 1240; do
    adb shell input tap 300 $y
    sleep 1
    adb logcat -d -s Tune | grep -q "LOOK \[" && break
done
adb logcat -d -s Tune | grep -q "LOOK \[" || { echo "Wrong light: nobody can tap an idea"; look "missing"; exit 1; }
check "3-idea-live" 3
adb shell input keyevent KEYCODE_VOLUME_UP
check "3-idea-photo" 10
adb logcat -d -s Tune | tail -n 6
adb logcat -d -s Tune | grep -qE "PHOTO \[[A-Z]" || { echo "Wrong light: the photo did not get the idea"; exit 1; }
adb pull "$(adb shell "ls -t /sdcard/Pictures/Real\\ Photo\\ Studio/*.jpg" | head -1 | tr -d "\r")" "$OUT/photo-idea.jpg" > /dev/null || { echo "No saved photo: idea"; exit 1; }

# The saved photo must have the shape that the button shows. The button is at the same place on this phone.
newest() { adb shell "ls -t /sdcard/Pictures/Real\\ Photo\\ Studio/*.jpg" | head -1 | tr -d "\r"; }
shape() {
    adb pull "$(newest)" "$OUT/$1.jpg" > /dev/null || { echo "No saved photo: $1"; exit 1; }
    size=$(identify -auto-orient -format "%w %h" "$OUT/$1.jpg" 2> /dev/null || file "$OUT/$1.jpg" | grep -oE "[0-9]+x[0-9]+" | tail -1 | tr x " ")
    set -- "$1" "$2" $size
    long=$(($3 > $4 ? $3 : $4)); short=$(($3 > $4 ? $4 : $3))
    echo "The photo $1 is $3 x $4"
    part=$((short * 1000 / long))
    [ $((part - $2)) -le 8 ] && [ $(($2 - part)) -le 8 ] || { echo "Wrong shape: $1 has $part, not $2"; exit 1; }
}
shape photo-4x3 750
adb shell input tap 310 200
sleep 2
adb shell input keyevent KEYCODE_VOLUME_UP
check "3-tall" 8
shape photo-9x16 562
adb shell input tap 310 200
sleep 2
adb shell input keyevent KEYCODE_VOLUME_UP
check "3-square" 8
shape photo-1x1 1000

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

# Only a selfie pose opens the front camera.
restart
tap "Find my pose"
tap "Hold the jacket"
tap "Guide me"
check "8-back-camera" 12
lens back
restart
tap "Find my pose"
tap "1 person"
tap "Selfie"
adb shell input swipe 540 1900 540 1100 300
sleep 2
tap "From above"
tap "Guide me"
check "8-front-camera" 12
lens front

# The assistant shows its work before the photo. A full-length pose gets the tall shape.
restart
tap "Find my pose"
adb logcat -b main -c || true
tap_below "Coffee run"
tap "Guide me"
sleep 3
for shot in a b c d; do look "14-assistant-$shot"; sleep 1; done
check "14-assistant-end" 5
adb logcat -d -s Tune | tail -n 8
adb logcat -d -s Tune | grep -q "SHAPE 0.0 to 1.0" || { echo "Wrong shape: the assistant did nothing"; exit 1; }

adb shell am start -W -a android.media.action.VIDEO_CAMERA -n "$APP/.MainActivity" > /dev/null
check "9-video" 10

# Adds a pose with the camera, uses it, and finds it again after a restart.
restart
adb shell input swipe 540 1500 540 1000 300
sleep 1
tap "Add a pose"
tap "With the camera"
sleep 8
adb shell input keyevent KEYCODE_VOLUME_UP
# The first time, the app downloads the depth model.
for _ in $(seq 30); do adb logcat -d -s Depth | grep -qE "3D shape in|No depth model|did not run" && break; sleep 3; done
adb logcat -d -s Depth | tail -n 3
adb logcat -d -s Depth | grep -q "3D shape in" || { echo "Wrong shape: no 3D outline"; look "missing"; exit 1; }
sleep 6
check "10-new-pose" 1
tap "Save and try"
# The person already stands in this pose. The app soon takes the photo and closes the camera, so look at the camera first.
lens back
check "11-my-pose-guide" 13
restart
adb shell input swipe 540 1500 540 1000 300
sleep 1
check "12-my-poses" 1
tap "My pose 1"
tap "Guide me"
check "13-again" 10

# A failed ML part does not always close the app.
adb logcat -d > "$OUT/log.txt"
if grep -E "Invalid component registrar|Could not instantiate com\.google|NoSuchMethodError|NoClassDefFoundError|UnsatisfiedLinkError" "$OUT/log.txt"; then
    echo "A part of the photo guide did not start"
    exit 1
fi
echo "All screens are open"
