package com.android.internal.policy.impl;

import android.app.ActivityManager;
import android.app.ActivityManagerNative;
import android.app.IThumbnailReceiver;
import android.util.Log;

/* loaded from: classes.dex */
class NoHomeActivityDetector {
    public static final String[] ACTIVITY_NAMES_WHERE_HOME_DOESNT_WORK = {"it.kynetics.imwatch.iws.activities.CallActivity"};
    public static final String TAG = "NoHomeActivityDetector";

    NoHomeActivityDetector() {
    }

    public static boolean checkIfToActivityNoHome() {
        try {
            String topActivityName = ((ActivityManager.RunningTaskInfo) ActivityManagerNative.getDefault().getTasks(1, 0, (IThumbnailReceiver) null).get(0)).topActivity.getClassName();
            Log.d(TAG, "Check if top activity \"" + topActivityName + "\" is in the \"NO HOME\" list");
            int nNames = ACTIVITY_NAMES_WHERE_HOME_DOESNT_WORK.length;
            for (int i = 0; i < nNames; i++) {
                if (topActivityName.equals(ACTIVITY_NAMES_WHERE_HOME_DOESNT_WORK[i])) {
                    Log.d(TAG, "Blocked home for " + topActivityName);
                    return true;
                }
            }
        } catch (Exception e) {
            Log.d(TAG, "Unable to check for home gesture block. Add android.permission.GET_TASKS permission to the app to allow it.");
        }
        return false;
    }
}
