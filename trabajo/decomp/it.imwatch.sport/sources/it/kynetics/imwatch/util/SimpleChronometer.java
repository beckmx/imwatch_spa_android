package it.kynetics.imwatch.util;

import android.os.SystemClock;

/* loaded from: classes.dex */
public class SimpleChronometer {
    private boolean isRunning = false;
    private long start;

    public void startOrReset() {
        this.start = SystemClock.elapsedRealtime();
        if (!this.isRunning) {
            this.isRunning = true;
        }
    }

    public void stop() {
        this.isRunning = false;
    }

    public long getElapsedTime() {
        if (!this.isRunning) {
            throw new IllegalStateException("Chronometer is not running");
        }
        return SystemClock.elapsedRealtime() - this.start;
    }

    public boolean isRunning() {
        return this.isRunning;
    }
}
