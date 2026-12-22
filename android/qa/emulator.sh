#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p out/shots
export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
export ANDROID_AVD_HOME="$RUNNER_TEMP/avd"
mkdir -p "$ANDROID_AVD_HOME"
package=io.github.kostr2007.luma
image="system-images;android-34;default;x86_64"
sdkmanager "$image" 'emulator' 'platform-tools' > "$RUNNER_TEMP/sdk.log"
echo no | avdmanager create avd -n luma -k "$image" -d pixel_5
emulator -avd luma -no-window -no-snapshot -no-boot-anim -no-audio -gpu swiftshader_indirect -camera-back none -camera-front none > "$RUNNER_TEMP/emulator.log" 2>&1 &
emu=$!
trap 'tail -20 "$RUNNER_TEMP/emulator.log"; kill "$emu" || true' EXIT
timeout 130 adb wait-for-device
for i in {1..120}; do
  if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]]; then break; fi
  sleep 2
done
adb shell input keyevent 82
adb shell settings put system accelerometer_rotation 0
adb install out/qa.apk
launch() {
  adb shell am force-stop "$package"
  adb shell am start -W -n "$package/.MainActivity"
  sleep 2
}
capture() {
  sleep 1
  adb exec-out screencap -p > "out/shots/$1.png"
  adb shell pidof "$package"
}
adb shell wm density 420
adb shell wm size 1080x2340
launch
capture portrait
adb shell input tap 540 1750
adb shell input tap 360 1160
capture played
adb shell input tap 416 2090
capture lab
adb shell input keyevent 4
adb shell wm size 720x1280
adb shell wm density 320
launch
capture compact
adb shell settings put system user_rotation 1
capture landscape
adb logcat -d -b crash >out/shots/crash.log
if grep -q "$package" out/shots/crash.log; then cat out/shots/crash.log; exit 1; fi
