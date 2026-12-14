package com.android.internal.policy.impl;

import android.R;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.telephony.TelephonyManager;
import android.view.KeyEvent;
import android.widget.FrameLayout;

/* loaded from: classes.dex */
public abstract class KeyguardViewBase extends FrameLayout {
    private AudioManager mAudioManager;
    private KeyguardViewCallback mCallback;
    private TelephonyManager mTelephonyManager;

    public abstract void cleanUp();

    public abstract void onScreenTurnedOff();

    public abstract void onScreenTurnedOn();

    public abstract void reset();

    public abstract void verifyUnlock();

    public abstract void wakeWhenReadyTq(int i);

    public KeyguardViewBase(Context context) {
        super(context);
        this.mTelephonyManager = null;
        this.mForegroundInPadding = false;
        setForegroundGravity(55);
        setForeground(context.getResources().getDrawable(R.drawable.dropdown_ic_arrow_focused_holo_dark));
    }

    void setCallback(KeyguardViewCallback callback) {
        this.mCallback = callback;
    }

    public KeyguardViewCallback getCallback() {
        return this.mCallback;
    }

    @Override // android.view.ViewGroup, android.view.View
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (shouldEventKeepScreenOnWhileKeyguardShowing(event)) {
            this.mCallback.pokeWakelock();
        }
        if (interceptMediaKey(event)) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean shouldEventKeepScreenOnWhileKeyguardShowing(KeyEvent event) {
        if (event.getAction() != 0) {
            return false;
        }
        switch (event.getKeyCode()) {
        }
        return false;
    }

    private boolean interceptMediaKey(KeyEvent event) {
        int keyCode = event.getKeyCode();
        if (event.getAction() == 0) {
            switch (keyCode) {
                case 24:
                case 25:
                    synchronized (this) {
                        if (this.mAudioManager == null) {
                            this.mAudioManager = (AudioManager) getContext().getSystemService("audio");
                        }
                    }
                    if (this.mAudioManager.isMusicActive()) {
                        this.mAudioManager.adjustStreamVolume(3, keyCode == 24 ? 1 : -1, 0);
                    }
                    return true;
                case 79:
                case 86:
                case 87:
                case 88:
                case 89:
                case 90:
                    break;
                case 85:
                    if (this.mTelephonyManager == null) {
                        this.mTelephonyManager = (TelephonyManager) getContext().getSystemService("phone");
                    }
                    if (this.mTelephonyManager != null && this.mTelephonyManager.getCallState() != 0) {
                        return true;
                    }
                    break;
            }
            Intent intent = new Intent("android.intent.action.MEDIA_BUTTON", (Uri) null);
            intent.putExtra("android.intent.extra.KEY_EVENT", event);
            getContext().sendOrderedBroadcast(intent, null);
            return true;
        }
        if (event.getAction() == 1) {
            switch (keyCode) {
                case 79:
                case 85:
                case 86:
                case 87:
                case 88:
                case 89:
                case 90:
                case 91:
                    Intent intent2 = new Intent("android.intent.action.MEDIA_BUTTON", (Uri) null);
                    intent2.putExtra("android.intent.extra.KEY_EVENT", event);
                    getContext().sendOrderedBroadcast(intent2, null);
                    return true;
            }
        }
        return false;
    }
}
