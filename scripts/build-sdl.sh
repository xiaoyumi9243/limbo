#!/usr/bin/env bash
set -e
source "$(dirname "$0")/env.sh"

SDL="$LIMBO_ROOT/sdl/SDL-release-2.0.8"
OBJ="$OUT/sdl-obj"
LIBS="$OUT/sdl-libs"
mkdir -p "$OBJ" "$LIBS"
"$NDK/ndk-build" \
  NDK_PROJECT_PATH="$SDL" \
  APP_BUILD_SCRIPT="$SDL/Android.mk" \
  NDK_OUT="$OBJ" NDK_LIBS_OUT="$LIBS" \
  APP_ABI=arm64-v8a APP_PLATFORM=android-21 -j"$(nproc)"

mkdir -p "$LIMBO_ROOT/app/limbo-android-x86/src/main/jniLibs/arm64-v8a"
cp "$LIBS/arm64-v8a/libSDL2.so" "$LIMBO_ROOT/app/limbo-android-x86/src/main/jniLibs/arm64-v8a/"
"$NDK_TOOL/llvm-strip" --strip-unneeded \
  "$LIMBO_ROOT/app/limbo-android-x86/src/main/jniLibs/arm64-v8a/libSDL2.so" || true
echo "SDL2: $LIMBO_ROOT/app/limbo-android-x86/src/main/jniLibs/arm64-v8a/libSDL2.so"
