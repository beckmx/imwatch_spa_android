package it.imwatch.common;

import it.imwatch.common.util.DebugHelper;

/* loaded from: classes.dex */
public class Configuration {
    public static final int DOWNLOAD_CONNECTION_TIMEOUT_MILLIS = 10000;
    public static final boolean LOG_ENABLED = DebugHelper.isDebug();
    public static final int LOG_LEVEL;
    public static final long NOTIFICATION_WAKE_LOCK_TIMEOUT_MILLIS = 10000;

    static {
        LOG_LEVEL = LOG_ENABLED ? 2 : 5;
    }
}
