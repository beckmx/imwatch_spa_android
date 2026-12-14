package it.kynetics.imwatch.iws.utils;

import android.util.Log;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;

/* loaded from: classes.dex */
public class CpuUsage {
    private static final String TAG = "CpuUsage";
    private long lastIdle;
    private long lastTotal;
    private RandomAccessFile statFile;
    private int usage;

    public CpuUsage() {
        try {
            this.statFile = new RandomAccessFile("/proc/stat", "r");
        } catch (FileNotFoundException e) {
            this.statFile = null;
            Log.e(TAG, "oh, cannot open /proc/stat: " + e);
        }
    }

    public void close() throws IOException {
        this.statFile.close();
    }

    public int update() {
        String[] split;
        if (this.statFile == null) {
            return this.usage;
        }
        try {
            this.statFile.seek(0L);
            split = this.statFile.readLine().split("[ ]+");
        } catch (IOException e) {
            Log.e(TAG, "Ops: " + e);
        }
        if (!"cpu".equals(split[0])) {
            throw new IllegalArgumentException("unable to get cpu line");
        }
        long parseLong = Long.parseLong(split[4], 10);
        long j = 0;
        boolean z = true;
        for (String str : split) {
            if (z) {
                z = false;
            } else {
                j += Long.parseLong(str, 10);
            }
        }
        long j2 = parseLong - this.lastIdle;
        this.usage = (int) (((r7 - j2) / (j - this.lastTotal)) * 100.0f);
        this.lastTotal = j;
        this.lastIdle = parseLong;
        Log.e(TAG, "CPU total=" + j + "; idle=" + parseLong + "; usage=" + this.usage);
        return this.usage;
    }
}
