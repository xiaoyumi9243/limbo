#!/usr/bin/env bash
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
MODE="full"
for arg in "$@"; do
  case "$arg" in
    --quick|--app-only) MODE="quick" ;;
    --full) MODE="full" ;;
    -h|--help)
      echo "usage: $0 [--quick|--app-only]"
      echo "  --quick      use the prebuilt native libraries in app/jniLibs and only build the APK"
      echo "  (default)    rebuild SDL2, JNI libs, QEMU and the APK from source"
      exit 0 ;;
    *) echo "unknown option: $arg" >&2; exit 2 ;;
  esac
done

source "$HERE/env.sh"
echo "LIMBO_ROOT=$LIMBO_ROOT"
echo "ANDROID_HOME=$ANDROID_HOME"
echo "NDK=$NDK"
echo "QEMU_NDK=$QEMU_NDK"
echo "JAVA_HOME=${JAVA_HOME:-<system java>}"

if [ "$MODE" = "quick" ]; then
  "$HERE/build-app.sh"
  exit 0
fi

"$HERE/extract-qemu.sh"
"$HERE/build-sdl.sh"
"$HERE/build-native.sh"
"$HERE/build-qemu.sh"
"$HERE/build-app.sh"
