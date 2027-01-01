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
package com.xiaoyumi.limbo.jni;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.machine.MachineAction;
import com.xiaoyumi.limbo.machine.MachineController;
import com.xiaoyumi.limbo.machine.MachineExecutor;
import com.xiaoyumi.limbo.machine.MachineProperty;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.main.LimboApplication;
import com.xiaoyumi.limbo.main.LimboSDLActivity;
import com.xiaoyumi.limbo.main.LimboSettingsManager;
import com.xiaoyumi.limbo.qmp.QmpClient;
import com.xiaoyumi.limbo.toast.ToastUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;


/**
 * Class is used to start and stop the qemu process and communicate file descriptions, mouse,
 * and keyboard events.
 */
class VMExecutor extends MachineExecutor {
    private static final String TAG = "VMExecutor";

    private static final String cdDeviceName = "ide1-cd0";
    private static final String fdaDeviceName = "floppy0";
    private static final String fdbDeviceName = "floppy1";
    private static final String sdDeviceName = "sd0";
    private static int vm_width;

    private static int vm_height;
    //TODO: make this a proper singleton but the views should not be able to access it
    private static VMExecutor mInstance;

    VMExecutor(MachineController machineController) {
        super(machineController);
        mInstance = this;
    }

    /**
     * This function is called when the machine resolution changes. This is called from SDL compat
     * extensions, see folder jni/compat/sdl-extensions
     *
     * @param width  Width
     * @param height Height
     */
    public static void onVMResolutionChanged(int width, int height) {
        vm_width = width;
        vm_height = height;
        mInstance.onResolutionChanged(vm_width, vm_height);
    }

    //JNI Methods
    private native String start(String storage_dir, String base_dir,
                                String lib_filename, String lib_path,
                                int sdl_scale_hint, Object[] params);

    private native String stop(int restart);

    public native void setSDLRefreshRateDefault(int value);

    public native void setSDLRefreshRateIdle(int value);

    public native int getSDLRefreshRateDefault();

    public native int getSDLRefreshRateIdle();

    public native void nativeIgnoreBreakpointInvalidate(int value);

    public native void nativeMouseEvent(int button, int action, int relative, int x, int y);

    public native void nativeMouseBounds(int xmin, int xmax, int ymin, int ymax);

    public native void nativeFullscreen();

    public native void nativeRefreshScreen(int value);

    public native void nativeSetDisplaySource(int source);

    public native void nativeEnableAaudio(int value, String aaudioLibName, String aaudioLibPath);

    /**
     * Unloads the whole qemu-system image (and everything it keeps alive) after the VM has
     * been shut down. Loading it again then starts from a clean state instead of reusing
     * the globals of the previous run.
     */
    private native void unloadQemu();

    @Override
    public void unloadNativeLibraries() {
        try {
            unloadQemu();
        } catch (Throwable t) {
            Log.w(TAG, "Could not unload qemu: " + t);
        }
    }

    /**
     * Prints parameters in qemu format
     *
     * @param params Parameters to be printed
     */
    public void printParams(String[] params) {
        Log.d(TAG, "Params:");
        for (int i = 0; i < params.length; i++) {
            Log.d(TAG, i + ": " + params[i]);
        }
    }

    // Translate to QEMU format
    private String getSoundCard() {
        if (Config.enableSDLSound && getMachine().getSoundCard() != null
                && !getMachine().getSoundCard().toLowerCase().equals("none"))
            return getMachine().getSoundCard();
        return null;
    }

private String getQemuLibrary() {
        if (LimboApplication.arch == null) {
            Log.w(TAG, "Guest arch unknown, defaulting to x86_64");
            LimboApplication.arch = Config.Arch.x86_64;
        }
        switch (LimboApplication.arch) {
            case x86:
            case x86_64:
                return "libqemu-system-x86_64.so";
            case arm:
            case arm64:
                return "libqemu-system-aarch64.so";
            case ppc:
                return "libqemu-system-ppc.so";
            case ppc64:
                return "libqemu-system-ppc64.so";
            case sparc:
                return "libqemu-system-sparc.so";
            case sparc64:
                return "libqemu-system-sparc64.so";
            default:
                throw new IllegalStateException("Unexpected value: " + LimboApplication.arch);
        }
    }

    private String getSaveStateName() {
        String machineSaveDirectory = MachineController.getInstance().getMachineSaveDir();
        return machineSaveDirectory + "/" + Config.stateFilename;
    }

    /**
     * Renders the command line the editor's current choices would produce, so it can be
     * copied out of the app. Everything that only makes sense inside this process (the
     * hibernate hand-off, the library file name) is stripped; the rest is verbatim.
     */
    public String buildLaunchCommand() {
        try {
            String[] params = prepareParams(LimboApplication.getInstance());
            StringBuilder command = new StringBuilder(
                    LimboApplication.arch == Config.Arch.arm64
                            ? "qemu-system-aarch64" : "qemu-system-x86_64");
            for (int i = 1; i < params.length; i++) {
                String param = params[i];
                if ("-incoming".equals(param)) {
                    // skip the hibernate hand-off and its argument
                    i++;
                    continue;
                }
                command.append(' ').append(shellQuote(param));
            }
            return command.toString();
        } catch (Exception ex) {
            Log.w(TAG, "Could not build the launch command: " + ex);
            return null;
        }
    }

