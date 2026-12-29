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
package com.xiaoyumi.limbo.dialog;

import android.app.Activity;
import android.content.DialogInterface;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Generic one button alert. The dialog is Compose now; a non AppCompat host
 * (none left in practice) would have no window to host it, so nothing is shown.
 */
public class DialogUtils {

    public static void UIAlert(Activity activity, String title, String body) {
        if (!(activity instanceof AppCompatActivity))
            return;
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showMessage(
                (AppCompatActivity) activity, title, body,
                activity.getResources().getString(android.R.string.ok),
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        return kotlin.Unit.INSTANCE;
                    }
                });
    }

    @Deprecated
    public static void UIAlert(Activity activity, String title, String body,
                               int iconRes, boolean cancelable,
                               String positiveText, final DialogInterface.OnClickListener positiveListener,
                               String negativeText, final DialogInterface.OnClickListener negativeListener,
                               String neutralText, final DialogInterface.OnClickListener neutralListener) {
        UIAlert(activity, title, body, positiveText, positiveListener,
                negativeText, negativeListener, neutralText, neutralListener);
    }

    public static void UIAlert(Activity activity, String title, String body,
                               String positiveText, final DialogInterface.OnClickListener positiveListener,
                               String negativeText, final DialogInterface.OnClickListener negativeListener,
                               String neutralText, final DialogInterface.OnClickListener neutralListener) {
        if (!(activity instanceof AppCompatActivity))
            return;
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showMultiAction(
                (AppCompatActivity) activity, title, body,
                positiveText,
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        if (positiveListener != null) positiveListener.onClick(null, 0);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                negativeText != null ? negativeText : "",
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        if (negativeListener != null) negativeListener.onClick(null, 0);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                neutralText != null ? neutralText : "",
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        if (neutralListener != null) neutralListener.onClick(null, 0);
                        return kotlin.Unit.INSTANCE;
                    }
                });
    }
}
