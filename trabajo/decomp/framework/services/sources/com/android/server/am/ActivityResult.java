package com.android.server.am;

import android.app.ResultInfo;
import android.content.Intent;

/* loaded from: classes.dex */
class ActivityResult extends ResultInfo {
    final HistoryRecord mFrom;

    public ActivityResult(HistoryRecord from, String resultWho, int requestCode, int resultCode, Intent data) {
        super(resultWho, requestCode, resultCode, data);
        this.mFrom = from;
    }
}
