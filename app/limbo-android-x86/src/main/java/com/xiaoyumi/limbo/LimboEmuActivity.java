package com.xiaoyumi.limbo;

import android.os.Bundle;

import com.xiaoyumi.limbo.log.Logger;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.main.LimboActivity;
import com.xiaoyumi.limbo.main.LimboApplication;

public class LimboEmuActivity extends LimboActivity {

    public void onCreate(Bundle bundle) {
        if (LimboApplication.arch == null)
            LimboApplication.arch = Config.Arch.x86_64;
        Config.clientClass = this.getClass();
        Config.enableKVM = true;
        //XXX; only for 64bit hosts, also make sure you have qemu 3.1.0 x86_64-softmmu and above compiled
        if(LimboApplication.isHost64Bit() && Config.enableMTTCG)
            Config.enableMTTCG = true;
        else
            Config.enableMTTCG = false;
        super.onCreate(bundle);
        //TODO: change location to something that the user will have access outside of limbo
        //  like internal storage
        Logger.setupLogFile("/limbo/limbo-x86-log.txt");
    }

    protected void loadQEMULib() {
        // The guest emulator library is loaded only in the :qemu process, selected
        // from the machine's architecture (x86_64 or AArch64).
    }
}
