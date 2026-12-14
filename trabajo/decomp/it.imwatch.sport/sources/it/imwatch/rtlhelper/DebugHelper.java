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
        String sdcardState = Environment.getExternalStorageState();
        if ("mounted".equals(sdcardState) || "mounted_ro".equals(sdcardState)) {
            FILES_PATH.listFiles(new FilenameFilter() { // from class: it.imwatch.rtlhelper.DebugHelper.1
                @Override // java.io.FilenameFilter
                public boolean accept(File dir, String filename) {
                    return dir.getAbsolutePath().equals(DebugHelper.FILES_PATH.getAbsolutePath()) && filename.equals("imWatch-DEBUG");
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
        File[] files;
        String sdcardState = Environment.getExternalStorageState();
        if ("mounted".equals(sdcardState) || "mounted_ro".equals(sdcardState)) {
            files = FILES_PATH.listFiles(new FilenameFilter() { // from class: it.imwatch.rtlhelper.DebugHelper.2
                @Override // java.io.FilenameFilter
                public boolean accept(File dir, String filename) {
                    return dir.getAbsolutePath().equals(DebugHelper.FILES_PATH.getAbsolutePath()) && filename.equals("imWatch-DEBUG-VERBOSE");
                }
            });
        } else {
            files = new File[0];
        }
        boolean verbose = files.length > 0;
        if (verbose) {
            Log.i(TAG, "Verbose debug mode is active.");
        }
        return verbose;
    }
}
