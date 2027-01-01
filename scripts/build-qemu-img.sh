#!/usr/bin/env bash
set -e
source "$(dirname "$0")/env.sh"
source "$(dirname "$0")/extract-qemu.sh" >/dev/null

QSRC="$LIMBO_ROOT/qemu/qemu-11.1.3"
B="$OUT/qemu-img-build"
WT="$OUT/toolchain"
PREFIX="$LIMBO_ROOT/prebuilt/qemu-deps"
COMPAT="$LIMBO_ROOT/prebuilt/compat-libs/arm64-v8a"
mkdir -p "$B" "$WT"

# Same generated wrappers as build-qemu.sh; kept idempotent so this script
# can also be run on its own.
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
# pkg-config is taken from PATH: meson exports PKG_CONFIG pointing at this
# wrapper, so ${PKG_CONFIG} here would recurse into itself.
cat > "$WT/aarch64-linux-android-pkg-config" <<WRAP
#!/bin/sh
PKG_CONFIG_PATH="$PREFIX/lib/pkgconfig\${PKG_CONFIG_PATH:+:\$PKG_CONFIG_PATH}" \\
  exec pkg-config "\$@"
WRAP
chmod +x "$WT"/aarch64-linux-android-*
export PKG_CONFIG_PATH="$PREFIX/lib/pkgconfig"
# Restrict pkg-config to the cross prefix: letting it fall back to the host
# package database makes QEMU pick up host-only deps (libcurl, libselinux,
# libzstd ...) and inject /usr/include paths into the Android compile.
export PKG_CONFIG_LIBDIR="$PREFIX/lib/pkgconfig"

if [ ! -f "$B/build.ninja" ]; then
  ( cd "$B" && "$QSRC/configure" \
      --target-list= --disable-system --enable-tools \
      --without-default-features \
      --disable-vhost-user --disable-vhost-user-blk-server \
      --disable-docs --disable-werror --disable-pie --disable-strip \
      --disable-debug-info \
      --cross-prefix="$WT/aarch64-linux-android-" \
      --cc="$WT/aarch64-linux-android-gcc" \
      --cxx="$WT/aarch64-linux-android-g++" \
      --host-cc="${HOST_CC:-cc}" \
      --extra-cflags="-D__LIMBO__ -fPIC" \
      --extra-ldflags="-L$COMPAT -Wl,--no-as-needed -lcompat-limbo -lcompat-musl" \
      --prefix="$OUT/qemu-img-install" )
fi

ninja -C "$B" qemu-img
mkdir -p "$OUT/qemu-img"
cp "$B/qemu-img" "$OUT/qemu-img/qemu-img"
"$QEMU_TOOL/llvm-strip" --strip-unneeded "$OUT/qemu-img/qemu-img"
echo "qemu-img: $OUT/qemu-img/qemu-img"
