package com.android.internal.policy.impl;

import android.R;
import android.content.Context;
import android.graphics.Canvas;
import android.view.ViewManager;
import android.view.WindowManager;
import android.widget.FrameLayout;

/* loaded from: classes.dex */
public class KeyguardViewManager implements KeyguardWindowController {
    private static final boolean DEBUG = false;
    private static String TAG = "KeyguardViewManager";
    private final KeyguardViewCallback mCallback;
    private final Context mContext;
    private FrameLayout mKeyguardHost;
    private KeyguardViewBase mKeyguardView;
    private final KeyguardViewProperties mKeyguardViewProperties;
    private boolean mNeedsInput = false;
    private boolean mScreenOn = false;
    private final KeyguardUpdateMonitor mUpdateMonitor;
    private final ViewManager mViewManager;
    private WindowManager.LayoutParams mWindowLayoutParams;

    public KeyguardViewManager(Context context, ViewManager viewManager, KeyguardViewCallback callback, KeyguardViewProperties keyguardViewProperties, KeyguardUpdateMonitor updateMonitor) {
        this.mContext = context;
        this.mViewManager = viewManager;
        this.mCallback = callback;
        this.mKeyguardViewProperties = keyguardViewProperties;
        this.mUpdateMonitor = updateMonitor;
    }

    private static class KeyguardViewHost extends FrameLayout {
        private final KeyguardViewCallback mCallback;

        private KeyguardViewHost(Context context, KeyguardViewCallback callback) {
            super(context);
            this.mCallback = callback;
        }

        @Override // android.view.ViewGroup, android.view.View
        protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            this.mCallback.keyguardDoneDrawing();
        }
    }

    public synchronized void show() {
        if (this.mKeyguardHost == null) {
            this.mKeyguardHost = new KeyguardViewHost(this.mContext, this.mCallback);
            int flags = this.mNeedsInput ? 2048 : 2048 | 131072;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, 2004, flags, -1);
            lp.softInputMode = 32;
            lp.windowAnimations = R.style.TextAppearance.SearchResult.Title;
            lp.screenOrientation = 5;
            lp.setTitle("Keyguard");
            this.mWindowLayoutParams = lp;
            this.mViewManager.addView(this.mKeyguardHost, lp);
        }
        if (this.mKeyguardView == null) {
            this.mKeyguardView = this.mKeyguardViewProperties.createKeyguardView(this.mContext, this.mUpdateMonitor, this);
            this.mKeyguardView.setId(R.id.KEYCODE_STB_POWER);
            this.mKeyguardView.setCallback(this.mCallback);
            this.mKeyguardHost.addView(this.mKeyguardView, new FrameLayout.LayoutParams(-1, -1));
            if (this.mScreenOn) {
                this.mKeyguardView.onScreenTurnedOn();
            }
        }
        this.mKeyguardHost.setVisibility(0);
        this.mKeyguardView.requestFocus();
    }

    @Override // com.android.internal.policy.impl.KeyguardWindowController
    public void setNeedsInput(boolean needsInput) {
        this.mNeedsInput = needsInput;
        if (this.mWindowLayoutParams != null) {
            if (needsInput) {
                this.mWindowLayoutParams.flags &= -131073;
            } else {
                this.mWindowLayoutParams.flags |= 131072;
            }
            this.mViewManager.updateViewLayout(this.mKeyguardHost, this.mWindowLayoutParams);
        }
    }

    public synchronized void reset() {
        if (this.mKeyguardView != null) {
            this.mKeyguardView.reset();
        }
    }

    public synchronized void onScreenTurnedOff() {
        this.mScreenOn = false;
        if (this.mKeyguardView != null) {
            this.mKeyguardView.onScreenTurnedOff();
        }
    }

    public synchronized void onScreenTurnedOn() {
        this.mScreenOn = true;
        if (this.mKeyguardView != null) {
            this.mKeyguardView.onScreenTurnedOn();
        }
    }

    public synchronized void verifyUnlock() {
        show();
        this.mKeyguardView.verifyUnlock();
    }

    public void wakeWhenReadyTq(int keyCode) {
        if (this.mKeyguardView != null) {
            this.mKeyguardView.wakeWhenReadyTq(keyCode);
        }
    }

    public synchronized void hide() {
        if (this.mKeyguardHost != null) {
            this.mKeyguardHost.setVisibility(8);
            if (this.mKeyguardView != null) {
                this.mKeyguardHost.removeView(this.mKeyguardView);
                this.mKeyguardView.cleanUp();
                this.mKeyguardView = null;
            }
        }
    }

    public synchronized boolean isShowing() {
        boolean z;
        if (this.mKeyguardHost != null) {
            z = this.mKeyguardHost.getVisibility() == 0;
        }
        return z;
    }
}
