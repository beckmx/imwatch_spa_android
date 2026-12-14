package it.imwatch.common;

import android.util.Log;

/* loaded from: classes.dex */
public class KynLog {
    private static final int LOG_LEVEL = Configuration.LOG_LEVEL;

    public static void d(String str, String str2) {
        if (LOG_LEVEL <= 3) {
            Log.d(str, str2);
        }
    }

    public static void d(String str, String str2, Throwable th) {
        if (LOG_LEVEL <= 3) {
            Log.d(str, str2, th);
        }
    }

    public static void e(String str, String str2) {
        if (LOG_LEVEL <= 6) {
            Log.e(str, str2);
        }
    }

    public static void e(String str, String str2, Throwable th) {
        if (LOG_LEVEL <= 6) {
            Log.e(str, str2, th);
        }
    }

    public static void i(String str, String str2) {
        if (LOG_LEVEL <= 4) {
            Log.i(str, str2);
        }
    }

    public static void i(String str, String str2, Throwable th) {
        if (LOG_LEVEL <= 4) {
            Log.i(str, str2, th);
        }
    }

    public static void v(String str, String str2) {
        if (LOG_LEVEL <= 2) {
            Log.v(str, str2);
        }
    }

    public static void v(String str, String str2, Throwable th) {
        if (LOG_LEVEL <= 2) {
            Log.v(str, str2, th);
        }
    }

    public static void w(String str, String str2) {
        if (LOG_LEVEL <= 5) {
            Log.w(str, str2);
        }
    }

    public static void w(String str, String str2, Throwable th) {
        if (LOG_LEVEL <= 5) {
            Log.w(str, str2, th);
        }
    }
}
