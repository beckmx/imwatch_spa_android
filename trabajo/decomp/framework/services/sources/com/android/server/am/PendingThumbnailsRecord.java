package com.android.server.am;

import android.app.IThumbnailReceiver;
import java.util.HashSet;

/* loaded from: classes.dex */
class PendingThumbnailsRecord {
    final IThumbnailReceiver receiver;
    HashSet pendingRecords = new HashSet();
    boolean finished = false;

    PendingThumbnailsRecord(IThumbnailReceiver _receiver) {
        this.receiver = _receiver;
    }
}
