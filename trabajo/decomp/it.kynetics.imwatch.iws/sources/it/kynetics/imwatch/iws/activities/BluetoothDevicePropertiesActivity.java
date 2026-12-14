package it.kynetics.imwatch.iws.activities;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileConnectionStatus;
import it.kynetics.imwatch.iws.utils.BluetoothProfileInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileSupport;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.GraphicError;
import it.kynetics.imwatch.iws.utils.ProfileConnectionUserChoice;
import it.kynetics.imwatch.iws.utils.ProfilesConnectionStatus;
import it.kynetics.imwatch.iws.wakeagent.TetheringConnectionStatus;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/* loaded from: classes.dex */
public class BluetoothDevicePropertiesActivity extends PreferenceActivity {
    private static final String NO_CONNECTION_FLAG_PROFILE = "This profile doesn't hold a connection flag.";
    private static final String PROFILE_NOT_ON_CHECK_MAP = "This profile is not on the checkbox map.";
    private static final String UNKNOWN_DEVICE_STATUS = "Non existing device status. Has a new status just been added?";
    private static final String UNKNOWN_PROFILE_TYPE = "Non existing profile. Programmer, are you adding support for a new profile and forgot something?";
    private static final String UNKNOWN_SUPPORT_TYPE = "Non existing support type. A profile can only be supported or not.";
    private static AlertDialog alertErrorConnection;
    private static PowerManager.WakeLock waitingLock;
    private String btAddress;
    private Preference btAddressBook;
    private BluetoothCheckboxPreference btCall;
    private BluetoothCheckboxPreference btMessages;
    private Preference btName;
    private BluetoothCheckboxPreference btTethering;
    private BluetoothDeviceInfo deviceInfo;
    private ImWatchService imWatchService;
    private ProgressDialog mWaitForConnectionDialog;
    private boolean onChangeBtStatus;
    private BluetoothDeviceFacadeInterface service;
    private static final String TAG = BluetoothDevicePropertiesActivity.class.getSimpleName();
    private static final ComponentName SERVICE_COMPONENT = new ComponentName("it.kynetics.imwatch.iws", "it.kynetics.imwatch.iws.ImWatchService");
    private final BluetoothDeviceCallbackInterface callbackManager = new BluetoothDeviceCallbackInterface() { // from class: it.kynetics.imwatch.iws.activities.BluetoothDevicePropertiesActivity.5
        @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceCallbackInterface
        public void connectionStatusChanged(BluetoothProfileType bluetoothProfileType, BluetoothProfileConnectionStatus bluetoothProfileConnectionStatus) {
            if (BluetoothDevicePropertiesActivity.this.mWaitingForConnection) {
                BluetoothDevicePropertiesActivity.this.dismissWaitForConnectionDialog(false);
                BluetoothDevicePropertiesActivity.this.mWaitingForConnection = false;
            }
            BluetoothDevicePropertiesActivity.this.queryDeviceProperties();
            BluetoothDevicePropertiesActivity.this.refreshUi();
        }
    };
    private final ServiceConnection serviceConnection = new ServiceConnection() { // from class: it.kynetics.imwatch.iws.activities.BluetoothDevicePropertiesActivity.6
        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
            BluetoothDevicePropertiesActivity.this.onServiceConnected(componentName, iBinder);
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName componentName) {
            BluetoothDevicePropertiesActivity.this.service = null;
        }
    };
    private boolean mWaitingForConnection = false;
    private Map<BluetoothProfileType, BluetoothCheckboxPreference> btProfilesCheckboxMap = new EnumMap(BluetoothProfileType.class);

    /* JADX INFO: Access modifiers changed from: private */
    public void _refreshUi() {
        this.btName.setEnabled(false);
        this.btName.setSummary(getBtDeviceName(this.deviceInfo));
        this.btTethering.setSummary(displayProfileSupport(getBluetoothTetheringProfileInfo(this.deviceInfo).getSupport()));
        this.btTethering.setConnected(this.deviceInfo.getProfilesInfo().get(BluetoothProfileType.TETHERING).getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED);
        this.btTethering.setSupported(getBluetoothTetheringProfileInfo(this.deviceInfo).getSupport() == BluetoothProfileSupport.SUPPORTED);
        this.btCall.setSummary(displayProfileSupport(getBluetoothCallProfileInfo(this.deviceInfo).getSupport()));
        this.btCall.setConnected(this.deviceInfo.getProfilesInfo().get(BluetoothProfileType.CALLS).getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED);
        this.btCall.setSupported(getBluetoothCallProfileInfo(this.deviceInfo).getSupport() == BluetoothProfileSupport.SUPPORTED);
        for (Map.Entry<BluetoothProfileType, BluetoothCheckboxPreference> entry : this.btProfilesCheckboxMap.entrySet()) {
            BluetoothProfileType key = entry.getKey();
            BluetoothCheckboxPreference value = entry.getValue();
            BluetoothProfileInfo bluetoothProfileInfo = this.deviceInfo.getProfilesInfo().get(key);
            BluetoothProfileSupport support = bluetoothProfileInfo.getSupport();
            value.setSummary(displayProfileSupport(support));
            value.setSupported(support == BluetoothProfileSupport.SUPPORTED);
            value.setConnected(bluetoothProfileInfo.getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED);
        }
        this.btAddressBook.setSummary(getBtDeviceAddressBookProfile(this.deviceInfo));
        Map<BluetoothProfileType, BluetoothProfileInfo> profilesInfo = this.deviceInfo.getProfilesInfo();
        for (Map.Entry<BluetoothProfileType, BluetoothCheckboxPreference> entry2 : this.btProfilesCheckboxMap.entrySet()) {
            entry2.getValue().setEnabled((profilesInfo.get(entry2.getKey()).getSupport() == BluetoothProfileSupport.NOT_SUPPORTED || this.onChangeBtStatus) ? false : true);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void dismissWaitForConnectionDialog(boolean z) {
        if (this.mWaitForConnectionDialog != null && this.mWaitForConnectionDialog.isShowing()) {
            this.mWaitForConnectionDialog.dismiss();
        }
        if (waitingLock.isHeld()) {
            waitingLock.release();
        }
        if (z) {
            showErrorDialog();
        } else {
            if (alertErrorConnection == null || !alertErrorConnection.isShowing()) {
                return;
            }
            alertErrorConnection.dismiss();
        }
    }

    private String displayProfileName(BluetoothProfileType bluetoothProfileType) {
        if (bluetoothProfileType == null) {
            throw new NullPointerException();
        }
        switch (bluetoothProfileType) {
            case TETHERING:
                return getString(R.string.bt_tethering_title);
            case CALLS:
                return getString(R.string.bt_call_title);
            case MESSAGES:
                return getString(R.string.bt_messages_title);
            case ADDRESS_BOOK:
                return getString(R.string.bt_address_book_title);
            default:
                throw new AssertionError(UNKNOWN_PROFILE_TYPE);
        }
    }

    private String displayProfileSupport(BluetoothProfileSupport bluetoothProfileSupport) {
        if (bluetoothProfileSupport == null) {
            throw new NullPointerException();
        }
        switch (bluetoothProfileSupport) {
            case SUPPORTED:
                return getString(R.string.bluetooth_device_profile_supported);
            case NOT_SUPPORTED:
                return getString(R.string.bluetooth_device_profile_not_supported);
            default:
                throw new AssertionError(UNKNOWN_SUPPORT_TYPE);
        }
    }

    private BluetoothProfileInfo getBluetoothCallProfileInfo(BluetoothDeviceInfo bluetoothDeviceInfo) {
        return bluetoothDeviceInfo.getProfilesInfo().get(BluetoothProfileType.CALLS);
    }

    private BluetoothProfileInfo getBluetoothTetheringProfileInfo(BluetoothDeviceInfo bluetoothDeviceInfo) {
        return bluetoothDeviceInfo.getProfilesInfo().get(BluetoothProfileType.TETHERING);
    }

    private String getBtDeviceAddressBookProfile(BluetoothDeviceInfo bluetoothDeviceInfo) {
        return displayProfileSupport(bluetoothDeviceInfo.getProfilesInfo().get(BluetoothProfileType.ADDRESS_BOOK).getSupport());
    }

    private String getBtDeviceName(BluetoothDeviceInfo bluetoothDeviceInfo) {
        return bluetoothDeviceInfo.getName();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
        this.service = ((ImWatchService.LocalBinder) iBinder).getBluetoothDeviceFacade();
        this.service.addCallbackHandler(this.callbackManager);
        this.imWatchService = ((ImWatchService.LocalBinder) iBinder).getImWatchService();
        new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.BluetoothDevicePropertiesActivity.3
            @Override // java.lang.Runnable
            public void run() {
                BluetoothDevicePropertiesActivity.this.setDeviceCompleteInfo();
            }
        }).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean queryDeviceProperties() {
        try {
            this.deviceInfo = this.service.queryDeviceProperties(new BluetoothAddress(this.btAddress));
        } catch (IwsException e) {
            showErrorToast(e);
        } catch (IllegalArgumentException e2) {
            showErrorToast(e2);
        }
        return this.deviceInfo != null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshUi() {
        runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.BluetoothDevicePropertiesActivity.2
            @Override // java.lang.Runnable
            public void run() {
                BluetoothDevicePropertiesActivity.this._refreshUi();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setConnectionFlag(BluetoothProfileType bluetoothProfileType, boolean z) {
        BluetoothProfileConnectionStatus connectionStatus = this.deviceInfo.getProfilesInfo().get(bluetoothProfileType).getConnectionStatus();
        if (Boolean.TRUE.equals(Boolean.valueOf(z))) {
            if (connectionStatus == BluetoothProfileConnectionStatus.CONNECTED) {
                showErrorToast(new Exception("Profile " + displayProfileName(bluetoothProfileType) + " is connected"));
            }
            this.service.setProfileConnectionFlag(bluetoothProfileType, ProfileConnectionUserChoice.CONNECT);
            switch (bluetoothProfileType) {
                case TETHERING:
                    TetheringConnectionStatus.setPanEnabled(z);
                    ProfilesConnectionStatus.setTetheringEnabled(true);
                    this.imWatchService.checkProfileConnection(BluetoothProfileType.TETHERING);
                    break;
                case CALLS:
                    ProfilesConnectionStatus.setCallsEnabled(true);
                    this.imWatchService.checkProfileConnection(BluetoothProfileType.CALLS);
                    break;
                case MESSAGES:
                    ProfilesConnectionStatus.setMapEnabled(true);
                    this.imWatchService.checkProfileConnection(BluetoothProfileType.MESSAGES);
                    break;
            }
        }
        if (Boolean.FALSE.equals(Boolean.valueOf(z))) {
            if (connectionStatus == BluetoothProfileConnectionStatus.NOT_CONNECTED) {
                showErrorToast(new Exception("Profile " + displayProfileName(bluetoothProfileType) + " is disconnected"));
                return;
            }
            this.service.setProfileConnectionFlag(bluetoothProfileType, ProfileConnectionUserChoice.DONT_CONNECT);
            try {
                this.imWatchService.getProfileHelper(bluetoothProfileType).disconnectProfile();
            } catch (IwsException e) {
                e.printStackTrace();
                GraphicError.showErrorToast(this.imWatchService, e);
            }
            switch (bluetoothProfileType) {
                case TETHERING:
                    TetheringConnectionStatus.setPanEnabled(z);
                    ProfilesConnectionStatus.setTetheringEnabled(false);
                    break;
                case CALLS:
                    ProfilesConnectionStatus.setCallsEnabled(false);
                    break;
                case MESSAGES:
                    ProfilesConnectionStatus.setMapEnabled(false);
                    break;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setDeviceCompleteInfo() {
        if (queryDeviceProperties()) {
            refreshUi();
        } else {
            finish();
        }
    }

    private void showErrorDialog() {
        runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.BluetoothDevicePropertiesActivity.4
            @Override // java.lang.Runnable
            public void run() {
                AlertDialog.Builder builder = new AlertDialog.Builder(BluetoothDevicePropertiesActivity.this);
                builder.setTitle(R.string.err_generic);
                builder.setMessage(R.string.bluetooth_wait_for_connection_error);
                builder.setPositiveButton(BluetoothDevicePropertiesActivity.this.getString(android.R.string.ok), new DialogInterface.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.BluetoothDevicePropertiesActivity.4.1
                    @Override // android.content.DialogInterface.OnClickListener
                    public void onClick(DialogInterface dialogInterface, int i) {
                        dialogInterface.cancel();
                    }
                });
                AlertDialog unused = BluetoothDevicePropertiesActivity.alertErrorConnection = builder.create();
                BluetoothDevicePropertiesActivity.alertErrorConnection.show();
            }
        });
    }

    private void showErrorToast(Exception exc) {
        GraphicError.showErrorToast(this, exc);
    }

    @Override // android.preference.PreferenceActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        addPreferencesFromResource(R.xml.settings_bluetooth_device_properties);
        getWindow().addFlags(128);
        Bundle extras = getIntent().getExtras();
        if (extras == null || extras.isEmpty()) {
            throw new AssertionError();
        }
        this.btAddress = extras.getString(getString(R.string.bt_device_info_extra));
        this.btName = findPreference(getString(R.string.bt_name));
        this.btTethering = (BluetoothCheckboxPreference) findPreference(getString(R.string.bt_tethering));
        this.btCall = (BluetoothCheckboxPreference) findPreference(getString(R.string.bt_call));
        this.btMessages = (BluetoothCheckboxPreference) findPreference(getString(R.string.bt_messages));
        this.btProfilesCheckboxMap.put(BluetoothProfileType.TETHERING, this.btTethering);
        this.btProfilesCheckboxMap.put(BluetoothProfileType.CALLS, this.btCall);
        this.btProfilesCheckboxMap.put(BluetoothProfileType.MESSAGES, this.btMessages);
        this.btProfilesCheckboxMap = Collections.unmodifiableMap(this.btProfilesCheckboxMap);
        this.btAddressBook = findPreference(getString(R.string.bt_address_book));
        for (Map.Entry<BluetoothProfileType, BluetoothCheckboxPreference> entry : this.btProfilesCheckboxMap.entrySet()) {
            final BluetoothProfileType key = entry.getKey();
            entry.getValue().setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() { // from class: it.kynetics.imwatch.iws.activities.BluetoothDevicePropertiesActivity.1
                @Override // android.preference.Preference.OnPreferenceChangeListener
                public boolean onPreferenceChange(Preference preference, Object obj) {
                    BluetoothDevicePropertiesActivity.this.setConnectionFlag(key, ((Boolean) obj).booleanValue());
                    return true;
                }
            });
        }
        GraphicError.setTetheringHandler(this.btTethering.getHandler(), this.btAddress);
        GraphicError.setCallHandler(this.btCall.getHandler(), this.btAddress);
        GraphicError.setMessagesHandler(this.btMessages.getHandler(), this.btAddress);
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
    }

    @Override // android.app.Activity
    protected void onStart() {
        super.onStart();
        Intent intent = new Intent();
        intent.setComponent(SERVICE_COMPONENT);
        intent.putExtra("sourceClassName", BluetoothActivity.class.getName());
        super.startService(intent);
        super.bindService(intent, this.serviceConnection, 1);
    }

    @Override // android.preference.PreferenceActivity, android.app.Activity
    protected void onStop() {
        this.service.removeCallbackHandler(this.callbackManager);
        super.unbindService(this.serviceConnection);
        super.onStop();
    }
}
