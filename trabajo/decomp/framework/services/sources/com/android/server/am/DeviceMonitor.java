package com.android.server.am;

import android.util.Log;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

/* loaded from: classes.dex */
class DeviceMonitor {
    private static final int INTERVAL = 1000;
    private static final int MAX_FILES = 30;
    private static final File[] PATHS;
    private static final int SAMPLE_COUNT = 10;
    private static DeviceMonitor instance;
    private final byte[] buffer = new byte[1024];
    private boolean running = false;
    private static final String LOG_TAG = DeviceMonitor.class.getName();
    private static final File PROC = new File("/proc");
    private static final File BASE = new File("/data/anr/");

    static {
        if (!BASE.isDirectory() && !BASE.mkdirs()) {
            throw new AssertionError("Couldn't create " + BASE + ".");
        }
        PATHS = new File[]{new File(PROC, "zoneinfo"), new File(PROC, "interrupts"), new File(PROC, "meminfo"), new File(PROC, "slabinfo")};
        instance = new DeviceMonitor();
    }

    /* JADX WARN: Type inference failed for: r0v3, types: [com.android.server.am.DeviceMonitor$1] */
    private DeviceMonitor() {
        new Thread() { // from class: com.android.server.am.DeviceMonitor.1
            @Override // java.lang.Thread, java.lang.Runnable
            public void run() {
                DeviceMonitor.this.monitor();
            }
        }.start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void monitor() {
        while (true) {
            waitForStart();
            purge();
            for (int i = 0; i < SAMPLE_COUNT; i++) {
                try {
                    dump();
                } catch (IOException e) {
                    Log.w(LOG_TAG, "Dump failed.", e);
                }
                pause();
            }
            stop();
        }
    }

    private void purge() {
        File[] files = BASE.listFiles();
        int count = files.length - MAX_FILES;
        if (count > 0) {
            Arrays.sort(files);
            for (int i = 0; i < count; i++) {
                if (!files[i].delete()) {
                    Log.w(LOG_TAG, "Couldn't delete " + files[i] + ".");
                }
            }
        }
    }

    private void dump() throws IOException {
        OutputStream out = new FileOutputStream(new File(BASE, String.valueOf(System.currentTimeMillis())));
        try {
            File[] arr$ = PROC.listFiles();
            for (File processDirectory : arr$) {
                if (isProcessDirectory(processDirectory)) {
                    dump(new File(processDirectory, "stat"), out);
                }
            }
            File[] arr$2 = PATHS;
            for (File file : arr$2) {
                dump(file, out);
            }
        } finally {
            closeQuietly(out);
        }
    }

    private static boolean isProcessDirectory(File file) {
        try {
            Integer.parseInt(file.getName());
            return file.isDirectory();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private void dump(File from, OutputStream out) throws IOException {
        writeHeader(from, out);
        FileInputStream in = null;
        try {
            FileInputStream in2 = new FileInputStream(from);
            while (true) {
                try {
                    int count = in2.read(this.buffer);
                    if (count != -1) {
                        out.write(this.buffer, 0, count);
                    } else {
                        closeQuietly(in2);
                        return;
                    }
                } catch (Throwable th) {
                    th = th;
                    in = in2;
                    closeQuietly(in);
                    throw th;
                }
            }
        } catch (Throwable th2) {
            th = th2;
        }
    }

    private static void writeHeader(File file, OutputStream out) throws IOException {
        String header = "*** " + file.toString() + "\n";
        out.write(header.getBytes());
    }

    private static void closeQuietly(Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (IOException e) {
                Log.w(LOG_TAG, e);
            }
        }
    }

    private void pause() {
        try {
            Thread.sleep(1000L);
        } catch (InterruptedException e) {
        }
    }

    private synchronized void stop() {
        this.running = false;
    }

    private synchronized void waitForStart() {
        while (!this.running) {
            try {
                wait();
            } catch (InterruptedException e) {
            }
        }
    }

    private synchronized void startMonitoring() {
        if (!this.running) {
            this.running = true;
            notifyAll();
        }
    }

    static void start() {
        instance.startMonitoring();
    }
}
