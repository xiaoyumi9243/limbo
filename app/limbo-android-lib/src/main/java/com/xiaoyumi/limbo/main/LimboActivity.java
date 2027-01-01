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
import android.app.ActivityManager;
import androidx.appcompat.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Point;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.StrictMode;
import android.util.Log;
import android.view.Display;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemSelectedListener;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.CompoundButton.OnCheckedChangeListener;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.compose.ui.platform.ComposeView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.widget.NestedScrollView;
import android.view.ViewGroup;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.dialog.DialogUtils;
import com.xiaoyumi.limbo.files.FileInstaller;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.help.Help;
import com.xiaoyumi.limbo.install.Installer;
import com.xiaoyumi.limbo.keyboard.KeyboardUtils;
import com.xiaoyumi.limbo.log.Logger;
import com.xiaoyumi.limbo.machine.ArchDefinitions;
import com.xiaoyumi.limbo.machine.BIOSImporter;
import com.xiaoyumi.limbo.machine.Machine;
import com.xiaoyumi.limbo.machine.Machine.FileType;
import com.xiaoyumi.limbo.machine.MachineAction;
import com.xiaoyumi.limbo.machine.MachineController;
import com.xiaoyumi.limbo.qemuimg.QemuImg;
import com.xiaoyumi.limbo.qmp.QmpClient;
import com.xiaoyumi.limbo.machine.MachineController.MachineStatus;
import com.xiaoyumi.limbo.machine.MachineExporter;
import com.xiaoyumi.limbo.machine.MachineFilePaths;
import com.xiaoyumi.limbo.machine.MachineImporter;
import com.xiaoyumi.limbo.machine.MachineProperty;
import com.xiaoyumi.limbo.machine.MachineProperty;
import com.xiaoyumi.limbo.network.NetworkUtils;
import com.xiaoyumi.limbo.toast.ToastUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Observable;
import java.util.Observer;
import android.content.ContentValues;
import android.database.Cursor;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Single-window host for the Compose UI. All launcher, editor, settings and
 * monitor screens are Compose destinations; this activity only owns Android
 * lifecycle, file pickers, dialogs, and the machine/emulator plumbing.
 */
