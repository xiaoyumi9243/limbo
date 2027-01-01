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
import com.xiaoyumi.limbo.machine.MachineController.MachineStatus;
import com.xiaoyumi.limbo.machine.MachineExporter;
import com.xiaoyumi.limbo.machine.MachineFilePaths;
import com.xiaoyumi.limbo.machine.MachineImporter;
import com.xiaoyumi.limbo.machine.MachineProperty;
import com.xiaoyumi.limbo.machine.MachineProperty;
import com.xiaoyumi.limbo.network.NetworkUtils;
import com.xiaoyumi.limbo.toast.ToastUtils;
import com.xiaoyumi.limbo.ui.SpinnerAdapter;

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
import com.xiaoyumi.limbo.qmp.QmpClient;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class LimboActivity extends AppCompatActivity
        implements MachineController.OnMachineStatusChangeListener,
        MachineController.OnEventListener, Observer {

    private static final String TAG = "LimboActivity";

    private static final int HELP = 0;
    private static final int QUIT = 1;
    private static final int INSTALL = 2;
    private static final int DELETE = 3;
    private static final int EXPORT = 4;
    private static final int IMPORT = 5;
    private static final int CHANGELOG = 6;
    private static final int LICENSE = 7;
    private static final int VIEWLOG = 8;
    private static final int CREATE = 9;
    private static final int SETTINGS = 13;
    private static final int TOOLS = 14;
    private static final int IMPORT_BIOS_FILE = 15;
    private static final int DONE = 100;

    // disk mapping
    private static final Hashtable<FileType, DiskInfo> diskMapping = new Hashtable<>();

    private static boolean libLoaded;
    public View parent;
    private boolean machineLoaded;
    private boolean homeMode = true;
    private boolean editMode = false;
    private String pendingStartMachine = null;
    private boolean creatingMachine = false;
    private boolean machineNameSubmitted = false;
    private String pendingNewArch = "x86_64";
    protected String savedRunningMachine = null;
    private static final int REQ_PICK_REMOVABLE = 9001;
    private String pendingRemovableDevice = null;
    private boolean pendingScreenshotAfterPermission = false;
    private TextView cdRomSubtitleView = null;
    public static final String EXTRA_EDIT_MACHINE = "com.xiaoyumi.limbo.extra.EDIT_MACHINE";
    public static final String EXTRA_CREATE_MACHINE = "com.xiaoyumi.limbo.extra.CREATE_MACHINE";
    private boolean editorActivity = false;
    private FrameLayout mHomeLayout;
    private LinearLayout mHomeList;
    private TextView mHomeEmpty;
    private com.google.android.material.floatingactionbutton.FloatingActionButton mFabNew;
    private View mScrollLayout;
    private View mMachineRow;
    private View mStatusRow;
    private View mControlsRow;
    private FileType browseFileType = null;

    // Bottom navigation + resource overview page
    private FrameLayout mPerfLayout;
    private com.google.android.material.bottomnavigation.BottomNavigationView mBottomNav;
    private boolean perfMode = false;
    private FrameLayout mComposeRoot;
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
    private boolean syncingNavSelection = false;
    private final Handler perfHandler = new Handler(Looper.getMainLooper());
    private Runnable perfTick;

    //Widgets
    private ImageView mStatus;
    private EditText mDNS;
    private EditText mHOSTFWD;
    private EditText mAppend;
    private EditText mExtraParams;
    private TextView mStatusText;
    private Spinner mMachine;
    private Spinner mCPU;
    private Spinner mMachineType;
    private Spinner mCPUNum;
    private Spinner mKernel;
    private Spinner mInitrd;
    // HDD
    private ImageView mHDAOptions;
    private Spinner mHDA;
    private Spinner mDiskController;
    private Spinner mCDController;
    private boolean populatingControllers = false;
    private static final String[] DISK_CONTROLLER_VALUES = {"ide", "scsi", "ahci", "virtio-blk", "virtio-scsi", "nvme"};
    private static final String[] DISK_CONTROLLER_LABELS = {"IDE", "SCSI", "AHCI", "virtio-blk", "virtio-scsi", "NVMe"};
    private static final String[] CD_CONTROLLER_VALUES = {"ide", "scsi", "virtio"};
    private static final String[] CD_CONTROLLER_LABELS = {"IDE", "SCSI", "VirtIO"};
    private ImageView mHDBOptions;
    private Spinner mHDB;
    private ImageView mHDCOptions;
    private Spinner mHDC;
    private ImageView mHDDOptions;
    private Spinner mHDD;
    private Spinner mSharedFolder;

    //removable
    private Spinner mCD;
    private Spinner mFDA;
    private Spinner mFDB;
    private Spinner mSD;
    private CheckBox mCDenable;
    private CheckBox mFDAenable;
    private CheckBox mFDBenable;
    private CheckBox mSDenable;
    private ImageView mCDOptions;

    // misc
    private Spinner mRamSize;
    private Spinner mBootDevices;
    private Spinner mFirmware;
    private Spinner mNetworkCard;
    // true only when the user actually opened/picked the network mode spinner, so the
    // warnings are not repeated every time the network sheet is re-inflated
    private boolean mNetConfigUserTouched = false;
    private Spinner mNetConfig;
    private Spinner mVGAConfig;
    private Spinner mSoundCard;
    private Spinner mUI;
    private CheckBox mDisableACPI;
    private CheckBox mDisableHPET;
    private CheckBox mDisableTSC;
    private CheckBox mEnableKVM;
    private CheckBox mEnableMTTCG;
    private Spinner mKeyboard;
    private Spinner mMouse;

    // buttons
    private com.google.android.material.button.MaterialButton mStart;
    private com.google.android.material.button.MaterialButton mPause;
    private com.google.android.material.button.MaterialButton mStop;
    private com.google.android.material.button.MaterialButton mRestart;

    //sections
    private LinearLayout mCPUSectionDetails;
    private LinearLayout mStorageSectionDetails;
    private LinearLayout mUserInterfaceSectionDetails;
    private LinearLayout mAdvancedSectionDetails;
    private LinearLayout mBootSectionDetails;
    private LinearLayout mGraphicsSectionDetails;
    private LinearLayout mRemovableStorageSectionDetails;
    private LinearLayout mNetworkSectionDetails;
    private LinearLayout mAudioSectionDetails;

    //summary
    private TextView mUISectionSummary;
    private TextView mCPUSectionSummary;
    private TextView mStorageSectionSummary;
    private TextView mRemovableStorageSectionSummary;
    private TextView mGraphicsSectionSummary;
    private TextView mAudioSectionSummary;
    private TextView mNetworkSectionSummary;
    private TextView mBootSectionSummary;
    private TextView mAdvancedSectionSummary;

    //layouts
    private NestedScrollView mScrollView;
    private boolean firstMTTCGCheck;
    private ViewListener viewListener;

    public void changeStatus(final MachineStatus status_changed) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (MachineController.getInstance().isRunning() || status_changed == MachineStatus.Running) {
                    mStatus.setImageResource(R.drawable.ic_on);
                    if (mUI.getSelectedItemPosition() == 0) {
                        // VNC
                        mStatusText.setText(R.string.Running);
                        //XXX: we block the user from changing the drives
                        // from this activitybecause sdl is suspended and the thread will block
                        // so they have to change it from within the SDL Activity
                        enableRemovableDiskValues(true);
                    } else {
                        // SDL is always suspend in the background
                        mStatusText.setText(R.string.Suspended);
                        enableRemovableDiskValues(false);
                    }
                    unlockRemovableDevices(false);
                    enableNonRemovableDeviceOptions(false);
                    mMachine.setEnabled(false);
                } else if (status_changed == MachineStatus.Ready || status_changed == MachineStatus.Stopped) {
                    dismissShutdownProgress();
                    mStatus.setImageResource(R.drawable.ic_off);
                    mStatusText.setText(R.string.Stopped);
                    unlockRemovableDevices(true);
                    enableRemovableDiskValues(true);
                    enableNonRemovableDeviceOptions(true);
                } else if (status_changed == MachineStatus.Saving) {
                    mStatus.setImageResource(R.drawable.ic_on);
                    mStatusText.setText(R.string.savingState);
                    unlockRemovableDevices(false);
                    enableRemovableDiskValues(false);
                    enableNonRemovableDeviceOptions(false);
                } else if (status_changed == MachineStatus.Paused) {
                    mStatus.setImageResource(R.drawable.ic_on);
                    mStatusText.setText(R.string.paused);
                    unlockRemovableDevices(false);
                    enableRemovableDiskValues(false);
                    enableNonRemovableDeviceOptions(false);
                }
            }
        });
    }

    private void onTap() {
        String userid = LimboApplication.getUserId(this);
        if (!(new File("/dev/net/tun")).exists()) {
            LimboActivityCommon.tapNotSupported(this, userid);
            return;
        }
        LimboActivityCommon.promptTap(this, userid);
    }

    public void setUserPressed(boolean pressed) {
        if (pressed) {
            setupMiscOptions();
            setupNonRemovableDiskListeners();
            enableRemovableDiskListeners();
        } else {
            disableListeners();
            disableRemovableDiskListeners();
        }
    }

    private void disableRemovableDiskListeners() {
        disableRemovableDiskListener(mCDenable, mCD);
        disableRemovableDiskListener(mFDAenable, mFDA);
        disableRemovableDiskListener(mFDBenable, mFDB);
        disableRemovableDiskListener(mSDenable, mSD);
    }

    private void disableRemovableDiskListener(CheckBox enableDrive, Spinner spinner) {
        enableDrive.setOnCheckedChangeListener(null);
        spinner.setOnItemSelectedListener(null);
    }

    private void enableRemovableDiskListeners() {
        enableRemovableDiskListener(mCD, mCDenable, mCDOptions, MachineProperty.CDROM, FileType.CDROM);
        enableRemovableDiskListener(mFDA, mFDAenable, null, MachineProperty.FDA, FileType.FDA);
        enableRemovableDiskListener(mFDB, mFDBenable, null, MachineProperty.FDB, FileType.FDB);
        enableRemovableDiskListener(mSD, mSDenable, null, MachineProperty.SD, FileType.SD);
    }

    private void enableRemovableDiskListener(final Spinner spinner, final CheckBox driveEnable,
                                             final ImageView driveOptions,
                                             final MachineProperty driveName,
                                             final FileType fileType) {
        spinner.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String value = (String) ((ArrayAdapter<?>) spinner.getAdapter()).getItem(position);
                if (position == 1 && driveEnable.isChecked()) {
                    browseFileType = fileType;
                    LimboFileManager.browse(LimboActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    spinner.setSelection(0);
                } else {
                    notifyFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{driveName, value});
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
        driveEnable.setOnCheckedChangeListener(
                new OnCheckedChangeListener() {
                    public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                        spinner.setEnabled(isChecked);
                        notifyFieldChange(MachineProperty.DRIVE_ENABLED, new Object[]{driveName, isChecked});
                        triggerUpdateSpinner(spinner);
                    }

                }
        );
        if(driveOptions!=null) {
            driveOptions.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if(driveEnable.isChecked())
                        promptDriveInterface(driveName);
                }
            });
        }
    }


    private void setupMiscOptions() {

        mCPU.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String cpu = (String) ((ArrayAdapter<?>) mCPU.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.CPU, cpu);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mMachineType.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String machineType = (String) ((ArrayAdapter<?>) mMachineType.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.MACHINETYPE, machineType);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mUI.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String ui = (String) ((ArrayAdapter<?>) mUI.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.UI, ui);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mCPUNum.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                final String cpuNum = (String) ((ArrayAdapter<?>) mCPUNum.getAdapter()).getItem(position);
                if (position > 0 && getMachine().getEnableMTTCG() != 1 && getMachine().getEnableKVM() != 1 && !firstMTTCGCheck) {
                    firstMTTCGCheck = true;
                    promptMultiCPU(cpuNum);
                } else {
                    notifyFieldChange(MachineProperty.CPUNUM, cpuNum);
                }
                mDisableTSC.setChecked(position > 0 && (LimboApplication.arch == Config.Arch.x86 ||
                        LimboApplication.arch == Config.Arch.x86_64));
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mRamSize.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String ram = (String) ((ArrayAdapter<?>) mRamSize.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.MEMORY, ram);
            }

            public void onNothingSelected(AdapterView<?> parentView) {

            }
        });

        mKernel.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String kernel = (String) ((ArrayAdapter<?>) mKernel.getAdapter()).getItem(position);
                if (position == 0) {
                    notifyFieldChange(MachineProperty.KERNEL, null);
                } else if (position == 1) {
                    browseFileType = FileType.KERNEL;
                    LimboFileManager.browse(LimboActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    mKernel.setSelection(0);
                } else if (position > 1) {
                    notifyFieldChange(MachineProperty.KERNEL, kernel);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mInitrd.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String initrd = (String) ((ArrayAdapter<?>) mInitrd.getAdapter()).getItem(position);
                if (position == 0) {
                    // empty entry: do not store the "None" label as an initrd path
                    notifyFieldChange(MachineProperty.INITRD, null);
                } else if (position == 1) {
                    browseFileType = FileType.INITRD;
                    LimboFileManager.browse(LimboActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    mInitrd.setSelection(0);
                } else if (position > 1) {
                    notifyFieldChange(MachineProperty.INITRD, initrd);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mFirmware.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                if (position < 0 || position >= mFirmwareValues.length)
                    return;
                String value = mFirmwareValues[position];
                if (Config.Arch.fromMachineArch(getMachine().getArch()) == Config.Arch.arm64
                        && !"AAVMF".equals(value)) {
                    // AArch64 has no built-in BIOS; undo any stale spinner event.
                    syncFirmwareSelection();
                    return;
                }
                notifyFieldChange(MachineProperty.FIRMWARE, value);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mBootDevices.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;

                String bootDev = (String) ((ArrayAdapter<?>) mBootDevices.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.BOOT_CONFIG, bootDev);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mNetConfig.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN)
                    mNetConfigUserTouched = true;
                return false;
            }
        });

        mNetConfig.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;

                String netcfg = (String) ((ArrayAdapter<?>) mNetConfig.getAdapter()).getItem(position);
                String previousNetcfg = getMachine().getNetwork();
                boolean userPicked = mNetConfigUserTouched;
                mNetConfigUserTouched = false;
                notifyFieldChange(MachineProperty.NETCONFIG, netcfg);
                if (position > 0 && getMachine().getPaused() == 0
                        && MachineController.getInstance().getCurrStatus() != MachineStatus.Running) {
                    mNetworkCard.setEnabled(true);
                    mDNS.setEnabled(true);
                    mHOSTFWD.setEnabled(true);
                } else {
                    mNetworkCard.setEnabled(false);
                    mDNS.setEnabled(false);
                    mHOSTFWD.setEnabled(false);
                }

                // only react to an explicit user switch, never to the selection that is
                // restored programmatically when this panel is shown again
                if (userPicked && !netcfg.equals(previousNetcfg)) {
                    if (netcfg.equals("TAP")) {
                        onTap();
                    } else if (netcfg.equals("User")) {
                        LimboActivityCommon.onNetworkUser(LimboActivity.this);
                    }
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mNetworkCard.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                if (position < 0 || position >= mNetworkCard.getCount()) {
                    mNetworkCard.setSelection(0);
                    return;
                }
                String niccfg = (String) ((ArrayAdapter<?>) mNetworkCard.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.NICCONFIG, niccfg);
            }

            public void onNothingSelected(final AdapterView<?> parentView) {
            }
        });

        mVGAConfig.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String vgacfg = (String) ((ArrayAdapter<?>) mVGAConfig.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.VGA, vgacfg);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mSoundCard.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String sndcfg = (String) ((ArrayAdapter<?>) mSoundCard.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.SOUNDCARD, sndcfg);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mDisableACPI.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                notifyFieldChange(MachineProperty.DISABLE_ACPI, isChecked);
            }
        });

        mDisableHPET.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                notifyFieldChange(MachineProperty.DISABLE_HPET, isChecked);
            }
        });

        mDisableTSC.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                notifyFieldChange(MachineProperty.DISABLE_TSC, isChecked);
            }
        });

        mDNS.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                if (getMachine() == null)
                    return;
                if (!hasFocus) {
                    setDNSServer(mDNS.getText().toString());
                    LimboSettingsManager.setDNSServer(LimboActivity.this, mDNS.getText().toString());
                }
            }
        });

        mHOSTFWD.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                if (getMachine() == null)
                    return;
                if (!hasFocus) {
                    notifyFieldChange(MachineProperty.HOSTFWD, mHOSTFWD.getText().toString());
                }
            }
        });

        mAppend.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                if (getMachine() == null)
                    return;
                if (!hasFocus) {
                    notifyFieldChange(MachineProperty.APPEND, mAppend.getText().toString());
                }
            }
        });

        mExtraParams.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                if (getMachine() == null)
                    return;
                if (!hasFocus) {
                    notifyFieldChange(MachineProperty.EXTRA_PARAMS, mExtraParams.getText().toString());
                }
            }
        });

        OnClickListener resetClickListener = new OnClickListener() {
            @Override
            public void onClick(View view) {
                view.setFocusableInTouchMode(true);
                view.setFocusable(true);
            }
        };

        mDNS.setOnClickListener(resetClickListener);
        mAppend.setOnClickListener(resetClickListener);
        mHOSTFWD.setOnClickListener(resetClickListener);
        mExtraParams.setOnClickListener(resetClickListener);
        mEnableKVM.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                if (isChecked) {
                    promptKVM();
                } else {
                    notifyFieldChange(MachineProperty.ENABLE_KVM, isChecked);
                }

            }

        });

        mEnableMTTCG.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                // No confirmation dialog for MTTCG: it only affects emulation
                // speed, so the checkbox applies immediately.
                notifyFieldChange(MachineProperty.ENABLE_MTTCG, isChecked);
            }
        });

        mKeyboard.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String keyboardCfg = (String) ((ArrayAdapter<?>) mKeyboard.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.KEYBOARD, keyboardCfg);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mMouse.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                String mouseCfg = (String) ((ArrayAdapter<?>) mMouse.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.MOUSE, mouseCfg);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
    }

    private void setCPUOptions() {
        if (MachineController.getInstance().getCurrStatus() != MachineStatus.Running &&
                (LimboApplication.arch == Config.Arch.x86 || LimboApplication.arch == Config.Arch.x86_64)) {
            mDisableACPI.setEnabled(true);
            mDisableHPET.setEnabled(true);
            mDisableTSC.setEnabled(true);
        } else {
            mDisableACPI.setEnabled(false);
            mDisableHPET.setEnabled(false);
            mDisableTSC.setEnabled(false);
        }
    }

    private void setArchOptions() {
        if (!machineLoaded) {
            populateMachineType(getMachine().getMachineType());
            populateCPUs(getMachine().getCpu());
            populateNetDevices(getMachine().getNetworkCard());
        }
    }

    private void promptKVM() {
        DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
                notifyFieldChange(MachineProperty.ENABLE_KVM, true);
                mEnableMTTCG.setChecked(false);
            }
        };

        DialogInterface.OnClickListener cancelListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mEnableKVM.setChecked(false);
                        notifyFieldChange(MachineProperty.ENABLE_KVM, false);
                    }
                };

        DialogUtils.UIAlert(LimboActivity.this, getString(R.string.EnableKVM),
                getString(R.string.EnableKVMWarning),
                16, false, getString(android.R.string.ok),
                okListener, getString(android.R.string.cancel),
                cancelListener, "", null);
    }

    private void promptMultiCPU(final String cpuNum) {
        DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
                notifyFieldChange(MachineProperty.CPUNUM, cpuNum);
            }
        };
        DialogInterface.OnClickListener cancelListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mCPUNum.setSelection(0);
                    }
                };
        DialogInterface.OnClickListener helpListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mCPUNum.setSelection(0);
                        LimboActivityCommon.goToURL(LimboActivity.this, Config.faqLink);
                    }
                };
        DialogUtils.UIAlert(LimboActivity.this, getString(R.string.multipleVCPU),
                getString(R.string.multipleVCPUWarning)
                        + ((LimboApplication.arch == Config.Arch.x86_64) ?
                        getString(R.string.disableTSCInstructions) : "")
                        + " " + getString(R.string.DoYouWantToContinue),
                16, false, getString(android.R.string.ok), okListener,
                getString(android.R.string.cancel), cancelListener, getString(R.string.vCPUHelp), helpListener);
    }

    private void populateDriveControllers() {
        populatingControllers = true;
        ArrayAdapter<String> diskAdapter =
                new ArrayAdapter<>(this, R.layout.custom_spinner_item, DISK_CONTROLLER_LABELS);
        diskAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mDiskController.setAdapter(diskAdapter);
        ArrayAdapter<String> cdAdapter =
                new ArrayAdapter<>(this, R.layout.custom_spinner_item, CD_CONTROLLER_LABELS);
        cdAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mCDController.setAdapter(cdAdapter);
        if (getMachine() != null) {
            mDiskController.setSelection(indexOfInterface(DISK_CONTROLLER_VALUES, getMachine().getHdaInterface()));
            mCDController.setSelection(indexOfInterface(CD_CONTROLLER_VALUES, getMachine().getCDInterface()));
        }
        populatingControllers = false;
    }

    private int indexOfInterface(String[] values, String current) {
        if (current != null) {
            for (int i = 0; i < values.length; i++) {
                if (values[i].equals(current))
                    return i;
            }
        }
        return 0;
    }

    private void setupDriveControllerListeners() {
        mDiskController.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (populatingControllers || getMachine() == null)
                    return;
                String value = DISK_CONTROLLER_VALUES[position];
                if (value.equals(getMachine().getHdaInterface()))
                    return;
                // one selector drives every fixed disk of the machine
                notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.HDA, value});
                notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.HDB, value});
                notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.HDC, value});
                notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.HDD, value});
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
        mCDController.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (populatingControllers || getMachine() == null)
                    return;
                String value = CD_CONTROLLER_VALUES[position];
                if (value.equals(getMachine().getCDInterface()))
                    return;
                notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[]{MachineProperty.CDROM, value});
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
    }

    private void setupNonRemovableDiskListeners() {
        setupDriveControllerListeners();
        setupNonRemovableDiskListener(mHDA, mHDAOptions, MachineProperty.HDA, FileType.HDA);
        setupNonRemovableDiskListener(mHDB, mHDBOptions, MachineProperty.HDB, FileType.HDB);
        setupNonRemovableDiskListener(mHDC, mHDCOptions, MachineProperty.HDC, FileType.HDC);
        setupNonRemovableDiskListener(mHDD, mHDDOptions, MachineProperty.HDD, FileType.HDD);
        setupSharedFolderDisk();
    }

    private void setupNonRemovableDiskListener(final Spinner diskSpinner, final ImageView diskImage,
                                               final MachineProperty machineDriveName,
                                               final FileType diskFileType) {
        diskSpinner.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;

                String hdName = (String) ((ArrayAdapter<?>) diskSpinner.getAdapter()).getItem(position);
                if (position == 1) {
                    promptImageName(LimboActivity.this, diskFileType);
                    diskSpinner.setSelection(0);
                } else if (position == 2) {
                    browseFileType = diskFileType;
                    LimboFileManager.browse(LimboActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    diskSpinner.setSelection(0);
                } else if (position == 0) {
                    // empty entry: clear the drive instead of storing the "None" label
                    notifyFieldChange(MachineProperty.NON_REMOVABLE_DRIVE, new Object[]{machineDriveName, null});
                } else {
                    notifyFieldChange(MachineProperty.NON_REMOVABLE_DRIVE, new Object[]{machineDriveName, hdName});
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        diskImage.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                promptDriveInterface(machineDriveName);
            }
        });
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

    public void setupSharedFolderDisk() {
        mSharedFolder.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {

                if (getMachine() == null)
                    return;

                String shared_folder = (String) ((ArrayAdapter<?>) mSharedFolder.getAdapter()).getItem(position);
                if (position == 0) {
                    notifyFieldChange(MachineProperty.SHARED_FOLDER, shared_folder);
                } else if (position == 1) {
                    browseFileType = FileType.SHARED_DIR;
                    LimboFileManager.browse(LimboActivity.this, browseFileType, Config.OPEN_SHARED_DIR_REQUEST_CODE);
                    mSharedFolder.setSelection(0);
                } else if (position > 1) {
                    notifyFieldChange(MachineProperty.SHARED_FOLDER, shared_folder);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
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

    private void disableListeners() {
        if (mMachine == null)
            return;
        mUI.setOnItemSelectedListener(null);
        mKeyboard.setOnItemSelectedListener(null);
        mMouse.setOnItemSelectedListener(null);
        mMachineType.setOnItemSelectedListener(null);
        mCPU.setOnItemSelectedListener(null);
        mCPUNum.setOnItemSelectedListener(null);
        mRamSize.setOnItemSelectedListener(null);
        mDisableACPI.setOnCheckedChangeListener(null);
        mDisableHPET.setOnCheckedChangeListener(null);
        mDisableTSC.setOnCheckedChangeListener(null);
        mEnableKVM.setOnCheckedChangeListener(null);
        mEnableMTTCG.setOnCheckedChangeListener(null);
        mDiskController.setOnItemSelectedListener(null);
        mCDController.setOnItemSelectedListener(null);
        mHDA.setOnItemSelectedListener(null);
        mHDB.setOnItemSelectedListener(null);
        mHDC.setOnItemSelectedListener(null);
        mHDD.setOnItemSelectedListener(null);
        mSharedFolder.setOnItemSelectedListener(null);
        mBootDevices.setOnItemSelectedListener(null);
        if (mFirmware != null)
            mFirmware.setOnItemSelectedListener(null);
        mKernel.setOnItemSelectedListener(null);
        mInitrd.setOnItemSelectedListener(null);
        mAppend.setOnFocusChangeListener(null);
        mVGAConfig.setOnItemSelectedListener(null);
        mSoundCard.setOnItemSelectedListener(null);
        mNetConfig.setOnItemSelectedListener(null);
        mNetworkCard.setOnItemSelectedListener(null);
        mDNS.setOnFocusChangeListener(null);
        mHOSTFWD.setOnFocusChangeListener(null);
        mExtraParams.setOnFocusChangeListener(null);
    }

    /**
     * Called when the activity is first created.
     */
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
        setContentView(R.layout.limbo_main);
        setupWidgets();
        setupController();
        setupDiskMapping();
        createListeners();
        populateAttributesUI();
        checkFirstLaunch();
        setupToolbar();
        // The ":qemu" watchdog reports a dead emulator through the Compose crash
        // dialog (showQemuCrashDialog); the old exit-code "show log?" prompt was a
        // second dialog saying the same thing, so it is gone.
        checkAndLoadLibs();
        restore();
        setupListeners();
        setupBackNavigation();
        setupHome();
        editorActivity = false; // standalone editor activity removed
        if (editorActivity) {
            String editName = getIntent().getStringExtra(EXTRA_EDIT_MACHINE);
            String createName = getIntent().getStringExtra(EXTRA_CREATE_MACHINE);
            if (editName != null) {
                beginEditorForExistingMachine(editName);
            } else if (createName != null) {
                beginEditorForNewMachine(createName);
            }
        }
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

    private void restoreUI(final String machine) {
        int position = SpinnerAdapter.getItemPosition(mMachine, machine);
        mMachine.setSelection(position);
    }

    private void restore() {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (MachineController.getInstance().isRunning()) {
                    restoreUI(MachineController.getInstance().getMachineName());
                }
            }
        }, 1000);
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

    private void setupDiskMapping() {
        diskMapping.clear();
        addDiskMapping(FileType.HDA, mHDA, null, MachineProperty.HDA);
        addDiskMapping(FileType.HDB, mHDB, null, MachineProperty.HDB);
        addDiskMapping(FileType.HDC, mHDC, null, MachineProperty.HDC);
        addDiskMapping(FileType.HDD, mHDD, null, MachineProperty.HDD);
        addDiskMapping(FileType.SHARED_DIR, mSharedFolder, null, MachineProperty.SHARED_FOLDER);

        addDiskMapping(FileType.CDROM, mCD, mCDenable, MachineProperty.CDROM);
        addDiskMapping(FileType.FDA, mFDA, mFDAenable, MachineProperty.FDA);
        addDiskMapping(FileType.FDB, mFDB, mFDBenable, MachineProperty.FDB);
        addDiskMapping(FileType.SD, mSD, mSDenable, MachineProperty.SD);

        addDiskMapping(FileType.KERNEL, mKernel, null, MachineProperty.KERNEL);
        addDiskMapping(FileType.INITRD, mInitrd, null, MachineProperty.INITRD);
    }

    private void addDiskMapping(FileType fileType, Spinner spinner,
                                CheckBox enableCheckBox, MachineProperty dbColName) {
        spinner.setTag(fileType);

        diskMapping.put(fileType, new DiskInfo(spinner, enableCheckBox, dbColName));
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

    private void createListeners() {

        mMachine.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {

                if (position == 0) {
                    enableNonRemovableDeviceOptions(false);
                    enableRemovableDeviceOptions(false);
                    if (!MachineController.getInstance().isRunning())
                        notifyAction(MachineAction.LOAD_VM, null);
                } else if (position == 1) {
                    mMachine.setSelection(0);
                    promptMachineName(LimboActivity.this);
                } else {
                    final String machine = (String) ((ArrayAdapter<?>) mMachine.getAdapter()).getItem(position);
                    setUserPressed(false);
                    machineLoaded = true;
                    notifyAction(MachineAction.LOAD_VM, machine);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mScrollView.setOnScrollChangeListener(new NestedScrollView.OnScrollChangeListener() {
            @Override
            public void onScrollChange(NestedScrollView v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) {
                savePendingEditText();
            }
        });

        mStart.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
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
        });
        mPause.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                onPauseButton();
            }
        });
        mStop.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                onStopButton(false);
            }
        });
        mRestart.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                onRestartButton();
            }
        });
    }

    private void onPauseButton() {
        if (MachineController.getInstance().isRunning()) {
            // show the confirmation right here instead of bouncing to the SDL screen
            LimboActivityCommon.promptPause(this, viewListener);
        }
    }

    private void savePendingEditText() {
        View currentView = getCurrentFocus();
        if (currentView instanceof EditText) {
            currentView.setFocusable(false);
        }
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

    //XXX: this needs to be called from the main thread otherwise
    //  qemu crashes when it is started later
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

    public void setupToolbar() {
        Toolbar tb = findViewById(R.id.toolbar);
        if (tb != null)
            setSupportActionBar(tb);

        final ActionBar ab = getSupportActionBar();
        if (ab != null) {
            ab.setHomeAsUpIndicator(R.drawable.ic_limbo);
            ab.setDisplayShowHomeEnabled(true);
            ab.setDisplayHomeAsUpEnabled(true);
            ab.setDisplayShowCustomEnabled(true);
            ab.setDisplayShowTitleEnabled(true);
            ab.setTitle(R.string.app_name);
        }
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

    private void populateAttributesUI() {
        populateMachines(null);
        populateMachineType(null);
        populateCPUs(null);
        populateCPUNum();
        populateRAM();
        populateDisks();
        populateBootDevices();
        populateFirmware();
        populateNet();
        populateNetDevices(null);
        populateVGA();
        populateSoundcardConfig();
        populateUI();
        populateKeyboardLayout();
        populateMouse();
    }

    private void populateDisks() {

        populateDriveControllers();

        //disks
        populateDiskAdapter(mHDA, FileType.HDA, true);
        populateDiskAdapter(mHDB, FileType.HDB, true);
        populateDiskAdapter(mHDC, FileType.HDC, true);
        populateDiskAdapter(mHDD, FileType.HDD, true);
        populateDiskAdapter(mSharedFolder, FileType.SHARED_DIR, false);

        //removables drives
        populateDiskAdapter(mCD, FileType.CDROM, false);
        populateDiskAdapter(mFDA, FileType.FDA, false);
        populateDiskAdapter(mFDB, FileType.FDB, false);
        populateDiskAdapter(mSD, FileType.SD, false);

        //boot
        populateDiskAdapter(mKernel, FileType.KERNEL, false);
        populateDiskAdapter(mInitrd, FileType.INITRD, false);

    }

    public void onFirstLaunch() {
        promptLicense();
    }

    private void createMachine(String machineName) {
        createMachine(machineName, "x86_64");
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
                // A machine can now be created from the main window as well, so the
                // editor fields must always be (re)bound once the insert is done.
                populateMachines(getMachine().getName());
                enableNonRemovableDeviceOptions(true);
                enableRemovableDeviceOptions(true);
                setArchOptions();
                loadMachine();
                if (creatingMachine) {
                    creatingMachine = false;
                    machineNameSubmitted = false;
                    showEditor();
                } else if (!editorActivity) {
                    refreshHomeList();
                }
            }
        });
    }

    private void onDeleteMachine() {
        if (getMachine() == null) {
            ToastUtils.toastShort(this, getString(R.string.SelectAMachineFirst));
            return;
        }
        Thread t = new Thread(new Runnable() {
            public void run() {
                final String name = getMachine().getName();
                notifyAction(MachineAction.DELETE_VM, getMachine());
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        disableListeners();
                        disableRemovableDiskListeners();
                        mMachine.setSelection(0);
                        notifyAction(MachineAction.LOAD_VM, null);
                        populateAttributesUI();
                        ToastUtils.toastShort(LimboActivity.this, getString(R.string.MachineDeleted) + ": " + name);
                        setupMiscOptions();
                        setupNonRemovableDiskListeners();
                        enableRemovableDiskListeners();
                    }
                });
            }
        });
        t.start();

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
        disableListeners();
        disableRemovableDiskListeners();
        mMachine.setSelection(0);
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
            onStopButton(true);
        } else {
            // Never kill the process here: closing the launcher has to return to the
            // home screen, not destroy the application.
            finish();
        }
    }

    private void unlockRemovableDevices(boolean flag) {
        mCDenable.setEnabled(flag);
        mFDAenable.setEnabled(flag);
        mFDBenable.setEnabled(flag);
        mSDenable.setEnabled(flag);
    }

    private void enableRemovableDeviceOptions(boolean flag) {
        unlockRemovableDevices(flag);
        enableRemovableDiskValues(flag);
        if (flag) {
            // make sure the checkbox -> spinner wiring is always live in the editor
            enableRemovableDiskListeners();
        }
    }

    private void enableRemovableDiskValues(boolean flag) {
        mCD.setEnabled(flag && mCDenable.isChecked());
        mFDA.setEnabled(flag && mFDAenable.isChecked());
        mFDB.setEnabled(flag && mFDBenable.isChecked());
        mSD.setEnabled(flag && mSDenable.isChecked());
    }

    private void enableNonRemovableDeviceOptions(boolean flag) {
        if (MachineController.getInstance().isRunning())
            flag = false;

        //ui
        mUI.setEnabled(flag);
        mKeyboard.setEnabled(Config.enableKeyboardLayoutOption && flag);
        mMouse.setEnabled(Config.enableMouseOption && flag);

        // Enable everything except removable devices
        mMachineType.setEnabled(flag);
        mCPU.setEnabled(flag);
        mCPUNum.setEnabled(flag);
        mRamSize.setEnabled(flag);
        mEnableKVM.setEnabled(flag && Config.enableKVM);
        mEnableMTTCG.setEnabled(flag && Config.enableMTTCG);

        //drives
        mDiskController.setEnabled(flag);
        mCDController.setEnabled(flag);
        mHDA.setEnabled(flag);
        mHDAOptions.setEnabled(flag);
        mHDB.setEnabled(flag);
        mHDBOptions.setEnabled(flag);
        mHDC.setEnabled(flag);
        mHDCOptions.setEnabled(flag);
        mHDD.setEnabled(flag);
        mHDDOptions.setEnabled(flag);
        mSharedFolder.setEnabled(flag);

        //boot
        mBootDevices.setEnabled(flag);
        mKernel.setEnabled(flag);
        mInitrd.setEnabled(flag);
        mAppend.setEnabled(flag);

        //graphics
        mVGAConfig.setEnabled(flag);

        //audio
        if (Config.enableSDLSound && getMachine() != null
                && getMachine().getEnableVNC() != 1
                && getMachine().getPaused() == 0)
            mSoundCard.setEnabled(flag);
        else
            mSoundCard.setEnabled(false);

        //net
        mNetConfig.setEnabled(flag);
        mNetworkCard.setEnabled(flag && mNetConfig.getSelectedItemPosition() > 0);
        mDNS.setEnabled(flag && mNetConfig.getSelectedItemPosition() > 0);
        mHOSTFWD.setEnabled(flag && mNetConfig.getSelectedItemPosition() > 0);

        //advanced
        mDisableACPI.setEnabled(flag);
        mDisableHPET.setEnabled(flag);
        mDisableTSC.setEnabled(flag);
        mExtraParams.setEnabled(flag);

    }

    // Main event function
    // Retrives values from saved preferences
    private void onStartButton() {

        if (getMachine() == null) {
            ToastUtils.toastShort(LimboActivity.this, getString(R.string.SelectOrCreateVirtualMachineFirst));
            return;
        }
        // focus out of edit texts to make sure they are applied to the db
        mStart.requestFocus();

        if (!validateFiles()) {
            // Until now a missing/unreadable image made the button look dead: bail out loudly
            ToastUtils.toastLong(LimboActivity.this,
                    getString(R.string.diskFilesMissing));
            return;
        }

        try {
            createMachineDir(MachineController.getInstance().getMachineSaveDir());
        } catch (Exception ex) {
            ToastUtils.toastLong(LimboActivity.this, getString(R.string.Error) + ": " + ex);
            return;
        }

        // XXX: save the user defined dns server before we start the vm
        LimboSettingsManager.setDNSServer(this, mDNS.getText().toString());

        //XXX: make sure that bios files are installed in case we ran out of space in the last run
        FileInstaller.installFiles(LimboActivity.this, false);

        if (getMachine().getEnableVNC() == 1) {
            startVNC();
        } else {
            startSDL();
        }
    }

    private void createMachineDir(String dir) throws Exception {
        File destDir = new File(dir);
        if (!destDir.exists()) {
            if (!destDir.mkdirs())
                throw new Exception(getString(R.string.failToCreateMachineDirError));
        }
    }

    /**
     * Starts the SDL Activity that will later start the native process via the service.
     * This is done so that the java SDL part is initialized prior to starting the vm.
     */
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

    private void onStopButton(boolean exitApp) {
        KeyboardUtils.hideKeyboard(this, mScrollView);
        if (MachineController.getInstance().isRunning()) {
            promptStopVMWithProgress();
        } else {
            ToastUtils.toastShort(LimboActivity.this, getString(R.string.vmNotRunning));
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

    private void onRestartButton() {
        if (!MachineController.getInstance().isRunning()) {
            ToastUtils.toastShort(LimboActivity.this, getString(R.string.VMNotRunning));
        }
        LimboActivityCommon.resetVM(this, viewListener);
    }

    public void toggleSectionVisibility(View view) {
        if (view.getVisibility() == View.VISIBLE) {
            view.setVisibility(View.GONE);
        } else if (view.getVisibility() == View.GONE || view.getVisibility() == View.INVISIBLE) {
            view.setVisibility(View.VISIBLE);
        }
    }

    public void setupWidgets() {
        setupSections();
        mScrollView = findViewById(R.id.scroll_view);
        mStatus = findViewById(R.id.statusVal);
        mStatus.setImageResource(R.drawable.ic_off);
        mStatusText = findViewById(R.id.statusStr);

        mStart = findViewById(R.id.startvm);
        mPause = findViewById(R.id.pausevm);
        mStop = findViewById(R.id.stopvm);
        mRestart = findViewById(R.id.restartvm);

        //Machine
        mMachine = findViewById(R.id.machineval);
        if (MachineController.getInstance().isRunning())
            mMachine.setEnabled(false);

        //ui
        if (!Config.enable_SDL)
            mUI.setEnabled(false);

        mKeyboard = findViewById(R.id.keyboardval);
        mMouse = findViewById(R.id.mouseval);

        //cpu/board
        mCPU = findViewById(R.id.cpuval);
        mMachineType = findViewById(R.id.machinetypeval);
        mCPUNum = findViewById(R.id.cpunumval);
        mUI = findViewById(R.id.uival);
        mRamSize = findViewById(R.id.rammemval);
        mEnableKVM = findViewById(R.id.enablekvmval);
        mEnableMTTCG = findViewById(R.id.enablemttcgval);
        mDisableACPI = findViewById(R.id.acpival);
        mDisableHPET = findViewById(R.id.hpetval);
        mDisableTSC = findViewById(R.id.tscval);

        //disks
        mDiskController = findViewById(R.id.diskcontroller);
        mHDA = findViewById(R.id.hdaimgval);
        mHDAOptions = findViewById(R.id.hdaoptions);
        mHDB = findViewById(R.id.hdbimgval);
        mHDBOptions = findViewById(R.id.hdboptions);
        mHDC = findViewById(R.id.hdcimgval);
        mHDCOptions = findViewById(R.id.hdcoptions);
        mHDD = findViewById(R.id.hddimgval);
        mHDDOptions = findViewById(R.id.hddoptions);

        LinearLayout sharedFolderLayout = findViewById(R.id.sharedfolderl);
        if (!Config.enableSharedFolder)
            sharedFolderLayout.setVisibility(View.GONE);
        mSharedFolder = findViewById(R.id.sharedfolderval);

        //Removable storage
        mCDController = findViewById(R.id.cdcontroller);
        mCD = findViewById(R.id.cdromimgval);
        mFDA = findViewById(R.id.floppyimgval);
        mFDB = findViewById(R.id.floppybimgval);
        mCDOptions = findViewById(R.id.cdromoptions);
        if (!Config.enableEmulatedFloppy) {
            LinearLayout mFDALayout = findViewById(R.id.floppyimgl);
            mFDALayout.setVisibility(View.GONE);
            LinearLayout mFDBLayout = findViewById(R.id.floppybimgl);
            mFDBLayout.setVisibility(View.GONE);
        }
        mSD = findViewById(R.id.sdcardimgval);
        if (!Config.enableEmulatedSDCard) {
            LinearLayout mSDCardLayout = findViewById(R.id.sdcardimgl);
            mSDCardLayout.setVisibility(View.GONE);
        }
        mCDenable = findViewById(R.id.cdromimgcheck);
        mFDAenable = findViewById(R.id.floppyimgcheck);
        mFDBenable = findViewById(R.id.floppybimgcheck);
        mSDenable = findViewById(R.id.sdcardimgcheck);

        //boot
        mBootDevices = findViewById(R.id.bootfromval);
        mFirmware = findViewById(R.id.firmwareval);
        mKernel = findViewById(R.id.kernelval);
        mInitrd = findViewById(R.id.initrdval);
        mAppend = findViewById(R.id.appendval);

        //display
        mVGAConfig = findViewById(R.id.vgacfgval);

        //sound
        mSoundCard = findViewById(R.id.soundcfgval);

        //network
        mNetConfig = findViewById(R.id.netcfgval);
        mNetworkCard = findViewById(R.id.netDevicesVal);
        mDNS = findViewById(R.id.dnsval);
        setDefaultDNServer();
        mHOSTFWD = findViewById(R.id.hostfwdval);

        // advanced
        mExtraParams = findViewById(R.id.extraparamsval);

        disableFeatures();
        enableRemovableDeviceOptions(false);
        enableNonRemovableDeviceOptions(false);
    }

    private void disableFeatures() {

        LinearLayout mAudioSectionLayout = findViewById(R.id.audiosectionl);
        if (!Config.enableSDLSound) {
            mAudioSectionLayout.setVisibility(View.GONE);
        }

        LinearLayout mDisableTSCLayout = findViewById(R.id.tscl);
        LinearLayout mDisableACPILayout = findViewById(R.id.acpil);
        LinearLayout mDisableHPETLayout = findViewById(R.id.hpetl);
        LinearLayout mEnableKVMLayout = findViewById(R.id.kvml);

        if (LimboApplication.arch != Config.Arch.x86 && LimboApplication.arch != Config.Arch.x86_64) {
            mDisableTSCLayout.setVisibility(View.GONE);
            mDisableACPILayout.setVisibility(View.GONE);
            mDisableHPETLayout.setVisibility(View.GONE);
        }
        if (LimboApplication.arch != Config.Arch.x86 && LimboApplication.arch != Config.Arch.x86_64
                && LimboApplication.arch != Config.Arch.arm && LimboApplication.arch != Config.Arch.arm64) {
            mEnableKVMLayout.setVisibility(View.GONE);
        }
    }

    private void setDefaultDNServer() {

        Thread thread = new Thread(new Runnable() {
            public void run() {
                final String defaultDNSServer = LimboSettingsManager.getDNSServer(LimboActivity.this);
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        // Code here will run in UI thread
                        mDNS.setText(defaultDNSServer);
                    }
                });
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();

    }

    private void setupSections() {
        // Every option group below the toolbar lives in a MaterialCardView. The card shows
        // only its header; tapping it moves the original detail panel into a bottom sheet.
        mCPUSectionDetails = findViewById(R.id.cpusectionDetails);
        mCPUSectionSummary = findViewById(R.id.cpusectionsummaryStr);
        mStorageSectionDetails = findViewById(R.id.storagesectionDetails);
        mStorageSectionSummary = findViewById(R.id.storagesectionsummaryStr);
        mUserInterfaceSectionDetails = findViewById(R.id.userInterfaceDetails);
        mUISectionSummary = findViewById(R.id.uisectionsummaryStr);
        mRemovableStorageSectionDetails = findViewById(R.id.removableStoragesectionDetails);
        mRemovableStorageSectionSummary = findViewById(R.id.removablesectionsummaryStr);
        mGraphicsSectionDetails = findViewById(R.id.graphicssectionDetails);
        mGraphicsSectionSummary = findViewById(R.id.graphicssectionsummaryStr);
        mAudioSectionDetails = findViewById(R.id.audiosectionDetails);
        mAudioSectionSummary = findViewById(R.id.audiosectionsummaryStr);
        mNetworkSectionDetails = findViewById(R.id.networksectionDetails);
        mNetworkSectionSummary = findViewById(R.id.networksectionsummaryStr);
        mBootSectionDetails = findViewById(R.id.bootsectionDetails);
        mBootSectionSummary = findViewById(R.id.bootsectionsummaryStr);
        mAdvancedSectionDetails = findViewById(R.id.advancedSectionDetails);
        mAdvancedSectionSummary = findViewById(R.id.advancedsectionsummaryStr);

        // Disks and removable media are one merged "storage" card/sheet
        View removableRoot = findViewById(R.id.removablestoragesectionl);
        if (removableRoot != null)
            removableRoot.setVisibility(View.GONE);
        TextView storageTitle = findViewById(R.id.storagesectionStr);
        if (storageTitle != null)
            storageTitle.setText(R.string.ui_storage);

        bindSectionCard(R.id.card_ui, R.id.userInterfaceSectionStr,
                R.id.userInterfaceDetails);
        bindSectionCard(R.id.card_board, R.id.cpusectionStr,
                R.id.cpusectionDetails);
        bindSectionCard(R.id.card_storage, R.id.storagesectionStr,
                R.id.storagesectionDetails, R.id.removableStoragesectionDetails);
        bindSectionCard(R.id.card_boot, R.id.bootsectionStr,
                R.id.bootsectionDetails);
        bindSectionCard(R.id.card_graphics, R.id.graphicssectionStr,
                R.id.graphicssectionDetails);
        bindSectionCard(R.id.card_audio, R.id.audiosectionStr,
                R.id.audiosectionDetails);
        bindSectionCard(R.id.card_network, R.id.networksectionStr,
                R.id.networksectionDetails);
        bindSectionCard(R.id.card_advanced, R.id.advancedSectionStr,
                R.id.advancedSectionDetails);

        hideSectionDetails(R.id.userInterfaceDetails, R.id.cpusectionDetails,
                R.id.storagesectionDetails, R.id.removableStoragesectionDetails,
                R.id.bootsectionDetails, R.id.graphicssectionDetails,
                R.id.audiosectionDetails, R.id.networksectionDetails,
                R.id.advancedSectionDetails);
    }

    private void hideSectionDetails(int... detailIds) {
        for (int id : detailIds) {
            View details = findViewById(id);
            if (details != null)
                details.setVisibility(View.GONE);
        }
    }

    private void bindSectionCard(int cardId, final int titleViewId, final int... detailIds) {
        View card = findViewById(cardId);
        if (card == null)
            return;
        card.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                openSectionSheet(titleViewId, detailIds);
            }
        });
    }

    private void openSectionSheet(int titleViewId, int... detailIds) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        final LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad, pad, pad);

        // Material 3 bottom-sheet drag handle so the sheet does not look like a bare panel.
        View handle = new View(this);
        GradientDrawable handleBg = new GradientDrawable();
        handleBg.setShape(GradientDrawable.RECTANGLE);
        handleBg.setColor(com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnSurfaceVariant,
                android.graphics.Color.GRAY));
        handleBg.setCornerRadius(2 * getResources().getDisplayMetrics().density);
        handle.setBackground(handleBg);
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(
                (int) (36 * getResources().getDisplayMetrics().density),
                (int) (4 * getResources().getDisplayMetrics().density));
        handleParams.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = (int) (12 * getResources().getDisplayMetrics().density);
        container.addView(handle, handleParams);

        TextView title = new TextView(this);
        TextView titleSource = findViewById(titleViewId);
        title.setText(titleSource != null ? titleSource.getText() : "");
        title.setTextSize(20);
        title.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnSurface, android.graphics.Color.BLACK));
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        container.addView(title);

        final ArrayList<View> movedViews = new ArrayList<>();
        final ArrayList<ViewGroup> originalParents = new ArrayList<>();
        final ArrayList<Integer> originalIndices = new ArrayList<>();

        for (int i = 0; i < detailIds.length; i++) {
            View details = findViewById(detailIds[i]);
            if (details == null)
                continue;
            if (i > 0 && detailIds.length > 1) {
                TextView divider = new TextView(this);
                divider.setText(R.string.ui_removable);
                divider.setTextSize(15);
                divider.setPadding(0, (int) (20 * getResources().getDisplayMetrics().density), 0,
                        (int) (4 * getResources().getDisplayMetrics().density));
                container.addView(divider);
            }
            ViewGroup parent = (ViewGroup) details.getParent();
            originalParents.add(parent);
            originalIndices.add(parent.indexOfChild(details));
            parent.removeView(details);
            details.setVisibility(View.VISIBLE);
            container.addView(details);
            movedViews.add(details);
        }

        NestedScrollView scroll = new NestedScrollView(this);
        scroll.addView(container);
        sheet.setContentView(scroll);
        sheet.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface dialog) {
                for (int i = 0; i < movedViews.size(); i++) {
                    View details = movedViews.get(i);
                    ViewGroup parent = (ViewGroup) details.getParent();
                    if (parent != null)
                        parent.removeView(details);
                    details.setVisibility(View.GONE);
                    ViewGroup originalParent = originalParents.get(i);
                    int index = Math.min(originalIndices.get(i), originalParent.getChildCount());
                    originalParent.addView(details, index);
                }
            }
        });
        sheet.show();
        BottomSheetBehavior<?> behavior = sheet.getBehavior();
        behavior.setSkipCollapsed(true);
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    private void enableListenersDelayed() {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                setupMiscOptions();
                setupNonRemovableDiskListeners();
                enableRemovableDiskListeners();
            }
        }, 500);
    }

    public void updateUISummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mUISectionSummary.setText("");
        else {
            String text = getString(R.string.display) + ": " + (getMachine().getEnableVNC() == 1 ? "VNC" : "SDL");
            if (getMachine().getEnableVNC() == 1) {
                text += ", " + getString(R.string.server);
                text += ": " + NetworkUtils.getVNCAddress(this) + ":" + Config.defaultVNCPort;
            }
            if (getMachine().getKeyboard() != null) {
                text += ", " + getString(R.string.keyboard) + ": " + getMachine().getKeyboard();
            }
            if (getMachine().getMouse() != null) {
                text += ", " + getString(R.string.mouse) + ": " + getMachine().getMouse();
            }
            mUISectionSummary.setText(text);
        }
    }

    private Machine getMachine() {
        return MachineController.getInstance().getMachine();
    }

    public void updateCPUSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mCPUSectionSummary.setText("");
        else {
            String text = "Machine Type: " + getMachine().getMachineType()
                    + ", CPU: " + getMachine().getCpu()
                    + ", " + getMachine().getCpuNum() + " CPU" + ((getMachine().getCpuNum() > 1) ? "s" : "")
                    + ", " + getMachine().getMemory() + " MB";
            if (mEnableMTTCG.isChecked())
                text = appendOption("Enable MTTCG", text);
            if (mEnableKVM.isChecked())
                text = appendOption("Enable KVM", text);
            if (mDisableACPI.isChecked())
                text = appendOption("Disable ACPI", text);
            if (mDisableHPET.isChecked())
                text = appendOption("Disable HPET", text);
            if (mDisableTSC.isChecked())
                text = appendOption("Disable TSC", text);
            mCPUSectionSummary.setText(text);
        }
    }

    public void updateStorageSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mStorageSectionSummary.setText("");
        else {
            String text = null;
            text = appendDriveFilename(getMachine().getHdaImagePath(), text, "HDA", false);
            text = appendDriveFilename(getMachine().getHdbImagePath(), text, "HDB", false);
            text = appendDriveFilename(getMachine().getHdcImagePath(), text, "HDC", false);
            text = appendDriveFilename(getMachine().getHddImagePath(), text, "HDD", false);

            if (Config.enableSharedFolder)
                text = appendDriveFilename(getMachine().getSharedFolderPath(), text,
                        getString(R.string.SharedFolder), false);

            if (text == null || text.equals("'"))
                text = "None";
            mStorageSectionSummary.setText(text);
        }
    }

    public void updateRemovableStorageSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mRemovableStorageSectionSummary.setText("");
        else {
            String text = null;

            text = appendDriveFilename(getMachine().getCdImagePath(), text, "CDROM", true);
            text = appendDriveFilename(getMachine().getFdaImagePath(), text, "FDA", true);
            text = appendDriveFilename(getMachine().getFdbImagePath(), text, "FDB", true);
            text = appendDriveFilename(getMachine().getSdImagePath(), text, "SD", true);


            if (text == null || text.equals(""))
                text = "None";

            mRemovableStorageSectionSummary.setText(text);
        }
    }

    public void updateBootSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mBootSectionSummary.setText("");
        else {
            String text = "Boot from: " + getMachine().getBootDevice();
            text = appendDriveFilename(getMachine().getKernel(), text, "kernel", false);
            text = appendDriveFilename(getMachine().getInitRd(), text, "initrd", false);
            text = appendDriveFilename(getMachine().getAppend(), text, "append", false);
            mBootSectionSummary.setText(text);
        }
    }

    private String appendDriveFilename(String driveFile, String text, String drive, boolean allowEmptyDrive) {

        String file = null;
        if (driveFile != null) {
            if ((driveFile.equals("") || driveFile.equals("None")) && allowEmptyDrive) {
                file = drive + ": Empty";
            } else if (!driveFile.equals("") && !driveFile.equals("None"))
                file = drive + ": " + FileUtils.getFilenameFromPath(driveFile);
        }
        if (text == null && file != null)
            text = file;
        else if (file != null)
            text += (", " + file);
        return text;
    }

    public void updateGraphicsSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mGraphicsSectionSummary.setText("");
        else {
            String text = "Video Card: " + getMachine().getVga();
            mGraphicsSectionSummary.setText(text);
        }
    }

    public void updateAudioSummary(boolean clear) {
        if (clear || getMachine() == null
                || mMachine.getSelectedItemPosition() < 2)
            mAudioSectionSummary.setText("");
        else {
            String soundCard = getMachine().getSoundCard();
            String text = getString(R.string.AudioCard) + ": " + (soundCard != null ? soundCard : "None");
            mAudioSectionSummary.setText(text);
        }
    }

    public void updateNetworkSummary(boolean clear) {
        if (clear || getMachine() == null
                || mMachine.getSelectedItemPosition() < 2)
            mNetworkSectionSummary.setText("");
        else {
            String netCfg = getMachine().getNetwork();
            String text = getString(R.string.Network) + ": " + (netCfg != null ? netCfg : "None");
            if (netCfg != null && !netCfg.equals("None")) {
                String nicCard = getMachine().getNetworkCard();
                text += ", " + getString(R.string.NicCard) + ": " + (nicCard != null ? nicCard : "None");
                text += ", " + getString(R.string.DNSServer) + ": " + mDNS.getText();
                String hostFWD = getMachine().getHostFwd();
                if (hostFWD != null && !hostFWD.equals(""))
                    text += ", " + getString(R.string.HostForward) + ": " + hostFWD;
            }
            mNetworkSectionSummary.setText(text);
        }
    }

    public void updateAdvancedSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mAdvancedSectionSummary.setText("");
        else {
            String text = "";
            if (getMachine().getExtraParams() != null
                    && !getMachine().getExtraParams().equals(""))
                text = getString(R.string.ExtraParams) + ": " + getMachine().getExtraParams();
            mAdvancedSectionSummary.setText(text);
        }
    }

    private String appendOption(String option, String text) {

        if (text == null && option != null)
            text = option;
        else if (option != null)
            text += (", " + option);
        return text;
    }

    private void triggerUpdateSpinner(final Spinner spinner) {

        final int position = (int) spinner.getSelectedItemId();
        spinner.setSelection(0);

        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                spinner.setSelection(position);
            }
        }, 100);
    }

    private void loadMachine() {

        setUserPressed(false);
        if (getMachine() == null) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() {
                loadMachineUI();
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        postLoadMachineUI();
                    }
                }, 1000);
                setCPUOptions();
                getMachine().addObserver(LimboActivity.this);
            }
        });
    }

    private void postLoadMachineUI() {

        // Restore the *persisted* enabled flags. Deriving them from the media path
        // (getCdImagePath() != null) meant a drive that was checked but has no
        // media - e.g. a CD-ROM with no ISO - was silently unchecked again on
        // every reload. The flag and the medium are independent by design.
        mFDAenable.setChecked(getMachine().isEnableFDA());
        mFDBenable.setChecked(getMachine().isEnableFDB());
        mCDenable.setChecked(getMachine().isEnableCDROM());
        mSDenable.setChecked(getMachine().isEnableSD());

        changeStatus(MachineController.getInstance().getCurrStatus());
        if (getMachine().getPaused() == 1) {
            enableNonRemovableDeviceOptions(false);
            enableRemovableDeviceOptions(false);
        } else {
            enableNonRemovableDeviceOptions(true);
            enableRemovableDeviceOptions(true);
        }
        setUserPressed(true);
        machineLoaded = false;
        mMachine.setEnabled(!MachineController.getInstance().isRunning());
    }

    private void loadMachineUI() {
        populateMachineType(getMachine().getMachineType());
        populateCPUs(getMachine().getCpu());
        populateNetDevices(getMachine().getNetworkCard());
        // Firmware and VGA lists depend on the guest architecture.  Rebuild them
        // every time a machine is loaded/created so an AArch64 machine can never
        // inherit the x86 (built-in BIOS / OVMF) firmware dropdown.
        populateFirmware();
        populateVGA();
        SpinnerAdapter.setDiskAdapterValue(mCPUNum, getMachine().getCpuNum() + "");
        SpinnerAdapter.setDiskAdapterValue(mRamSize, getMachine().getMemory() + "");
        seMachineDriveValue(FileType.KERNEL, getMachine().getKernel());
        seMachineDriveValue(FileType.INITRD, getMachine().getInitRd());
        if (getMachine().getAppend() != null)
            mAppend.setText(getMachine().getAppend());
        else
            mAppend.setText("");

        if (getMachine().getHostFwd() != null)
            mHOSTFWD.setText(getMachine().getHostFwd());
        else
            mHOSTFWD.setText("");

        if (getMachine().getExtraParams() != null)
            mExtraParams.setText(getMachine().getExtraParams());
        else
            mExtraParams.setText("");

        // CDROM
        seMachineDriveValue(FileType.CDROM, getMachine().getCdImagePath());

        // Floppy
        seMachineDriveValue(FileType.FDA, getMachine().getFdaImagePath());
        seMachineDriveValue(FileType.FDB, getMachine().getFdbImagePath());

        // SD Card
        seMachineDriveValue(FileType.SD, getMachine().getSdImagePath());

        // HDD
        seMachineDriveValue(FileType.HDA, getMachine().getHdaImagePath());
        seMachineDriveValue(FileType.HDB, getMachine().getHdbImagePath());
        seMachineDriveValue(FileType.HDC, getMachine().getHdcImagePath());
        seMachineDriveValue(FileType.HDD, getMachine().getHddImagePath());

        //sharedfolder
        seMachineDriveValue(FileType.SHARED_DIR, getMachine().getSharedFolderPath());

        // Advance
        SpinnerAdapter.setDiskAdapterValue(mBootDevices, getMachine().getBootDevice());
        syncFirmwareSelection();
        SpinnerAdapter.setDiskAdapterValue(mNetConfig, getMachine().getNetwork());
        SpinnerAdapter.setDiskAdapterValue(mVGAConfig, getMachine().getVga());
        SpinnerAdapter.setDiskAdapterValue(mSoundCard, getMachine().getSoundCard());
        SpinnerAdapter.setDiskAdapterValue(mUI, getMachine().getEnableVNC() == 1 ? "VNC" : "SDL");
        SpinnerAdapter.setDiskAdapterValue(mMouse, fixMouseValue(getMachine().getMouse()));
        SpinnerAdapter.setDiskAdapterValue(mKeyboard, getMachine().getKeyboard());

        // motherboard settings
        mDisableACPI.setChecked(getMachine().getDisableAcpi() == 1);
        mDisableHPET.setChecked(getMachine().getDisableHPET() == 1);
        if (LimboApplication.arch == Config.Arch.x86 || LimboApplication.arch == Config.Arch.x86_64)
            mDisableTSC.setChecked(getMachine().getDisableTSC() == 1);
        mEnableKVM.setChecked(getMachine().getEnableKVM() == 1);
        mEnableMTTCG.setChecked(getMachine().getEnableMTTCG() == 1);

        enableNonRemovableDeviceOptions(true);
        enableRemovableDeviceOptions(!MachineController.getInstance().isRunning());

        if (Config.enableSDLSound) {
            mSoundCard.setEnabled(getMachine().getEnableVNC() != 1 && getMachine().getPaused() == 0);
        } else
            mSoundCard.setEnabled(false);

        mMachine.setEnabled(false);
    }

    private String fixMouseValue(String mouse) {
        if (mouse != null) {
            if (mouse.startsWith("usb-tablet"))
                mouse += " " + getString(R.string.fixesMouseParen);
        }
        return mouse;
    }

    private synchronized void updateSummary() {
        updateUISummary(false);
        updateCPUSummary(false);
        updateStorageSummary(false);
        updateRemovableStorageSummary(false);
        updateGraphicsSummary(false);
        updateAudioSummary(false);
        updateNetworkSummary(false);
        updateBootSummary(false);
        updateAdvancedSummary(false);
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
                                    if (editorActivity) {
                                        createMachine(newName, arch);
                                    } else {
                                        creatingMachine = false;
                                        launchEditorForNewMachine(newName, arch);
                                    }
                                    return kotlin.Unit.INSTANCE;
                                }
                            },
                            new kotlin.jvm.functions.Function0<kotlin.Unit>() {
                                @Override public kotlin.Unit invoke() {
                                    if (creatingMachine && !editorActivity) {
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
                        if (creatingMachine && !editorActivity) {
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

    /** Remembers which drive asked for a new disk while the SAF folder picker runs. */
    private FileType pendingDiskFileType;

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

    /** Shared create-disk implementation, used by both the Compose dialog and any legacy path. */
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
                            updateDrive(fileType, result);
                        } else {
                            ToastUtils.toastLong(LimboActivity.this,
                                    getString(R.string.disk_create_failed, failure));
                        }
                    }
                });
            }
        }).start();
    }

    /** qemu-img accepts plain numbers, so 7.5 GB becomes "7.5G" and 20 becomes "20G". */
    private static String formatNumber(double value) {
        if (value == Math.rint(value))
            return String.valueOf((long) value);
        return String.valueOf(value);
    }

    public void changeImagesDir() {
        ToastUtils.toastLong(LimboActivity.this, getString(R.string.chooseDirToCreateImage));
        LimboFileManager.browse(LimboActivity.this, FileType.IMAGE_DIR, Config.OPEN_IMAGE_DIR_REQUEST_CODE);
    }

    // The system back key is owned by the OnBackPressedDispatcher: the NavHost
    // pops Compose pages, page-level BackHandlers run first, and the root
    // callback in setupBackNavigation() only handles the graph root. Do not
    // intercept KEYCODE_BACK here: dispatchKeyEvent()/onKeyDown() run before the
    // dispatcher, and swallowing the key there made back finish the editor (or
    // move the whole task to the background from Settings) instead of popping
    // one page.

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
                updateDrive(picked, file);
                // The spinner above is the hidden legacy tree; the visible
                // Compose editor reads the machine draft, so feed it too.
                applyPickedFile(picked, file);
                // Show the new medium immediately in the collapsed storage
                // card instead of waiting for the next onResume.
                updateSummary();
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
                updateDrive(browseFileType, file);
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

    private void updateDrive(FileType fileType, String diskValue) {
        //FIXME: sometimes the array adapters try to set invalid values
        if (fileType == null || diskValue == null) {
            return;
        }
        Spinner spinner = getSpinner(fileType);
        if (!diskValue.trim().isEmpty()) {
            if (SpinnerAdapter.getPositionFromSpinner(spinner, diskValue) < 0) {
                android.widget.SpinnerAdapter adapter = spinner.getAdapter();
                if (adapter instanceof ArrayAdapter) {
                    SpinnerAdapter.addItem(spinner, diskValue);
                }
            }
            notifyAction(MachineAction.INSERT_FAV, new Object[]{diskValue, fileType});
            seMachineDriveValue(fileType, diskValue);
        }
        int res = spinner.getSelectedItemPosition();
        if (res == 1) {
            spinner.setSelection(0);
        }
    }

    private ArrayAdapter getAdapter(FileType fileType) {
        Spinner spinner = getSpinner(fileType);
        return (ArrayAdapter) spinner.getAdapter();
    }

    private Spinner getSpinner(FileType fileType) {
        if (diskMapping.containsKey(fileType))
            return diskMapping.get(fileType).spinner;
        return null;
    }

    private MachineProperty getProperty(FileType fileType) {
        if (diskMapping.containsKey(fileType))
            return diskMapping.get(fileType).colName;
        return null;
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
        savePendingEditText();
        persistAdvancedParams();
        MachineController.getInstance().removeOnStatusChangeListener(this);
        Machine machine = getMachine();
        if (machine != null) {
            machine.deleteObserver(LimboActivity.this);
        }
        setViewListener(null);
        super.onDestroy();
    }

    private void populateRAM() {
        String[] arraySpinner = new String[4 * 256];
        arraySpinner[0] = 4 + "";
        for (int i = 1; i < arraySpinner.length; i++) {
            arraySpinner[i] = i * 8 + "";
        }
        ArrayAdapter<String> ramAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arraySpinner);
        ramAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mRamSize.setAdapter(ramAdapter);
        mRamSize.invalidate();
    }

    private void populateCPUNum() {
        String[] arraySpinner = new String[Config.MAX_CPU_NUM];
        for (int i = 0; i < arraySpinner.length; i++) {
            arraySpinner[i] = (i + 1) + "";
        }
        ArrayAdapter<String> cpuNumAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arraySpinner);
        cpuNumAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mCPUNum.setAdapter(cpuNumAdapter);
        mCPUNum.invalidate();
    }

    /** canonical firmware ids stored in the DB, independent of the UI language */
    private String[] mFirmwareValues = {"Default", "OVMF x64", "OVMF ia32"};

    private void populateFirmware() {
        boolean isArm64 = getMachine() != null
                ? Config.Arch.fromMachineArch(getMachine().getArch()) == Config.Arch.arm64
                : LimboApplication.arch == Config.Arch.arm64;
        ArrayList<String> labels = new ArrayList<>();
        if (isArm64) {
            // AArch64 has no built-in BIOS; only the ARM64 AAVMF UEFI firmware is valid.
            mFirmwareValues = new String[]{"AAVMF"};
            labels.add(getString(R.string.firmware_aavmf));
        } else {
            mFirmwareValues = new String[]{"Default", "OVMF x64", "OVMF ia32"};
            labels.add(getString(R.string.firmware_default));
            labels.add(getString(R.string.firmware_ovmf_x64));
            labels.add(getString(R.string.firmware_ovmf_ia32));
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, labels);
        adapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mFirmware.setAdapter(adapter);
    }

    private void syncFirmwareSelection() {
        if (getMachine() == null || mFirmware == null || mFirmware.getAdapter() == null)
            return;
        String value = getMachine().getFirmware();
        int index = 0;
        for (int i = 0; i < mFirmwareValues.length; i++) {
            if (mFirmwareValues[i].equals(value)) {
                index = i;
                break;
            }
        }
        mFirmware.setSelection(index, false);
    }

    private void populateBootDevices() {
        ArrayList<String> bootDevicesList = new ArrayList<>();
        bootDevicesList.add("Default");
        bootDevicesList.add("CDROM");
        bootDevicesList.add("Hard Disk");
        if (Config.enableEmulatedFloppy)
            bootDevicesList.add("Floppy");

        String[] arraySpinner = bootDevicesList.toArray(new String[0]);

        ArrayAdapter<String> bootDevAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arraySpinner);
        bootDevAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mBootDevices.setAdapter(bootDevAdapter);
        mBootDevices.invalidate();
    }

    private void populateNet() {
        String[] arraySpinner = {"None", "User", "TAP"};
        ArrayAdapter<String> netAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arraySpinner);
        netAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mNetConfig.setAdapter(netAdapter);
        mNetConfig.invalidate();
    }

    private void populateVGA() {
        ArrayList<String> arrList = ArchDefinitions.getVGAValues(this);
        ArrayAdapter<String> vgaAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        vgaAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mVGAConfig.setAdapter(vgaAdapter);
        mVGAConfig.invalidate();
    }

    private void populateKeyboardLayout() {
        ArrayList<String> arrList = ArchDefinitions.getKeyboardValues(this);
        ArrayAdapter<String> keyboardAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        keyboardAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mKeyboard.setAdapter(keyboardAdapter);
        mKeyboard.invalidate();
        //TODO: for now we use only English keyboard, add more layouts
        mKeyboard.setSelection(0);
    }

    private void populateMouse() {
        ArrayList<String> arrList = ArchDefinitions.getMouseValues(this);
        ArrayAdapter<String> mouseAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        mouseAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mMouse.setAdapter(mouseAdapter);
        mMouse.invalidate();
    }

    private void populateSoundcardConfig() {
        ArrayList<String> soundCards = new ArrayList<>();
        soundCards.add("None");
        soundCards.addAll(ArchDefinitions.getSoundcards(this));
        ArrayAdapter<String> sndAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, soundCards);
        sndAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mSoundCard.setAdapter(sndAdapter);
        mSoundCard.invalidate();
    }

    private void populateNetDevices(String nic) {
        ArrayList<String> networkCards = ArchDefinitions.getNetworkDevices(this);
        ArrayAdapter<String> nicCfgAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, networkCards);
        nicCfgAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mNetworkCard.setAdapter(nicCfgAdapter);
        mNetworkCard.invalidate();

        int pos = nicCfgAdapter.getPosition(nic);
        if (pos >= 0) {
            mNetworkCard.setSelection(pos);
        }
    }

    private void populateMachines(final String machineValue) {
        Thread thread = new Thread(new Runnable() {
            public void run() {
                final ArrayList<String> machinesList = ArchDefinitions.getMachineValues(LimboActivity.this);
                ArrayList<String> machinesDB = MachineController.getInstance().getStoredMachines();
                machinesList.addAll(machinesDB);
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        ArrayAdapter<String> machineAdapter = new ArrayAdapter<>(LimboActivity.this, R.layout.custom_spinner_item, machinesList);
                        machineAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
                        mMachine.setAdapter(machineAdapter);
                        mMachine.invalidate();
                        if (machineValue != null)
                            SpinnerAdapter.setDiskAdapterValue(mMachine, machineValue);
                    }
                });
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private void seMachineDriveValue(FileType fileType, final String diskValue) {
        Spinner spinner = getSpinner(fileType);
        if (spinner != null)
            SpinnerAdapter.setDiskAdapterValue(spinner, diskValue);
    }

    private void populateCPUs(String cpu) {
        ArrayList<String> arrList = ArchDefinitions.getCpuValues(this);
        ArrayAdapter<String> cpuAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        cpuAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mCPU.setAdapter(cpuAdapter);
        mCPU.invalidate();
        int pos = cpuAdapter.getPosition(cpu);
        if (pos >= 0) {
            mCPU.setSelection(pos);
        }
    }

    private void populateMachineType(String machineType) {
        ArrayList<String> arrList = ArchDefinitions.getMachineTypeValues(this);

        ArrayAdapter<String> machineTypeAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        machineTypeAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mMachineType.setAdapter(machineTypeAdapter);

        mMachineType.invalidate();
        int pos = machineTypeAdapter.getPosition(machineType);
        mMachineType.setSelection(Math.max(pos, 0));

    }

    private void populateUI() {
        ArrayList<String> arrList = ArchDefinitions.getUIValues();
        ArrayAdapter<String> uiAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        uiAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mUI.setAdapter(uiAdapter);
        mUI.invalidate();
    }

    public void populateDiskAdapter(final Spinner spinner, final FileType fileType, final boolean createOption) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                ArrayList<String> oldHDs = MachineFilePaths.getRecentFilePaths(fileType);
                final ArrayList<String> arraySpinner = new ArrayList<>();
                arraySpinner.add("None");
                if (createOption)
                    arraySpinner.add("New");
                arraySpinner.add(getString(R.string.open));
                final int index = arraySpinner.size();
                if (oldHDs != null) {
                    for (String file : oldHDs) {
                        if (file != null) {
                            arraySpinner.add(file);
                        }
                    }
                }
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        SpinnerAdapter adapter = new SpinnerAdapter(LimboActivity.this, R.layout.custom_spinner_item, arraySpinner, index);
                        adapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
                        spinner.setAdapter(adapter);
                        spinner.invalidate();
                    }
                });
            }
        });
        t.start();
    }

    // ---------------------------------------------------------------- home / editor UI

    private void setupHome() {
        // The legacy home list no longer exists in the layout: the Compose home
        // is the only home screen. Only the classic editor widgets stay behind
        // the Compose editor so their adapters keep working.
        mScrollLayout = findViewById(R.id.scroll_layout);
        mMachineRow = findViewById(R.id.machinel);
        mStatusRow = findViewById(R.id.statusm);
        mControlsRow = findViewById(R.id.controls_layout);
        mHomeLayout = null;
        mHomeList = null;
        mHomeEmpty = null;
        mFabNew = null;
        if (mScrollLayout != null)
            mScrollLayout.setVisibility(View.GONE);
        refreshHomeList();
        com.xiaoyumi.limbo.ui.MaterialDropdownHelper.attachAll(this, mScrollLayout);
        setupBottomNavigation();
        if (!editorActivity)
            setupComposeHome();
    }

    // ------------------------------------------------------- Jetpack Compose home

    private void setupComposeHome() {
        mComposeRoot = findViewById(R.id.compose_root);
        androidx.compose.ui.platform.ComposeView cv = findViewById(R.id.compose_view);
        if (mComposeRoot == null || cv == null)
            return;
        // The legacy home, overview, bottom bar and toolbar are replaced by one
        // Compose tree; the editor still uses the old window.
        if (mHomeLayout != null)
            mHomeLayout.setVisibility(View.GONE);
        if (mPerfLayout != null)
            mPerfLayout.setVisibility(View.GONE);
        if (mBottomNav != null)
            mBottomNav.setVisibility(View.GONE);
        Toolbar tb = findViewById(R.id.toolbar);
        if (tb != null)
            tb.setVisibility(View.GONE);
        mScrollLayout.setVisibility(View.GONE);
        mComposeRoot.setVisibility(View.VISIBLE);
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
        setupEditorWindow();
        // Editing must never touch the database: work on a detached copy that is
        // only written by the check button (back discards it).
        MachineController.getInstance().beginDraft();
        if (rootNavController == null || currentRoute() == null) {
            pendingComposeEditor = true;
        } else if (!ROUTE_EDITOR.equals(currentRoute())) {
            rootNavController.navigate(ROUTE_EDITOR);
        }
    }

    /** Hides everything the legacy editor window used to draw. */
    private void setupEditorWindow() {
        if (mHomeLayout != null)
            mHomeLayout.setVisibility(View.GONE);
        if (mPerfLayout != null)
            mPerfLayout.setVisibility(View.GONE);
        if (mBottomNav != null)
            mBottomNav.setVisibility(View.GONE);
        if (mScrollLayout != null)
            mScrollLayout.setVisibility(View.GONE);
        if (mMachineRow != null)
            mMachineRow.setVisibility(View.GONE);
        if (mStatusRow != null)
            mStatusRow.setVisibility(View.GONE);
        if (mControlsRow != null)
            mControlsRow.setVisibility(View.GONE);
        Toolbar tb = findViewById(R.id.toolbar);
        if (tb != null)
            tb.setVisibility(View.GONE);
        composeEditorVisible = true;
    }

    /** The qemu command line for whatever the editor currently shows, or null. */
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
        // Check button: flush any pending text field into the draft, then write
        // the whole machine back to the database in one go.
        savePendingEditText();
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

    /** Text waiting to be written when the "save as" document picker returns. */
    private static String pendingLogSave;

    /** Writes the pending log text into the document the user picked. */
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

    private int nextComposeDialogId = 0;

    /** Shows a Compose dialog attached to this window; returns a handle to dismiss it. */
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
        if (mComposeRoot != null) {
            mComposeRoot.setVisibility(View.VISIBLE);
            composeVisible = true;
        }
        if (mHomeLayout != null)
            mHomeLayout.setVisibility(View.GONE);
        if (mScrollLayout != null)
            mScrollLayout.setVisibility(View.GONE);
        if (mPerfLayout != null)
            mPerfLayout.setVisibility(View.GONE);
        if (mBottomNav != null)
            mBottomNav.setVisibility(View.GONE);
        Toolbar tb = findViewById(R.id.toolbar);
        if (tb != null)
            tb.setVisibility(View.GONE);
        applyEdgeToEdge(true);
        if (rootNavController == null || currentRoute() == null) {
            // the NavHost is not composed yet: navigate as soon as it binds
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

    // --------------------------------------------------------- root navigation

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
            // Only an editor that ends up back on home was popped by the graph: drop
            // the draft, never write it. Any other destination keeps the draft alive.
            editorOpening = false;
            if (!editorExiting)
                MachineController.getInstance().discardDraft();
        }
        updateRootBackCallback();
        boolean homeChromeMissing = mBottomNav != null && mBottomNav.getVisibility() != View.VISIBLE;
        if (ROUTE_HOME.equals(route) && previous != null && !ROUTE_HOME.equals(previous)
                && homeChromeMissing) {
            // The graph was popped by the system back key rather than by a page
            // button: put back the home chrome the other page had switched off.
            showHome();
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

    /** App language: "system" / "zh" / "en". Rebuilds the activity so every view adopts it. */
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

    // ------------------------------------------------------- bottom nav / overview

    private void setupBottomNavigation() {
        // The overview tab lives in Compose now; the legacy bottom bar is gone.
        mPerfLayout = null;
        mBottomNav = null;
        if (mBottomNav == null)
            return;
        mBottomNav.setOnItemSelectedListener(new com.google.android.material.navigation.NavigationBarView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@androidx.annotation.NonNull MenuItem item) {
                if (syncingNavSelection)
                    return true;
                int id = item.getItemId();
                if (id == R.id.nav_home) {
                    showHomeTab();
                    return true;
                }
                if (id == R.id.nav_performance) {
                    showPerformanceTab();
                    return true;
                }
                return false;
            }
        });
        com.google.android.material.button.MaterialButton stop = findViewById(R.id.perf_stop_btn);
        if (stop != null)
            stop.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    if (MachineController.getInstance().isRunning())
                        promptStopVMWithProgress();
                }
            });
        selectNavItem(R.id.nav_home);
        showHomeTab();
    }

    private void selectNavItem(int itemId) {
        if (mBottomNav == null)
            return;
        syncingNavSelection = true;
        mBottomNav.setSelectedItemId(itemId);
        syncingNavSelection = false;
    }

    private void showHomeTab() {
        perfMode = false;
        stopPerformanceUpdates();
        if (mPerfLayout != null)
            mPerfLayout.setVisibility(View.GONE);
        if (mHomeLayout != null) {
            mHomeLayout.setVisibility(View.VISIBLE);
            if (mScrollLayout != null)
                mScrollLayout.setVisibility(View.GONE);
            refreshHomeList();
        }
        if (getSupportActionBar() != null)
            getSupportActionBar().setTitle(R.string.app_name);
        if (mBottomNav != null)
            mBottomNav.setVisibility(View.VISIBLE);
        selectNavItem(R.id.nav_home);
    }

    private void showPerformanceTab() {
        if (!homeMode) {
            // the editor and the create page have no overview tab
            selectNavItem(R.id.nav_home);
            return;
        }
        perfMode = true;
        if (mHomeLayout != null)
            mHomeLayout.setVisibility(View.GONE);
        if (mScrollLayout != null)
            mScrollLayout.setVisibility(View.GONE);
        if (mPerfLayout != null)
            mPerfLayout.setVisibility(View.VISIBLE);
        if (getSupportActionBar() != null)
            getSupportActionBar().setTitle(R.string.tab_performance);
        selectNavItem(R.id.nav_performance);
        startPerformanceUpdates();
    }

    private void startPerformanceUpdates() {
        stopPerformanceUpdates();
        perfTick = new Runnable() {
            public void run() {
                refreshPerformance();
                perfHandler.postDelayed(this, 2000);
            }
        };
        perfHandler.post(perfTick);
    }

    private void stopPerformanceUpdates() {
        if (perfTick != null) {
            perfHandler.removeCallbacks(perfTick);
            perfTick = null;
        }
    }

    /** Reads the live figures on every call; nothing here is hard coded. */
    private void refreshPerformance() {
        if (!perfMode || mPerfLayout == null)
            return;

        long storageTotal = 0, storageFree = 0;
        try {
            StatFs statFs = new StatFs(Environment.getExternalStorageDirectory().getAbsolutePath());
            storageTotal = statFs.getTotalBytes();
            storageFree = statFs.getAvailableBytes();
        } catch (Throwable t) {
            Log.w(TAG, "Could not read storage stats", t);
        }
        bindUsage(R.id.perf_storage_ring, R.id.perf_storage_percent, R.id.perf_storage_total,
                R.id.perf_storage_used, R.id.perf_storage_free,
                storageTotal, Math.max(0, storageTotal - storageFree), storageFree);

        long memTotal = 0, memFree = 0;
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            memTotal = mi.totalMem;
            memFree = mi.availMem;
        } catch (Throwable t) {
            Log.w(TAG, "Could not read memory stats", t);
        }
        bindUsage(R.id.perf_memory_ring, R.id.perf_memory_percent, R.id.perf_memory_total,
                R.id.perf_memory_used, R.id.perf_memory_free,
                memTotal, Math.max(0, memTotal - memFree), memFree);

        TextView version = findViewById(R.id.perf_qemu_version);
        if (version != null) {
            String v = LimboApplication.getQemuVersionString();
            version.setText(v == null || v.trim().isEmpty() ? "—" : v.trim());
        }
        TextView arch = findViewById(R.id.perf_qemu_arch);
        if (arch != null)
            arch.setText(LimboApplication.arch == null ? getString(R.string.perf_not_running)
                    : String.valueOf(LimboApplication.arch));

        MachineController controller = MachineController.getInstance();
        TextView status = findViewById(R.id.perf_qemu_status);
        if (status != null)
            status.setText(getString(statusTextRes(controller.getCurrStatus())));

        boolean running = controller.isRunning();
        com.google.android.material.button.MaterialButton stop = findViewById(R.id.perf_stop_btn);
        if (stop != null)
            stop.setVisibility(running ? View.VISIBLE : View.GONE);

        TextView port = findViewById(R.id.perf_vnc_port);
        if (port != null)
            port.setText(String.valueOf(5900 + Config.defaultVNCPort));

        Machine machine = controller.getMachine();
        boolean vncRunning = running && machine != null && machine.getEnableVNC() == 1;
        View addrRow = findViewById(R.id.perf_vnc_address_row);
        if (addrRow != null)
            addrRow.setVisibility(vncRunning ? View.VISIBLE : View.GONE);
        TextView address = findViewById(R.id.perf_vnc_address);
        if (address != null && vncRunning)
            address.setText(com.xiaoyumi.limbo.network.NetworkUtils.getVNCAddress(this));
    }

    private void bindUsage(int ringId, int percentId, int totalId, int usedId, int freeId,
                           long total, long used, long free) {
        int pct = total > 0 ? (int) Math.round(used * 100.0 / total) : 0;
        com.google.android.material.progressindicator.CircularProgressIndicator ring = findViewById(ringId);
        if (ring != null) {
            ring.setMax(100);
            ring.setProgressCompat(pct, true);
        }
        TextView percent = findViewById(percentId);
        if (percent != null)
            percent.setText(pct + "%");
        TextView totalView = findViewById(totalId);
        if (totalView != null)
            totalView.setText(formatBytes(total));
        TextView usedView = findViewById(usedId);
        if (usedView != null)
            usedView.setText(formatBytes(used));
        TextView freeView = findViewById(freeId);
        if (freeView != null)
            freeView.setText(formatBytes(free));
    }

    private String formatBytes(long bytes) {
        double gb = bytes / 1024.0 / 1024.0 / 1024.0;
        if (gb >= 1)
            return String.format(Locale.US, "%.1f GB", gb);
        double mb = bytes / 1024.0 / 1024.0;
        return String.format(Locale.US, "%.1f MB", mb);
    }

    private int statusTextRes(MachineController.MachineStatus status) {
        if (status == null)
            return R.string.perf_not_running;
        switch (status) {
            case Running:
                return R.string.Running;
            case Paused:
            case Saving:
            case SaveCompleted:
                return R.string.Paused;
            case Stopped:
            case Ready:
                return R.string.Stopped;
            default:
                return R.string.perf_not_running;
        }
    }

    private void showHome() {
        homeMode = true;
        composeSettingsVisible = false;
        navigateHomeRoute();
        Toolbar tb = findViewById(R.id.toolbar);
        if (tb != null) {
            tb.setNavigationIcon(R.drawable.ic_limbo);
            tb.setNavigationOnClickListener(null);
        }
        editMode = false;
        pendingStartMachine = null;
        creatingMachine = false;
        machineNameSubmitted = false;
        if (savedRunningMachine != null && MachineController.getInstance().isRunning()) {
            notifyAction(MachineAction.LOAD_VM, savedRunningMachine);
            savedRunningMachine = null;
        }
        if (mComposeRoot != null) {
            mComposeRoot.setVisibility(View.VISIBLE);
            composeVisible = true;
            applyEdgeToEdge(true);
            if (mHomeLayout != null)
                mHomeLayout.setVisibility(View.GONE);
            if (mScrollLayout != null)
                mScrollLayout.setVisibility(View.GONE);
            if (mBottomNav != null)
                mBottomNav.setVisibility(View.GONE);
            Toolbar composeToolbar2 = findViewById(R.id.toolbar);
            if (composeToolbar2 != null)
                composeToolbar2.setVisibility(View.GONE);
            refreshHomeList();
        } else if (mHomeLayout != null) {
            mHomeLayout.setVisibility(View.VISIBLE);
            mScrollLayout.setVisibility(View.GONE);
            refreshHomeList();
        }
        if (mMachineRow != null) {
            mMachineRow.setVisibility(View.VISIBLE);
            mStatusRow.setVisibility(View.VISIBLE);
            mControlsRow.setVisibility(View.VISIBLE);
        }
        if (getSupportActionBar() != null)
            getSupportActionBar().setTitle(R.string.app_name);
        // leaving the editor always lands on the home tab, never on the overview
        perfMode = false;
        stopPerformanceUpdates();
        if (mPerfLayout != null)
            mPerfLayout.setVisibility(View.GONE);
        if (mBottomNav != null) {
            mBottomNav.setVisibility(View.VISIBLE);
            selectNavItem(R.id.nav_home);
        }
        invalidateOptionsMenu();
    }

    private boolean editorExiting;

    private void exitEditor() {
        // Any exit that did not go through composeFinishEditor() discards the draft.
        editorExiting = true;
        MachineController.getInstance().discardDraft();
        editorExiting = false;
        composeEditorVisible = false;
        editorOpening = false;
        savePendingEditText();
        if (editorActivity) {
            finish();
            return;
        }
        // Editing inside the main window: go straight back to the Compose home.
        showHome();
    }

    private void beginEditorForExistingMachine(String name) {
        MachineController controller = MachineController.getInstance();
        if (controller.isRunning()) {
            String runningName = controller.getMachineName();
            if (runningName != null && runningName.equals(name)) {
                ToastUtils.toastLong(this, getString(R.string.stopVmBeforeEdit));
                if (editorActivity)
                    finish();
                return;
            }
            savedRunningMachine = runningName;
            ToastUtils.toastShort(this, getString(R.string.editStoppedVmHint));
        } else {
            savedRunningMachine = null;
        }
        // LOAD_VM is dispatched on a worker thread, so MachineLoaded can arrive before
        // showEditor() has set editMode. The editor destination is declared up front so
        // the load always opens the draft, but the Compose page is still attached from
        // showEditor() only, never against a machine that has not been loaded yet.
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
        homeMode = false;
        composeSettingsVisible = false;
        editMode = true;
        Toolbar tb = findViewById(R.id.toolbar);
        if (tb != null) {
            tb.setNavigationIcon(R.drawable.ic_arrow_back);
            tb.setNavigationOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    exitEditor();
                }
            });
        }
        pendingStartMachine = null;
        perfMode = false;
        stopPerformanceUpdates();
        if (mComposeRoot != null) {
            mComposeRoot.setVisibility(View.VISIBLE);
            composeVisible = true;
            applyEdgeToEdge(true);
        }
        Toolbar composeToolbar = findViewById(R.id.toolbar);
        if (composeToolbar != null)
            composeToolbar.setVisibility(View.VISIBLE);
        if (mPerfLayout != null)
            mPerfLayout.setVisibility(View.GONE);
        if (mBottomNav != null)
            mBottomNav.setVisibility(View.GONE);
        if (mHomeLayout != null) {
            mHomeLayout.setVisibility(View.GONE);
            mScrollLayout.setVisibility(View.VISIBLE);
        }
        // the editor is a per-machine settings page: no machine picker, no runtime controls
        if (mMachineRow != null) {
            mMachineRow.setVisibility(View.GONE);
            mStatusRow.setVisibility(View.GONE);
            mControlsRow.setVisibility(View.GONE);
        }
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
            String name = getMachine() != null ? getMachine().getName() : null;
            getSupportActionBar().setTitle(name != null ? name : getString(R.string.edit_machine));
        }
        invalidateOptionsMenu();
        openComposeEditor();
    }

    private void refreshHomeList() {
        if (mHomeList == null)
            return;
        if (mHomeEmpty == null)
            return;
        mHomeList.removeAllViews();
        ArrayList<String> names = MachineController.getInstance().getStoredMachines();
        String runningName = MachineController.getInstance().isRunning()
                ? MachineController.getInstance().getMachineName() : null;
        mHomeEmpty.setVisibility(names.isEmpty() ? View.VISIBLE : View.GONE);
        float density = getResources().getDisplayMetrics().density;
        for (final String name : names) {
            Machine machine = MachineController.getInstance().getMachineByName(name);
            com.google.android.material.card.MaterialCardView card =
                    new com.google.android.material.card.MaterialCardView(this);
            card.setRadius(20 * density);
            card.setCardElevation(1 * density);
            card.setStrokeWidth((int) (1 * density));
            card.setStrokeColor(com.google.android.material.color.MaterialColors.getColor(
                    this, com.google.android.material.R.attr.colorOutlineVariant,
                    android.graphics.Color.LTGRAY));
            card.setCardBackgroundColor(com.google.android.material.color.MaterialColors.getColor(
                    this, com.google.android.material.R.attr.colorSurfaceContainer,
                    android.graphics.Color.WHITE));
            card.setClickable(true);
            card.setFocusable(true);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (20 * density);
            row.setPadding(pad, pad, pad, pad);

            TextView title = new TextView(this);
            title.setText(name);
            title.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge);
            title.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                    this, com.google.android.material.R.attr.colorOnSurface,
                    android.graphics.Color.BLACK));
            row.addView(title);

            TextView subtitle = new TextView(this);
            String detail = getString(R.string.home_tap_to_start);
            if (runningName != null && runningName.equals(name))
                detail = getString(R.string.runningVm) + " · " + getString(R.string.home_tap_to_start);
            if (machine != null && machine.getHdaImagePath() != null
                    && !machine.getHdaImagePath().trim().isEmpty()) {
                detail = detail + " · " + machine.getHdaImagePath();
            }
            subtitle.setText(detail);
            subtitle.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            subtitle.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                    this, com.google.android.material.R.attr.colorOnSurfaceVariant,
                    android.graphics.Color.GRAY));
            subtitle.setSingleLine(true);
            subtitle.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            subParams.topMargin = (int) (6 * density);
            row.addView(subtitle, subParams);

            card.addView(row);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = (int) (12 * density);
            mHomeList.addView(card, cardParams);

            if (runningName != null && !runningName.equals(name))
                card.setAlpha(0.45f);
            card.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    startMachineFromHome(name);
                }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View view) {
                    MachineController controller = MachineController.getInstance();
                    String runningName = controller.isRunning() ? controller.getMachineName() : null;
                    if (runningName != null && runningName.equals(name))
                        showRunningMachineMenu(name);
                    else
                        showMachineMenu(name);
                    return true;
                }
            });
        }
    }

    private void showMachineMenu(final String name) {
        final com.google.android.material.bottomsheet.BottomSheetDialog sheet =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this,
                        R.style.Theme_Limbo_BottomSheet);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText(name);
        title.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall);
        title.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnSurface, android.graphics.Color.BLACK));
        container.addView(title);

        LinearLayout editRow = new LinearLayout(this);
        editRow.setOrientation(LinearLayout.HORIZONTAL);
        editRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        editRow.setPadding(0, pad, 0, pad);
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        editRow.setBackgroundResource(tv.resourceId);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_settings);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(
                com.google.android.material.color.MaterialColors.getColor(
                        this, com.google.android.material.R.attr.colorOnSurfaceVariant,
                        android.graphics.Color.GRAY)));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                (int) (24 * getResources().getDisplayMetrics().density),
                (int) (24 * getResources().getDisplayMetrics().density));
        iconParams.rightMargin = pad;
        editRow.addView(icon, iconParams);
        TextView editText = new TextView(this);
        editText.setText(R.string.edit_machine);
        editText.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        editText.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnSurface, android.graphics.Color.BLACK));
        editRow.addView(editText, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        container.addView(editRow);

        LinearLayout deleteRow = new LinearLayout(this);
        deleteRow.setOrientation(LinearLayout.HORIZONTAL);
        deleteRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        deleteRow.setPadding(0, pad / 2, 0, pad / 2);
        android.util.TypedValue tvDelete = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tvDelete, true);
        deleteRow.setBackgroundResource(tvDelete.resourceId);

        ImageView deleteIcon = new ImageView(this);
        deleteIcon.setImageResource(R.drawable.ic_delete);
        int dangerColor = com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorError, android.graphics.Color.RED);
        deleteIcon.setImageTintList(android.content.res.ColorStateList.valueOf(dangerColor));
        LinearLayout.LayoutParams deleteIconParams = new LinearLayout.LayoutParams(
                (int) (24 * getResources().getDisplayMetrics().density),
                (int) (24 * getResources().getDisplayMetrics().density));
        deleteIconParams.rightMargin = pad;
        deleteRow.addView(deleteIcon, deleteIconParams);

        TextView deleteText = new TextView(this);
        deleteText.setText(R.string.DeleteMachine);
        deleteText.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        deleteText.setTextColor(dangerColor);
        deleteRow.addView(deleteText, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        container.addView(deleteRow);

        deleteRow.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                sheet.dismiss();
                confirmDeleteMachine(name);
            }
        });

        editRow.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                sheet.dismiss();
                editMachine(name);
            }
        });

        sheet.setContentView(container);
        sheet.show();
        com.google.android.material.bottomsheet.BottomSheetBehavior<?> behavior = sheet.getBehavior();
        behavior.setSkipCollapsed(true);
        behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
    }


    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private TextView runningMenuSection(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge);
        view.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorPrimary, android.graphics.Color.BLACK));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(20);
        params.bottomMargin = dp(4);
        view.setLayoutParams(params);
        return view;
    }

    private LinearLayout runningMenuRow(int iconRes, String title, String subtitle,
                                        View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        row.setBackgroundResource(tv.resourceId);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(
                com.google.android.material.color.MaterialColors.getColor(
                        this, com.google.android.material.R.attr.colorOnSurfaceVariant,
                        android.graphics.Color.GRAY)));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        iconParams.rightMargin = dp(20);
        row.addView(icon, iconParams);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        titleView.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnSurface, android.graphics.Color.BLACK));
        texts.addView(titleView);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subView = new TextView(this);
            subView.setText(subtitle);
            subView.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall);
            subView.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                    this, com.google.android.material.R.attr.colorOnSurfaceVariant,
                    android.graphics.Color.GRAY));
            subView.setSingleLine(true);
            subView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            subParams.topMargin = dp(2);
            texts.addView(subView, subParams);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (listener != null)
            row.setOnClickListener(listener);
        return row;
    }

    private boolean isLightColor(int color) {
        double luminance = (0.2126 * android.graphics.Color.red(color)
                + 0.7152 * android.graphics.Color.green(color)
                + 0.0722 * android.graphics.Color.blue(color)) / 255.0;
        return luminance > 0.62;
    }

    private com.google.android.material.button.MaterialButton runningMenuIconButton(int iconRes,
                                                                                    String description) {
        // Filled M3 icon button. The fill and the glyph are picked from the
        // actual palette luminance, so a light primary (night theme) still
        // yields a visible dark glyph instead of white-on-white.
        com.google.android.material.button.MaterialButton button =
                new com.google.android.material.button.MaterialButton(this);
        button.setIconResource(iconRes);
        button.setIconGravity(com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setText("");
        button.setContentDescription(description);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(0, 0, 0, 0);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setCornerRadius(dp(24));
        int primary = com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorPrimary, android.graphics.Color.BLUE);
        int onPrimary = com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnPrimary, android.graphics.Color.WHITE);
        int glyph = isLightColor(primary) ? android.graphics.Color.BLACK : onPrimary;
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary));
        button.setIconTint(android.content.res.ColorStateList.valueOf(glyph));
        button.setStrokeWidth(0);
        button.setRippleColor(android.content.res.ColorStateList.valueOf(onPrimary));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(48), dp(48));
        params.leftMargin = dp(12);
        button.setLayoutParams(params);
        return button;
    }

    private void showRunningMachineMenu(final String name) {
        final com.google.android.material.bottomsheet.BottomSheetDialog sheet =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this,
                        R.style.Theme_Limbo_BottomSheet);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(8), dp(24), dp(32));

        TextView title = new TextView(this);
        title.setText(name);
        title.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall);
        title.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnSurface, android.graphics.Color.BLACK));
        container.addView(title);

        TextView state = new TextView(this);
        state.setText(getString(R.string.runningVm));
        state.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall);
        state.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorPrimary, android.graphics.Color.BLACK));
        container.addView(state);

        container.addView(runningMenuSection(getString(R.string.run_menu_manage)));
        LinearLayout connect = runningMenuRow(R.drawable.ic_screen,
                getString(R.string.run_menu_connect), getString(R.string.run_menu_connect_desc),
                new OnClickListener() {
                    public void onClick(View v) {
                        sheet.dismiss();
                        connectToRunningMachine(name);
                    }
                });
        container.addView(connect);

        container.addView(runningMenuSection(getString(R.string.run_menu_options)));
        container.addView(runningMenuRow(R.drawable.ic_shutdown,
                getString(R.string.run_menu_power), getString(R.string.run_menu_power_desc),
                new OnClickListener() {
                    public void onClick(View v) {
                        sheet.dismiss();
                        showRunningPowerDialog();
                    }
                }));
        container.addView(runningMenuRow(R.drawable.ic_screen,
                getString(R.string.run_menu_screenshot), getString(R.string.run_menu_screenshot_desc),
                new OnClickListener() {
                    public void onClick(View v) {
                        sheet.dismiss();
                        takeVmScreenshot();
                    }
                }));
        container.addView(runningMenuRow(R.drawable.ic_terminal,
                getString(R.string.run_menu_console), getString(R.string.run_menu_console_desc),
                new OnClickListener() {
                    public void onClick(View v) {
                        sheet.dismiss();
                        if (!LimboSettingsManager.getEnableQmp(LimboActivity.this)) {
                            ToastUtils.toastShort(LimboActivity.this, getString(R.string.run_menu_qmp_required));
                            return;
                        }
                        com.xiaoyumi.limbo.compose.ComposeMonitorHost.show(LimboActivity.this);
                    }
                }));
        container.addView(runningMenuRow(R.drawable.ic_pause,
                getString(R.string.run_menu_pause), null,
                new OnClickListener() {
                    public void onClick(View v) {
                        sheet.dismiss();
                        LimboActivityCommon.promptPause(LimboActivity.this, viewListener);
                    }
                }));

        container.addView(runningMenuSection(getString(R.string.run_menu_media)));
        Machine runningMachine = MachineController.getInstance().getMachine();
        boolean cdEnabled = runningMachine != null
                && (runningMachine.isEnableCDROM()
                || (runningMachine.getCdImagePath() != null
                && !runningMachine.getCdImagePath().trim().isEmpty()));
        LinearLayout cdRow = runningMenuRow(R.drawable.ic_cdrom,
                getString(R.string.run_menu_cdrom),
                cdEnabled ? currentCdRomLabel() : getString(R.string.run_menu_cdrom_disabled),
                cdEnabled ? new OnClickListener() {
                    public void onClick(View v) {
                        pickRemovableMedia("cd0", true);
                    }
                } : null);
        if (cdEnabled) {
            com.google.android.material.button.MaterialButton eject =
                    runningMenuIconButton(R.drawable.ic_eject, getString(R.string.run_menu_eject));
            eject.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    ejectRemovableDevice("cd0", true);
                }
            });
            cdRow.addView(eject);
        } else {
            cdRow.setAlpha(0.45f);
        }
        container.addView(cdRow);
        if (cdRow.getChildCount() > 1 && cdRow.getChildAt(1) instanceof LinearLayout) {
            LinearLayout texts = (LinearLayout) cdRow.getChildAt(1);
            if (texts.getChildCount() > 1 && texts.getChildAt(1) instanceof TextView)
                cdRomSubtitleView = (TextView) texts.getChildAt(1);
        }

        container.addView(runningMenuRow(R.drawable.ic_drives,
                getString(R.string.run_menu_other_devices), null,
                new OnClickListener() {
                    public void onClick(View v) {
                        sheet.dismiss();
                        showOtherRemovableDeviceDialog();
                    }
                }));

        sheet.setContentView(container);
        sheet.show();
        com.google.android.material.bottomsheet.BottomSheetBehavior<?> behavior = sheet.getBehavior();
        behavior.setSkipCollapsed(true);
        behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
    }

    private void refreshCdRomSubtitle() {
        if (cdRomSubtitleView != null)
            cdRomSubtitleView.setText(currentCdRomLabel());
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

    private void showRunningPowerDialog() {
        final java.util.List<String> items = java.util.Arrays.asList(
                getString(R.string.ShutdownVM), getString(R.string.ResetVM));
        final int[] holderIdRef = new int[1];
        holderIdRef[0] = composeShowDialog(new com.xiaoyumi.limbo.compose.LimboDialogContent() {
            @Override
            public void Render(androidx.compose.runtime.Composer composer, int changed) {
                com.xiaoyumi.limbo.compose.ComposeDialogsKt.ChoiceDialog(
                    getString(R.string.run_menu_power), items, -1,
                    new kotlin.jvm.functions.Function1<Integer, kotlin.Unit>() {
                        @Override public kotlin.Unit invoke(Integer which) {
                            composeDismissDialog(holderIdRef[0]);
                            if (which == 0)
                                LimboActivityCommon.promptStopVM(LimboActivity.this, viewListener);
                            else
                                LimboActivityCommon.resetVM(LimboActivity.this, viewListener);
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
                            refreshCdRomSubtitle();
                            refreshHomeList();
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
                            refreshCdRomSubtitle();
                            refreshHomeList();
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
                            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                                public void run() { refreshHomeList(); }
                            }, 300);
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

    // No onBackPressed() override on purpose: with a legacy target the framework
    // delivers the system back key to ComponentActivity, which hands it to the
    // OnBackPressedDispatcher. Overriding it here bypassed the dispatcher, so the
    // NavHost callback and every Compose BackHandler were never consulted and a
    // back press looked like the task was being destroyed.

    private androidx.activity.OnBackPressedCallback rootBackCallback;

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
                // Fallbacks only: normally this callback is disabled on any page
                // deeper than the graph root.
                if (composeSettingsVisible) {
                    composeCloseSettings();
                } else if (composeEditorVisible) {
                    exitEditor();
                } else if (perfMode) {
                    showHomeTab();
                } else {
                    moveTaskToBack(true);
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, rootBackCallback);
    }

    /** Enables the root callback only while the graph is showing its start page. */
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
        invalidateOptionsMenu();
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.clear();
        if (homeMode) {
            menu.add(0, HELP, 0, R.string.help).setIcon(R.drawable.ic_help);
            menu.add(0, INSTALL, 0, R.string.InstallRoms).setIcon(R.drawable.ic_install);
            if (!MachineController.getInstance().isRunning()) {
                menu.add(0, CREATE, 0, R.string.CreateMachine).setIcon(R.drawable.ic_machinetype);
                menu.add(0, DELETE, 0, R.string.DeleteMachine).setIcon(R.drawable.ic_delete);
                menu.add(0, EXPORT, 0, R.string.ExportMachines).setIcon(R.drawable.ic_exportvms);
                menu.add(0, IMPORT, 0, R.string.ImportMachines).setIcon(R.drawable.ic_importvms);
            }
            menu.add(0, IMPORT_BIOS_FILE, 0, R.string.ImportBIOSFile).setIcon(R.drawable.ic_importvms);
            menu.add(0, SETTINGS, 0, R.string.Settings).setIcon(R.drawable.ic_settings);
            menu.add(0, TOOLS, 0, R.string.advancedTools).setIcon(R.drawable.ic_advanced);
            menu.add(0, VIEWLOG, 0, R.string.ViewLog).setIcon(android.R.drawable.ic_menu_view);
            menu.add(0, CHANGELOG, 0, R.string.Changelog).setIcon(android.R.drawable.ic_menu_help);
            menu.add(0, LICENSE, 0, R.string.License).setIcon(android.R.drawable.ic_menu_help);
            menu.add(0, QUIT, 0, R.string.Exit).setIcon(android.R.drawable.ic_lock_power_off);
            for (int i = 0; i < 2; i++)
                menu.getItem(i).setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
            tintMenuIcons(menu);
            return true;
        }
        if (editMode) {
            menu.add(0, DONE, 0, R.string.done).setIcon(R.drawable.ic_check)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
            return true;
        }
        menu.add(0, HELP, 0, R.string.help).setIcon(R.drawable.ic_help);
        menu.add(0, INSTALL, 0, R.string.InstallRoms).setIcon(R.drawable.ic_install);
        if(!MachineController.getInstance().isRunning()) {
            menu.add(0, CREATE, 0, R.string.CreateMachine).setIcon(R.drawable.ic_machinetype);
            menu.add(0, DELETE, 0, R.string.DeleteMachine).setIcon(R.drawable.ic_delete);
            menu.add(0, EXPORT, 0, R.string.ExportMachines).setIcon(R.drawable.ic_exportvms);
            menu.add(0, IMPORT, 0, R.string.ImportMachines).setIcon(R.drawable.ic_importvms);
        }
        menu.add(0, IMPORT_BIOS_FILE, 0, R.string.ImportBIOSFile).setIcon(R.drawable.ic_importvms);
        menu.add(0, SETTINGS, 0, R.string.Settings).setIcon(R.drawable.ic_settings);
        menu.add(0, TOOLS, 0, R.string.advancedTools).setIcon(R.drawable.ic_advanced);
        menu.add(0, VIEWLOG, 0, R.string.ViewLog).setIcon(android.R.drawable.ic_menu_view);
        menu.add(0, HELP, 0, R.string.help).setIcon(R.drawable.ic_help);
        menu.add(0, CHANGELOG, 0, R.string.Changelog).setIcon(android.R.drawable.ic_menu_help);
        menu.add(0, LICENSE, 0, R.string.License).setIcon(android.R.drawable.ic_menu_help);
        menu.add(0, QUIT, 0, R.string.Exit).setIcon(android.R.drawable.ic_lock_power_off);

        for (int i = 0; i < 2; i++) {
            menu.getItem(i).setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        }
        // The menu icons are vectors filled with @color/limbo_icon (a dark grey), which is
        // unreadable on the colorPrimary toolbar. Tint every item with colorOnPrimary so the
        // glyphs follow the bar instead of staying grey.
        tintMenuIcons(menu);
        return true;
    }

    private void tintMenuIcons(Menu menu) {
        int toolbarIconColor = com.google.android.material.color.MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnPrimary, android.graphics.Color.WHITE);
        for (int i = 0; i < menu.size(); i++) {
            android.graphics.drawable.Drawable icon = menu.getItem(i).getIcon();
            if (icon != null) {
                android.graphics.drawable.Drawable tinted =
                        androidx.core.graphics.drawable.DrawableCompat.wrap(icon.mutate());
                androidx.core.graphics.drawable.DrawableCompat.setTint(tinted, toolbarIconColor);
                menu.getItem(i).setIcon(tinted);
            }
        }
    }

    @Override
    public boolean onOptionsItemSelected(final MenuItem item) {

        super.onOptionsItemSelected(item);
        if (item.getItemId() == DONE || item.getItemId() == android.R.id.home) {
            if (!homeMode) {
                exitEditor();
            }
            return true;
        }
        if (item.getItemId() == INSTALL) {
            Installer.installFiles(this, true);
        } else if (item.getItemId() == DELETE) {
            promptDeleteMachine();
        } else if (item.getItemId() == CREATE) {
            if (homeMode) {
                creatingMachine = true;
                machineNameSubmitted = false;
            }
            promptMachineName(this);
        } else if (item.getItemId() == SETTINGS) {
            showSettings();
        } else if (item.getItemId() == TOOLS) {
            LimboActivityCommon.goToURL(this, Config.toolsLink);
        } else if (item.getItemId() == EXPORT) {
            MachineExporter.promptExport(this);
        } else if (item.getItemId() == IMPORT) {
            MachineImporter.promptImportMachines(this);
        } else if (item.getItemId() == IMPORT_BIOS_FILE) {
            BIOSImporter.promptImportBIOSFile(this);
        } else if (item.getItemId() == HELP) {
            Help.showHelp(this);
        } else if (item.getItemId() == VIEWLOG) {
            Logger.viewLimboLog(LimboActivity.this);
        } else if (item.getItemId() == CHANGELOG) {
            LimboActivityCommon.showChangelog(LimboActivity.this);
        } else if (item.getItemId() == LICENSE) {
            promptLicense();
        } else if (item.getItemId() == QUIT) {
            exit();
        }
        return true;
    }

    private void showSettings() {
        Intent i = new Intent(this, LimboSettingsManager.class);
        startActivity(i);
    }

    public void promptDeleteMachine() {
        if (getMachine() == null) {
            ToastUtils.toastShort(this, getString(R.string.NoMachineSelected));
            return;
        }
        final String name = getMachine().getName();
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
                            onDeleteMachine();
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



    public void onPause() {
        MachineController.stopCrashWatchdog();
        stopPerformanceUpdates();
        com.xiaoyumi.limbo.compose.ComposeMonitorHost.dismissActive();
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        View currentView = getCurrentFocus();
        if (currentView instanceof EditText) {
            currentView.setFocusable(false);
        }
        persistAdvancedParams();
        super.onPause();
    }

    /** the advanced field is only dispatched on a focus change, so make sure it is stored on the way out */
    private void persistAdvancedParams() {
        if (getMachine() == null || mExtraParams == null)
            return;
        String value = mExtraParams.getText().toString();
        String stored = getMachine().getExtraParams();
        if (!value.equals(stored == null ? "" : stored))
            notifyFieldChange(MachineProperty.EXTRA_PARAMS, value);
    }

    public void onResume() {
        super.onResume();
        MachineController.startCrashWatchdog();
        if (MachineController.consumePendingCrash())
            showQemuCrashDialog();
        com.xiaoyumi.limbo.compose.ComposeDialogHost.INSTANCE.dismissBusy(this);
        if (homeMode && mHomeList != null)
            refreshHomeList();
        if (perfMode)
            startPerformanceUpdates();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                updateValues();
                if(libLoaded)
                    notifyAction(MachineAction.IGNORE_BREAKPOINT_INVALIDATION, LimboSettingsManager.getIgnoreBreakpointInvalidation(LimboActivity.this));
            }
        }, 1000);

    }

    private void updateValues() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        changeStatus(MachineController.getInstance().getCurrStatus());
                        updateRemovableDiskValues();
                        updateSummary();
                    }
                });
            }
        });
        t.start();
    }

    private void updateRemovableDiskValues() {
        if (getMachine() != null) {
            disableRemovableDiskListeners();
            updateDrive(FileType.CDROM, getMachine().getCdImagePath());
            updateDrive(FileType.FDA, getMachine().getFdaImagePath());
            updateDrive(FileType.FDB, getMachine().getFdbImagePath());
            updateDrive(FileType.SD, getMachine().getSdImagePath());
            enableRemovableDiskListeners();
        }
    }

    public boolean isLandscapeOrientation(Activity activity) {
        Display display = activity.getWindowManager().getDefaultDisplay();
        Point screenSize = new Point();
        display.getSize(screenSize);
        return screenSize.x >= screenSize.y;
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
                changeStatus(status);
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
                // Leave the editor the failed create may have opened and tell the
                // user with the Compose snackbar instead of a toast.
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
                if (!editorActivity && !homeMode)
                    break;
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
                loadMachine();
                if (editMode && getSupportActionBar() != null && getMachine() != null)
                    getSupportActionBar().setTitle(getMachine().getName());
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
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        invalidateOptionsMenu();
                        changeStatus(MachineController.getInstance().getCurrStatus());
                    }
                }, 1000);
                break;
            case MachinesImported:
                onMachinesImported((ArrayList<Machine>) o);
                break;
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                updateSummary();
            }
        });
    }


    private void onMachinesImported(ArrayList<Machine> machines) {
        populateAttributesUI();
        setupMiscOptions();
        setupNonRemovableDiskListeners();
        enableRemovableDiskListeners();
        updateFavAdapters();
        LimboActivityCommon.promptMachinesImported(this, machines);
    }

    private void updateFavAdapters() {
        mHDA.getAdapter().getCount();
        mHDB.getAdapter().getCount();
        mHDC.getAdapter().getCount();
        mHDD.getAdapter().getCount();
        mCD.getAdapter().getCount();
        mFDA.getAdapter().getCount();
        mFDB.getAdapter().getCount();
        mSD.getAdapter().getCount();
        mKernel.getAdapter().getCount();
        mInitrd.getAdapter().getCount();
    }

    @Override
    public void update(Observable observable, final Object o) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Object [] params = (Object[] ) o;
                if (params[0] instanceof MachineProperty) {
                    MachineProperty property = (MachineProperty) params[0];
                    if (property == MachineProperty.UI) {
                        if (getMachine().getEnableVNC() != 1)
                            mSoundCard.setEnabled(true);
                        else
                            mSoundCard.setEnabled(true);
                    }
                }
                updateSummary();
            }
        });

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

    static class DiskInfo {
        public CheckBox enableCheckBox;
        public Spinner spinner;
        public MachineProperty colName;

        public DiskInfo(Spinner spinner, CheckBox enableCheckbox, MachineProperty dbColName) {
            this.spinner = spinner;
            this.enableCheckBox = enableCheckbox;
            this.colName = dbColName;
        }
    }

}