    private static String shellQuote(String value) {
        if (value == null || value.isEmpty())
            return "''";
        if (value.indexOf(' ') < 0 && value.indexOf('\t') < 0 && value.indexOf('\'') < 0)
            return value;
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private String[] prepareParams(Context context) throws Exception {
        ArrayList<String> paramsList = new ArrayList<>();
        paramsList.add(getQemuLibrary());
        addUIOptions(context, paramsList);
        addCpuBoardOptions(paramsList);
        addDrives(paramsList);
        addRemovableDrives(paramsList);
        addBootOptions(paramsList);
        addFirmwareOptions(context, paramsList);
        addGraphicsOptions(paramsList);
        addAudioOptions(paramsList);
        addNetworkOptions(paramsList);
        addGenericOptions(context, paramsList);
        addAdvancedOptions(paramsList);
        addAccelerationOptions(paramsList);
        // hibernate state must come last: -incoming defer
        addStateOptions(paramsList);
        return paramsList.toArray(new String[0]);
    }

    /**
     * Adds the vm state file description to the qemu parameters for resuming the vm
     *
     * @param paramsList Existing parameter list to be passed to qemu
     */
    private void addStateOptions(ArrayList<String> paramsList) {
        if (MachineController.getInstance().isPaused()
                && new File(getSaveStateName()).exists()) {
            // Keep QEMU waiting; the Java side sends migrate-incoming with file: later.
            Log.d(TAG, "Resuming from " + getSaveStateName() + " with -incoming defer");
            paramsList.add("-incoming");
            paramsList.add("defer");
        }
    }

    private void addUIOptions(Context context, ArrayList<String> paramsList) {
        if (MachineController.getInstance().isVNCEnabled()) {
            paramsList.add("-vnc");
            String vncParam = "";
            if (LimboSettingsManager.getVNCEnablePassword(context)) {
                //TODO: Allow connections from External
                // Use with x509 auth and TLS for encryption
                vncParam += ":1";
            } else {
                // Allow connections only from localhost using localsocket without
                // a password
                vncParam += Config.defaultVNCHost + ":" + Config.defaultVNCPort;
            }
            if (LimboSettingsManager.getVNCEnablePassword(context))
                vncParam += ",password";

            paramsList.add(vncParam);

        } else {
            // Limbo: expose the serial and parallel ports as app-private unix
            // sockets. The SDL display-source switcher renders these consoles
            // itself in Compose (ComposeQemuConsole.kt) instead of asking
            // QEMU's SDL backend to paint a text console, so they work the
            // same in 2D and OpenGL modes.
            paramsList.add("-chardev");
            paramsList.add("socket,id=limbo_serial,path="
                    + Config.getQemuSerialSocketPath(context) + ",server=on,wait=off");
            paramsList.add("-serial");
            paramsList.add("chardev:limbo_serial");

            paramsList.add("-chardev");
            paramsList.add("socket,id=limbo_parallel,path="
                    + Config.getQemuParallelSocketPath(context) + ",server=on,wait=off");
            paramsList.add("-parallel");
            paramsList.add("chardev:limbo_parallel");
        }

        // Limbo: expose the human monitor (HMP) on an app-private unix socket
        // for the "QEMU 监视器" dialog and the in-place monitor console.
        paramsList.add("-monitor");
        paramsList.add("unix:" + Config.getQemuMonitorSocketPath(context)
                + ",server=on,wait=off");

        if (getMachine().getKeyboard() != null) {
            paramsList.add("-k");
            paramsList.add(getMachine().getKeyboard());
        }

        if (getMachine().getMouse() != null && !getMachine().getMouse().equals("ps2")) {
            paramsList.add("-usb");
            paramsList.add("-device");
            paramsList.add(getMachine().getMouse());
        }
    }

    private void addAdvancedOptions(ArrayList<String> paramsList) {

        if (getMachine().getExtraParams() != null && !getMachine().getExtraParams().trim().equals("")) {
            String[] paramsTmp = getMachine().getExtraParams().split(" ");
            paramsList.addAll(Arrays.asList(paramsTmp));
        }
    }

    private void addAudioOptions(ArrayList<String> paramsList) {
        if (getSoundCard() != null) {
            // QEMU 9 dropped -soundhw: the audio backend and the card are declared together
            paramsList.add("-audio");
            paramsList.add("driver=sdl,id=audiodev0,model=" + getSoundCard());
        }
    }

    private void addGenericOptions(Context context, ArrayList<String> paramsList) {
        paramsList.add("-L");
        paramsList.add(LimboApplication.getBasefileDir());
        if (LimboSettingsManager.getEnableQmp(context)) {
            paramsList.add("-qmp");
            if (getQMPAllowExternal()) {
                String qmpParams = "tcp:";
                qmpParams += (":" + Config.QMPPort);
                qmpParams += ",server,nowait";
                paramsList.add(qmpParams);
            } else {
                //Specify a unix local domain as localhost to limit to local connections only
                String qmpParams = "unix:";
                qmpParams += LimboApplication.getLocalQMPSocketPath();
                qmpParams += ",server,nowait";
                paramsList.add(qmpParams);
            }
        }

        //Enable Tracing log
        if (Config.enableTracingLog) {
            paramsList.add("-D");
            paramsList.add(Config.traceLogFile);
            paramsList.add("--trace");
            paramsList.add("events=" + Config.traceEventsFile);
            paramsList.add("--trace");
            paramsList.add("file=" + Config.traceDir);
        }

        if (Config.overrideTbSize) {
            paramsList.add("-tb-size");
            paramsList.add(Config.tbSize); //Don't increase it crashes
        }

        if (LimboApplication.getQemuVersion() == 20901) {
            paramsList.add("-realtime");
            paramsList.add("mlock=off");
        } else {
            paramsList.add("-overcommit");
            paramsList.add("mem-lock=off");
        }

        paramsList.add("-rtc");
        paramsList.add("base=localtime");

        if (!Config.enableDefaultDevices)
            paramsList.add("-nodefaults");
    }

    private void addCpuBoardOptions(ArrayList<String> paramsList) {

        //XXX: SMP is not working correctly for some guest OSes
        //so we enable multi core only under KVM
        // anyway regular emulation is not gaining any benefit unless mttcg is enabled but that
        // doesn't work for x86 guests yet
        int cores = getMachine().getCpuNum();
        int threads = getMachine().getCpuThreads();
        // qemu rejects a topology where threads do not divide the core count, so
        // fall back to one thread for imported or otherwise stale data.
        if (threads < 1 || cores < 1 || threads > cores || cores % threads != 0)
            threads = 1;
        if (cores > 1) {
            paramsList.add("-smp");
            paramsList.add(threads > 1 ? "cpus=" + cores + ",threads=" + threads : cores + "");
        }
        if (getMachineType() != null && !getMachineType().equals("Default")) {
            paramsList.add("-M");
            paramsList.add(getMachineType());
        }

        //FIXME: something is wrong with quoting that doesn't let sparc qemu find the cpu def
        // for now we remove the cpu drop downlist items for sparc
        String cpu = getMachine().getCpu();
        if (getMachine().getCpu() != null && getMachine().getCpu().contains(" "))
            cpu = "'" + getMachine().getCpu() + "'"; // XXX: needed for sparc cpu names

        // AArch64 KVM guests must use the host CPU model unless the user chose one.
        if (LimboApplication.arch == Config.Arch.arm64 && getMachine().getEnableKVM() != 0
                && (cpu == null || cpu.equals("Default"))) {
            cpu = "host";
        }
        //XXX: we disable tsc feature for x86 since some guests are kernel panicking
        // if the cpu has not specified by user we use the internal qemu32/64
        if (getMachine().getDisableTSC() == 1 && (LimboApplication.arch == Config.Arch.x86 || LimboApplication.arch == Config.Arch.x86_64)) {
            if (cpu == null || cpu.equals("Default")) {
                if (LimboApplication.arch == Config.Arch.x86)
                    cpu = "qemu32";
                else if (LimboApplication.arch == Config.Arch.x86_64)
                    cpu = "qemu64";
            }
            cpu += ",-tsc";
        }

        if (getMachine().getDisableAcpi() != 0) {
            paramsList.add("-no-acpi"); //disable ACPI
        }
        if (getMachine().getDisableHPET() != 0) {
            paramsList.add("-no-hpet"); //        disable HPET
        }

        if (cpu != null && !cpu.equals("Default")) {
            paramsList.add("-cpu");
            paramsList.add(cpu);
        }

        paramsList.add("-m");
        paramsList.add(getMachine().getMemory() + "");
    }


    private void addAccelerationOptions(ArrayList<String> paramsList) {

        // XXX: we add the acceleration options after the extra params
        // this is due to QEMU applying the first instance of this option
        // so the extra params cannot override it.
        if (getMachine().getEnableKVM() != 0) {
            paramsList.add("-enable-kvm");
        } else {
            paramsList.add("-accel");
            String tcgParams = "tcg";
            if (getMachine().getEnableMTTCG() != 0) {
                tcgParams += ",thread=multi";
            } else {
                tcgParams += ",thread=single";
            }
            paramsList.add(tcgParams);
        }
    }

    private String getMachineType() {
        String machineType = getMachine().getMachineType();
        if ((LimboApplication.arch == Config.Arch.x86 || LimboApplication.arch == Config.Arch.x86_64)
                && machineType == null) {
            machineType = "pc";
        } else if ((LimboApplication.arch == Config.Arch.ppc || LimboApplication.arch == Config.Arch.ppc64)
                && "Default".equals(machineType)) {
            machineType = null;
        } else if (LimboApplication.arch == Config.Arch.arm64) {
            // AArch64 must always use the virt board matching the AAVMF firmware.
            if (machineType == null || "Default".equals(machineType)
                    || !machineType.startsWith("virt") && !machineType.equals("sbsa-ref"))
                machineType = "virt";
        } else if ((LimboApplication.arch == Config.Arch.sparc || LimboApplication.arch == Config.Arch.sparc64)
                && "Default".equals(machineType)) {
            machineType = null;
        }
        return machineType;
    }

    private void addNetworkOptions(ArrayList<String> paramsList) throws Exception {

        String network = getNetCfg();
        if (network != null) {
            paramsList.add("-net");
            if (network.equals("user")) {
                String netParams = network;
                String hostFwd = getHostFwd();
                if (hostFwd != null) {

                    //hostfwd=[tcp|udp]:[hostaddr]:hostport-[guestaddr]:guestport{,hostfwd=...}
                    // example forward ssh from guest port 2222 to guest port 22:
                    // hostfwd=tcp::2222-:22
                    if (hostFwd.startsWith("hostfwd")) {
                        throw new Exception("Invalid format for Host Forward, should be: tcp:hostport1:guestport1,udp:hostport2:questport2,...");
                    }
                    String[] hostFwdParams = hostFwd.split(",");
                    for (int i = 0; i < hostFwdParams.length; i++) {
                        netParams += ",";
                        String[] hostfwdparam = hostFwdParams[i].split(":");
                        netParams += ("hostfwd=" + hostfwdparam[0] + "::" + hostfwdparam[1] + "-:" + hostfwdparam[2]);
                    }
                }
                paramsList.add(netParams);
            } else if (network.equals("tap")) {
                paramsList.add("tap,vlan=0,ifname=tap0,script=no");
            } else if (network.equals("none")) {
                paramsList.add("none");
            } else {
                //Unknown interface
                paramsList.add("none");
            }
        }

        String networkCard = getNicCard();
        if (networkCard != null) {
            paramsList.add("-net");
            String nicParams = "nic";
            if (network.equals("tap"))
                nicParams += ",vlan=0";
            if (!networkCard.equals("Default"))
                nicParams += (",model=" + networkCard);
            paramsList.add(nicParams);
        }
    }

    private String getHostFwd() {
        if (getMachine().getNetwork().equals("User")) {
            if (getMachine().getHostFwd() != null && !getMachine().getHostFwd().equals(""))
                return getMachine().getHostFwd();
        }
        return null;
    }

    private String getNicCard() {
        if (getMachine().getNetwork() == null || getMachine().getNetwork().equals("None")) {
            return null;
        } else if (getMachine().getNetwork().equals("User")) {
            return getMachine().getNetworkCard();
        } else if (getMachine().getNetwork().equals("TAP")) {
            return getMachine().getNetworkCard();
        }
        return null;
    }

    private String getNetCfg() {
        if (getMachine().getNetwork() == null || getMachine().getNetwork().equals("None")) {
            return "none";
        } else if (getMachine().getNetwork().equals("User")) {
            return "user";
        } else if (getMachine().getNetwork().equals("TAP")) {
            return "tap";
        }
        return null;
    }

    /**
     * Installs an UEFI firmware (OVMF) as the guest BIOS. The code image is read only, the VARS
     * image has to be writable so the guest keeps its NVRAM settings between boots, therefore both
     * are copied out of the APK assets into the app private directory once.
     */
    private void addFirmwareOptions(Context context, ArrayList<String> paramsList) throws Exception {
        if (LimboApplication.arch == Config.Arch.arm64) {
            // Direct kernel boot (Linux) does not need the UEFI firmware.
            String kernel = getKernel();
            if (kernel != null && !kernel.isEmpty())
                return;
            // AArch64 has no built-in BIOS: always boot with the ARM64 EDK2 AAVMF
            // firmware matching the virt machine. Never fall back to launching
            // without firmware, which leaves the guest without any display output.
            File dir = new File(context.getFilesDir(), "firmware");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new Exception("Could not create firmware directory: " + dir);
            }
            File efi = new File(dir, "QEMU_EFI.fd");
            try {
                copyAssetVerified(context, "firmware/QEMU_EFI.fd", efi);
            } catch (Exception e) {
                Log.e(TAG, "Could not install AArch64 firmware: " + e);
                throw new Exception("AArch64 requires ARM64 UEFI firmware (QEMU_EFI.fd): " + e);
            }
            paramsList.add("-bios");
            paramsList.add(efi.getAbsolutePath());
            return;
        }
        String firmware = getMachine().getFirmware();
        if (firmware == null || firmware.equals("Default") || firmware.equals("AAVMF"))
            return;

        String base = firmware.equals("OVMF ia32") ? "OVMF32" : "OVMF";
        File dir = new File(context.getFilesDir(), "firmware");
        if (!dir.exists() && !dir.mkdirs()) {
            Log.e(TAG, "Could not create firmware directory: " + dir);
            return;
        }

        File code = new File(dir, base + "_CODE.fd");
        File vars = new File(dir, base + "_VARS.fd");
        try {
            copyAsset(context, "firmware/" + base + "_CODE.fd", code);
            copyAsset(context, "firmware/" + base + "_VARS.fd", vars);
        } catch (Exception e) {
            Log.e(TAG, "Could not install firmware " + base + ": " + e);
            return;
        }

        paramsList.add("-drive");
        paramsList.add("if=pflash,format=raw,unit=0,readonly=on,file=" + code.getAbsolutePath());
        paramsList.add("-drive");
        paramsList.add("if=pflash,format=raw,unit=1,file=" + vars.getAbsolutePath());
    }

