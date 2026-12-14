package it.kynetics.imwatch.iws.profile.map;

import android.os.PowerManager;

/* loaded from: classes.dex */
public class MapExtractorHelper {
    private final MapMessageExtractor extractor;
    private final Thread thread;
    private final PowerManager.WakeLock wakeLock;

    public MapExtractorHelper(MapMessageExtractor mapMessageExtractor, Thread thread, PowerManager.WakeLock wakeLock) {
        this.extractor = mapMessageExtractor;
        this.thread = thread;
        this.wakeLock = wakeLock;
    }

    public final MapMessageExtractor getExtractor() {
        return this.extractor;
    }

    public final Thread getThread() {
        return this.thread;
    }

    public final PowerManager.WakeLock getWakeLock() {
        return this.wakeLock;
    }
}
