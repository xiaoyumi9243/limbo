#!/usr/bin/env bash
# Common environment discovery. All paths are derived from this file location;
# no developer-specific absolute path is baked into the sources.
set -e

LIMBO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export LIMBO_ROOT

# --- Android SDK -----------------------------------------------------------
if [ -z "${ANDROID_HOME:-}" ]; then
  for candidate in "$HOME/Android/Sdk" "$HOME/android-sdk" "$HOME/sdk" "$HOME/Library/Android/sdk"; do
    if [ -d "$candidate" ]; then ANDROID_HOME="$candidate"; break; fi
  done
fi
if [ -z "${ANDROID_HOME:-}" ]; then
  echo "ANDROID_HOME is not set and no SDK was found in the usual locations." >&2
  echo "Set ANDROID_HOME to your Android SDK directory." >&2
  exit 1
fi
export ANDROID_HOME

# --- NDK (the app/JNI and SDL use r21e; QEMU can use a newer NDK) ----------
if [ -z "${ANDROID_NDK_HOME:-}" ]; then
  if [ -d "$ANDROID_HOME/ndk/21.4.7075529" ]; then
    ANDROID_NDK_HOME="$ANDROID_HOME/ndk/21.4.7075529"
  else
    ANDROID_NDK_HOME="$(find "$ANDROID_HOME/ndk" -maxdepth 1 -mindepth 1 -type d 2>/dev/null | sort -V | head -1)"
  fi
fi
if [ -z "${ANDROID_NDK_HOME:-}" ] || [ ! -d "$ANDROID_NDK_HOME" ]; then
  echo "ANDROID_NDK_HOME is not set and no NDK was found under $ANDROID_HOME/ndk." >&2
  exit 1
fi
export ANDROID_NDK_HOME
export NDK="$ANDROID_NDK_HOME"

HOST_TAG="linux-x86_64"
case "$(uname -s)-$(uname -m)" in
  Darwin-arm64) HOST_TAG="darwin-x86_64" ;;
  Darwin-x86_64) HOST_TAG="darwin-x86_64" ;;
  Linux-aarch64|Linux-arm64) HOST_TAG="linux-x86_64" ;;
esac
export NDK_LLVM_TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/$HOST_TAG"
export NDK_TOOL="$NDK_LLVM_TOOLCHAIN/bin"
export NDK_ROOT="$NDK"

# QEMU is built with NDK r27 in the reference build. Set QEMU_NDK_HOME to
# override; otherwise r27c is preferred, then the newest installed NDK.
if [ -n "${QEMU_NDK_HOME:-}" ]; then
  QEMU_NDK="$QEMU_NDK_HOME"
elif [ -d "$ANDROID_HOME/ndk/android-ndk-r27c" ]; then
  QEMU_NDK="$ANDROID_HOME/ndk/android-ndk-r27c"
else
  QEMU_NDK="$(find "$ANDROID_HOME/ndk" -maxdepth 1 -mindepth 1 -type d 2>/dev/null | sort -V | tail -1)"
fi
export QEMU_NDK
export QEMU_LLVM_TOOLCHAIN="$QEMU_NDK/toolchains/llvm/prebuilt/$HOST_TAG"
export QEMU_TOOL="$QEMU_LLVM_TOOLCHAIN/bin"

# --- JDK / build tools ----------------------------------------------------
if [ -z "${JAVA_HOME:-}" ]; then
  if command -v java >/dev/null 2>&1; then
    JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")"
    export JAVA_HOME
  fi
fi
export PATH="$JAVA_HOME/bin:$PATH"

BUILD_TOOLS="$(find "$ANDROID_HOME/build-tools" -maxdepth 1 -mindepth 1 -type d 2>/dev/null | sort -V | tail -1)"
export BUILD_TOOLS

export PREFIX="$LIMBO_ROOT/prebuilt/qemu-deps"
export PREFIX_STATIC="$LIMBO_ROOT/prebuilt/qemu-deps-static"
export OUT="$LIMBO_ROOT/build-out"
mkdir -p "$OUT"
