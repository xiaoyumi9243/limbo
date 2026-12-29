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
package com.xiaoyumi.limbo.help;

import android.app.Activity;

import androidx.appcompat.app.AppCompatActivity;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.main.LimboApplication;
import com.xiaoyumi.limbo.network.NetworkUtils;

/**
 * Help / about dialog. Kept as a thin entry point for the menu code; the dialog
 * itself is Compose now (scrollable body, "go to wiki" action plus close).
 */
public class Help {

    public static void showHelp(final Activity activity) {
        if (!(activity instanceof AppCompatActivity))
            return;
        final String title = Config.APP_NAME + " " + LimboApplication.getLimboVersionString()
                + " " + "QEMU" + " " + LimboApplication.getQemuVersionString();
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showInfoAction(
                (AppCompatActivity) activity,
                title,
                activity.getResources().getString(R.string.welcomeText),
                activity.getString(R.string.GoToWiki),
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        NetworkUtils.openURL(activity, Config.guidesLink);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                activity.getString(android.R.string.ok));
    }
}
