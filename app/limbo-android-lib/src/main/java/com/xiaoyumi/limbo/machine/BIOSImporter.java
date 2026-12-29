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
import android.util.Log;

import androidx.documentfile.provider.DocumentFile;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.install.Installer;
import com.xiaoyumi.limbo.machine.Machine.FileType;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.main.LimboActivity;
import com.xiaoyumi.limbo.main.LimboApplication;
import com.xiaoyumi.limbo.main.LimboFileManager;
import com.xiaoyumi.limbo.toast.ToastUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Hashtable;

public class BIOSImporter {
    private static final String TAG = "BIOSImporter";

    public static void promptImportBIOSFile(final Activity activity) {
        if (!(activity instanceof androidx.appcompat.app.AppCompatActivity))
            return;
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showConfirm(
                (androidx.appcompat.app.AppCompatActivity) activity,
                activity.getString(R.string.ImportBIOSFile),
                activity.getString(R.string.importBIOSInstructions),
                activity.getString(R.string.Ok),
                activity.getString(R.string.Cancel),
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        promptForImportBIOSFile(activity);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        return kotlin.Unit.INSTANCE;
                    }
                });
    }

    private static void promptForImportBIOSFile(final Activity activity) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                LimboFileManager.browse(activity, FileType.IMPORT_BIOS_FILE, Config.OPEN_IMPORT_BIOS_FILE_REQUEST_CODE);
            }
        }).start();

    }

    public static void importBIOSFile(Activity activity, String importFilePath) {
        InputStream stream = null;
        FileOutputStream targetStream = null;
        try {
            stream = FileUtils.getStreamFromFilePath(importFilePath);
            File target = new File(LimboApplication.getBasefileDir(), FileUtils.getFilenameFromPath(importFilePath));
            targetStream = new FileOutputStream(target);
            byte[] buffer = new byte[32768];
            int bytesRead = 0;
            int totalBytes = 0;
            while ((bytesRead = stream.read(buffer, 0, buffer.length)) > 0) {
                targetStream.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;
                if(totalBytes > 100 * 1024 * 1024){
                    throw new Exception("File too large");
                }
            }
            targetStream.flush();
        } catch (Exception ex) {
            ToastUtils.toastShort(activity, ex.getMessage());
            ex.printStackTrace();
        } finally {
            if(stream!=null) {
                try {
                    stream.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            if(targetStream!=null) {
                try {
                    targetStream.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }

    }

}
