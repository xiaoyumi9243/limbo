/*
 This program is free software; you can redistribute it and/or modify
 it under the terms of the GNU General Public License as published by
 the Free Software Foundation; either version 2 of the License, or
 (at your option) any later version.
 */
package com.xiaoyumi.limbo.snapshot;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;

/**
 * One internal snapshot stored in a qcow2 image, as reported by the QMP
 * "query-block" command (BlockInfo.inserted.image.snapshots[]).
 */
public class SnapshotInfo {
    public String name;
    public String device;
    public String imageFile;
    /** Size of the saved VM state in bytes, 0 for disk-only snapshots. */
    public long vmStateSize;
    /** UNIX time (seconds) when the snapshot was taken. */
    public long dateSec;

    public SnapshotInfo() {
    }

    public SnapshotInfo(String name, String device, String imageFile, long vmStateSize, long dateSec) {
        this.name = name;
        this.device = device;
        this.imageFile = imageFile;
        this.vmStateSize = vmStateSize;
        this.dateSec = dateSec;
    }

    public boolean hasVmState() {
        return vmStateSize > 0;
    }

    public String fileName() {
        if (imageFile == null)
            return "";
        int slash = imageFile.lastIndexOf('/');
        return slash >= 0 && slash + 1 < imageFile.length()
                ? imageFile.substring(slash + 1) : imageFile;
    }

    /**
     * Limbo hands the SAF document path to QEMU with the '%' characters of the
     * URI replaced by "^^^" (see FileUtils.encodeDocumentFilePath), so a raw
     * filename looks like
     * /content//com.android.externalstorage.documents/tree/primary^^^3Avm/document/primary^^^3Avm^^^2Fxios.qcow2
     * Showing that verbatim in the UI is unreadable, so it is decoded back to
     * something like "primary:vm/xios.qcow2" (which is what the user picked in
     * the system file picker).
     */
    public String displayFile() {
        if (imageFile == null || imageFile.length() == 0)
            return "";
        String path = imageFile;
        if (path.contains("^^^")) {
            path = path.replace("^^^", "%");
            int doc = path.indexOf("document/");
            if (doc >= 0)
                path = path.substring(doc + "document/".length());
            try {
                path = URLDecoder.decode(path, "UTF-8");
            } catch (UnsupportedEncodingException ignored) {
            } catch (IllegalArgumentException ignored) {
                // malformed escape inside the SAF path, keep the raw text
            }
            return path;
        }
        return fileName();
    }
}
