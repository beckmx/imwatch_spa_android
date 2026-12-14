package com.android.server;

import android.content.Context;
import android.os.Binder;
import android.os.ICheckinService;
import android.os.IParentalControlCallback;
import android.os.RemoteException;
import android.util.Log;
import com.android.internal.os.RecoverySystem;
import com.google.android.net.ParentalControlState;
import java.io.IOException;

/* loaded from: classes.dex */
public final class FallbackCheckinService extends ICheckinService.Stub {
    static final String TAG = "FallbackCheckinService";
    final Context mContext;

    public FallbackCheckinService(Context context) {
        this.mContext = context;
    }

    public boolean checkin() {
        return false;
    }

    public void reportCrashSync(byte[] crashData) {
    }

    public void reportCrashAsync(byte[] crashData) {
    }

    public void masterClear() {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.MASTER_CLEAR") == 0) {
            try {
                RecoverySystem.rebootAndWipe();
                return;
            } catch (IOException e) {
                Log.e(TAG, "Reboot for masterClear() failed", e);
                return;
            }
        }
        Log.e(TAG, "Permission Denial: can't invoke masterClear from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
    }

    public void getParentalControlState(IParentalControlCallback p, String requestingApp) throws RemoteException {
        ParentalControlState state = new ParentalControlState();
        state.isEnabled = false;
        p.onResult(state);
    }
}
