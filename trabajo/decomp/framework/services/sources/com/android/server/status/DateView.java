package com.android.server.status;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.util.AttributeSet;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Date;

/* loaded from: classes.dex */
public final class DateView extends TextView {
    private static final String TAG = "DateView";
    private BroadcastReceiver mIntentReceiver;
    private boolean mUpdating;

    public DateView(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.mUpdating = false;
        this.mIntentReceiver = new BroadcastReceiver() { // from class: com.android.server.status.DateView.1
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context2, Intent intent) {
                String action = intent.getAction();
                if (action.equals("android.intent.action.TIME_TICK") || action.equals("android.intent.action.TIMEZONE_CHANGED")) {
                    DateView.this.updateClock();
                }
            }
        };
    }

    @Override // android.widget.TextView, android.view.View
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
    }

    @Override // android.view.View
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        setUpdates(false);
    }

    @Override // android.view.View
    protected int getSuggestedMinimumWidth() {
        return 0;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateClock() {
        Date now = new Date();
        setText(DateFormat.getDateInstance(1).format(now));
    }

    void setUpdates(boolean update) {
        if (update != this.mUpdating) {
            this.mUpdating = update;
            if (update) {
                IntentFilter filter = new IntentFilter();
                filter.addAction("android.intent.action.TIME_TICK");
                filter.addAction("android.intent.action.TIMEZONE_CHANGED");
                this.mContext.registerReceiver(this.mIntentReceiver, filter, null, null);
                updateClock();
                return;
            }
            this.mContext.unregisterReceiver(this.mIntentReceiver);
        }
    }
}
