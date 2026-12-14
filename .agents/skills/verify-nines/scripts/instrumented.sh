#!/usr/bin/env bash
# Run the instrumented tests in apksim, on a clean data dir of their own.
#   instrumented.sh                  every test
#   instrumented.sh <class>[#test]   one class or test, by its full name
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}" ANDROID_CLI_APKSIM=1
instance=nines-instrumented
apks=app/build/outputs/apk
tmp="${TMPDIR:-/tmp}"
log="$(mktemp "${tmp%/}/nines-instrumented.XXXXXX")"
sim() { android apksim -- "$@" >>"$log" 2>&1; }
fail() { echo "$1, see $log" >&2; exit 1; }

./gradlew :app:assembleDebug :app:assembleDebugAndroidTest -q
rm -rf "$HOME/.apksim/run/$instance"
sim install --instance "$instance" "$apks/debug/app-debug.apk" || fail "could not install Nines in apksim"
sim install --instance "$instance" "$apks/androidTest/debug/app-debug-androidTest.apk" || fail "could not install the tests in apksim"
sim am --instance "$instance" instrument -w ${1:+-e class "$1"} --timeout 300 \
  dev.dhev.nines.test/androidx.test.runner.AndroidJUnitRunner || true

grep -E '^OK \([1-9][0-9]* tests?\)' "$log" && exit 0
grep -E '^[0-9]+\) |^Tests run|^INSTRUMENTATION_|^Process crashed' "$log" | sort -u || true
fail "instrumented tests did not pass"
