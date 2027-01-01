# 第三方依赖源码

本目录保存 QEMU / Limbo 在 Android 上交叉编译时使用的第三方依赖上游源码归档，均为未修改的原始发布包：

| 文件 | 版本 | 许可证 | 用途 |
| --- | --- | --- | --- |
| `glib-2.78.6.tar.xz` | 2.78.6 | LGPL-2.1-or-later | GLib / GObject / GIO 运行时 |
| `libffi-3.3.tar.gz` | 3.3 | MIT | GLib 依赖的 FFI 库 |
| `libiconv-1.17.tar.gz` | 1.17 | LGPL-2.1 | 字符集转换 |
| `libslirp-4.7.0.tar.gz` | 4.7.0 | BSD-3-Clause | QEMU 用户态网络（`-netdev user`） |
| `pcre2-10.42.tar.gz` | 10.42 | BSD-3-Clause | GLib 正则表达式支持 |
| `pixman-0.40.0.tar.gz` | 0.40.0 | MIT | QEMU 软件渲染与图像合成 |
| `zlib-1.3.1.tar.gz` | 1.3.1 | zlib | 压缩库 |
| `libepoxy-1.5.10.tar.gz` | 1.5.10 | MIT | EGL/GLES 函数分派（QEMU OpenGL 依赖） |
| `virglrenderer-1.1.0.tar.gz` | 1.1.0 | MIT | 虚拟化 3D GPU 渲染后端（配合 `virtio-gpu-gl`） |

`virglrenderer-1.1.0-android.patch` 是 virglrenderer 1.1.0 在 Android/API 21 上编译所需的最小补丁（启用 EGL 路径并绕开 bionic 缺失的 `pthread_barrier_*`）。

这些源码被交叉编译为 Android arm64-v8a 库，预编译产物位于 `prebuilt/qemu-deps/`、`prebuilt/qemu-deps-static/`。完整的许可证文本副本见 `LICENSES/third-party/`；每个源码归档内部也保留上游 `COPYING` / `LICENSE` 等文件。

SDL2 2.0.8 不在此目录中：其完整源码位于 `sdl/SDL-release-2.0.8/`，并带有 Limbo 的修改（见 `sdl/patches/sdl2-2.0.8-limbo.patch`）。

使用 Android NDK 工具链（arm64-v8a，API 21 及以上）可以基于这些归档重新构建依赖。`prebuilt/qemu-deps/lib/pkgconfig/*.pc` 的 `prefix` 已改为 `${pcfiledir}/../..`，因此构建时可直接把 `PKG_CONFIG_PATH` 指向 `prebuilt/qemu-deps/lib/pkgconfig`。
