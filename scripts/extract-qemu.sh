#!/usr/bin/env bash
set -e
source "$(dirname "$0")/env.sh"

QROOT="$LIMBO_ROOT/qemu"
QSRC="$QROOT/qemu-9.2.4"
if [ ! -d "$QSRC" ]; then
  # The upstream QEMU tarball is stored as split parts to stay under
  # GitHub's per-file size limit; a single tarball is also accepted.
  if [ -f "$QROOT/qemu-9.2.4.tar.xz" ]; then
    tar -xf "$QROOT/qemu-9.2.4.tar.xz" -C "$QROOT"
  else
    cat "$QROOT"/qemu-9.2.4.tar.xz.part-* | tar -xJf - -C "$QROOT"
  fi
  ( cd "$QSRC" && patch -p1 < "$QROOT/qemu-9.2.4-limbo.patch" )
  if [ -d "$QROOT/subprojects/dtc" ]; then
    mkdir -p "$QSRC/subprojects"
    if [ ! -d "$QSRC/subprojects/dtc" ]; then
      cp -a "$QROOT/subprojects/dtc" "$QSRC/subprojects/dtc"
    fi
  fi
fi
echo "QEMU source: $QSRC"
