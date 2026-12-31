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

import android.app.Application;
import android.content.Context;

import com.google.android.material.color.DynamicColors;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import android.util.Log;

import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.machine.Dispatcher;
import com.xiaoyumi.limbo.machine.FavOpenHelper;
import com.xiaoyumi.limbo.machine.MachineOpenHelper;
import com.xiaoyumi.limbo.toast.ToastUtils;

import java.io.File;
import java.io.IOException;

/**
 * We use the application context for the initiliazation of some of the Storage and
 * Controller implementations.
 */
public class LimboApplication extends Application {
    private static final String TAG = "LimboApplication";
    //Do not update these directly, see inherited project java files
    public static Config.Arch arch;
    private static Context sInstance;
    private static String qemuVersionString;
    private static int qemuVersion;
    private static String limboVersionString;
    private static int limboVersion;

    public static Context getInstance() {
        return sInstance;
    }

    private static Boolean qemuProcess;

    /**
     * The guest architecture and the arch specific switches are assigned by the
     * per-ABI launcher activity, which only runs in the main process. Writing them
     * to a small file lets the ":qemu" process restore the same values before it
     * builds QEMU's parameter list (a null arch made getQemuLibrary() throw and
     * the VM exited right after "Starting VM").
     */
    public static void persistRuntimeConfig(Context context) {
        try {
            java.io.FileWriter w = new java.io.FileWriter(runtimeConfigFile(context), false);
            w.write((arch == null ? Config.Arch.x86_64.name() : arch.name()) + "\n");
            w.write(Config.enableKVM + "\n");
            w.write(Config.enableMTTCG + "\n");
            w.write(Config.enableSDLSound + "\n");
            w.close();
        } catch (Throwable t) {
            Log.w(TAG, "Could not persist runtime config", t);
        }
    }

    private static java.io.File runtimeConfigFile(Context context) {
        return new java.io.File(context.getFilesDir(), "runtime_config.txt");
    }

