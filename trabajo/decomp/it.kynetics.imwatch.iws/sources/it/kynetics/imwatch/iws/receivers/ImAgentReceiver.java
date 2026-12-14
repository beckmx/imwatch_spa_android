package it.kynetics.imwatch.iws.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.preference.PreferenceManager;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.imagent.ImAgentConstants;
import it.kynetics.imwatch.iws.IwsConstants;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.utils.AlarmConnectionManager;
import it.kynetics.imwatch.iws.utils.ProfilesConnectionStatus;
import it.kynetics.imwatch.iws.wakeagent.ImAgentStatus;
import it.kynetics.imwatch.iws.wakeagent.TetheringConnectionStatus;

/* loaded from: classes.dex */
public class ImAgentReceiver extends BroadcastReceiver {
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final String TAG = ImAgentReceiver.class.getSimpleName();

    private boolean isSmartTetheringEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean(context.getString(R.string.bt_smart_tethering), true);
    }

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent.getAction().equals(IwsConstants.ACTION_IMAGENT_FAILED)) {
            if (intent.getBooleanExtra(IwsConstants.AGENT_FAILED_KEY, false)) {
                if (DEBUG) {
                    Log.d(TAG, "The agent has failed. Keeping track.");
                }
                TetheringConnectionStatus.mAgentHasFailed = true;
            } else {
                if (DEBUG) {
                    Log.v(TAG, "The agent has succesfully connected.");
                }
                TetheringConnectionStatus.mAgentHasFailed = false;
            }
        }
        if (intent.getAction().equals(IwsConstants.ACTION_CLOUD_SYNC_STATUS_CHANGE)) {
            if (!intent.getBooleanExtra(IwsConstants.EXTRA_AGENT_ACTIVE, false)) {
                ImAgentStatus.setImAgentRunning(false);
                if (DEBUG) {
                    Log.d(TAG, "imAgent has ended.");
                }
                if (!AlarmConnectionManager.mIsScreenOn) {
                    if (ProfilesConnectionStatus.isTetheringEnabled() && isSmartTetheringEnabled(context)) {
                        TetheringConnectionStatus.changeTetheringState(TetheringConnectionStatus.PAN_STATUS.OFF, context);
                    } else {
                        TetheringConnectionStatus.changeTetheringState(TetheringConnectionStatus.PAN_STATUS.DISABLED, context);
                    }
                }
            } else if (intent.getIntExtra(ImAgentConstants.IMAGENT_STATUS_INT, -1) == 0) {
                if (DEBUG) {
                    Log.i(TAG, "imAgent has started. Keeping track..");
                }
                ImAgentStatus.setImAgentRunning(true);
            }
        }
        ImAgentStatus.setLastUpdate();
    }
}
