package com.android.server;

import android.util.Log;
import dalvik.system.VMRuntime;

/* loaded from: classes.dex */
public class SystemServer {
    public static final int FACTORY_TEST_HIGH_LEVEL = 2;
    public static final int FACTORY_TEST_LOW_LEVEL = 1;
    public static final int FACTORY_TEST_OFF = 0;
    private static final String TAG = "SystemServer";

    public static native void init1(String[] strArr);

    public static void main(String[] args) {
        VMRuntime.getRuntime().setTargetHeapUtilization(0.8f);
        System.loadLibrary("android_servers");
        init1(args);
    }

    public static final void init2() {
        Log.i(TAG, "Entered the Android system server!");
        Thread thr = new ServerThread();
        thr.setName("android.server.ServerThread");
        thr.start();
    }
}
