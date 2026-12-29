/*
 Copyright (C) Max Kastanas 2012

 This program is free software; you can redistribute it and/or modify
 it under the terms of the GNU General Public License as published by
 the Free Software Foundation; either version 2 of the License, or
 (at your option) any later version.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 GNU General Public License for more details.
 */
package com.xiaoyumi.limbo.monitor;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Small client for the QEMU HMP (human monitor) that Limbo exposes through a
 * unix socket. The socket is created by QEMU itself when the VM starts
 * (see the "-monitor unix:..." argument in VMExecutor), so there is no need for
 * any extra JNI call to evaluate monitor commands.
 */
public class QemuMonitorClient {
    private static final String TAG = "QemuMonitorClient";
    private static final int CONNECT_ATTEMPTS = 6;
    private static final int CONNECT_RETRY_DELAY_MS = 400;

    private final String socketPath;
    private volatile boolean running;
    private LocalSocket socket;
    private InputStream input;
    private OutputStream output;
    private Thread readerThread;
    private Listener listener;

    public QemuMonitorClient(String socketPath) {
        this.socketPath = socketPath;
    }

    public void connect(Listener listener) {
        this.listener = listener;
        if (running) {
            return;
        }
        running = true;
        readerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                doConnect();
            }
        }, "QemuMonitorConnect");
        readerThread.start();
    }

    private void doConnect() {
        IOException lastError = null;
        for (int attempt = 0; attempt < CONNECT_ATTEMPTS && running; attempt++) {
            LocalSocket candidate = new LocalSocket();
            try {
                candidate.connect(new LocalSocketAddress(socketPath,
                        LocalSocketAddress.Namespace.FILESYSTEM));
                socket = candidate;
                input = candidate.getInputStream();
                output = candidate.getOutputStream();
                if (listener != null)
                    listener.onConnected();
                // Nudge the HMP readline so it emits its prompt even when the
                // socket was accepted before QEMU flushed the initial banner.
                output.write("\n".getBytes(StandardCharsets.UTF_8));
                output.flush();
                readLoop();
                return;
            } catch (IOException e) {
                lastError = e;
                closeQuietly(candidate);
                try {
                    Thread.sleep(CONNECT_RETRY_DELAY_MS);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        if (running && listener != null) {
            Log.w(TAG, "Could not connect to " + socketPath + ": " + lastError);
            listener.onError(lastError == null ? "unknown" : lastError.getMessage());
        }
        running = false;
    }

    private void readLoop() {
        byte[] buffer = new byte[4096];
        try {
            int read;
            while (running && (read = input.read(buffer)) != -1) {
                String chunk = new String(buffer, 0, read, StandardCharsets.UTF_8);
                if (listener != null)
                    listener.onOutput(chunk);
            }
            if (running && listener != null)
                listener.onClosed();
        } catch (IOException e) {
            if (running && listener != null)
                listener.onClosed();
        } finally {
            running = false;
        }
    }

    /**
     * Sends a single monitor command. QEMU's readline monitor needs a line
     * terminator, so one is appended when the caller did not provide it.
     */
    public boolean send(String command) {
        if (command == null)
            return false;
        String line = command.trim();
        if (line.length() == 0)
            return false;
        if (output == null)
            return false;
        try {
            output.write((line + "\r\n").getBytes(StandardCharsets.UTF_8));
            output.flush();
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Error sending monitor command: " + e);
            return false;
        }
    }

    public void close() {
        running = false;
        closeQuietly(socket);
        if (readerThread != null && readerThread != Thread.currentThread())
            readerThread.interrupt();
        readerThread = null;
        socket = null;
        input = null;
        output = null;
    }

    private void closeQuietly(LocalSocket localSocket) {
        if (localSocket == null)
            return;
        try {
            localSocket.close();
        } catch (IOException ignored) {
        }
    }

    public interface Listener {
        void onConnected();

        void onOutput(String chunk);

        void onError(String message);

        void onClosed();
    }
}
