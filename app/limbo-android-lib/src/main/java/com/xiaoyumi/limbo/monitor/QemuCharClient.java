/*
 Copyright (C) 2026 Limbo Android contributors

 This program is free software; you can redistribute it and/or modify
 it under the terms of the GNU General Public License as published by
 the Free Software Foundation; either version 2 of the License, or
 (at your option) any later version.
 */
package com.xiaoyumi.limbo.monitor;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.util.Log;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * Raw client for a QEMU character backend exposed on an app-private unix
 * socket ({@code -chardev socket,...,server=on,wait=off}). Used by the Compose
 * serial/parallel console overlay so the guest consoles can be shown and typed
 * into independently of QEMU's SDL renderer (2D or OpenGL).
 */
public class QemuCharClient {
    private static final String TAG = "QemuCharClient";
    private static final int CONNECT_ATTEMPTS = 12;
    private static final int CONNECT_RETRY_DELAY_MS = 250;

    private final String socketPath;
    private volatile boolean running;
    private volatile LocalSocket socket;
    private volatile OutputStream output;
    private Thread readerThread;
    private Listener listener;

    public QemuCharClient(String socketPath) {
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
        }, "QemuCharConnect");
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
                output = candidate.getOutputStream();
                if (listener != null)
                    listener.onConnected();
                readLoop(candidate);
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
            listener.onError(lastError == null ? "unknown" : String.valueOf(lastError.getMessage()));
        }
        running = false;
    }

    private void readLoop(LocalSocket connectedSocket) {
        char[] buffer = new char[2048];
        try {
            Reader reader = new InputStreamReader(connectedSocket.getInputStream(), StandardCharsets.UTF_8);
            int read;
            while (running && (read = reader.read(buffer)) != -1) {
                if (listener != null && read > 0)
                    listener.onOutput(new String(buffer, 0, read));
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

    /** Sends raw data to the guest character backend. */
    public boolean send(String data) {
        if (data == null || output == null)
            return false;
        try {
            output.write(data.getBytes(StandardCharsets.UTF_8));
            output.flush();
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Error writing to " + socketPath + ": " + e);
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
