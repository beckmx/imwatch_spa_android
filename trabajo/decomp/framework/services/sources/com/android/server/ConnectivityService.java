package com.android.server;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.BluetoothPANStateTracker;
import android.net.ConnectivityManager;
import android.net.IConnectivityManager;
import android.net.MobileDataStateTracker;
import android.net.NetworkInfo;
import android.net.NetworkStateTracker;
import android.net.wifi.WifiStateTracker;
import android.os.Binder;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.ServiceManager;
import android.os.SystemProperties;
import android.provider.Settings;
import android.util.EventLog;
import android.util.Log;
import com.android.server.WindowManagerService;
import java.io.FileDescriptor;
import java.io.PrintWriter;

/* loaded from: classes.dex */
public class ConnectivityService extends IConnectivityManager.Stub {
    private static final boolean DBG = false;
    private static final int EVENTLOG_CONNECTIVITY_STATE_CHANGED = 50020;
    private static final String TAG = "ConnectivityService";
    private static int sDnsChangeCounter;
    private static ConnectivityService sServiceInstance;
    private NetworkStateTracker mActiveNetwork;
    private BluetoothPANStateTracker mBluetoothPANStateTracker;
    private Context mContext;
    private MobileDataStateTracker mMobileDataStateTracker;
    private NetworkStateTracker[] mNetTrackers;
    private int mNetworkPreference;
    private int mNumDnsEntries;
    private boolean mTestMode;
    private WifiStateTracker mWifiStateTracker;
    private WifiWatchdogService mWifiWatchdogService;

    private static class ConnectivityThread extends Thread {
        private Context mContext;

        private ConnectivityThread(Context context) {
            super("ConnectivityThread");
            this.mContext = context;
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            Looper.prepare();
            synchronized (this) {
                ConnectivityService unused = ConnectivityService.sServiceInstance = new ConnectivityService(this.mContext);
                notifyAll();
            }
            Looper.loop();
        }

        public static ConnectivityService getServiceInstance(Context context) {
            ConnectivityThread thread = new ConnectivityThread(context);
            thread.start();
            synchronized (thread) {
                while (ConnectivityService.sServiceInstance == null) {
                    try {
                        thread.wait();
                    } catch (InterruptedException e) {
                        Log.e(ConnectivityService.TAG, "Unexpected InterruptedException while waiting for ConnectivityService thread");
                    }
                }
            }
            return ConnectivityService.sServiceInstance;
        }
    }

    public static ConnectivityService getInstance(Context context) {
        return ConnectivityThread.getServiceInstance(context);
    }

    private ConnectivityService(Context context) {
        this.mContext = context;
        this.mNetTrackers = new NetworkStateTracker[3];
        Handler handler = new MyHandler();
        this.mNetworkPreference = getPersistedNetworkPreference();
        this.mWifiStateTracker = new WifiStateTracker(context, handler);
        ServiceManager.addService("wifi", new WifiService(context, this.mWifiStateTracker));
        this.mNetTrackers[1] = this.mWifiStateTracker;
        this.mMobileDataStateTracker = new MobileDataStateTracker(context, handler);
        this.mNetTrackers[0] = this.mMobileDataStateTracker;
        this.mBluetoothPANStateTracker = new BluetoothPANStateTracker(context, handler);
        this.mNetTrackers[2] = this.mBluetoothPANStateTracker;
        this.mActiveNetwork = null;
        this.mNumDnsEntries = 0;
        this.mTestMode = SystemProperties.get("cm.test.mode").equals("true") && SystemProperties.get("ro.build.type").equals("eng");
        NetworkStateTracker[] arr$ = this.mNetTrackers;
        for (NetworkStateTracker t : arr$) {
            t.startMonitoring();
        }
        this.mWifiWatchdogService = new WifiWatchdogService(context, this.mWifiStateTracker);
    }

    public synchronized void setNetworkPreference(int preference) {
        enforceChangePermission();
        if (ConnectivityManager.isNetworkTypeValid(preference) && this.mNetworkPreference != preference) {
            persistNetworkPreference(preference);
            this.mNetworkPreference = preference;
            enforcePreference();
        }
    }

    public int getNetworkPreference() {
        enforceAccessPermission();
        return this.mNetworkPreference;
    }

    private void persistNetworkPreference(int networkPreference) {
        ContentResolver cr = this.mContext.getContentResolver();
        Settings.Secure.putInt(cr, "network_preference", networkPreference);
    }

    private int getPersistedNetworkPreference() {
        ContentResolver cr = this.mContext.getContentResolver();
        int networkPrefSetting = Settings.Secure.getInt(cr, "network_preference", -1);
        if (networkPrefSetting != -1) {
            return networkPrefSetting;
        }
        return 1;
    }

