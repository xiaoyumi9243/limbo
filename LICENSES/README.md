# 许可证说明

本目录汇总 Limbo x86 源码包中各主要组件的许可证文本；对应的完整上游源码均随包提供。

| 组件 | 版本 | 许可证 | 源码位置 | 许可证文本 |
| --- | --- | --- | --- | --- |
| Limbo Android 应用 | 6.0.1 | GPL-2.0-or-later | `app/` | 根目录 `LICENSE`、`app/COPYING`、`LICENSES/Limbo-GPL-2.0.txt` |
| QEMU | 11.1.3 | GPL-2.0（整体；部分文件为 BSD/MIT 等兼容许可证） | `qemu/qemu-11.1.3.tar.xz.part-*`、`qemu/qemu-11.1.3-limbo.patch` | `LICENSES/QEMU-COPYING`、`LICENSES/QEMU-COPYING.LIB`、`LICENSES/QEMU-LICENSE`；压缩包内亦含 `COPYING`、`COPYING.LIB`、`LICENSE` |
| SDL2 | 2.0.8 | zlib | `sdl/SDL-release-2.0.8/`、`sdl/patches/` | `LICENSES/SDL2-zlib.txt`、`sdl/SDL-release-2.0.8/COPYING.txt` |
| GLib | 2.78.6 | LGPL-2.1-or-later（部分子组件为 MIT/Apache-2.0/CC0 等） | `third_party/glib-2.78.6.tar.xz` | `LICENSES/third-party/glib-COPYING`、`glib-LGPL-2.1-or-later.txt`、`glib-LICENSES/` |
| libffi | 3.3 | MIT | `third_party/libffi-3.3.tar.gz` | `LICENSES/third-party/libffi-LICENSE` |
| libiconv | 1.17 | LGPL-2.1（程序部分 GPL-2.0） | `third_party/libiconv-1.17.tar.gz` | `LICENSES/third-party/libiconv-COPYING`、`libiconv-COPYING.LIB` |
| libslirp | 4.7.0 | BSD-3-Clause | `third_party/libslirp-4.7.0.tar.gz` | `LICENSES/third-party/libslirp-COPYRIGHT` |
| PCRE2 | 10.42 | BSD-3-Clause | `third_party/pcre2-10.42.tar.gz` | `LICENSES/third-party/pcre2-LICENCE` |
| pixman | 0.40.0 | MIT | `third_party/pixman-0.40.0.tar.gz` | `LICENSES/third-party/pixman-COPYING` |
| zlib | 1.3.1 | zlib | `third_party/zlib-1.3.1.tar.gz` | `LICENSES/third-party/zlib-LICENSE` |
| libepoxy | 1.5.10 | MIT | `third_party/libepoxy-1.5.10.tar.gz` | `LICENSES/third-party/libepoxy-COPYING` |
| virglrenderer | 1.1.0 | MIT（附 Android 构建补丁） | `third_party/virglrenderer-1.1.0.tar.gz`、`third_party/virglrenderer-1.1.0-android.patch` | `LICENSES/third-party/virglrenderer-COPYING` |

## 对应源码与修改

- QEMU 的完整 Limbo 补丁为 `qemu/qemu-11.1.3-limbo.patch`，作用于拼接还原后的上游 `qemu-11.1.3.tar.xz`。
- SDL2 的完整 Limbo 修改已经包含在 `sdl/SDL-release-2.0.8/` 目录中，并汇总为 `sdl/patches/sdl2-2.0.8-limbo.patch`。
- `scripts/` 包含构建应用、JNI、SDL2、QEMU 与 APK 的全部脚本。
- `prebuilt/` 与 `app/limbo-android-x86/src/main/jniLibs/arm64-v8a/` 中的预编译库均由上述源码构建得到；重新编译方法见 `README.md` 与 `BUILD-NOTES.md`。

QEMU 与 SDL 中保留各自的版权声明与文件级许可证头；第三方源码归档保留上游原始目录结构与许可证文件。
