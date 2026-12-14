package com.android.server;

import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.net.DhcpInfo;
import android.net.NetworkInfo;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiStateTracker;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Random;

/* loaded from: classes.dex */
public class WifiWatchdogService {
    private static final boolean D = true;
    private static final String TAG = "WifiWatchdogService";
    private static final boolean V = false;
    private ContentResolver mContentResolver;
    private Context mContext;
    private WifiWatchdogHandler mHandler;
    private int mNumApsChecked;
    private boolean mShouldCancel;
    private String mSsid;
    private WifiWatchdogThread mThread;
    private WifiManager mWifiManager;
    private WifiStateTracker mWifiStateTracker;
    private WatchdogState mState = WatchdogState.IDLE;
    private BroadcastReceiver mReceiver = new BroadcastReceiver() { // from class: com.android.server.WifiWatchdogService.2
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action.equals("android.net.wifi.STATE_CHANGE")) {
                handleNetworkStateChanged((NetworkInfo) intent.getParcelableExtra("networkInfo"));
            } else if (action.equals("android.net.wifi.supplicant.CONNECTION_CHANGE")) {
                handleSupplicantConnectionChanged(intent.getBooleanExtra("connected", false));
            } else if (action.equals("android.net.wifi.WIFI_STATE_CHANGED")) {
                handleWifiStateChanged(intent.getIntExtra("wifi_state", 4));
            }
        }

        private void handleNetworkStateChanged(NetworkInfo info) {
            switch (AnonymousClass3.$SwitchMap$android$net$NetworkInfo$State[info.getState().ordinal()]) {
                case 1:
                    WifiInfo wifiInfo = WifiWatchdogService.this.mWifiManager.getConnectionInfo();
                    if (wifiInfo.getSSID() != null && wifiInfo.getBSSID() != null) {
                        WifiWatchdogService.this.onConnected(wifiInfo.getSSID(), wifiInfo.getBSSID());
                        break;
                    }
                    break;
                case 2:
                    WifiWatchdogService.this.onDisconnected();
                    break;
            }
        }

        private void handleSupplicantConnectionChanged(boolean connected) {
            if (!connected) {
                WifiWatchdogService.this.onDisconnected();
            }
        }

        private void handleWifiStateChanged(int wifiState) {
            if (wifiState == 1) {
                WifiWatchdogService.this.onDisconnected();
            } else if (wifiState == 3) {
                WifiWatchdogService.this.onEnabled();
            }
        }
    };

    private enum WatchdogState {
        IDLE,
        SLEEP,
        CHECKING_AP,
        SWITCHING_AP
    }

    WifiWatchdogService(Context context, WifiStateTracker wifiStateTracker) {
        this.mContext = context;
        this.mContentResolver = context.getContentResolver();
        this.mWifiStateTracker = wifiStateTracker;
        this.mWifiManager = (WifiManager) context.getSystemService("wifi");
        createThread();
        registerForSettingsChanges();
        if (isWatchdogEnabled()) {
            registerForWifiBroadcasts();
        }
    }

    private void registerForSettingsChanges() {
        ContentResolver contentResolver = this.mContext.getContentResolver();
        contentResolver.registerContentObserver(Settings.Secure.getUriFor("wifi_watchdog_on"), false, new ContentObserver(this.mHandler) { // from class: com.android.server.WifiWatchdogService.1
            @Override // android.database.ContentObserver
            public void onChange(boolean selfChange) {
                if (WifiWatchdogService.this.isWatchdogEnabled()) {
                    WifiWatchdogService.this.registerForWifiBroadcasts();
                    return;
                }
                WifiWatchdogService.this.unregisterForWifiBroadcasts();
                if (WifiWatchdogService.this.mHandler != null) {
                    WifiWatchdogService.this.mHandler.disableWatchdog();
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isWatchdogEnabled() {
        if (Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_on", 1) == 1) {
            return D;
        }
        return false;
    }

    private int getApCount() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_ap_count", 2);
    }

    private int getInitialIgnoredPingCount() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_initial_ignored_ping_count", 2);
    }

    private int getPingCount() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_ping_count", 4);
    }

    private int getPingTimeoutMs() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_ping_timeout_ms", 500);
    }

    private int getPingDelayMs() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_ping_delay_ms", 250);
    }

    private int getAcceptablePacketLossPercentage() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_acceptable_packet_loss_percentage", 25);
    }

    private int getMaxApChecks() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_max_ap_checks", 7);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isBackgroundCheckEnabled() {
        if (Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_background_check_enabled", 1) == 1) {
            return D;
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int getBackgroundCheckDelayMs() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_background_check_delay_ms", 60000);
    }

    private int getBackgroundCheckTimeoutMs() {
        return Settings.Secure.getInt(this.mContentResolver, "wifi_watchdog_background_check_timeout_ms", 1000);
    }

    private String getWatchList() {
        return Settings.Secure.getString(this.mContentResolver, "wifi_watchdog_watch_list");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void registerForWifiBroadcasts() {
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction("android.net.wifi.STATE_CHANGE");
        intentFilter.addAction("android.net.wifi.supplicant.CONNECTION_CHANGE");
        intentFilter.addAction("android.net.wifi.WIFI_STATE_CHANGED");
        this.mContext.registerReceiver(this.mReceiver, intentFilter);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void unregisterForWifiBroadcasts() {
        this.mContext.unregisterReceiver(this.mReceiver);
    }

    private void createThread() {
        this.mThread = new WifiWatchdogThread();
        this.mThread.start();
        waitForHandlerCreation();
    }

    private void waitForHandlerCreation() {
        synchronized (this) {
            while (this.mHandler == null) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    Log.e(TAG, "Interrupted while waiting on handler.");
                }
            }
        }
    }

    private static void myLogV(String message) {
        Log.v(TAG, "(" + Thread.currentThread().getName() + ") " + message);
    }

    private static void myLogD(String message) {
        Log.d(TAG, "(" + Thread.currentThread().getName() + ") " + message);
    }

    private int getDns() {
        DhcpInfo addressInfo = this.mWifiManager.getDhcpInfo();
        if (addressInfo != null) {
            return addressInfo.dns1;
        }
        return -1;
    }

    private boolean checkDnsConnectivity() {
        int dns = getDns();
        if (dns == -1) {
            return false;
        }
        int numInitialIgnoredPings = getInitialIgnoredPingCount();
        int numPings = getPingCount();
        int pingDelay = getPingDelayMs();
        int acceptableLoss = getAcceptablePacketLossPercentage();
        int pingCounter = 0;
        int successCounter = 0;
        if (numPings == 0) {
            return D;
        }
        for (int ignoredPingCounter = 0; ignoredPingCounter < numInitialIgnoredPings; ignoredPingCounter++) {
            if (shouldCancel()) {
                return false;
            }
            boolean dnsAlive = DnsPinger.isDnsReachable(dns, getPingTimeoutMs());
            if (dnsAlive) {
                pingCounter++;
                successCounter++;
            }
            if (shouldCancel()) {
                return false;
            }
            try {
                Thread.sleep(pingDelay);
            } catch (InterruptedException e) {
                Log.w(TAG, "Interrupted while pausing between pings", e);
            }
        }
        while (pingCounter < numPings) {
            if (shouldCancel()) {
                return false;
            }
            if (DnsPinger.isDnsReachable(dns, getPingTimeoutMs())) {
                successCounter++;
            }
            if (shouldCancel()) {
                return false;
            }
            try {
                Thread.sleep(pingDelay);
            } catch (InterruptedException e2) {
                Log.w(TAG, "Interrupted while pausing between pings", e2);
            }
            pingCounter++;
        }
        int packetLossPercentage = ((numPings - successCounter) * 100) / numPings;
        Log.d(TAG, packetLossPercentage + "% packet loss (acceptable is " + acceptableLoss + "%)");
        if (shouldCancel() || packetLossPercentage > acceptableLoss) {
            return false;
        }
        return D;
    }

    private boolean backgroundCheckDnsConnectivity() {
        int dns = getDns();
        if (dns == -1) {
            return false;
        }
        return DnsPinger.isDnsReachable(dns, getBackgroundCheckTimeoutMs());
    }

    private void cancelCurrentAction() {
        this.mShouldCancel = D;
    }

    private boolean shouldCancel() {
        return this.mShouldCancel;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onConnected(String ssid, String bssid) {
        cancelCurrentAction();
        if (this.mSsid == null || !this.mSsid.equals(ssid)) {
            this.mHandler.dispatchNetworkChanged(ssid);
        }
        if (requiresWatchdog(ssid, bssid)) {
            myLogD(ssid + " (" + bssid + ") requires the watchdog");
            this.mHandler.checkAp(new AccessPoint(ssid, bssid));
        } else {
            myLogD(ssid + " (" + bssid + ") does not require the watchdog");
            this.mHandler.idle();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onEnabled() {
        cancelCurrentAction();
        this.mHandler.reset();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onDisconnected() {
        cancelCurrentAction();
        this.mHandler.dispatchDisconnected();
        this.mHandler.idle();
    }

    private boolean requiresWatchdog(String ssid, String bssid) {
        WifiInfo info = null;
        if (ssid == null && (ssid = (info = this.mWifiManager.getConnectionInfo()).getSSID()) == null) {
            return false;
        }
        if (TextUtils.isEmpty(bssid)) {
            if (info == null) {
                info = this.mWifiManager.getConnectionInfo();
            }
            String bssid2 = info.getBSSID();
            if (TextUtils.isEmpty(bssid2)) {
                return false;
            }
        }
        if (isOnWatchList(ssid) && hasRequiredNumberOfAps(ssid)) {
            return D;
        }
        return false;
    }

    private boolean isOnWatchList(String ssid) {
        String watchList;
        if (ssid == null || (watchList = getWatchList()) == null) {
            return false;
        }
        String[] list = watchList.split(" *, *");
        for (String name : list) {
            if (ssid.equals(name)) {
                return D;
            }
        }
        return false;
    }

    private boolean hasRequiredNumberOfAps(String ssid) {
        List<ScanResult> results = this.mWifiManager.getScanResults();
        if (results == null) {
            return false;
        }
        int numApsRequired = getApCount();
        int numApsFound = 0;
        int resultsSize = results.size();
        for (int i = 0; i < resultsSize; i++) {
            ScanResult result = results.get(i);
            if (result != null && result.SSID != null && result.SSID.equals(ssid) && (numApsFound = numApsFound + 1) >= numApsRequired) {
                return D;
            }
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleNetworkChanged(String ssid) {
        this.mSsid = ssid;
        setIdleState(D);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleCheckAp(AccessPoint ap) {
        this.mShouldCancel = false;
        if (this.mState != WatchdogState.SLEEP) {
            this.mState = WatchdogState.CHECKING_AP;
            this.mNumApsChecked++;
            if (this.mNumApsChecked > getMaxApChecks()) {
                this.mHandler.sleep(this.mSsid);
                return;
            }
            boolean isApAlive = checkDnsConnectivity();
            if (isApAlive) {
                handleApAlive(ap);
            } else {
                handleApUnresponsive(ap);
            }
        }
    }

    private void handleApAlive(AccessPoint ap) {
        if (!shouldCancel()) {
            setIdleState(false);
            myLogD("AP is alive: " + ap.toString());
            this.mHandler.backgroundCheckAp(ap);
        }
    }

    private void handleApUnresponsive(AccessPoint ap) {
        if (!shouldCancel()) {
            this.mState = WatchdogState.SWITCHING_AP;
            myLogD("AP is dead: " + ap.toString());
            blacklistAp(ap.bssid);
        }
    }

    private void blacklistAp(String bssid) {
        if (!TextUtils.isEmpty(bssid) && !shouldCancel()) {
            if (!this.mWifiStateTracker.addToBlacklist(bssid)) {
            }
            myLogD("Blacklisting " + bssid);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleBackgroundCheckAp(AccessPoint ap) {
        this.mShouldCancel = false;
        if (this.mState != WatchdogState.SLEEP) {
            WifiInfo info = this.mWifiManager.getConnectionInfo();
            if (info.getSSID() != null && info.getSSID().equals(ap.ssid) && info.getBSSID() != null && info.getBSSID().equals(ap.bssid)) {
                boolean isApAlive = backgroundCheckDnsConnectivity();
                if (!shouldCancel()) {
                    if (isApAlive) {
                        this.mHandler.backgroundCheckAp(ap);
                    } else {
                        myLogD("Background check failed for " + ap.toString());
                        this.mHandler.checkAp(ap);
                    }
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleSleep(String ssid) {
        if (ssid != null && ssid.equals(this.mSsid)) {
            this.mState = WatchdogState.SLEEP;
            myLogD("Going to sleep for " + ssid);
            if (!this.mWifiStateTracker.clearBlacklist()) {
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleDisconnected() {
        setIdleState(false);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleIdle() {
        this.mShouldCancel = false;
        if (this.mState == WatchdogState.SLEEP) {
            Log.v(TAG, "  Sleeping (in " + this.mSsid + "), so returning");
        } else {
            setIdleState(false);
        }
    }

    private void setIdleState(boolean forceIdleState) {
        if (forceIdleState || this.mState != WatchdogState.SLEEP) {
            this.mState = WatchdogState.IDLE;
        }
        this.mNumApsChecked = 0;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleReset() {
        this.mWifiStateTracker.clearBlacklist();
        setIdleState(D);
    }

    private class WifiWatchdogThread extends Thread {
        WifiWatchdogThread() {
            super("WifiWatchdogThread");
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            Looper.prepare();
            synchronized (WifiWatchdogService.this) {
                WifiWatchdogService.this.mHandler = new WifiWatchdogHandler();
                WifiWatchdogService.this.notify();
            }
            Looper.loop();
        }
    }

    private class WifiWatchdogHandler extends Handler {
        static final int ACTION_BACKGROUND_CHECK_AP = 3;
        static final int ACTION_CHECK_AP = 1;
        static final int ACTION_IDLE = 2;
        static final int MESSAGE_DISABLE_WATCHDOG = 102;
        static final int MESSAGE_DISCONNECTED = 104;
        static final int MESSAGE_NETWORK_CHANGED = 103;
        static final int MESSAGE_RESET = 105;
        static final int MESSAGE_SLEEP = 101;

        private WifiWatchdogHandler() {
        }

        void checkAp(AccessPoint ap) {
            removeAllActions();
            sendMessage(obtainMessage(1, ap));
        }

        void backgroundCheckAp(AccessPoint ap) {
            if (WifiWatchdogService.this.isBackgroundCheckEnabled()) {
                removeAllActions();
                sendMessageDelayed(obtainMessage(3, ap), WifiWatchdogService.this.getBackgroundCheckDelayMs());
            }
        }

        void idle() {
            removeAllActions();
            sendMessage(obtainMessage(2));
        }

        void sleep(String ssid) {
            removeAllActions();
            sendMessage(obtainMessage(MESSAGE_SLEEP, ssid));
        }

        void disableWatchdog() {
            removeAllActions();
            sendMessage(obtainMessage(MESSAGE_DISABLE_WATCHDOG));
        }

        void dispatchNetworkChanged(String ssid) {
            removeAllActions();
            sendMessage(obtainMessage(MESSAGE_NETWORK_CHANGED, ssid));
        }

        void dispatchDisconnected() {
            removeAllActions();
            sendMessage(obtainMessage(MESSAGE_DISCONNECTED));
        }

        void reset() {
            removeAllActions();
            sendMessage(obtainMessage(MESSAGE_RESET));
        }

        private void removeAllActions() {
            removeMessages(1);
            removeMessages(2);
            removeMessages(3);
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case 1:
                    WifiWatchdogService.this.handleCheckAp((AccessPoint) msg.obj);
                    break;
                case 2:
                    WifiWatchdogService.this.handleIdle();
                    break;
                case 3:
                    WifiWatchdogService.this.handleBackgroundCheckAp((AccessPoint) msg.obj);
                    break;
                case MESSAGE_SLEEP /* 101 */:
                    WifiWatchdogService.this.handleSleep((String) msg.obj);
                    break;
                case MESSAGE_DISABLE_WATCHDOG /* 102 */:
                    WifiWatchdogService.this.handleIdle();
                    break;
                case MESSAGE_NETWORK_CHANGED /* 103 */:
                    WifiWatchdogService.this.handleNetworkChanged((String) msg.obj);
                    break;
                case MESSAGE_DISCONNECTED /* 104 */:
                    WifiWatchdogService.this.handleDisconnected();
                    break;
                case MESSAGE_RESET /* 105 */:
                    WifiWatchdogService.this.handleReset();
                    break;
            }
        }
    }

    /* renamed from: com.android.server.WifiWatchdogService$3, reason: invalid class name */
    static /* synthetic */ class AnonymousClass3 {
        static final /* synthetic */ int[] $SwitchMap$android$net$NetworkInfo$State = new int[NetworkInfo.State.values().length];

        static {
            try {
                $SwitchMap$android$net$NetworkInfo$State[NetworkInfo.State.CONNECTED.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
            try {
                $SwitchMap$android$net$NetworkInfo$State[NetworkInfo.State.DISCONNECTED.ordinal()] = 2;
            } catch (NoSuchFieldError e2) {
            }
        }
    }

    private static class AccessPoint {
        String bssid;
        String ssid;

        AccessPoint(String ssid, String bssid) {
            this.ssid = ssid;
            this.bssid = bssid;
        }

        private boolean hasNull() {
            if (this.ssid == null || this.bssid == null) {
                return WifiWatchdogService.D;
            }
            return false;
        }

        public boolean equals(Object o) {
            if (!(o instanceof AccessPoint)) {
                return false;
            }
            AccessPoint otherAp = (AccessPoint) o;
            boolean iHaveNull = hasNull();
            if ((iHaveNull && otherAp.hasNull()) || (otherAp.bssid != null && this.ssid.equals(otherAp.ssid) && this.bssid.equals(otherAp.bssid))) {
                return WifiWatchdogService.D;
            }
            return false;
        }

        public int hashCode() {
            if (this.ssid == null || this.bssid == null) {
                return 0;
            }
            return this.ssid.hashCode() + this.bssid.hashCode();
        }

        public String toString() {
            return this.ssid + " (" + this.bssid + ")";
        }
    }

    private static class DnsPinger {
        private static final int DNS_PORT = 53;
        private static final int DNS_QUERY_BASE_SIZE = 33;
        private static Random sRandom = new Random();

        private DnsPinger() {
        }

        static boolean isDnsReachable(int dns, int timeout) {
            try {
                DatagramSocket socket = new DatagramSocket();
                socket.setSoTimeout(timeout);
                byte[] buf = new byte[DNS_QUERY_BASE_SIZE];
                fillQuery(buf);
                byte[] parts = {(byte) (dns & 255), (byte) ((dns >> 8) & 255), (byte) ((dns >> 16) & 255), (byte) ((dns >> 24) & 255)};
                InetAddress dnsAddress = InetAddress.getByAddress(parts);
                DatagramPacket packet = new DatagramPacket(buf, buf.length, dnsAddress, DNS_PORT);
                socket.send(packet);
                DatagramPacket replyPacket = new DatagramPacket(buf, buf.length);
                socket.receive(replyPacket);
                return WifiWatchdogService.D;
            } catch (SocketException e) {
                return false;
            } catch (SocketTimeoutException e2) {
                return false;
            } catch (UnknownHostException e3) {
                return false;
            } catch (IOException e4) {
                return false;
            } catch (Exception e5) {
                Log.d(WifiWatchdogService.TAG, "DnsPinger.isReachable got an unknown exception", e5);
                return false;
            }
        }

        private static void fillQuery(byte[] buf) {
            for (int i = 0; i < buf.length; i++) {
                buf[i] = 0;
            }
            buf[0] = (byte) sRandom.nextInt(256);
            buf[1] = (byte) sRandom.nextInt(256);
            buf[2] = 1;
            buf[5] = 1;
            writeString(buf, 12, "www");
            writeString(buf, 16, "android");
            writeString(buf, 24, "com");
            buf[30] = 1;
            buf[32] = 1;
        }

        private static void writeString(byte[] buf, int startPos, String string) {
            int pos = startPos + 1;
            buf[startPos] = (byte) string.length();
            int i = 0;
            while (true) {
                int pos2 = pos;
                if (i < string.length()) {
                    pos = pos2 + 1;
                    buf[pos2] = (byte) string.charAt(i);
                    i++;
                } else {
                    return;
                }
            }
        }
    }
}
