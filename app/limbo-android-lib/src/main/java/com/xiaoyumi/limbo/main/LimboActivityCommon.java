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

import android.app.Activity;
import androidx.appcompat.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.ScrollView;
import android.widget.TextView;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.dialog.DialogUtils;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.help.Help;
import com.xiaoyumi.limbo.install.Installer;
import com.xiaoyumi.limbo.machine.Machine;
import com.xiaoyumi.limbo.machine.MachineAction;
import com.xiaoyumi.limbo.network.NetworkUtils;
import com.xiaoyumi.limbo.toast.ToastUtils;

import java.io.IOException;
import java.util.ArrayList;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class LimboActivityCommon {
    private static final String TAG = "LimboActivityCommon";

    public static void promptStopVM(final Activity activity, final ViewListener viewListener) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showConfirm(
                    (androidx.appcompat.app.AppCompatActivity) activity,
                    activity.getString(R.string.ShutdownVM),
                    activity.getString(R.string.ShutdownVMWarning),
                    activity.getString(android.R.string.ok),
                    activity.getString(android.R.string.cancel),
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showBusy(
                                    (androidx.appcompat.app.AppCompatActivity) activity,
                                    activity.getString(R.string.loadingShuttingDown), 12000L);
                            viewListener.onAction(MachineAction.STOP_VM, null);
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() { return kotlin.Unit.INSTANCE; }
                    });
            }
        });
    }


    public static void promptPausedErrorVM(final Activity activity, final String msg, final ViewListener viewListener) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (activity instanceof androidx.appcompat.app.AppCompatActivity)
                    com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(
                            (androidx.appcompat.app.AppCompatActivity) activity);

                String message = msg != null ? msg : activity.getString(R.string.CouldNotPauseVMViewLogFileDetails);
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(activity).setTitle(R.string.Error).setMessage(message)
                        .setPositiveButton(activity.getString(android.R.string.ok), new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dialog, int which) {
                                Thread t = new Thread(new Runnable() {
                                    public void run() {
                                        viewListener.onAction(MachineAction.CONTINUE_VM, 0);
                                    }
                                });
                                t.start();
                            }
                        }).show();

            }
        });
    }

    public static void promptPause(final Activity activity, final ViewListener viewListener) {
        if (!LimboSettingsManager.getEnableQmp(activity)) {
            ToastUtils.toastShort(activity, activity.getString(R.string.EnableQMPForSavingVMState));
            return;
        }
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showConfirm(
                    (androidx.appcompat.app.AppCompatActivity) activity,
                    activity.getString(R.string.PauseVM),
                    activity.getString(R.string.pauseVMWarning),
                    activity.getString(R.string.Pause),
                    activity.getString(android.R.string.cancel),
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            // Saving a modern OS guest state takes minutes: block the
                            // screen so the user cannot hammer the pause item again.
                            com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showBusy(
                                    (androidx.appcompat.app.AppCompatActivity) activity,
                                    activity.getString(R.string.PleaseWaitSavingVM));
                            viewListener.onAction(MachineAction.PAUSE_VM, null);
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() { return kotlin.Unit.INSTANCE; }
                    });
            }
        });
    }


    /**
     * A reset finishes in well under a second and the app cannot observe its progress,
     * so it is applied directly: no confirmation dialog, no spinner.
     */
    public static void resetVM(final Activity activity, final ViewListener viewListener) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                viewListener.onAction(MachineAction.RESET_VM, null);
            }
        });
    }

    public static void promptPausedVM(final Activity activity, final ViewListener viewListener) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (activity instanceof androidx.appcompat.app.AppCompatActivity)
                    com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(
                            (androidx.appcompat.app.AppCompatActivity) activity);
                com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showConfirm(
                    (androidx.appcompat.app.AppCompatActivity) activity,
                    activity.getString(R.string.Paused),
                    activity.getString(R.string.VMPausedPressOkToExit),
                    activity.getString(R.string.Ok),
                    "",
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            viewListener.onAction(MachineAction.STOP_VM, null);
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() { return kotlin.Unit.INSTANCE; }
                    });
            }
        });
    }


    public static void promptVNCServer(final Context context, final String msg, final ViewListener viewListener) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                if (!(context instanceof androidx.appcompat.app.AppCompatActivity))
                    return;
                String message = context.getString(R.string.vncServer) + ": "
                        + NetworkUtils.getVNCAddress(context)
                        + ":" + Config.defaultVNCPort + "\n" + "\n" + msg;
                com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showConfirm(
                        (androidx.appcompat.app.AppCompatActivity) context,
                        context.getString(R.string.vncServer),
                        message,
                        context.getString(android.R.string.ok),
                        context.getString(R.string.Cancel),
                        new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                            @Override public kotlin.Unit invoke() {
                                viewListener.onAction(MachineAction.START_VM, null);
                                return kotlin.Unit.INSTANCE;
                            }
                        },
                        new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                            @Override public kotlin.Unit invoke() {
                                return kotlin.Unit.INSTANCE;
                            }
                        });
            }
        });
    }

    public static void promptMachinesImported(final Activity activity, final ArrayList<Machine> machines) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                DialogUtils.UIAlert(activity, activity.getString(R.string.importMachines),
                        activity.getString(R.string.machinesImported)
                                + ": " + machines.size() + "\n" + activity.getString(R.string.reassignDiskFilesInstructions),
                        16, false,
                        activity.getString(android.R.string.ok), new DialogInterface.OnClickListener() {

                            @Override
                            public void onClick(DialogInterface dialogInterface, int i) {
                            }
                        }, null, null, null, null);

            }
        });
    }

    public static void promptLicense(final Activity activity, final String title, final String body) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showTextDialog(
                        (androidx.appcompat.app.AppCompatActivity) activity,
                        title, body,
                        activity.getString(R.string.IAcknowledge),
                        new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                            @Override public kotlin.Unit invoke() {
                                if (LimboSettingsManager.isFirstLaunch(activity)) {
                                    Installer.installFiles(activity, true);
                                    showChangelog(activity);
                                }
                                LimboSettingsManager.setFirstLaunch(activity);
                                return kotlin.Unit.INSTANCE;
                            }
                        },
                        new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                            @Override public kotlin.Unit invoke() {
                                if (LimboSettingsManager.isFirstLaunch(activity)) {
                                    if (activity.getParent() != null)
                                        activity.getParent().finish();
                                    else
                                        activity.finish();
                                }
                                return kotlin.Unit.INSTANCE;
                            }
                        });
            }
        });
    }

    public static void tapNotSupported(final Activity activity, final String userid) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                DialogUtils.UIAlert(activity, activity.getString(R.string.tapUserId) + ": " + userid,
                        activity.getString(R.string.tapNotSupportInstructions));

            }
        });
    }

    public static void promptTap(final Activity activity, final String userid) {

        final DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {

            }
        };

        final DialogInterface.OnClickListener helpListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        goToURL(activity, Config.faqLink);
                    }
                };

        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                DialogUtils.UIAlert(activity,
                        activity.getString(R.string.TapDeviceFound),
                        activity.getString(R.string.tunDeviceWarning) + ": " + userid + "\n",
                        16, false, activity.getString(android.R.string.ok), okListener,
                        null, null, activity.getString(R.string.TAPHelp), helpListener);
            }
        });
    }

    public static void goToURL(Context context, String url) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setData(Uri.parse(url));
        context.startActivity(i);
    }

    public static void onNetworkUser(final Activity activity) {
        final DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {

            }
        };

        final DialogInterface.OnClickListener helpListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        LimboActivityCommon.goToURL(activity, Config.faqLink);
                    }
                };

        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                DialogUtils.UIAlert(activity,
                        activity.getString(R.string.network),
                        activity.getString(R.string.externalNetworkWarning),
                        16, false, activity.getString(android.R.string.ok), okListener,
                        null, null, activity.getString(R.string.faq), helpListener);
            }
        });
    }


    public static void showChangelog(Activity activity) {
        final String body;
        try {
            body = FileUtils.LoadFile(activity, "CHANGELOG", false);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showTextDialog(
                        (androidx.appcompat.app.AppCompatActivity) activity,
                        activity.getString(R.string.CHANGELOG),
                        body == null ? "" : body,
                        activity.getString(android.R.string.ok),
                        new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                            @Override public kotlin.Unit invoke() { return kotlin.Unit.INSTANCE; }
                        },
                        new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                            @Override public kotlin.Unit invoke() { return kotlin.Unit.INSTANCE; }
                        });
            }
        });
    }
}
