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
package com.xiaoyumi.limbo.machine;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.jni.MachineExecutorFactory;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.main.LimboApplication;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Observer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Class communicates to the qemu process via the jni bridge MachineExecutor. It is responsible for
 * starting, stopping, and retrieving he status of the virtual machine.
 */
public class MachineController {
    private static final String TAG = "MachineController";
    private static MachineController mSingleton;
    private final ExecutorService saveVmStatusExecutor = Executors.newFixedThreadPool(1);
    private final MachineExecutor machineExecutor;
    private final HashSet<OnMachineStatusChangeListener> onMachineStatusChangeListeners = new HashSet<>();
    private final HashSet<OnEventListener> onEventListeners = new HashSet<>();
    private final Class<MachineService> serviceClass;
    private final IMachineDatabase machineDatabase;
    private boolean saveVmStatusTimerQuit;
    private boolean promptedPausedVM;
    private Machine machine;

    private MachineController() {
        machineExecutor = MachineExecutorFactory.createMachineExecutor(this, MachineExecutorFactory.MachineExecutorType.QEMU);
        machineDatabase = MachineOpenHelper.getInstance();
        serviceClass = MachineService.class;
    }

    public static MachineController getInstance() {
        if (mSingleton == null) {
            mSingleton = new MachineController();
        }
        return mSingleton;
    }


    public MachineStatus getCurrStatus() {
        if (!LimboApplication.isQemuProcess()) {
            if (remoteVmAlive()) {
                if (getMachine() != null && getMachine().getPaused() == 1)
                    return MachineStatus.Paused;
                return MachineStatus.Running;
            }
            if (getMachine() == null)
                return MachineStatus.Stopped;
            return MachineStatus.Ready;
        }
        if(getMachine() ==null)
            return MachineStatus.Stopped;
        else if (getMachine().getPaused() == 1)
            return MachineStatus.Paused;
        else if (MachineService.getService() == null)
            return MachineController.MachineStatus.Ready;
        else if (MachineService.getService().limboThread != null)
            return MachineController.MachineStatus.Running;
        else
            return MachineController.MachineStatus.Stopped;
    }

