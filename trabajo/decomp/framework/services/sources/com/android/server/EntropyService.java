package com.android.server;

import android.os.Binder;
import android.os.Environment;
import android.os.Handler;
import android.os.Message;
import android.os.SystemProperties;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;

/* loaded from: classes.dex */
public class EntropyService extends Binder {
    private static final int ENTROPY_WHAT = 1;
    private static final int ENTROPY_WRITE_PERIOD = 10800000;
    private static final String RANDOM_DEV = "/dev/urandom";
    private static final String TAG = "EntropyService";
    private final Handler mHandler = new Handler() { // from class: com.android.server.EntropyService.1
        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            if (msg.what == 1) {
                EntropyService.this.writeEntropy();
                EntropyService.this.scheduleEntropyWriter();
            } else {
                Log.e(EntropyService.TAG, "Will not process invalid message");
            }
        }
    };
    private static final String ENTROPY_FILENAME = getSystemDir() + "/entropy.dat";
    private static final long START_TIME = System.currentTimeMillis();
    private static final long START_NANOTIME = System.nanoTime();

    public EntropyService() {
        loadInitialEntropy();
        addDeviceSpecificEntropy();
        writeEntropy();
        scheduleEntropyWriter();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void scheduleEntropyWriter() {
        this.mHandler.removeMessages(1);
        this.mHandler.sendEmptyMessageDelayed(1, 10800000L);
    }

    private void loadInitialEntropy() {
        try {
            RandomBlock.fromFile(ENTROPY_FILENAME).toFile(RANDOM_DEV);
        } catch (IOException e) {
            Log.w(TAG, "unable to load initial entropy (first boot?)", e);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void writeEntropy() {
        try {
            RandomBlock.fromFile(RANDOM_DEV).toFile(ENTROPY_FILENAME);
        } catch (IOException e) {
            Log.w(TAG, "unable to write entropy", e);
        }
    }

    private void addDeviceSpecificEntropy() {
        IOException e;
        PrintWriter out;
        PrintWriter out2 = null;
        try {
            try {
                out = new PrintWriter(new FileOutputStream(RANDOM_DEV));
            } catch (Throwable th) {
                th = th;
            }
        } catch (IOException e2) {
            e = e2;
        }
        try {
            out.println("Copyright (C) 2009 The Android Open Source Project");
            out.println("All Your Randomness Are Belong To Us");
            out.println(START_TIME);
            out.println(START_NANOTIME);
            out.println(SystemProperties.get("ro.serialno"));
            out.println(SystemProperties.get("ro.bootmode"));
            out.println(SystemProperties.get("ro.baseband"));
            out.println(SystemProperties.get("ro.carrier"));
            out.println(SystemProperties.get("ro.bootloader"));
            out.println(SystemProperties.get("ro.hardware"));
            out.println(SystemProperties.get("ro.revision"));
            out.println(System.currentTimeMillis());
            out.println(System.nanoTime());
            if (out != null) {
                out.close();
                out2 = out;
            } else {
                out2 = out;
            }
        } catch (IOException e3) {
            e = e3;
            out2 = out;
            Log.w(TAG, "Unable to add device specific data to the entropy pool", e);
            if (out2 != null) {
                out2.close();
            }
        } catch (Throwable th2) {
            th = th2;
            out2 = out;
            if (out2 != null) {
                out2.close();
            }
            throw th;
        }
    }

    private static String getSystemDir() {
        File dataDir = Environment.getDataDirectory();
        File systemDir = new File(dataDir, "system");
        systemDir.mkdirs();
        return systemDir.toString();
    }
}
