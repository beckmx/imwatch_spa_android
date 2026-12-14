package it.kynetics.imwatch.iws.wakeagent;

import android.content.Context;
import android.os.PowerManager;
import android.util.Log;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.utils.AlarmConnectionManager;
import it.kynetics.imwatch.iws.utils.ProfilesConnectionStatus;

/* loaded from: classes.dex */
public class TetheringConnectionStatus {
    private static final String TAG = TetheringConnectionStatus.class.getSimpleName();
    private static final int WAIT_FOR_RETRY = 5000;
    public static boolean mAgentHasFailed;
    private static Context mContext;
    public static PAN_STATUS mPanStatus;
    private static PAN_STATUS mainStatus;
    private static Thread mainThread;
    private static String[] processes;
    private static PowerManager.WakeLock wl;

    public enum PAN_STATUS {
        ON,
        OFF,
        DISABLED
    }

    private static boolean areStillUsingNetwork(String[] strArr) {
        return new NetworkStats(strArr, mContext).valuesIncreased();
    }

    public static void changeTetheringState(PAN_STATUS pan_status, Context context) {
        PowerManager powerManager = (PowerManager) context.getSystemService("power");
        if (wl == null) {
            wl = powerManager.newWakeLock(1, "Smart Tethering");
        }
        if (!wl.isHeld()) {
            wl.acquire();
        }
        mainStatus = pan_status;
        mContext = context;
        mainThread = new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.wakeagent.TetheringConnectionStatus.1
            @Override // java.lang.Runnable
            public void run() {
                if (TetheringConnectionStatus.mainStatus == PAN_STATUS.OFF) {
                    TetheringConnectionStatus.mPanStatus = PAN_STATUS.OFF;
                    String[] unused = TetheringConnectionStatus.processes = TetheringConnectionStatus.mContext.getResources().getStringArray(R.array.process_use_network);
                    int i = 0;
                    while (TetheringConnectionStatus.someoneIsUsingNetwork()) {
                        Log.w(TetheringConnectionStatus.TAG, "Check number: " + (i + 1) + ". Someone is using Network");
                        TetheringConnectionStatus.waitJustALittle();
                        i++;
                    }
                    Log.d(TetheringConnectionStatus.TAG, "No one is using Network now. I can disable tethering");
                    TetheringConnectionStatus.turnTetheringOff();
                } else {
                    ImWatchService.setPanHasToConnect(true);
                    TetheringConnectionStatus.mPanStatus = PAN_STATUS.ON;
                }
                if (TetheringConnectionStatus.wl.isHeld()) {
                    TetheringConnectionStatus.wl.release();
                }
            }
        });
        mainThread.start();
    }

    public static void setAgentFailed(boolean z) {
        mAgentHasFailed = z;
    }

    public static void setPanEnabled(boolean z) {
        if (z) {
            mPanStatus = PAN_STATUS.ON;
        } else {
            mPanStatus = PAN_STATUS.DISABLED;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean someoneIsUsingNetwork() {
        if (!areStillUsingNetwork(processes)) {
            return false;
        }
        Log.w(TAG, "Some process is still using network");
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void turnTetheringOff() {
        if (AlarmConnectionManager.mIsScreenOn) {
            Log.w(TAG, "Screen has turned on, nothing to do here");
            return;
        }
        try {
            ImWatchService.setPanHasToDisconnect(true);
            if (ProfilesConnectionStatus.isTetheringConnected()) {
                ImWatchService.mPanHelper.disconnectProfile();
            } else {
                Log.i(TAG, "Tethering not connected. Nothing to do");
            }
        } catch (IwsException e) {
            Log.e(TAG, "Error while disconnecting Tethering");
            e.printStackTrace();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void waitJustALittle() {
        try {
            Thread.sleep(5000L);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}
