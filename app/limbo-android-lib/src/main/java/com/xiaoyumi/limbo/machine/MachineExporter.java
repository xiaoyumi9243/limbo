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
import android.net.Uri;
import android.os.AsyncTask;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.machine.Machine.FileType;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.main.LimboFileManager;
import com.xiaoyumi.limbo.main.LimboSettingsManager;
import com.xiaoyumi.limbo.toast.ToastUtils;

import java.io.File;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class MachineExporter extends AsyncTask<Void, Void, Void> {
    private static final String TAG = "MachineExporter";
    public String exportFilePath;
    private Activity activity;
    private String displayName;
    /** Only these machines are written out; empty/null means every machine. */
    private java.util.List<String> machineNames;

    public MachineExporter(Activity activity, String filePath) {
        this(activity, filePath, null);
    }

    public MachineExporter(Activity activity, String filePath, java.util.List<String> machineNames) {
        this.activity = activity;
        this.exportFilePath = filePath;
        this.machineNames = machineNames;
    }

    public static void promptExport(final Activity activity) {
        java.util.ArrayList<String> machines =
                MachineController.getInstance().getAllStoredMachines();
        if (machines == null || machines.isEmpty()) {
            ToastUtils.toastLong(activity, activity.getString(R.string.export_no_machines));
            return;
        }
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showExportSelect(
                (androidx.appcompat.app.AppCompatActivity) activity,
                activity.getString(R.string.ExportMachines),
                activity.getString(R.string.export_select_hint),
                activity.getString(R.string.export_select_count),
                activity.getString(R.string.export_next),
                activity.getString(R.string.Cancel),
                machines,
                new kotlin.jvm.functions.Function1<java.util.List<String>, kotlin.Unit>() {
                    @Override public kotlin.Unit invoke(java.util.List<String> selection) {
                        promptExportFilename(activity, selection);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() { return kotlin.Unit.INSTANCE; }
                });
    }

    /** Step two: filename (and directory) for the machines picked in step one. */
    private static void promptExportFilename(final Activity activity,
                                             final java.util.List<String> machineNames) {
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showExportDialog(
                (androidx.appcompat.app.AppCompatActivity) activity,
                activity.getString(R.string.ExportFilename),
                "",
                activity.getString(R.string.Export),
                activity.getString(R.string.ChangeDirectory),
                new kotlin.jvm.functions.Function1<String, kotlin.Unit>() {
                    @Override public kotlin.Unit invoke(String exportFilename) {
                        if (LimboSettingsManager.getExportDir(activity) == null) {
                            changeExportDir(activity);
                            return kotlin.Unit.INSTANCE;
                        }
                        if (exportFilename.trim().equals("")) {
                            ToastUtils.toastShort(activity,
                                    activity.getString(R.string.ExportFilenameCannotBeEmpty));
                            return kotlin.Unit.INSTANCE;
                        }
                        String name = exportFilename;
                        if (!name.endsWith(".csv"))
                            name += ".csv";
                        exportMachines(activity, name, machineNames);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        changeExportDir(activity);
                        return kotlin.Unit.INSTANCE;
                    }
                });
    }

    public static void exportMachines(Activity activity, String filePath) {
        exportMachines(activity, filePath, null);
    }

    public static void exportMachines(Activity activity, String filePath,
                                      java.util.List<String> machineNames) {
        MachineExporter exporter = new MachineExporter(activity, filePath, machineNames);
        exporter.execute();
    }

    public static void changeExportDir(Activity activity) {
        ToastUtils.toastLong(activity, activity.getString(R.string.ChooseDirForVMExport));
        LimboFileManager.browse(activity, FileType.EXPORT_DIR, Config.OPEN_EXPORT_DIR_REQUEST_CODE);
    }

    public static String exportMachinesFile(Activity activity, String destDir, String destFile) {
        return exportMachinesFile(activity, destDir, destFile, null);
    }

    public static String exportMachinesFile(Activity activity, String destDir, String destFile,
                                            java.util.List<String> machineNames) {
        String filePath = null;
        File destFileF = new File(destDir, destFile);

        try {
            String machinesToExport = MachineOpenHelper.getInstance().exportMachines(machineNames);
            FileUtils.saveFileContents(destFileF.getAbsolutePath(), machinesToExport);
            filePath = destFileF.getAbsolutePath();
        } catch (Exception ex) {
            ToastUtils.toastShort(activity, activity.getString(R.string.FailedToExportFile)
                    + ": " + destFileF.getAbsolutePath() + ", " + activity.getString(R.string.Error) + ":" + ex.getMessage());
        }
        return filePath;
    }

    @Override
    protected Void doInBackground(Void... arg0) {
        displayName = exportMachinesToFile(exportFilePath);
        return null;
    }

    @Override
    protected void onPostExecute(Void test) {
        if (displayName != null)
            ToastUtils.toastLong(activity, activity.getString(R.string.MachinesExported) + ": " + displayName);
    }

    protected String exportMachinesToFile(String exportFileName) {

        String exportDir = LimboSettingsManager.getExportDir(activity);
        String displayName = null;
        if (exportDir.startsWith("content://")) {
            Uri exportDirUri = Uri.parse(exportDir);
            String machinesToExport = MachineOpenHelper.getInstance().exportMachines(machineNames);
            byte [] contents = machinesToExport.getBytes();
            Uri fileCreatedUri = FileUtils.exportFileContents(activity, exportDirUri, exportFileName, contents);
            displayName = FileUtils.getFullPathFromDocumentFilePath(fileCreatedUri.toString());
        } else {
            String filePath = exportMachinesFile(activity, exportDir, exportFileName, machineNames);
            displayName = filePath;
        }
        return displayName;
    }
}
