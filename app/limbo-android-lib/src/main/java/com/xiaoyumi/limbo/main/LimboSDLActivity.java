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

import androidx.appcompat.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.SeekBar.OnSeekBarChangeListener;
import android.widget.TextView;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.widget.Toolbar;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.help.Help;
import com.xiaoyumi.limbo.keyboard.KeyboardUtils;
import com.xiaoyumi.limbo.keymapper.KeyMapManager;
import com.xiaoyumi.limbo.log.Logger;
import com.xiaoyumi.limbo.machine.Machine;
import com.xiaoyumi.limbo.machine.MachineAction;
import com.xiaoyumi.limbo.machine.MachineController;
import com.xiaoyumi.limbo.machine.MachineProperty;
import com.xiaoyumi.limbo.screen.ScreenUtils;
import com.xiaoyumi.limbo.toast.ToastUtils;

import org.libsdl.app.SDLActivity;
import org.libsdl.app.SDLAudioManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Our overloaded SDLActivity with compatibility reroutes for the mouse and other extra functionality
 * for better usability. In general SDL is slower than VNC but offers Audio support for QEMU.
 */
public class LimboSDLActivity extends SDLActivity
        implements KeyMapManager.OnSendKeyEventListener, KeyMapManager.OnSendMouseEventListener,
        KeyMapManager.OnUnhandledTouchEventListener, MachineController.OnMachineStatusChangeListener,
        MachineController.OnEventListener {
    public static final int KEYBOARD = 10000;
    private static final String TAG = "LimboSDLActivity";

    public static boolean toggleKeyboardFlag = true;
    public static boolean isResizing = false;
    public static boolean pendingPause;
    public static boolean pendingStop;
    private static boolean machineRunning;

    public static MouseMode mouseMode = MouseMode.Trackpad;
    private final ExecutorService mouseEventsExecutor = Executors.newFixedThreadPool(1);
    private final ExecutorService keyEventsExecutor = Executors.newFixedThreadPool(1);
    private Machine.FileType pendingDriveType;
    public AudioManager am;
    protected int maxVolume;
    // store state
    private AudioTrack audioTrack;
    private AudioRecord mAudioRecord;
    private boolean monitorMode = false;
    private KeyMapManager mKeyMapManager;
    private ViewListener viewListener;
    private boolean quit = false;
    private View mGap;
    private boolean resettingLayout;

    public void showHints() {
        ToastUtils.toastShortTop(this, getString(R.string.PressVolumeDownForRightClick));
    }

    private androidx.compose.runtime.MutableState<Boolean> composeToolbarVisible;
    private androidx.compose.runtime.MutableState<Boolean> composeMenuExpanded;

    public void setupToolBar() {
        Toolbar tb = findViewById(R.id.toolbar);
        if (tb != null) tb.setVisibility(View.GONE);
        composeToolbarVisible = androidx.compose.runtime.SnapshotStateKt.mutableStateOf(
                LimboSettingsManager.getAlwaysShowMenuToolbar(this),
                androidx.compose.runtime.SnapshotStateKt.structuralEqualityPolicy());
        composeMenuExpanded = androidx.compose.runtime.SnapshotStateKt.mutableStateOf(false,
                androidx.compose.runtime.SnapshotStateKt.structuralEqualityPolicy());
        android.widget.FrameLayout barHost = findViewById(R.id.compose_toolbar);
        androidx.compose.ui.platform.ComposeView cv = new androidx.compose.ui.platform.ComposeView(this);
        androidx.lifecycle.ViewTreeLifecycleOwner.set(cv, this);
        androidx.savedstate.ViewTreeSavedStateRegistryOwner.set(cv, this);
        barHost.addView(cv, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        cv.setContent(new kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer, Integer, kotlin.Unit>() {
            @Override
            public kotlin.Unit invoke(androidx.compose.runtime.Composer composer, Integer changed) {
                androidx.compose.material3.ColorScheme colors =
                        com.xiaoyumi.limbo.compose.ComposeThemeKt.limboColorScheme(LimboSDLActivity.this,
                                com.xiaoyumi.limbo.compose.ComposeThemeKt.limboDark(LimboSDLActivity.this));
                com.xiaoyumi.limbo.compose.ComposeSdlKt.SdlTopBar(
                        composeToolbarVisible,
                        buildComposeMenu(),
                        new kotlin.jvm.functions.Function1<Integer, kotlin.Unit>() {
                            @Override public kotlin.Unit invoke(Integer id) {
                                dispatchComposeMenu(id);
                                return kotlin.Unit.INSTANCE;
                            }
                        },
                        new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                            @Override public kotlin.Unit invoke() {
                                onBackPressed();
                                return kotlin.Unit.INSTANCE;
                            }
                        }, colors,
                        new kotlin.jvm.functions.Function1<Integer, kotlin.Unit>() {
                            @Override public kotlin.Unit invoke(Integer source) {
                                setDisplaySource(source == null ? 0 : source);
                                return kotlin.Unit.INSTANCE;
                            }
                        }, composer, 0);
                return kotlin.Unit.INSTANCE;
            }
        });
    }

    /** Compose replacement for the removable drive BottomSheetDialog. */
    public void showComposeDrivesSheet() {
        android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        holder.setClickable(true);
        androidx.compose.ui.platform.ComposeView cv = new androidx.compose.ui.platform.ComposeView(this);
        androidx.lifecycle.ViewTreeLifecycleOwner.set(cv, this);
        androidx.savedstate.ViewTreeSavedStateRegistryOwner.set(cv, this);
        holder.addView(cv, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        ((android.view.ViewGroup) getWindow().getDecorView()).addView(holder,
                new android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        final android.widget.FrameLayout host = holder;
        cv.setContent(new kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer, Integer, kotlin.Unit>() {
            @Override
            public kotlin.Unit invoke(androidx.compose.runtime.Composer composer, Integer changed) {
                androidx.compose.material3.ColorScheme colors =
                        com.xiaoyumi.limbo.compose.ComposeThemeKt.limboColorScheme(LimboSDLActivity.this,
                                com.xiaoyumi.limbo.compose.ComposeThemeKt.limboDark(LimboSDLActivity.this));
                com.xiaoyumi.limbo.compose.ComposeDrivesKt.DrivesSheetHost(
                        LimboSDLActivity.this,
                        new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                            @Override public kotlin.Unit invoke() {
                                android.view.ViewGroup parent = (android.view.ViewGroup) host.getParent();
                                if (parent != null)
                                    parent.removeView(host);
                                return kotlin.Unit.INSTANCE;
                            }
                        }, composer, 0);
                return kotlin.Unit.INSTANCE;
            }
        });
    }

    /** Rows for the drive sheet: one per removable device that is enabled. */
    public java.util.List<ComposeDrive> composeDriveEntries() {
        java.util.List<ComposeDrive> list = new java.util.ArrayList<>();
        Machine m = MachineController.getInstance().getMachine();
        if (m == null)
            return list;
        if (m.isEnableCDROM())
            list.add(buildDriveEntry(getString(R.string.ui_cdrom), R.drawable.ic_cdrom,
                    Machine.FileType.CDROM, m.getCdImagePath()));
        if (m.isEnableFDA())
            list.add(buildDriveEntry(getString(R.string.ui_floppy_a), R.drawable.ic_floppy,
                    Machine.FileType.FDA, m.getFdaImagePath()));
        if (m.isEnableFDB())
            list.add(buildDriveEntry(getString(R.string.ui_floppy_b), R.drawable.ic_floppy,
                    Machine.FileType.FDB, m.getFdbImagePath()));
        if (m.isEnableSD())
            list.add(buildDriveEntry(getString(R.string.ui_sd_card), R.drawable.ic_sdcard,
                    Machine.FileType.SD, m.getSdImagePath()));
        return list;
    }

    private ComposeDrive buildDriveEntry(String label, int icon, Machine.FileType type, String current) {
        java.util.List<String> options = new java.util.ArrayList<>();
        options.add("None");
        options.add(getString(R.string.open));
        for (String path : com.xiaoyumi.limbo.machine.MachineFilePaths.getRecentFilePaths(type)) {
            if (path != null && !options.contains(path))
                options.add(path);
        }
        return new ComposeDrive(label, current, options, type, icon);
    }

    /** Applies a choice made in the Compose drive sheet (None / Open… / recent file). */
    public void composeDriveSelected(String typeName, String choice) {
        Machine.FileType type;
        try {
            type = Machine.FileType.valueOf(typeName);
        } catch (Exception ex) {
            return;
        }
        if ("None".equals(choice)) {
            applyDrivePick(type, "");
        return;
        }
        if (getString(R.string.open).equals(choice)) {
            pendingDriveType = type;
            com.xiaoyumi.limbo.main.LimboFileManager.browse(this, type, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
            return;
        }
        applyDrivePick(type, choice);
    }

    private void applyDrivePick(Machine.FileType type, String file) {
        if (type == null)
            return;
        MachineProperty property;
        switch (type) {
            case CDROM: property = MachineProperty.CDROM; break;
            case FDA: property = MachineProperty.FDA; break;
            case FDB: property = MachineProperty.FDB; break;
            case SD: property = MachineProperty.SD; break;
            default: return;
        }
        if (file == null)
            return;
        if (!file.isEmpty())
            notifyAction(MachineAction.INSERT_FAV, new Object[]{file, type});
        notifyFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{property, file});
    }

    private java.util.List<com.xiaoyumi.limbo.compose.SdlMenuEntry> buildComposeMenu() {
        java.util.List<com.xiaoyumi.limbo.compose.SdlMenuEntry> items = new java.util.ArrayList<>();
        Machine machine = MachineController.getInstance().getMachine();
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemKeyboard, R.drawable.ic_keyboard, getString(R.string.showkbd_label)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemMouse, R.drawable.ic_mouse, getString(R.string.center_mouse)));
        if (machine != null && machine.hasRemovableDevices())
            items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemDrives, R.drawable.ic_drives, getString(R.string.drives)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemDisplay, R.drawable.ic_screen, getString(R.string.display)));
        if (machine != null && machine.getSoundCard() != null)
            items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemVolume, R.drawable.ic_audiocard, getString(R.string.volume)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemHideToolbar, R.drawable.ic_pan, getString(R.string.hide_toolbar)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemKeyboardMapper, R.drawable.ic_keyboard, getString(R.string.toggle_key_mapper)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemSendText, R.drawable.ic_keyboard, getString(R.string.button_send_text)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemSaveState, R.drawable.ic_pause, getString(R.string.save_state)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemDisplaySource, R.drawable.ic_screen, getString(R.string.display_source)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemSnapshots, android.R.drawable.ic_menu_save, getString(R.string.snapshot_menu)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemReset, R.drawable.ic_reset, getString(R.string.reset)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemShutdown, R.drawable.ic_shutdown, getString(R.string.shutdown)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemDisconnet, R.drawable.ic_disconnect, getString(R.string.disconnect)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemViewLog, android.R.drawable.ic_menu_info_details, getString(R.string.view_log)));
        items.add(new com.xiaoyumi.limbo.compose.SdlMenuEntry(R.id.itemHelp, R.drawable.ic_help, getString(R.string.help)));
        return items;
    }

    private void setDisplaySource(int source) {
        try {
            MachineController.getInstance().setDisplaySource(source);
        } catch (Throwable t) {
            Log.w(TAG, "Could not switch display source", t);
        }
    }

    private void dispatchComposeMenu(int itemId) {
        if (itemId == R.id.itemDrives) {
            if (MachineController.getInstance().getMachine().hasRemovableDevices()) {
                showComposeDrivesSheet();
            } else {
                ToastUtils.toastShort(this, getString(R.string.NoRemovableDevicesAttached));
            }
        } else if (itemId == R.id.itemReset) {
            LimboActivityCommon.resetVM(this, viewListener);
        } else if (itemId == R.id.itemShutdown) {
            KeyboardUtils.hideKeyboard(this, mSurface);
            LimboActivityCommon.promptStopVM(this, viewListener);
        } else if (itemId == R.id.itemDisconnet) {
            Class<?> client = Config.getClientClass(this);
            if (client != null) {
                Intent home = new Intent(this, client);
                home.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(home);
            }
        } else if (itemId == R.id.itemMouse) {
            promptMouseMode();
        } else if (itemId == R.id.itemKeyboard) {
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override public void run() {
                    toggleKeyboardFlag = KeyboardUtils.showKeyboard(LimboSDLActivity.this, toggleKeyboardFlag, mSurface);
                }
            }, 500);
        } else if (itemId == R.id.itemVolume) {
            promptVolume();
        } else if (itemId == R.id.itemSaveState) {
            LimboActivityCommon.promptPause(this, viewListener);
        } else if (itemId == R.id.itemHelp) {
            Help.showHelp(this);
        } else if (itemId == R.id.itemHideToolbar) {
            hideToolbar();
        } else if (itemId == R.id.itemDisplay) {
            promptSDLDisplay();
        } else if (itemId == R.id.itemViewLog) {
            Logger.viewLimboLog(this);
        } else if (itemId == R.id.itemKeyboardMapper) {
            toggleKeyMapper();
        } else if (itemId == R.id.itemSendText) {
            promptSendText();
        } else if (itemId == R.id.itemSnapshots) {
            KeyboardUtils.hideKeyboard(this, mSurface);
            com.xiaoyumi.limbo.compose.ComposeSnapshotHost.show(this);
        }
    }

    public void showComposeToolbar(boolean show) {
        if (composeToolbarVisible != null)
            composeToolbarVisible.setValue(show);
    }


    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == Config.OPEN_IMAGE_FILE_REQUEST_CODE || requestCode == Config.OPEN_IMAGE_FILE_ASF_REQUEST_CODE) {
            Machine.FileType type;
            String file;
            if (requestCode == Config.OPEN_IMAGE_FILE_ASF_REQUEST_CODE) {
                type = pendingDriveType;
                file = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                type = FileUtils.getFileTypeFromIntent(this, data);
                file = FileUtils.getFilePathFromIntent(this, data);
            }
            applyDrivePick(type, file);
        } else if (requestCode == Config.OPEN_LOG_FILE_DIR_REQUEST_CODE || requestCode == Config.OPEN_LOG_FILE_DIR_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_LOG_FILE_DIR_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                file = FileUtils.getDirPathFromIntent(this, data);
            }
            if (file != null) {
                FileUtils.saveLogToFile(this, file);
            }
        }
    }

    public synchronized void sendKeys(int [] codes) {
        sendKeys(codes, Config.keyDelay);
    }

    public synchronized void sendKeys(int [] codes, int delay) {
        for(int code : codes)
            sendKeyEvent(null, code, true, delay);
        for(int code : codes)
            sendKeyEvent(null, code, false, delay);
    }

    public synchronized void sendCtrlAlt(int code) {
        sendKeys(new int[]{KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_ALT_LEFT,
            code}, 100);
    }

    public synchronized void sendCtrlAltShift(int code) {
        sendKeys(new int[]{KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_ALT_LEFT,
                KeyEvent.KEYCODE_SHIFT_LEFT, code}, 100);
    }

    public void onDestroy() {
        mNextNativeState = NativeState.PAUSED;
        mIsResumedCalled = false;

        if (SDLActivity.mBrokenLibraries) {
            return;
        }

        SDLActivity.handleNativeState();
        SDLActivity.mSuspendOnly = true;
        removeListeners();
        quit = true;
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        super.onDestroy();
    }

    private void removeListeners() {
        MachineController.getInstance().removeOnStatusChangeListener(this);
        mKeyMapManager.setOnSendKeyEventListener(this);
        mKeyMapManager.setOnSendMouseEventListener(this);
        mKeyMapManager.setOnUnhandledTouchEventListener(this);
        setViewListener(null);
    }

    @Override
    public boolean onOptionsItemSelected(final MenuItem item) {
        super.onOptionsItemSelected(item);
        if (item.getItemId() == R.id.itemDrives) {
            // Show up removable devices dialog
            if (MachineController.getInstance().getMachine().hasRemovableDevices()) {
                showComposeDrivesSheet();
            } else {
                ToastUtils.toastShort(this, getString(R.string.NoRemovableDevicesAttached));
            }
        } else if (item.getItemId() == R.id.itemReset) {
            LimboActivityCommon.resetVM(this, viewListener);
        } else if (item.getItemId() == R.id.itemShutdown) {
            KeyboardUtils.hideKeyboard(this, mSurface);
            LimboActivityCommon.promptStopVM(this, viewListener);
        } else if (item.getItemId() == R.id.itemDisconnet) {
            // keep this SDL window alive: bring the home screen to the front instead of
            // destroying the activity, so the user can come back to the running display
            Class<?> client = Config.getClientClass(this);
            if (client != null) {
                Intent home = new Intent(this, client);
                home.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(home);
            }
        } else if (item.getItemId() == R.id.itemMouse) {
            promptMouseMode();
        } else if (item.getItemId() == KEYBOARD || item.getItemId() == R.id.itemKeyboard) {
            //XXX: need to delay to work properly
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    toggleKeyboardFlag = KeyboardUtils.showKeyboard(LimboSDLActivity.this, toggleKeyboardFlag, mSurface);
                }
            }, 500);
        } else if (item.getItemId() == R.id.itemMonitor) {
            if (monitorMode) {
                showVMDisplay();
            } else {
                showMonitor();
            }
        } else if (item.getItemId() == R.id.itemVolume) {
            promptVolume();
        } else if (item.getItemId() == R.id.itemSaveState) {
            LimboActivityCommon.promptPause(this, viewListener);
        } else if (item.getItemId() == R.id.itemCtrlAltDel) {
            sendCtrlAltDel();
        } else if (item.getItemId() == R.id.itemHelp) {
            Help.showHelp(this);
        } else if (item.getItemId() == R.id.itemHideToolbar) {
            hideToolbar();
        } else if (item.getItemId() == R.id.itemDisplay) {
            promptSDLDisplay();
        } else if (item.getItemId() == R.id.itemViewLog) {
            Logger.viewLimboLog(this);
        } else if (item.getItemId() == R.id.itemKeyboardMapper) {
            toggleKeyMapper();
        } else if (item.getItemId() == R.id.itemSendText) {
            promptSendText();
        } else if (item.getItemId() == R.id.itemSnapshots) {
            KeyboardUtils.hideKeyboard(this, mSurface);
            com.xiaoyumi.limbo.compose.ComposeSnapshotHost.show(this);
        }

        invalidateOptionsMenu();
        return true;
    }

    private void promptSendText() {
        String initialTmp = "";
        ClipboardManager clipboardManager = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        ClipData clipData = clipboardManager.getPrimaryClip();
        if (clipData != null && clipData.getItemCount() > 0)
            initialTmp = String.valueOf(clipData.getItemAt(0).getText());
        final String initial = initialTmp;
        final android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        holder.setClickable(true);
        final androidx.compose.ui.platform.ComposeView cv = new androidx.compose.ui.platform.ComposeView(this);
        androidx.lifecycle.ViewTreeLifecycleOwner.set(cv, this);
        androidx.savedstate.ViewTreeSavedStateRegistryOwner.set(cv, this);
        holder.addView(cv);
        getWindow().addContentView(holder, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        final kotlin.jvm.functions.Function0<kotlin.Unit> dismiss = new kotlin.jvm.functions.Function0<kotlin.Unit>() {
            @Override public kotlin.Unit invoke() {
                ((android.view.ViewGroup) holder.getParent()).removeView(holder);
                return kotlin.Unit.INSTANCE;
            }
        };
        cv.setContent(new kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer, Integer, kotlin.Unit>() {
            @Override public kotlin.Unit invoke(androidx.compose.runtime.Composer composer, Integer c) {
                com.xiaoyumi.limbo.compose.ComposeDialogsKt.TextInputDialog(
                    getString(R.string.SendText), initial, "",
                    getString(R.string.Send), getString(R.string.Cancel),
                    false, "",
                    new kotlin.jvm.functions.Function1<String, kotlin.Unit>() {
                        @Override public kotlin.Unit invoke(String text) {
                            dismiss.invoke();
                            sendText(text);
                            return kotlin.Unit.INSTANCE;
                        }
                    }, dismiss, composer, 0);
                return kotlin.Unit.INSTANCE;
            }
        });
    }


    public void hideToolbar() {
        showComposeToolbar(false);
    }


    private void promptMouseMode() {
        final java.util.List<String> items = java.util.Arrays.asList(
                getString(R.string.TrackpadDescr), getString(R.string.TouchScreen),
                getString(R.string.ExternalMouseDescr));
        final android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        holder.setClickable(true);
        final androidx.compose.ui.platform.ComposeView cv = new androidx.compose.ui.platform.ComposeView(this);
        androidx.lifecycle.ViewTreeLifecycleOwner.set(cv, this);
        androidx.savedstate.ViewTreeSavedStateRegistryOwner.set(cv, this);
        holder.addView(cv);
        getWindow().addContentView(holder, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        cv.setContent(new kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer, Integer, kotlin.Unit>() {
            @Override public kotlin.Unit invoke(androidx.compose.runtime.Composer composer, Integer c) {
                // Without a Material theme the rows fall back to Compose's debug
                // indication, a flat grey overlay; the theme supplies the ripple.
                com.xiaoyumi.limbo.compose.ComposeThemeKt.LimboTheme(
                    new kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer, Integer, kotlin.Unit>() {
                        @Override public kotlin.Unit invoke(androidx.compose.runtime.Composer inner, Integer changed) {
                            com.xiaoyumi.limbo.compose.ComposeDialogsKt.ChoiceDialog(
                                getString(R.string.Mouse), items,
                                mouseMode == MouseMode.Trackpad ? 0 : 1,
                                new kotlin.jvm.functions.Function1<Integer, kotlin.Unit>() {
                                    @Override public kotlin.Unit invoke(Integer i) {
                                        ((android.view.ViewGroup) holder.getParent()).removeView(holder);
                                        if (i == 0) setTrackpadMode();
                                        else promptAbsoluteDevice(i == 2);
                                        return kotlin.Unit.INSTANCE;
                                    }
                                },
                                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                                    @Override public kotlin.Unit invoke() {
                                        ((android.view.ViewGroup) holder.getParent()).removeView(holder);
                                        return kotlin.Unit.INSTANCE;
                                    }
                                }, inner, 0);
                            return kotlin.Unit.INSTANCE;
                        }
                    }, composer, 0);
                return kotlin.Unit.INSTANCE;
            }
        });
    }


    protected void setTrackpadMode() {
        try {
            ScreenUtils.updateOrientation(this, -1);
            mouseMode = MouseMode.Trackpad;
            invalidateOptionsMenu();
            ((LimboSDLSurface) mSurface).refreshSurfaceView();
        } catch (Exception ex) {
            if (Config.debug)
                ex.printStackTrace();
        }

    }

    private void promptAbsoluteDevice(final boolean externalMouse) {
        String instructions = getString(R.string.absolutePointerInstructions);
        if (externalMouse)
            instructions += "\n" + getString(R.string.externalMouseInstructions);
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.showPointerMode(this,
                getString(R.string.desktopMode),
                instructions,
                getString(R.string.Ok),
                getString(R.string.Cancel),
                new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                    @Override public kotlin.Unit invoke() {
                        // we handle external mouse at all times
                        if (!externalMouse)
                            setTouchScreenMode();
                        return kotlin.Unit.INSTANCE;
                    }
                });
    }

    protected void setTouchScreenMode() {
        try {
            mouseMode = MouseMode.TOUCHSCREEN;
            invalidateOptionsMenu();
            ((LimboSDLSurface) mSurface).refreshSurfaceView();
        } catch (Exception ex) {
            if (Config.debug)
                ex.printStackTrace();
        }
    }

    private void sendCtrlAltDel() {
        sendCtrlAlt(KeyEvent.KEYCODE_FORWARD_DEL);
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.clear();
        getMenuInflater().inflate(R.menu.sdlactivitymenu, menu);

        int maxMenuItemsShown = 4;
        int actionShow = MenuItem.SHOW_AS_ACTION_IF_ROOM;
        if (ScreenUtils.isLandscapeOrientation(this)) {
            maxMenuItemsShown = 6;
            actionShow = MenuItem.SHOW_AS_ACTION_ALWAYS;
        }

        // Remove Monitor console for SDL2 it creates 2 SDL windows and SDL for
        // android supports only 1
        menu.removeItem(menu.findItem(R.id.itemMonitor).getItemId());

        // Remove scaling for now
        menu.removeItem(menu.findItem(R.id.itemScaling).getItemId());

        // Remove external mouse for now
        menu.removeItem(menu.findItem(R.id.itemExternalMouse).getItemId());

        menu.removeItem(menu.findItem(R.id.itemCtrlAltDel).getItemId());
        menu.removeItem(menu.findItem(R.id.itemCtrlC).getItemId());

        if (MachineController.getInstance().getMachine().getSoundCard() == null) {
            menu.removeItem(menu.findItem(R.id.itemVolume).getItemId());
            maxMenuItemsShown--;
        }

        for (int i = 0; i < menu.size() && i < maxMenuItemsShown; i++) {
            menu.getItem(i).setShowAsAction(actionShow);
        }
        return true;
    }

    private void showMonitor() {
        new Thread(new Runnable() {
            public void run() {
                monitorMode = true;
                //TODO: enable qemu monitor if and when libSDL for Android allows
                // multiple windows
                sendCtrlAlt(KeyEvent.KEYCODE_2);
            }
        }).start();

    }

    private void showVMDisplay() {
        monitorMode = false;
        sendCtrlAlt(KeyEvent.KEYCODE_1);
    }

    // FIXME: We need this to able to catch complex characters strings like
    // grave and send it as text
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_MULTIPLE && event.getKeyCode() == KeyEvent.KEYCODE_UNKNOWN) {
            sendText(event.getCharacters());
            return true;
        } else if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_DOWN) {
            onBackPressed();
            return true;
        }
        if (event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN) {
            // We emulate right click with volume down
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                sendRightClick();
            }
            return true;
        } else if (event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP) {
            // We emulate middle click with volume up
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                sendMiddleClick();
            }
            return true;
        } else {
            return super.dispatchKeyEvent(event);
        }
    }

    private void sendText(String string) {
        KeyCharacterMap keyCharacterMap = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD);
        KeyEvent[] keyEvents = keyCharacterMap.getEvents(string.toCharArray());
        if (keyEvents == null)
            return;
        for (KeyEvent keyEvent : keyEvents) {
            if (keyEvent.getAction() == KeyEvent.ACTION_DOWN) {
                sendKeyEvent(null, keyEvent.getKeyCode(), true);
            } else if (keyEvent.getAction() == KeyEvent.ACTION_UP) {
                sendKeyEvent(null, keyEvent.getKeyCode(), false, 10);
            }
        }
    }

        @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.xiaoyumi.limbo.main.LocaleHelper.wrap(base));
    }

