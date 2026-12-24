#!/usr/bin/env bash
# Starts a virtual phone on GitHub. A picture of a person hangs in front of its back camera.
set -eu
sudo chmod 666 /dev/kvm
export ANDROID_AVD_HOME="$RUNNER_TEMP/avd"
mkdir -p "$ANDROID_AVD_HOME"
SDK="$ANDROID_HOME"
export PATH="$SDK/platform-tools:$PATH"
echo "$SDK/platform-tools" >> "$GITHUB_PATH"
IMAGE="system-images;android-34;google_apis;x86_64"
yes 2>/dev/null | "$SDK/cmdline-tools/latest/bin/sdkmanager" emulator platform-tools "$IMAGE" > /dev/null || true
echo no | "$SDK/cmdline-tools/latest/bin/avdmanager" create avd -n phone -k "$IMAGE" -d pixel_6 > /dev/null

ROOM="$SDK/emulator/resources"
sudo cp app/src/test/resources/photos/a_portrait.jpg "$ROOM/person.jpg"
printf '\nposter person\nsize 1.5 2\nposition 0 0 -1.6\nrotation 0 0 0\ndefault person.jpg\n' | sudo tee -a "$ROOM/Toren1BD.posters" > /dev/null

nohup "$SDK/emulator/emulator" -avd phone -no-window -no-audio -no-snapshot -no-boot-anim -gpu swiftshader_indirect \
    -camera-back virtualscene -camera-front emulated -memory 3072 > emulator.log 2>&1 &
timeout 240 bash -c 'until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = 1 ]; do sleep 3; done' || { tail -n 40 emulator.log; exit 1; }
