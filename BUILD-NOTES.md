# 构建说明与技术记录

## 产物

- `dist/limbo-android-x86-release.apk`
- 包名：`com.xiaoyumi.limbo`
- versionCode：`60201`
- versionName：`6.0.1-x86-qemu6.2`
- minSdk：24；targetSdk：29
- 原生 ABI：`arm64-v8a`
- 主要原生库：`libqemu-system-x86_64.so`、`libqemu-system-i386.so`、`libqemu-img.so`、`libSDL2.so` 及 compat 系列

本地构建使用标准 Android debug 签名配置，生成的 APK 可直接安装用于测试。

## 参考工具链

| 组件 | 版本 |
| --- | --- |
| JDK | Temurin 17.0.13 |
| Android SDK | Platform 37.1、Build-Tools 37.0.0、platform-tools |
| 应用 / SDL / JNI NDK | r21e（`21.4.7075529`） |
| QEMU NDK | r27c |
| Gradle | 9.9.2（Wrapper） |
| Android Gradle Plugin | 9.5.2 |
| Kotlin | 2.4.21 |
| 其他 | Python 3、Meson、Ninja、pkg-config、patch、tar、xz、make |

## 构建流程

```bash
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/21.4.7075529"
export QEMU_NDK_HOME="$ANDROID_HOME/ndk/android-ndk-r27c"
export JAVA_HOME=/path/to/jdk-17

./scripts/build-all.sh          # 全量：QEMU 解压 -> SDL2 -> JNI -> QEMU -> APK
./scripts/build-all.sh --quick  # 仅用包内预编译原生库打包 APK
```

单步脚本：`extract-qemu.sh`、`build-sdl.sh`、`build-native.sh`、`build-qemu.sh`、`build-qemu-img.sh`、`link-qemu.sh`、`build-app.sh`。其中 `extract-qemu.sh` 会自动拼接 `qemu/qemu-9.2.4.tar.xz.part-*` 分卷后解压。

## 构建过程中处理的要点

1. **pkg-config 包装脚本递归**
   `scripts/build-qemu.sh` 与 `build-qemu-img.sh` 生成的 `aarch64-linux-android-pkg-config` 包装脚本直接从 `PATH` 调用 `pkg-config`。Meson 会把 `PKG_CONFIG` 指向该包装脚本自身，若包装脚本再执行 `${PKG_CONFIG}` 会发生递归并报 `exec: Argument list too long`。

2. **QEMU 可执行文件链接失败但对象文件可用**
   在 Android 上 `qemu-system-x86_64` 可执行文件因缺少 `main` / `openpty` / `shm_open` 无法完成最终链接，但实际交付的是由对象文件重新链接出的 `libqemu-system-*.so`。因此 `build-qemu.sh` 使用 `ninja -k 0`，随后校验 `x86_64` 与 `i386` 的关键对象文件存在，再由 `link-qemu.sh` 链接共享库。

3. **`qemu-img` 的 pkg-config 隔离**
   `build-qemu-img.sh` 设置 `PKG_CONFIG_LIBDIR` 限定到 `prebuilt/qemu-deps/lib/pkgconfig`，避免回落到宿主包数据库而混入 `libcurl`、`libselinux`、`libzstd` 等宿主依赖和宿主头文件。

4. **宿主侧显示尺寸与坐标映射**
   - SDL Android 后端补充 `GL_GetDrawableSize` 与 `SetWindowSize` 实现：向 QEMU 报告真实 Surface 尺寸，并保持窗口尺寸与 Surface 一致，避免画面只占据中间区域或出现大黑边。
   - QEMU `ui/sdl2.c` 在发送绝对鼠标事件前，根据 SDL 渲染区域的 letterbox 偏移与缩放把窗口坐标换算为客户机坐标。
   - 对应修改位于 `sdl/patches/sdl2-2.0.8-limbo.patch` 与 `qemu/qemu-9.2.4-limbo.patch`。

5. **刷新间隔运行时配置**
   QEMU `ui/console.c` 导出 `gui_refresh_interval_default` / `gui_refresh_interval_idle`，`ui/sdl2.c` 在轮询时应用运行时值，使应用可以调整渲染刷新率。

6. **SDK 与 Gradle 配置**
   工程使用 `compileSdk 37`、`compileSdkMinor 1`，需要 Android SDK Platform 37.1；`compileSdkMinor` 需要较新的 Android Gradle Plugin（当前为 9.5.2）。构建脚本会在 `app/local.properties` 写入当前 `ANDROID_HOME`，该文件为机器相关文件。

## 产物校验

- `apksigner verify --print-certs` 校验通过。
- 全量构建后，APK 内的 `libqemu-system-x86_64.so` 与 `build-out/qemu-link/x86_64/libqemu-system-x86_64.so` 一致，确认未沿用旧的预编译库。
- `libqemu-img.so` 为 arm64 PIE 可执行文件（按应用设计以 `.so` 形式随 APK 发布并解压执行）。

## 许可证

各组件的许可证与对应源码说明见 `README.md`、`LICENSES/README.md`、`third_party/README.md` 与 `prebuilt/README.md`。
