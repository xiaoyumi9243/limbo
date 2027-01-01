# Limbo x86（Android）完整源码

Android 平台的 Limbo x86 虚拟机源码包：在 Limbo 应用框架上集成 QEMU 11.1.3（启用 OpenGL/virglrenderer）与 SDL2 2.0.8，提供 x86_64 与 AArch64 虚拟机的创建、运行、控制台、快照和设置界面（AArch64 使用 QEMU virt 机型与 EDK2 AAVMF UEFI 固件，并启用 KVM 直通加速支持）。x86_64 支持 virtio-gpu GL 图形加速（`virtio-vga-gl`、`virtio-gpu-gl-pci`），AArch64 支持 `virtio-gpu-gl-pci`。

- 本项目源码仓库：<https://github.com/xiaoyumi9243/limbo>
- Limbo 原项目：<https://github.com/limboemu/limbo>
- 上游组件：QEMU 11.1.3、SDL 2.0.8、libepoxy 1.5.10、virglrenderer 1.1.0

包内包含生成 APK 所需的全部应用源码、原生源码、补丁、构建脚本、第三方依赖源码、预编译链接库与许可证文本。所有脚本均通过自身位置推导目录，不依赖固定的开发机路径。

## 目录结构

```
.
├── app/                         Android 应用（Gradle 工程）
│   ├── limbo-android-lib/       主要 UI、数据库、控制台、虚拟机编辑与 JNI 源码
│   ├── limbo-android-x86/       x86_64/AArch64 应用模块与 arm64-v8a 原生库
│   ├── limbo-android-arm/       其他架构的历史模块源码
│   ├── limbo-android-ppc/
│   ├── limbo-android-sparc/
│   ├── gradlew, gradle/         Gradle Wrapper
│   └── COPYING                  GPL 许可证文本
├── sdl/
│   ├── SDL-release-2.0.8/       SDL2 2.0.8 完整源码（已含 Limbo 修改）
│   └── patches/sdl2-2.0.8-limbo.patch
│                                相对上游 SDL2 2.0.8 的完整差异
├── qemu/
│   ├── qemu-11.1.3.tar.xz.part-* QEMU 11.1.3 上游完整源码分卷（拼接后解压）
│   ├── qemu-11.1.3-limbo.patch   Limbo 对 QEMU 的完整补丁
│   └── subprojects/dtc/         QEMU 构建所需的 dtc / libfdt 源码
├── native/jni/                  JNI 的 ndk-build 工程（Android.mk / Application.mk）
├── third_party/                 glib、pixman、libffi、libiconv、libslirp、pcre2、zlib 源码归档
├── prebuilt/
│   ├── qemu-deps/               QEMU 交叉编译用头文件、共享库与可重定位 pkg-config
│   ├── qemu-deps-static/        含 libslirp.a 的静态链接前缀
│   └── compat-libs/arm64-v8a/   compat 系列预编译库（可由 JNI 源码重新编译）
├── scripts/                     构建脚本
├── LICENSES/                    各组件许可证文本与说明
├── README.md                    本文件
└── BUILD-NOTES.md               构建过程与技术说明
```

执行构建后会生成 `build-out/`（中间产物）与 `dist/`（APK 输出），这两个目录不属于源码。

## 相对上游的主要修改

- **应用界面**：Compose 重写的首页、编辑页、设置页、文件选择、监控页等；设置页包含“关于”页面。
- **弹窗**：统一使用标准 Material3 `AlertDialog`，不包含自定义弹窗动画。
- **显示适配（宿主侧）**：
  - `sdl/SDL-release-2.0.8/src/video/android/SDL_androidvideo.c`：向 QEMU 暴露真实 Surface 绘制尺寸，并保持窗口尺寸与 Android Surface 一致。
  - `qemu/qemu-11.1.3/ui/sdl2.c`：把 SDL 窗口坐标按渲染区域的 letterbox 映射到客户机坐标，修复绝对鼠标定位。
