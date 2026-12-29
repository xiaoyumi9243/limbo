package com.xiaoyumi.limbo.qemuimg;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;

/**
 * Thin wrapper around the standalone qemu-img tool that is shipped inside the APK
 * as libqemu-img.so.  Android only allows executing files that live in the
 * application native library directory, so the binary is packaged as a fake
 * shared object and started from there.
 */
public final class QemuImg {
    private static final String TAG = "QemuImg";
    private static final String BIN_NAME = "libqemu-img.so";

    private QemuImg() {
    }

    public static File binary(Context context) {
        ApplicationInfo info = context.getApplicationInfo();
        if (info.nativeLibraryDir == null) return null;
        File bin = new File(info.nativeLibraryDir, BIN_NAME);
        return bin.exists() ? bin : null;
    }

    public static boolean isAvailable(Context context) {
        return binary(context) != null;
    }

    /** Runs qemu-img with the given arguments and returns combined stdout/stderr. */
    public static String run(Context context, String... args) throws Exception {
        File bin = binary(context);
        if (bin == null)
            throw new IllegalStateException("qemu-img is missing from the native library dir");

        String[] cmd = new String[args.length + 1];
        cmd[0] = bin.getAbsolutePath();
        System.arraycopy(args, 0, cmd, 1, args.length);

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        // the binary links against the other native libraries shipped in the APK
        pb.environment().put("LD_LIBRARY_PATH", bin.getParent());
        Process process = pb.start();

        StringBuilder out = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
        String line;
        while ((line = reader.readLine()) != null) {
            out.append(line).append('\n');
        }
        reader.close();

        int code = process.waitFor();
        String text = out.toString().trim();
        StringBuilder cmdline = new StringBuilder();
        for (String a : args) cmdline.append(a).append(' ');
        Log.d(TAG, "qemu-img " + cmdline + "-> " + code + " " + text);
        if (code != 0)
            throw new IllegalStateException(text.isEmpty() ? ("qemu-img exit code " + code) : text);
        return text;
    }

    /** Creates an empty disk image on a normal filesystem path. */
    public static String create(Context context, String path, String format, String size)
            throws Exception {
        return run(context, "create", "-f", format, path, size);
    }

    /**
     * Creates a disk image inside a SAF tree (content:// folder).  qemu-img can only
     * write to real paths, so the image is built in the cache dir and then copied
     * into the picked folder.  Returns the created document URI.
     */
    public static String createInSaf(Context context, String treeUriString, String fileName,
                                     String format, String size) throws Exception {
        if (!treeUriString.startsWith("content://"))
            throw new IllegalArgumentException("not a content:// tree: " + treeUriString);
        if ("raw".equals(format))
            throw new IllegalArgumentException("raw images cannot be copied into a SAF folder");

        Uri tree = Uri.parse(treeUriString);
        String treeDocId = DocumentsContract.getTreeDocumentId(tree);
        Uri parentDoc = DocumentsContract.buildDocumentUriUsingTree(tree, treeDocId);

        File temp = new File(context.getCacheDir(), "limbo-disk.tmp");
        if (temp.exists() && !temp.delete())
            throw new IllegalStateException("cannot clear the temporary image");

        create(context, temp.getAbsolutePath(), format, size);

        Uri created = DocumentsContract.createDocument(context.getContentResolver(), parentDoc,
                "application/octet-stream", fileName);
        if (created == null) {
            temp.delete();
            throw new IllegalStateException("the folder refused to create a new document");
        }

        try (FileInputStream in = new FileInputStream(temp);
             OutputStream out = context.getContentResolver().openOutputStream(created, "w")) {
            if (out == null)
                throw new IllegalStateException("cannot open the new document for writing");
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1)
                out.write(buffer, 0, read);
            out.flush();
        } finally {
            temp.delete();
        }
        return created.toString();
    }

    /** Returns the human readable format name / version of the bundled tool. */
    public static String version(Context context) {
        try {
            return run(context, "--version");
        } catch (Exception e) {
            return e.getMessage();
        }
    }
}
