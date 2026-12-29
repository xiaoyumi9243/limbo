#!/usr/bin/env bash
set -e
source "$(dirname "$0")/env.sh"
source "$(dirname "$0")/extract-qemu.sh" >/dev/null
OUT_NATIVE="$OUT/native"
LIBS="$OUT_NATIVE/libs"
mkdir -p "$OUT_NATIVE/obj" "$LIBS"
"$NDK/ndk-build" \
  NDK_PROJECT_PATH="$LIMBO_ROOT/native" \
  APP_BUILD_SCRIPT="$LIMBO_ROOT/native/jni/Android.mk" \
  NDK_OUT="$OUT_NATIVE/obj" NDK_LIBS_OUT="$LIBS" \
  APP_ABI=arm64-v8a APP_PLATFORM=android-26 NDK_ROOT="$NDK" -j"$(nproc)"

DEST="$LIMBO_ROOT/app/limbo-android-x86/src/main/jniLibs/arm64-v8a"
mkdir -p "$DEST"
for lib in "$LIBS/arm64-v8a/"*.so; do
  cp "$lib" "$DEST/"
done
echo "native libs -> $DEST"
