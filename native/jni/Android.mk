# All paths are relative to this file / the package root.
LOCAL_PATH := $(call my-dir)
LIMBO_ROOT := $(abspath $(LOCAL_PATH)/../..)
APP_ROOT := $(LIMBO_ROOT)/app
JNI_ROOT := $(APP_ROOT)/limbo-android-lib/src/main/jni
SDL_ROOT := $(LIMBO_ROOT)/sdl/SDL-release-2.0.8
PREBUILT := $(APP_ROOT)/limbo-android-x86/src/main/jniLibs/arm64-v8a
LOGUTILS := $(JNI_ROOT)/compat/limbo_logutils.h

include $(JNI_ROOT)/compat/musl/Android.mk

include $(CLEAR_VARS)
LOCAL_MODULE := compat-limbo
LOCAL_SRC_FILES := \
  $(JNI_ROOT)/compat/limbo_compat_filesystem.c \
  $(JNI_ROOT)/compat/limbo_compat.c \
  $(JNI_ROOT)/compat/limbo_compat_qemu.c \
  $(JNI_ROOT)/compat/limbo_compat_signals.cpp
LOCAL_C_INCLUDES := \
  $(JNI_ROOT) $(JNI_ROOT)/compat $(JNI_ROOT)/compat/signals \
  $(SDL_ROOT) $(SDL_ROOT)/include
LOCAL_CPPFLAGS := -std=c++11 -fexceptions
LOCAL_CFLAGS := -include $(LOGUTILS)
LOCAL_LDLIBS := -llog $(PREBUILT)/libSDL2.so -ldl -landroid
LOCAL_SHARED_LIBRARIES := compat-musl
include $(BUILD_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := compat-SDL2-ext
LOCAL_ALLOW_UNDEFINED_SYMBOLS := true
LOCAL_SRC_FILES := \
  $(JNI_ROOT)/compat/sdl-extensions/SDL_limbomouse.c \
  $(JNI_ROOT)/compat/sdl-extensions/SDL_limboscreen.c
LOCAL_C_INCLUDES := $(SDL_ROOT) $(SDL_ROOT)/include $(SDL_ROOT)/src $(JNI_ROOT)
LOCAL_LDLIBS := -llog $(PREBUILT)/libSDL2.so
include $(BUILD_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := compat-SDL2-addons
LOCAL_SRC_FILES := $(JNI_ROOT)/compat/sdl-addons/SDL_limboaudio.c
LOCAL_C_INCLUDES := $(JNI_ROOT)/compat/sdl-addons $(JNI_ROOT)
LOCAL_CFLAGS := -target aarch64-linux-android26
LOCAL_LDFLAGS := -target aarch64-linux-android26
LOCAL_LDLIBS := -laaudio -llog
include $(BUILD_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := limbo
LOCAL_SRC_FILES := $(JNI_ROOT)/limbo/vm-executor-jni.c
LOCAL_C_INCLUDES := $(JNI_ROOT) $(JNI_ROOT)/limbo $(JNI_ROOT)/compat \
  $(LIMBO_ROOT)/qemu/qemu-9.2.4 $(LIMBO_ROOT)/qemu/qemu-9.2.4/include
LOCAL_CFLAGS := -include $(LOGUTILS)
LOCAL_SHARED_LIBRARIES := compat-musl compat-limbo
LOCAL_LDLIBS := -llog $(PREBUILT)/libSDL2.so -ldl
include $(BUILD_SHARED_LIBRARY)