- **GL 图形加速**：QEMU 以 `--enable-opengl --enable-virglrenderer` 构建，x86_64 目标包含 `virtio-vga-gl` 与 `virtio-gpu-gl-pci`，AArch64 目标包含 `virtio-gpu-gl-pci`；Android SDL 使用 GLES 上下文并把当前 EGL display 提供给 virglrenderer。
- **刷新率控制**：QEMU `ui/console.c` 与 `ui/sdl2.c` 支持运行时调整活动/空闲刷新间隔。
- **Android 兼容**：QEMU 的 `hostmem-shm.c`、`char-pty.c`、`qemu-config.c` 以及 SDL 的 Android 后端包含面向 Android API 的兼容修改。
- **构建脚本**：支持在当前目录结构下完成 SDL2、JNI、QEMU 与 APK 的全量重建。

SDL 与 QEMU 的完整差异分别记录在 `sdl/patches/sdl2-2.0.8-limbo.patch` 与 `qemu/qemu-11.1.3-limbo.patch`。QEMU 以“上游压缩包 + 完整补丁”的形式提供，`scripts/extract-qemu.sh` 会在首次构建时自动解压并打补丁。

考虑到 GitHub 的单文件大小限制，QEMU 上游源码包以 45 MB 分卷保存（`qemu-11.1.3.tar.xz.part-00`～`part-03`）；`scripts/extract-qemu.sh` 会自动拼接分卷并解压，无需手动合并。

## 构建环境

参考构建使用的环境：

| 组件 | 版本 |
| --- | --- |
| 操作系统 | Linux x86_64 |
| JDK | 17（Temurin 17.0.13） |
| Android SDK | Platform 37.1（对应 `compileSdk 37` / `compileSdkMinor 1`）、Build-Tools 37.0.0、platform-tools |
| 应用 / SDL / JNI NDK | r21e（`21.4.7075529`） |
| QEMU NDK | r27c（`android-ndk-r27c`） |
| Gradle | 9.9.2（由 Wrapper 自动下载） |
| Android Gradle Plugin | 9.5.2 |
| Kotlin | 2.4.21 |
| 其他工具 | Python 3、pkg-config、patch、tar、xz、make、ninja、C 编译器 |

首次构建需要网络下载 Gradle、Android/Compose 的 Maven 依赖；如果系统没有可用的 Meson，QEMU 的 `configure` 也会准备其 Python 构建环境。后续构建可使用本地缓存。

至少需要设置：

```bash
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/21.4.7075529"
export QEMU_NDK_HOME="$ANDROID_HOME/ndk/android-ndk-r27c"
export JAVA_HOME=/path/to/jdk-17
```

未显式设置时，`scripts/env.sh` 会尝试在常见的 `$HOME/Android/Sdk`、`$HOME/android-sdk`、`$HOME/sdk` 等位置查找 SDK，并在 SDK 的 `ndk/` 目录中选择匹配的 NDK；也可以通过环境变量覆盖。

## 快速构建 APK

使用包内预编译的 arm64-v8a 原生库，只重新打包应用（适合只修改 Java/Kotlin/资源）：

```bash
chmod +x scripts/*.sh app/gradlew
./scripts/build-all.sh --quick
```

产物：`dist/limbo-android-x86-release.apk`。

Gradle 默认内存设置为 `-Xmx2560m`（见 `app/gradle.properties`）。若在内存较小的机器上构建，可临时通过 `GRADLE_OPTS` 或修改 `org.gradle.jvmargs` 调低，例如 `-Xmx1536m`。

## 从源码完整重建

```bash
./scripts/build-all.sh
```

脚本依次执行：

