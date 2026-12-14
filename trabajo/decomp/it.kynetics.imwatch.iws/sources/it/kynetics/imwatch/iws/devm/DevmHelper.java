package it.kynetics.imwatch.iws.devm;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.PowerManager;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.BluetopiaPMException;
import com.stonestreetone.bluetopiapm.DEVM;
import com.stonestreetone.bluetopiapm.MAPM;
import com.stonestreetone.bluetopiapm.ServerNotReachableException;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.activities.BluetoothCallbackInterface;
import it.kynetics.imwatch.iws.activities.BluetoothDeviceCallbackInterface;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.exc.UnsupportedProfileException;
import it.kynetics.imwatch.iws.profile.hfp.HfpHelper;
import it.kynetics.imwatch.iws.profile.map.MapHelper;
import it.kynetics.imwatch.iws.profile.pan.PanHelper;
import it.kynetics.imwatch.iws.profile.pba.PbaHelper;
import it.kynetics.imwatch.iws.sdp.SdpInspector;
import it.kynetics.imwatch.iws.utils.BluetoothAdapterPowerStatus;
import it.kynetics.imwatch.iws.utils.BluetoothConnectionType;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;
import it.kynetics.imwatch.iws.utils.BluetoothNotificationUtil;
import it.kynetics.imwatch.iws.utils.BluetoothProfileConnectionStatus;
import it.kynetics.imwatch.iws.utils.BluetoothProfileInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileSupport;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.GraphicError;
import it.kynetics.imwatch.iws.utils.ProfilesConnectionStatus;
import it.kynetics.imwatch.iws.wakeagent.TetheringConnectionStatus;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/* loaded from: classes.dex */
public final class DevmHelper {
    public static final int BLUETOOTH_NOTIFICATION_ID = 2;
    public static final String BTINFO_PREF_BT_ADDR_KEY = "BT_ADDR";
    public static final String BTINFO_PREF_BT_NAME_KEY = "BT_NAME";
    public static final String BTINFO_PREF_FILE_NAME = "preferred_device";
    public static final int DISCOVERY_DURATION = 20;
    private static final int IMWATCH_COD = 7472900;
    private static final String IMWATCH_NAME_PREFIX = "imwatch-%s";
    private final DEVM mDEVM;
    private final PowerManager.WakeLock mDiscoveryWakeLock;
    private final String mImWatchAdapterName;
    private final ImWatchService mImWatchService;
    private static final String TAG = DevmHelper.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final byte[] PIN = {48, 48, 48, 48};
    public static byte[] TMP_PIN = {48, 48, 48, 48};
    private final AtomicBoolean mServiceDataRead = new AtomicBoolean();
    private final CopyOnWriteArrayList<BluetoothCallbackInterface> mBtCallbackInterfaces = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<BluetoothDeviceCallbackInterface> mBtDevCallbackInterfaces = new CopyOnWriteArrayList<>();
    private boolean mRetrievingName = false;
    private final DevmEventCallbackAdapter devmEventCallback = new DevmEventCallbackAdapter() { // from class: it.kynetics.imwatch.iws.devm.DevmHelper.1
        @Override // it.kynetics.imwatch.iws.devm.DevmEventCallbackAdapter
        public void devicePoweredOffEvent() {
            super.devicePoweredOffEvent();
            DevmHelper.this.handleDevicePoweredOffEvent();
        }

        @Override // it.kynetics.imwatch.iws.devm.DevmEventCallbackAdapter
        public void devicePoweredOnEvent() {
            super.devicePoweredOnEvent();
            DevmHelper.this.handleDevicePoweredOnEvent();
        }

        @Override // it.kynetics.imwatch.iws.devm.DevmEventCallbackAdapter
        public void devicePoweringOffEvent(int i) {
            super.devicePoweringOffEvent(i);
            DevmHelper.this.handleDevicePoweringOffEvent();
        }

        @Override // it.kynetics.imwatch.iws.devm.DevmEventCallbackAdapter
        public void remoteDevicePairingStatusEvent(BluetoothAddress bluetoothAddress, boolean z, int i) {
            super.remoteDevicePairingStatusEvent(bluetoothAddress, z, i);
        }

        @Override // it.kynetics.imwatch.iws.devm.DevmEventCallbackAdapter
        public void remoteDevicePropertiesChangedEvent(DEVM.RemoteDeviceProperties remoteDeviceProperties, EnumSet<DEVM.RemotePropertyField> enumSet) {
            super.remoteDevicePropertiesChangedEvent(remoteDeviceProperties, enumSet);
        }

        @Override // it.kynetics.imwatch.iws.devm.DevmEventCallbackAdapter
        public void remoteDevicePropertiesStatusEvent(boolean z, DEVM.RemoteDeviceProperties remoteDeviceProperties) {
            super.remoteDevicePropertiesStatusEvent(z, remoteDeviceProperties);
        }

        @Override // it.kynetics.imwatch.iws.devm.DevmEventCallbackAdapter
        public void remoteDeviceServicesStatusEvent(BluetoothAddress bluetoothAddress, boolean z) {
            super.remoteDeviceServicesStatusEvent(bluetoothAddress, z);
            DevmHelper.this.handleRemoteDeviceServicesStatusEvent();
        }
    };
    private final DevmAuthenticationCallbackAdapter devmAuthenticationCallback = new DevmAuthenticationCallbackAdapter() { // from class: it.kynetics.imwatch.iws.devm.DevmHelper.2
        @Override // it.kynetics.imwatch.iws.devm.DevmAuthenticationCallbackAdapter
        public void ioCapabilitiesRequestEvent(BluetoothAddress bluetoothAddress) {
            super.ioCapabilitiesRequestEvent(bluetoothAddress);
            DevmHelper.this.handleIoCapabilitiesRequestEvent(bluetoothAddress);
        }

        @Override // it.kynetics.imwatch.iws.devm.DevmAuthenticationCallbackAdapter
        public void pinCodeRequestEvent(BluetoothAddress bluetoothAddress) {
            super.pinCodeRequestEvent(bluetoothAddress);
            DevmHelper.this.handlePinCodeRequestEvent(bluetoothAddress);
        }

        @Override // it.kynetics.imwatch.iws.devm.DevmAuthenticationCallbackAdapter
        public void userConfirmationRequestEvent(BluetoothAddress bluetoothAddress, int i) {
            super.userConfirmationRequestEvent(bluetoothAddress, i);
            DevmHelper.this.handleUserConfirmationRequestEvent(bluetoothAddress, i);
        }
    };
    private Map<String, String> mPrefDeviceSimple = new HashMap();
    private AtomicReference<BluetoothAddress> mPreferredDevice = new AtomicReference<>();