    private static void restoreRuntimeConfig(Context context) {
        try {
            java.io.File f = runtimeConfigFile(context);
            if (!f.exists()) {
                if (arch == null)
                    arch = Config.Arch.x86_64;
                return;
            }
            java.util.List<String> lines = java.nio.file.Files.readAllLines(f.toPath());
            if (lines.size() >= 4) {
                if (arch == null)
                    arch = Config.Arch.fromMachineArch(lines.get(0).trim());
                Config.enableKVM = Boolean.parseBoolean(lines.get(1).trim());
                Config.enableMTTCG = Boolean.parseBoolean(lines.get(2).trim());
                Config.enableSDLSound = Boolean.parseBoolean(lines.get(3).trim());
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not restore runtime config", t);
            if (arch == null)
                arch = Config.Arch.x86_64;
        }
    }

    /** True inside the dedicated ":qemu" process that owns the native emulator. */
    public static boolean isQemuProcess() {
        if (qemuProcess == null) {
            String name = "";
            try {
                if (Build.VERSION.SDK_INT >= 28)
                    name = Application.getProcessName();
                else {
                    int pid = android.os.Process.myPid();
                    android.app.ActivityManager am = (android.app.ActivityManager)
                            sInstance.getSystemService(Context.ACTIVITY_SERVICE);
                    if (am != null && am.getRunningAppProcesses() != null)
                        for (android.app.ActivityManager.RunningAppProcessInfo info : am.getRunningAppProcesses())
                            if (info.pid == pid) { name = info.processName; break; }
                }
            } catch (Throwable ignored) {
            }
            qemuProcess = name != null && name.endsWith(":qemu");
        }
        return qemuProcess;
    }

    public static void setupEnv(Context context) {
        try {
            // Use the installed application id: context.getClass().getPackage().getName()
            // returns the *Java* package of the Activity ("com.xiaoyumi.limbo.main"),
            // which is not an installed package, so activities other than the launcher
            // (e.g. EditorActivity) always ended up in NameNotFoundException.
            PackageInfo packageInfo = context.getPackageManager().getPackageInfo(context.getPackageName(),
                    PackageManager.GET_META_DATA);
            limboVersion = packageInfo.versionCode;
            limboVersionString = packageInfo.versionName;
            Log.d(TAG, "Limbo Version: " + limboVersion);
            Log.d(TAG, "Limbo Version Code: " + limboVersionString);

            qemuVersionString = FileUtils.LoadFile(context, "QEMU_VERSION", false);
            String [] qemuVersionParts = qemuVersionString.trim().split("\\.");
            qemuVersion = Integer.parseInt(qemuVersionParts[0]) * 10000
                    + Integer.parseInt(qemuVersionParts[1]) * 100
                    + Integer.parseInt(qemuVersionParts[2]);
            Log.d(TAG, "Qemu Version: " + qemuVersionString);
            Log.d(TAG, "Qemu Version Number: " + qemuVersion);
        } catch (Exception e) {
            // Version info is only used for logging; never interrupt the UI with a toast.
            Log.w(TAG, "Could not load version information", e);
        }
    }

    /**
     * Records uncaught exceptions into the log file. Both processes die on a fatal
     * exception; writing the stack trace first means the surviving launcher process
     * can show something usable instead of an empty log.
     */
    private void installCrashHandler() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable e) {
                try {
                    String path = com.xiaoyumi.limbo.main.Config.logFilePath;
                    if (path != null) {
                        java.io.FileWriter w = new java.io.FileWriter(path, true);
                        w.write("\n==== FATAL EXCEPTION in "
                                + (isQemuProcess() ? ":qemu" : "main")
                                + " thread " + thread.getName() + " ====\n");
                        java.io.StringWriter sw = new java.io.StringWriter();
                        e.printStackTrace(new java.io.PrintWriter(sw));
                        w.write(sw.toString());
                        w.write("\n");
                        w.close();
                    }
                } catch (Throwable ignored) {
                }
                if (previous != null)
                    previous.uncaughtException(thread, e);
            }
        });
    }

    public static String getUserId(Context context) {
        String userid = "None";
        try {
            ApplicationInfo appInfo = context.getPackageManager().getApplicationInfo(context.getPackageName(),
                    PackageManager.GET_META_DATA);
            userid = appInfo.uid + "";
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }
        return userid;
    }

    public static boolean isHost64Bit() {
        return Build.SUPPORTED_64_BIT_ABIS != null && Build.SUPPORTED_64_BIT_ABIS.length > 0;
    }

    // Legacy
    public static boolean isHostX86_64() {
        if (Build.SUPPORTED_64_BIT_ABIS != null) {
            for (int i = 0; i < Build.SUPPORTED_64_BIT_ABIS.length; i++)
                if (Build.SUPPORTED_64_BIT_ABIS[i].equals("x86_64"))
                    return true;
        }
        return false;
    }

    // Legacy
    public static boolean isHostX86() {
        if (Build.SUPPORTED_32_BIT_ABIS != null) {
            for (int i = 0; i < Build.SUPPORTED_32_BIT_ABIS.length; i++)
                if (Build.SUPPORTED_32_BIT_ABIS[i].equals("x86"))
                    return true;
        }
        return false;
    }

    public static boolean isHostArm() {
        if (Build.SUPPORTED_32_BIT_ABIS != null) {
            for (int i = 0; i < Build.SUPPORTED_32_BIT_ABIS.length; i++)
                if (Build.SUPPORTED_32_BIT_ABIS[i].equals("armeabi-v7a"))
                    return true;
        }
        return false;
    }

    public static boolean isHostArmv8() {
        if (Build.SUPPORTED_64_BIT_ABIS != null) {
            for (int i = 0; i < Build.SUPPORTED_64_BIT_ABIS.length; i++)
                if (Build.SUPPORTED_64_BIT_ABIS[i].equals("arm64-v8a"))
                    return true;
        }
        return false;
    }

    public static ViewListener getViewListener() {
        return Dispatcher.getInstance();
    }

    public static String getBasefileDir() {
        return getInstance().getCacheDir() + "/limbo/";
    }

    public static String getTmpFolder() {
        return getBasefileDir() + "var/tmp"; // Do not modify
    }

    public static String getMachineDir() {
        return getBasefileDir() + Config.machineFolder;
    }

    public static String getLocalQMPSocketPath() {
        return getInstance().getCacheDir() + "/qmpsocket";
    }

    public static String getQemuVersionString() {
        return qemuVersionString;
    }

    public static int getQemuVersion() {
        return qemuVersion;
    }

    public static String getLimboVersionString() {
        return limboVersionString;
    }

    public static int getLimboVersion() {
        return limboVersion;
    }

    /** Light / dark / follow-system, applied app-wide through AppCompat. */
    public static void applyAppTheme(Context context) {
        String mode = LimboSettingsManager.getThemeMode(context);
        int nightMode;
        if ("light".equals(mode))
            nightMode = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO;
        else if ("dark".equals(mode))
            nightMode = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES;
        else
            nightMode = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(nightMode);
    }

    @Override
    protected void attachBaseContext(Context base) {
        // Wrap once for the whole process so notifications, services and the
        // :qemu process resolve strings in the language the user picked.
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        applyAppTheme(this);
        com.xiaoyumi.limbo.compose.LimboThemeState.INSTANCE.sync(this);
        try {
            Class.forName("android.os.AsyncTask");
        } catch (Throwable ignore) {
            // ignored
        }
        // Material You: pick the wallpaper based palette when the platform supports it and
        // the user kept dynamic colour on, otherwise the static Limbo palette in colors.xml.
        if (LimboSettingsManager.isDynamicColorEnabled(this)) {
            try {
                DynamicColors.applyToActivitiesIfAvailable(this);
            } catch (Throwable t) {
                Log.w(TAG, "Dynamic colors unavailable: " + t);
            }
        }
        // QEMU 9's SDL backend renders the guest framebuffer through an SDL_Renderer.  Its
        // default SDL_RENDER_SCALE_QUALITY is "nearest", which produces heavily aliased ("毛刺")
        // edges whenever the guest resolution differs from the Surface size.  SDL reads this hint
        // from the environment when it initialises, so set it before any native library loads.
        try {
            android.system.Os.setenv("SDL_RENDER_SCALE_QUALITY", "linear", true);
        } catch (Throwable t) {
            Log.w(TAG, "Could not set SDL scale quality: " + t);
        }
        // The log file path is per-process state; the VM process needs it too,
        // otherwise a crash there would leave no log to show the user.
        try {
            com.xiaoyumi.limbo.log.Logger.setupLogFile("/limbo/limbo-x86-log.txt");
        } catch (Throwable t) {
            Log.w(TAG, "Could not set up log file", t);
        }
        MachineOpenHelper.initialize(this);
        FavOpenHelper.initialize(this);
        setupFolders();
        installCrashHandler();
        restoreRuntimeConfig(this);

        if (isQemuProcess()) {
            // The emulator process must load the shared native stack itself;
            // the main process doing it does not help a different process.
            try {
                NativeLibs.loadAll();
                if (NativeLibs.areLoaded())
                    NativeLibs.loadQemuSystem();
                else
                    Log.e(TAG, "Native libraries failed: " + NativeLibs.getLastError());
            } catch (Throwable t) {
                Log.e(TAG, "Native library setup failed", t);
            }
        }
        if (!isQemuProcess()) {
            try {
                com.xiaoyumi.limbo.machine.MachineController.registerStatusReceiver(this);
                com.xiaoyumi.limbo.machine.MachineController.reportStaleCrashIfAny();
            } catch (Throwable t) {
                Log.w(TAG, "Could not register VM status receiver", t);
            }
        }
    }

    private void setupFolders() {
        Config.storagedir = Environment.getExternalStorageDirectory().toString();
        File folder = new File(LimboApplication.getTmpFolder());
        if (!folder.exists()) {
            boolean res = folder.mkdirs();
            if (!res) {
                Log.e(TAG, "Could not create temp folder: " + folder.getPath());
            }
        }
    }
}
