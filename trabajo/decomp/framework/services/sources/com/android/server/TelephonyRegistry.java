package com.android.server;

import android.content.Context;
import android.content.Intent;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.telephony.CellLocation;
import android.telephony.ServiceState;
import android.telephony.SignalStrength;
import android.text.TextUtils;
import android.util.Log;
import com.android.internal.app.IBatteryStats;
import com.android.internal.telephony.DefaultPhoneNotifier;
import com.android.internal.telephony.IPhoneStateListener;
import com.android.internal.telephony.ITelephonyRegistry;
import com.android.server.am.BatteryStatsService;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;

/* loaded from: classes.dex */
class TelephonyRegistry extends ITelephonyRegistry.Stub {
    static final int PHONE_STATE_PERMISSION_MASK = 236;
    private static final String TAG = "TelephonyRegistry";
    private final IBatteryStats mBatteryStats;
    private final Context mContext;
    private final ArrayList<Record> mRecords = new ArrayList<>();
    private int mCallState = 0;
    private String mCallIncomingNumber = "";
    private ServiceState mServiceState = new ServiceState();
    private SignalStrength mSignalStrength = new SignalStrength();
    private boolean mMessageWaiting = false;
    private boolean mCallForwarding = false;
    private int mDataActivity = 0;
    private int mDataConnectionState = 2;
    private boolean mDataConnectionPossible = false;
    private String mDataConnectionReason = "";
    private String mDataConnectionApn = "";
    private String mDataConnectionInterfaceName = "";
    private Bundle mCellLocation = new Bundle();

    private static class Record {
        IBinder binder;
        IPhoneStateListener callback;
        int events;
        String pkgForDebug;

        private Record() {
        }
    }

    TelephonyRegistry(Context context) {
        CellLocation.getEmpty().fillInNotifierBundle(this.mCellLocation);
        this.mContext = context;
        this.mBatteryStats = BatteryStatsService.getService();
    }