    private void copyAssetVerified(Context context, String assetName, File target) throws Exception {
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        if (tmp.exists())
            tmp.delete();
        InputStream is = context.getAssets().open(assetName);
        FileOutputStream os = new FileOutputStream(tmp);
        try {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) != -1)
                os.write(buffer, 0, read);
        } finally {
            os.close();
            is.close();
        }
        if (!tmp.exists() || tmp.length() < 1024 * 1024) {
            tmp.delete();
            throw new Exception("Firmware asset is empty or truncated: " + assetName);
        }
        if (target.exists() && !target.delete())
            throw new Exception("Could not replace stale firmware: " + target);
        if (!tmp.renameTo(target))
            throw new Exception("Could not install firmware: " + target);
        Log.d(TAG, "Installed firmware asset " + assetName + " -> " + target);
    }

    private void copyAsset(Context context, String assetName, File target) throws Exception {
        if (target.exists())
            return;
        InputStream is = context.getAssets().open(assetName);
        FileOutputStream os = new FileOutputStream(target);
        try {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) != -1)
                os.write(buffer, 0, read);
        } finally {
            os.close();
            is.close();
        }
        Log.d(TAG, "Installed firmware asset " + assetName + " -> " + target);
    }

    private void addGraphicsOptions(ArrayList<String> paramsList) {
        String vga = getMachine().getVga();
        if (LimboApplication.arch == Config.Arch.arm64
                && (vga == null || vga.isEmpty() || "Default".equals(vga)
                    || "std".equals(vga))) {
            // AArch64 virt has no legacy VGA; always expose a virtio-gpu display.
            vga = "virtio-gpu-pci";
        }
        if (vga != null) {
            if (vga.equals("Default")) {
                //do nothing
            } else if (vga.equals("virtio-gpu-pci")
                    || vga.equals("virtio-vga")
                    || vga.equals("virtio-gpu-gl-pci")
                    || vga.equals("virtio-vga-gl")) {
                // only one VGA adapter may exist, so switch the default one off first
                if (vga.equals("virtio-gpu-gl-pci") || vga.equals("virtio-vga-gl")) {
                    paramsList.add("-display");
                    paramsList.add("sdl,gl=es");
                }
                paramsList.add("-vga");
                paramsList.add("none");
                paramsList.add("-device");
                paramsList.add(vga);
            } else if (vga.equals("nographic")) {
                paramsList.add("-nographic");
            } else {
                paramsList.add("-vga");
                paramsList.add(vga);
            }
        }
    }

    private void addBootOptions(ArrayList<String> paramsList) {
        if (getBootDevice() != null) {
            paramsList.add("-boot");
            paramsList.add(getBootDevice());
        }

        String kernel = getKernel();
        if (kernel != null && !kernel.equals("")) {
            paramsList.add("-kernel");
            paramsList.add(kernel);
        }

        String initrd = getInitRd();
        if (initrd != null && !initrd.equals("")) {
            paramsList.add("-initrd");
            paramsList.add(initrd);
        }

        if (getMachine().getAppend() != null && !getMachine().getAppend().equals("")) {
            paramsList.add("-append");
            paramsList.add(getMachine().getAppend());
        }
    }

    private String getBootDevice() {
        if (LimboApplication.arch == Config.Arch.arm || LimboApplication.arch == Config.Arch.arm64) {
            return null;
        } else if (getMachine().getBootDevice().equals("Default")) {
            return null;
        } else if (getMachine().getBootDevice().equals("CDROM")) {
            return "d";
        } else if (getMachine().getBootDevice().equals("Floppy")) {
            return "a";
        } else if (getMachine().getBootDevice().equals("Hard Disk")) {
            return "c";
        }
        return null;
    }

    private String getInitRd() {
        String initrd = getMachine().getInitRd();
        if (initrd == null || initrd.equals("None") || initrd.trim().equals(""))
            return null;
        return FileUtils.encodeDocumentFilePath(initrd);
    }

    private String getKernel() {
        String kernel = getMachine().getKernel();
        if (kernel == null || kernel.equals("None") || kernel.trim().equals(""))
            return null;
        return FileUtils.encodeDocumentFilePath(kernel);
    }

    public String getDriveFilePath(String driveFilePath) {
        String imgPath = driveFilePath;
        if (imgPath == null || imgPath.equals("None"))
            return null;
        imgPath = FileUtils.encodeDocumentFilePath(imgPath);
        return imgPath;
    }

    public void addDrives(ArrayList<String> paramsList) {
        if (!Config.legacyDrives) {
            addDiskControllers(paramsList);
        }
        addHardDisk(paramsList, getDriveFilePath(getMachine().getHdaImagePath()),
                0, getMachine().getHdaInterface());
        addHardDisk(paramsList, getDriveFilePath(getMachine().getHdbImagePath()),
                1, getMachine().getHdbInterface());
        addHardDisk(paramsList, getDriveFilePath(getMachine().getHdcImagePath()),
                2, getMachine().getHdcInterface());
        addHardDisk(paramsList, getDriveFilePath(getMachine().getHddImagePath()),
                3, getMachine().getHddInterface());
        addSharedFolder(paramsList, getDriveFilePath(getMachine().getSharedFolderPath()));
    }

    /**
     * QEMU only understands none/writethrough/writeback/directsync/unsafe. The preference used
     * to fall back to the localized R.string.Default ("默认" in Chinese), which QEMU rejects with
     * "Invalid cache mode", so anything that is not an explicit known mode is dropped here.
     */
    private String qemuCacheOption() {
        String cache = LimboSettingsManager.getDiskCache(LimboApplication.getInstance());
        if (cache == null)
            return "";
        cache = cache.trim();
        if (cache.equalsIgnoreCase("default") || cache.equals(""))
            return "";
        if (cache.equals("none") || cache.equals("writethrough") || cache.equals("writeback")
                || cache.equals("directsync") || cache.equals("unsafe"))
            return ",cache=" + cache;
        return "";
    }

    private boolean isScsiInterface(String iface) {
        return "scsi".equals(iface);
    }

    private boolean isVirtioScsiInterface(String iface) {
        return "virtio-scsi".equals(iface);
    }

    private boolean isAhciInterface(String iface) {
        return "ahci".equals(iface);
    }

    private boolean isVirtioInterface(String iface) {
        return "virtio".equals(iface) || "virtio-blk".equals(iface);
    }

    private boolean isNvmeInterface(String iface) {
        return "nvme".equals(iface);
    }

    private String[] diskInterfaces() {
        return new String[]{getMachine().getHdaInterface(), getMachine().getHdbInterface(),
                getMachine().getHdcInterface(), getMachine().getHddInterface()};
    }

    /**
     * Creates one controller device per bus type actually used by the disks. Emitting the
     * controller only when a disk needs it keeps "no disk" machines identical to the old
     * command line, and using a distinct id per controller lets mixed setups still work.
     */
    private void addDiskControllers(ArrayList<String> paramsList) {
        boolean ahci = false;
        boolean scsi = false;
        boolean virtioScsi = false;
        for (String iface : diskInterfaces()) {
            if (isAhciInterface(iface))
                ahci = true;
            else if (isScsiInterface(iface))
                scsi = true;
            else if (isVirtioScsiInterface(iface))
                virtioScsi = true;
        }
        String cdIface = getMachine().getCDInterface();
        if ("scsi".equals(cdIface) && !scsi && !virtioScsi)
            scsi = true;
        // "virtio" for the CD drive is exposed as a SCSI CD-ROM on a virtio-scsi HBA.
        if ("virtio".equals(cdIface))
            virtioScsi = true;
        if (ahci) {
            paramsList.add("-device");
            paramsList.add("ich9-ahci,id=ahci");
        }
        if (scsi) {
            paramsList.add("-device");
            paramsList.add("lsi53c895a,id=scsibus");
        }
        if (virtioScsi) {
            paramsList.add("-device");
            paramsList.add("virtio-scsi-pci,id=vscsibus");
        }
    }

    private String scsiBusFor(String iface) {
        return isVirtioScsiInterface(iface) ? "vscsibus.0" : "scsibus.0";
    }

    private java.util.HashSet<Integer> usedIdeIndices() {
        java.util.HashSet<Integer> used = new java.util.HashSet<>();
        String[] paths = {getMachine().getHdaImagePath(), getMachine().getHdbImagePath(),
                getMachine().getHdcImagePath(), getMachine().getHddImagePath()};
        String[] ifaces = diskInterfaces();
        for (int i = 0; i < 4; i++) {
            if (paths[i] != null && !paths[i].trim().equals("")
                    && !isScsiInterface(ifaces[i]) && !isVirtioScsiInterface(ifaces[i])
                    && !isAhciInterface(ifaces[i]) && !isVirtioInterface(ifaces[i])
                    && !isNvmeInterface(ifaces[i])) {
                used.add(i);
            }
        }
        return used;
    }

    private int freeIdeIndex() {
        java.util.HashSet<Integer> used = usedIdeIndices();
        int[] preferred = {2, 3, 1, 0};
        for (int index : preferred) {
            if (!used.contains(index))
                return index;
        }
        return -1;
    }

    public void addHardDisk(ArrayList<String> paramsList, String imagePath, int index, String hdInterface) {
        if (imagePath != null && !imagePath.trim().equals("")) {
            if (Config.legacyDrives) {
                switch (index) {
                    case 0:
                        paramsList.add("-hda");
                        break;
                    case 1:
                        paramsList.add("-hdb");
                        break;
                    case 2:
                        paramsList.add("-hdc");
                        break;
                    case 3:
                        paramsList.add("-hdd");
                        break;
                }
                paramsList.add(imagePath);
            } else {
                String cacheOpt = qemuCacheOption();
                if (isScsiInterface(hdInterface) || isVirtioScsiInterface(hdInterface)) {
                    String id = "hd" + index;
                    paramsList.add("-drive");
                    paramsList.add("if=none,id=" + id + ",media=disk,file=" + imagePath + cacheOpt);
                    paramsList.add("-device");
                    paramsList.add("scsi-hd,drive=" + id + ",bus=" + scsiBusFor(hdInterface)
                            + ",scsi-id=" + index + ",lun=0");
                } else if (isAhciInterface(hdInterface)) {
                    String id = "hd" + index;
                    paramsList.add("-drive");
                    paramsList.add("if=none,id=" + id + ",media=disk,file=" + imagePath + cacheOpt);
                    paramsList.add("-device");
                    paramsList.add("ide-hd,drive=" + id + ",bus=ahci." + index);
                } else if (isNvmeInterface(hdInterface)) {
                    String id = "hd" + index;
                    paramsList.add("-drive");
                    paramsList.add("if=none,id=" + id + ",media=disk,file=" + imagePath + cacheOpt);
                    paramsList.add("-device");
                    paramsList.add("nvme,drive=" + id + ",serial=limbo" + index);
                } else {
                    paramsList.add("-drive");
                    String param;
                    if (isVirtioInterface(hdInterface)) {
                        param = "if=virtio,media=disk,file=" + imagePath + cacheOpt;
                    } else {
                        param = "index=" + index + ",if=ide,media=disk,file=" + imagePath + cacheOpt;
                    }
                    paramsList.add(param);
                }
            }
        }
    }

    public void addSharedFolder(ArrayList<String> paramsList, String sharedFolderPath) {
        if (Config.enableSharedFolder && sharedFolderPath != null) {
            //XXX; We use hdd to mount any virtual fat drives
            int shareIndex = freeIdeIndex();
            if (shareIndex < 0)
                return;
            paramsList.add("-drive"); //empty
            // pick a free IDE slot, otherwise it collides with hdd (index 3)
            String driveParams = "index=" + shareIndex;
            driveParams += ",media=disk";
            driveParams += ",if=ide";
            driveParams += ",format=raw";
            driveParams += ",file=fat:";
            driveParams += "rw:"; //Always Read/Write
            driveParams += sharedFolderPath;
            paramsList.add(driveParams);
        }

    }

    public void addRemovableDrives(ArrayList<String> paramsList) {
        String cdImagePath = getDriveFilePath(getMachine().getCdImagePath());
        // Keep the CD-ROM device around even when the tray is empty, otherwise a
        // runtime "insert media" (QMP eject/change) fails: the device simply does
        // not exist because it was never created at startup.
        boolean cdEnabled = getMachine().isEnableCDROM() || cdImagePath != null;
        if (cdEnabled) {
            if (Config.legacyDrives) {
                if (cdImagePath != null) {
                    paramsList.add("-cdrom");
                    paramsList.add(cdImagePath);
                }
            } else {
                String cdInterface = getMachine().getCDInterface();
                String fileOpt = (cdImagePath != null && !cdImagePath.equals("")) ? ",file=" + cdImagePath : "";
                if ("scsi".equals(cdInterface) || "virtio".equals(cdInterface)) {
                    String bus;
                    if ("virtio".equals(cdInterface)) {
                        // addDiskControllers() emits the virtio-scsi HBA for this case.
                        bus = "vscsibus";
                    } else {
                        boolean hasScsi = false;
                        boolean hasVirtioScsi = false;
                        for (String iface : diskInterfaces()) {
                            if (isScsiInterface(iface))
                                hasScsi = true;
                            if (isVirtioScsiInterface(iface))
                                hasVirtioScsi = true;
                        }
                        if (hasScsi) {
                            bus = "scsibus";
                        } else if (hasVirtioScsi) {
                            bus = "vscsibus";
                        } else {
                            // no SCSI HBA was emitted by the disks, attach the CD to its own
                            bus = "cdscsibus";
                            paramsList.add("-device");
                            paramsList.add("lsi53c895a,id=" + bus);
                        }
                    }
                    paramsList.add("-drive");
                    paramsList.add("if=none,id=cd0,media=cdrom" + fileOpt);
                    paramsList.add("-device");
                    paramsList.add("scsi-cd,drive=cd0,bus=" + bus + ".0,scsi-id=4,lun=0");
                } else {
                    int cdIndex = freeIdeIndex();
                    if (cdIndex >= 0) {
                        paramsList.add("-drive"); //empty
                        String param = "index=" + cdIndex;
                        param += ",if=ide,media=cdrom";
                        param += fileOpt;
                        paramsList.add(param);
                    }
                }
            }
        }

        String fdaImagePath = getDriveFilePath(getMachine().getFdaImagePath());
        boolean fdaEnabled = getMachine().isEnableFDA() || fdaImagePath != null;
        if (Config.enableEmulatedFloppy && fdaEnabled) {
            if (Config.legacyDrives) {
                paramsList.add("-fda");
                paramsList.add(fdaImagePath);
            } else {
                paramsList.add("-drive"); //empty
                String param = "index=0,if=floppy";
                if (!fdaImagePath.equals("")) {
                    param += ",file=" + fdaImagePath;
                }
                paramsList.add(param);
            }
        }

        String fdbImagePath = getDriveFilePath(getMachine().getFdbImagePath());
        boolean fdbEnabled = getMachine().isEnableFDB() || fdbImagePath != null;
        if (Config.enableEmulatedFloppy && fdbEnabled) {
            if (Config.legacyDrives) {
                paramsList.add("-fdb");
                paramsList.add(fdbImagePath);
            } else {
                paramsList.add("-drive"); //empty
                String param = "index=1,if=floppy";
                if (!fdbImagePath.equals("")) {
                    param += ",file=" + fdbImagePath;
                }
                paramsList.add(param);
            }
        }

        String sdImagePath = getDriveFilePath(getMachine().getSdImagePath());
        if (Config.enableEmulatedSDCard && sdImagePath != null) {
            if (Config.legacyDrives) {
                paramsList.add("-sd");
                paramsList.add(sdImagePath);
            } else {
                // x86 machines have no sd-bus of their own; sdhci-pci provides
                // one and sd-card attaches to it.
                paramsList.add("-device");
                paramsList.add("sdhci-pci");
                paramsList.add("-device");
                paramsList.add("sd-card,drive=sd0");
                paramsList.add("-drive");
                String param = "if=none,id=sd0";
                if (!sdImagePath.equals("")) {
                    param += ",file=" + sdImagePath;
                }
                paramsList.add(param);
            }
        }

    }


    /**
     * change the vnc password before we connect
     * The user is also prompted to create a certificate
     *
     * @param vncPassword The VNC password to be send to QEMU
     */
    protected void vncchangepassword(String vncPassword) throws Exception {
        String res = QmpClient.sendCommand(QmpClient.getChangeVncPasswdCommand(vncPassword));
        String desc = null;
        if (res != null && !res.equals("")) {
            JSONObject resObj = new JSONObject(res);
            if (resObj != null && !resObj.equals("") && res.contains("error")) {
                String resInfo = resObj.getString("error");
                if (resInfo != null && !resInfo.equals("")) {
                    JSONObject resInfoObj = new JSONObject(resInfo);
                    desc = resInfoObj.getString("desc");
                    Log.e(TAG, desc);
                }
            }
        }
    }

    protected String changedev(String dev, String value) {
        String response = QmpClient.sendCommand(QmpClient.getChangeDeviceCommand(dev, value));
        String displayDevValue = FileUtils.getFullPathFromDocumentFilePath(value);
        if (Config.debug)
            ToastUtils.toastLong(LimboApplication.getInstance(), Gravity.BOTTOM,
                    LimboApplication.getInstance().getString(R.string.ChangedDevice) + ": "
                            + dev + ": " + displayDevValue);
        return response;
    }

    protected String ejectdev(String dev) {
        String response = QmpClient.sendCommand(QmpClient.getEjectDeviceCommand(dev));
        if (Config.debug)
            ToastUtils.toastLong(LimboApplication.getInstance(), Gravity.BOTTOM,
                    LimboApplication.getInstance().getString(R.string.EjectedDevice) + ": " + dev);
        return response;
    }


    /**
     * Starts the service that will later start the qemu process
     */
    public void startService() {
        Intent i = new Intent(Config.ACTION_START, null, LimboApplication.getInstance(),
                MachineController.getInstance().getServiceClass());
        Bundle b = new Bundle();
        if (MachineController.getInstance().getMachine() != null)
            b.putString(Config.EXTRA_MACHINE_NAME, MachineController.getInstance().getMachine().getName());
        i.putExtras(b);
        Log.d(TAG, "Starting VM service");
        LimboApplication.getInstance().startService(i);
    }

    /**
     * Starts the native process. This should be called from a background thread from a
     * foreground service in order to prevent the process from being killed
     *
     * @return String from the native code vm-executor-jni.cpp
     */
    private void deleteStaleSocket(String path) {
        if (path == null)
            return;
        File file = new File(path);
        if (file.exists() && !file.delete())
            Log.w(TAG, "Could not delete stale socket " + path);
    }

    public String start() {
        String res = null;
        try {
            // Remove stale control sockets from a previous process. QEMU refuses
            // to bind an existing unix socket path, which silently leaves both
            // QMP and the HMP monitor unavailable for the new VM.
            deleteStaleSocket(Config.getQemuMonitorSocketPath(LimboApplication.getInstance()));
            deleteStaleSocket(Config.getQemuSerialSocketPath(LimboApplication.getInstance()));
            deleteStaleSocket(Config.getQemuParallelSocketPath(LimboApplication.getInstance()));
            deleteStaleSocket(LimboApplication.getLocalQMPSocketPath());
            boolean resuming = getMachine().getPaused() == 1 && new File(getSaveStateName()).exists();
            if (!resuming) {
                deleteStateFile();
                // A paused flag without a state file left over from an earlier power
                // off would otherwise keep the machine reported as "Paused" forever.
                if (getMachine().getPaused() == 1)
                    MachineController.getInstance().markVmResumed();
            }
            String[] params = prepareParams(LimboApplication.getInstance());
            printParams(params);
            // QEMU's gui_refresh_interval_default/idle globals reset to their
            // compile-time defaults (30/300 ms) on every new VM image; push the
            // user's saved settings in as soon as the library is loaded.
            syncSdlRefreshRatesWithQemu();
            // XXX: for VNC we need to resume manually after a reasonable amount of time
            if (resuming && MachineController.getInstance().isVNCEnabled()) {
                continueVM(5000);
            }

            if (MachineController.getInstance().isVNCEnabled() && LimboSettingsManager.getVNCEnablePassword(LimboApplication.getInstance())) {
                changeVncPass(LimboApplication.getInstance(), 2000);
            }

            ignoreBreakpointInvalidation(LimboSettingsManager.getIgnoreBreakpointInvalidation(LimboApplication.getInstance())?1:0, 2000);
            QmpClient.setExternal(LimboSettingsManager.getEnableExternalQMP(LimboApplication.getInstance()));
            if (resuming)
                resumeFromHibernate();
            String libFilename = getQemuLibrary();
            res = start(Config.storagedir, LimboApplication.getBasefileDir(),
                    libFilename, FileUtils.getNativeLibDir(LimboApplication.getInstance()) + "/" + libFilename,
                    Config.SDLHintScale, params);
        } catch (Exception ex) {
            ToastUtils.toastLong(LimboApplication.getInstance(), ex.getMessage());
            return res;
        }
        return res;
    }

    private void syncSdlRefreshRatesWithQemu() {
        final Context app = LimboApplication.getInstance();
        final int savedDefault = LimboSettingsManager.getSdlRefreshMs(app, false);
        final int savedIdle = LimboSettingsManager.getSdlRefreshMs(app, true);
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                // The JNI layer only dlopen()s the qemu image inside the native
                // start() call, so poll until the exported globals are visible.
                for (int i = 0; i < 1200; i++) {
                    try {
                        Thread.sleep(25);
                    } catch (InterruptedException e) {
                        return;
                    }
                    try {
                        if (getSDLRefreshRateDefault() > 0) {
                            setSDLRefreshRateDefault(savedDefault);
                            setSDLRefreshRateIdle(savedIdle);
                            Log.d(TAG, "Applied SDL refresh intervals: default=" + savedDefault
                                    + "ms, idle=" + savedIdle + "ms");
                            return;
                        }
                    } catch (Throwable ignored) {
                    }
                }
                Log.w(TAG, "QEMU did not expose gui_refresh_interval_*; SDL refresh settings are inactive");
            }
        }, "limbo-sdl-refresh-sync");
        thread.setDaemon(true);
        thread.start();
    }

    private void changeVncPass(final Context context, final long delay) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                try {
                    vncchangepassword(LimboSettingsManager.getVNCPass(context));
                } catch (Exception e) {
                    ToastUtils.toastLong(LimboApplication.getInstance(),
                            context.getString(R.string.CouldNotSetVNCPass) + ": " + e.getMessage());
                    e.printStackTrace();
                }
            }
        }).start();
    }

    private void continueVM(final int delay) {
        // TODO: We shouldn't have to go through the view dispatcher
        LimboApplication.getViewListener().onAction(MachineAction.CONTINUE_VM, delay);
    }

    public void stopvm(final int restart) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                if (restart != 0) {
                    // Use the native reset entry: stop(1) calls qemu_system_reset_request()
                    // inside the running QEMU image, which performs a real machine reset.
                    // Pause/resume still go through the in-house QMP client.
                    String res = stop(1);
                    Log.d(TAG, "native restart requested: " + res);
                } else {
                    //XXX: Qmp command only halts the VM but doesn't exit so we use force close
//            QmpClient.sendCommand(QmpClient.powerDown());
                    stop(restart);
                }
            }
        }).start();
    }

    @Override
    public int getSdlRefreshRate(boolean idle) {
        // SharedPreferences is the source of truth: the value the user picked is
        // persisted here and pushed into QEMU's gui_refresh_interval_* globals
        // when the VM starts (see syncSdlRefreshRatesWithQemu) and whenever the
        // display dialog changes it. Never trust a negative native value: it used
        // to surface as "-1000 Hz" and blew up on 1000 / x.
        int savedMs = LimboSettingsManager.getSdlRefreshMs(LimboApplication.getInstance(), idle);
        int nativeMs = idle ? getSDLRefreshRateIdle() : getSDLRefreshRateDefault();
        if (nativeMs > 0 && nativeMs != savedMs) {
            // QEMU was started with different values (e.g. before prefs existed);
            // re-apply the persisted setting so the running VM matches the UI.
            if (idle)
                setSDLRefreshRateIdle(savedMs);
            else
                setSDLRefreshRateDefault(savedMs);
        }
        return savedMs;
    }

    @Override
    public void setSdlRefreshRate(int value, boolean idle) {
        int ms = LimboSettingsManager.clampSdlRefreshMs(value);
        LimboSettingsManager.setSdlRefreshMs(LimboApplication.getInstance(), idle, ms);
        if (idle)
            setSDLRefreshRateIdle(ms);
        else
            setSDLRefreshRateDefault(ms);
    }

    @Override
    public String getDeviceName(MachineProperty driveProperty) {
        switch (driveProperty) {
            case CDROM:
                return cdDeviceName;
            case FDA:
                return fdaDeviceName;
            case FDB:
                return fdbDeviceName;
            case SD:
                return sdDeviceName;
        }
        return null;
    }

    @Override
    public void setDisplaySource(int source) {
        try {
            nativeSetDisplaySource(source);
        } catch (Throwable t) {
            Log.w(TAG, "Could not switch display source", t);
        }
    }

    public synchronized void updateDisplay(int width, int height, int orientation) {
        if (!LimboSettingsManager.getPreventMouseOutOfBounds(LimboApplication.getInstance())) {
            return;
        }
        String mouse = getMachine().getMouse();
        // If we use absolute pointer devices in the guest os (usb-tablet) we need to prevent
        // the mouse from going out of bounds. This case happens when we use trackpad and when the
        // guest display doesn't fit inside the Android Surface which is pretty much all the time.
        // we could use SurfaceHolder.setFixedSize() to bound the surfaceview but it creates
        // problems with refreshing the surfaceview plus we would still need this fix for trackpad
        if (mouse != null && mouse.equals("usb-tablet")) {
            int xmin = 0;
            int xmax = width;
            int ymin = 0;
            int ymax = height;
            if (orientation == Configuration.ORIENTATION_PORTRAIT) {
                ymin = (int) (height - width * vm_height / (float) vm_width) / 2;
                ymax = (int) (height + width * vm_height / (float) vm_width) / 2;
            } else {
                xmin = (int) (width - height * vm_width / (float) vm_height) / 2;
                xmax = (int) (width + height * vm_width / (float) vm_height) / 2;
            }
            nativeMouseBounds(xmin, xmax, ymin, ymax);
        }
    }

    @Override
    public void setFullscreen() {
        nativeFullscreen();
        //TODO: sparc doesn't not have vga so we need to
        // see if we can apply similar call to the cg3
        if(LimboApplication.arch == Config.Arch.x86
                || LimboApplication.arch == Config.Arch.x86_64
                || LimboApplication.arch == Config.Arch.arm
                || LimboApplication.arch == Config.Arch.arm64
                || LimboApplication.arch == Config.Arch.ppc
                || LimboApplication.arch == Config.Arch.ppc64
        ) {
            nativeRefreshScreen(1);
        }
    }

    @Override
    public void enableAaudio(int value) {
        nativeEnableAaudio(value, Config.aaudioLibName,
                FileUtils.getNativeLibDir(LimboApplication.getInstance())
                        + "/" + Config.aaudioLibName);
    }

    @Override
    public void ignoreBreakpointInvalidation(int value){
        ignoreBreakpointInvalidation(value, 0);
    }

    private void ignoreBreakpointInvalidation(final int value, final long delay) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(delay);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                nativeIgnoreBreakpointInvalidate(value);
            }
        }).start();
    }

    //TODO: re-enable getting status from the vm
    public String getVmState() {
        String res = QmpClient.sendCommand(QmpClient.getStateCommand());
        String state = "";
        if (res != null && !res.equals("")) {
            try {
                JSONObject resObj = new JSONObject(res);
                String resInfo = resObj.getString("return");
                JSONObject resInfoObj = new JSONObject(resInfo);
                state = resInfoObj.getString("status");
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }
        return state;
    }

    /**
     * Function sends a command via qmp to change or eject the removable device
     *
     * @param drive     The device to be changed
     * @param imagePath If its null it ejects the drive otherwise it uses the disk file at that path
     */
    public boolean changeRemovableDevice(final MachineProperty drive, final String imagePath) {
        if (!LimboSettingsManager.getEnableQmp(LimboApplication.getInstance())) {
            ToastUtils.toastShort(LimboApplication.getInstance(), LimboApplication.getInstance().getString(R.string.EnableQMPForChangingDrives));
            return false;
        }
        String dev = getDeviceName(drive);

        //XXX: first we eject any previous media
        String response = VMExecutor.this.ejectdev(dev);

        // if there is no media there is nothing else to do
        if (imagePath == null || imagePath.trim().equals("")) {
            return true;
        }

        //XXX: we encode some characters from the document file path so it's processed
        // correctly by qemu
        String imagePathConverted = FileUtils.encodeDocumentFilePath(imagePath);

        if (!FileUtils.fileValid(imagePathConverted)) {
            String msg = LimboApplication.getInstance().getString(R.string.CouldNotOpenDocFile) + " "
                    + FileUtils.getFullPathFromDocumentFilePath(imagePathConverted)
                    + "\n" + LimboApplication.getInstance().getString(R.string.PleaseReassingYourDiskFiles);
            ToastUtils.toastLong(LimboApplication.getInstance(), msg);
            return false;
        }
        response = VMExecutor.this.changedev(dev, imagePathConverted);
        if (response == null)
            return false;

        return true;
    }

    /**
     * Fuction is a pass thru from the c get_fd() function called from native code
     * This is bridged to the java code because it's the only way to open a file descriptor
     * from the native code
     *
     * @param path File path
     * @return Return value of FileUtils.get_fd()
     */
    public int get_fd(String path) {
        return FileUtils.get_fd(path);
    }

    /**
     * Fuction is a pass thru from the c close_fd() function called from native code
     * This is similar to the above get_fd but perhaps not needed.
     *
     * @param fd File Descriptor to be closed
     * @return Return value of FileUtils.close_fd()
     */
    public int close_fd(int fd) {
        return FileUtils.close_fd(fd);
    }

    @Override
    public String saveVM() {

        // Delete any previous state file
        File file = new File(getSaveStateName());
        if (file.exists()) {
            if (!file.delete()) {
                return LimboApplication.getInstance().getString(R.string.CannotDeletePreviousStateFile);
            }
        }

        if (Config.showToast)
            ToastUtils.toastShort(LimboApplication.getInstance(), LimboApplication.getInstance().getString(R.string.PleaseWaitSavingVMState));

        try {
            QmpClient.execute("stop", null, 5000);

            // QEMU 9.2 supports the file: migration protocol, so the RAM + CPU state
            // goes straight into a file in the private directory (never into qcow2).
            JSONObject arguments = new JSONObject();
            arguments.put("uri", "file:" + file.getAbsolutePath());
            QmpClient.execute("migrate", arguments, 10000);

            long deadline = System.currentTimeMillis() + 180000;
            while (System.currentTimeMillis() < deadline) {
                JSONObject reply = QmpClient.execute("query-migrate", null, 5000);
                JSONObject info = reply.optJSONObject("return");
                String status = info == null ? "" : info.optString("status", "");
                if (status.equals("completed")) {
                    MachineController.getInstance().markVmPaused();
                    Log.d(TAG, "VM state saved, quitting qemu");
                    // the state is on disk now: tear the whole qemu process down
                    QmpClient.sendCommand("{\"execute\":\"quit\"}");
                    return null;
                }
                if (status.equals("failed") || status.equals("cancelled")) {
                    String desc = info == null ? status : info.optString("error-desc", status);
                    return desc;
                }
                Thread.sleep(500);
            }
            return "timed out while saving the VM state";
        } catch (Exception e) {
            Log.e(TAG, "saveVM failed: " + e);
            return e.getMessage();
        }
    }

    /**
     * Feeds the hibernated state into a QEMU that was started with "-incoming defer".
     * QEMU only creates its QMP socket a moment after start, so retry until it answers.
     */
    private void resumeFromHibernate() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException ignored) {
                }
                for (int attempt = 0; attempt < 20; attempt++) {
                    try {
                        JSONObject arguments = new JSONObject();
                        arguments.put("uri", "file:" + getSaveStateName());
                        QmpClient.execute("migrate-incoming", arguments, 5000);
                        Log.d(TAG, "migrate-incoming accepted");
                        waitForResumeAndDropStateFile();
                        return;
                    } catch (Exception e) {
                        Log.w(TAG, "migrate-incoming retry " + attempt + ": " + e.getMessage());
                    }
                    try {
                        Thread.sleep(700);
                    } catch (InterruptedException ignored) {
                        return;
                    }
                }
                Log.e(TAG, "Could not resume the hibernated state");
            }
        }, "ResumeFromHibernate").start();
    }

    /** Drops the hibernation file as soon as QEMU has consumed it, then clears the flag. */
    private void waitForResumeAndDropStateFile() {
        long deadline = System.currentTimeMillis() + 180000;
        while (System.currentTimeMillis() < deadline) {
            try {
                JSONObject reply = QmpClient.execute("query-migrate", null, 5000);
                JSONObject info = reply == null ? null : reply.optJSONObject("return");
                String status = info == null ? "" : info.optString("status", "");
                if ("completed".equals(status)) {
                    deleteStateFile();
                    MachineController.getInstance().markVmResumed();
                    Log.d(TAG, "Hibernated state restored, state file removed");
                    return;
                }
                if ("failed".equals(status) || "cancelled".equals(status)) {
                    Log.e(TAG, "Could not restore the hibernated state: " + status);
                    return;
                }
                Thread.sleep(500);
            } catch (Exception e) {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ignored) {
                    return;
                }
            }
        }
        Log.e(TAG, "Timed out waiting for the hibernated state to be restored");
    }

    private void deleteStateFile() {
        File file = new File(getSaveStateName());
        if (file.exists() && !file.delete())
            Log.w(TAG, "Could not delete state file " + file.getAbsolutePath());
    }

    @Override
    public void continueVM() {
        String command = QmpClient.getContinueVMCommand();
        QmpClient.sendCommand(command);
    }

    @Override
    public MachineController.MachineStatus getSaveVMStatus() {
        String pauseState = "";
        String command = QmpClient.getQueryMigrationCommand();
        String res = QmpClient.sendCommand(command);

        if (res != null && !res.equals("")) {
            try {
                JSONObject resObj = new JSONObject(res);
                String resInfo = resObj.getString("return");
                JSONObject resInfoObj = new JSONObject(resInfo);
                pauseState = resInfoObj.getString("status");
            } catch (JSONException e) {
                if (Config.debug)
                    Log.e(TAG, "Error while checking saving vm: " + e.getMessage());
            }
            if (pauseState.toUpperCase().equals("FAILED")) {
                Log.e(TAG, "Error: " + res);
            }
        }
        if (pauseState.toUpperCase().equals("ACTIVE")) {
            return MachineController.MachineStatus.Saving;
        } else if (pauseState.toUpperCase().equals("COMPLETED")) {
            return MachineController.MachineStatus.SaveCompleted;
        } else if (pauseState.toUpperCase().equals("FAILED")) {
            return MachineController.MachineStatus.SaveFailed;
        }
        //TODO: proper error handling with user messages
        return MachineController.MachineStatus.Unknown;
    }

    private String processMigrationResponse(String response) {
        String errorStr = null;
        try {
            JSONObject object = new JSONObject(response);
            errorStr = object.getString("error");
        } catch (Exception ex) {
            if (Config.debug)
                ex.printStackTrace();
        }
        if (errorStr != null) {
            String descStr = null;

            try {
                JSONObject descObj = new JSONObject(errorStr);
                descStr = descObj.getString("desc");
            } catch (Exception ex) {
                if (Config.debug)
                    ex.printStackTrace();
            }
            return descStr;
        }
        return null;
    }

    public void sendMouseEvent(int button, int action, int relative, float x, float y) {
        //XXX: Make sure that mouse motion is not triggering crashes in SDL while resizing
        if (LimboSDLActivity.isResizing) {
            return;
        }

        nativeMouseEvent(button, action, relative, (int) x, (int) y);
    }

    public boolean getQMPAllowExternal() {
        return LimboSettingsManager.getEnableExternalQMP(LimboApplication.getInstance());
    }
}

