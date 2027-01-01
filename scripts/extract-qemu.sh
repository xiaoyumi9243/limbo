#!/usr/bin/env bash
set -e
source "$(dirname "$0")/env.sh"

QROOT="$LIMBO_ROOT/qemu"
QVER="11.1.3"
QSRC="$QROOT/qemu-$QVER"
if [ ! -d "$QSRC" ]; then
  if [ -f "$QROOT/qemu-$QVER.tar.xz" ]; then
    tar -xf "$QROOT/qemu-$QVER.tar.xz" -C "$QROOT"
  else
    PARTS=("$QROOT"/qemu-$QVER.tar.xz.part-*)
    if [ ! -e "${PARTS[0]}" ]; then
      echo "QEMU $QVER source archive not found in $QROOT" >&2
      exit 1
    fi
    cat "${PARTS[@]}" > "$QROOT/qemu-$QVER.tar.xz"
    tar -xf "$QROOT/qemu-$QVER.tar.xz" -C "$QROOT"
  fi
  ( cd "$QSRC" && patch -p1 < "$QROOT/qemu-$QVER-limbo.patch" )
  if [ -d "$QROOT/subprojects/dtc" ]; then
    mkdir -p "$QSRC/subprojects"
    if [ ! -d "$QSRC/subprojects/dtc" ]; then
      cp -a "$QROOT/subprojects/dtc" "$QSRC/subprojects/dtc"
    fi
  fi
fi
echo "QEMU source: $QSRC"
