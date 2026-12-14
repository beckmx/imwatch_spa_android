package it.kynetics.imwatch.iws;

import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.ToneGenerator;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.RemoteException;
import android.preference.PreferenceManager;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.ServerNotReachableException;
import it.imwatch.common.Configuration;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.iws.util.FontHelper;
import it.kynetics.imwatch.iws.IwsInterface;
import it.kynetics.imwatch.iws.activities.AlertDialogPinAct;
import it.kynetics.imwatch.iws.activities.BluetoothActivity;
import it.kynetics.imwatch.iws.activities.BluetoothCallbackInterface;
import it.kynetics.imwatch.iws.activities.BluetoothDeviceCallbackInterface;
import it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeAdapter;
import it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface;
import it.kynetics.imwatch.iws.activities.BluetoothDevicePropertiesActivity;
import it.kynetics.imwatch.iws.activities.BluetoothFacadeAdapter;
import it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface;
import it.kynetics.imwatch.iws.devm.DevmHelper;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.profile.AbstractProfileHelper;
import it.kynetics.imwatch.iws.profile.hfp.HfpHelper;
import it.kynetics.imwatch.iws.profile.map.MapHelper;
import it.kynetics.imwatch.iws.profile.pan.PanHelper;
import it.kynetics.imwatch.iws.profile.pba.PbaHelper;
import it.kynetics.imwatch.iws.receivers.BatteryBroadcastReceiver;
import it.kynetics.imwatch.iws.receivers.ScreenBroadcastReceiver;
import it.kynetics.imwatch.iws.utils.AlarmConnectionManager;
import it.kynetics.imwatch.iws.utils.BluetoothAdapterPowerStatus;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileConnectionStatus;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.GraphicError;
import it.kynetics.imwatch.iws.utils.ProfileConnectionUserChoice;
import it.kynetics.imwatch.iws.utils.ProfilesConnectionStatus;
import it.kynetics.imwatch.iws.wakeagent.TetheringConnectionStatus;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
public class ImWatchService extends Service {
    public static final String ALERT_DIALOG_ADDRESS = "ALERT_DIALOG_ADDRESS";
    public static final String ALERT_DIALOG_NAME = "ALERT_DIALOG_NAME";
    public static final String ALERT_DIALOG_PASSKEY = "ALERT_DIALOG_PASSKEY";
    private static final int CONNECTION = 1;
    private static final int DISCONNECTION = 2;
    private static PowerManager.WakeLock alarmWl;
    public static DevmHelper mDevmHelper;
    public static HfpHelper mHfpHelper;
    public static MapHelper mMapHelper;
    public static PanHelper mPanHelper;
    private Handler bluetoothActivityHandler;
    private PowerManager.WakeLock callsWl;
    private Runnable hfpConnection;
    private AlarmConnectionManager mAlarmManager;
    private BatteryBroadcastReceiver mBatteryChangeReceiver;
    private Handler mHandler;
    private boolean mHfpConnected;
    private boolean mMapConnected;
    private boolean mPanConnected;
    private PbaHelper mPbaHelper;
    private Runnable mapConnection;
    private PowerManager.WakeLock messagesWl;
    private Runnable panConnection;
    private SharedPreferences prefs;
    private PowerManager.WakeLock tetheringWl;
    private PowerManager.WakeLock wl;
    private static final String TAG = ImWatchService.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final ScreenBroadcastReceiver mScreenReceiver = new ScreenBroadcastReceiver();
    private static boolean mPanHasTodisconnect = false;
    private static boolean mPanHasToConnect = false;
    private LocalBinder mLocalBinder = new LocalBinder();
    private BluetoothDeviceFacadeAdapter mBtDeviceFacadeImpl = new BluetoothDeviceFacadeAdapter() { // from class: it.kynetics.imwatch.iws.ImWatchService.1
        @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface
        public void addCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface) {
            super.addCallbackHandler(bluetoothDeviceCallbackInterface);
            ImWatchService.mDevmHelper.addCallbackHandler(bluetoothDeviceCallbackInterface);
            Iterator it2 = ImWatchService.this.profileHelperMap.values().iterator();
            while (it2.hasNext()) {
                ((AbstractProfileHelper) it2.next()).addCallbackHandler(bluetoothDeviceCallbackInterface);
            }
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface
        public BluetoothDeviceInfo queryDeviceProperties(BluetoothAddress bluetoothAddress) throws IwsException {
            super.queryDeviceProperties(bluetoothAddress);
            return ImWatchService.mDevmHelper.getBluetoothDeviceInfo(ImWatchService.mDevmHelper.queryRemoteProperties(bluetoothAddress));
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface
        public void removeCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface) {
            super.removeCallbackHandler(bluetoothDeviceCallbackInterface);
            ImWatchService.mDevmHelper.removeCallbackHandler(bluetoothDeviceCallbackInterface);
            Iterator it2 = ImWatchService.this.profileHelperMap.values().iterator();
            while (it2.hasNext()) {
                ((AbstractProfileHelper) it2.next()).removeCallbackHandler(bluetoothDeviceCallbackInterface);
            }
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface
        public void setProfileConnectionFlag(BluetoothProfileType bluetoothProfileType, ProfileConnectionUserChoice profileConnectionUserChoice) {
            super.setProfileConnectionFlag(bluetoothProfileType, profileConnectionUserChoice);
            ImWatchService.this.setProfileConnectionFlag(bluetoothProfileType);
        }
    };
    private BluetoothFacadeAdapter mBtFacadeImpl = new BluetoothFacadeAdapter() { // from class: it.kynetics.imwatch.iws.ImWatchService.2
        @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
        public void addCallbackHandler(BluetoothCallbackInterface bluetoothCallbackInterface) {
            super.addCallbackHandler(bluetoothCallbackInterface);
            ImWatchService.mDevmHelper.addCallbackHandler(bluetoothCallbackInterface);
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
        public BluetoothAdapterPowerStatus getAdapterPowerStatus() throws IwsCodedException {
            super.getAdapterPowerStatus();
            return ImWatchService.mDevmHelper.getDevicePowerStatus();
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
        public String getImWatchAdapterName() {
            super.getImWatchAdapterName();
            return ImWatchService.mDevmHelper.getImWatchAdapterName();
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
        public void refreshRemoteDeviceList() throws IwsCodedException {
            super.refreshRemoteDeviceList();
            ImWatchService.mDevmHelper.startDeviceDiscovery();
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
        public void removeCallbackHandler(BluetoothCallbackInterface bluetoothCallbackInterface) {
            super.removeCallbackHandler(bluetoothCallbackInterface);
            ImWatchService.mDevmHelper.removeCallbackHandler(bluetoothCallbackInterface);
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeAdapter, it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
        public void setAdapterPowerStatus(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus) throws IwsException {
            super.setAdapterPowerStatus(bluetoothAdapterPowerStatus);
            ImWatchService.mDevmHelper.setDevicePowerStatus(bluetoothAdapterPowerStatus);
        }
    };
    private final Map<BluetoothProfileType, AbstractProfileHelper<?>> profileHelperMap = new EnumMap(BluetoothProfileType.class);
    private final ExecutorService mExecutorService = Executors.newFixedThreadPool(3);
    private final IwsInterface.Stub mBinder = new IwsInterface.Stub() { // from class: it.kynetics.imwatch.iws.ImWatchService.9
        @Override // it.kynetics.imwatch.iws.IwsInterface
        public void addCallbackHandler(IwsHfpCallback iwsHfpCallback) {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            if (ImWatchService.DEBUG) {
                Log.d(ImWatchService.TAG, "Adding callback handler...");
            }
            ImWatchService.mHfpHelper.addCallbackHandler(iwsHfpCallback);
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public int answerIncomingCall() {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            return ImWatchService.mHfpHelper.answerIncomingCall();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public int cancelDownload() throws RemoteException {
            if (ImWatchService.this.mPbaHelper == null) {
                throw new IllegalStateException("The PBA profile is not available.");
            }
            return ImWatchService.this.mPbaHelper.cancelDownload();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public int dialPhoneNumber(String str) {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            return ImWatchService.mHfpHelper.dialPhoneNumber(str);
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public int downloadAddressBook() throws RemoteException {
            if (ImWatchService.this.mPbaHelper == null) {
                throw new IllegalStateException("The PBA profile is not available.");
            }
            return ImWatchService.this.mPbaHelper.downloadPhoneBook();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public String getConnectedPhoneName() throws RemoteException {
            return "";
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public Bundle getCurrentCallInfo() throws RemoteException {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            return ImWatchService.mHfpHelper.getCurrentCallInfo();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public String getPreferredPhoneName() throws RemoteException {
            String str = null;
            try {
                BluetoothAddress preferredAddressDevice = ImWatchService.mDevmHelper.getPreferredAddressDevice();
                if (preferredAddressDevice != null) {
                    BluetoothDeviceInfo bluetoothDeviceInfo = ImWatchService.mDevmHelper.getBluetoothDeviceInfo(ImWatchService.mDevmHelper.queryRemoteProperties(preferredAddressDevice));
                    str = bluetoothDeviceInfo.getName() != null ? bluetoothDeviceInfo.getName() : "";
                    Log.i(ImWatchService.TAG, "Bluetooth preferred device name: " + str);
                }
            } catch (IwsCodedException e) {
                Log.w(ImWatchService.TAG, "IWS coded exception while getting Bluetooth preferred device name", e);
            } catch (IwsException e2) {
                Log.w(ImWatchService.TAG, "IWS exception while getting Bluetooth preferred device name", e2);
            }
            return str;
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public long getStartCallTime() throws RemoteException {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            return ImWatchService.mHfpHelper.getCallStartTime();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public int hangUpCall() {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            return ImWatchService.mHfpHelper.hangUpCall();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public boolean isBluetoothOn() {
            try {
                return ImWatchService.this.mBtFacadeImpl.getAdapterPowerStatus() == BluetoothAdapterPowerStatus.ON;
            } catch (IwsCodedException e) {
                e.printStackTrace();
                return false;
            }
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public boolean isCalling() {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            return ImWatchService.mHfpHelper.isCalling();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public boolean isContactsDownloading() throws RemoteException {
            return ImWatchService.this.mPbaHelper != null && ImWatchService.this.mPbaHelper.isDownloading();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public boolean isHfpInCall() throws RemoteException {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            return ImWatchService.mHfpHelper.isHfpInCall();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public boolean isHfrmConnected() {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            try {
                return ImWatchService.mHfpHelper.getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED;
            } catch (IwsException e) {
                Log.e(ImWatchService.TAG, "Error while determining HFP connection status.", e);
                return false;
            }
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public boolean isPbaConnected() {
            if (ImWatchService.this.mPbaHelper == null) {
                throw new IllegalStateException("The Pba profile is not available.");
            }
            return ImWatchService.this.mPbaHelper.getConnectedAddress() != null;
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public void muteRingtone() throws RemoteException {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            ImWatchService.mHfpHelper.muteRingtone();
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public void removeCallbackHandler(IwsHfpCallback iwsHfpCallback) {
            if (ImWatchService.mHfpHelper == null) {
                throw new IllegalStateException("The HFP profile is not available.");
            }
            if (ImWatchService.DEBUG) {
                Log.d(ImWatchService.TAG, "Removing callback handler...");
            }
            ImWatchService.mHfpHelper.removeCallbackHandler(iwsHfpCallback);
        }

        @Override // it.kynetics.imwatch.iws.IwsInterface
        public void setBluetoothPower(boolean z) {
            try {
                ImWatchService.this.mBtFacadeImpl.setAdapterPowerStatus(z ? BluetoothAdapterPowerStatus.ON : BluetoothAdapterPowerStatus.OFF);
                SharedPreferences.Editor edit = PreferenceManager.getDefaultSharedPreferences(ImWatchService.this).edit();
                edit.putBoolean(ImWatchService.this.getString(R.string.bt_enabled), z);
                edit.commit();
            } catch (IwsException e) {
                Log.e(ImWatchService.TAG, "Unable to set the Bluetooth power to " + (z ? "on" : "off"), e);
            }
        }
    };

    public class LocalBinder extends Binder {
        public LocalBinder() {
        }

        public BluetoothDeviceFacadeInterface getBluetoothDeviceFacade() {
            return ImWatchService.this.mBtDeviceFacadeImpl;
        }

        public BluetoothFacadeInteface getBluetoothFacade() {
            return ImWatchService.this.mBtFacadeImpl;
        }

        public DevmHelper getDevmHelper() {
            return ImWatchService.mDevmHelper;
        }

        public ImWatchService getImWatchService() {
            return ImWatchService.this;
        }

        public void sendUserConfirmation(String str, boolean z) {
            ImWatchService.mDevmHelper.sendUserConfirmation(new BluetoothAddress(str), z);
        }

        public void setBluetoothActivityHandler(Handler handler) {
            ImWatchService.this.bluetoothActivityHandler = handler;
        }
    }

    public static void acquireAlarmWakeLock() {
        alarmWl.acquire();
    }

    private int checkProfilesConnection(boolean z, boolean z2, boolean z3) {
        if (DEBUG) {
            Log.v(TAG, "Checking profile connections");
        }
        if (z2) {
            this.mExecutorService.execute(this.hfpConnection);
        }
        if (z) {
            this.mExecutorService.execute(this.panConnection);
        }
        if (!z3) {
            return 0;
        }
        this.mExecutorService.execute(this.mapConnection);
        return 0;
    }

    private void dispose() throws IwsException {
        Log.d(TAG, "Unregistering Battery state listener");
        if (mScreenReceiver != null) {
            unregisterReceiver(mScreenReceiver);
        }
        if (this.mBatteryChangeReceiver != null) {
            unregisterReceiver(this.mBatteryChangeReceiver);
        }
        Log.d(TAG, "Stopping and disposing Bluetooth helpers");
        if (mMapHelper != null) {
            mMapHelper.dispose();
            mMapHelper = null;
        }
        if (mPanHelper != null) {
            mPanHelper.dispose();
            mPanHelper = null;
        }
        if (mHfpHelper != null) {
            mHfpHelper.dispose();
            mHfpHelper = null;
        }
        if (this.mPbaHelper != null) {
            if (this.mPbaHelper.isDownloading()) {
                this.mPbaHelper.cancelDownload();
            }
            this.mPbaHelper.dispose();
            this.mPbaHelper = null;
        }
        if (mDevmHelper != null) {
            mDevmHelper.dispose();
            mDevmHelper = null;
        }
    }

    public static boolean getPanHasToConnect() {
        return mPanHasToConnect;
    }

    public static boolean getPanHasToDisconnect() {
        return mPanHasTodisconnect;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void init() {
        try {
            Log.d(TAG, "Initializing Bluetooth helpers");
            mDevmHelper = new DevmHelper(this);
            mDevmHelper.init();
            if (mHfpHelper == null) {
                mHfpHelper = new HfpHelper(this);
            } else {
                mHfpHelper.setServiceInstance(this);
            }
            if (mPanHelper == null) {
                mPanHelper = new PanHelper(this);
            } else {
                mPanHelper.setServiceInstance(this);
            }
            if (mMapHelper == null) {
                mMapHelper = new MapHelper(this);
            } else {
                mMapHelper.setServiceInstance(this);
            }
            this.profileHelperMap.put(BluetoothProfileType.CALLS, mHfpHelper);
            this.profileHelperMap.put(BluetoothProfileType.TETHERING, mPanHelper);
            this.profileHelperMap.put(BluetoothProfileType.MESSAGES, mMapHelper);
            this.mPbaHelper = new PbaHelper(this);
            this.mHfpConnected = false;
            this.mPanConnected = false;
            ProfilesConnectionStatus.init(getPanHelper(), getHfpHelper());
            this.mAlarmManager = new AlarmConnectionManager(this, this.mBinder);
            ScreenBroadcastReceiver.setImWatchService(this);
            GraphicError.setImWatchService(this);
            PowerManager powerManager = (PowerManager) getSystemService("power");
            this.wl = powerManager.newWakeLock(1, "BEEP");
            this.tetheringWl = powerManager.newWakeLock(1, "Tethering connection");
            this.callsWl = powerManager.newWakeLock(1, "Calls connection");
            this.messagesWl = powerManager.newWakeLock(1, "Messages connection");
            alarmWl = powerManager.newWakeLock(1, "AlarmManager Wl");
            alarmWl.setReferenceCounted(false);
            this.panConnection = new Runnable() { // from class: it.kynetics.imwatch.iws.ImWatchService.4
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        ImWatchService.mPanHelper.checkConnection(ImWatchService.this.tetheringWl);
                    } catch (Throwable th) {
                        Log.e(ImWatchService.class.getSimpleName(), "Profile connection status following has stopped!", th);
                    }
                }
            };
            this.hfpConnection = new Runnable() { // from class: it.kynetics.imwatch.iws.ImWatchService.5
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        ImWatchService.mHfpHelper.checkConnection(ImWatchService.this.callsWl);
                    } catch (Throwable th) {
                        Log.e(ImWatchService.class.getSimpleName(), "Profile connection status following has stopped!", th);
                    }
                }
            };
            this.mapConnection = new Runnable() { // from class: it.kynetics.imwatch.iws.ImWatchService.6
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        ImWatchService.mMapHelper.checkConnection(ImWatchService.this.messagesWl);
                    } catch (Throwable th) {
                        Log.e(ImWatchService.class.getSimpleName(), "Profile connection status following has stopped!", th);
                    }
                }
            };
            this.prefs = PreferenceManager.getDefaultSharedPreferences(this);
            boolean z = this.prefs.getBoolean(getString(R.string.bt_enabled), true);
            ProfilesConnectionStatus.setBluetoothEnabled(z);
            if (z) {
                rebootBt();
            }
            boolean z2 = this.prefs.getBoolean(mPanHelper.preferenceKey(this), false);
            TetheringConnectionStatus.setPanEnabled(z2);
            ProfilesConnectionStatus.setTetheringEnabled(z2);
            ProfilesConnectionStatus.setCallsEnabled(this.prefs.getBoolean(mHfpHelper.preferenceKey(this), false));
            ProfilesConnectionStatus.setMapEnabled(this.prefs.getBoolean(mMapHelper.preferenceKey(this), false));
            Log.d(TAG, "Registering Battery state listener");
            this.mBatteryChangeReceiver = new BatteryBroadcastReceiver(this.mBinder);
            registerReceiver(this.mBatteryChangeReceiver, new IntentFilter("android.intent.action.BATTERY_CHANGED"));
        } catch (IwsException e) {
            GraphicError.showErrorToast(this, e);
            Log.e(TAG, "i'm Watch Service error while initializing the service.", e);
            retryStart();
        } catch (ServerNotReachableException e2) {
            GraphicError.showErrorToast(this, e2);
            Log.e(TAG, "Server not reachable error while initializing the service.", e2);
            retryStart();
        }
    }

    private boolean isBeepConnectionEnabled() {
        return this.prefs.getBoolean(getString(R.string.bt_beep_connection_enabled), false);
    }

    private boolean isBeepDisconnectionEnabled() {
        return this.prefs.getBoolean(getString(R.string.bt_beep_disconnection_enabled), false);
    }

    private void playBeep(int i) {
        ToneGenerator toneGenerator = new ToneGenerator(1, 100);
        switch (i) {
            case 1:
                if (isBeepConnectionEnabled()) {
                    toneGenerator.startTone(28);
                    break;
                }
                break;
            case 2:
                if (isBeepDisconnectionEnabled()) {
                    toneGenerator.startTone(94);
                    break;
                }
                break;
            default:
                Log.e(TAG, "Beep not supported!");
                break;
        }
    }

    private void rebootBt() {
        new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.ImWatchService.7
            @Override // java.lang.Runnable
            public void run() {
                try {
                    ImWatchService.this.mBinder.setBluetoothPower(false);
                } catch (RemoteException e) {
                }
                try {
                    Thread.sleep(2000L);
                } catch (InterruptedException e2) {
                }
                try {
                    ImWatchService.this.mBinder.setBluetoothPower(true);
                } catch (RemoteException e3) {
                }
            }
        }).start();
    }

    public static void releaseAlarmWakeLock() {
        if (alarmWl.isHeld()) {
            alarmWl.release();
        }
    }

    private void retryStart() {
        this.mHandler.postDelayed(new Runnable() { // from class: it.kynetics.imwatch.iws.ImWatchService.8
            @Override // java.lang.Runnable
            public void run() {
                Log.w(ImWatchService.TAG, "FATAL: Exception while initializating the service. Retrying in 10 seconds");
                ImWatchService.this.init();
            }
        }, Configuration.NOTIFICATION_WAKE_LOCK_TIMEOUT_MILLIS);
    }

    public static void setPanHasToConnect(boolean z) {
        mPanHasToConnect = z;
    }

    public static void setPanHasToDisconnect(boolean z) {
        mPanHasTodisconnect = z;
    }

    public void checkProfileConnection(BluetoothProfileType bluetoothProfileType) {
        switch (bluetoothProfileType) {
            case TETHERING:
                this.mExecutorService.execute(this.panConnection);
                break;
            case CALLS:
                this.mExecutorService.execute(this.hfpConnection);
                break;
            case MESSAGES:
                this.mExecutorService.execute(this.mapConnection);
                break;
        }
    }

    public AlarmConnectionManager getAlarmConnectionManager() {
        return this.mAlarmManager;
    }

    public Handler getBluetoothActivityHandler() {
        return this.bluetoothActivityHandler;
    }

    public DevmHelper getDevmHelper() {
        return mDevmHelper;
    }

    public HfpHelper getHfpHelper() {
        return mHfpHelper;
    }

    public MapHelper getMapHelper() {
        return mMapHelper;
    }

    public PanHelper getPanHelper() {
        return mPanHelper;
    }

    public PbaHelper getPbaHelper() {
        return this.mPbaHelper;
    }

    public AbstractProfileHelper<?> getProfileHelper(BluetoothProfileType bluetoothProfileType) {
        return this.profileHelperMap.get(bluetoothProfileType);
    }

    public void handleConnectedEvent(BluetoothProfileType bluetoothProfileType) {
        if (!this.wl.isHeld()) {
            this.wl.acquire();
        }
        this.mAlarmManager.connectedEvent();
        if (DEBUG) {
            Log.d(TAG, "Profile " + bluetoothProfileType.toString() + " has connected. Setting alarm to max interval...");
        }
        if (getPanHasToConnect() && bluetoothProfileType == BluetoothProfileType.TETHERING) {
            setPanHasToConnect(false);
        } else {
            playBeep(1);
        }
        if (this.wl.isHeld()) {
            this.wl.release();
        }
    }

    public void handleDisconnectedEvent(BluetoothProfileType bluetoothProfileType) {
        if (!this.wl.isHeld()) {
            this.wl.acquire();
        }
        this.mAlarmManager.disconnectedEvent();
        if (DEBUG) {
            Log.d(TAG, "Profile: " + bluetoothProfileType.toString() + " has disconnected. Resetting alarms...");
        }
        if (getPanHasToDisconnect() && bluetoothProfileType == BluetoothProfileType.TETHERING) {
            setPanHasToDisconnect(false);
        } else if (!ProfilesConnectionStatus.isTetheringConnected() && !ProfilesConnectionStatus.isCallsConnected()) {
            playBeep(2);
        }
        if (this.wl.isHeld()) {
            this.wl.release();
        }
    }

    public boolean isHfpConnected() {
        return this.mHfpConnected;
    }

    public boolean isMapConnected() {
        return this.mMapConnected;
    }

    public boolean isPanConnected() {
        return this.mPanConnected;
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        Log.d(TAG, "Binding ImWatchService");
        String stringExtra = intent.getStringExtra("sourceClassName");
        return (BluetoothActivity.class.getName().equals(stringExtra) || BluetoothDevicePropertiesActivity.class.getName().equals(stringExtra) || HfpHelper.class.getName().equals(stringExtra) || PanHelper.class.getName().equals(stringExtra) || AlertDialogPinAct.class.getName().equals(stringExtra)) ? this.mLocalBinder : this.mBinder;
    }

    @Override // android.app.Service
    public void onCreate() {
        Log.d(TAG, "Creating ImWatchService");
        this.mHandler = new Handler();
        init();
        IntentFilter intentFilter = new IntentFilter("android.intent.action.SCREEN_ON");
        intentFilter.addAction("android.intent.action.SCREEN_OFF");
        Intent intent = new Intent(getApplicationContext(), (Class<?>) ScreenBroadcastReceiver.class);
        intent.setAction("android.intent.action.SCREEN_ON");
        registerReceiver(mScreenReceiver, intentFilter);
        mScreenReceiver.onReceive(getApplicationContext(), intent);
        Thread thread = new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.ImWatchService.3
            @Override // java.lang.Runnable
            public void run() {
                FontHelper.getRobotoRegular(ImWatchService.this);
                FontHelper.getRobotoBold(ImWatchService.this);
            }
        });
        thread.setPriority(1);
        thread.setName("FontsPreloader");
        thread.run();
    }

    @Override // android.app.Service
    public void onDestroy() {
        Log.d(TAG, "Destroying ImWatchService");
        try {
            dispose();
        } catch (IwsException e) {
            e.printStackTrace();
            GraphicError.showErrorToast(this, e);
        }
    }

    @Override // android.app.Service
    public void onRebind(Intent intent) {
        Log.d(TAG, "Rebind ImWatchService");
        super.onRebind(intent);
    }

    @Override // android.app.Service
    public void onStart(Intent intent, int i) {
        if (intent.getBooleanExtra(AlarmConnectionManager.INTENT_BOOLEAN, false)) {
            boolean z = mPanHelper != null ? this.prefs.getBoolean(mPanHelper.preferenceKey(this), false) : false;
            boolean z2 = mHfpHelper != null ? this.prefs.getBoolean(mHfpHelper.preferenceKey(this), false) : false;
            boolean z3 = mMapHelper != null ? this.prefs.getBoolean(mMapHelper.preferenceKey(this), false) : false;
            if (!AlarmConnectionManager.mIsScreenOn) {
                this.mAlarmManager.setAlarm(z, isPanConnected(), z2, isHfpConnected());
            }
            if (TetheringConnectionStatus.mPanStatus == TetheringConnectionStatus.PAN_STATUS.OFF) {
                checkProfilesConnection(false, z2, z3);
            } else {
                checkProfilesConnection(z, z2, z3);
            }
        }
    }

    @Override // android.app.Service
    public boolean onUnbind(Intent intent) {
        Log.d(TAG, "Unbind ImWatchService (until onRebind)");
        return true;
    }

    public void setHfpConnected(boolean z) {
        this.mHfpConnected = z;
    }

    public void setMapConnected(boolean z) {
        this.mMapConnected = z;
    }

    public void setPanConnected(boolean z) {
        this.mPanConnected = z;
    }

    protected void setProfileConnectionFlag(BluetoothProfileType bluetoothProfileType) {
        this.profileHelperMap.get(bluetoothProfileType).connectionSetpointChanged();
    }

    public void showDialogPin(BluetoothAddress bluetoothAddress, int i, String str) {
        Intent intent = new Intent(this, (Class<?>) AlertDialogPinAct.class);
        intent.setFlags(268435456);
        intent.putExtra(ALERT_DIALOG_ADDRESS, bluetoothAddress.toString());
        intent.putExtra(ALERT_DIALOG_NAME, str);
        intent.putExtra(ALERT_DIALOG_PASSKEY, i);
        startActivity(intent);
    }
}
