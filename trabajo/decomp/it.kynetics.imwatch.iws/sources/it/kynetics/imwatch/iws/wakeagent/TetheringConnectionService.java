package it.kynetics.imwatch.iws.wakeagent;

import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.preference.PreferenceManager;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.IwsConstants;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.utils.ProfilesConnectionStatus;

/* loaded from: classes.dex */
public class TetheringConnectionService extends Service {
    private static final int DHCP_WAIT_TIME = 7000;
    private Handler handler = new Handler() { // from class: it.kynetics.imwatch.iws.wakeagent.TetheringConnectionService.1
        @Override // android.os.Handler
        public void handleMessage(Message message) {
            switch (message.what) {
                case 1:
                    if (TetheringConnectionService.DEBUG) {
                        Log.i(TetheringConnectionService.TAG, "Tethering has connected succesfully. Starting imagent...");
                    }
                    try {
                        Thread.sleep(7000L);
                    } catch (InterruptedException e) {
                        Log.e(TetheringConnectionService.TAG, "Sleep interrupted!");
                        e.printStackTrace();
                    }
                    TetheringConnectionService.this.startAgent();
                    break;
                case 2:
                    Log.e(TetheringConnectionService.TAG, "Tethering has not connected, imAgent routine failed!");
                    break;
                default:
                    Log.e(TetheringConnectionService.TAG, "Cannot handle message with id: " + message.what);
                    break;
            }
        }
    };
    private SharedPreferences mPrefs;
    private static final String TAG = TetheringConnectionService.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    private boolean isSmartTetheringEnabled() {
        return this.mPrefs.getBoolean(getString(R.string.bt_smart_tethering), true);
    }

    private void manageImAgent() {
        if (VERBOSE) {
            Log.i(TAG, "Smart tethering is not enabled");
        }
        if (ProfilesConnectionStatus.isTetheringConnected()) {
            startAgent();
        } else if (DEBUG) {
            Log.d(TAG, "Tethering is not connected. Aborting imAgent routine");
        }
    }

    private void manageSmartTethering() {
        if (VERBOSE) {
            Log.i(TAG, "[Smart Tethering] Checking Tethering connection");
        }
        if (TetheringConnectionStatus.mPanStatus == null) {
        }
        if (!ProfilesConnectionStatus.isBluetoothEnabled()) {
            Log.d(TAG, "Bluetooth is OFF. ImAgent routine suppressed");
            return;
        }
        switch (TetheringConnectionStatus.mPanStatus) {
            case OFF:
                if (DEBUG) {
                    Log.d(TAG, "Alarm: Reconnect tethering before starting the agent");
                }
                ImWatchService.setPanHasToConnect(true);
                ImWatchService.mPanHelper.connectBeforeAgent(this.handler);
                break;
            case ON:
                if (!ProfilesConnectionStatus.isTetheringConnected()) {
                    if (DEBUG) {
                        Log.i(TAG, "Tethering not connected. Aborting imAgent routine");
                        break;
                    }
                } else {
                    startAgent();
                    break;
                }
                break;
            case DISABLED:
                break;
            default:
                Log.e(TAG, "Tethering status is not tracked");
                break;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void startAgent() {
        if (VERBOSE) {
            Log.i(TAG, "Starting imagent service..");
        }
        sendBroadcast(new Intent(IwsConstants.IMAGENT_IWS_BROADCASTRECEIVER_ACTION));
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override // android.app.Service
    public void onCreate() {
        this.mPrefs = PreferenceManager.getDefaultSharedPreferences(this);
    }

    @Override // android.app.Service
    public void onStart(Intent intent, int i) {
        if (intent.getAction().equals(IwsConstants.IWS_IMAGENT_ALARM_ACTION)) {
            if (isSmartTetheringEnabled()) {
                manageSmartTethering();
            } else {
                manageImAgent();
            }
        }
    }
}