    /* JADX WARN: Code restructure failed: missing block: B:85:0x009d, code lost:
    
        r5 = new com.android.server.TelephonyRegistry.Record(null);
     */
    /* JADX WARN: Code restructure failed: missing block: B:86:0x00a3, code lost:
    
        r5.binder = r1;
        r5.callback = r14;
        r5.pkgForDebug = r13;
        r12.mRecords.add(r5);
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public void listen(java.lang.String r13, com.android.internal.telephony.IPhoneStateListener r14, int r15, boolean r16) {
        /*
            Method dump skipped, instructions count: 248
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.TelephonyRegistry.listen(java.lang.String, com.android.internal.telephony.IPhoneStateListener, int, boolean):void");
    }

    private void remove(IBinder binder) {
        synchronized (this.mRecords) {
            int recordCount = this.mRecords.size();
            for (int i = 0; i < recordCount; i++) {
                if (this.mRecords.get(i).binder == binder) {
                    this.mRecords.remove(i);
                    return;
                }
            }
        }
    }

    public void notifyCallState(int state, String incomingNumber) {
        if (checkNotifyPermission("notifyCallState()")) {
            synchronized (this.mRecords) {
                this.mCallState = state;
                this.mCallIncomingNumber = incomingNumber;
                for (int i = this.mRecords.size() - 1; i >= 0; i--) {
                    Record r = this.mRecords.get(i);
                    if ((r.events & 32) != 0) {
                        try {
                            r.callback.onCallStateChanged(state, incomingNumber);
                        } catch (RemoteException e) {
                            remove(r.binder);
                        }
                    }
                }
            }
            broadcastCallStateChanged(state, incomingNumber);
        }
    }

    public void notifyServiceState(ServiceState state) {
        if (checkNotifyPermission("notifyServiceState()")) {
            synchronized (this.mRecords) {
                this.mServiceState = state;
                for (int i = this.mRecords.size() - 1; i >= 0; i--) {
                    Record r = this.mRecords.get(i);
                    if ((r.events & 1) != 0) {
                        sendServiceState(r, state);
                    }
                }
            }
            broadcastServiceStateChanged(state);
        }
    }

    public void notifySignalStrength(SignalStrength signalStrength) {
        if (checkNotifyPermission("notifySignalStrength()")) {
            synchronized (this.mRecords) {
                this.mSignalStrength = signalStrength;
                for (int i = this.mRecords.size() - 1; i >= 0; i--) {
                    Record r = this.mRecords.get(i);
                    if ((r.events & 256) != 0) {
                        sendSignalStrength(r, signalStrength);
                    }
                    if ((r.events & 2) != 0) {
                        try {
                            int gsmSignalStrength = signalStrength.getGsmSignalStrength();
                            r.callback.onSignalStrengthChanged(gsmSignalStrength == 99 ? -1 : gsmSignalStrength);
                        } catch (RemoteException e) {
                            remove(r.binder);
                        }
                    }
                }
            }
            broadcastSignalStrengthChanged(signalStrength);
        }
    }

    public void notifyMessageWaitingChanged(boolean mwi) {
        if (checkNotifyPermission("notifyMessageWaitingChanged()")) {
            synchronized (this.mRecords) {
                this.mMessageWaiting = mwi;
                for (int i = this.mRecords.size() - 1; i >= 0; i--) {
                    Record r = this.mRecords.get(i);
                    if ((r.events & 4) != 0) {
                        try {
                            r.callback.onMessageWaitingIndicatorChanged(mwi);
                        } catch (RemoteException e) {
                            remove(r.binder);
                        }
                    }
                }
            }
        }
    }

    public void notifyCallForwardingChanged(boolean cfi) {
        if (checkNotifyPermission("notifyCallForwardingChanged()")) {
            synchronized (this.mRecords) {
                this.mCallForwarding = cfi;
                for (int i = this.mRecords.size() - 1; i >= 0; i--) {
                    Record r = this.mRecords.get(i);
                    if ((r.events & 8) != 0) {
                        try {
                            r.callback.onCallForwardingIndicatorChanged(cfi);
                        } catch (RemoteException e) {
                            remove(r.binder);
                        }
                    }
                }
            }
        }
    }

    public void notifyDataActivity(int state) {
        if (checkNotifyPermission("notifyDataActivity()")) {
            synchronized (this.mRecords) {
                this.mDataActivity = state;
                for (int i = this.mRecords.size() - 1; i >= 0; i--) {
                    Record r = this.mRecords.get(i);
                    if ((r.events & 128) != 0) {
                        try {
                            r.callback.onDataActivity(state);
                        } catch (RemoteException e) {
                            remove(r.binder);
                        }
                    }
                }
            }
        }
    }

    public void notifyDataConnection(int state, boolean isDataConnectivityPossible, String reason, String apn, String interfaceName) {
        if (checkNotifyPermission("notifyDataConnection()")) {
            synchronized (this.mRecords) {
                this.mDataConnectionState = state;
                this.mDataConnectionPossible = isDataConnectivityPossible;
                this.mDataConnectionReason = reason;
                this.mDataConnectionApn = apn;
                this.mDataConnectionInterfaceName = interfaceName;
                for (int i = this.mRecords.size() - 1; i >= 0; i--) {
                    Record r = this.mRecords.get(i);
                    if ((r.events & 64) != 0) {
                        try {
                            r.callback.onDataConnectionStateChanged(state);
                        } catch (RemoteException e) {
                            remove(r.binder);
                        }
                    }
                }
            }
            broadcastDataConnectionStateChanged(state, isDataConnectivityPossible, reason, apn, interfaceName);
        }
    }

    public void notifyDataConnectionFailed(String reason) {
        if (checkNotifyPermission("notifyDataConnectionFailed()")) {
            broadcastDataConnectionFailed(reason);
        }
    }

    public void notifyCellLocation(Bundle cellLocation) {
        if (checkNotifyPermission("notifyCellLocation()")) {
            synchronized (this.mRecords) {
                this.mCellLocation = cellLocation;
                for (int i = this.mRecords.size() - 1; i >= 0; i--) {
                    Record r = this.mRecords.get(i);
                    if ((r.events & 16) != 0) {
                        sendCellLocation(r, cellLocation);
                    }
                }
            }
        }
    }

    public void sendServiceState(Record r, ServiceState state) {
        try {
            r.callback.onServiceStateChanged(new ServiceState(state));
        } catch (RemoteException e) {
            remove(r.binder);
        }
    }

    private void sendCellLocation(Record r, Bundle cellLocation) {
        try {
            r.callback.onCellLocationChanged(new Bundle(cellLocation));
        } catch (RemoteException e) {
            remove(r.binder);
        }
    }

    private void sendSignalStrength(Record r, SignalStrength signalStrength) {
        try {
            r.callback.onSignalStrengthsChanged(new SignalStrength(signalStrength));
        } catch (RemoteException e) {
            remove(r.binder);
        }
    }

    public void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump telephony.registry from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        synchronized (this.mRecords) {
            int recordCount = this.mRecords.size();
            pw.println("last known state:");
            pw.println("  mCallState=" + this.mCallState);
            pw.println("  mCallIncomingNumber=" + this.mCallIncomingNumber);
            pw.println("  mServiceState=" + this.mServiceState);
            pw.println("  mSignalStrength=" + this.mSignalStrength);
            pw.println("  mMessageWaiting=" + this.mMessageWaiting);
            pw.println("  mCallForwarding=" + this.mCallForwarding);
            pw.println("  mDataActivity=" + this.mDataActivity);
            pw.println("  mDataConnectionState=" + this.mDataConnectionState);
            pw.println("  mDataConnectionPossible=" + this.mDataConnectionPossible);
            pw.println("  mDataConnectionReason=" + this.mDataConnectionReason);
            pw.println("  mDataConnectionApn=" + this.mDataConnectionApn);
            pw.println("  mDataConnectionInterfaceName=" + this.mDataConnectionInterfaceName);
            pw.println("  mCellLocation=" + this.mCellLocation);
            pw.println("registrations: count=" + recordCount);
            for (int i = 0; i < recordCount; i++) {
                Record r = this.mRecords.get(i);
                pw.println("  " + r.pkgForDebug + " 0x" + Integer.toHexString(r.events));
            }
        }
    }

    private void broadcastServiceStateChanged(ServiceState state) {
        long ident = Binder.clearCallingIdentity();
        try {
            this.mBatteryStats.noteAirplaneMode(state.getState() == 3);
        } catch (RemoteException e) {
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
        Intent intent = new Intent("android.intent.action.SERVICE_STATE");
        Bundle data = new Bundle();
        state.fillInNotifierBundle(data);
        intent.putExtras(data);
        this.mContext.sendStickyBroadcast(intent);
    }

    private void broadcastSignalStrengthChanged(SignalStrength signalStrength) {
        long ident = Binder.clearCallingIdentity();
        try {
            this.mBatteryStats.notePhoneSignalStrength(signalStrength);
        } catch (RemoteException e) {
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
        Intent intent = new Intent("android.intent.action.SIG_STR");
        Bundle data = new Bundle();
        signalStrength.fillInNotifierBundle(data);
        intent.putExtras(data);
        this.mContext.sendStickyBroadcast(intent);
    }

    private void broadcastCallStateChanged(int state, String incomingNumber) {
        long ident = Binder.clearCallingIdentity();
        try {
            if (state == 0) {
                this.mBatteryStats.notePhoneOff();
            } else {
                this.mBatteryStats.notePhoneOn();
            }
        } catch (RemoteException e) {
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
        Intent intent = new Intent("android.intent.action.PHONE_STATE");
        intent.putExtra("state", DefaultPhoneNotifier.convertCallState(state).toString());
        if (!TextUtils.isEmpty(incomingNumber)) {
            intent.putExtra("incoming_number", incomingNumber);
        }
        this.mContext.sendBroadcast(intent, "android.permission.READ_PHONE_STATE");
    }

    private void broadcastDataConnectionStateChanged(int state, boolean isDataConnectivityPossible, String reason, String apn, String interfaceName) {
        Intent intent = new Intent("android.intent.action.ANY_DATA_STATE");
        intent.putExtra("state", DefaultPhoneNotifier.convertDataState(state).toString());
        if (!isDataConnectivityPossible) {
            intent.putExtra("networkUnvailable", true);
        }
        if (reason != null) {
            intent.putExtra("reason", reason);
        }
        intent.putExtra("apn", apn);
        intent.putExtra("iface", interfaceName);
        this.mContext.sendStickyBroadcast(intent);
    }

    private void broadcastDataConnectionFailed(String reason) {
        Intent intent = new Intent("android.intent.action.DATA_CONNECTION_FAILED");
        intent.putExtra("reason", reason);
        this.mContext.sendStickyBroadcast(intent);
    }

    private boolean checkNotifyPermission(String method) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.MODIFY_PHONE_STATE") == 0) {
            return true;
        }
        String msg = "Modify Phone State Permission Denial: " + method + " from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid();
        Log.w(TAG, msg);
        return false;
    }

    private void checkListenerPermission(int events) {
        if ((events & 16) != 0) {
            this.mContext.enforceCallingOrSelfPermission("android.permission.ACCESS_COARSE_LOCATION", null);
        }
        if ((events & PHONE_STATE_PERMISSION_MASK) != 0) {
            this.mContext.enforceCallingOrSelfPermission("android.permission.READ_PHONE_STATE", null);
        }
    }
}
