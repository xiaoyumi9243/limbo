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
package com.xiaoyumi.limbo.log;

import android.app.Activity;
import android.content.Intent;
import android.util.Log;
import android.widget.LinearLayout;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.dialog.DialogUtils;
import com.xiaoyumi.limbo.main.LimboApplication;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.machine.Machine.FileType;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.toast.ToastUtils;

import java.io.File;
import java.io.IOException;
import java.util.Scanner;

/** Custom logger for android so users can view the log if something went wrong
 *
 */
public class Logger {
    public static final String TAG = "Logger";

    /** Opens the Compose log viewer; the old in-dialog black text view is gone. */
    public static void viewLimboLog(final Activity activity) {
        try {
            Intent intent = new Intent(activity, com.xiaoyumi.limbo.compose.LogViewerActivity.class);
            activity.startActivity(intent);
        } catch (Exception ex) {
            ToastUtils.toastShort(activity, ex.getMessage());
        }
    }

    public static void setupLogFile(String filePath) {
        Config.logFilePath = LimboApplication.getInstance().getCacheDir() + filePath;
    }
}
