/*
Copyright (C) Max Kastanas 2012

 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA  02111-1307  USA
 *
 */
package com.xiaoyumi.limbo.main;

import android.content.Context;


import java.io.File;
import java.util.LinkedHashMap;

/**
 * Configuration
 */
public class Config {

    // Constants
    public static final int SDL_MOUSE_LEFT = 1;
    public static final int SDL_MOUSE_MIDDLE = 2;
    public static final int SDL_MOUSE_RIGHT = 3;
    public static final int SETTINGS_RETURN_CODE = 1000;
    public static final int FILEMAN_RETURN_CODE = 1002;

    public static final int SDL_REQUEST_CODE = 1007;
    public static final int SDL_QUIT_RESULT_CODE = 1009;

    public static final int OPEN_IMAGE_FILE_REQUEST_CODE = 2001;
    public static final int OPEN_IMAGE_FILE_ASF_REQUEST_CODE = 2002;

    public static final int OPEN_IMAGE_DIR_REQUEST_CODE = 2003;
    public static final int OPEN_IMAGE_DIR_ASF_REQUEST_CODE = 2004;

    public static final int OPEN_SHARED_DIR_REQUEST_CODE = 2005;
    public static final int OPEN_SHARED_DIR_ASF_REQUEST_CODE = 2006;

    public static final int OPEN_EXPORT_DIR_REQUEST_CODE = 2007;
    public static final int OPEN_EXPORT_DIR_ASF_REQUEST_CODE = 2008;

    public static final int OPEN_IMPORT_FILE_REQUEST_CODE = 2009;
    public static final int OPEN_IMPORT_FILE_ASF_REQUEST_CODE = 2010;

    public static final int OPEN_LOG_FILE_DIR_REQUEST_CODE = 2011;
    /** ACTION_CREATE_DOCUMENT result for "save the log as…". */
    public static final int CREATE_LOG_FILE_REQUEST_CODE = 2012;
    public static final int OPEN_LOG_FILE_DIR_ASF_REQUEST_CODE = 2012;

    public static final int OPEN_IMPORT_BIOS_FILE_REQUEST_CODE = 2013;
    public static final int OPEN_IMPORT_BIOS_FILE_ASF_REQUEST_CODE = 2014;

    public static final int STATUS_NULL = -1;
    public static final int STATUS_CREATED = 1000;
    public static final int STATUS_PAUSED = 1001;
    public static final String ACTION_START = "com.xiaoyumi.limbo.action.STARTVM";
    // Cross-process commands: the VM runs in the ":qemu" process so its native
    // libraries are fully released when that process dies on VM exit.
    public static final String ACTION_STOP = "com.xiaoyumi.limbo.action.STOPVM";
    public static final String ACTION_RESET = "com.xiaoyumi.limbo.action.RESETVM";
    public static final String ACTION_PAUSE = "com.xiaoyumi.limbo.action.PAUSEVM";
    public static final String ACTION_CONTINUE = "com.xiaoyumi.limbo.action.CONTINUEVM";
    public static final String ACTION_VM_STATUS = "com.xiaoyumi.limbo.action.VM_STATUS";
    public static final String EXTRA_MACHINE_NAME = "machine_name";
    public static final String EXTRA_VM_RUNNING = "vm_running";

    // GUI Options
    public static final boolean enable_SDL = true;
    public static final int MAX_CPU_NUM = 8;

    // delay
    static int keyDelay = 100;
    static int mouseButtonDelay = 100;

    // App config
    public static final String APP_NAME = "Limbo Emulator";

    public static final String defaultDNSServer = "8.8.8.8";
    // App Config
    public static final String downloadLink = "https://github.com/limboemu/limbo/wiki/Downloads";
    public static final String guidesLink = "https://github.com/limboemu/limbo/wiki/Guides";
    public static final String kvmLink = "https://github.com/limboemu/limbo/wiki/KVM";
    public static final String faqLink = "https://github.com/limboemu/limbo/wiki/FAQ";
    public static final String toolsLink = "https://github.com/limboemu/limbo/wiki/Tools";
    public static final String newVersionLink = "https://raw.githubusercontent.com/limboemu/limbo/master/VERSION";
    public static final String otherOSLink = "https://github.com/limboemu/limbo/wiki/Other-Operating-Systems";

    public static final boolean enableKeyboardLayoutOption = true;
    public static final boolean enableMouseOption = true;

    // Debug
    public static final boolean debug = false;
    public static final boolean debugQmp = false;
    public static final boolean debugStrictMode = false;

    public static final int EXIT_SUCCESS = 1;
    public static final int EXIT_UNKNOWN = 2;


    public static boolean enableSDLSound = true;

    // stack size to remove an issue with SDL Audio
    public static long stackSize = 10 * 1024 * 1024;
    // native alternative to audio track
    public static String aaudioLibName = "libcompat-SDL2-addons.so";


    //TODO: enable immersive mode at some point in time
    public static boolean enableImmersiveMode = false;

    //TODO: add in settings
    public static boolean legacyDrives = false;
    public static boolean enableDefaultDevices = false;
    public static boolean syncFilesOnClose = true;

    public enum Arch {
        x86, x86_64, arm, arm64, ppc, ppc64, sparc, sparc64;

