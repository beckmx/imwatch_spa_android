package com.android.internal.policy.impl;

import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.view.GestureDetector;
import android.view.MotionEvent;

/* loaded from: classes.dex */
class SystemGestureListener extends GestureDetector.SimpleOnGestureListener {
    private static final int FLING_AREA = 85;
    private Context context;
    private static final int[] DISPLAY_SIZE = {240, 240};
    private static boolean DEBUG = false;
    private static final String TAG = SystemGestureListener.class.getSimpleName();
    private static final Intent HOME_INTENT = new Intent("android.intent.action.MAIN");

    public SystemGestureListener(Context context) {
        this.context = context;
        HOME_INTENT.addCategory("android.intent.category.HOME");
        HOME_INTENT.setFlags(268435456);
    }

    @Override // android.view.GestureDetector.SimpleOnGestureListener, android.view.GestureDetector.OnGestureListener
    public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
        if (DEBUG) {
            Log.d(TAG, "Event 1 : " + e1.toString());
            Log.d(TAG, "Event 2 : " + e2.toString());
            Log.d(TAG, "FLING_AREA : 85");
            Log.d(TAG, "DISPLAY_SIZE X : " + DISPLAY_SIZE[0]);
            Log.d(TAG, "DISPLAY_SIZE Y : " + DISPLAY_SIZE[1]);
        }
        if (e1 == null || e2 == null) {
            return false;
        }
        if (e1.getX() >= 85.0f || e1.getY() <= DISPLAY_SIZE[1] - FLING_AREA || e2.getX() <= DISPLAY_SIZE[0] - FLING_AREA || e2.getY() >= 85.0f) {
            return false;
        }
        if (DEBUG) {
            Log.d(TAG, "Detected a HOME gesture");
        }
        if (NoHomeActivityDetector.checkIfToActivityNoHome()) {
            return true;
        }
        this.context.startActivity(HOME_INTENT);
        return true;
    }
}
