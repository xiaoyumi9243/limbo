#!/usr/bin/env bash
set -e
source "$(dirname "$0")/env.sh"

cd "$LIMBO_ROOT/app"
# local.properties is machine specific and is generated here, never shipped.
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties

if [ -n "${GRADLE_BIN:-}" ]; then
  GRADLE_CMD="$GRADLE_BIN"
elif [ -x ./gradlew ]; then
  GRADLE_CMD="./gradlew"
else
  GRADLE_CMD="gradle"
fi

"$GRADLE_CMD" :limbo-android-x86:assembleRelease --no-daemon --no-watch-fs

APK="limbo-android-x86/build/outputs/apk/release/limbo-android-x86-release.apk"
[ -f "$APK" ] || { echo "APK not found at $APK" >&2; exit 1; }

if [ -x "$BUILD_TOOLS/apksigner" ]; then
  "$BUILD_TOOLS/apksigner" verify --print-certs "$APK" >/dev/null
fi

mkdir -p "$LIMBO_ROOT/dist"
cp "$APK" "$LIMBO_ROOT/dist/limbo-android-x86-release.apk"
echo "APK: $LIMBO_ROOT/dist/limbo-android-x86-release.apk"
