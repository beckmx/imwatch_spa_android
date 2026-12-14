package com.android.server.status;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Display;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.LinearLayout;
import com.android.server.WindowManagerService;

/* loaded from: classes.dex */
public class TrackingView extends LinearLayout {
    final Display mDisplay;
    StatusBarService mService;
    int mStartX;
    int mStartY;
    boolean mTracking;

    public TrackingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.mDisplay = ((WindowManager) context.getSystemService("window")).getDefaultDisplay();
    }

    @Override // android.widget.LinearLayout, android.view.ViewGroup, android.view.View
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        this.mService.updateAvailableHeight();
    }

    @Override // android.view.ViewGroup, android.view.View
    public boolean dispatchKeyEvent(KeyEvent event) {
        boolean down = event.getAction() == 0;
        switch (event.getKeyCode()) {
            case WindowManagerService.H.ANIMATE /* 4 */:
                if (down) {
                    this.mService.deactivate();
                }
                return true;
            default:
                return super.dispatchKeyEvent(event);
        }
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        this.mService.onTrackingViewAttached();
    }
}
