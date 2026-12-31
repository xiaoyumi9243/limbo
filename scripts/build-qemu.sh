#!/usr/bin/env bash
set -e
source "$(dirname "$0")/env.sh"
source "$(dirname "$0")/extract-qemu.sh" >/dev/null

QSRC="$LIMBO_ROOT/qemu/qemu-9.2.4"
QB="$QSRC/build"
WT="$OUT/toolchain"
mkdir -p "$WT" "$QB"

# Cross wrappers are generated from the NDK found in the environment; no
# developer-machine path is stored in the source tree.
cat > "$WT/aarch64-linux-android-gcc" <<WRAP
#!/bin/sh
exec "$QEMU_TOOL/aarch64-linux-android21-clang" "\$@"
WRAP
cat > "$WT/aarch64-linux-android-g++" <<WRAP
#!/bin/sh
exec "$QEMU_TOOL/aarch64-linux-android21-clang++" "\$@"
WRAP
for tool in ar nm objcopy ranlib strip; do
cat > "$WT/aarch64-linux-android-$tool" <<WRAP
#!/bin/sh
exec "$QEMU_TOOL/llvm-$tool" "\$@"
WRAP
done
# NOTE: pkg-config is resolved from PATH on purpose. Meson exports PKG_CONFIG
# pointing at this wrapper, so honouring ${PKG_CONFIG} here would recurse into
# itself (exec: Argument list too long).
cat > "$WT/aarch64-linux-android-pkg-config" <<WRAP
#!/bin/sh
PKG_CONFIG_PATH="$PREFIX/lib/pkgconfig\${PKG_CONFIG_PATH:+:\$PKG_CONFIG_PATH}" \\
  exec pkg-config "\$@"
WRAP
chmod +x "$WT"/aarch64-linux-android-*

export PKG_CONFIG_PATH="$PREFIX/lib/pkgconfig"
export PKG_CONFIG_LIBDIR="$PREFIX/lib/pkgconfig"
export PATH="$WT:$PATH"

if [ ! -f "$QB/build.ninja" ] || ! grep -q "aarch64-softmmu" "$QB/config-host.mak" 2>/dev/null; then
  ( cd "$QB" && "$QSRC/configure" \
      --target-list=x86_64-softmmu,aarch64-softmmu \
      --cross-prefix="$WT/aarch64-linux-android-" \
      --cc="$WT/aarch64-linux-android-gcc" \
      --cxx="$WT/aarch64-linux-android-g++" \
      --host-cc="${HOST_CC:-cc}" \
      --extra-cflags="-D__LIMBO__ -fPIC" \
      --audio-drv-list=sdl \
      --disable-werror --disable-docs --disable-tools \
      --without-default-features --enable-tcg --enable-kvm --enable-slirp \
      --enable-vnc --enable-sdl --enable-pixman \
      --disable-pie --disable-strip --disable-debug-info \
      --prefix="$OUT/qemu-install" )
fi

# The qemu-system-* executables themselves are never shipped: link-qemu.sh
# re-links the object files into libqemu-system-*.so. On Android the final
# executable link cannot succeed (no main(), no openpty()/shm_* in libc), so
# keep going after that failure instead of stopping the whole build.
# Build only the two system-emulator static libraries: the standalone qemu-system-*
# executables and test binaries are never shipped and fail to link on Android anyway.
ninja -C "$QB" -j"${QEMU_JOBS:-$(nproc)}" -k 0 libqemuutil.a libqemu-x86_64-softmmu.a libqemu-aarch64-softmmu.a || echo "ninja reported errors; continuing with object files" >&2
# All compilation must have produced its objects before we link the .so files.
[ -f "$QB/libqemu-x86_64-softmmu.a.p/hw_i386_pc.c.o" ] || { echo "missing objects for x86_64" >&2; exit 1; }
[ -f "$QB/libqemu-aarch64-softmmu.a.p/hw_arm_virt.c.o" ] || { echo "missing objects for aarch64" >&2; exit 1; }
"$LIMBO_ROOT/scripts/link-qemu.sh" x86_64
"$LIMBO_ROOT/scripts/link-qemu.sh" aarch64
"$LIMBO_ROOT/scripts/build-qemu-img.sh"

DEST="$LIMBO_ROOT/app/limbo-android-x86/src/main/jniLibs/arm64-v8a"
cp "$OUT/qemu-link/x86_64/libqemu-system-x86_64.so" "$DEST/"
cp "$OUT/qemu-link/aarch64/libqemu-system-aarch64.so" "$DEST/"
rm -f "$DEST/libqemu-system-i386.so"
cp "$OUT/qemu-img/qemu-img" "$DEST/libqemu-img.so"
echo "QEMU libraries -> $DEST"
