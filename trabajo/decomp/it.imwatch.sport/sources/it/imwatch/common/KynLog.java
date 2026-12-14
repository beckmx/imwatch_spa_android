package it.imwatch.common;

import android.util.Log;

/* loaded from: classes.dex */
public class KynLog {
    private static final int LOG_LEVEL = Configuration.LOG_LEVEL;

    public static void v(String tag, String msg) {
        if (LOG_LEVEL <= 2) {
            Log.v(tag, msg);
        }
    }

    public static void v(String tag, String msg, Throwable tr) {
        if (LOG_LEVEL <= 2) {
            Log.v(tag, msg, tr);
        }
    }

    public static void d(String tag, String msg) {
        if (LOG_LEVEL <= 3) {
            Log.d(tag, msg);
        }
    }

    public static void d(String tag, String msg, Throwable tr) {
        if (LOG_LEVEL <= 3) {
            Log.d(tag, msg, tr);
        }
    }

    public static void i(String tag, String msg) {
        if (LOG_LEVEL <= 4) {
            Log.i(tag, msg);
        }
    }

    public static void i(String tag, String msg, Throwable tr) {
        if (LOG_LEVEL <= 4) {
            Log.i(tag, msg, tr);
        }
    }

    public static void w(String tag, String msg) {
        if (LOG_LEVEL <= 5) {
            Log.w(tag, msg);
        }
    }

    public static void w(String tag, String msg, Throwable tr) {
        if (LOG_LEVEL <= 5) {
            Log.w(tag, msg, tr);
        }
    }

    public static void e(String tag, String msg) {
        if (LOG_LEVEL <= 6) {
            Log.e(tag, msg);
        }
    }

    public static void e(String tag, String msg, Throwable tr) {
        if (LOG_LEVEL <= 6) {
            Log.e(tag, msg, tr);
        }
    }
}