    private void enforcePreference() {
        if (this.mActiveNetwork != null) {
            NetworkStateTracker[] arr$ = this.mNetTrackers;
            for (NetworkStateTracker t : arr$) {
                if (t == this.mActiveNetwork) {
                    int netType = t.getNetworkInfo().getType();
                    int otherNetType = netType == 2 ? 1 : 2;
                    if (t.getNetworkInfo().getType() != this.mNetworkPreference) {
                        NetworkStateTracker otherTracker = this.mNetTrackers[otherNetType];
                        if (otherTracker.isAvailable()) {
                            teardown(t);
                        }
                    }
                }
            }
        }
    }

    private boolean teardown(NetworkStateTracker netTracker) {
        if (!netTracker.teardown()) {
            return DBG;
        }
        netTracker.setTeardownRequested(true);
        return true;
    }

    public NetworkInfo getActiveNetworkInfo() {
        enforceAccessPermission();
        NetworkStateTracker[] arr$ = this.mNetTrackers;
        for (NetworkStateTracker t : arr$) {
            NetworkInfo info = t.getNetworkInfo();
            if (info.isConnected()) {
                return info;
            }
        }
        return null;
    }

    public NetworkInfo getNetworkInfo(int networkType) {
        NetworkStateTracker t;
        enforceAccessPermission();
        if (!ConnectivityManager.isNetworkTypeValid(networkType) || (t = this.mNetTrackers[networkType]) == null) {
            return null;
        }
        return t.getNetworkInfo();
    }

    public NetworkInfo[] getAllNetworkInfo() {
        enforceAccessPermission();
        NetworkInfo[] result = new NetworkInfo[this.mNetTrackers.length];
        NetworkStateTracker[] arr$ = this.mNetTrackers;
        int len$ = arr$.length;
        int i$ = 0;
        int i = 0;
        while (i$ < len$) {
            NetworkStateTracker t = arr$[i$];
            result[i] = t.getNetworkInfo();
            i$++;
            i++;
        }
        return result;
    }

    public boolean setRadios(boolean turnOn) {
        boolean result = true;
        enforceChangePermission();
        NetworkStateTracker[] arr$ = this.mNetTrackers;
        for (NetworkStateTracker t : arr$) {
            result = (t.setRadio(turnOn) && result) ? true : DBG;
        }
        return result;
    }

    public boolean setRadio(int netType, boolean turnOn) {
        enforceChangePermission();
        if (!ConnectivityManager.isNetworkTypeValid(netType)) {
            return DBG;
        }
        NetworkStateTracker tracker = this.mNetTrackers[netType];
        if (tracker == null || !tracker.setRadio(turnOn)) {
            return DBG;
        }
        return true;
    }

    public int startUsingNetworkFeature(int networkType, String feature) {
        NetworkStateTracker tracker;
        enforceChangePermission();
        if (ConnectivityManager.isNetworkTypeValid(networkType) && (tracker = this.mNetTrackers[networkType]) != null) {
            return tracker.startUsingNetworkFeature(feature, getCallingPid(), getCallingUid());
        }
        return -1;
    }

    public int stopUsingNetworkFeature(int networkType, String feature) {
        NetworkStateTracker tracker;
        enforceChangePermission();
        if (ConnectivityManager.isNetworkTypeValid(networkType) && (tracker = this.mNetTrackers[networkType]) != null) {
            return tracker.stopUsingNetworkFeature(feature, getCallingPid(), getCallingUid());
        }
        return -1;
    }

    public boolean requestRouteToHost(int networkType, int hostAddress) {
        enforceChangePermission();
        if (!ConnectivityManager.isNetworkTypeValid(networkType)) {
            return DBG;
        }
        NetworkStateTracker tracker = this.mNetTrackers[networkType];
        if (getNumConnectedNetworks() > 1) {
            return tracker.requestRouteToHost(hostAddress);
        }
        if (tracker.getNetworkInfo().getType() == networkType) {
            return true;
        }
        return DBG;
    }

    public boolean getBackgroundDataSetting() {
        if (Settings.Secure.getInt(this.mContext.getContentResolver(), "background_data", 1) == 1) {
            return true;
        }
        return DBG;
    }

