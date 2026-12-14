package it.imwatch.rtlhelper;

import android.os.Environment;
import android.util.Log;
import java.io.File;
import java.io.FilenameFilter;

/* loaded from: classes.dex */
class DebugHelper {
    public static final String DEBUG_FILE = "imWatch-DEBUG";
    public static final String VERBOSE_DEBUG_FILE = "imWatch-DEBUG-VERBOSE";
    private static final String TAG = DebugHelper.class.getSimpleName();
    public static final File FILES_PATH = Environment.getExternalStorageDirectory();

    DebugHelper() {
    }

    public static boolean isDebug() {
        String externalStorageState = Environment.getExternalStorageState();
        if ("mounted".equals(externalStorageState) || "mounted_ro".equals(externalStorageState)) {
            FILES_PATH.listFiles(new FilenameFilter() { // from class: it.imwatch.rtlhelper.DebugHelper.1
                @Override // java.io.FilenameFilter
                public boolean accept(File file, String str) {
                    return file.getAbsolutePath().equals(DebugHelper.FILES_PATH.getAbsolutePath()) && str.equals("imWatch-DEBUG");
                }
            });
        } else {
            File[] fileArr = new File[0];
        }
        if (1 != 0) {
            Log.i(TAG, "Debug mode is active.");
        }
        return true;
    }

    public static boolean isVerboseDebug() {
        String externalStorageState = Environment.getExternalStorageState();
        boolean z = (("mounted".equals(externalStorageState) || "mounted_ro".equals(externalStorageState)) ? FILES_PATH.listFiles(new FilenameFilter() { // from class: it.imwatch.rtlhelper.DebugHelper.2
            @Override // java.io.FilenameFilter
            public boolean accept(File file, String str) {
                return file.getAbsolutePath().equals(DebugHelper.FILES_PATH.getAbsolutePath()) && str.equals("imWatch-DEBUG-VERBOSE");
            }
        }) : new File[0]).length > 0;
        if (z) {
            Log.i(TAG, "Verbose debug mode is active.");
        }
        return z;
    }
}
