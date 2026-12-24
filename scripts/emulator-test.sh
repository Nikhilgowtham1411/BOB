#!/usr/bin/env bash
# Runs the device tests and collects screenshots even when they fail.
set -u
status=0
./gradlew :app:installDebug :app:installDebugAndroidTest || exit 1
adb shell am instrument -w com.nikhil.bob.test/androidx.test.runner.AndroidJUnitRunner | tee instrument.txt
grep -q '^OK (' instrument.txt || status=1
mkdir -p screens
adb pull /data/local/tmp/bob-screens/. screens/ || true
cp instrument.txt screens/
adb logcat -d -s AndroidRuntime:E > screens/crashes.txt || true
exit $status
