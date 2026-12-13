#!/usr/bin/env bash
# Read-only: is there somewhere to run Nines, and a usable JDK?
set -u
cd "$(git rev-parse --show-toplevel)"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
ADB="$ANDROID_HOME/platform-tools/adb"
ok(){ echo "ok   $1"; }; bad(){ echo "FAIL $1"; fail=1; }; fail=0
if [ -x "$ADB" ] && "$ADB" devices | awk 'NR>1 && $2=="device"' | grep -q .; then ok "device attached"
elif ANDROID_CLI_APKSIM=1 android --help 2>&1 | grep -qE '^ +apksim '; then ok "no device, apksim available"
else bad "no device and no apksim: attach a phone with USB debugging, or run 'android update'"; fi
java -XshowSettings:properties -version 2>&1 | grep -q "java.vendor.*GraalVM" && bad "java is GraalVM: its jlink breaks the Android build; use a full JDK 25" || ok "java is not GraalVM"
exit $fail