    public void setBackgroundDataSetting(boolean allowBackgroundDataUsage) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.CHANGE_BACKGROUND_DATA_SETTING", TAG);
        if (getBackgroundDataSetting() != allowBackgroundDataUsage) {
            Settings.Secure.putInt(this.mContext.getContentResolver(), "background_data", allowBackgroundDataUsage ? 1 : 0);
            Intent broadcast = new Intent("android.net.conn.BACKGROUND_DATA_SETTING_CHANGED");
            this.mContext.sendBroadcast(broadcast);
        }
    }

    private int getNumConnectedNetworks() {
        int numConnectedNets = 0;
        NetworkStateTracker[] arr$ = this.mNetTrackers;
        for (NetworkStateTracker nt : arr$) {
            if (nt.getNetworkInfo().isConnected() && !nt.isTeardownRequested()) {
                numConnectedNets++;
            }
        }
        return numConnectedNets;
    }

    private void enforceAccessPermission() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.ACCESS_NETWORK_STATE", TAG);
    }

    private void enforceChangePermission() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.CHANGE_NETWORK_STATE", TAG);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleDisconnect(NetworkInfo info) {
        WifiStateTracker wifiStateTracker;
        this.mNetTrackers[info.getType()].setTeardownRequested(DBG);
        if (this.mActiveNetwork != null && info.getType() == this.mActiveNetwork.getNetworkInfo().getType()) {
            if (info.getType() == 0) {
                wifiStateTracker = this.mWifiStateTracker;
            } else {
                wifiStateTracker = this.mMobileDataStateTracker;
            }
            NetworkInfo switchTo = null;
            if (wifiStateTracker.isAvailable()) {
                this.mActiveNetwork = wifiStateTracker;
                switchTo = wifiStateTracker.getNetworkInfo();
                switchTo.setFailover(true);
                if (!switchTo.isConnectedOrConnecting()) {
                    wifiStateTracker.reconnect();
                }
            } else {
                wifiStateTracker.reconnect();
            }
            boolean otherNetworkConnected = DBG;
            Intent intent = new Intent("android.net.conn.CONNECTIVITY_CHANGE");
            intent.putExtra("networkInfo", info);
            if (info.isFailover()) {
                intent.putExtra("isFailover", true);
                info.setFailover(DBG);
            }
            if (info.getReason() != null) {
                intent.putExtra("reason", info.getReason());
            }
            if (info.getExtraInfo() != null) {
                intent.putExtra("extraInfo", info.getExtraInfo());
            }
            if (switchTo != null) {
                otherNetworkConnected = switchTo.isConnected();
                intent.putExtra("otherNetwork", switchTo);
            } else {
                intent.putExtra("noConnectivity", true);
            }
            this.mContext.sendStickyBroadcast(intent);
            if (switchTo != null && otherNetworkConnected) {
                sendConnectedBroadcast(switchTo);
            }
        }
    }

    private void sendConnectedBroadcast(NetworkInfo info) {
        Intent intent = new Intent("android.net.conn.CONNECTIVITY_CHANGE");
        intent.putExtra("networkInfo", info);
        if (info.isFailover()) {
            intent.putExtra("isFailover", true);
            info.setFailover(DBG);
        }
        if (info.getReason() != null) {
            intent.putExtra("reason", info.getReason());
        }
        if (info.getExtraInfo() != null) {
            intent.putExtra("extraInfo", info.getExtraInfo());
        }
        this.mContext.sendStickyBroadcast(intent);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleConnectionFailure(NetworkInfo info) {
        this.mNetTrackers[info.getType()].setTeardownRequested(DBG);
        if (getActiveNetworkInfo() == null) {
            String reason = info.getReason();
            String extraInfo = info.getExtraInfo();
            Intent intent = new Intent("android.net.conn.CONNECTIVITY_CHANGE");
            intent.putExtra("networkInfo", info);
            intent.putExtra("noConnectivity", true);
            if (reason != null) {
                intent.putExtra("reason", reason);
            }
            if (extraInfo != null) {
                intent.putExtra("extraInfo", extraInfo);
            }
            if (info.isFailover()) {
                intent.putExtra("isFailover", true);
                info.setFailover(DBG);
            }
            this.mContext.sendStickyBroadcast(intent);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleConnect(NetworkInfo info) {
        WifiStateTracker wifiStateTracker;
        boolean isFailover = info.isFailover();
        NetworkStateTracker thisNet = this.mNetTrackers[info.getType()];
        MobileDataStateTracker mobileDataStateTracker = null;
        if (info.getType() == 2) {
            wifiStateTracker = this.mWifiStateTracker;
        } else {
            wifiStateTracker = this.mBluetoothPANStateTracker;
        }
        NetworkInfo wifiInfo = this.mWifiStateTracker.getNetworkInfo();
        NetworkInfo mobileInfo = this.mMobileDataStateTracker.getNetworkInfo();
        if (wifiInfo.isConnected() && mobileInfo.isConnected()) {
            mobileDataStateTracker = this.mNetworkPreference == 1 ? this.mMobileDataStateTracker : this.mWifiStateTracker;
        }
        boolean toredown = DBG;
        thisNet.setTeardownRequested(DBG);
        if (!this.mTestMode && mobileDataStateTracker != null) {
            toredown = teardown(mobileDataStateTracker);
        }
        if (!toredown || mobileDataStateTracker.getNetworkInfo().getType() != info.getType()) {
            this.mActiveNetwork = thisNet;
            thisNet.updateNetworkSettings();
            sendConnectedBroadcast(info);
            if (isFailover) {
                wifiStateTracker.releaseWakeLock();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleScanResultsAvailable(NetworkInfo info) {
        int networkType = info.getType();
        if (networkType != 1) {
        }
        this.mNetTrackers[networkType].interpretScanResultsAvailable();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleNotificationChange(boolean visible, int id, Notification notification) {
        NotificationManager notificationManager = (NotificationManager) this.mContext.getSystemService("notification");
        if (visible) {
            notificationManager.notify(id, notification);
        } else {
            notificationManager.cancel(id);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleConnectivityChange() {
        int numConnectedNets = handleConfigurationChange();
        if (numConnectedNets > 1) {
            this.mMobileDataStateTracker.addPrivateRoutes();
            this.mMobileDataStateTracker.removeDefaultRoute();
        } else if (this.mMobileDataStateTracker.getNetworkInfo().isConnected()) {
            this.mMobileDataStateTracker.removePrivateRoutes();
            this.mMobileDataStateTracker.restoreDefaultRoute();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int handleConfigurationChange() {
        int index = 1;
        String lastDns = "";
        int numConnectedNets = 0;
        int stopValue = (-1) + 0;
        for (int netType = 1; netType != stopValue; netType--) {
            NetworkStateTracker nt = this.mNetTrackers[netType];
            if (nt.getNetworkInfo().isConnected() && !nt.isTeardownRequested()) {
                numConnectedNets++;
                String[] dnsList = nt.getNameServers();
                for (int i = 0; i < dnsList.length && dnsList[i] != null; i++) {
                    if (!dnsList[i].equals(lastDns)) {
                        SystemProperties.set("net.dns" + index, dnsList[i]);
                        lastDns = dnsList[i];
                        index++;
                    }
                }
            }
        }
        for (int i2 = index; i2 <= this.mNumDnsEntries; i2++) {
            SystemProperties.set("net.dns" + i2, "");
        }
        this.mNumDnsEntries = index - 1;
        int i3 = sDnsChangeCounter;
        sDnsChangeCounter = i3 + 1;
        SystemProperties.set("net.dnschange", String.valueOf(i3));
        return numConnectedNets;
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump ConnectivityService from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        if (this.mActiveNetwork == null) {
            pw.println("No active network");
        } else {
            pw.println("Active network: " + this.mActiveNetwork.getNetworkInfo().getTypeName());
        }
        pw.println();
        NetworkStateTracker[] arr$ = this.mNetTrackers;
        for (NetworkStateTracker nst : arr$) {
            pw.println(nst.getNetworkInfo());
            pw.println(nst);
            pw.println();
        }
    }

    private class MyHandler extends Handler {
        private MyHandler() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case 1:
                    NetworkInfo info = (NetworkInfo) msg.obj;
                    int eventLogParam = (info.getType() & 7) | ((info.getDetailedState().ordinal() & 63) << 3) | (info.getSubtype() << 9);
                    EventLog.writeEvent(ConnectivityService.EVENTLOG_CONNECTIVITY_STATE_CHANGED, eventLogParam);
                    if (info.getDetailedState() == NetworkInfo.DetailedState.FAILED) {
                        ConnectivityService.this.handleConnectionFailure(info);
                    } else if (info.getState() == NetworkInfo.State.DISCONNECTED) {
                        ConnectivityService.this.handleDisconnect(info);
                    } else if (info.getState() == NetworkInfo.State.SUSPENDED) {
                        ConnectivityService.this.handleDisconnect(info);
                    } else if (info.getState() == NetworkInfo.State.CONNECTED) {
                        ConnectivityService.this.handleConnect(info);
                    }
                    ConnectivityService.this.handleConnectivityChange();
                    return;
                case 2:
                    ConnectivityService.this.handleScanResultsAvailable((NetworkInfo) msg.obj);
                    return;
                case 3:
                    ConnectivityService.this.handleNotificationChange(msg.arg1 == 1, msg.arg2, (Notification) msg.obj);
                    break;
                case WindowManagerService.H.ANIMATE /* 4 */:
                    break;
                case WindowManagerService.H.ADD_STARTING /* 5 */:
                default:
                    return;
            }
            ConnectivityService.this.handleConfigurationChange();
        }
    }
}
