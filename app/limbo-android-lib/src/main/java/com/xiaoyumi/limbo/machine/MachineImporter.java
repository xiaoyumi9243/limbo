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

import android.app.Activity;
import androidx.appcompat.app.AlertDialog;
import android.content.DialogInterface;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.machine.Machine.FileType;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.main.LimboFileManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Hashtable;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class MachineImporter {
    private static final String TAG = "MachineImporter";

    private static ArrayList<Machine> getVMsFromFile(String importFilePath) {
        ArrayList<Machine> machines = new ArrayList<>();
        BufferedReader buffreader = null;
        InputStream instream = null;
        try {
            Log.d(TAG, "Import file: " + importFilePath);
            instream = FileUtils.getStreamFromFilePath(importFilePath);
            if (instream != null) {
                InputStreamReader inputreader = new InputStreamReader(instream);
                buffreader = new BufferedReader(inputreader);
                Hashtable<Integer, String> attrs = new Hashtable<>();

                String line = buffreader.readLine();
                String [] headers = line.split(",");
                for (int i = 0; i < headers.length; i++) {
                    attrs.put(i, headers[i].replace("\"", ""));
                }

                while (line != null) {
                    line = buffreader.readLine();
                    if (line == null)
                        break;
                    // Parse
                    String [] machineAttr = line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1);
                    Machine mach = new Machine(machineAttr[0], false);
                    for (int i = 0; i < machineAttr.length; i++) {
                        if (machineAttr[i].equals("\"null\"")) {
                            continue;
                        }
                        switch (attrs.get(i)) {
                            case "MACHINE_NAME":
                                mach.setName(machineAttr[i].replace("\"", ""));
                                break;
                            case "UI":
                                String ui = machineAttr[i].replace("\"", "");
                                if (ui.equals("VNC"))
                                    mach.setEnableVNC(1);
                                break;
                            case "PAUSED":
                                mach.setPaused(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;
                            // Arch
                            case "ARCH":
                                mach.setArch(machineAttr[i].replace("\"", ""));
                                break;
                            case "MACHINETYPE":
                                mach.setMachineType(machineAttr[i].replace("\"", ""));
                                break;
                            case "CPU":
                                mach.setCpu(machineAttr[i].replace("\"", ""));
                                break;
                            case "CPUNUM":
                                mach.setCpuNum(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;
                            case "CPU_THREADS":
                                mach.setCpuThreads(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;
                            case "MEMORY":
                                mach.setMemory(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;

                            // Storage
                            case "HDA":
                                mach.setHdaImagePath(machineAttr[i].replace("\"", ""));
                                break;
                            case "HDB":
                                mach.setHdbImagePath(machineAttr[i].replace("\"", ""));
                                break;
                            case "HDC":
                                mach.setHdcImagePath(machineAttr[i].replace("\"", ""));
                                break;
                            case "HDD":
                                mach.setHddImagePath(machineAttr[i].replace("\"", ""));
                                break;
                            case "SHARED_FOLDER":
                                mach.setSharedFolderPath(machineAttr[i].replace("\"", ""));
                                break;
                            case "SHARED_FOLDER_MODE":
                                mach.setShared_folder_mode(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;

                            // Removable Media
                            case "CDROM":
                                mach.setCdImagePath(machineAttr[i].replace("\"", ""));
                                break;
                            case "FDA":
                                mach.setFdaImagePath(machineAttr[i].replace("\"", ""));
                                break;
                            case "FDB":
                                mach.setFdbImagePath(machineAttr[i].replace("\"", ""));
                                break;
                            case "SD":
                                mach.setSdImagePath(machineAttr[i].replace("\"", ""));
                                break;

                            case "HDA_INTERFACE":
                                mach.setHdaInterface(machineAttr[i].replace("\"", ""));
                                break;
                            case "HDB_INTERFACE":
                                mach.setHdbInterface(machineAttr[i].replace("\"", ""));
                                break;
                            case "HDC_INTERFACE":
                                mach.setHdcInterface(machineAttr[i].replace("\"", ""));
                                break;
                            case "HDD_INTERFACE":
                                mach.setHddInterface(machineAttr[i].replace("\"", ""));
                                break;
                            case "CDROM_INTERFACE":
                                mach.setCdInterface(machineAttr[i].replace("\"", ""));
                                break;

                            // Misc
                            case "VGA":
                                mach.setVga(machineAttr[i].replace("\"", ""));
                                break;
                            case "SOUNDCARD":
                                mach.setSoundCard(machineAttr[i].replace("\"", ""));
                                break;
                            case "NETCONFIG":
                                mach.setNetwork(machineAttr[i].replace("\"", ""));
                                break;
                            case "NICCONFIG":
                                mach.setNetworkCard(machineAttr[i].replace("\"", ""));
                                break;
                            case "HOSTFWD":
                                mach.setHostFwd(machineAttr[i].replace("\"", ""));
                                break;
                            case "GUESTFWD":
                                mach.setGuestFwd(machineAttr[i].replace("\"", ""));
                                break;

                            // Other
                            case "DISABLE_ACPI":
                                mach.setDisableACPI(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;
                            case "DISABLE_HPET":
                                mach.setDisableHPET(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;
                            case "DISABLE_TSC":
                                mach.setDisableTSC(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;
                            case "DISABLE_FD_BOOT_CHK":
                                mach.setDisableFdBootChk(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;

                            // Boot Settings
                            case "BOOT_CONFIG":
                                mach.setBootDevice(machineAttr[i].replace("\"", ""));
                                break;
                            case "KERNEL":
                                mach.setKernel(machineAttr[i].replace("\"", ""));
                                break;
                            case "INITRD":
                                mach.setInitRd(machineAttr[i].replace("\"", ""));
                                break;
                            case "APPEND":
                                mach.setAppend(machineAttr[i].replace("\"", ""));
                                break;

                            // Extra Params
                            case "EXTRA_PARAMS":
                                mach.setExtraParams(machineAttr[i].replace("\"", ""));
                                break;
                            case "FIRMWARE":
                                mach.setFirmware(machineAttr[i].replace("\"", ""));
                                break;

                            // Peripherals
                            case "MOUSE":
                                mach.setMouse(machineAttr[i].replace("\"", ""));
                                break;
                            case "KEYBOARD":
                                mach.setKeyboard(machineAttr[i].replace("\"", ""));
                                break;
                            case "ENABLE_MTTCG":
                                mach.setEnableMTTCG(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;
                            case "ENABLE_KVM":
                                mach.setEnableKVM(Integer.parseInt(machineAttr[i].replace("\"", "")));
                                break;
                        }

                    }
                    Log.d(TAG, "Adding Machine: " + mach.getName());
                    machines.add(mach);
                }

            }
        } catch (Exception ex) {
            ex.printStackTrace();
        } finally {
            try {
                if (buffreader != null)
                    buffreader.close();

            } catch (IOException e) {

                e.printStackTrace();
            }
            try {
                if (instream != null)
                    instream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
            try {
                FileUtils.closeFileDescriptor(importFilePath);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        return machines;
    }

    public static void promptImportMachines(final Activity activity) {
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showTextDialog(
                (androidx.appcompat.app.AppCompatActivity) activity,
                activity.getString(R.string.ImportMachines),
                activity.getString(R.string.importInstructions),
                activity.getString(R.string.Ok),
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        promptForImportDir(activity);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() { return kotlin.Unit.INSTANCE; }
                });
    }

    private static void promptForImportDir(final Activity activity) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                LimboFileManager.browse(activity, FileType.IMPORT_FILE, Config.OPEN_IMPORT_FILE_REQUEST_CODE);
            }
        }).start();

    }

    /** Names from the file that already exist here, so the caller can warn first. */
    public static ArrayList<String> findExistingNames(String importFilePath) {
        ArrayList<String> existing = new ArrayList<>();
        ArrayList<Machine> machines = getVMsFromFile(importFilePath);
        for (Machine machine : machines) {
            if (machine == null || machine.getName() == null)
                continue;
            if (MachineOpenHelper.getInstance().getMachine(machine.getName()) != null
                    && !existing.contains(machine.getName()))
                existing.add(machine.getName());
        }
        return existing;
    }

    public static ArrayList<Machine> importMachines(String importFilePath) {
        return importMachines(importFilePath, true);
    }

    /**
     * @param overwrite true replaces machines with a name that is already taken,
     *                  false keeps the local ones and imports the rest only.
     */
    public static ArrayList<Machine> importMachines(String importFilePath, boolean overwrite) {
        ArrayList<Machine> machines = MachineImporter.getVMsFromFile(importFilePath);
        for (Machine machine : machines) {
            boolean exists = MachineOpenHelper.getInstance().getMachine(machine.getName()) != null;
            if (exists) {
                if (!overwrite)
                    continue;
                MachineOpenHelper.getInstance().deleteMachine(machine);
            }
            MachineOpenHelper.getInstance().insertMachine(machine);
        }
        return machines;
    }

}
