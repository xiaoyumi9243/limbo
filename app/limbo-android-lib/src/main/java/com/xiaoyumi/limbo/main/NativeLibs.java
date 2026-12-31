package com.xiaoyumi.limbo.main;

import android.util.Log;

/**
 * Loads the shared native stack (musl compat layer, glib, pixman, SDL2, limbo JNI)
 * into the current process.
 *
 * The VM now runs in a dedicated ":qemu" process, so this has to be executed there
 * as well. Previously it only happened in the main process and the emulator crashed
 * on dlopen because its dependencies were missing.
 */
public final class NativeLibs {
    private static final String TAG = "NativeLibs";
    private static volatile boolean loaded;
    private static String lastError;

    public static synchronized boolean areLoaded() {
        return loaded;
    }

    public static String getLastError() {
        return lastError;
    }

    public static synchronized void loadAll() {
        if (loaded)
            return;
        load("compat-limbo");
        load("compat-musl");
        load("glib-2.0");
        load("pixman-1");
        if (Config.enable_SDL) {
            if (android.os.Build.VERSION.SDK_INT >= 26)
                load("compat-SDL2-addons");
            load("SDL2");
        }
        load("compat-SDL2-ext");
        load("limbo");
        loaded = lastError == null;
    }

    /** Loads the emulator matching the selected guest architecture (x86_64 or AArch64). */
    public static synchronized void loadQemuSystem() {
        if (LimboApplication.arch == Config.Arch.arm64)
            tryLoad("qemu-system-aarch64");
        else
            tryLoad("qemu-system-x86_64");
    }

    private static boolean tryLoad(String name) {
        try {
            System.loadLibrary(name);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "Could not load " + name + ": " + t);
            return false;
        }
    }

    private static void load(String name) {
        if (!tryLoad(name) && lastError == null)
            lastError = name;
    }
}
