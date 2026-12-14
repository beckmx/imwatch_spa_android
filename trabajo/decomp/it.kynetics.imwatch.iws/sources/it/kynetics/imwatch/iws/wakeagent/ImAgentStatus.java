package it.kynetics.imwatch.iws.wakeagent;

import android.os.SystemClock;

/* loaded from: classes.dex */
public class ImAgentStatus {
    private static final int MINIMUM_INTERVAL_BETWEEN_UPDATES = 300000;
    private static long lastUpdate = SystemClock.elapsedRealtime();
    private static boolean mAgentRunning;

    public static boolean getImAgentRunning() {
        return mAgentRunning;
    }

    public static long getLastUpdate() {
        return lastUpdate;
    }

    public static boolean hasPassedMinimumInterval() {
        return SystemClock.elapsedRealtime() - lastUpdate > 300000;
    }

    public static void setImAgentRunning(boolean z) {
        mAgentRunning = z;
    }

    public static void setLastUpdate() {
        lastUpdate = SystemClock.elapsedRealtime();
    }
}
