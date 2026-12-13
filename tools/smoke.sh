#!/usr/bin/env bash
set -euxo pipefail
mkdir -p /tmp/vios-smoke
trap 'adb logcat -d > /tmp/vios-smoke/logcat.txt || true; adb shell dumpsys accessibility > /tmp/vios-smoke/accessibility.txt || true' EXIT
adb install -r ViOS.apk
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am start -W -n dev.edgevolume.universal/.MainActivity
adb shell settings put secure enabled_accessibility_services dev.edgevolume.universal/dev.edgevolume.universal.VolumeService
adb shell settings put secure accessibility_enabled 1
for i in $(seq 1 20); do
  if adb logcat -d -s ViOS:I | grep -q 'Connected; observing native volume'; then break; fi
  sleep 1
done
adb logcat -d -s ViOS:I | tee /tmp/vios-smoke/vios.txt | grep 'Connected; observing native volume'
# MainActivity routes hardware volume to media, so either direction should change a non-fixed stream.
for key in KEYCODE_VOLUME_DOWN KEYCODE_VOLUME_UP KEYCODE_VOLUME_UP; do
  adb shell input keyevent "$key"
  sleep 1
done
adb logcat -d -s ViOS:I | grep 'Native volume change detected'
adb logcat -d -s ViOS:I | grep 'Overlay frame drawn'

adb logcat -d -s ViOS:I | grep -E 'Opening motion frames: ([2-9]|[1-9][0-9]+)$'
