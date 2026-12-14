package com.android.server;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.backup.IBackupManager;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.DhcpInfo;
import android.net.NetworkStateTracker;
import android.net.Uri;
import android.net.wifi.IWifiManager;
import android.net.wifi.ScanResult;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiNative;
import android.net.wifi.WifiStateTracker;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.PowerManager;
import android.os.Process;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import com.android.internal.app.IBatteryStats;
import com.android.server.am.BatteryStatsService;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public class WifiService extends IWifiManager.Stub {
    private static final String ACTION_DEVICE_IDLE = "com.android.server.WifiManager.action.DEVICE_IDLE";
    private static final boolean DBG = false;
    private static final long DEFAULT_IDLE_MILLIS = 900000;
    private static final int DEFAULT_WAKELOCK_TIMEOUT = 8000;
    private static final int IDLE_REQUEST = 0;
    private static final int MESSAGE_DISABLE_WIFI = 1;
    private static final int MESSAGE_ENABLE_WIFI = 0;
    private static final int MESSAGE_RELEASE_WAKELOCK = 4;
    private static final int MESSAGE_START_WIFI = 3;
    private static final int MESSAGE_STOP_WIFI = 2;
    private static final int SCAN_RESULT_BUFFER_SIZE = 512;
    private static final int SCAN_RESULT_CACHE_SIZE = 80;
    private static final boolean SET_DUE_TO_A_HIDDEN_NETWORK = true;
    private static final String TAG = "WifiService";
    private static final String WAKELOCK_TAG = "WifiService";
    private static PowerManager.WakeLock sDriverStopWakeLock;
    private static PowerManager.WakeLock sWakeLock;
    private AlarmManager mAlarmManager;
    private final IBatteryStats mBatteryStats;
    private Context mContext;
    private boolean mDeviceIdle;
    private int mFullLocksAcquired;
    private int mFullLocksReleased;
    private PendingIntent mIdleIntent;
    private final Map<Integer, Boolean> mIsHiddenNetworkPresent;
    private int mLastEnableUid;
    private final LockList mLocks;
    private int mMulticastDisabled;
    private int mMulticastEnabled;
    private final List<Multicaster> mMulticasters;
    private boolean mNeedReconfig;
    private int mNumHiddenNetworkPresent;
    private int mPluggedType;
    private final BroadcastReceiver mReceiver;
    private int mScanLocksAcquired;
    private int mScanLocksReleased;
    private final LinkedHashMap<String, ScanResult> mScanResultCache;
    private boolean mScreenOff;
    private final WifiHandler mWifiHandler;
    private int mWifiState;
    private final WifiStateTracker mWifiStateTracker;
    private static final Pattern scanResultPattern = Pattern.compile("\t+");
    private static int[] sValidRegulatoryChannelCounts = {11, 13, 14};

    WifiService(Context context, WifiStateTracker tracker) {
        boolean z = SET_DUE_TO_A_HIDDEN_NETWORK;
        this.mLocks = new LockList();
        this.mMulticasters = new ArrayList();
        this.mLastEnableUid = Process.myUid();
        this.mReceiver = new BroadcastReceiver() { // from class: com.android.server.WifiService.4
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context2, Intent intent) {
                String action = intent.getAction();
                long idleMillis = Settings.Gservices.getLong(WifiService.this.mContext.getContentResolver(), "wifi_idle_ms", WifiService.DEFAULT_IDLE_MILLIS);
                int stayAwakeConditions = Settings.System.getInt(WifiService.this.mContext.getContentResolver(), "stay_on_while_plugged_in", 0);
                if (action.equals("android.intent.action.SCREEN_ON")) {
                    Log.d("WifiService", "ACTION_SCREEN_ON");
                    WifiService.this.mAlarmManager.cancel(WifiService.this.mIdleIntent);
                    WifiService.this.mDeviceIdle = WifiService.DBG;
                    WifiService.this.mScreenOff = WifiService.DBG;
                    WifiService.this.mWifiStateTracker.enableRssiPolling(WifiService.SET_DUE_TO_A_HIDDEN_NETWORK);
                } else {
                    if (action.equals("android.intent.action.SCREEN_OFF")) {
                        Log.d("WifiService", "ACTION_SCREEN_OFF");
                        WifiService.this.mScreenOff = WifiService.SET_DUE_TO_A_HIDDEN_NETWORK;
                        WifiService.this.mWifiStateTracker.enableRssiPolling(WifiService.DBG);
                        if (!shouldWifiStayAwake(stayAwakeConditions, WifiService.this.mPluggedType)) {
                            WifiInfo info = WifiService.this.mWifiStateTracker.requestConnectionInfo();
                            if (info.getSupplicantState() != SupplicantState.COMPLETED) {
                                WifiService.this.mDeviceIdle = WifiService.SET_DUE_TO_A_HIDDEN_NETWORK;
                                WifiService.this.updateWifiState();
                                return;
                            } else {
                                long triggerTime = System.currentTimeMillis() + idleMillis;
                                Log.d("WifiService", "setting ACTION_DEVICE_IDLE timer for " + idleMillis + "ms");
                                WifiService.this.mAlarmManager.set(0, triggerTime, WifiService.this.mIdleIntent);
                                return;
                            }
                        }
                        return;
                    }
                    if (action.equals(WifiService.ACTION_DEVICE_IDLE)) {
                        Log.d("WifiService", "got ACTION_DEVICE_IDLE");
                        WifiService.this.mDeviceIdle = WifiService.SET_DUE_TO_A_HIDDEN_NETWORK;
                    } else if (action.equals("android.intent.action.BATTERY_CHANGED")) {
                        int pluggedType = intent.getIntExtra("plugged", 0);
                        Log.d("WifiService", "ACTION_BATTERY_CHANGED pluggedType: " + pluggedType);
                        if (!WifiService.this.mScreenOff || !shouldWifiStayAwake(stayAwakeConditions, WifiService.this.mPluggedType) || shouldWifiStayAwake(stayAwakeConditions, pluggedType)) {
                            WifiService.this.mPluggedType = pluggedType;
                        } else {
                            long triggerTime2 = System.currentTimeMillis() + idleMillis;
                            Log.d("WifiService", "setting ACTION_DEVICE_IDLE timer for " + idleMillis + "ms");
                            WifiService.this.mAlarmManager.set(0, triggerTime2, WifiService.this.mIdleIntent);
                            WifiService.this.mPluggedType = pluggedType;
                            return;
                        }
                    } else {
                        return;
                    }
                }
                WifiService.this.updateWifiState();
            }

            private boolean shouldWifiStayAwake(int stayAwakeConditions, int pluggedType) {
                int wifiSleepPolicy = Settings.System.getInt(WifiService.this.mContext.getContentResolver(), "wifi_sleep_policy", 0);
                return wifiSleepPolicy == 2 ? WifiService.SET_DUE_TO_A_HIDDEN_NETWORK : (wifiSleepPolicy != 1 || pluggedType == 0) ? shouldDeviceStayAwake(stayAwakeConditions, pluggedType) : WifiService.SET_DUE_TO_A_HIDDEN_NETWORK;
            }

            private boolean shouldDeviceStayAwake(int stayAwakeConditions, int pluggedType) {
                return (stayAwakeConditions & pluggedType) != 0 ? WifiService.SET_DUE_TO_A_HIDDEN_NETWORK : WifiService.DBG;
            }
        };
        this.mContext = context;
        this.mWifiStateTracker = tracker;
        this.mWifiStateTracker.enableRssiPolling(SET_DUE_TO_A_HIDDEN_NETWORK);
        this.mBatteryStats = BatteryStatsService.getService();
        this.mIsHiddenNetworkPresent = new HashMap();
        this.mNumHiddenNetworkPresent = 0;
        this.mScanResultCache = new LinkedHashMap<String, ScanResult>(SCAN_RESULT_CACHE_SIZE, 0.75f, z) { // from class: com.android.server.WifiService.1
            @Override // java.util.LinkedHashMap
            public boolean removeEldestEntry(Map.Entry<String, ScanResult> entry) {
                return WifiService.SCAN_RESULT_CACHE_SIZE < size() ? WifiService.SET_DUE_TO_A_HIDDEN_NETWORK : WifiService.DBG;
            }
        };
        HandlerThread wifiThread = new HandlerThread("WifiService");
        wifiThread.start();
        this.mWifiHandler = new WifiHandler(wifiThread.getLooper());
        this.mWifiState = 1;
        boolean wifiEnabled = getPersistedWifiEnabled();
        this.mAlarmManager = (AlarmManager) this.mContext.getSystemService("alarm");
        Intent idleIntent = new Intent(ACTION_DEVICE_IDLE, (Uri) null);
        this.mIdleIntent = PendingIntent.getBroadcast(this.mContext, 0, idleIntent, 0);
        PowerManager powerManager = (PowerManager) this.mContext.getSystemService("power");
        sWakeLock = powerManager.newWakeLock(1, "WifiService");
        sDriverStopWakeLock = powerManager.newWakeLock(1, "WifiService");
        this.mWifiStateTracker.setReleaseWakeLockCallback(new Runnable() { // from class: com.android.server.WifiService.2
            @Override // java.lang.Runnable
            public void run() {
                WifiService.this.mWifiHandler.removeMessages(4);
                synchronized (WifiService.sDriverStopWakeLock) {
                    if (WifiService.sDriverStopWakeLock.isHeld()) {
                        WifiService.sDriverStopWakeLock.release();
                    }
                }
            }
        });
        Log.i("WifiService", "WifiService starting up with Wi-Fi " + (wifiEnabled ? "enabled" : "disabled"));
        this.mContext.registerReceiver(new BroadcastReceiver() { // from class: com.android.server.WifiService.3
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context2, Intent intent) {
                WifiService.this.updateWifiState();
            }
        }, new IntentFilter("android.intent.action.AIRPLANE_MODE"));
        setWifiEnabledBlocking(wifiEnabled, DBG, Process.myUid());
    }

    private synchronized void initializeHiddenNetworksState() {
        resetHiddenNetworksState();
        List<WifiConfiguration> networks = getConfiguredNetworks();
        if (!networks.isEmpty()) {
            for (WifiConfiguration config : networks) {
                if (config != null && config.hiddenSSID) {
                    addOrUpdateHiddenNetwork(config.networkId, config.status != 1 ? true : DBG);
                }
            }
        }
    }

    private synchronized void resetHiddenNetworksState() {
        this.mNumHiddenNetworkPresent = 0;
        this.mIsHiddenNetworkPresent.clear();
    }

    private synchronized void markAllHiddenNetworksButOneAsNotPresent(int netId) {
        for (Map.Entry<Integer, Boolean> entry : this.mIsHiddenNetworkPresent.entrySet()) {
            if (entry != null) {
                Integer networkId = entry.getKey();
                if (networkId.intValue() != netId) {
                    updateNetworkIfHidden(networkId.intValue(), DBG);
                }
            }
        }
    }

    private synchronized void updateNetworkIfHidden(int netId, boolean present) {
        if (isHiddenNetwork(netId)) {
            addOrUpdateHiddenNetwork(netId, present);
        }
    }

    private synchronized void addOrUpdateHiddenNetwork(int netId, boolean present) {
        if (netId >= 0) {
            Boolean isPresent = this.mIsHiddenNetworkPresent.get(Integer.valueOf(netId));
            if (isPresent == null || isPresent.booleanValue() != present) {
                if (present) {
                    incrementHiddentNetworkPresentCounter();
                } else if (isPresent != null) {
                    decrementHiddentNetworkPresentCounter();
                }
                this.mIsHiddenNetworkPresent.put(Integer.valueOf(netId), Boolean.valueOf(present));
            }
        } else {
            Log.e("WifiService", "addOrUpdateHiddenNetwork(): Invalid (negative) network id!");
        }
    }

    private synchronized void removeNetworkIfHidden(int netId) {
        if (isHiddenNetwork(netId)) {
            removeHiddenNetwork(netId);
        }
    }

    private synchronized void removeHiddenNetwork(int netId) {
        if (netId >= 0) {
            Boolean isPresent = this.mIsHiddenNetworkPresent.remove(Integer.valueOf(netId));
            if (isPresent != null && isPresent.booleanValue()) {
                decrementHiddentNetworkPresentCounter();
            }
        } else {
            Log.e("WifiService", "removeHiddenNetwork(): Invalid (negative) network id!");
        }
    }

    private synchronized boolean isHiddenNetwork(int netId) {
        return this.mIsHiddenNetworkPresent.containsKey(Integer.valueOf(netId));
    }

    private void incrementHiddentNetworkPresentCounter() {
        this.mNumHiddenNetworkPresent++;
        if (1 == this.mNumHiddenNetworkPresent) {
            this.mWifiStateTracker.setScanMode(SET_DUE_TO_A_HIDDEN_NETWORK, SET_DUE_TO_A_HIDDEN_NETWORK);
        }
    }

    private void decrementHiddentNetworkPresentCounter() {
        if (this.mNumHiddenNetworkPresent > 0) {
            this.mNumHiddenNetworkPresent--;
            if (this.mNumHiddenNetworkPresent == 0) {
                this.mWifiStateTracker.setScanMode(DBG, SET_DUE_TO_A_HIDDEN_NETWORK);
                return;
            }
            return;
        }
        Log.e("WifiService", "Hidden-network counter invariant violation!");
    }

    private boolean getPersistedWifiEnabled() {
        ContentResolver cr = this.mContext.getContentResolver();
        try {
            return Settings.Secure.getInt(cr, "wifi_on") == 1 ? SET_DUE_TO_A_HIDDEN_NETWORK : DBG;
        } catch (Settings.SettingNotFoundException e) {
            Settings.Secure.putInt(cr, "wifi_on", 0);
            return DBG;
        }
    }

    private void persistWifiEnabled(boolean enabled) {
        ContentResolver cr = this.mContext.getContentResolver();
        Settings.Secure.putInt(cr, "wifi_on", enabled ? 1 : 0);
    }

    NetworkStateTracker getNetworkStateTracker() {
        return this.mWifiStateTracker;
    }

    public boolean pingSupplicant() {
        boolean pingCommand;
        enforceChangePermission();
        synchronized (this.mWifiStateTracker) {
            pingCommand = WifiNative.pingCommand();
        }
        return pingCommand;
    }

    public boolean startScan(boolean forceActive) {
        boolean scanCommand;
        enforceChangePermission();
        synchronized (this.mWifiStateTracker) {
            switch (AnonymousClass5.$SwitchMap$android$net$wifi$SupplicantState[this.mWifiStateTracker.getSupplicantState().ordinal()]) {
                case 1:
                case 2:
                case 3:
                case 4:
                    break;
                default:
                    WifiNative.setScanResultHandlingCommand(2);
                    break;
            }
            scanCommand = WifiNative.scanCommand(forceActive);
        }
        return scanCommand;
    }

    /* renamed from: com.android.server.WifiService$5, reason: invalid class name */
    static /* synthetic */ class AnonymousClass5 {
        static final /* synthetic */ int[] $SwitchMap$android$net$wifi$SupplicantState = new int[SupplicantState.values().length];

        static {
            try {
                $SwitchMap$android$net$wifi$SupplicantState[SupplicantState.DISCONNECTED.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
            try {
                $SwitchMap$android$net$wifi$SupplicantState[SupplicantState.INACTIVE.ordinal()] = 2;
            } catch (NoSuchFieldError e2) {
            }
            try {
                $SwitchMap$android$net$wifi$SupplicantState[SupplicantState.SCANNING.ordinal()] = 3;
            } catch (NoSuchFieldError e3) {
            }
            try {
                $SwitchMap$android$net$wifi$SupplicantState[SupplicantState.DORMANT.ordinal()] = 4;
            } catch (NoSuchFieldError e4) {
            }
        }
    }

    public boolean setWifiEnabled(boolean enable) {
        enforceChangePermission();
        if (this.mWifiHandler == null) {
            return DBG;
        }
        synchronized (this.mWifiHandler) {
            sWakeLock.acquire();
            this.mLastEnableUid = Binder.getCallingUid();
            sendEnableMessage(enable, SET_DUE_TO_A_HIDDEN_NETWORK, Binder.getCallingUid());
        }
        return SET_DUE_TO_A_HIDDEN_NETWORK;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean setWifiEnabledBlocking(boolean enable, boolean persist, int uid) {
        int eventualWifiState = enable ? 3 : 1;
        if (this.mWifiState == eventualWifiState) {
            return SET_DUE_TO_A_HIDDEN_NETWORK;
        }
        if (enable && isAirplaneModeOn()) {
            return DBG;
        }
        setWifiEnabledState(enable ? 2 : 0, uid);
        if (enable) {
            if (!WifiNative.loadDriver()) {
                Log.e("WifiService", "Failed to load Wi-Fi driver.");
                setWifiEnabledState(4, uid);
                return DBG;
            }
            if (!WifiNative.startSupplicant()) {
                WifiNative.unloadDriver();
                Log.e("WifiService", "Failed to start supplicant daemon.");
                setWifiEnabledState(4, uid);
                return DBG;
            }
            registerForBroadcasts();
            this.mWifiStateTracker.startEventLoop();
        } else {
            this.mContext.unregisterReceiver(this.mReceiver);
            this.mWifiStateTracker.setNotificationVisible(DBG, 0, DBG, 0);
            boolean failedToStopSupplicantOrUnloadDriver = DBG;
            if (!WifiNative.stopSupplicant()) {
                Log.e("WifiService", "Failed to stop supplicant daemon.");
                setWifiEnabledState(4, uid);
                failedToStopSupplicantOrUnloadDriver = SET_DUE_TO_A_HIDDEN_NETWORK;
            }
            this.mWifiStateTracker.resetInterface();
            if (!WifiNative.unloadDriver()) {
                Log.e("WifiService", "Failed to unload Wi-Fi driver.");
                if (!failedToStopSupplicantOrUnloadDriver) {
                    setWifiEnabledState(4, uid);
                    failedToStopSupplicantOrUnloadDriver = SET_DUE_TO_A_HIDDEN_NETWORK;
                }
            }
            if (failedToStopSupplicantOrUnloadDriver) {
                return DBG;
            }
        }
        if (persist) {
            persistWifiEnabled(enable);
        }
        setWifiEnabledState(eventualWifiState, uid);
        if (enable) {
            this.mWifiStateTracker.setNumAllowedChannels();
            initializeHiddenNetworksState();
        }
        return SET_DUE_TO_A_HIDDEN_NETWORK;
    }

    private void setWifiEnabledState(int wifiState, int uid) {
        int previousWifiState = this.mWifiState;
        long ident = Binder.clearCallingIdentity();
        try {
        } catch (RemoteException e) {
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
        if (wifiState == 3) {
            this.mBatteryStats.noteWifiOn(uid);
        } else {
            if (wifiState == 1) {
                this.mBatteryStats.noteWifiOff(uid);
            }
            this.mWifiState = wifiState;
            Intent intent = new Intent("android.net.wifi.WIFI_STATE_CHANGED");
            intent.addFlags(536870912);
            intent.putExtra("wifi_state", wifiState);
            intent.putExtra("previous_wifi_state", previousWifiState);
            this.mContext.sendStickyBroadcast(intent);
        }
        this.mWifiState = wifiState;
        Intent intent2 = new Intent("android.net.wifi.WIFI_STATE_CHANGED");
        intent2.addFlags(536870912);
        intent2.putExtra("wifi_state", wifiState);
        intent2.putExtra("previous_wifi_state", previousWifiState);
        this.mContext.sendStickyBroadcast(intent2);
    }

    private void enforceAccessPermission() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.ACCESS_WIFI_STATE", "WifiService");
    }

    private void enforceChangePermission() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.CHANGE_WIFI_STATE", "WifiService");
    }

    private void enforceMulticastChangePermission() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.CHANGE_WIFI_MULTICAST_STATE", "WifiService");
    }

    public int getWifiEnabledState() {
        enforceAccessPermission();
        return this.mWifiState;
    }

    public boolean disconnect() {
        boolean disconnectCommand;
        enforceChangePermission();
        synchronized (this.mWifiStateTracker) {
            disconnectCommand = WifiNative.disconnectCommand();
        }
        return disconnectCommand;
    }

    public boolean reconnect() {
        boolean reconnectCommand;
        enforceChangePermission();
        synchronized (this.mWifiStateTracker) {
            reconnectCommand = WifiNative.reconnectCommand();
        }
        return reconnectCommand;
    }

    public boolean reassociate() {
        boolean reassociateCommand;
        enforceChangePermission();
        synchronized (this.mWifiStateTracker) {
            reassociateCommand = WifiNative.reassociateCommand();
        }
        return reassociateCommand;
    }

    public List<WifiConfiguration> getConfiguredNetworks() {
        String listStr;
        enforceAccessPermission();
        synchronized (this.mWifiStateTracker) {
            listStr = WifiNative.listNetworksCommand();
        }
        List<WifiConfiguration> networks = new ArrayList<>();
        if (listStr != null) {
            String[] lines = listStr.split("\n");
            for (int i = 1; i < lines.length; i++) {
                String[] result = lines[i].split("\t");
                WifiConfiguration config = new WifiConfiguration();
                try {
                    config.networkId = Integer.parseInt(result[0]);
                    if (result.length > 3) {
                        if (result[3].indexOf("[CURRENT]") != -1) {
                            config.status = 0;
                        } else if (result[3].indexOf("[DISABLED]") != -1) {
                            config.status = 1;
                        } else {
                            config.status = 2;
                        }
                    } else {
                        config.status = 2;
                    }
                    synchronized (this.mWifiStateTracker) {
                        readNetworkVariables(config);
                    }
                    networks.add(config);
                } catch (NumberFormatException e) {
                }
            }
        }
        return networks;
    }

    private static void readNetworkVariables(WifiConfiguration config) {
        int netId = config.networkId;
        if (netId >= 0) {
            String value = WifiNative.getNetworkVariableCommand(netId, "ssid");
            if (!TextUtils.isEmpty(value)) {
                config.SSID = value;
            } else {
                config.SSID = null;
            }
            String value2 = WifiNative.getNetworkVariableCommand(netId, "bssid");
            if (!TextUtils.isEmpty(value2)) {
                config.BSSID = value2;
            } else {
                config.BSSID = null;
            }
            String value3 = WifiNative.getNetworkVariableCommand(netId, "priority");
            config.priority = -1;
            if (!TextUtils.isEmpty(value3)) {
                try {
                    config.priority = Integer.parseInt(value3);
                } catch (NumberFormatException e) {
                }
            }
            String value4 = WifiNative.getNetworkVariableCommand(netId, "scan_ssid");
            config.hiddenSSID = DBG;
            if (!TextUtils.isEmpty(value4)) {
                try {
                    config.hiddenSSID = Integer.parseInt(value4) != 0 ? SET_DUE_TO_A_HIDDEN_NETWORK : false;
                } catch (NumberFormatException e2) {
                }
            }
            String value5 = WifiNative.getNetworkVariableCommand(netId, "wep_tx_keyidx");
            config.wepTxKeyIndex = -1;
            if (!TextUtils.isEmpty(value5)) {
                try {
                    config.wepTxKeyIndex = Integer.parseInt(value5);
                } catch (NumberFormatException e3) {
                }
            }
            for (int i = 0; i < 4; i++) {
                String value6 = WifiNative.getNetworkVariableCommand(netId, WifiConfiguration.wepKeyVarNames[i]);
                if (!TextUtils.isEmpty(value6)) {
                    config.wepKeys[i] = value6;
                } else {
                    config.wepKeys[i] = null;
                }
            }
            String value7 = WifiNative.getNetworkVariableCommand(netId, "psk");
            if (!TextUtils.isEmpty(value7)) {
                config.preSharedKey = value7;
            } else {
                config.preSharedKey = null;
            }
            String value8 = WifiNative.getNetworkVariableCommand(config.networkId, "proto");
            if (!TextUtils.isEmpty(value8)) {
                String[] vals = value8.split(" ");
                for (String val : vals) {
                    int index = lookupString(val, WifiConfiguration.Protocol.strings);
                    if (index >= 0) {
                        config.allowedProtocols.set(index);
                    }
                }
            }
            String value9 = WifiNative.getNetworkVariableCommand(config.networkId, "key_mgmt");
            if (!TextUtils.isEmpty(value9)) {
                String[] vals2 = value9.split(" ");
                for (String val2 : vals2) {
                    int index2 = lookupString(val2, WifiConfiguration.KeyMgmt.strings);
                    if (index2 >= 0) {
                        config.allowedKeyManagement.set(index2);
                    }
                }
            }
            String value10 = WifiNative.getNetworkVariableCommand(config.networkId, "auth_alg");
            if (!TextUtils.isEmpty(value10)) {
                String[] vals3 = value10.split(" ");
                for (String val3 : vals3) {
                    int index3 = lookupString(val3, WifiConfiguration.AuthAlgorithm.strings);
                    if (index3 >= 0) {
                        config.allowedAuthAlgorithms.set(index3);
                    }
                }
            }
            String value11 = WifiNative.getNetworkVariableCommand(config.networkId, "pairwise");
            if (!TextUtils.isEmpty(value11)) {
                String[] vals4 = value11.split(" ");
                for (String val4 : vals4) {
                    int index4 = lookupString(val4, WifiConfiguration.PairwiseCipher.strings);
                    if (index4 >= 0) {
                        config.allowedPairwiseCiphers.set(index4);
                    }
                }
            }
            String value12 = WifiNative.getNetworkVariableCommand(config.networkId, "group");
            if (!TextUtils.isEmpty(value12)) {
                String[] vals5 = value12.split(" ");
                for (String val5 : vals5) {
                    int index5 = lookupString(val5, WifiConfiguration.GroupCipher.strings);
                    if (index5 >= 0) {
                        config.allowedGroupCiphers.set(index5);
                    }
                }
            }
        }
    }

    /* JADX WARN: Code restructure failed: missing block: B:92:0x0162, code lost:
    
        if (android.net.wifi.WifiNative.setNetworkVariableCommand(r9, "scan_ssid", java.lang.Integer.toString(r15.hiddenSSID ? 1 : 0)) != false) goto L96;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public synchronized int addOrUpdateNetwork(android.net.wifi.WifiConfiguration r15) {
        /*
            Method dump skipped, instructions count: 494
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.WifiService.addOrUpdateNetwork(android.net.wifi.WifiConfiguration):int");
    }

    private static String makeString(BitSet set, String[] strings) {
        StringBuffer buf = new StringBuffer();
        int nextSetBit = -1;
        BitSet set2 = set.get(0, strings.length);
        while (true) {
            nextSetBit = set2.nextSetBit(nextSetBit + 1);
            if (nextSetBit == -1) {
                break;
            }
            buf.append(strings[nextSetBit].replace('_', '-')).append(' ');
        }
        if (set2.cardinality() > 0) {
            buf.setLength(buf.length() - 1);
        }
        return buf.toString();
    }

    private static int lookupString(String string, String[] strings) {
        int size = strings.length;
        String string2 = string.replace('-', '_');
        for (int i = 0; i < size; i++) {
            if (string2.equals(strings[i])) {
                return i;
            }
        }
        return -1;
    }

    public boolean removeNetwork(int netId) {
        enforceChangePermission();
        removeNetworkIfHidden(netId);
        return this.mWifiStateTracker.removeNetwork(netId);
    }

    public boolean enableNetwork(int netId, boolean disableOthers) {
        boolean enableNetworkCommand;
        enforceChangePermission();
        synchronized (this) {
            if (disableOthers) {
                markAllHiddenNetworksButOneAsNotPresent(netId);
            }
            updateNetworkIfHidden(netId, SET_DUE_TO_A_HIDDEN_NETWORK);
        }
        synchronized (this.mWifiStateTracker) {
            enableNetworkCommand = WifiNative.enableNetworkCommand(netId, disableOthers);
        }
        return enableNetworkCommand;
    }

    public boolean disableNetwork(int netId) {
        boolean disableNetworkCommand;
        enforceChangePermission();
        updateNetworkIfHidden(netId, DBG);
        synchronized (this.mWifiStateTracker) {
            disableNetworkCommand = WifiNative.disableNetworkCommand(netId);
        }
        return disableNetworkCommand;
    }

    public WifiInfo getConnectionInfo() {
        enforceAccessPermission();
        return this.mWifiStateTracker.requestConnectionInfo();
    }

    public List<ScanResult> getScanResults() {
        String reply;
        enforceAccessPermission();
        synchronized (this.mWifiStateTracker) {
            reply = WifiNative.scanResultsCommand();
        }
        if (reply == null) {
            return null;
        }
        List<ScanResult> scanList = new ArrayList<>();
        int lineCount = 0;
        int replyLen = reply.length();
        int lineBeg = 0;
        for (int lineEnd = 0; lineEnd <= replyLen; lineEnd++) {
            if (lineEnd == replyLen || reply.charAt(lineEnd) == '\n') {
                lineCount++;
                if (lineCount == 1) {
                    lineBeg = lineEnd + 1;
                } else {
                    if (lineEnd > lineBeg) {
                        String line = reply.substring(lineBeg, lineEnd);
                        ScanResult scanResult = parseScanResult(line);
                        if (scanResult != null) {
                            scanList.add(scanResult);
                        }
                    }
                    lineBeg = lineEnd + 1;
                }
            }
        }
        this.mWifiStateTracker.setScanResultsList(scanList);
        return scanList;
    }

    private ScanResult parseScanResult(String line) {
        int frequency;
        int level;
        String flags;
        String ssid;
        ScanResult scanResult = null;
        if (line != null) {
            synchronized (this.mScanResultCache) {
                try {
                    String[] result = scanResultPattern.split(line);
                    if (3 <= result.length && result.length <= 5) {
                        String bssid = result[0];
                        try {
                            frequency = Integer.parseInt(result[1]);
                            level = Integer.parseInt(result[2]);
                            if (level > 0) {
                                level -= 256;
                            }
                        } catch (NumberFormatException e) {
                            frequency = 0;
                            level = 0;
                        }
                        ScanResult scanResult2 = this.mScanResultCache.get(bssid);
                        try {
                            if (scanResult2 != null) {
                                scanResult2.level = level;
                                scanResult = scanResult2;
                            } else {
                                if (result.length == 4) {
                                    if (result[3].charAt(0) == '[') {
                                        flags = result[3];
                                        ssid = "";
                                    } else {
                                        flags = "";
                                        ssid = result[3];
                                    }
                                } else if (result.length == 5) {
                                    flags = result[3];
                                    ssid = result[4];
                                } else {
                                    flags = "";
                                    ssid = "";
                                }
                                if (ssid.trim().length() > 0) {
                                    scanResult = new ScanResult(ssid, bssid, flags, level, frequency);
                                    this.mScanResultCache.put(bssid, scanResult);
                                } else {
                                    scanResult = scanResult2;
                                }
                            }
                        } catch (Throwable th) {
                            th = th;
                            throw th;
                        }
                    } else {
                        Log.w("WifiService", "Misformatted scan result text with " + result.length + " fields: " + line);
                    }
                } catch (Throwable th2) {
                    th = th2;
                }
            }
        }
        return scanResult;
    }

    WifiConfiguration parseScanFlags(String flags) {
        WifiConfiguration config = new WifiConfiguration();
        if (flags.length() == 0) {
            config.allowedKeyManagement.set(0);
        }
        return config;
    }

    public boolean saveConfiguration() {
        boolean result;
        enforceChangePermission();
        synchronized (this.mWifiStateTracker) {
            result = WifiNative.saveConfigCommand();
            if (result && this.mNeedReconfig) {
                this.mNeedReconfig = DBG;
                result = WifiNative.reloadConfigCommand();
                if (result) {
                    Intent intent = new Intent("android.net.wifi.NETWORK_IDS_CHANGED");
                    this.mContext.sendBroadcast(intent);
                }
            }
        }
        IBackupManager ibm = IBackupManager.Stub.asInterface(ServiceManager.getService("backup"));
        if (ibm != null) {
            try {
                ibm.dataChanged("com.android.providers.settings");
            } catch (Exception e) {
            }
        }
        return result;
    }

    public boolean setNumAllowedChannels(int numChannels) {
        enforceChangePermission();
        boolean found = DBG;
        int[] arr$ = sValidRegulatoryChannelCounts;
        int len$ = arr$.length;
        int i$ = 0;
        while (true) {
            if (i$ >= len$) {
                break;
            }
            int validChan = arr$[i$];
            if (validChan != numChannels) {
                i$++;
            } else {
                found = SET_DUE_TO_A_HIDDEN_NETWORK;
                break;
            }
        }
        if (!found) {
            return DBG;
        }
        Settings.Secure.putInt(this.mContext.getContentResolver(), "wifi_num_allowed_channels", numChannels);
        this.mWifiStateTracker.setNumAllowedChannels(numChannels);
        return SET_DUE_TO_A_HIDDEN_NETWORK;
    }

    public int getNumAllowedChannels() {
        int numChannels;
        enforceAccessPermission();
        synchronized (this.mWifiStateTracker) {
            numChannels = WifiNative.getNumAllowedChannelsCommand();
            if (numChannels < 0) {
                numChannels = Settings.Secure.getInt(this.mContext.getContentResolver(), "wifi_num_allowed_channels", -1);
            }
        }
        return numChannels;
    }

    public int[] getValidChannelCounts() {
        enforceAccessPermission();
        return sValidRegulatoryChannelCounts;
    }

    public DhcpInfo getDhcpInfo() {
        enforceAccessPermission();
        return this.mWifiStateTracker.getDhcpInfo();
    }

    private void sendEnableMessage(boolean enable, boolean persist, int uid) {
        Message msg = Message.obtain(this.mWifiHandler, enable ? 0 : 1, persist ? 1 : 0, uid);
        msg.sendToTarget();
    }

    private void sendStartMessage(boolean scanOnlyMode) {
        Message.obtain(this.mWifiHandler, 3, scanOnlyMode ? 1 : 0, 0).sendToTarget();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateWifiState() {
        int strongestLockMode;
        boolean wifiEnabled = getPersistedWifiEnabled();
        boolean airplaneMode = isAirplaneModeOn();
        boolean lockHeld = this.mLocks.hasLocks();
        boolean wifiShouldBeEnabled = wifiEnabled && !airplaneMode;
        boolean wifiShouldBeStarted = !this.mDeviceIdle || lockHeld;
        if (!this.mDeviceIdle || !lockHeld) {
            strongestLockMode = 1;
        } else {
            strongestLockMode = this.mLocks.getStrongestLockMode();
        }
        synchronized (this.mWifiHandler) {
            if (this.mWifiState != 2 || airplaneMode) {
                if (wifiShouldBeEnabled) {
                    if (wifiShouldBeStarted) {
                        sWakeLock.acquire();
                        sendEnableMessage(SET_DUE_TO_A_HIDDEN_NETWORK, DBG, this.mLastEnableUid);
                        sWakeLock.acquire();
                        sendStartMessage(strongestLockMode == 2);
                    } else {
                        int wakeLockTimeout = Settings.Secure.getInt(this.mContext.getContentResolver(), "wifi_mobile_data_transition_wakelock_timeout_ms", DEFAULT_WAKELOCK_TIMEOUT);
                        sDriverStopWakeLock.acquire();
                        this.mWifiHandler.sendEmptyMessage(2);
                        this.mWifiHandler.sendEmptyMessageDelayed(4, wakeLockTimeout);
                    }
                } else {
                    sWakeLock.acquire();
                    sendEnableMessage(DBG, DBG, this.mLastEnableUid);
                }
            }
        }
    }

    private void registerForBroadcasts() {
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction("android.intent.action.SCREEN_ON");
        intentFilter.addAction("android.intent.action.SCREEN_OFF");
        intentFilter.addAction("android.intent.action.BATTERY_CHANGED");
        intentFilter.addAction(ACTION_DEVICE_IDLE);
        this.mContext.registerReceiver(this.mReceiver, intentFilter);
    }

    private boolean isAirplaneSensitive() {
        String airplaneModeRadios = Settings.System.getString(this.mContext.getContentResolver(), "airplane_mode_radios");
        return (airplaneModeRadios == null || airplaneModeRadios.contains("wifi")) ? SET_DUE_TO_A_HIDDEN_NETWORK : DBG;
    }

    private boolean isAirplaneModeOn() {
        return (isAirplaneSensitive() && Settings.System.getInt(this.mContext.getContentResolver(), "airplane_mode_on", 0) == 1) ? SET_DUE_TO_A_HIDDEN_NETWORK : DBG;
    }

    private class WifiHandler extends Handler {
        public WifiHandler(Looper looper) {
            super(looper);
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case 0:
                    WifiService.this.setWifiEnabledBlocking(WifiService.SET_DUE_TO_A_HIDDEN_NETWORK, msg.arg1 == 1, msg.arg2);
                    WifiService.sWakeLock.release();
                    return;
                case 1:
                    WifiService.this.setWifiEnabledBlocking(WifiService.DBG, msg.arg1 == 1, msg.arg2);
                    WifiService.sWakeLock.release();
                    return;
                case 2:
                    WifiService.this.mWifiStateTracker.disconnectAndStop();
                    return;
                case 3:
                    WifiService.this.mWifiStateTracker.setScanOnlyMode(msg.arg1 != 0);
                    WifiService.this.mWifiStateTracker.restart();
                    WifiService.sWakeLock.release();
                    return;
                case 4:
                    synchronized (WifiService.sDriverStopWakeLock) {
                        if (WifiService.sDriverStopWakeLock.isHeld()) {
                            WifiService.sDriverStopWakeLock.release();
                        }
                    }
                    return;
                default:
                    return;
            }
        }
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump WifiService from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        pw.println("Wi-Fi is " + stateName(this.mWifiState));
        pw.println("Stay-awake conditions: " + Settings.System.getInt(this.mContext.getContentResolver(), "stay_on_while_plugged_in", 0));
        pw.println();
        pw.println("Internal state:");
        pw.println(this.mWifiStateTracker);
        pw.println();
        pw.println("Latest scan results:");
        List<ScanResult> scanResults = this.mWifiStateTracker.getScanResultsList();
        if (scanResults != null && scanResults.size() != 0) {
            pw.println("  BSSID              Frequency   RSSI  Flags             SSID");
            for (ScanResult r : scanResults) {
                Object[] objArr = new Object[5];
                objArr[0] = r.BSSID;
                objArr[1] = Integer.valueOf(r.frequency);
                objArr[2] = Integer.valueOf(r.level);
                objArr[3] = r.capabilities;
                objArr[4] = r.SSID == null ? "" : r.SSID;
                pw.printf("  %17s  %9d  %5d  %-16s  %s%n", objArr);
            }
        }
        pw.println();
        pw.println("Locks acquired: " + this.mFullLocksAcquired + " full, " + this.mScanLocksAcquired + " scan");
        pw.println("Locks released: " + this.mFullLocksReleased + " full, " + this.mScanLocksReleased + " scan");
        pw.println();
        pw.println("Locks held:");
        this.mLocks.dump(pw);
    }

    private static String stateName(int wifiState) {
        switch (wifiState) {
            case 0:
                return "disabling";
            case 1:
                return "disabled";
            case 2:
                return "enabling";
            case 3:
                return "enabled";
            case 4:
                return "unknown state";
            default:
                return "[invalid state]";
        }
    }

    private class WifiLock extends DeathRecipient {
        WifiLock(int lockMode, String tag, IBinder binder) {
            super(lockMode, tag, binder);
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            synchronized (WifiService.this.mLocks) {
                WifiService.this.releaseWifiLockLocked(this.mBinder);
            }
        }

        public String toString() {
            return "WifiLock{" + this.mTag + " type=" + this.mMode + " binder=" + this.mBinder + "}";
        }
    }

    private class LockList {
        private List<WifiLock> mList;

        private LockList() {
            this.mList = new ArrayList();
        }

        /* JADX INFO: Access modifiers changed from: private */
        public synchronized boolean hasLocks() {
            return !this.mList.isEmpty() ? WifiService.SET_DUE_TO_A_HIDDEN_NETWORK : WifiService.DBG;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public synchronized int getStrongestLockMode() {
            int i;
            if (!this.mList.isEmpty()) {
                Iterator i$ = this.mList.iterator();
                while (true) {
                    if (i$.hasNext()) {
                        WifiLock l = i$.next();
                        if (l.mMode == 1) {
                            i = 1;
                            break;
                        }
                    } else {
                        i = 2;
                        break;
                    }
                }
            } else {
                i = 1;
            }
            return i;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public void addLock(WifiLock lock) {
            if (findLockByBinder(lock.mBinder) < 0) {
                this.mList.add(lock);
            }
        }

        /* JADX INFO: Access modifiers changed from: private */
        public WifiLock removeLock(IBinder binder) {
            int index = findLockByBinder(binder);
            if (index < 0) {
                return null;
            }
            WifiLock ret = this.mList.remove(index);
            ret.unlinkDeathRecipient();
            return ret;
        }

        private int findLockByBinder(IBinder binder) {
            int size = this.mList.size();
            for (int i = size - 1; i >= 0; i--) {
                if (this.mList.get(i).mBinder == binder) {
                    return i;
                }
            }
            return -1;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public void dump(PrintWriter pw) {
            for (WifiLock l : this.mList) {
                pw.print("    ");
                pw.println(l);
            }
        }
    }

    public boolean acquireWifiLock(IBinder binder, int lockMode, String tag) {
        boolean acquireWifiLockLocked;
        this.mContext.enforceCallingOrSelfPermission("android.permission.WAKE_LOCK", null);
        if (lockMode != 1 && lockMode != 2) {
            return DBG;
        }
        WifiLock wifiLock = new WifiLock(lockMode, tag, binder);
        synchronized (this.mLocks) {
            acquireWifiLockLocked = acquireWifiLockLocked(wifiLock);
        }
        return acquireWifiLockLocked;
    }

    private boolean acquireWifiLockLocked(WifiLock wifiLock) {
        this.mLocks.addLock(wifiLock);
        int uid = Binder.getCallingUid();
        long ident = Binder.clearCallingIdentity();
        try {
            switch (wifiLock.mMode) {
                case 1:
                    this.mFullLocksAcquired++;
                    this.mBatteryStats.noteFullWifiLockAcquired(uid);
                    break;
                case 2:
                    this.mScanLocksAcquired++;
                    this.mBatteryStats.noteScanWifiLockAcquired(uid);
                    break;
            }
        } catch (RemoteException e) {
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
        updateWifiState();
        return SET_DUE_TO_A_HIDDEN_NETWORK;
    }

    public boolean releaseWifiLock(IBinder lock) {
        boolean releaseWifiLockLocked;
        this.mContext.enforceCallingOrSelfPermission("android.permission.WAKE_LOCK", null);
        synchronized (this.mLocks) {
            releaseWifiLockLocked = releaseWifiLockLocked(lock);
        }
        return releaseWifiLockLocked;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean releaseWifiLockLocked(IBinder lock) {
        WifiLock wifiLock = this.mLocks.removeLock(lock);
        boolean hadLock = wifiLock != null;
        if (hadLock) {
            int uid = Binder.getCallingUid();
            long ident = Binder.clearCallingIdentity();
            try {
                switch (wifiLock.mMode) {
                    case 1:
                        this.mFullLocksReleased++;
                        this.mBatteryStats.noteFullWifiLockReleased(uid);
                        break;
                    case 2:
                        this.mScanLocksReleased++;
                        this.mBatteryStats.noteScanWifiLockReleased(uid);
                        break;
                }
            } catch (RemoteException e) {
            } finally {
                Binder.restoreCallingIdentity(ident);
            }
        }
        updateWifiState();
        return hadLock;
    }

    private abstract class DeathRecipient implements IBinder.DeathRecipient {
        IBinder mBinder;
        int mMode;
        String mTag;

        DeathRecipient(int mode, String tag, IBinder binder) {
            this.mTag = tag;
            this.mMode = mode;
            this.mBinder = binder;
            try {
                this.mBinder.linkToDeath(this, 0);
            } catch (RemoteException e) {
                binderDied();
            }
        }

        void unlinkDeathRecipient() {
            this.mBinder.unlinkToDeath(this, 0);
        }
    }

    private class Multicaster extends DeathRecipient {
        Multicaster(String tag, IBinder binder) {
            super(Binder.getCallingUid(), tag, binder);
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            Log.e("WifiService", "Multicaster binderDied");
            synchronized (WifiService.this.mMulticasters) {
                int i = WifiService.this.mMulticasters.indexOf(this);
                if (i != -1) {
                    WifiService.this.removeMulticasterLocked(i, this.mMode);
                }
            }
        }

        public String toString() {
            return "Multicaster{" + this.mTag + " binder=" + this.mBinder + "}";
        }

        public int getUid() {
            return this.mMode;
        }
    }

    public void acquireMulticastLock(IBinder binder, String tag) {
        enforceMulticastChangePermission();
        synchronized (this.mMulticasters) {
            this.mMulticastEnabled++;
            this.mMulticasters.add(new Multicaster(tag, binder));
            WifiNative.stopPacketFiltering();
        }
        int uid = Binder.getCallingUid();
        Long ident = Long.valueOf(Binder.clearCallingIdentity());
        try {
            this.mBatteryStats.noteWifiMulticastEnabled(uid);
        } catch (RemoteException e) {
        } finally {
            Binder.restoreCallingIdentity(ident.longValue());
        }
    }

    public void releaseMulticastLock() {
        enforceMulticastChangePermission();
        int uid = Binder.getCallingUid();
        synchronized (this.mMulticasters) {
            this.mMulticastDisabled++;
            int size = this.mMulticasters.size();
            for (int i = size - 1; i >= 0; i--) {
                Multicaster m = this.mMulticasters.get(i);
                if (m != null && m.getUid() == uid) {
                    removeMulticasterLocked(i, uid);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void removeMulticasterLocked(int i, int uid) {
        Multicaster removed = this.mMulticasters.remove(i);
        if (removed != null) {
            removed.unlinkDeathRecipient();
        }
        if (this.mMulticasters.size() == 0) {
            WifiNative.startPacketFiltering();
        }
        Long ident = Long.valueOf(Binder.clearCallingIdentity());
        try {
            this.mBatteryStats.noteWifiMulticastDisabled(uid);
        } catch (RemoteException e) {
        } finally {
            Binder.restoreCallingIdentity(ident.longValue());
        }
    }

    public boolean isMulticastEnabled() {
        boolean z;
        enforceAccessPermission();
        synchronized (this.mMulticasters) {
            z = this.mMulticasters.size() > 0 ? SET_DUE_TO_A_HIDDEN_NETWORK : DBG;
        }
        return z;
    }
}
