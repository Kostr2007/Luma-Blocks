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
adb exec-out screencap -p > out/shots/effects.png
capture played
adb shell input tap 662 2100
capture undo
adb shell input swipe 543 1755 480 1300 600
capture dragged
adb shell input tap 416 2090
capture lab
adb shell input tap 949 494
adb shell input swipe 538 1330 686 1330 500
capture edit
adb shell input tap 543 2070
sleep 3
adb exec-out screencap -p >out/shots/picker.png
adb shell uiautomator dump /sdcard/picker.xml
adb pull /sdcard/picker.xml out/shots/
# Click the system document provider's Save button, if present.
point=$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
for v in ET.parse("out/shots/picker.xml").iter("node"):
    if v.get("text","").lower()=="save" and v.get("enabled")=="true":
        a,b,c,d=map(int,re.findall(r'\d+',v.get("bounds")))
        print((a+c)//2,(b+d)//2)
        break
PY
)
if [[ -n "$point" ]]; then
  adb shell input tap $point
  sleep 2
  adb shell ls /sdcard/Download/
  adb pull /sdcard/Download/Luma-hover.wav out/shots/
else
  adb shell input keyevent 4
fi
adb shell dumpsys gfxinfo "$package" > out/shots/gfx.txt
launch
sleep 3
tap() {
    adb shell input tap "$1" "$2"
    sleep 1
}
tap 674 230
capture skins
tap 540 1150
capture paper
tap 674 230
tap 540 1405
capture aurora
tap 178 2090
capture modes
tap 540 1430
capture draft
tap 770 1790
capture reroll
tap 540 1040
capture run
tap 660 2090
capture pack
tap 300 1830
capture links
adb shell input keyevent 4
sleep 1
tap 178 2090
tap 540 1170
capture sprint
tap 178 2090
tap 540 910
capture restored
tap 968 231
capture pause
adb shell input keyevent 4
adb shell wm size 720x1280
adb shell wm density 320
launch
capture compact
adb shell input tap 609 128
capture small_pause
adb shell input keyevent 4
sleep 1
launch
adb shell wm size 1280x720
launch
sleep 5
capture landscape
adb logcat -d -b crash >out/shots/crash.log
if grep -q "$package" out/shots/crash.log; then cat out/shots/crash.log; exit 1; fi
python3 - <<'PY'
import struct, wave
with open('out/shots/landscape.png','rb') as f:
    f.seek(16)
    width,height=struct.unpack('>II',f.read(8))
    assert width>height,"Emulator did not rotate"
with wave.open('out/shots/Luma-hover.wav','rb') as audio:
    assert audio.getnchannels()==1 and audio.getframerate()==44100 and audio.getnframes()>0
PY
