package com.xiaoyumi.limbo.main;

import java.util.List;

import com.xiaoyumi.limbo.machine.Machine;

/** One removable drive row shown by the Compose drive sheet. */
public class ComposeDrive {
    public final String label;
    public final String path;
    public final List<String> options;
    public final Machine.FileType type;
    public final int icon;

    public ComposeDrive(String label, String path, List<String> options,
                        Machine.FileType type, int icon) {
        this.label = label;
        this.path = path;
        this.options = options;
        this.type = type;
        this.icon = icon;
    }
}