protected void onCreate(Bundle savedInstanceState) {
        // SDL lives in the ":qemu" process together with the emulator. The main
        // process only hands over the machine name, so make sure the controller
        // here has the machine loaded before the SDL main thread asks for it.
        try {
            if (MachineController.getInstance().getMachine() == null && getIntent() != null) {
                String name = getIntent().getStringExtra(Config.EXTRA_MACHINE_NAME);
                if (name != null) {
                    MachineController.getInstance().loadMachineByName(name);
                    // Mark this process as "has a VM" right away: if it dies before
                    // the service starts, the launcher still reports the crash.
                    MachineController.writeRunningMarker(name);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not preload machine in qemu process", t);
        }
        // System back is handled by the dispatcher on modern Android; without a
        // callback the platform would finish this Activity and drop the whole task.
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        toggleToolbarOnBack();
                    }
                });
        // If the shared native stack is unavailable the emulator would abort deep
        // inside QEMU. Bail out early with a readable message instead; the launcher
        // process then reports it through the crash dialog.
        if (!com.xiaoyumi.limbo.main.NativeLibs.areLoaded()) {
            String why = com.xiaoyumi.limbo.main.NativeLibs.getLastError();
            Log.e(TAG, "Native libraries not loaded: " + why);
            ToastUtils.toastLong(this, getString(R.string.qemuNativeLoadFailed,
                    why == null ? "unknown" : why));
            finish();
            return;
        }
        setupScreen();
        saveAudioState();
        super.onCreate(savedInstanceState);
        mSingleton = this;
        restoreAudioState();
        setupWidgets();
        setupListeners();
        setupToolBar();
        showHints();
        ScreenUtils.updateOrientation(this, -1);
        checkPendingActions();
        setupUserInterface();
        setupAudio();
    }

    private void setupUserInterface() {
        Config.keyDelay = LimboSettingsManager.getKeyPressDelay(this);
        Config.mouseButtonDelay = LimboSettingsManager.getMouseButtonDelay(this);
    }

    private void setupScreen() {
        if (LimboSettingsManager.getFullscreen(this)) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
        PowerManager pm = (PowerManager) getApplicationContext().getSystemService(Context.POWER_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if(pm.isSustainedPerformanceModeSupported())
                getWindow().setSustainedPerformanceMode(true);
        }
    }

    private void setupListeners() {
        MachineController.getInstance().addOnStatusChangeListener(this);
        MachineController.getInstance().addOnEventListener(this);
        setViewListener(LimboApplication.getViewListener());
    }

    public void setViewListener(ViewListener viewListener) {
        this.viewListener = viewListener;
    }

    private void saveAudioState() {
        audioTrack = SDLAudioManager.mAudioTrack;
        mAudioRecord = SDLAudioManager.mAudioRecord;
    }

    private void restoreAudioState() {
        SDLAudioManager.mAudioTrack = audioTrack;
        SDLAudioManager.mAudioRecord = mAudioRecord;
    }

    private void setupWidgets() {
        mSurface = new LimboSDLSurface(this, this);

        setContentView(R.layout.limbo_sdl);
        mLayout = (RelativeLayout) findViewById(R.id.sdl_layout);

        setupKeyMapManager();
        RelativeLayout mLayout = (RelativeLayout) findViewById(R.id.sdl);
        mLayout.addView(mSurface, new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.MATCH_PARENT,
                RelativeLayout.LayoutParams.MATCH_PARENT));

        mGap = (View) findViewById(R.id.gap);
        updateLayout(getResources().getConfiguration().orientation);

    }

    private void setupKeyMapManager() {
        try {
            int size = LimboSettingsManager.getKeyMapperSize(this);
            mKeyMapManager = new KeyMapManager(this, mSurface, size, 2 * size);
            mKeyMapManager.setOnSendKeyEventListener(this);
            mKeyMapManager.setOnSendMouseEventListener(this);
            mKeyMapManager.setOnUnhandledTouchEventListener(this);
        } catch (Exception e) {
            e.printStackTrace();
            ToastUtils.toastShort(this, e.getMessage());
        }

    }

    private void toggleKeyMapper() {
        KeyboardUtils.hideKeyboard(LimboSDLActivity.this, mSurface);
        boolean shown = mKeyMapManager.toggleKeyMapper();
        if (shown) {
            //XXX: force portrait when key mapper is on edit mode
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            toggleKeyboardFlag = KeyboardUtils.showKeyboard(LimboSDLActivity.this, false, mSurface);
        }
    }

    protected void onPause() {
        com.xiaoyumi.limbo.compose.ComposeMonitorHost.dismissActive();
        if (MachineController.getInstance().isRunning())
            notifyAction(MachineAction.UPDATE_NOTIFICATION,
                    getString(R.string.VMSuspended));
        super.onPause();
    }

    public void promptVolume() {
        if (am == null) return;
        final int current = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        final int max = maxVolume;
        final android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        holder.setClickable(true);
        final androidx.compose.ui.platform.ComposeView cv = new androidx.compose.ui.platform.ComposeView(this);
        androidx.lifecycle.ViewTreeLifecycleOwner.set(cv, this);
        androidx.savedstate.ViewTreeSavedStateRegistryOwner.set(cv, this);
        holder.addView(cv);
        getWindow().addContentView(holder, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        final kotlin.jvm.functions.Function0<kotlin.Unit> dismiss = new kotlin.jvm.functions.Function0<kotlin.Unit>() {
            @Override public kotlin.Unit invoke() {
                ((android.view.ViewGroup) holder.getParent()).removeView(holder);
                return kotlin.Unit.INSTANCE;
            }
        };
        cv.setContent(new kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer, Integer, kotlin.Unit>() {
            @Override public kotlin.Unit invoke(androidx.compose.runtime.Composer composer, Integer c) {
                com.xiaoyumi.limbo.compose.ComposeSdlKt.VolumeDialog(max, current,
                    new kotlin.jvm.functions.Function1<Integer, kotlin.Unit>() {
                        @Override public kotlin.Unit invoke(Integer v) {
                            setVolume(v);
                            return kotlin.Unit.INSTANCE;
                        }
                    }, dismiss, composer, 0);
                return kotlin.Unit.INSTANCE;
            }
        });
    }


    public LinearLayout createVolumePanel() {
        LinearLayout layout = new LinearLayout(this);
        layout.setPadding(20, 20, 20, 20);
        LinearLayout.LayoutParams volparams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT);
        SeekBar vol = new SeekBar(this);
        int volume;
        vol.setMax(maxVolume);
        volume = getCurrentVolume();
        vol.setProgress(volume);
        vol.setLayoutParams(volparams);
        ((SeekBar) vol).setOnSeekBarChangeListener(new OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int progress, boolean touch) {
                setVolume(progress);
            }

            public void onStartTrackingTouch(SeekBar arg0) {
            }

            public void onStopTrackingTouch(SeekBar arg0) {
            }
        });
        layout.addView(vol);
        return layout;
    }

    protected void onResume() {
        if (MachineController.getInstance().isRunning())
            notifyAction(MachineAction.UPDATE_NOTIFICATION,
                    getString(R.string.VMRunning));
        super.onResume();
        if (mSurface instanceof LimboSDLSurface) {
            ((LimboSDLSurface) mSurface).refreshSurfaceView();
        }
    }

    public void loadLibraries() {
        //XXX: Do not remove we need this to prevent loading libraries from SDL so
        // we handle libraries for specific architectures later
    }

    @Override
    public void onSendKeyEvent(int keyCode, boolean down) {
        sendKeyEvent(null, keyCode, down);
    }

    @Override
    public void onSendMouseEvent(int button, boolean down) {
        // events from key mapper should be finger tool type with a delay
        sendMouseEvent(button, down ? 0 : 1, MotionEvent.TOOL_TYPE_FINGER, 0, 0);
    }

    @Override
    public void OnUnhandledTouchEvent(MotionEvent event) {
        if (isRelativeMode(event.getToolType(0)))
            processTrackPadEvents(event);
        else
            ((LimboSDLSurface) mSurface).onTouchProcess(mSurface, event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        processTrackPadEvents(event);
        return true;
    }

    /**
     * For Virtual Trackpad we need relative coordinates so we capture the events from the
     * activity since we want to use the whole area for touch gestures therefore this should be
     * called from within the activity onTouchEvent callbacks
     *
     * @param event MotionEvent to be processed
     */
    public void processTrackPadEvents(MotionEvent event) {
        if (mouseMode == MouseMode.TOUCHSCREEN)
            return;
        ((LimboSDLSurface) mSurface).onTouchProcess(mSurface, event);
    }

    private void checkPendingActions() {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (pendingStop) {
                    pendingStop = false;
                    LimboActivityCommon.promptStopVM(LimboSDLActivity.this, viewListener);
                } else if (pendingPause) {
                    pendingPause = false;
                    LimboActivityCommon.promptPause(LimboSDLActivity.this, viewListener);
                }
            }
        }, 1000);

        if (!MachineController.getInstance().isPaused()) {
            machineRunning = true;
        }

        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (MachineController.getInstance().isPaused())
                    notifyAction(MachineAction.CONTINUE_VM, 0);
            }
        }, 5000);
    }

    public void onBackPressed() {
        toggleToolbarOnBack();
    }

    /**
     * Inside the VM display the back key only shows or hides the toolbar; leaving
     * the screen is what the toolbar's own entry points do.
     */
    private void toggleToolbarOnBack() {
        if (mKeyMapManager != null && mKeyMapManager.isEditMode()) {
            toggleKeyMapper();
            return;
        }
        KeyboardUtils.hideKeyboard(this, mSurface);
        if (composeToolbarVisible != null)
            composeToolbarVisible.setValue(!composeToolbarVisible.getValue());
    }


    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        invalidateOptionsMenu();
        updateLayout(newConfig.orientation);
        if (mSurface instanceof LimboSDLSurface) {
            ((LimboSDLSurface) mSurface).refreshSurfaceView();
        }
    }

    public void updateLayout(int orientation) {
        // The guest surface always gets the whole area between the toolbar and the system bars;
        // QEMU letterboxes the guest itself, so no extra gap is needed in portrait.
        mGap.setVisibility(View.GONE);
    }

    public void promptSDLDisplay() {
        final int defRate = getCurrentSDLRefreshRate(false);
        final int idleRate = getCurrentSDLRefreshRate(true);
        final android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        holder.setClickable(true);
        final androidx.compose.ui.platform.ComposeView cv = new androidx.compose.ui.platform.ComposeView(this);
        androidx.lifecycle.ViewTreeLifecycleOwner.set(cv, this);
        androidx.savedstate.ViewTreeSavedStateRegistryOwner.set(cv, this);
        holder.addView(cv);
        getWindow().addContentView(holder, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        final kotlin.jvm.functions.Function0<kotlin.Unit> dismiss = new kotlin.jvm.functions.Function0<kotlin.Unit>() {
            @Override public kotlin.Unit invoke() {
                ((android.view.ViewGroup) holder.getParent()).removeView(holder);
                return kotlin.Unit.INSTANCE;
            }
        };
        cv.setContent(new kotlin.jvm.functions.Function2<androidx.compose.runtime.Composer, Integer, kotlin.Unit>() {
            @Override public kotlin.Unit invoke(androidx.compose.runtime.Composer composer, Integer c) {
                com.xiaoyumi.limbo.compose.ComposeSdlKt.DisplayDialog(defRate, idleRate, Config.MAX_DISPLAY_REFRESH_RATE,
                    new kotlin.jvm.functions.Function1<Integer, kotlin.Unit>() {
                        @Override public kotlin.Unit invoke(Integer v) {
                            // v is Hz; qemu wants the interval in ms. Clamp first so
                            // dragging to 0 Hz can never divide by zero.
                            int hz = Math.max(1, v == null ? 1 : v);
                            int ms = Math.max(Config.MIN_DISPLAY_REFRESH_MS, 1000 / hz);
                            notifyAction(MachineAction.SET_SDL_REFRESH_RATE, new Object[]{ms, false});
                            return kotlin.Unit.INSTANCE;
                        }
                    },
                    new kotlin.jvm.functions.Function1<Integer, kotlin.Unit>() {
                        @Override public kotlin.Unit invoke(Integer v) {
                            // v is Hz; qemu wants the interval in ms. Clamp first so
                            // dragging to 0 Hz can never divide by zero.
                            int hz = Math.max(1, v == null ? 1 : v);
                            int ms = Math.max(Config.MIN_DISPLAY_REFRESH_MS, 1000 / hz);
                            notifyAction(MachineAction.SET_SDL_REFRESH_RATE, new Object[]{ms, true});
                            return kotlin.Unit.INSTANCE;
                        }
                    }, dismiss, composer, 0);
                return kotlin.Unit.INSTANCE;
            }
        });
    }


    public LinearLayout createSDLDisplayPanel() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(20, 20, 20, 20);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        int currRateDefault = getCurrentSDLRefreshRate(false);
        final TextView valueDefault = new TextView(this);
        String msg = getString(R.string.DefaultRefreshRate) + ": " + currRateDefault + " Hz";
        valueDefault.setText(msg);
        valueDefault.setPadding(10, 10, 10, 10);
        valueDefault.setLayoutParams(params);
        SeekBar rateDefault = new SeekBar(this);
        rateDefault.setMax(Config.MAX_DISPLAY_REFRESH_RATE);
        rateDefault.setProgress(currRateDefault);
        rateDefault.setLayoutParams(params);
        rateDefault.setOnSeekBarChangeListener(new OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int progress, boolean touch) {
                String message = getString(R.string.DefaultRefreshRate) + ": " + (progress + 1) + " " + "Hz";
                valueDefault.setText(message);
            }

            public void onStartTrackingTouch(SeekBar arg0) {
            }

            public void onStopTrackingTouch(SeekBar arg0) {
                int progress = Math.max(1, arg0.getProgress() + 1);
                int refreshMs = Math.max(Config.MIN_DISPLAY_REFRESH_MS, 1000 / progress);
                notifyAction(MachineAction.SET_SDL_REFRESH_RATE, new Object[] {refreshMs, false});
            }
        });

        int currRateIdle = getCurrentSDLRefreshRate(true);
        final TextView valueIdle = new TextView(this);
        String msgIdle = getString(R.string.IdleRefreshRate) + ": " + currRateIdle + " Hz";
        valueIdle.setText(msgIdle);
        valueIdle.setLayoutParams(params);
        valueIdle.setPadding(10, 10, 10, 10);
        SeekBar rateIdle = new SeekBar(this);
        rateIdle.setMax(Config.MAX_DISPLAY_REFRESH_RATE);
        rateIdle.setProgress(currRateIdle);
        rateIdle.setLayoutParams(params);
        rateIdle.setOnSeekBarChangeListener(new OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int progress, boolean touch) {
                String message = getString(R.string.IdleRefreshRate) + ": " + (progress + 1) + " " + "Hz";
                valueIdle.setText(message);
            }

            public void onStartTrackingTouch(SeekBar arg0) {
            }

            public void onStopTrackingTouch(SeekBar arg0) {
                int progress = Math.max(1, arg0.getProgress() + 1);
                int refreshMs = Math.max(Config.MIN_DISPLAY_REFRESH_MS, 1000 / progress);
                notifyAction(MachineAction.SET_SDL_REFRESH_RATE, new Object[] {refreshMs, true});
            }
        });

        layout.addView(valueDefault);
        layout.addView(rateDefault);
        layout.addView(valueIdle);
        layout.addView(rateIdle);

        return layout;
    }

    public int getCurrentSDLRefreshRate(boolean idle) {
        int ms = MachineController.getInstance().getSdlRefreshRate(idle);
        if (ms <= 0)
            ms = idle ? LimboSettingsManager.SDL_REFRESH_MS_IDLE : LimboSettingsManager.SDL_REFRESH_MS_DEFAULT;
        int hz = 1000 / Math.max(Config.MIN_DISPLAY_REFRESH_MS, ms);
        return Math.max(1, Math.min(Config.MAX_DISPLAY_REFRESH_RATE, hz));
    }

    //    private static Thread limboSDLThread = null;
    @Override
    protected synchronized void runSDLMain() {
        // if the VM is already running (e.g. the user disconnected the display and came back)
        // do not start a second QEMU instance, just re-attach to the existing SDL window
        if (!MachineController.getInstance().isRunning())
            notifyAction(MachineAction.START_VM, null);
        //XXX: we hold the thread because SDLActivity will exit
        while (!quit) {
            try {
                wait();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        Log.d(TAG, "SDLThread exited");
    }

    /**
     * Notifies when the machine resolution changes. This is called from SDL compat extensions
     * see folder jni/compat/sdl-extensions
     *
     * @param width  Width
     * @param height Height
     */
    public void resolutionChanged(int width, int height) {
        if (mSurface == null || LimboSDLActivity.isResizing) {
            return;
        }
        Log.d(TAG, "VM resolution changed to " + width + "x" + height);
        ((LimboSDLSurface) mSurface).refreshSurfaceView();
    }

    protected void setupAudio() {
        notifyAction(MachineAction.ENABLE_AAUDIO, LimboSettingsManager.getEnableAaudio(this)?1:0);
        if (am == null) {
            am = (AudioManager) mSingleton.getSystemService(Context.AUDIO_SERVICE);
            maxVolume = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        }
    }

    public void setVolume(int volume) {
        if (am != null)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0);
    }

    protected int getCurrentVolume() {
        int volumeTmp = 0;
        if (am != null)
            volumeTmp = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        return volumeTmp;
    }

    //XXX: We want to suspend only when app is calling onPause()
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {

    }

    public void sendRightClick() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                // we use a finger tool type to add the delay
                sendMouseEvent(Config.SDL_MOUSE_RIGHT, MotionEvent.ACTION_DOWN, MotionEvent.TOOL_TYPE_FINGER, 0, 0);
                sendMouseEvent(Config.SDL_MOUSE_RIGHT, MotionEvent.ACTION_UP, MotionEvent.TOOL_TYPE_FINGER, 0, 0);
            }
        });
        t.start();
    }


    public void sendMiddleClick() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                // we use a finger tool type to add the delay
                sendMouseEvent(Config.SDL_MOUSE_MIDDLE, MotionEvent.ACTION_DOWN, MotionEvent.TOOL_TYPE_FINGER, 0, 0);
                sendMouseEvent(Config.SDL_MOUSE_MIDDLE, MotionEvent.ACTION_UP, MotionEvent.TOOL_TYPE_FINGER, 0, 0);
            }
        });
        t.start();
    }

    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        return false;
    }

    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!processKey(keyCode, event))
            return super.onKeyDown(keyCode, event);
        return true;
    }

    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (!processKey(keyCode, event))
            return super.onKeyUp(keyCode, event);
        return true;
    }

    public boolean processKey(int keyCode, KeyEvent event) {
        if ((keyCode == KeyEvent.KEYCODE_BACK) || (keyCode == KeyEvent.KEYCODE_FORWARD)) {
            // dismiss android back and forward keys
            return true;
        } else if (event.getKeyCode() == KeyEvent.KEYCODE_MENU) {
            return false;
        } else if (event.getAction() == KeyEvent.ACTION_DOWN) {
            sendKey(event, keyCode, event.getAction(), true);
            return true;
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            sendKey(event, keyCode, event.getAction(), false);
            return true;
        } else {
            return false;
        }
    }

    private synchronized void sendKey(final KeyEvent event, final int keyCode, final int action,
                                      final boolean down) {
        if (!handleMissingKeys(keyCode, action)) {
            sendKeyEvent(event, keyCode, down);
        }
    }

    // Handles key codes missing in sdl2-keymap.h
    // This function will create them with a Shift Modifier
    private boolean handleMissingKeys(int keyCode, int action) {

        int newKeyCode;
        switch (keyCode) {
            case 77:
                newKeyCode = 9;
                break;
            case 81:
                newKeyCode = 70;
                break;
            case 17:
                newKeyCode = 15;
                break;
            case 18:
                newKeyCode = 10;
                break;
            default:
                return false;
        }
        if (action == KeyEvent.ACTION_DOWN) {
            sendKeyEvent(null, 59, true);
            sendKeyEvent(null, newKeyCode, true);
        } else {
            sendKeyEvent(null, 59, false);
            sendKeyEvent(null, newKeyCode, false);
        }
        return true;
    }

    private void delay(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * We treat as relative mode only events with TOOL_TYPE_FINGER as long as the user has not
     * selected to emulate a touch screen.
     *
     * @param toolType Event Tool type
     * @return True if the device will be expected as relative mode by the emulator
     */
    public boolean isRelativeMode(int toolType) {
        return toolType == MotionEvent.TOOL_TYPE_FINGER
                && LimboSDLActivity.mouseMode != LimboSDLActivity.MouseMode.TOUCHSCREEN;
    }


    protected void sendMouseEvent(int button, int action, int toolType, float x, float y) {
        //HACK: we generate an artificial delay since the qemu main event loop
        // is probably not able to process them if the timestamps are too close together?
        sendMouseEvent(button, action, toolType, x, y, action == MotionEvent.ACTION_UP ? Config.mouseButtonDelay : 0);
    }

    private void sendMouseEvent(final int button, final int action, final int toolType,
                                final float x, final float y, final long delayMs) {
        if(resettingLayout)
            return;
        mouseEventsExecutor.submit(new Runnable() {
            @Override
            public void run() {
                boolean relative = isRelativeMode(toolType);
                if (mKeyMapManager.processMouseMap(button, action)) {
                    return;
                }
                if (delayMs > 0 && toolType != MotionEvent.TOOL_TYPE_MOUSE)
                    delay(delayMs);
                //XXX: for mouse events we use our jni compatibility extensions instead of the sdl native functions
                // SDLActivity.onSDLNativeMouse(button, action, x, y);
                float nx = x;
                float ny = y;
                LimboSDLSurface.MouseState mouseState = ((LimboSDLSurface) mSurface).mouseState;
                if (mouseState.isDoubleTap()) {
                    nx = mouseState.taps.get(0).x;
                    ny = mouseState.taps.get(0).y;
                }
//                Log.d(TAG, "sendMouseEvent button: " + button + ", action: " + action
//                        + ", relative: " + relative + ", nx = " + nx + ", ny = " + ny
//                        + ", delay = " + delayMs);
                notifyAction(MachineAction.SEND_MOUSE_EVENT, new Object[]{button, action, relative ? 1 : 0, nx, ny});
                if (delayMs > 0 && toolType != MotionEvent.TOOL_TYPE_MOUSE)
                    delay(delayMs);
            }
        });
    }

    protected void sendKeyEvent(KeyEvent event, int keycode, boolean down) {
        //HACK: we generate an artificial delay since the qemu main event loop
        // is probably not able to process them if the timestamps are too close together?
        sendKeyEvent(event, keycode, down, !down ? Config.keyDelay : 0);
    }

    private void sendKeyEvent(final KeyEvent event, final int keycode, final boolean down, final long delayMs) {
        keyEventsExecutor.submit(new Runnable() {
            @Override
            public void run() {
                if (mKeyMapManager != null && mKeyMapManager.processKeyMap(event)) {
                    return;
                }
                if (delayMs > 0)
                    delay(delayMs);
//                Log.d(TAG, "sendKeyEvent: " + ", keycode = " + keycode + ", down = " + down
//                + ", delay = " + delayMs);
                if (down)
                    SDLActivity.onNativeKeyDown(keycode);
                else {
                    SDLActivity.onNativeKeyUp(keycode);
                }
            }
        });
    }

    @Override
    public void onMachineStatusChanged(Machine machine, MachineController.MachineStatus status, Object o) {
        switch (status) {
            case Stopped:
                com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
                com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
                // VM shut down (or QEMU died): close the video screen and go back to the
                // launcher instead of killing the whole application.
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (LimboSettingsManager.getExitCode(LimboSDLActivity.this)
                                != Config.EXIT_SUCCESS)
                            ToastUtils.toastLong(LimboSDLActivity.this,
                                    getString(R.string.vm_exited_unexpectedly));
                        if (!isFinishing())
                            finish();
                    }
                });
                break;
            case SaveFailed:
                LimboActivityCommon.promptPausedErrorVM(this, (String) o, viewListener);
                break;
            case SaveCompleted:
                LimboActivityCommon.promptPausedVM(this, viewListener);
                break;
        }
    }

    public void notifyFieldChange(MachineProperty property, Object value) {
        if (viewListener != null)
            viewListener.onFieldChange(property, value);
    }

    public void notifyAction(MachineAction action, Object value) {
        if (viewListener != null)
            viewListener.onAction(action, value);
    }

    @Override
    public void onEvent(Machine machine, MachineController.Event event, Object o) {
        switch (event) {
            case MachineResolutionChanged:
                Object[] params = (Object[]) o;
                resolutionChanged((int) params[0], (int) params[1]);
                break;
            case MachineContinued:
                machineRunning = true;
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        invalidateOptionsMenu();
                        ((LimboSDLSurface) mSurface).refreshSurfaceView();
                        }
                }, 1000);
                break;
        }
    }

    public synchronized void setFullscreen() {
        if(!machineRunning) {
            Log.w(TAG, "Machine not running not reset layout");
            return;
        }
        resettingLayout = true;
        try {
            Log.d(TAG, "Requesting fullscreen");
            viewListener.onAction(MachineAction.FULLSCREEN, null);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        resettingLayout = false;
    }

    public enum MouseMode {
        Trackpad, TOUCHSCREEN
    }

}
