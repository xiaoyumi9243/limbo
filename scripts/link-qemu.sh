#!/usr/bin/env bash
set -e
source "$(dirname "$0")/env.sh"

TGT="${1:?usage: link-qemu.sh x86_64|aarch64}"
B="$LIMBO_ROOT/qemu/qemu-9.2.4/build"
OUTL="$OUT/qemu-link/$TGT"
TOOL="$QEMU_TOOL"
CC="$TOOL/aarch64-linux-android21-clang++"
PREFIX="$LIMBO_ROOT/prebuilt/qemu-deps"
COMPAT="$LIMBO_ROOT/prebuilt/compat-libs/arm64-v8a"
APPDEST="$LIMBO_ROOT/app/limbo-android-x86/src/main/jniLibs/arm64-v8a"
mkdir -p "$OUTL"
cd "$B"

ninja -t commands "qemu-system-$TGT" > "$OUTL/cmd.txt"
python3 - "$OUTL" <<'PY'
import os, sys
out = sys.argv[1]
line = open(os.path.join(out, 'cmd.txt')).read().strip().splitlines()[-1]
objs = [t for t in line.split() if t.endswith('.o') and 'system_main.c.o' not in t]
open(os.path.join(out, 'objs.txt'), 'w').write('\n'.join(objs))
print('objects:', len(objs))
PY

REDIR="--redefine-sym open=android_open \
--redefine-sym fopen=android_fopen \
--redefine-sym close=android_close \
--redefine-sym stat=android_stat \
--redefine-sym mkstemp=android_mkstemp \
--redefine-sym __open_2=android_open"

rm -f "$OUTL/libqemu-big.a"
"$TOOL/llvm-ar" rcs "$OUTL/libqemu-big.a" $(cat "$OUTL/objs.txt")
"$TOOL/llvm-objcopy" $REDIR "$OUTL/libqemu-big.a" "$OUTL/libqemu-big-r.a"
mv "$OUTL/libqemu-big-r.a" "$OUTL/libqemu-big.a"

# libqemuutil is a thin archive; flatten it before symbol rewriting.
rm -rf "$OUTL/util"; mkdir -p "$OUTL/util"
for m in $("$TOOL/llvm-ar" t libqemuutil.a); do
  if [ -f "$m" ]; then cp "$m" "$OUTL/util/$(basename "$m")"; else cp "$B/$m" "$OUTL/util/$(basename "$m")"; fi
done
rm -f "$OUTL/libqemuutil.a"
"$TOOL/llvm-ar" rcs "$OUTL/libqemuutil.a" "$OUTL"/util/*.o
"$TOOL/llvm-objcopy" $REDIR "$OUTL/libqemuutil.a" "$OUTL/libqemuutil-r.a"
mv "$OUTL/libqemuutil-r.a" "$OUTL/libqemuutil.a"

"$CC" -shared -o "$OUTL/libqemu-system-$TGT.so" \
  -Wl,-soname,libqemu-system-$TGT.so -Wl,-z,noexecstack -Wl,-z,relro -Wl,-z,now \
  -Wl,--whole-archive "$OUTL/libqemu-big.a" -Wl,--no-whole-archive \
  -Wl,--start-group "$OUTL/libqemuutil.a" subprojects/dtc/libfdt/libfdt.a -Wl,--end-group \
  -L"$COMPAT" -Wl,--no-as-needed -lcompat-limbo -lcompat-musl -Wl,--as-needed \
  -L"$PREFIX/lib" -lglib-2.0 -lgobject-2.0 -lgthread-2.0 -lgmodule-2.0 -lpixman-1 -lSDL2 \
  "$LIMBO_ROOT/prebuilt/qemu-deps-static/lib/libslirp.a" -lz \
  -lm -ldl -llog -landroid -latomic
echo "OK $TGT: $OUTL/libqemu-system-$TGT.so"