public class LimboActivity extends AppCompatActivity
        implements MachineController.OnMachineStatusChangeListener,
        MachineController.OnEventListener {

    private static final String TAG = "LimboActivity";

    private static boolean libLoaded;
    private boolean editMode = false;
    private String pendingStartMachine = null;
    private boolean creatingMachine = false;
    private boolean machineNameSubmitted = false;
    private String pendingNewArch = "x86_64";
    protected String savedRunningMachine = null;
    private static final int REQ_PICK_REMOVABLE = 9001;
    private String pendingRemovableDevice = null;
    private boolean pendingScreenshotAfterPermission = false;
    public static final String EXTRA_CREATE_MACHINE = "com.xiaoyumi.limbo.extra.CREATE_MACHINE";
    private FileType browseFileType = null;

    private boolean composeVisible = false;
    private boolean composeEditorVisible = false;
    /** An editor window was requested and its machine is still loading. */
    private boolean editorOpening = false;
    private boolean composeSettingsVisible = false;
    /** Last destination the root NavHost reported, so a graph-driven pop can be told apart. */
    private String lastRootRoute = null;
    public static final String ROUTE_HOME = "home";
    public static final String ROUTE_SETTINGS = "settings";
    public static final String ROUTE_SETTINGS_APPEARANCE = "settings/appearance";
    public static final String ROUTE_SETTINGS_SCREEN = "settings/screen";
    public static final String ROUTE_SETTINGS_QEMU = "settings/qemu";
    public static final String ROUTE_SETTINGS_ABOUT = "settings/about";
    public static final String ROUTE_EDITOR = "editor";
    private androidx.navigation.NavController rootNavController;
    private boolean pendingComposeSettings = false;
    private boolean pendingComposeEditor = false;

    private static final String[] DISK_CONTROLLER_VALUES = {"ide", "scsi", "ahci", "virtio-blk", "virtio-scsi", "nvme"};
    private static final String[] DISK_CONTROLLER_LABELS = {"IDE", "SCSI", "AHCI", "virtio-blk", "virtio-scsi", "NVMe"};
    private static final String[] CD_CONTROLLER_VALUES = {"ide", "scsi", "virtio"};
    private static final String[] CD_CONTROLLER_LABELS = {"IDE", "SCSI", "VirtIO"};

    private FileType pendingDiskFileType;
    private static String pendingLogSave;
    private boolean editorExiting;
    private ViewListener viewListener;
    private androidx.activity.OnBackPressedCallback rootBackCallback;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupAppEnvironment();
        clearNotifications();
        setupStrictMode();
        setupController();
        setupListeners();
        setupComposeHome();
        checkFirstLaunch();
        checkAndLoadLibs();
        setupBackNavigation();
    }

    private void setupAppEnvironment() {
        LimboApplication.setupEnv(this);
    }

    private void setupController() {
        setViewListener(LimboApplication.getViewListener());
    }

    public void setViewListener(ViewListener viewListener) {
        this.viewListener = viewListener;
    }

    private void setupListeners() {
        MachineController.getInstance().addOnStatusChangeListener(this);
        MachineController.getInstance().addOnEventListener(this);
    }
    private void checkAndLoadLibs() {
        if (Config.loadNativeLibsEarly)
            if (Config.loadNativeLibsMainThread)
                setupNativeLibs();
            else
                setupNativeLibsAsync();
    }

    private void clearNotifications() {
        NotificationManager notificationManager = (NotificationManager) getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.cancelAll();
    }
    private void setupNativeLibsAsync() {

        Thread thread = new Thread(new Runnable() {
            public void run() {
                setupNativeLibs();
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();

    }
    private void checkFirstLaunch() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                if (LimboSettingsManager.isFirstLaunch(LimboActivity.this)) {
                    onFirstLaunch();
                }
            }
        });
        t.start();
    }
    public void setupNativeLibs() {
        if (libLoaded)
            return;
        // Shared loader, also used by the ":qemu" process at startup.
        com.xiaoyumi.limbo.main.NativeLibs.loadAll();
        if (com.xiaoyumi.limbo.main.NativeLibs.areLoaded()) {
            libLoaded = true;
            loadQEMULib();
            return;
        }
        //Compatibility lib
        System.loadLibrary("compat-limbo");

        //Glib deps
        System.loadLibrary("compat-musl");

        //Glib
        System.loadLibrary("glib-2.0");

        //Pixman for qemu
        System.loadLibrary("pixman-1");

        // SDL library
        if (Config.enable_SDL) {
            if (Build.VERSION.SDK_INT >= 26)
                System.loadLibrary("compat-SDL2-addons");
            System.loadLibrary("SDL2");
        }

        System.loadLibrary("compat-SDL2-ext");

        //Limbo needed for vmexecutor
        System.loadLibrary("limbo");

        // qemu arch specific lib
        loadQEMULib();

        libLoaded = true;
    }

    protected void loadQEMULib() {

    }
    private void setupStrictMode() {
        if (Config.debugStrictMode) {
            StrictMode.setThreadPolicy(
                    new StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork()
                            .penaltyLog().build());
            StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().detectLeakedSqlLiteObjects()
                    .detectLeakedClosableObjects().penaltyLog()
                    .build());
        }
    }
    public void onFirstLaunch() {
        promptLicense();
    }
    private void setupComposeHome() {
        FrameLayout root = new FrameLayout(this);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ComposeView cv = new ComposeView(this);
        androidx.lifecycle.ViewTreeLifecycleOwner.set(cv, this);
        androidx.savedstate.ViewTreeSavedStateRegistryOwner.set(cv, this);
        root.addView(cv, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        composeVisible = true;
        applyEdgeToEdge(true);
        com.xiaoyumi.limbo.compose.ComposeNavKt.attachLimboRoot(cv, this);
    }

    private void applyEdgeToEdge(boolean edge) {
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), !edge);
        if (!edge)
            return;
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
        androidx.core.view.WindowInsetsControllerCompat controller =
                androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        boolean night = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        controller.setAppearanceLightStatusBars(!night);
        controller.setAppearanceLightNavigationBars(!night);
    }
    private void createMachine(String machineName, String arch) {
        // Last line of defence: never dispatch a create for a name that is
        // already stored, whatever path got here.
        if (machineNameTaken(machineName)) {
            com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showSnackbar(
                    this, getString(R.string.VMNameExistsChooseAnother));
            return;
        }
        notifyAction(MachineAction.CREATE_VM, new String[]{machineName, arch});
    }
    private void machineCreated() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (creatingMachine) {
                    creatingMachine = false;
                    machineNameSubmitted = false;
                    showEditor();
                }
            }
        });
    }

    public void importMachines(final String importFilePath) {
        // Check for name clashes before touching the database: importing must never
        // silently replace a machine that is already here.
        new Thread(new Runnable() {
            @Override
            public void run() {
                ArrayList<String> existing;
                try {
                    existing = MachineImporter.findExistingNames(importFilePath);
                } catch (Exception ex) {
                    existing = new ArrayList<>();
                }
                final ArrayList<String> conflicts = existing;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing())
                            return;
                        if (conflicts.isEmpty()) {
                            startImport(importFilePath, true);
                            return;
                        }
                        StringBuilder names = new StringBuilder();
                        for (String name : conflicts) {
                            if (names.length() > 0)
                                names.append("、");
                            names.append(name);
                        }
                        String body = String.format(getString(R.string.import_conflict_body),
                                names.toString());
                        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showConfirm(
                                LimboActivity.this,
                                getString(R.string.import_conflict_title),
                                body,
                                getString(R.string.import_conflict_replace),
                                getString(R.string.import_conflict_skip),
                                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                                    @Override public kotlin.Unit invoke() {
                                        startImport(importFilePath, true);
                                        return kotlin.Unit.INSTANCE;
                                    }
                                },
                                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                                    @Override public kotlin.Unit invoke() {
                                        startImport(importFilePath, false);
                                        return kotlin.Unit.INSTANCE;
                                    }
                                });
                    }
                });
            }
        }).start();
    }
    private void startImport(String importFilePath, boolean overwrite) {
        notifyAction(MachineAction.IMPORT_VMS, new Object[]{importFilePath, overwrite});
    }

    private void promptLicense() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    LimboActivityCommon.promptLicense(LimboActivity.this,
                            Config.APP_NAME + " " + LimboApplication.getLimboVersionString()
                            + " " + "QEMU" + " " + LimboApplication.getQemuVersionString() ,
                            FileUtils.LoadFile(LimboActivity.this, "LICENSE", false));
                } catch (IOException e) {

                    e.printStackTrace();
                }
            }
        });

    }

    public void exit() {
        if (MachineController.getInstance().isRunning()) {
            promptStopVMWithProgress();
        } else {
            // Never kill the process here: closing the launcher has to return to the
            // home screen, not destroy the application.
            finish();
        }
    }
    private void createMachineDir(String dir) throws Exception {
        File destDir = new File(dir);
        if (!destDir.exists()) {
            if (!destDir.mkdirs())
                throw new Exception(getString(R.string.failToCreateMachineDirError));
        }
    }
    public void startSDL() {
        // The display window owns the screen from here on: never leave the
        // "starting" overlay on the launcher behind it.
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        Intent intent = new Intent(LimboActivity.this, LimboSDLActivity.class);
        if (getMachine() != null)
            intent.putExtra(Config.EXTRA_MACHINE_NAME, getMachine().getName());
        startActivityForResult(intent, Config.SDL_REQUEST_CODE);
    }

    /**
     * Start the vm with VNC Suport via the Controller which will later call the native process
     * via the service. We do this since we don't have a built-in VNC client anymore.
     */
    public void startVNC() {
        // The machine is loaded and we are about to talk to the user: the
        // "starting" overlay has finished its job, exactly like it does when
        // the SDL window takes over.
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        if (LimboSettingsManager.getEnableExternalVNC(this)) {
            // VNC external connections
            LimboActivityCommon.promptVNCServer(this,
                    getString(R.string.ExternalVNCEnabledWarning), viewListener);
        } else if (!LimboSettingsManager.getVNCEnablePassword(this)) {
            // VNC Password is not enabled
            LimboActivityCommon.promptVNCServer(this,
                    getString(R.string.VNCPasswordNotEnabledWarning), viewListener);
        } else if (LimboSettingsManager.getVNCEnablePassword(this)
                && LimboSettingsManager.getVNCPass(this) == null) {
            // VNC Password is missing
            ToastUtils.toastShort(this, getString(R.string.VNCPasswordMissing));
        } else {
            notifyAction(MachineAction.START_VM, null);
        }
    }
    private boolean validateFiles() {
        return FileUtils.fileValid(getMachine().getHdaImagePath())
                && FileUtils.fileValid(getMachine().getHdbImagePath())
                && FileUtils.fileValid(getMachine().getHdcImagePath())
                && FileUtils.fileValid(getMachine().getHddImagePath())
                && FileUtils.fileValid(getMachine().getFdaImagePath())
                && FileUtils.fileValid(getMachine().getFdbImagePath())
                && FileUtils.fileValid(getMachine().getSdImagePath())
                && FileUtils.fileValid(getMachine().getCdImagePath())
                && FileUtils.fileValid(getMachine().getKernel())
                && FileUtils.fileValid(getMachine().getInitRd());
    }
    private void onStartButton() {
        if (getMachine() == null) {
            ToastUtils.toastShort(LimboActivity.this, getString(R.string.SelectOrCreateVirtualMachineFirst));
            return;
        }
        if (!validateFiles()) {
            ToastUtils.toastLong(LimboActivity.this, getString(R.string.diskFilesMissing));
            return;
        }
        try {
            createMachineDir(MachineController.getInstance().getMachineSaveDir());
        } catch (Exception ex) {
            ToastUtils.toastLong(this, getString(R.string.Error) + ": " + ex);
            return;
        }
        FileInstaller.installFiles(LimboActivity.this, false);
        if (getMachine().getEnableVNC() == 1) {
            startVNC();
        } else {
            startSDL();
        }
    }

    private void promptStopVMWithProgress() {
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showConfirm(this,
                getString(R.string.ShutdownVM),
                getString(R.string.ShutdownVMWarning),
                getString(R.string.Ok),
                getString(R.string.Cancel),
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        showShutdownProgress();
                        viewListener.onAction(MachineAction.STOP_VM, null);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        return kotlin.Unit.INSTANCE;
                    }
                });
    }

    private void showShutdownProgress() {
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showBusy(this,
                getString(R.string.shutting_down));
    }

    private void dismissShutdownProgress() {
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
    }
    private Machine getMachine() {
        return MachineController.getInstance().getMachine();
    }
    public void promptMachineName(final Activity activity) {
        // Compose prompt with a Material snackbar for the invalid names. The
        // duplicate name is caught here, before any editor is opened, so a
        // rejected name can never leave the app in a half created state.
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showMachineName(this,
                getString(R.string.NewMachineName),
                getString(R.string.Create),
                getString(android.R.string.cancel),
                getString(R.string.MachineNameCannotBeEmpty),
                getString(R.string.VMNameExistsChooseAnother),
                new kotlin.jvm.functions.Function1<String, Boolean>() {
                    @Override public Boolean invoke(String name) {
                        return machineNameTaken(name);
                    }
                },
                new kotlin.jvm.functions.Function1<String, kotlin.Unit>() {
                    @Override public kotlin.Unit invoke(final String newName) {
                        // After the name prompt, show a dedicated architecture screen
                        // before creating the machine.
                        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showArchPicker(
                            LimboActivity.this,
                            getString(R.string.choose_arch),
                            getString(R.string.arch_x86_64_title),
                            getString(R.string.arch_x86_64_desc),
                            getString(R.string.arch_aarch64_title),
                            getString(R.string.arch_aarch64_desc),
                            getString(R.string.Cancel),
                            new kotlin.jvm.functions.Function1<String, kotlin.Unit>() {
                                @Override public kotlin.Unit invoke(String arch) {
                                    machineNameSubmitted = true;
                                    creatingMachine = false;
                                    launchEditorForNewMachine(newName, arch);
                                    return kotlin.Unit.INSTANCE;
                                }
                            },
                            new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                                @Override public kotlin.Unit invoke() {
                                    if (creatingMachine) {
                                        creatingMachine = false;
                                        showHome();
                                    }
                                    return kotlin.Unit.INSTANCE;
                                }
                            });
                        return kotlin.Unit.INSTANCE;
                    }
                },
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        if (creatingMachine) {
                            // The prompt was cancelled without creating anything:
                            // return to the home list.
                            creatingMachine = false;
                            showHome();
                        }
                        return kotlin.Unit.INSTANCE;
                    }
                });
    }

    /** True when a stored machine (or the machine currently on screen) already uses this name. */
    public boolean machineNameTaken(String name) {
        // Same lookup createVM uses, so the two can never disagree.
        return MachineController.getInstance().machineNameExists(name);
    }
    public void promptImageName(final Activity activity, final FileType fileType) {
        if (LimboSettingsManager.getImagesDir(LimboActivity.this) == null) {
            changeImagesDir();
            return;
        }
        final int[] holderIdRef = new int[1];
        holderIdRef[0] = composeShowDialog(new com.xiaoyumi.limbo.compose.LimboDialogContent() {
            @Override
            public void Render(androidx.compose.runtime.Composer composer, int changed) {
                com.xiaoyumi.limbo.compose.ComposeDialogsKt.CreateDiskDialog(LimboActivity.this,
                    new kotlin.jvm.functions.Function4<String, String, String, String, kotlin.Unit>() {
                        @Override
                        public kotlin.Unit invoke(String name, String format, String sizeText, String unit) {
                            createDiskFromDialog(fileType, holderIdRef[0], name, format, sizeText, unit);
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            pendingDiskFileType = fileType;
                            composeDismissDialog(holderIdRef[0]);
                            changeImagesDir();
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            composeDismissDialog(holderIdRef[0]);
                            return kotlin.Unit.INSTANCE;
                        }
                    }, composer, 0);
            }
        });
    }
    private void createDiskFromDialog(final FileType fileType, final int holderId, final String rawName,
                                      final String format, final String sizeText, final String unit) {
        final String name = rawName == null ? "" : rawName.trim();
        if (name.equals("")) {
            ToastUtils.toastShort(this, getString(R.string.ImageFilenameCannotBeEmpty));
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(sizeText == null ? "" : sizeText.trim());
        } catch (NumberFormatException nfe) {
            ToastUtils.toastShort(this, getString(R.string.disk_size));
            return;
        }
        if (amount <= 0) {
            ToastUtils.toastShort(this, getString(R.string.disk_size));
            return;
        }
        String unitSuffix = "MB".equals(unit) ? "M" : "G";
        final String size = formatNumber(amount) + unitSuffix;

        final String imagesDir = LimboSettingsManager.getImagesDir(LimboActivity.this);
        final boolean saf = imagesDir.startsWith("content://");
        if (saf && format.equals("raw")) {
            ToastUtils.toastLong(this, getString(R.string.disk_saf_raw));
            return;
        }
        String fileName = name.contains(".") ? name : name + "." + format;
        final String path = saf ? fileName
                : (imagesDir.endsWith("/") ? imagesDir + fileName : imagesDir + "/" + fileName);
        if (!saf && new File(path).exists()) {
            ToastUtils.toastShort(this, getString(R.string.disk_name_taken));
            return;
        }
        if (!QemuImg.isAvailable(this)) {
            ToastUtils.toastLong(this, getString(R.string.disk_qemuimg_missing));
            return;
        }

        ToastUtils.toastShort(this, getString(R.string.disk_creating));
        composeDismissDialog(holderId);
        new Thread(new Runnable() {
            @Override
            public void run() {
                String error = null;
                String createdPath = path;
                try {
                    if (saf)
                        createdPath = QemuImg.createInSaf(LimboActivity.this, imagesDir, path, format, size);
                    else
                        QemuImg.create(LimboActivity.this, path, format, size);
                } catch (Exception e) {
                    error = e.getMessage();
                }
                final String failure = error;
                final String result = createdPath;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (failure == null) {
                            applyPickedFile(fileType, result);
                            notifyAction(MachineAction.INSERT_FAV, new Object[]{result, fileType});
                        } else {
                            ToastUtils.toastLong(LimboActivity.this,
                                    getString(R.string.disk_create_failed, failure));
                        }
                    }
                });
            }
        }).start();
    }
    private static String formatNumber(double value) {
        if (value == Math.rint(value))
            return String.valueOf((long) value);
        return String.valueOf(value);
    }

    public void changeImagesDir() {
        ToastUtils.toastLong(LimboActivity.this, getString(R.string.chooseDirToCreateImage));
        LimboFileManager.browse(LimboActivity.this, FileType.IMAGE_DIR, Config.OPEN_IMAGE_DIR_REQUEST_CODE);
    }
    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 9002 && pendingScreenshotAfterPermission) {
            pendingScreenshotAfterPermission = false;
            if (grantResults.length > 0
                    && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED)
                takeVmScreenshot();
        }
    }
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_PICK_REMOVABLE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null
                    && pendingRemovableDevice != null) {
                importAndChangeRemovable(pendingRemovableDevice, data.getData());
            }
            pendingRemovableDevice = null;
            return;
        }
        if (resultCode == Config.SDL_QUIT_RESULT_CODE) {
            if (getParent() != null) {
                getParent().finish();
            }
            finish();
            if (MachineController.getInstance().isRunning()) {
                notifyAction(MachineAction.STOP_VM, null);
            }
        } else if (requestCode == Config.OPEN_IMPORT_FILE_REQUEST_CODE || requestCode == Config.OPEN_IMPORT_FILE_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_IMPORT_FILE_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, false);
            } else {
                file = FileUtils.getFilePathFromIntent(this, data);
            }
            if (file != null)
                importMachines(file);
        } else if (requestCode == Config.OPEN_EXPORT_DIR_REQUEST_CODE || requestCode == Config.OPEN_EXPORT_DIR_ASF_REQUEST_CODE) {
            String exportDir;
            if (requestCode == Config.OPEN_EXPORT_DIR_ASF_REQUEST_CODE) {
                exportDir = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                exportDir = FileUtils.getDirPathFromIntent(this, data);
            }
            if (exportDir != null)
                LimboSettingsManager.setExportDir(this, exportDir);
        } else if (requestCode == Config.OPEN_IMAGE_FILE_REQUEST_CODE || requestCode == Config.OPEN_IMAGE_FILE_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_IMAGE_FILE_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                browseFileType = FileUtils.getFileTypeFromIntent(this, data);
                file = FileUtils.getFilePathFromIntent(this, data);
            }
            if (file != null) {
                FileType picked = browseFileType != null
                        ? browseFileType : FileUtils.getFileTypeFromIntent(this, data);
                if (picked != null) {
                    applyPickedFile(picked, file);
                    if (file != null && !file.trim().isEmpty())
                        notifyAction(MachineAction.INSERT_FAV, new Object[]{file, picked});
                }
            }
        } else if (requestCode == Config.OPEN_IMAGE_DIR_REQUEST_CODE || requestCode == Config.OPEN_IMAGE_DIR_ASF_REQUEST_CODE) {
            String imageDir = null;
            if (requestCode == Config.OPEN_IMAGE_DIR_ASF_REQUEST_CODE) {
                if (data != null && data.getData() != null) {
                    Uri tree = data.getData();
                    // Persisting the grant is what makes the folder usable later on;
                    // without it the URI becomes unreadable after the picker closes.
                    try {
                        getContentResolver().takePersistableUriPermission(tree,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    } catch (Exception e) {
                        Log.w("LimboActivity", "cannot persist the image folder grant: " + e.getMessage());
                    }
                    imageDir = tree.toString();
                }
            } else {
                imageDir = FileUtils.getDirPathFromIntent(this, data);
            }
            if (imageDir != null && !imageDir.trim().isEmpty()) {
                LimboSettingsManager.setImagesDir(this, imageDir);
                if (pendingDiskFileType != null) {
                    FileType type = pendingDiskFileType;
                    pendingDiskFileType = null;
                    promptImageName(this, type);
                }
            }

        } else if (requestCode == Config.OPEN_SHARED_DIR_REQUEST_CODE || requestCode == Config.OPEN_SHARED_DIR_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_SHARED_DIR_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                browseFileType = FileUtils.getFileTypeFromIntent(this, data);
                file = FileUtils.getDirPathFromIntent(this, data);
            }
            if (file != null) {
                if (browseFileType != null)
                    notifyFieldChange(MachineProperty.SHARED_FOLDER, file);
                LimboSettingsManager.setSharedDir(this, file);
            }
        } else if (requestCode == Config.CREATE_LOG_FILE_REQUEST_CODE) {
            writePendingLogTo(resultCode, data);
        } else if (requestCode == Config.OPEN_LOG_FILE_DIR_REQUEST_CODE || requestCode == Config.OPEN_LOG_FILE_DIR_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_LOG_FILE_DIR_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                file = FileUtils.getDirPathFromIntent(this, data);
            }
            if (file != null) {
                FileUtils.saveLogToFile(LimboActivity.this, file);
            }
        } else if (requestCode == Config.OPEN_IMPORT_BIOS_FILE_REQUEST_CODE || requestCode == Config.OPEN_IMPORT_BIOS_FILE_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_IMPORT_BIOS_FILE_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, false);
            } else {
                file = FileUtils.getFilePathFromIntent(this, data);
            }
            if (file != null)
                BIOSImporter.importBIOSFile(this, file);
        }
    }
    @Override
    public void onStop() {
        // Leaving the window (the display takes over, or the app goes home) must
        // never keep a stale "starting"/"stopping" overlay alive.
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        super.onStop();
    }
    @Override
    public void onDestroy() {
        MachineController.getInstance().removeOnStatusChangeListener(this);
        setViewListener(null);
        super.onDestroy();
    }

    protected synchronized void setDNSServer(String string) {

        File resolvConf = new File(LimboApplication.getBasefileDir() + "/etc/resolv.conf");
        FileOutputStream fileStream = null;
        try {
            fileStream = new FileOutputStream(resolvConf);
            String str = "nameserver " + string + "\n\n";
            byte[] data = str.getBytes();
            fileStream.write(data);
        } catch (Exception ex) {
            Log.e(TAG, "Could not write DNS to file: " + ex);
        } finally {
            if (fileStream != null)
                try {
                    fileStream.close();
                } catch (IOException e) {

                    e.printStackTrace();
                }
        }
    }
    private void promptDriveInterface(final MachineProperty machineDriveName) {
        if (getMachine() == null)
            return;
        final java.util.List<String> items = machineDriveName == MachineProperty.CDROM
                ? java.util.Arrays.asList("ide", "scsi", "virtio")
                : java.util.Arrays.asList("ide", "scsi", "ahci", "virtio-blk", "virtio-scsi", "nvme");
        final int current = getMachineInterface(machineDriveName,
                items.toArray(new String[0]));
        final int[] holderIdRef = new int[1];
        holderIdRef[0] = composeShowDialog(new com.xiaoyumi.limbo.compose.LimboDialogContent() {
            @Override
            public void Render(androidx.compose.runtime.Composer composer, int changed) {
                com.xiaoyumi.limbo.compose.ComposeDialogsKt.ChoiceDialog(
                    machineDriveName + " " + getString(R.string.Interface),
                    items, current,
                    new kotlin.jvm.functions.Function1<Integer, kotlin.Unit>() {
                        @Override public kotlin.Unit invoke(Integer i) {
                            composeDismissDialog(holderIdRef[0]);
                            notifyFieldChange(MachineProperty.MEDIA_INTERFACE,
                                    new Object[]{machineDriveName, items.get(i)});
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            composeDismissDialog(holderIdRef[0]);
                            return kotlin.Unit.INSTANCE;
                        }
                    }, composer, 0);
            }
        });
    }

    private int getMachineInterface(MachineProperty machineDriveName, String[] items) {
        String hdInterfaceStr = null;
        switch(machineDriveName) {
            case HDA:
                hdInterfaceStr = getMachine().getHdaInterface();
                break;
            case HDB:
                hdInterfaceStr = getMachine().getHdbInterface();
                break;
            case HDC:
                hdInterfaceStr = getMachine().getHdcInterface();
                break;
            case HDD:
                hdInterfaceStr = getMachine().getHddInterface();
                break;
            case CDROM:
                hdInterfaceStr = getMachine().getCDInterface();
                break;
        }
        for(int i=0; i<items.length; i++) {
            if(items[i].equals(hdInterfaceStr))
                return i;
        }
        return 0;
    }
    public void composeStartVm(String name) {
        startMachineFromHome(name);
    }

    public void composeEditVm(String name) {
        editMachine(name);
    }

    public void composeDeleteVm(String name) {
        confirmDeleteMachine(name);
    }

    public void composeCreateVm(String name) {
        launchEditorForNewMachine(name);
    }

    /** FAB entry: the Compose name prompt does the duplicate check itself. */
    public void promptNewMachine() {
        promptMachineName(this);
    }

    public void composeStopVm() {
        if (MachineController.getInstance().isRunning())
            promptStopVMWithProgress();
    }

    // ------------------------------------------------ Jetpack Compose create/edit page

    /**
     * Monotonic counter the Compose editor watches. Every field change bumps it,
     * so the page re-reads the in-memory draft immediately instead of polling.
     */
    public final androidx.compose.runtime.MutableState<Integer> editorRevision =
            androidx.compose.runtime.SnapshotStateKt.mutableStateOf(0,
                    androidx.compose.runtime.SnapshotStateKt.structuralEqualityPolicy());
    private void bumpEditorRevision() {
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                editorRevision.setValue(editorRevision.getValue() + 1);
            }
        }, 30);
    }
    /** Navigates the single Compose tree to the editor destination. */
    private void openComposeEditor() {
        // Editing must never touch the database: work on a detached copy that is
        // only written by the check button (back discards it).
        MachineController.getInstance().beginDraft();
        if (rootNavController == null || currentRoute() == null) {
            pendingComposeEditor = true;
        } else if (!ROUTE_EDITOR.equals(currentRoute())) {
            rootNavController.navigate(ROUTE_EDITOR);
        }
    }

    public String composeExportCommand() {
        return MachineController.getInstance().buildLaunchCommand();
    }

    public void composeFieldChange(MachineProperty property, Object value) {
        // Never let an editor edit write straight to the database.
        if (MachineController.getInstance().getMachine() != null)
            MachineController.getInstance().beginDraft();
        notifyFieldChange(property, value);
    }

    public void composeBrowseImage(FileType type) {
        browseFileType = type;
        LimboFileManager.browse(this, type, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
    }
    public void composeFinishEditor() {
        // Check button: write the whole draft back to the database in one go.
        MachineController.getInstance().commitDraft();
        exitEditor();
    }

    public void composeCancelEditor() {
        exitEditor();
    }

    /**
     * The :qemu process died unexpectedly. The app itself is fine; show the tail
     * of the emulator log so the failure can be diagnosed, with a shortcut to the
     * full log viewer.
     */
    private void showQemuCrashDialog() {
        String contents = "";
        try {
            contents = FileUtils.getFileContents(Config.logFilePath);
        } catch (Throwable ignored) {
        }
        if (contents == null) contents = "";
        if (contents.length() > 8000)
            contents = contents.substring(contents.length() - 8000);
        if (contents.trim().isEmpty())
            contents = getString(R.string.CouldNotPauseVMViewLogFileDetails);
        final String logTail = contents;
        final int[] holderIdRef = new int[1];
        holderIdRef[0] = composeShowDialog(new com.xiaoyumi.limbo.compose.LimboDialogContent() {
            @Override
            public void Render(androidx.compose.runtime.Composer composer, int changed) {
                com.xiaoyumi.limbo.compose.ComposeDialogsKt.CrashLogDialog(
                    getString(R.string.qemuCrashedTitle),
                    getString(R.string.qemuCrashedMessage),
                    logTail,
                    getString(R.string.Copy),
                    getString(R.string.SaveAs),
                    getString(android.R.string.ok),
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            android.content.ClipboardManager cm =
                                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText(
                                        getString(R.string.log_caption), logTail));
                            ToastUtils.toastShort(LimboActivity.this, getString(R.string.log_copied));
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            composeDismissDialog(holderIdRef[0]);
                            pendingLogSave = logTail;
                            Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                            create.addCategory(Intent.CATEGORY_OPENABLE);
                            create.setType("text/plain");
                            create.putExtra(Intent.EXTRA_TITLE, "limbo-log.txt");
                            try {
                                startActivityForResult(create, Config.CREATE_LOG_FILE_REQUEST_CODE);
                            } catch (Exception ex) {
                                pendingLogSave = null;
                                ToastUtils.toastShort(LimboActivity.this, ex.getMessage());
                            }
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            composeDismissDialog(holderIdRef[0]);
                            return kotlin.Unit.INSTANCE;
                        }
                    }, composer, 0);
            }
        });
    }
    private void writePendingLogTo(int resultCode, Intent data) {
        if (resultCode != RESULT_OK || data == null || data.getData() == null || pendingLogSave == null) {
            pendingLogSave = null;
            return;
        }
        try {
            java.io.OutputStream out = getContentResolver().openOutputStream(data.getData());
            if (out != null) {
                out.write(pendingLogSave.getBytes("UTF-8"));
                out.close();
                ToastUtils.toastShort(this, getString(R.string.log_saved));
            }
        } catch (Exception ex) {
            ToastUtils.toastShort(this, ex.getMessage());
        }
        pendingLogSave = null;
    }
    public int composeShowDialog(com.xiaoyumi.limbo.compose.LimboDialogContent content) {
        final android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        final int holderId = android.view.View.generateViewId();
        holder.setId(holderId);
        holder.setClickable(true);
        androidx.compose.ui.platform.ComposeView view = new androidx.compose.ui.platform.ComposeView(this);
        androidx.lifecycle.ViewTreeLifecycleOwner.set(view, this);
        androidx.savedstate.ViewTreeSavedStateRegistryOwner.set(view, this);
        holder.addView(view, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        getWindow().addContentView(holder, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        view.setContent(new kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer, Integer, kotlin.Unit>() {
            @Override
            public kotlin.Unit invoke(androidx.compose.runtime.Composer composer, Integer changed) {
                // LimboDialogHost resolves the palette inside composition (so a theme
                // change repaints the dialog) and wires the holder into the shared
                // open/close animation state.
                com.xiaoyumi.limbo.compose.ComposeDialogsKt.LimboDialogHost(holderId, content, composer, 0);
                return kotlin.Unit.INSTANCE;
            }
        });
        return holderId;
    }

    public void composeDismissDialog(int holderId) {
        // Let the dialog play its close animation before the holder goes away.
        com.xiaoyumi.limbo.compose.ComposeDialogsKt.dismissDialogHolder(this, holderId);
    }
    private void showComposeSettings() {
        composeSettingsVisible = true;
        applyEdgeToEdge(true);
        if (rootNavController == null || currentRoute() == null) {
            pendingComposeSettings = true;
        } else if (!ROUTE_SETTINGS.equals(currentRoute())) {
            rootNavController.navigate(ROUTE_SETTINGS);
        }
    }

    public void composeCloseSettings() {
        composeSettingsVisible = false;
        navigateHomeRoute();
        showHome();
    }

    /** Opens one of the settings sections from the index page. */
    public void composeOpenSettingsPage(String route) {
        if (rootNavController == null)
            return;
        if (!route.equals(currentRoute()))
            rootNavController.navigate(route);
    }

    /** Back arrow inside a settings section: pops to the index (system back does the same). */
    public void composePopSettings() {
        if (rootNavController != null)
            rootNavController.popBackStack();
    }
    public void bindRootNavController(androidx.navigation.NavController controller) {
        rootNavController = controller;
        if (pendingComposeSettings) {
            pendingComposeSettings = false;
            if (ROUTE_HOME.equals(currentRoute()))
                controller.navigate(ROUTE_SETTINGS);
        }
        if (pendingComposeEditor) {
            pendingComposeEditor = false;
            if (controller.getCurrentDestination() != null
                    && !ROUTE_EDITOR.equals(currentRoute()))
                controller.navigate(ROUTE_EDITOR);
        }
    }
    /** Called by the NavHost whenever the visible destination changes. */
    public void onRootRouteChanged(String route) {
        boolean wasEditor = composeEditorVisible;
        String previous = lastRootRoute;
        lastRootRoute = route;
        // The settings index and its section pages all count as "inside settings".
        composeSettingsVisible = route != null && route.startsWith(ROUTE_SETTINGS);
        composeEditorVisible = ROUTE_EDITOR.equals(route);
        if (wasEditor && !composeEditorVisible && !ROUTE_HOME.equals(route)) {
            editorOpening = false;
            if (!editorExiting)
                MachineController.getInstance().discardDraft();
        }
        updateRootBackCallback();
        if (ROUTE_HOME.equals(route) && previous != null && !ROUTE_HOME.equals(previous)) {
            editMode = false;
            composeSettingsVisible = false;
        }
    }

    public void unbindRootNavController(androidx.navigation.NavController controller) {
        if (rootNavController == controller)
            rootNavController = null;
    }

    private String currentRoute() {
        if (rootNavController == null)
            return null;
        androidx.navigation.NavDestination destination = rootNavController.getCurrentDestination();
        return destination == null ? null : destination.getRoute();
    }

    /** Pops back to the home destination when the graph shows another page. */
    private void navigateHomeRoute() {
        if (rootNavController == null)
            return;
        if (ROUTE_HOME.equals(currentRoute()))
            return;
        rootNavController.popBackStack(ROUTE_HOME, false);
    }

    public boolean composeCreatingEditor() {
        return getIntent() != null && getIntent().getStringExtra(EXTRA_CREATE_MACHINE) != null;
    }

    public String[] composeDiskControllerLabels() {
        return DISK_CONTROLLER_LABELS;
    }

    public String[] composeDiskControllerValues() {
        return DISK_CONTROLLER_VALUES;
    }

    public String[] composeCdControllerLabels() {
        return CD_CONTROLLER_LABELS;
    }

    public String[] composeCdControllerValues() {
        return CD_CONTROLLER_VALUES;
    }

    public String composeGetDns() {
        return LimboSettingsManager.getDNSServer(this);
    }

    public void composeSetDns(String dns) {
        setDNSServer(dns);
        LimboSettingsManager.setDNSServer(this, dns);
    }
    public void composeSetLanguage(String value) {
        if (!value.equals(LimboSettingsManager.getLanguage(this))) {
            LimboSettingsManager.setLanguage(this, value);
            recreate();
        }
    }

    /** "system" / "light" / "dark"; AppCompat recreates the activity on a real change. */
    public void composeSetThemeMode(String value) {
        // Flip the Compose state first: every Compose surface (including the
        // settings page and its already-attached dialogs) repaints at once,
        // without waiting for an activity restart.
        com.xiaoyumi.limbo.compose.LimboThemeState.INSTANCE.applyThemeMode(this, value);
        LimboApplication.applyAppTheme(this);
        applyEdgeToEdge(true);
        refreshStatusBarAppearance();
    }

    /** Status bar icons follow the resolved theme rather than the stale system config. */
    private void refreshStatusBarAppearance() {
        androidx.core.view.WindowInsetsControllerCompat controller =
                androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        boolean night = com.xiaoyumi.limbo.compose.ComposeThemeKt.limboDark(this);
        controller.setAppearanceLightStatusBars(!night);
        controller.setAppearanceLightNavigationBars(!night);
    }

    /** Material You palette toggle; recomposes the Compose surfaces in place. */
    public void composeSetDynamicColor(boolean enabled) {
        com.xiaoyumi.limbo.compose.LimboThemeState.INSTANCE.apply(this, enabled);
    }

    public String composeVncAddress() {
        return com.xiaoyumi.limbo.network.NetworkUtils.getVNCAddress(this);
    }

    private boolean composeIsRemovable(FileType type) {
        return type == FileType.CDROM || type == FileType.FDA
                || type == FileType.FDB || type == FileType.SD;
    }
    /** A picked file must land in the same draft the Compose editor renders. */
    private void applyPickedFile(FileType type, String file) {
        if (type == null || file == null)
            return;
        if (type == FileType.KERNEL) {
            composeFieldChange(MachineProperty.KERNEL, file);
            return;
        }
        if (type == FileType.INITRD) {
            composeFieldChange(MachineProperty.INITRD, file);
            return;
        }
        if (type == FileType.SHARED_DIR) {
            composeFieldChange(MachineProperty.SHARED_FOLDER, file);
            return;
        }
        MachineProperty property = composePropertyFor(type);
        if (property == null)
            return;
        if (composeIsRemovable(type))
            composeFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{property, file});
        else
            composeFieldChange(MachineProperty.NON_REMOVABLE_DRIVE, new Object[]{property, file});
    }

    private MachineProperty composePropertyFor(FileType type) {
        switch (type) {
            case HDA: return MachineProperty.HDA;
            case HDB: return MachineProperty.HDB;
            case HDC: return MachineProperty.HDC;
            case HDD: return MachineProperty.HDD;
            case CDROM: return MachineProperty.CDROM;
            case FDA: return MachineProperty.FDA;
            case FDB: return MachineProperty.FDB;
            case SD: return MachineProperty.SD;
            case SHARED_DIR: return MachineProperty.SHARED_FOLDER;
            default: return null;
        }
    }

    /** Same item order as the classic drive spinners: None / [New] / Open / recent files. */
    public String[] composeDriveOptions(FileType type) {
        ArrayList<String> items = new ArrayList<>();
        items.add("None");
        boolean createOption = type == FileType.HDA || type == FileType.HDB
                || type == FileType.HDC || type == FileType.HDD;
        if (createOption)
            items.add("New");
        items.add(getString(R.string.open));
        ArrayList<String> recent = com.xiaoyumi.limbo.machine.MachineFilePaths.getRecentFilePaths(type);
        if (recent != null) {
            for (String file : recent)
                if (file != null)
                    items.add(file);
        }
        return items.toArray(new String[0]);
    }

    public void composeDriveChoice(FileType type, String choice) {
        String openLabel = getString(R.string.open);
        MachineProperty property = composePropertyFor(type);
        if ("None".equals(choice)) {
            if (type == FileType.KERNEL || type == FileType.INITRD) {
                notifyFieldChange(type == FileType.KERNEL ? MachineProperty.KERNEL
                        : MachineProperty.INITRD, null);
                return;
            }
            if (property == null)
                return;
            if (composeIsRemovable(type))
                notifyFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{property, null});
            else
                notifyFieldChange(MachineProperty.NON_REMOVABLE_DRIVE, new Object[]{property, null});
        } else if ("New".equals(choice)) {
            promptImageName(this, type);
        } else if (openLabel.equals(choice)) {
            browseFileType = type;
            LimboFileManager.browse(this, type, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
        } else if (type == FileType.KERNEL || type == FileType.INITRD) {
            notifyFieldChange(type == FileType.KERNEL ? MachineProperty.KERNEL
                    : MachineProperty.INITRD, choice);
        } else if (property != null) {
            if (composeIsRemovable(type))
                notifyFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{property, choice});
            else
                notifyFieldChange(MachineProperty.NON_REMOVABLE_DRIVE, new Object[]{property, choice});
        }
    }

    public void composePromptDriveInterface(MachineProperty property) {
        promptDriveInterface(property);
    }
    public void composeSetDiskController(String value) {
        notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.HDA, value});
        notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.HDB, value});
        notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.HDC, value});
        notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.HDD, value});
    }

    // ------------------------------------------------ Compose home overflow menu

    public boolean composeVmRunning() {
        return MachineController.getInstance().isRunning();
    }

    public boolean composeHasSelectedMachine() {
        return getMachine() != null;
    }

    /** Runs one entry of the old toolbar overflow menu, by stable action name. */
    public void composeMenuAction(String action) {
        if ("help".equals(action)) {
            Help.showHelp(this);
        } else if ("install".equals(action)) {
            Installer.installFiles(this, true);
        } else if ("create".equals(action)) {
            creatingMachine = true;
            machineNameSubmitted = false;
            promptMachineName(this);
        } else if ("delete".equals(action)) {
            promptDeleteMachine();
        } else if ("export".equals(action)) {
            MachineExporter.promptExport(this);
        } else if ("import".equals(action)) {
            MachineImporter.promptImportMachines(this);
        } else if ("import_bios".equals(action)) {
            BIOSImporter.promptImportBIOSFile(this);
        } else if ("settings".equals(action)) {
            showComposeSettings();
        } else if ("tools".equals(action)) {
            LimboActivityCommon.goToURL(this, Config.toolsLink);
        } else if ("viewlog".equals(action)) {
            com.xiaoyumi.limbo.log.Logger.viewLimboLog(this);
        } else if ("changelog".equals(action)) {
            LimboActivityCommon.showChangelog(this);
        } else if ("license".equals(action)) {
            promptLicense();
        } else if ("quit".equals(action)) {
            exit();
        }
    }

    /** Label shown for the CD drive row of the running-machine sheet. */
    public String composeRunningCdLabel() {
        return currentCdRomLabel();
    }

    public boolean composeRunningCdEnabled() {
        return isCdRomEnabled();
    }
    /**
     * Runs one entry of the running-machine sheet. The sheet itself is Compose;
     * the actual work stays in the methods the legacy bottom sheet used.
     */
    public void composeRunningAction(String action) {
        MachineController controller = MachineController.getInstance();
        String runningName = controller.isRunning() ? controller.getMachineName() : null;
        if ("connect".equals(action)) {
            if (runningName != null)
                connectToRunningMachine(runningName);
        } else if ("shutdown".equals(action)) {
            promptStopVMWithProgress();
        } else if ("restart".equals(action)) {
            // A reset finishes in well under a second, so it is applied directly
            // instead of going through a confirmation dialog that cannot observe it.
            if (viewListener != null)
                viewListener.onAction(MachineAction.RESET_VM, null);
        } else if ("screenshot".equals(action)) {
            takeVmScreenshot();
        } else if ("console".equals(action)) {
            if (!LimboSettingsManager.getEnableQmp(this)) {
                ToastUtils.toastShort(this, getString(R.string.run_menu_qmp_required));
            } else {
                com.xiaoyumi.limbo.compose.ComposeMonitorHost.show(this);
            }
        } else if ("pause".equals(action)) {
            LimboActivityCommon.promptPause(this, viewListener);
        } else if ("cdrom".equals(action)) {
            pickRemovableMedia("cd0", true);
        } else if ("eject_cdrom".equals(action)) {
            ejectRemovableDevice("cd0", true);
        } else if ("other_devices".equals(action)) {
            showOtherRemovableDeviceDialog();
        }
    }
    private void showHome() {
        composeSettingsVisible = false;
        editMode = false;
        pendingStartMachine = null;
        creatingMachine = false;
        machineNameSubmitted = false;
        if (savedRunningMachine != null && MachineController.getInstance().isRunning()) {
            notifyAction(MachineAction.LOAD_VM, savedRunningMachine);
            savedRunningMachine = null;
        }
        navigateHomeRoute();
    }

    private void exitEditor() {
        // Any exit that did not go through composeFinishEditor() discards the draft.
        editorExiting = true;
        MachineController.getInstance().discardDraft();
        editorExiting = false;
        composeEditorVisible = false;
        editorOpening = false;
        showHome();
    }

    private void beginEditorForExistingMachine(String name) {
        MachineController controller = MachineController.getInstance();
        if (controller.isRunning()) {
            String runningName = controller.getMachineName();
            if (runningName != null && runningName.equals(name)) {
                ToastUtils.toastLong(this, getString(R.string.stopVmBeforeEdit));
                return;
            }
            savedRunningMachine = runningName;
            ToastUtils.toastShort(this, getString(R.string.editStoppedVmHint));
        } else {
            savedRunningMachine = null;
        }
        editorOpening = true;
        notifyAction(MachineAction.LOAD_VM, name);
        showEditor();
    }

    private void beginEditorForNewMachine(String name) {
        creatingMachine = true;
        machineNameSubmitted = true;
        // Switch the window to editor mode before the asynchronous insert
        // finishes, so the system back key already belongs to this page.
        showEditor();
        createMachine(name, pendingNewArch);
    }
    private void showEditor() {
        composeSettingsVisible = false;
        editMode = true;
        pendingStartMachine = null;
        openComposeEditor();
    }

    private boolean isCdRomEnabled() {
        Machine machine = MachineController.getInstance().getMachine();
        if (machine == null)
            return false;
        String path = machine.getCdImagePath();
        return machine.isEnableCDROM() || (path != null && !path.trim().isEmpty());
    }

    private String currentCdRomLabel() {
        Machine machine = MachineController.getInstance().getMachine();
        String path = machine == null ? null : machine.getCdImagePath();
        if (path == null || path.trim().isEmpty())
            return getString(R.string.run_menu_no_media);
        return path;
    }

    private void connectToRunningMachine(String name) {
        MachineController controller = MachineController.getInstance();
        String runningName = controller.isRunning() ? controller.getMachineName() : null;
        if (runningName == null || !runningName.equals(name)) {
            ToastUtils.toastLong(this, getString(R.string.onlyOneVm));
            return;
        }
        Machine machine = controller.getMachine();
        if (machine != null && machine.getEnableVNC() == 1) {
            showVncConnectionInfo();
            return;
        }
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        Intent sdl = new Intent(LimboActivity.this, LimboSDLActivity.class);
        sdl.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(sdl);
    }
    private void takeVmScreenshot() {
        if (!LimboSettingsManager.getEnableQmp(this)) {
            ToastUtils.toastShort(this, getString(R.string.run_menu_qmp_required));
            return;
        }
        if (!LimboSettingsManager.getEnableExternalQMP(this)
                && !new File(getCacheDir(), "qmpsocket").exists()) {
            // QMP is only started together with the VM: an older instance has no socket.
            ToastUtils.toastLong(this, getString(R.string.run_menu_qmp_not_started));
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 28
                && androidx.core.content.ContextCompat.checkSelfPermission(this,
                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingScreenshotAfterPermission = true;
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 9002);
            ToastUtils.toastShort(this, getString(R.string.run_menu_storage_permission));
            return;
        }
        // QEMU infers the encoder from the file extension and this build has
        // no libpng, so the temporary file must be .ppm; it is converted to
        // PNG locally before it reaches the gallery.
        final File out = new File(getCacheDir(), "limbo-shot-" + System.currentTimeMillis() + ".ppm");
        new Thread(new Runnable() {
            public void run() {
                String error = null;
                try {
                    JSONObject args = new JSONObject();
                    args.put("filename", out.getAbsolutePath());
                    QmpClient.execute("screendump", args, 10000);
                    if (!out.exists() || out.length() == 0)
                        throw new IOException("screendump produced no file");
                    saveScreenshotToGallery(out);
                } catch (Exception ex) {
                    error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                }
                final String message = error;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (message == null)
                            ToastUtils.toastShort(LimboActivity.this,
                                    getString(R.string.run_menu_screenshot_saved));
                        else
                            ToastUtils.toastLong(LimboActivity.this,
                                    getString(R.string.run_menu_screenshot_failed, message));
                    }
                });
                if (out.exists())
                    out.delete();
            }
        }).start();
    }

    private void saveScreenshotToGallery(File file) throws Exception {
        android.graphics.Bitmap bitmap = decodePpm(file);
        if (bitmap == null)
            throw new IOException("无法解析截图");
        String displayName = "Limbo-" + System.currentTimeMillis() + ".png";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, displayName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Limbo");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null)
                    throw new IOException("MediaStore insert failed");
                try {
                    java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os == null)
                        throw new IOException("MediaStore stream failed");
                    try {
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, os);
                    } finally {
                        os.close();
                    }
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(uri, done, null, null);
                } catch (Exception ex) {
                    getContentResolver().delete(uri, null, null);
                    throw ex;
                }
            } else {
                String inserted = MediaStore.Images.Media.insertImage(
                        getContentResolver(), bitmap, displayName, null);
                if (inserted == null)
                    throw new IOException("MediaStore insert failed");
            }
        } finally {
            bitmap.recycle();
        }
    }

    /**
     * QEMU in this build has no libpng support, so screendump is stored as a
     * binary PPM (P6). Decode it locally instead of asking QEMU for PNG.
     */
    private android.graphics.Bitmap decodePpm(File file) throws IOException {
        java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(file));
        try {
            String magic = readPpmToken(in);
            if (!"P6".equals(magic))
                throw new IOException("unexpected PPM header: " + magic);
            int width = Integer.parseInt(readPpmToken(in));
            int height = Integer.parseInt(readPpmToken(in));
            int max = Integer.parseInt(readPpmToken(in));
            if (width <= 0 || height <= 0 || max <= 0)
                throw new IOException("invalid PPM size");
            int[] pixels = new int[width * height];
            byte[] row = new byte[width * 3];
            for (int y = 0; y < height; y++) {
                int read = 0;
                while (read < row.length) {
                    int n = in.read(row, read, row.length - read);
                    if (n < 0)
                        throw new IOException("truncated PPM");
                    read += n;
                }
                for (int x = 0; x < width; x++) {
                    int r = (row[x * 3] & 0xff) * 255 / max;
                    int g = (row[x * 3 + 1] & 0xff) * 255 / max;
                    int b = (row[x * 3 + 2] & 0xff) * 255 / max;
                    pixels[y * width + x] = 0xff000000 | (r << 16) | (g << 8) | b;
                }
            }
            return android.graphics.Bitmap.createBitmap(pixels, width, height,
                    android.graphics.Bitmap.Config.ARGB_8888);
        } finally {
            in.close();
        }
    }

    private String readPpmToken(java.io.InputStream in) throws IOException {
        int c;
        while ((c = in.read()) != -1) {
            if (c == '#') {
                while ((c = in.read()) != -1 && c != '\n' && c != '\r') {
                    // skip comment
                }
            } else if (!Character.isWhitespace((char) c)) {
                break;
            }
        }
        if (c == -1)
            throw new IOException("unexpected end of PPM");
        StringBuilder token = new StringBuilder();
        while (c != -1 && !Character.isWhitespace((char) c)) {
            token.append((char) c);
            c = in.read();
        }
        return token.toString();
    }

    private void pickRemovableMedia(String device, final boolean isCdRom) {
        if (isCdRom && !isCdRomEnabled()) {
            ToastUtils.toastShort(this, getString(R.string.run_menu_cdrom_disabled));
            return;
        }
        if (!LimboSettingsManager.getEnableQmp(this)) {
            ToastUtils.toastShort(this, getString(R.string.run_menu_qmp_required));
            return;
        }
        pendingRemovableDevice = device;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_PICK_REMOVABLE);
    }

    private String resolveLocalPath(Uri uri) {
        try {
            Cursor cursor = getContentResolver().query(uri,
                    new String[]{OpenableColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA},
                    null, null, null);
            if (cursor != null) {
                try {
                    if (cursor.moveToFirst()) {
                        int dataIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATA);
                        if (dataIndex >= 0) {
                            String path = cursor.getString(dataIndex);
                            if (path != null && new File(path).canRead())
                                return path;
                        }
                    }
                } finally {
                    cursor.close();
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String displayNameForUri(Uri uri) {
        try {
            Cursor cursor = getContentResolver().query(uri,
                    new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cursor != null) {
                try {
                    if (cursor.moveToFirst() && !cursor.isNull(0))
                        return cursor.getString(0);
                } finally {
                    cursor.close();
                }
            }
        } catch (Exception ignored) {
        }
        String path = uri.getLastPathSegment();
        return path == null ? "media.img" : path;
    }

    private void importAndChangeRemovable(final String device, final Uri uri) {
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showBusy(this,
                getString(R.string.run_menu_importing_media));
        new Thread(new Runnable() {
            public void run() {
                String path = resolveLocalPath(uri);
                String error = null;
                if (path == null) {
                    try {
                        File dir = new File(getFilesDir(), "removable");
                        if (!dir.exists())
                            dir.mkdirs();
                        String name = displayNameForUri(uri);
                        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
                        File dest = new File(dir, System.currentTimeMillis() + "-" + name);
                        java.io.InputStream is = getContentResolver().openInputStream(uri);
                        java.io.FileOutputStream os = new java.io.FileOutputStream(dest);
                        try {
                            byte[] buffer = new byte[8192];
                            int read;
                            while ((read = is.read(buffer)) > 0)
                                os.write(buffer, 0, read);
                        } finally {
                            is.close();
                            os.close();
                        }
                        path = dest.getAbsolutePath();
                    } catch (Exception ex) {
                        error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                    }
                }
                if (path != null) {
                    try {
                        changeRemovableDevice(device, path);
                        updateRemovablePathForDevice(device, path);
                    } catch (Exception ex) {
                        error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                    }
                }
                final String message = error;
                final boolean readFailed = message != null && !new File(String.valueOf(path)).exists();
                runOnUiThread(new Runnable() {
                    public void run() {
                        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(LimboActivity.this);
                        if (message == null) {
                            ToastUtils.toastShort(LimboActivity.this,
                                    getString(R.string.run_menu_device_changed));

                        } else if (readFailed) {
                            ToastUtils.toastLong(LimboActivity.this,
                                    getString(R.string.run_menu_import_media_failed));
                        } else {
                            ToastUtils.toastLong(LimboActivity.this,
                                    getString(R.string.run_menu_device_change_failed, message));
                        }
                    }
                });
            }
        }).start();
    }

    /**
     * IDE CD-ROMs created without an explicit backend id are exposed by QEMU
     * under a generated name such as ide1-cd0. Resolve that at runtime so the
     * menu does not have to guess the machine's IDE slot.
     */
    private String resolveRemovableDevice(String device) throws Exception {
        if (device == null || !device.toLowerCase().equals("cd0"))
            return device;
        JSONObject reply = QmpClient.execute("query-block", null, 5000);
        JSONArray blocks = reply.optJSONArray("return");
        String fallback = null;
        if (blocks != null) {
            for (int i = 0; i < blocks.length(); i++) {
                JSONObject block = blocks.optJSONObject(i);
                if (block == null || !block.optBoolean("removable"))
                    continue;
                String id = block.optString("device", "");
                if (id.toLowerCase().contains("cd"))
                    return id;
                if (fallback == null)
                    fallback = id;
            }
        }
        return fallback != null ? fallback : device;
    }

    private void changeRemovableDevice(String device, String path) throws Exception {
        String resolved = resolveRemovableDevice(device);
        JSONObject args = new JSONObject();
        args.put("device", resolved);
        args.put("filename", path);
        if (device != null && device.toLowerCase().contains("cd"))
            args.put("format", "raw");
        QmpClient.execute("blockdev-change-medium", args, 15000);
    }

    private void updateRemovablePathForDevice(String device, String path) {
        if (device == null)
            return;
        String id = device.toLowerCase();
        if (id.contains("cd"))
            MachineController.getInstance().updateRemovableDevicePath(MachineProperty.CDROM, path);
        else if (id.equals("floppy0") || id.equals("fda"))
            MachineController.getInstance().updateRemovableDevicePath(MachineProperty.FDA, path);
        else if (id.equals("floppy1") || id.equals("fdb"))
            MachineController.getInstance().updateRemovableDevicePath(MachineProperty.FDB, path);
    }

    private void ejectRemovableDevice(final String device, final boolean closeDialogOnSuccess) {
        if (device != null && device.equals("cd0") && !isCdRomEnabled()) {
            ToastUtils.toastShort(this, getString(R.string.run_menu_cdrom_disabled));
            return;
        }
        if (!LimboSettingsManager.getEnableQmp(this)) {
            ToastUtils.toastShort(this, getString(R.string.run_menu_qmp_required));
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                String error = null;
                try {
                    JSONObject args = new JSONObject();
                    args.put("device", resolveRemovableDevice(device));
                    args.put("force", true);
                    QmpClient.execute("eject", args, 10000);
                } catch (Exception ex) {
                    error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                }
                final String message = error;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (message == null) {
                            ToastUtils.toastShort(LimboActivity.this,
                                    getString(R.string.run_menu_device_ejected));
                            updateRemovablePathForDevice(device, "");

                        } else {
                            ToastUtils.toastLong(LimboActivity.this,
                                    getString(R.string.run_menu_device_eject_failed, message));
                        }
                    }
                });
            }
        }).start();
    }

    private void showOtherRemovableDeviceDialog() {
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showDeviceIdDialog(this,
                getString(R.string.run_menu_media),
                getString(R.string.run_menu_device_id_hint),
                getString(R.string.run_menu_change),
                getString(R.string.run_menu_eject),
                getString(R.string.run_menu_cancel),
                getString(R.string.run_menu_device_id_required),
                new kotlin.jvm.functions.Function1<String, kotlin.Unit>() {
                    @Override public kotlin.Unit invoke(String id) {
                        pickRemovableMedia(id, false);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                new kotlin.jvm.functions.Function1<String, kotlin.Unit>() {
                    @Override public kotlin.Unit invoke(String id) {
                        ejectRemovableDevice(id, true);
                        return kotlin.Unit.INSTANCE;
                    }
                },
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        return kotlin.Unit.INSTANCE;
                    }
                });
    }
    private void confirmDeleteMachine(final String name) {
        if (MachineController.getInstance().isRunning()) {
            String runningName = MachineController.getInstance().getMachineName();
            if (runningName != null && runningName.equals(name)) {
                ToastUtils.toastLong(this, getString(R.string.stopVmBeforeEdit));
                return;
            }
        }
        final int[] holderIdRef = new int[1];
        holderIdRef[0] = composeShowDialog(new com.xiaoyumi.limbo.compose.LimboDialogContent() {
            @Override
            public void Render(androidx.compose.runtime.Composer composer, int changed) {
                com.xiaoyumi.limbo.compose.ComposeDialogsKt.ConfirmDialog(
                    getString(R.string.DeleteVM) + ": " + name,
                    getString(R.string.deleteVMWarning),
                    getString(android.R.string.yes),
                    getString(android.R.string.no),
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            composeDismissDialog(holderIdRef[0]);
                            Machine machine = MachineController.getInstance().getMachineByName(name);
                            if (machine != null)
                                notifyAction(MachineAction.DELETE_VM, machine);
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            composeDismissDialog(holderIdRef[0]);
                            return kotlin.Unit.INSTANCE;
                        }
                    }, composer, 0);
            }
        });
    }

    private void showVncConnectionInfo() {
        final String host = NetworkUtils.getVNCAddress(this);
        final int port = 5900 + Config.defaultVNCPort;
        final String address = host + ":" + port;
        final boolean passEnabled = LimboSettingsManager.getVNCEnablePassword(this);
        String pass = LimboSettingsManager.getVNCPass(this);
        if (pass == null) pass = "";
        final String message = getString(R.string.vncAddress) + ": " + address + "\n\n"
                + getString(R.string.vncPasswordLabel) + ": "
                + (passEnabled && !pass.isEmpty() ? pass : getString(R.string.vncNoPasswordHint))
                + "\n\n" + getString(R.string.vncUnecryptedWarning);
        final int[] holderIdRef = new int[1];
        holderIdRef[0] = composeShowDialog(new com.xiaoyumi.limbo.compose.LimboDialogContent() {
            @Override
            public void Render(androidx.compose.runtime.Composer composer, int changed) {
                com.xiaoyumi.limbo.compose.ComposeDialogsKt.ConfirmDialog(
                    getString(R.string.vncConnectionInfo), message,
                    getString(android.R.string.ok), "",
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            composeDismissDialog(holderIdRef[0]);
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                        @Override public kotlin.Unit invoke() {
                            composeDismissDialog(holderIdRef[0]);
                            return kotlin.Unit.INSTANCE;
                        }
                    }, composer, 0);
            }
        });
    }


    private void editMachine(String name) {
        if (MachineController.getInstance().isRunning()) {
            String runningName = MachineController.getInstance().getMachineName();
            if (runningName != null && runningName.equals(name)) {
                ToastUtils.toastLong(this, getString(R.string.stopVmBeforeEdit));
                return;
            }
        }
        beginEditorForExistingMachine(name);
    }

    private void launchEditorForExistingMachine(String name) {
        beginEditorForExistingMachine(name);
    }

    private void launchEditorForNewMachine(String name) {
        launchEditorForNewMachine(name, "x86_64");
    }

    private void launchEditorForNewMachine(String name, String arch) {
        // Checked before the editor opens: a rejected name must not leave an
        // editor on screen with no machine behind it.
        if (machineNameTaken(name)) {
            com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showSnackbar(
                    this, getString(R.string.VMNameExistsChooseAnother));
            return;
        }
        pendingNewArch = arch;
        beginEditorForNewMachine(name);
    }
    private void promptDeleteMachine() {
        Machine machine = getMachine();
        if (machine == null) {
            ToastUtils.toastShort(this, getString(R.string.NoMachineSelected));
            return;
        }
        confirmDeleteMachine(machine.getName());
    }

    private void startMachineFromHome(final String name) {
        // The display can be closed while the VM keeps running in :qemu, so the
        // decision is "is a VM up at all", not just this process' status flag.
        boolean vmUp = MachineController.getInstance().isRunning()
                || MachineController.isVmProcessUp();
        if (vmUp) {
            String runningName = MachineController.getInstance().getMachineName();
            if (runningName == null)
                runningName = MachineController.getRunningMarkerName();
            if (runningName == null)
                runningName = name;
            if (runningName != null && runningName.equals(name)) {
                Machine machine = MachineController.getInstance().getMachine();
                if (machine != null && machine.getEnableVNC() == 1) {
                    showVncConnectionInfo();
                } else {
                    // re-attach to the running SDL window instead of starting a second VM
                    com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
                    Intent sdl = new Intent(LimboActivity.this, LimboSDLActivity.class);
                    sdl.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(sdl);
                }
            } else {
                ToastUtils.toastLong(this, getString(R.string.onlyOneVm));
            }
            return;
        }
        pendingStartMachine = name;
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showBusy(this,
                getString(R.string.loadingStartingVm));
        // load the machine directly, without going through the hidden legacy spinner
        notifyAction(MachineAction.LOAD_VM, name);
    }

    private void startLoadedMachine() {
        if (!Config.loadNativeLibsEarly && Config.loadNativeLibsMainThread) {
            setupNativeLibs();
        }
        Thread thread = new Thread(new Runnable() {
            public void run() {
                if (!Config.loadNativeLibsEarly && !Config.loadNativeLibsMainThread) {
                    setupNativeLibs();
                }
                onStartButton();
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }
    /**
     * Layered exactly like a plain Compose app: the NavHost pops its own pages,
     * page level BackHandlers (editor, sheets) run before it, and this callback
     * only owns the graph root, where back means "go to the launcher without
     * destroying the task".
     */
    private void setupBackNavigation() {
        rootBackCallback = new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (composeSettingsVisible) {
                    composeCloseSettings();
                } else if (composeEditorVisible) {
                    exitEditor();
                } else {
                    moveTaskToBack(true);
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, rootBackCallback);
    }

    private void updateRootBackCallback() {
        if (rootBackCallback == null)
            return;
        String route = currentRoute();
        rootBackCallback.setEnabled(route == null || ROUTE_HOME.equals(route));
    }
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Keep the system night flag in sync so "follow system" repaints live.
        com.xiaoyumi.limbo.compose.LimboThemeState.INSTANCE.onConfigurationChanged(this);
        if (composeVisible)
            refreshStatusBarAppearance();
    }

    public void onPause() {
        MachineController.stopCrashWatchdog();
        com.xiaoyumi.limbo.compose.ComposeMonitorHost.dismissActive();
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        super.onPause();
    }

    public void onResume() {
        super.onResume();
        MachineController.startCrashWatchdog();
        if (MachineController.consumePendingCrash())
            showQemuCrashDialog();
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (libLoaded)
                    notifyAction(MachineAction.IGNORE_BREAKPOINT_INVALIDATION, LimboSettingsManager.getIgnoreBreakpointInvalidation(LimboActivity.this));
            }
        }, 1000);
    }

    @Override
    public void onMachineStatusChanged(Machine machine, MachineStatus status, Object o) {
        if (status == MachineStatus.Stopped || status == MachineStatus.Running) {
            // Follow the real state instead of a fixed delay: when QEMU reports
            // running / stopped no "starting" overlay may stay on screen.
            com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        }
        switch (status) {
            case SaveFailed:
                LimboActivityCommon.promptPausedErrorVM(this, (String) o, viewListener);
                break;
            case SaveCompleted:
                LimboActivityCommon.promptPausedVM(this, viewListener);
                break;
            default:
                break;
        }
    }

    @Override
    public void onEvent(Machine machine, MachineController.Event event, Object o) {
        switch (event) {
            case MachineCrashed:
                showQemuCrashDialog();
                break;
            case MachineCreateFailed: {
                String message = o instanceof Integer ? getString((int) o)
                        : o instanceof String ? (String) o : null;
                creatingMachine = false;
                machineNameSubmitted = false;
                if (composeEditorVisible && getMachine() == null)
                    exitEditor();
                if (message != null)
                    com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showSnackbar(
                            LimboActivity.this, message);
                break;
            }
            case MachineCreated:
                machineCreated();
                break;
            case MachineLoaded:
                if ((editMode || composeEditorVisible || editorOpening) && !editorExiting
                        && !MachineController.getInstance().isDraftActive()
                        && !MachineController.getInstance().isRunning()) {
                    // MachineLoaded can arrive on the loader thread; the draft touches
                    // the shared machine and the UI, so it must start on the main thread.
                    runOnUiThread(new Runnable() {
                        public void run() {
                            editorOpening = false;
                            MachineController.getInstance().beginDraft();
                            bumpEditorRevision();
                        }
                    });
                } else {
                    editorOpening = false;
                }
                if (pendingStartMachine != null
                        && getMachine() != null
                        && pendingStartMachine.equals(getMachine().getName())) {
                    pendingStartMachine = null;
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                        public void run() {
                            startLoadedMachine();
                        }
                    }, 800);
                }
                break;
            case MachineContinued:
                break;
            case MachinesImported:
                onMachinesImported((ArrayList<Machine>) o);
                break;
            default:
                break;
        }
    }

    private void onMachinesImported(ArrayList<Machine> machines) {
        LimboActivityCommon.promptMachinesImported(this, machines);
    }

    public void notifyFieldChange(MachineProperty property, Object value) {
        if (viewListener != null)
            viewListener.onFieldChange(property, value);
        bumpEditorRevision();
    }

    public void notifyAction(MachineAction action, Object value) {
        if (viewListener != null)
            viewListener.onAction(action, value);
    }

}
