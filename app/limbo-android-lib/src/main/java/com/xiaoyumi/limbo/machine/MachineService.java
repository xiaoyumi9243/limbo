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
package com.xiaoyumi.limbo.machine;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiManager.WifiLock;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.PowerManager.WakeLock;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.limbo.emu.lib.R;
import com.xiaoyumi.limbo.files.FileUtils;
import com.xiaoyumi.limbo.main.Config;
import com.xiaoyumi.limbo.main.LimboActivity;
import com.xiaoyumi.limbo.main.LimboSettingsManager;
import com.xiaoyumi.limbo.network.NetworkUtils;
import com.xiaoyumi.limbo.toast.ToastUtils;

/** MachineService is responsible only for owning and starting the thread that executes the jni part
 * This implementation is needed for Android to make sure that the process is started from a
 * foreground service so it will remain alive but with its thread running in the background.
 * All other communications with the native process will happen via MachineController -> MachineExecutor.
  */
public class MachineService extends Service {
    public static final int notifID = 1000;
    private static final String TAG = "MachineService";
    private static MachineService service;
    public Thread limboThread;
    private NotificationCompat.Builder builder;
    private Notification mNotification;
    private WifiLock mWifiLock;
    private WakeLock mWakeLock;

    public static MachineService getService() {
        return service;
    }
    @Override
    public void onCreate() {
        Log.d(TAG, "Creating Service");
        service = this;
    }

    @Override
    public IBinder onBind(Intent arg0) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final String action = intent.getAction();
        final Bundle b = intent.getExtras();

        // Commands forwarded from the main process; the VM lives in this :qemu process.
        if (Config.ACTION_STOP.equals(action)) {
            MachineController.getInstance().stopvm();
            return START_NOT_STICKY;
        }
        if (Config.ACTION_RESET.equals(action)) {
            MachineController.getInstance().restartvm();
            return START_NOT_STICKY;
        }
        if (Config.ACTION_PAUSE.equals(action)) {
            MachineController.getInstance().pausevm();
            return START_NOT_STICKY;
        }
        if (Config.ACTION_CONTINUE.equals(action)) {
            MachineController.getInstance().continueVM(0);
            return START_NOT_STICKY;
        }

        if (limboThread != null)
            return START_NOT_STICKY;

        if (action.equals(Config.ACTION_START)) {
            // The main process only passes the machine name; load the full machine
            // from the database in this process before touching the controller.
            if (b != null) {
                String name = b.getString(Config.EXTRA_MACHINE_NAME);
                if (name != null && (MachineController.getInstance().getMachine() == null
                        || !name.equals(MachineController.getInstance().getMachine().getName()))) {
                    MachineController.getInstance().setStoredMachine(name);
                }
            }
            if (MachineController.getInstance().getMachine() == null)
                return START_NOT_STICKY;
            MachineController.writeRunningMarker(MachineController.getInstance().getMachine().getName());
            try {
                Intent status = new Intent(Config.ACTION_VM_STATUS);
                status.setPackage(getPackageName());
                status.putExtra(Config.EXTRA_VM_RUNNING, true);
                status.putExtra(Config.EXTRA_MACHINE_NAME,
                        MachineController.getInstance().getMachine().getName());
                sendBroadcast(status);
            } catch (Throwable ignored) {
            }

            String text = MachineController.getInstance().getMachine().getName() + ": VM Running";
            if (MachineController.getInstance().isVNCEnabled()) {
                text += " - " + service.getString(R.string.vncServer);
                text += ": " + NetworkUtils.getVNCAddress(service) + ":" + Config.defaultVNCPort;
            }
            // we need to start the service in the foreground
            setUpAsForeground(text);

            // start logging
            FileUtils.startLogging();

            // start the thread in the background
            ThreadGroup group = new ThreadGroup("threadGroup");
            //FIXME: For now we set an abnormally very high stack size to overcome an issue with the
            // SDL audio failing with StackOverflowError when resuming the vm.
            limboThread = new Thread(group, new Runnable() {
                public void run() {
                    startVM();
                }
            }, "LimboThread", Config.stackSize);
            if (LimboSettingsManager.getPrio(this))
                limboThread.setPriority(Thread.MAX_PRIORITY);
            limboThread.start();
        }

