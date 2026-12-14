package it.kynetics.imwatch.util;

import android.os.SystemClock;

/* loaded from: classes.dex */
public class SimpleChronometer {
    private boolean isRunning = false;
    private long start;

    public long getElapsedTime() {
        if (this.isRunning) {
            return SystemClock.elapsedRealtime() - this.start;
        }
        throw new IllegalStateException("Chronometer is not running");
    }

    public boolean isRunning() {
        return this.isRunning;
    }

    public void startOrReset() {
        this.start = SystemClock.elapsedRealtime();
        if (this.isRunning) {
            return;
        }
        this.isRunning = true;
    }

    public void stop() {
        this.isRunning = false;
    }
}