        /** Only 64-bit x86_64 and AArch64 guests are supported by this build.
         *  Legacy saved values ("x86", "ARM", null) are mapped onto them. */
        public static Arch fromMachineArch(String value) {
            if (value == null)
                return x86_64;
            String v = value.trim().toLowerCase(java.util.Locale.ROOT);
            if (v.equals("aarch64") || v.equals("arm64") || v.equals("arm")
                    || v.equals("armv8") || v.equals("aarch64_be"))
                return arm64;
            if (v.equals("x86_64") || v.equals("x86-64") || v.equals("amd64")
                    || v.equals("x64") || v.equals("x86") || v.isEmpty())
                return x86_64;
            try {
                Arch parsed = Arch.valueOf(v);
                if (parsed == x86 || parsed == arm)
                    return parsed == x86 ? x86_64 : arm64;
                return parsed;
            } catch (Exception ignored) {
                return x86_64;
            }
        }

        public static String toMachineArch(Arch arch) {
            return arch == arm64 ? "aarch64" : "x86_64";
        }
    }

    //Enable if you build with KVM support, needes android-21 platform
    public static boolean enableKVM = false;
    public static String storagedir = null;
    //Some OSes don't like emulated multi cores for QEMU 2.9.1 you can disable here
    /// thought there is also the Disable TSC feature so you don't have to do it here
    public static boolean enableSMPOnlyOnKVM = false;
    //set to true if you need to debug native library loading
    public static boolean loadNativeLibsEarly = false;
    //XXX: QEMU 3.1.0 needs the libraries to be loaded from the main thread
    public static boolean loadNativeLibsMainThread = true;
    public static String wakeLockTag = "limbo:wakelock";
    public static String wifiLockTag = "limbo:wifilock";

    //XXX set scaling to linear it's a tad slower but it's worth it
    public static int SDLHintScale = 1;

    //XXX some archs don't support floppy or sd card
    public static boolean enableEmulatedFloppy = true;
    public static boolean enableEmulatedSDCard = true;
    public static String destLogFilename = "limbolog.txt";
    public static String notificationChannelID = "limbo";
    public static String notificationChannelName = "limbo";
    public static boolean showToast = false;
    public static boolean closeFileDescriptors = true;
    //XXX: qemu vvfat is buggy so we disable
    public static boolean enableSharedFolder = false;

    public static String machineFolder = "machines/";
    public static String logFilePath = null;

    public static String stateFilename = "vm.state";
    //QMP
    public static String QMPServer = "127.0.0.1";
    public static int QMPPort = 4444;

    // HMP (human monitor) exposed to the UI over a unix socket so the user
    // can type commands like "info status" from the VM screen.
    public static String qemuMonitorSocketName = "qemu-monitor.sock";
    // Serial and parallel backends are plain unix sockets so the Compose
    // console overlay can show and drive them in both 2D and GL display modes.
    public static String qemuSerialSocketName = "qemu-serial.sock";
    public static String qemuParallelSocketName = "qemu-parallel.sock";

    public static String getQemuMonitorSocketPath(Context context) {
        return new File(context.getFilesDir(), qemuMonitorSocketName).getAbsolutePath();
    }

    public static String getQemuSerialSocketPath(Context context) {
        return new File(context.getFilesDir(), qemuSerialSocketName).getAbsolutePath();
    }

    public static String getQemuParallelSocketPath(Context context) {
        return new File(context.getFilesDir(), qemuParallelSocketName).getAbsolutePath();
    }

    public static int MAX_DISPLAY_REFRESH_RATE = 100; //Hz
    public static int MIN_DISPLAY_REFRESH_MS = 10; //100 Hz -> 10 ms interval, never 0
    // VNC Defaults
    public static String defaultVNCHost = "127.0.0.1";
    //It seems that new versions of qemu expect a relative number
    //  so we stop using absolute port numbers
    public static final int defaultVNCPort = 1;

    //Keyboard Layout
    public static String defaultKeyboardLayout = "en-us";

    //a little nicer ui
    public static boolean collapseSections = true;

    public static boolean enableToggleKeyboard = false;

    //override this at the app level it dependes on the host arch
    public static boolean enableMTTCG = true;

    public static boolean processMouseHistoricalEvents = false;

    //Change to true in prod if you want to be notified by default for new versions

    //enable tracing
    // make sure you have access to the dir/files below
    public static boolean enableTracingLog = false;
    public static final String traceDir = "/sdcard/limbo/tmp/trace";
    public static final String traceEventsFile = "/sdcard/limbo/tmp/events";
    public static final String traceLogFile = "/sdcard/limbo/log.txt";

    // override translation block size
    public static boolean overrideTbSize;
    public static String tbSize = "32M";

    // Class that starts when user presses notification
    public static Class<?> clientClass = null;

    /**
     * Launcher activity class. Config.clientClass is only assigned by the arch
     * specific activity in the main process, so components running in the
     * ":qemu" process have to resolve it from the package manager instead of
     * building an Intent with a null class.
     */
    public static Class<?> getClientClass(android.content.Context context) {
        if (clientClass != null)
            return clientClass;
        try {
            android.content.Intent launch =
                    context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
            if (launch != null && launch.getComponent() != null) {
                clientClass = Class.forName(launch.getComponent().getClassName());
            }
        } catch (Throwable ignored) {
        }
        return clientClass;
    }

}