    public DevmHelper(ImWatchService imWatchService) throws IwsException {
        try {
            this.mImWatchService = imWatchService;
            this.mDEVM = new DEVM(this.devmEventCallback, this.devmAuthenticationCallback);
            this.mImWatchAdapterName = String.format(IMWATCH_NAME_PREFIX, Settings.Secure.getString(imWatchService.getContentResolver(), "android_id").substring(r2.length() - 5));
            this.mDiscoveryWakeLock = ((PowerManager) imWatchService.getSystemService("power")).newWakeLock(6, TAG);
        } catch (ServerNotReachableException e) {
            throw new IwsException((Throwable) e);
        } catch (BluetopiaPMException e2) {
            throw new IwsException((Throwable) e2);
        }
    }

    private void _setPreferredDevice(BluetoothDeviceInfo bluetoothDeviceInfo) throws IwsException {
        if (bluetoothDeviceInfo == null) {
            return;
        }
        Log.d(TAG, "Setting preferred device to [" + bluetoothDeviceInfo.getAddress() + "] name: [" + bluetoothDeviceInfo.getName() + "]");
        if (TextUtils.isEmpty(bluetoothDeviceInfo.getName())) {
            if (DEBUG) {
                Log.w(TAG, "The name is null, I'll try to retrieve it");
            }
            BluetoothDeviceInfo bluetoothDeviceInfo2 = new BluetoothDeviceInfo(bluetoothDeviceInfo.getAddress(), this.mImWatchService.getString(R.string.unknown), bluetoothDeviceInfo.getProfilesInfo());
            this.mRetrievingName = true;
            int i = 4;
            while (true) {
                if (i <= 0) {
                    bluetoothDeviceInfo = bluetoothDeviceInfo2;
                    break;
                }
                acquireLock();
                DEVM.RemoteDeviceProperties queryRemoteDeviceProperties = this.mDEVM.queryRemoteDeviceProperties(bluetoothDeviceInfo2.getAddress(), false);
                releaseLock();
                if (TextUtils.isEmpty(queryRemoteDeviceProperties.deviceName)) {
                    if (DEBUG) {
                        Log.i(TAG, "No way");
                    }
                    i--;
                } else {
                    if (DEBUG) {
                        Log.i(TAG, "I found the name! It is: " + queryRemoteDeviceProperties.deviceName);
                    }
                    bluetoothDeviceInfo = new BluetoothDeviceInfo(bluetoothDeviceInfo2.getAddress(), queryRemoteDeviceProperties.deviceName, bluetoothDeviceInfo2.getProfilesInfo());
                }
            }
        }
        BluetoothAddress address = bluetoothDeviceInfo.getAddress();
        storeBtDeviceInfoPreferences(bluetoothDeviceInfo);
        this.mPreferredDevice.set(address);
        Log.e(TAG, "New preferred device: " + this.mPreferredDevice.get().toString());
        this.mPrefDeviceSimple = new HashMap();
        this.mPrefDeviceSimple.put(bluetoothDeviceInfo.getAddress().toString(), bluetoothDeviceInfo.getName());
        final BluetoothDeviceInfo bluetoothDeviceInfo3 = bluetoothDeviceInfo;
        new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.devm.DevmHelper.3
            @Override // java.lang.Runnable
            public void run() {
                try {
                    Thread.sleep(2000L);
                } catch (InterruptedException e) {
                }
                DevmHelper.this.enableAllAvailableProfiles(bluetoothDeviceInfo3);
            }
        }).start();
    }

    private void acquireLock() {
        while (!this.mDEVM.acquireLock()) {
            try {
                Thread.sleep(200L);
            } catch (InterruptedException e) {
                throw new AssertionError();
            }
        }
    }

    private BluetoothProfileInfo createHfrProfileInfo(SdpInspector.BtSupport btSupport, BluetoothAddress bluetoothAddress) throws IwsException {
        return btSupport.HFRP_PORT != -1 ? bluetoothAddress.equals(this.mImWatchService.getHfpHelper().getConnectedAddress()) ? new BluetoothProfileInfo(BluetoothProfileConnectionStatus.CONNECTED, btSupport.HFRP_PORT) : new BluetoothProfileInfo(BluetoothProfileConnectionStatus.NOT_CONNECTED, btSupport.HFRP_PORT) : new BluetoothProfileInfo();
    }

    private BluetoothProfileInfo createMapProfileInfo(BluetoothAddress bluetoothAddress) throws IwsException {
        try {
            MAPM.MessageAccessServices parseRemoteMessageAccessServices = this.mImWatchService.getMapHelper().parseRemoteMessageAccessServices(bluetoothAddress);
            int serverPort = parseRemoteMessageAccessServices.getServerPort();
            int instanceID = parseRemoteMessageAccessServices.getInstanceID();
            return bluetoothAddress.equals(this.mImWatchService.getMapHelper().getConnectedAddress()) ? new BluetoothProfileInfo(BluetoothProfileConnectionStatus.CONNECTED, serverPort, instanceID) : new BluetoothProfileInfo(BluetoothProfileConnectionStatus.NOT_CONNECTED, serverPort, instanceID);
        } catch (UnsupportedProfileException e) {
            return new BluetoothProfileInfo();
        }
    }

    private BluetoothProfileInfo createNapProfileInfo(SdpInspector.BtSupport btSupport, BluetoothAddress bluetoothAddress) throws IwsException {
        return btSupport.NAP_SUPPORT ? bluetoothAddress.equals(this.mImWatchService.getPanHelper().getConnectedAddress()) ? new BluetoothProfileInfo(BluetoothProfileConnectionStatus.CONNECTED) : new BluetoothProfileInfo(BluetoothProfileConnectionStatus.NOT_CONNECTED) : new BluetoothProfileInfo();
    }

    private BluetoothProfileInfo createPbaProfileInfo(SdpInspector.BtSupport btSupport, BluetoothAddress bluetoothAddress) throws IwsException {
        return btSupport.PBAP_PORT != -1 ? bluetoothAddress.equals(this.mImWatchService.getPbaHelper().getConnectedAddress()) ? new BluetoothProfileInfo(BluetoothProfileConnectionStatus.CONNECTED, btSupport.PBAP_PORT) : new BluetoothProfileInfo(BluetoothProfileConnectionStatus.NOT_CONNECTED, btSupport.PBAP_PORT) : new BluetoothProfileInfo();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void enableAllAvailableProfiles(BluetoothDeviceInfo bluetoothDeviceInfo) {
        for (Map.Entry<BluetoothProfileType, BluetoothProfileInfo> entry : bluetoothDeviceInfo.getProfilesInfo().entrySet()) {
            BluetoothProfileType key = entry.getKey();
            BluetoothProfileInfo value = entry.getValue();
            EnumMap enumMap = new EnumMap(BluetoothProfileType.class);
            if (key.getConnectionType() == BluetoothConnectionType.ALWAYS_ON && value.getSupport() == BluetoothProfileSupport.SUPPORTED) {
                Log.d(TAG, "Automatically enabling " + key.toString());
                setConnectionFlag(key, true);
                enumMap.put((EnumMap) key, (BluetoothProfileType) Boolean.TRUE);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleDevicePoweredOffEvent() {
        notifyDevicePowerChange(BluetoothAdapterPowerStatus.OFF);
        BluetoothNotificationUtil.cancelNotification(this.mImWatchService, 2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleDevicePoweredOnEvent() {
        try {
            updateDeviceProperties();
        } catch (IwsException e) {
            GraphicError.showErrorToast(this.mImWatchService, e);
        }
        notifyDevicePowerChange(BluetoothAdapterPowerStatus.ON);
        BluetoothNotificationUtil.showNotification(this.mImWatchService, BluetoothNotificationUtil.IwsNotificationStatus.BLUETOOTH_ON, null, 2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleDevicePoweringOffEvent() {
        acquireLock();
        this.mDEVM.acknowledgeDevicePoweringDown();
        releaseLock();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleIoCapabilitiesRequestEvent(BluetoothAddress bluetoothAddress) {
        acquireLock();
        int sendIOCapabilities = this.mDEVM.sendIOCapabilities(bluetoothAddress, DEVM.IOCapability.DISPLAY_YES_NO, false, true, DEVM.BondingType.NO_BONDING);
        releaseLock();
        if (sendIOCapabilities != 0) {
            Log.e(TAG, "handleIoCapabilitiesRequestEvent return code:" + sendIOCapabilities);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handlePinCodeRequestEvent(BluetoothAddress bluetoothAddress) {
        acquireLock();
        int sendPinCode = Arrays.equals(TMP_PIN, PIN) ? this.mDEVM.sendPinCode(bluetoothAddress, PIN) : this.mDEVM.sendPinCode(bluetoothAddress, TMP_PIN);
        TMP_PIN = PIN;
        releaseLock();
        if (sendPinCode != 0) {
            Log.e(TAG, "handlePinCodeRequestEvent return code:" + sendPinCode);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleRemoteDeviceServicesStatusEvent() {
        synchronized (this.mServiceDataRead) {
            this.mServiceDataRead.set(true);
            this.mServiceDataRead.notifyAll();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleUserConfirmationRequestEvent(BluetoothAddress bluetoothAddress, int i) {
        acquireLock();
        DEVM.RemoteDeviceProperties queryRemoteDeviceProperties = this.mDEVM.queryRemoteDeviceProperties(bluetoothAddress, false);
        releaseLock();
        this.mImWatchService.showDialogPin(bluetoothAddress, i, queryRemoteDeviceProperties.deviceName);
    }

    private void notifyDevicePowerChange(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus) {
        Iterator<BluetoothCallbackInterface> it2 = this.mBtCallbackInterfaces.iterator();
        while (it2.hasNext()) {
            BluetoothCallbackInterface next = it2.next();
            if (next != null) {
                next.powerStatusChanged(bluetoothAdapterPowerStatus);
            }
        }
    }

    private void notifyNewPreferredDevice() {
        Iterator<BluetoothCallbackInterface> it2 = this.mBtCallbackInterfaces.iterator();
        while (it2.hasNext()) {
            BluetoothCallbackInterface next = it2.next();
            if (next != null) {
                next.refreshDevicesList();
            }
        }
    }

    private SdpInspector.BtSupport queryRemoteDeviceServices(BluetoothAddress bluetoothAddress) throws IwsException {
        acquireLock();
        byte[] queryRemoteDeviceServicesRaw = this.mDEVM.queryRemoteDeviceServicesRaw(bluetoothAddress);
        releaseLock();
        if (queryRemoteDeviceServicesRaw == null) {
            this.mServiceDataRead.set(false);
            acquireLock();
            int updateRemoteDeviceServices = this.mDEVM.updateRemoteDeviceServices(bluetoothAddress);
            releaseLock();
            if (updateRemoteDeviceServices != 0) {
                throw new IwsCodedException(updateRemoteDeviceServices, this.mImWatchService.getString(R.string.err_update_remote_device_services_failed));
            }
            try {
                synchronized (this.mServiceDataRead) {
                    while (!this.mServiceDataRead.get()) {
                        this.mServiceDataRead.wait(1000L);
                    }
                }
                acquireLock();
                queryRemoteDeviceServicesRaw = this.mDEVM.queryRemoteDeviceServicesRaw(bluetoothAddress);
                releaseLock();
                if (queryRemoteDeviceServicesRaw == null) {
                    throw new IwsException(this.mImWatchService.getString(R.string.err_query_remote_device_services_raw_failed));
                }
            } catch (InterruptedException e) {
                throw new AssertionError();
            }
        }
        return SdpInspector.findBtSupport(queryRemoteDeviceServicesRaw);
    }

    private void refreshBluetoothActivity() {
        Handler bluetoothActivityHandler = this.mImWatchService.getBluetoothActivityHandler();
        if (bluetoothActivityHandler != null) {
            bluetoothActivityHandler.sendEmptyMessage(3);
        }
    }

    private void releaseLock() {
        this.mDEVM.releaseLock();
    }

    private void setConnectionFlag(BluetoothProfileType bluetoothProfileType, boolean z) {
        SharedPreferences.Editor edit = PreferenceManager.getDefaultSharedPreferences(this.mImWatchService).edit();
        if (!Boolean.TRUE.equals(Boolean.valueOf(z))) {
            if (Boolean.FALSE.equals(Boolean.valueOf(z))) {
                try {
                    this.mImWatchService.getProfileHelper(bluetoothProfileType).disconnectProfile();
                } catch (IwsException e) {
                    e.printStackTrace();
                    GraphicError.showErrorToast(this.mImWatchService, e);
                }
                switch (bluetoothProfileType) {
                    case TETHERING:
                        edit.putBoolean(this.mImWatchService.getPanHelper().preferenceKey(this.mImWatchService), false);
                        TetheringConnectionStatus.setPanEnabled(z);
                        ProfilesConnectionStatus.setTetheringEnabled(false);
                        break;
                    case CALLS:
                        edit.putBoolean(this.mImWatchService.getHfpHelper().preferenceKey(this.mImWatchService), false);
                        ProfilesConnectionStatus.setCallsEnabled(false);
                        break;
                    case MESSAGES:
                        edit.putBoolean(this.mImWatchService.getMapHelper().preferenceKey(this.mImWatchService), false);
                        ProfilesConnectionStatus.setMapEnabled(false);
                        break;
                }
            }
        } else {
            switch (bluetoothProfileType) {
                case TETHERING:
                    TetheringConnectionStatus.setPanEnabled(z);
                    ProfilesConnectionStatus.setTetheringEnabled(true);
                    edit.putBoolean(this.mImWatchService.getPanHelper().preferenceKey(this.mImWatchService), true);
                    this.mImWatchService.checkProfileConnection(BluetoothProfileType.TETHERING);
                    break;
                case CALLS:
                    ProfilesConnectionStatus.setCallsEnabled(true);
                    edit.putBoolean(this.mImWatchService.getHfpHelper().preferenceKey(this.mImWatchService), true);
                    this.mImWatchService.checkProfileConnection(BluetoothProfileType.CALLS);
                    break;
                case MESSAGES:
                    ProfilesConnectionStatus.setMapEnabled(true);
                    edit.putBoolean(this.mImWatchService.getMapHelper().preferenceKey(this.mImWatchService), true);
                    this.mImWatchService.checkProfileConnection(BluetoothProfileType.MESSAGES);
                    break;
            }
        }
        edit.commit();
    }

    private void setPower(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus) throws IwsException {
        int powerOffDevice;
        if (bluetoothAdapterPowerStatus != getDevicePowerStatus()) {
            acquireLock();
            switch (bluetoothAdapterPowerStatus) {
                case ON:
                    powerOffDevice = this.mDEVM.powerOnDevice();
                    break;
                case OFF:
                    disconnectAll();
                    powerOffDevice = this.mDEVM.powerOffDevice();
                    break;
                default:
                    releaseLock();
                    throw new AssertionError(bluetoothAdapterPowerStatus);
            }
            releaseLock();
            if (powerOffDevice != 0) {
                throw new IwsCodedException(powerOffDevice, this.mImWatchService.getString(R.string.err_power_on_off_device_failed, new Object[]{bluetoothAdapterPowerStatus.toString()}));
            }
        }
    }

    private void storeBtDeviceInfoPreferences(BluetoothDeviceInfo bluetoothDeviceInfo) {
        SharedPreferences.Editor edit = this.mImWatchService.getSharedPreferences(BTINFO_PREF_FILE_NAME, 0).edit();
        if (bluetoothDeviceInfo != null) {
            edit.putString(BTINFO_PREF_BT_ADDR_KEY, bluetoothDeviceInfo.getAddress().toString());
            if (bluetoothDeviceInfo.getName() != null) {
                edit.putString(BTINFO_PREF_BT_NAME_KEY, bluetoothDeviceInfo.getName());
            } else {
                edit.putString(BTINFO_PREF_BT_NAME_KEY, this.mImWatchService.getString(R.string.unknown));
            }
        } else {
            edit.remove(BTINFO_PREF_BT_ADDR_KEY);
        }
        edit.commit();
    }

    private void updateDeviceProperties() throws IwsException {
        int updatePairableMode;
        int updateConnectableMode;
        int updateClassOfDevice;
        int updateDeviceName;
        acquireLock();
        DEVM.LocalDeviceProperties queryLocalDeviceProperties = this.mDEVM.queryLocalDeviceProperties();
        if (queryLocalDeviceProperties == null) {
            releaseLock();
            throw new IwsException(this.mImWatchService.getString(R.string.err_query_local_device_properties_failed));
        }
        if (!this.mImWatchAdapterName.equals(queryLocalDeviceProperties.deviceName) && (updateDeviceName = this.mDEVM.updateDeviceName(this.mImWatchAdapterName)) != 0) {
            releaseLock();
            throw new IwsCodedException(updateDeviceName, this.mImWatchService.getString(R.string.err_update_device_name_failed));
        }
        if (IMWATCH_COD != queryLocalDeviceProperties.classOfDevice && (updateClassOfDevice = this.mDEVM.updateClassOfDevice(IMWATCH_COD)) != 0) {
            releaseLock();
            throw new IwsCodedException(updateClassOfDevice, this.mImWatchService.getString(R.string.err_update_class_of_device_failed));
        }
        if (!queryLocalDeviceProperties.connectableMode && (updateConnectableMode = this.mDEVM.updateConnectableMode(true, 0)) != 0) {
            releaseLock();
            throw new IwsCodedException(updateConnectableMode, this.mImWatchService.getString(R.string.err_update_connectable_mode_failed));
        }
        if (queryLocalDeviceProperties.pairableMode || (updatePairableMode = this.mDEVM.updatePairableMode(true, 0)) == 0) {
            releaseLock();
        } else {
            releaseLock();
            throw new IwsCodedException(updatePairableMode, this.mImWatchService.getString(R.string.err_update_pairable_mode_failed));
        }
    }

    public void addCallbackHandler(BluetoothCallbackInterface bluetoothCallbackInterface) {
        this.mBtCallbackInterfaces.add(bluetoothCallbackInterface);
    }

    public void addCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface) {
        this.mBtDevCallbackInterfaces.add(bluetoothDeviceCallbackInterface);
    }

    public void connectedEvent(BluetoothAddress bluetoothAddress) {
        if (this.mPreferredDevice.get() == null || !bluetoothAddress.equals(this.mPreferredDevice.get())) {
            if (DEBUG) {
                Log.w(TAG, "Changing preferred device to: " + bluetoothAddress.toString());
            }
            if (DEBUG) {
                Log.i(TAG, "Before: " + this.mPreferredDevice.get() + " After: " + bluetoothAddress.toString());
            }
            acquireLock();
            DEVM.RemoteDeviceProperties queryRemoteDeviceProperties = this.mDEVM.queryRemoteDeviceProperties(bluetoothAddress, false);
            releaseLock();
            try {
                setPreferredDevice(getBluetoothDeviceInfo(queryRemoteDeviceProperties));
            } catch (IwsException e) {
                e.printStackTrace();
            }
        }
    }

    public void disconnectAll() throws IwsException {
        PanHelper panHelper = this.mImWatchService.getPanHelper();
        if (panHelper != null && panHelper.getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED) {
            panHelper.disconnectProfile();
        }
        HfpHelper hfpHelper = this.mImWatchService.getHfpHelper();
        if (hfpHelper != null && hfpHelper.getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED) {
            hfpHelper.disconnectProfile();
        }
        MapHelper mapHelper = this.mImWatchService.getMapHelper();
        if (mapHelper != null && mapHelper.getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED) {
            mapHelper.disconnectProfile();
        }
        PbaHelper pbaHelper = this.mImWatchService.getPbaHelper();
        if (pbaHelper == null || !pbaHelper.isDownloading()) {
            return;
        }
        pbaHelper.cancelDownload();
    }

    public void dispose() {
        acquireLock();
        this.mDEVM.dispose();
        releaseLock();
    }

    public BluetoothDeviceInfo getBluetoothDeviceInfo(DEVM.RemoteDeviceProperties remoteDeviceProperties) throws IwsException {
        SdpInspector.BtSupport queryRemoteDeviceServices = queryRemoteDeviceServices(remoteDeviceProperties.deviceAddress);
        HashMap hashMap = new HashMap();
        hashMap.put(BluetoothProfileType.CALLS, createHfrProfileInfo(queryRemoteDeviceServices, remoteDeviceProperties.deviceAddress));
        hashMap.put(BluetoothProfileType.TETHERING, createNapProfileInfo(queryRemoteDeviceServices, remoteDeviceProperties.deviceAddress));
        hashMap.put(BluetoothProfileType.MESSAGES, createMapProfileInfo(remoteDeviceProperties.deviceAddress));
        hashMap.put(BluetoothProfileType.ADDRESS_BOOK, createPbaProfileInfo(queryRemoteDeviceServices, remoteDeviceProperties.deviceAddress));
        if (this.mRetrievingName && !TextUtils.isEmpty(remoteDeviceProperties.deviceName) && this.mPreferredDevice.get().equals(remoteDeviceProperties.deviceAddress)) {
            this.mRetrievingName = false;
            storeBtDeviceInfoPreferences(getBluetoothDeviceInfo(remoteDeviceProperties));
            if (DEBUG) {
                Log.i(TAG, "I found the name! It is: " + remoteDeviceProperties.deviceName);
            }
            this.mPrefDeviceSimple = new HashMap();
            this.mPrefDeviceSimple.put(remoteDeviceProperties.deviceAddress.toString(), remoteDeviceProperties.deviceName.toString());
            refreshBluetoothActivity();
        }
        return new BluetoothDeviceInfo(remoteDeviceProperties.deviceAddress, remoteDeviceProperties.deviceName, hashMap);
    }

    public BluetoothAdapterPowerStatus getDevicePowerStatus() throws IwsCodedException {
        acquireLock();
        int queryDevicePowerState = this.mDEVM.queryDevicePowerState();
        switch (queryDevicePowerState) {
            case 0:
                releaseLock();
                return BluetoothAdapterPowerStatus.OFF;
            case 1:
                releaseLock();
                return BluetoothAdapterPowerStatus.ON;
            default:
                Log.e(TAG, "Query device power state failed: " + queryDevicePowerState);
                rebootBluetooth();
                releaseLock();
                throw new IwsCodedException(queryDevicePowerState, this.mImWatchService.getString(R.string.err_query_device_power_state_failed));
        }
    }

    public synchronized String getImWatchAdapterName() {
        return this.mImWatchAdapterName;
    }

    public BluetoothAddress getPreferredAddressDevice() {
        return this.mPreferredDevice.get();
    }

    public Map<String, String> getPreferredDeviceSimple() {
        return this.mPrefDeviceSimple;
    }

    public void init() throws IwsException {
        Log.d(TAG, "set device power status from preferences");
        setDevicePowerStatus(PreferenceManager.getDefaultSharedPreferences(this.mImWatchService).getBoolean(this.mImWatchService.getString(R.string.bt_enabled), true) ? BluetoothAdapterPowerStatus.ON : BluetoothAdapterPowerStatus.OFF);
        acquireLock();
        this.mDEVM.updateDiscoverableMode(false, 0);
        releaseLock();
        SharedPreferences sharedPreferences = this.mImWatchService.getSharedPreferences(BTINFO_PREF_FILE_NAME, 0);
        String string = sharedPreferences.getString(BTINFO_PREF_BT_ADDR_KEY, null);
        this.mPrefDeviceSimple.put(string, sharedPreferences.getString(BTINFO_PREF_BT_NAME_KEY, null));
        this.mPreferredDevice.set(string == null ? null : new BluetoothAddress(string));
        Log.d(TAG, "Loaded saved preferred device : " + string);
    }

    public DEVM.RemoteDeviceProperties queryRemoteProperties(BluetoothAddress bluetoothAddress) {
        acquireLock();
        DEVM.RemoteDeviceProperties queryRemoteDeviceProperties = this.mDEVM.queryRemoteDeviceProperties(bluetoothAddress, false);
        releaseLock();
        return queryRemoteDeviceProperties;
    }

    public void rebootBluetooth() {
        acquireLock();
        this.mDEVM.powerOffDevice();
        releaseLock();
        try {
            Thread.sleep(2000L);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        acquireLock();
        this.mDEVM.powerOnDevice();
        releaseLock();
    }

    public void removeCallbackHandler(BluetoothCallbackInterface bluetoothCallbackInterface) {
        this.mBtCallbackInterfaces.remove(bluetoothCallbackInterface);
    }

    public void removeCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface) {
        this.mBtDevCallbackInterfaces.remove(bluetoothDeviceCallbackInterface);
    }

    public void resetPreferredDevice() {
        this.mPrefDeviceSimple.put(null, null);
        this.mPreferredDevice.set(null);
        SharedPreferences.Editor edit = this.mImWatchService.getSharedPreferences(BTINFO_PREF_FILE_NAME, 0).edit();
        edit.clear();
        edit.commit();
    }

    public void sendUserConfirmation(BluetoothAddress bluetoothAddress, boolean z) {
        acquireLock();
        int sendUserConfirmation = this.mDEVM.sendUserConfirmation(bluetoothAddress, z);
        releaseLock();
        if (sendUserConfirmation != 0) {
            Log.e(TAG, "handleUserConfirmationRequestEvent return code:" + sendUserConfirmation);
        }
    }

    public void setDevicePowerStatus(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus) throws IwsException {
        setPower(bluetoothAdapterPowerStatus);
    }

    public boolean setDiscoverable(boolean z) {
        int updateDiscoverableMode;
        Log.w(TAG, "Setting Device discoverable to: " + z);
        if (z) {
            acquireLock();
            updateDiscoverableMode = this.mDEVM.updateDiscoverableMode(true, 0);
            releaseLock();
        } else {
            acquireLock();
            updateDiscoverableMode = this.mDEVM.updateDiscoverableMode(false, 0);
            releaseLock();
        }
        return updateDiscoverableMode == 0;
    }

    public void setPreferredDevice(BluetoothDeviceInfo bluetoothDeviceInfo) throws IwsException {
        _setPreferredDevice(bluetoothDeviceInfo);
        notifyNewPreferredDevice();
    }

    public void startDeviceDiscovery() throws IwsCodedException {
        acquireLock();
        int startDeviceDiscovery = this.mDEVM.startDeviceDiscovery(20);
        releaseLock();
        if (startDeviceDiscovery != 0) {
            throw new IwsCodedException(startDeviceDiscovery, this.mImWatchService.getString(R.string.err_start_device_discovery_failed));
        }
        Log.d(TAG, "Device discovery started for 20 seconds. Acquiring wake lock.");
        this.mDiscoveryWakeLock.acquire(40000L);
    }
}
