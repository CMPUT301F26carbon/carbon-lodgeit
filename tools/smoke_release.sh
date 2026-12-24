#!/bin/bash
# smoke_release.sh (Rayner)
#
# Purpose: installs the shrunk release build on the running emulator and checks that it opens on its
# first screen, because shrinking can break an app in ways the other tests don't see. It signs with
# a throwaway key made for this run.
#
# Usage: ./gradlew :app:assembleRelease && bash tools/smoke_release.sh

set -euo pipefail
app=com.carbon.events
apk=app/build/outputs/apk/release/app-release-unsigned.apk
work=$(mktemp -d)
signed=$work/release.apk
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
"$tools/zipalign" -f 4 "$apk" "$signed"
keytool -genkeypair -keystore "$work/key.jks" -storepass smoke-test -alias smoke -keyalg RSA -keysize 2048 -validity 2 -dname CN=smoke
"$tools/apksigner" sign --ks "$work/key.jks" --ks-pass pass:smoke-test "$signed"

adb uninstall "$app" >/dev/null 2>&1 || true
adb install "$signed"
adb logcat -c
adb shell am start -W -n "$app/.MainActivity"
for _ in $(seq 1 30); do
  adb shell uiautomator dump /sdcard/screen.xml >/dev/null 2>&1 || true
  if adb shell cat /sdcard/screen.xml 2>/dev/null | grep -q "I already have an account"; then
    adb shell pidof "$app" >/dev/null && echo "The release build opens on the welcome screen." && exit 0
  fi
  sleep 2
done
echo "The release build didn't reach the welcome screen."
adb logcat -d -s AndroidRuntime:E LodgeIt:V | tail -60
exit 1