        // Don't restart if killed
        return START_NOT_STICKY;
    }

    private void startVM() {
        //XXX: wait till logging starts capturing
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        Log.d(TAG, "Starting VM: " + MachineController.getInstance().getMachine().getName());
        setupLocks();

        // notify we started
        MachineController.getInstance().onServiceStarted();

        //set the exit code before we start
        LimboSettingsManager.setExitCode(service, Config.EXIT_UNKNOWN);

        String res = MachineController.getInstance().start();

        // If the vm exits with a use requested shutdown
        // TODO: create int return codes instead of strings
        if (res != null) {
            if (!res.equals("VM shutdown")) {
                ToastUtils.toastLong(service, res);
                Log.e(TAG, res);
            } else {
                Log.d(TAG, res);
                //set the exit code
                LimboSettingsManager.setExitCode(service, Config.EXIT_SUCCESS);
            }
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            ToastUtils.toastLong(service, res);
        }

        cleanUp();

        // Do not kill the process here. Killing it tore down the whole app and the
        // user was thrown back to a cold start. Instead flag the VM as stopped so the
        // SDL screen closes itself and the launcher screen is shown again.
        limboThread = null;
        MachineController.getInstance().onVMExited();
        stopService();

        Log.d(TAG, "VM exited, back to the main screen");
    }


    public void cleanUp() {
        //XXX flush and close all file descriptors if we haven't already
        FileUtils.close_fds();
    }

    private void setUpAsForeground(String text) {
        if (MachineController.getInstance().getMachine() == null) {
            Log.w(TAG, "No Machine selected");
            return;
        }
        Class<?> client = Config.getClientClass(service.getApplicationContext());
        if (client == null) {
            Log.w(TAG, "No launcher activity available for the notification");
            return;
        }
        Intent intent = new Intent(service.getApplicationContext(), client);
        PendingIntent pi = PendingIntent.getActivity(service.getApplicationContext(), 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel chan = new NotificationChannel(Config.notificationChannelID, Config.notificationChannelName, NotificationManager.IMPORTANCE_NONE);
            NotificationManager notifService = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            notifService.createNotificationChannel(chan);
            builder = new NotificationCompat.Builder(service, Config.notificationChannelID);
        } else
            builder = new NotificationCompat.Builder(service, "");
        mNotification = builder.setContentIntent(pi).setContentTitle(getString(R.string.app_name)).setContentText(text)
                .setSmallIcon(R.drawable.ic_limbo)
                .setLargeIcon(BitmapFactory.decodeResource(service.getResources(), R.drawable.ic_limbo)).build();
        mNotification.tickerText = text;
        mNotification.flags |= Notification.FLAG_ONGOING_EVENT;
        service.startForeground(notifID, mNotification);
    }

    public void updateServiceNotification(String text) {
        if (builder != null) {
            builder.setContentText(text);
            mNotification = builder.build();
            NotificationManager mNotificationManager = (NotificationManager)
                    service.getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
            mNotificationManager.notify(notifID, mNotification);
        }
    }

    private void setupLocks() {
        WifiManager wm = (WifiManager) service.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        mWifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, Config.wifiLockTag);
        mWifiLock.setReferenceCounted(false);

        PowerManager pm = (PowerManager) service.getApplicationContext().getSystemService(Context.POWER_SERVICE);
        mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, Config.wakeLockTag);
        mWakeLock.setReferenceCounted(false);
    }

    public void onDestroy() {
        service = null;
        Log.d(TAG, "Service destroyed");
        super.onDestroy();
    }

    private void releaseLocks() {
        if (mWifiLock != null && mWifiLock.isHeld()) {
            Log.d(TAG, "Release Wifi lock...");
            mWifiLock.release();
        }

        if (mWakeLock != null && mWakeLock.isHeld()) {
            Log.d(TAG, "Release Wake lock...");
            mWakeLock.release();
        }
    }

    private void stopService() {
        releaseLocks();
        if (service != null) {
            service.stopForeground(true);
            service.stopSelf();
        }
    }

    public void onTaskRemoved(Intent intent) {
        LimboSettingsManager.setExitCode(this, Config.EXIT_SUCCESS);
    }

    public interface OnStatusChangedListener {
        void onStatusChanged(MachineService service, Machine machine, MachineController.MachineStatus status);
    }
}