1. `scripts/extract-qemu.sh`：自动拼接并解压 `qemu/qemu-11.1.3.tar.xz.part-*`（也支持未分卷的 `qemu-11.1.3.tar.xz`），应用 `qemu-11.1.3-limbo.patch`，补入 `subprojects/dtc`。
2. `scripts/build-sdl.sh`：使用 NDK 编译 SDL2，更新 `app/limbo-android-x86/src/main/jniLibs/arm64-v8a/libSDL2.so`。
3. `scripts/build-native.sh`：编译 `compat-musl`、`compat-limbo`、`compat-SDL2-ext`、`compat-SDL2-addons`、`limbo`。
4. `scripts/build-qemu.sh`：配置并编译 QEMU 的 `x86_64-softmmu` 与 `aarch64-softmmu`（启用 KVM、OpenGL、virglrenderer），重建 `libqemu-system-x86_64.so`、`libqemu-system-aarch64.so`、`libqemu-img.so`，并一并打包 `libepoxy.so`、`libvirglrenderer.so`。
5. `scripts/build-app.sh`：执行 Gradle `:limbo-android-x86:assembleRelease`，校验并复制 APK 到 `dist/`。

也可以按需单独执行某一步：

```bash
./scripts/extract-qemu.sh
./scripts/build-sdl.sh
./scripts/build-native.sh
./scripts/build-qemu.sh
./scripts/build-app.sh
```

构建说明与已知注意点见 `BUILD-NOTES.md`。

## 预编译库与对应源码

- `prebuilt/qemu-deps`、`prebuilt/qemu-deps-static`：由 `third_party/` 中对应版本的源码为 Android arm64-v8a 交叉编译得到的头文件与链接库（含 libepoxy 1.5.10 与 virglrenderer 1.1.0）；`.pc` 中的 `prefix` 使用 `${pcfiledir}/../..`，可随源码包移动。
- `prebuilt/compat-libs/arm64-v8a`：对应 `app/limbo-android-lib/src/main/jni/compat` 与 `native/jni`，可由 `scripts/build-native.sh` 重新生成。
- `app/limbo-android-x86/src/main/jniLibs/arm64-v8a`：对应 SDL2 源码（`scripts/build-sdl.sh`）、JNI 源码（`scripts/build-native.sh`）和 QEMU 源码（`scripts/build-qemu.sh`）。完整构建会用新产物覆盖这些文件。

各组件的源码版本与许可证对应关系见 `LICENSES/README.md`、`third_party/README.md` 与 `prebuilt/README.md`。

## 许可证

本源码包按以下许可证分发：

- **Limbo 应用（`app/`）**：GNU General Public License v2 或更新版本（GPL-2.0-or-later）。完整文本见根目录 `LICENSE`、`app/COPYING` 与 `LICENSES/Limbo-GPL-2.0.txt`。
- **QEMU 11.1.3**：整体按 GNU General Public License v2 发布；部分组件使用兼容的 BSD/MIT 等许可证，具体以各源文件头部为准。上游完整源码位于 `qemu/qemu-11.1.3.tar.xz.part-*`（可用 `cat qemu/qemu-11.1.3.tar.xz.part-* | tar -xJf -` 还原），其中包含 `COPYING`、`COPYING.LIB`、`LICENSE`；副本位于 `LICENSES/QEMU-COPYING`、`LICENSES/QEMU-COPYING.LIB` 与 `LICENSES/QEMU-LICENSE`。
- **SDL2 2.0.8**：zlib 许可证，见 `sdl/SDL-release-2.0.8/COPYING.txt` 与 `LICENSES/SDL2-zlib.txt`。
- **第三方依赖**：glib（LGPL-2.1-or-later）、libffi（MIT）、libiconv（LGPL-2.1）、libslirp（BSD-3-Clause）、pcre2（BSD-3-Clause）、pixman（MIT）、zlib（zlib）。完整源码归档位于 `third_party/`，许可证文本见 `LICENSES/third-party/`。
- **构建时下载的 Android/Compose Maven 依赖**：按其各自许可证分发。

本包提供构建 APK 所需的完整对应源码、修改内容与构建脚本；如果分发编译后的 APK，请随附本源码包以履行 GPL 与 LGPL 的源码提供义务。