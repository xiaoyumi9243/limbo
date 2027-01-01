# 预编译库说明

本目录包含构建 QEMU 时所需的 Android arm64-v8a 预编译依赖与链接前缀：

- `qemu-deps/`：由 `third_party/` 中 glib 2.78.6、pixman 0.40.0、libffi 3.3、libiconv 1.17、pcre2 10.42、zlib 1.3.1、libslirp 4.7.0、libepoxy 1.5.10、virglrenderer 1.1.0 及 `sdl/SDL-release-2.0.8` 交叉编译得到的头文件、共享库与 pkg-config 文件。pkg-config 的 `prefix` 使用 `${pcfiledir}/../..`，目录可整体移动。
- `qemu-deps-static/`：含静态库 `libslirp.a` 的链接前缀，供 `scripts/link-qemu.sh` 使用。
- `compat-libs/arm64-v8a/`：`compat-limbo`、`compat-musl`、`compat-SDL2-ext`、`liblimbo` 等预编译库，对应源码位于 `app/limbo-android-lib/src/main/jni/compat/` 与 `native/jni/`，可使用 `scripts/build-native.sh` 重新编译。

应用模块中的 `app/limbo-android-x86/src/main/jniLibs/arm64-v8a/` 同样提供预编译原生库，对应源码与构建脚本如下：

| 库 | 源码 / 构建方式 |
| --- | --- |
| `libSDL2.so` | `sdl/SDL-release-2.0.8/`，`scripts/build-sdl.sh` |
| `libqemu-system-x86_64.so`、`libqemu-system-aarch64.so` | `qemu/qemu-11.1.3.tar.xz` + `qemu/qemu-11.1.3-limbo.patch`，`scripts/build-qemu.sh`、`scripts/link-qemu.sh` |
| `libqemu-img.so` | 同上，`scripts/build-qemu-img.sh` |
| `libcompat-*.so`、`liblimbo.so` | `native/jni/` + `app/limbo-android-lib/src/main/jni/compat/`，`scripts/build-native.sh` |

执行 `./scripts/build-all.sh --quick` 会直接使用这些预编译库打包 APK；执行 `./scripts/build-all.sh` 会从源码重新编译并覆盖相应的预编译库。各依赖的许可证与上游源码见 `LICENSES/README.md` 与 `third_party/README.md`。
