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

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.util.Log;
import android.webkit.MimeTypeMap;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewTreeLifecycleOwner;
import androidx.savedstate.ViewTreeSavedStateRegistryOwner;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.compose.ComposeFilePickerKt;
import com.xiaoyumi.limbo.compose.FilePickerBridge;
import com.xiaoyumi.limbo.machine.Machine.FileType;
import com.xiaoyumi.limbo.toast.ToastUtils;

import java.io.File;
import java.util.HashMap;

/**
 * In-app file browser. The page itself is the Compose screen in
 * ComposeFilePicker.kt; this Activity only keeps the legacy entry points
 * (browse / ASF intents) and the result contract the editor and the SDL
 * drive picker already rely on.
 */
public class LimboFileManager extends AppCompatActivity {

    private static final int REQUEST_WRITE_PERMISSION = 1001;
    private static String TAG = "FileManager";
    private FileType fileType;
    private ComposeView composeView;

    public static void browse(Activity activity, FileType fileType, int requestCode) {

        String lastDir = getLastDir(activity, fileType);

        String state = Environment.getExternalStorageState();
        if (!Environment.MEDIA_MOUNTED.equals(state)) {
            ToastUtils.toastShort(activity, activity.getResources().getString(R.string.sdcardNotMounted));
            return;
        }

        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.LOLLIPOP // device is old
                || LimboSettingsManager.getEnableLegacyFileManager(activity) // app configuration ASF is disallowed
                || fileType == FileType.SHARED_DIR //TODO: allow sd card access for SHARED DIR (called from c-jni and create the readdir() dirent structs)
        ) {
            LimboFileManager.promptLegacyStorageAccess(activity, fileType, requestCode, lastDir);
        } else { // we use Android ASF to open the file (sd card supported)
            try {
                LimboFileManager.promptOpenFileASF(activity, fileType, getASFFileManagerRequestCode(requestCode), lastDir);

            } catch (Exception ex) {
                Log.e(TAG, "Using Legacy File Manager due to exception :" + ex.getMessage());
                //XXX; some device vendors don't have proper Android Storage Framework so we fallback to legacy file manager (sd card not supported)
                LimboFileManager.promptLegacyStorageAccess(activity, fileType, requestCode, lastDir);
            }
        }
    }

    private static String getLastDir(Context context, FileType fileType) {
        if (fileType == FileType.SHARED_DIR) {
            return LimboSettingsManager.getSharedDir(context);
        } else if (fileType == FileType.EXPORT_DIR || fileType == FileType.IMPORT_FILE) {
            return LimboSettingsManager.getExportDir(context);
        } else if (fileType == FileType.IMAGE_DIR) {
            return LimboSettingsManager.getImagesDir(context);
        }
        return LimboSettingsManager.getLastDir(context);
    }

    private static int getASFFileManagerRequestCode(int requestCode) {
        switch (requestCode) {
            case Config.OPEN_IMAGE_FILE_REQUEST_CODE:
                return Config.OPEN_IMAGE_FILE_ASF_REQUEST_CODE;
            case Config.OPEN_IMAGE_DIR_REQUEST_CODE:
                return Config.OPEN_IMAGE_DIR_ASF_REQUEST_CODE;
            case Config.OPEN_SHARED_DIR_REQUEST_CODE:
                return Config.OPEN_SHARED_DIR_ASF_REQUEST_CODE;
            case Config.OPEN_EXPORT_DIR_REQUEST_CODE:
                return Config.OPEN_EXPORT_DIR_ASF_REQUEST_CODE;
            case Config.OPEN_IMPORT_FILE_REQUEST_CODE:
                return Config.OPEN_IMPORT_FILE_ASF_REQUEST_CODE;
            case Config.OPEN_IMPORT_BIOS_FILE_REQUEST_CODE:
                return Config.OPEN_IMPORT_BIOS_FILE_ASF_REQUEST_CODE;
            case Config.OPEN_LOG_FILE_DIR_REQUEST_CODE:
                return Config.OPEN_LOG_FILE_DIR_ASF_REQUEST_CODE;
            default:
                return requestCode;
        }
    }

    public static void promptLegacyStorageAccess(Activity activity, FileType fileType, int requestCode, String lastDir) {

        try {
            HashMap<String, String> filterExt = getFileExt(fileType);

            Intent i = getFileManIntent(activity);
            Bundle b = new Bundle();
            if (lastDir != null && !lastDir.startsWith("content://"))
                b.putString("lastDir", lastDir);
            b.putSerializable("fileType", fileType);
            b.putSerializable("filterExt", filterExt);
            i.putExtras(b);
            activity.startActivityForResult(i, requestCode);
        } catch (Exception e) {
            Log.e(TAG, "Error while starting Filemanager: " + e.getMessage());
        }
    }

    public static Intent getFileManIntent(Activity activity) {
        return new Intent(activity, com.xiaoyumi.limbo.main.LimboFileManager.class);
    }

    protected static void promptOpenFileASF(Activity context, FileType fileType, int requestCode, String lastDir) {
        Intent intent = null;
        if (isFileTypeDirectory(fileType))
            intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        else
            intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);

        intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);

        intent.putExtra("android.content.extra.SHOW_ADVANCED", true);

        intent.putExtra(Intent.EXTRA_LOCAL_ONLY, true);

        if (!isFileTypeDirectory(fileType)) {
            String[] fileMimeTypes = getFileMimeTypes(fileType);
            if (fileMimeTypes != null) {
                for (String fileMimeType : fileMimeTypes) {
                    intent.setType(fileMimeType);
                }
            }
        }


        if (lastDir != null && lastDir.startsWith("content://")) {
            Uri uri = Uri.parse(lastDir);
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, uri);
        }

        context.startActivityForResult(intent, requestCode);
    }

    private static boolean isFileTypeDirectory(FileType fileType) {
        return (fileType == FileType.SHARED_DIR || fileType == FileType.EXPORT_DIR
                || fileType == FileType.IMAGE_DIR || fileType == FileType.LOG_DIR);

    }

    private static String[] getFileMimeTypes(FileType fileType) {
        if (fileType == FileType.IMPORT_FILE)
            return new String[]{MimeTypeMap.getSingleton().getMimeTypeFromExtension("csv")};
        else
            return new String[]{"*/*"};
    }

    private static HashMap<String, String> getFileExt(FileType fileType) {
        HashMap<String, String> filterExt = new HashMap<>();

        if (fileType == FileType.IMPORT_FILE)
            filterExt.put("csv", "csv");

        return filterExt;
    }

    public static String getMimeType(String url) {
        String type = null;
        String extension = MimeTypeMap.getFileExtensionFromUrl(url);
        if (extension != null) {
            type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
        }
        return type;
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);

        Bundle b = this.getIntent().getExtras();
        String lastDirectory = b == null ? null : b.getString("lastDir");
        fileType = b == null ? null : (FileType) b.getSerializable("fileType");
        @SuppressWarnings("unchecked")
        HashMap<String, String> filter = b == null ? null : (HashMap<String, String>) b.getSerializable("filterExt");
        if (filter == null)
            filter = new HashMap<>();

        boolean directoryMode = isFileTypeDirectory(fileType);
        String storageRoot = Environment.getExternalStorageDirectory().getPath();
        // Picking a file always begins at shared storage; remembering a folder
        // for file picks only ever led to stale or unreadable locations.
        if (!directoryMode)
            lastDirectory = storageRoot;
        if (lastDirectory == null)
            lastDirectory = storageRoot;
        File start = new File(lastDirectory);
        String canonicalStart = canonicalPath(start);
        String canonicalRoot = canonicalPath(new File(storageRoot));
        if (!start.isDirectory() || !start.exists()
                || !canonicalStart.startsWith(canonicalRoot))
            lastDirectory = storageRoot;

        composeView = new ComposeView(this);
        ViewTreeLifecycleOwner.set(composeView, this);
        ViewTreeSavedStateRegistryOwner.set(composeView, this);
        setContentView(composeView);

        FilePickerBridge.INSTANCE.getGranted().setValue(hasWritePermission());
        ComposeFilePickerKt.attachFilePicker(composeView, this, lastDirectory, directoryMode, filter);
    }

    private static String canonicalPath(File file) {
        try {
            return file.getCanonicalPath();
        } catch (Exception e) {
            return file.getAbsolutePath();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        composeView = null;
    }

    public boolean hasWritePermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    public void requestStoragePermission() {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                REQUEST_WRITE_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_WRITE_PERMISSION) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            FilePickerBridge.INSTANCE.onPermissionResult(granted);
        }
    }

    public void selectCurrentDir(String dir) {
        Intent data = new Intent();
        Bundle bundle = new Bundle();
        bundle.putString("currDir", dir);
        bundle.putSerializable("fileType", fileType);
        data.putExtras(bundle);
        setResult(Config.FILEMAN_RETURN_CODE, data);
        finish();
    }

    public void selectFile(String path) {
        Intent data = new Intent();
        Bundle bundle = new Bundle();
        bundle.putString("currDir", new File(path).getParent());
        bundle.putString("file", path);
        bundle.putSerializable("fileType", fileType);
        data.putExtras(bundle);
        setResult(Config.FILEMAN_RETURN_CODE, data);
        finish();
    }

    public void cancelPicker() {
        Intent data = new Intent();
        data.putExtra("currDir", "");
        setResult(Config.FILEMAN_RETURN_CODE, data);
        finish();
    }
}
