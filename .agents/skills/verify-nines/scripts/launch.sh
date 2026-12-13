#!/usr/bin/env bash
# Build the debug APK and start it on an attached device, or in apksim when there is none.
#   launch.sh [--apksim]    --apksim ignores attached devices
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
cd "$(git rev-parse --show-toplevel)"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
./gradlew :app:assembleDebug -q
exec python3 "$here/target.py" launch app/build/outputs/apk/debug/app-debug.apk "$@"