    void continueVM(final int delay) {
        if (!LimboApplication.isQemuProcess()) {
            sendRemoteCommand(Config.ACTION_CONTINUE);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                if(delay > 0) {
                    try {
                        Thread.sleep(delay);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }
                machineExecutor.continueVM();
                notifyEventListeners(Event.MachineContinued, null);
            }
        }).start();
    }

    public void addOnStatusChangeListener(OnMachineStatusChangeListener listener) {
        onMachineStatusChangeListeners.add(listener);
    }

    public void removeOnStatusChangeListener(OnMachineStatusChangeListener listener) {
        onMachineStatusChangeListeners.remove(listener);
    }

    void removeOnStatusChangeListeners() {
        onMachineStatusChangeListeners.clear();
    }

    public void addOnEventListener(OnEventListener listener) {
        onEventListeners.add(listener);
    }

    public void removeOnEventListener(OnEventListener listener) {
        onEventListeners.remove(listener);
    }

    void removeOnEventListeners() {
        onEventListeners.clear();
    }

    void stopvm() {
        if (!LimboApplication.isQemuProcess()) {
            sendRemoteCommand(Config.ACTION_STOP);
            return;
        }
        machineExecutor.stopvm(0);
    }

    /** Main-process side: forwards a command to the service inside the :qemu process. */
    private void sendRemoteCommand(String action) {
        try {
            Intent i = new Intent(action, null, LimboApplication.getInstance(), serviceClass);
            LimboApplication.getInstance().startService(i);
        } catch (Throwable t) {
            Log.w(TAG, "Could not forward " + action + " to qemu process", t);
        }
    }

    // ----- Cross-process running state (main process only) -----
    private static Boolean remoteRunning;
    private static String remoteMachineName;

    public static void registerStatusReceiver(android.content.Context context) {
        android.content.BroadcastReceiver receiver = new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(android.content.Context c, Intent intent) {
                boolean running = intent.getBooleanExtra(Config.EXTRA_VM_RUNNING, false);
                remoteRunning = running;
                remoteMachineName = intent.getStringExtra(Config.EXTRA_MACHINE_NAME);
                MachineController controller = getInstance();
                Machine m = controller.machine;
                if (!running) {
                    controller.notifyMachineStatusChangeListeners(m, MachineStatus.Stopped, null);
                } else {
                    controller.notifyMachineStatusChangeListeners(m, MachineStatus.Running, null);
                }
            }
        };
        androidx.core.content.ContextCompat.registerReceiver(context, receiver,
                new android.content.IntentFilter(Config.ACTION_VM_STATUS),
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    /** Marker file written by the :qemu process while a VM is up. */
    private static java.io.File getRunningMarker() {
        return new java.io.File(LimboApplication.getInstance().getFilesDir(), "qemu_running");
    }

    public static void writeRunningMarker(String name) {
        try {
            java.io.FileWriter w = new java.io.FileWriter(getRunningMarker(), false);
            w.write(name == null ? "" : name);
            w.close();
        } catch (Exception ignored) {
        }
    }

    public static void clearRunningMarker() {
        try {
            getRunningMarker().delete();
        } catch (Exception ignored) {
        }
    }

    /** True while the dedicated :qemu process exists. */
    public static boolean qemuProcessAlive() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager)
                    LimboApplication.getInstance().getSystemService(android.content.Context.ACTIVITY_SERVICE);
            if (am != null && am.getRunningAppProcesses() != null)
                for (android.app.ActivityManager.RunningAppProcessInfo info : am.getRunningAppProcesses())
                    if (info.processName != null && info.processName.endsWith(":qemu"))
                        return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    // ----- Crash watchdog (main process only) -----
    // A normal shutdown broadcasts Stopped *before* the :qemu process exits, so
    // "process gone while we still believe a VM is running" means the emulator
    // crashed or was killed. The app itself survives; the user gets the log.
    private static Handler crashWatchdogHandler;
    private static boolean watchdogActive;

    private static boolean pendingCrashReport;

    /** True once if a crash was detected before any screen could show it. */
    public static boolean consumePendingCrash() {
        boolean b = pendingCrashReport;
        pendingCrashReport = false;
        return b;
    }

    /** Called once at launcher startup: reports a crash left behind by a dead :qemu. */
    public static void reportStaleCrashIfAny() {
        if (LimboApplication.isQemuProcess())
            return;
        try {
            checkQemuProcess();
        } catch (Throwable ignored) {
        }
    }

    public static void startCrashWatchdog() {
        if (LimboApplication.isQemuProcess())
            return;
        if (crashWatchdogHandler == null)
            crashWatchdogHandler = new Handler(Looper.getMainLooper());
        if (watchdogActive)
            return;
        watchdogActive = true;
        // Report a leftover crash from a previous session immediately, otherwise the
        // user only sees a silently "stopped" VM after relaunching the app.
        crashWatchdogHandler.post(crashWatchdogTask);
    }

    public static void stopCrashWatchdog() {
        watchdogActive = false;
        if (crashWatchdogHandler != null)
            crashWatchdogHandler.removeCallbacks(crashWatchdogTask);
    }

    private static final Runnable crashWatchdogTask = new Runnable() {
        @Override
        public void run() {
            if (!watchdogActive)
                return;
            try {
                checkQemuProcess();
            } catch (Throwable ignored) {
            }
            crashWatchdogHandler.postDelayed(this, 1500);
        }
    };

    private static void checkQemuProcess() {
        boolean believedRunning = (remoteRunning != null && remoteRunning)
                || getRunningMarker().exists();
        if (!believedRunning || qemuProcessAlive())
            return;
        // The process vanished without any shutdown broadcast: report a crash.
        getRunningMarker().delete();
        remoteRunning = false;
        pendingCrashReport = true;
        MachineController controller = getInstance();
        controller.notifyMachineStatusChangeListeners(controller.machine, MachineStatus.Stopped, null);
        controller.notifyEventListeners(Event.MachineCrashed, null);
    }

    /** True while the :qemu process still hosts a VM, even if this process lost track. */
    public static boolean isVmProcessUp() {
        return remoteVmAlive();
    }

    /** Machine name recorded by the :qemu process in the running marker. */
    public static String getRunningMarkerName() {
        if (!getRunningMarker().exists())
            return null;
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.FileReader(getRunningMarker()));
            String line = r.readLine();
            r.close();
            return line == null || line.trim().isEmpty() ? null : line.trim();
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean remoteVmAlive() {
        if (remoteRunning != null && !remoteRunning)
            return false;
        if (remoteRunning != null && remoteRunning)
            return true;
        // Fallback for a cold-started main process: trust the marker only if the
        // :qemu process is actually still there (it may have died unexpectedly).
        if (!getRunningMarker().exists())
            return false;
        try {
            android.app.ActivityManager am = (android.app.ActivityManager)
                    LimboApplication.getInstance().getSystemService(android.content.Context.ACTIVITY_SERVICE);
            if (am != null && am.getRunningAppProcesses() != null)
                for (android.app.ActivityManager.RunningAppProcessInfo info : am.getRunningAppProcesses())
                    if (info.processName != null && info.processName.endsWith(":qemu"))
                        return true;
        } catch (Throwable ignored) {
        }
        getRunningMarker().delete();
        return false;
    }

    private void notifyMachineStatusChangeListeners(Machine machine, MachineStatus status, Object o) {
        for (OnMachineStatusChangeListener listener : onMachineStatusChangeListeners)
            listener.onMachineStatusChanged(machine, status, o);
    }

    private void notifyEventListeners(Event status, Object o) {
        for (OnEventListener listener : onEventListeners)
            listener.onEvent(machine, status, o);
    }

    void startvm() {
        syncRuntimeArch();
        machineExecutor.startService();
    }

    /** Copies the loaded machine's guest arch into the process runtime config before
     *  the :qemu process starts, so it loads libqemu-system-aarch64 or -x86_64. */
    private void syncRuntimeArch() {
        if (machine == null)
            return;
        LimboApplication.arch = Config.Arch.fromMachineArch(machine.getArch());
        if (!LimboApplication.isQemuProcess()) {
            try {
                LimboApplication.persistRuntimeConfig(LimboApplication.getInstance());
            } catch (Throwable ignored) {
            }
        }
    }

    void restartvm() {
        if (!LimboApplication.isQemuProcess()) {
            sendRemoteCommand(Config.ACTION_RESET);
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                if (machineExecutor != null) {
                    Log.d(TAG, "Restarting the VM...");
                    machineExecutor.stopvm(1);
                }
            }
        }).start();
    }

    private MachineStatus checkSaveVMStatus() {
        final MachineStatus saveVmStatus = machineExecutor.getSaveVMStatus();
        if (saveVmStatus == MachineStatus.SaveCompleted) {
            saveStateVMDB();
            if (promptedPausedVM)
                stopSaveVmStatusTimer();
            getMachineExecutor().getMachine().setPaused(1);
        }
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (saveVmStatus == MachineStatus.SaveCompleted) {
                    MachineController.getInstance().promptedPausedVM = true;
                    notifyMachineStatusChangeListeners(machine, saveVmStatus, null);
                } else if (saveVmStatus == MachineStatus.SaveFailed) {
                    notifyMachineStatusChangeListeners(machine, saveVmStatus, null);
                }
            }
        }, 1000);
        return saveVmStatus;
    }

    private void checkSaveStatus() {
        while (!saveVmStatusTimerQuit) {
            MachineStatus status = checkSaveVMStatus();
            Log.d(TAG, "State Status: " + status);
            if (status == MachineStatus.Unknown
                    || status == MachineStatus.SaveCompleted
                    || status == MachineStatus.SaveFailed
            ) {
                Log.d(TAG, "Saving state is done: " + status);
                stopSaveVmStatusTimer();
                return;
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ex) {
                ex.printStackTrace();
            }
        }
        Log.d(TAG, "Save state complete");
    }

    private void stopSaveVmStatusTimer() {
        saveVmStatusTimerQuit = true;
    }

    private void saveVmStatusTimerLoop() {
        while (!saveVmStatusTimerQuit) {
            checkSaveStatus();
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ex) {
                ex.printStackTrace();
            }
        }
    }

    private void execSaveVmStatusTimer() {
        saveVmStatusExecutor.submit(new Runnable() {
            public void run() {
                startSaveVmStatusTimer();
            }
        });
    }

    private void startSaveVmStatusTimer() {
        stopSaveVmStatusTimer();
        saveVmStatusTimerQuit = false;
        try {
            saveVmStatusTimerLoop();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    /** Flags the machine as hibernated and persists that flag for the next start. */
    public void markVmPaused() {
        if (machine != null) {
            machine.setPaused(1);
            saveStateVMDB();
        }
    }

    /**
     * Clears the persisted hibernation flag once the state has been consumed, so a
     * machine that was resumed does not keep reporting itself as "Paused".
     */
    public void markVmResumed() {
        if (machine != null) {
            machine.setPaused(0);
            machineDatabase.updateMachineFieldAsync(machine, MachineProperty.PAUSED, 0 + "");
        }
    }

    void pausevm() {
        if (!LimboApplication.isQemuProcess()) {
            sendRemoteCommand(Config.ACTION_PAUSE);
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                String error = machineExecutor.saveVM();
                if (error != null)
                    MachineController.getInstance().notifyMachineStatusChangeListeners(machine, MachineStatus.SaveFailed, error);
                MachineController.getInstance().execSaveVmStatusTimer();
            }
        }).start();
    }

    private MachineExecutor getMachineExecutor() {
        return machineExecutor;
    }

    /** Renders the qemu command line for the machine being edited. */
    public String buildLaunchCommand() {
        if (machineExecutor == null)
            return null;
        return machineExecutor.buildLaunchCommand();
    }

    public String getMachineSaveDir() {
        return LimboApplication.getMachineDir() + machineExecutor.getMachine().getName();
    }

    void changeRemovableDevice(MachineProperty property, String value) {
        if (isRunning()) {
            boolean res = getMachineExecutor().changeRemovableDevice(property, value);
            if(!res)
                value = null;
        }
        switch (property) {
            case CDROM:
                getMachine().setCdImagePath(value);
                break;
            case FDA:
                getMachine().setFdaImagePath(value);
                break;
            case FDB:
                getMachine().setFdbImagePath(value);
                break;
            case SHARED_FOLDER:
                getMachine().setSharedFolderPath(value);
                break;
        }
    }

    /**
     * Keeps the in-memory machine and its DB row in sync after a device was
     * swapped or ejected at runtime through QMP.
     */
    /**
     * The "device enabled" checkboxes are independent from whether a medium is
     * inserted. Persist them explicitly, otherwise a checked CD-ROM with no ISO
     * becomes unchecked after the machine is reloaded from the database.
     */
    public void persistEnableFlag(MachineProperty device, boolean enabled) {
        if (getMachine() == null)
            return;
        MachineProperty column = null;
        switch (device) {
            case CDROM:
                column = MachineProperty.ENABLE_CDROM;
                break;
            case FDA:
                column = MachineProperty.ENABLE_FDA;
                break;
            case FDB:
                column = MachineProperty.ENABLE_FDB;
                break;
            case SD:
                column = MachineProperty.ENABLE_SD;
                break;
            default:
                return;
        }
        if (isDraftActive())
            return;
        if (machineDatabase instanceof MachineOpenHelper)
            ((MachineOpenHelper) machineDatabase).updateMachineField(
                    getMachine(), column, enabled ? "1" : "0");
        else
            machineDatabase.updateMachineFieldAsync(getMachine(), column, enabled ? "1" : "0");
    }

    public void updateRemovableDevicePath(MachineProperty property, String value) {
        if (getMachine() == null)
            return;
        switch (property) {
            case CDROM:
                getMachine().setCdImagePath(value);
                break;
            case FDA:
                getMachine().setFdaImagePath(value);
                break;
            case FDB:
                getMachine().setFdbImagePath(value);
                break;
            default:
                return;
        }
        if (!isDraftActive())
            machineDatabase.updateMachineFieldAsync(getMachine(), property, value);
    }

    void sendMouseEvent(int button, int action, int relative, float x, float y) {
        machineExecutor.sendMouseEvent(button, action, relative, x, y);
    }

    public boolean isRunning() {
        return getCurrStatus() == MachineStatus.Running;
    }

    public boolean isPaused() {
        return machineExecutor.getMachine() != null && machineExecutor.getMachine().getPaused() == 1;
    }

    public int getSdlRefreshRate(boolean idle) {
        return machineExecutor.getSdlRefreshRate(idle);
    }

    void setSdlRefreshRate(int refreshMs, boolean idle) {
        machineExecutor.setSdlRefreshRate(refreshMs, idle);
    }

    public void setDisplaySource(int source) {
        machineExecutor.setDisplaySource(source);
    }

    public String getMachineName() {
        if (machineExecutor.getMachine() != null)
            return machineExecutor.getMachine().getName();
        if (!LimboApplication.isQemuProcess() && remoteMachineName != null)
            return remoteMachineName;
        return null;
    }

    public boolean isVNCEnabled() {
        return getMachineExecutor().getMachine().getEnableVNC() == 1;
    }

    String start() {
        //TODO: figure out when the vm starts successfully and notify
        // to unset the paused flag. For now we just wait a reasonable amount
        // of time
        syncRuntimeArch();
        setPaused(0, 5000);
        return machineExecutor.start();
    }

    private void setPaused(final int value, final int delay) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                machine.setPaused(value);
            }
        }).start();
    }

    public Machine getMachineByName(String name) {
        return machineDatabase.getMachine(name);
    }

    public Machine getMachine() {
        return machine;
    }

    void setMachine(Machine machine) {
        setMachine(machine, true);
    }

    private synchronized void setMachine(Machine machine, boolean observeDb) {
        if (machine != null) {
            machine.normalizeFirmwareForArch();
            LimboApplication.arch = Config.Arch.fromMachineArch(machine.getArch());
            if (!LimboApplication.isQemuProcess()) {
                try {
                    LimboApplication.persistRuntimeConfig(LimboApplication.getInstance());
                } catch (Throwable ignored) {
                }
            }
        }
        if (this.machine != machine) {
            // A draft owns exactly one machine object. Loading a different machine
            // (a reload, a new VM, an import) invalidates it; keeping the flag alive
            // here was what left the editor writing straight into the database.
            if (isDraftActive() && machine != draftTarget) {
                draftOriginal = null;
                draftNew = false;
                draftTarget = null;
            }
            if (this.machine != null) {
                this.machine.deleteObservers();
            }
            this.machine = machine;
            if (this.machine != null && observeDb)
                this.machine.addObserver((Observer) machineDatabase);
            notifyEventListeners(Event.MachineLoaded, machine);
        }
    }

    // ----- Editor draft: changes stay in memory until the check button is tapped -----
    private Machine draftOriginal;
    private Machine draftTarget;
    private boolean draftNew;

    public boolean isDraftActive() {
        return draftOriginal != null || draftNew;
    }

    /** Starts a draft editing session on the currently loaded machine. */
    public synchronized void beginDraft() {
        if (machine == null)
            return;
        if (isDraftActive()) {
            if (draftTarget == machine)
                return;
            // Stale draft left over from another machine: drop it and rebase.
            draftOriginal = null;
            draftNew = false;
            draftTarget = null;
        }
        draftOriginal = machine;
        draftTarget = machine.copy();
        setMachine(draftTarget, false);
    }

    /** Writes the draft back in a single row update / insert. */
    public synchronized void commitDraft() {
        if (!isDraftActive())
            return;
        if (draftNew) {
            machineDatabase.insertMachine(machine);
        } else if (machineDatabase instanceof MachineOpenHelper) {
            ((MachineOpenHelper) machineDatabase).updateMachineAll(machine);
        }
        draftOriginal = null;
        draftTarget = null;
        draftNew = false;
        // Reattach the DB observer for any subsequent out-of-editor changes.
        if (machine != null)
            machine.addObserver((Observer) machineDatabase);
    }

    /** Drops the draft and restores the untouched machine. */
    public synchronized void discardDraft() {
        if (!isDraftActive())
            return;
        Machine original = draftOriginal;
        draftOriginal = null;
        draftTarget = null;
        draftNew = false;
        if (original != null)
            setMachine(original, true);
        // A discarded brand-new machine simply never reaches the database, so the
        // home list (read from the DB) never shows it.
    }

    void setStoredMachine(String value) {
        setMachine(machineDatabase.getMachine(value));
    }

    /** Used by components started in the :qemu process with only a machine name. */
    public void loadMachineByName(String value) {
        setStoredMachine(value);
    }

    //TODO: this should be accessible via a notifier and not directly
    void saveStateVMDB() {
        machineDatabase.updateMachineFieldAsync(
                MachineController.getInstance().getMachine(), MachineProperty.PAUSED, 1 + "");
    }

    /** True when a stored machine already uses this name (any status). */
    public boolean machineNameExists(String machineName) {
        if (machineName == null || machineName.trim().isEmpty())
            return false;
        try {
            return machineDatabase.getMachine(machineName) != null;
        } catch (Exception e) {
            return false;
        }
    }

    boolean createVM(String machineName) {
        return createVM(machineName, "x86_64");
    }

    boolean createVM(String machineName, String archName) {
        if (machineDatabase.getMachine(machineName) != null) {
            notifyEventListeners(Event.MachineCreateFailed, (Integer) R.string.VMNameExistsChooseAnother);
            return false;
        }
        Config.Arch chosen = Config.Arch.fromMachineArch(archName);
        LimboApplication.arch = chosen;
        if (!LimboApplication.isQemuProcess()) {
            try {
                LimboApplication.persistRuntimeConfig(LimboApplication.getInstance());
            } catch (Throwable ignored) {
            }
        }
        Machine machine = new Machine(machineName, true);
        machine.setArch(Config.Arch.toMachineArch(chosen));
        machine.normalizeFirmwareForArch();
        if (chosen == Config.Arch.x86_64) {
            // New x86_64 machines start on the q35 chipset. q35 has no IDE controller, so
            // the disks have to hang off the AHCI adapter and the CD-ROM off the
            // emulated LSI SCSI one, otherwise qemu refuses the machine at startup.
            machine.setMachineType("q35");
            machine.setHdaInterface("ahci");
            machine.setHdbInterface("ahci");
            machine.setHdcInterface("ahci");
            machine.setHddInterface("ahci");
            machine.setCdInterface("scsi");
        } else if (chosen == Config.Arch.arm64) {
            // AArch64 uses the QEMU virt board with virtio devices.
            machine.setMachineType("virt");
            machine.setCpu("Default");
            machine.setHdaInterface("virtio-blk");
            machine.setHdbInterface("virtio-blk");
            machine.setHdcInterface("virtio-blk");
            machine.setHddInterface("virtio-blk");
            machine.setCdInterface("virtio");
            machine.setNetworkCard("virtio-net-pci");
            machine.setVga("virtio-gpu-pci");
            machine.setEnableMTTCG(1);
            // Use KVM passthrough automatically when the device exposes /dev/kvm.
            java.io.File kvm = new java.io.File("/dev/kvm");
            if (kvm.exists() && kvm.canRead() && kvm.canWrite())
                machine.setEnableKVM(1);
        }
        notifyEventListeners(Event.MachineCreated, machineName);
        // The row is inserted only when the editor's check button commits the draft;
        // leaving the editor with back discards the new machine entirely.
        draftNew = true;
        draftOriginal = null;
        draftTarget = machine;
        MachineController.getInstance().setMachine(machine, false);
        notifyMachineStatusChangeListeners(machine, MachineStatus.Ready, null);
        return true;
    }

    protected void importMachines(String importFilePath) {
        importMachines(importFilePath, true);
    }

    protected void importMachines(String importFilePath, boolean overwrite) {
        setMachine(null);
        ArrayList<Machine> machines = MachineImporter.importMachines(importFilePath, overwrite);
        for (Machine machine : machines) {
            MachineFilePaths.insertRecentFilePath(Machine.FileType.CDROM, machine.getCdImagePath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.HDA, machine.getHdaImagePath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.HDB, machine.getHdbImagePath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.HDC, machine.getHdcImagePath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.HDD, machine.getHddImagePath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.SHARED_DIR, machine.getSharedFolderPath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.FDA, machine.getFdaImagePath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.FDB, machine.getFdbImagePath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.SD, machine.getSdImagePath());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.KERNEL, machine.getKernel());
            MachineFilePaths.insertRecentFilePath(Machine.FileType.INITRD, machine.getInitRd());
        }
        notifyEventListeners(Event.MachinesImported, machines);
    }

    public ArrayList<String> getStoredMachines() {
        return machineDatabase.getMachineNames();
    }

    /** All stored machines regardless of status, used by the export picker. */
    public ArrayList<String> getAllStoredMachines() {
        return machineDatabase.getAllMachineNames();
    }

    protected boolean deleteMachine(Machine machine) {
        return machineDatabase.deleteMachine(machine);
    }

    public Class<?> getServiceClass() {
        return serviceClass;
    }

    /** Called when the QEMU thread has finished: the VM is gone, but the app lives on. */
    protected void onVMExited() {
        final Machine exited = machine;
        if (exited == null)
            return;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                notifyMachineStatusChangeListeners(exited, MachineStatus.Stopped, null);
                // Never relaunch the task or kill the process here. The old code
                // posted a CLEAR_TASK launch intent and killed the pid, so the app
                // reappeared on a brand new home screen even though the user was
                // still in the editor (or had just returned from the SDL window).
                // Releasing the native libraries is enough: the SDL screen closes
                // itself and the launcher below it resumes normally.
                // The VM runs in the dedicated ":qemu" process. Instead of
                // dlclose()-ing the emulator (which crashed the next launch because
                // glib's global type registry survives), the whole process exits:
                // every native library is then released by the kernel and the next
                // VM starts from a genuinely clean slate.
                if (LimboApplication.isQemuProcess()) {
                    clearRunningMarker();
                    try {
                        Intent status = new Intent(Config.ACTION_VM_STATUS);
                        status.setPackage(LimboApplication.getInstance().getPackageName());
                        status.putExtra(Config.EXTRA_VM_RUNNING, false);
                        status.putExtra(Config.EXTRA_MACHINE_NAME, exited.getName());
                        LimboApplication.getInstance().sendBroadcast(status);
                    } catch (Throwable ignored) {
                    }
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            android.os.Process.killProcess(android.os.Process.myPid());
                        }
                    }, 2000);
                }
            }
        });
    }

    protected void onServiceStarted() {
        notifyMachineStatusChangeListeners(machine, getCurrStatus(), null);
    }

    protected void updateDisplay(int width, int height, int orientation) {
        machineExecutor.updateDisplay(width, height, orientation);
    }

    protected void onVMResolutionChanged(MachineExecutor machineExecutor, int vm_width, int vm_height) {
        if(machineExecutor == this.machineExecutor)
            notifyEventListeners(Event.MachineResolutionChanged, new Object[]{vm_width, vm_height});
    }

    public void setFullscreen() {
        machineExecutor.setFullscreen();
        notifyEventListeners(Event.MachineFullscreen, null);
    }

    public void enableAaudio(int value) {
        machineExecutor.enableAaudio(value);
    }

    public void ignoreBreakpointInvalidation(boolean value) {
        machineExecutor.ignoreBreakpointInvalidation(value?1:0);
    }

    public enum MachineStatus {
        Ready, Stopped, Saving, Paused, SaveCompleted, SaveFailed, Unknown, Running
    }

    public enum Event {
        MachineCreated, MachineCreateFailed, MachineLoaded, MachineResolutionChanged, MachineContinued, MachineFullscreen, MachinesImported, MachineCrashed
    }

    public interface OnMachineStatusChangeListener {
        void onMachineStatusChanged(Machine machine, MachineStatus status, Object o);
    }

    public interface OnEventListener {
        void onEvent(Machine machine, Event event, Object o);
    }


}
