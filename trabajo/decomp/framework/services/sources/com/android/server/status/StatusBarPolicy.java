package com.android.server.status;

import android.R;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.RemoteException;
import android.provider.Settings;
import android.telephony.PhoneStateListener;
import android.telephony.ServiceState;
import android.telephony.SignalStrength;
import android.telephony.TelephonyManager;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.view.WindowManagerImpl;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.android.internal.app.IBatteryStats;
import com.android.internal.telephony.IccCard;
import com.android.server.WindowManagerService;
import com.android.server.am.BatteryStatsService;
import java.util.Calendar;
import java.util.TimeZone;

/* loaded from: classes.dex */
public class StatusBarPolicy {
    private static final int BATTERY_THRESHOLD_CLOSE_WARNING = 0;
    private static final int BATTERY_THRESHOLD_EMPTY = 2;
    private static final int BATTERY_THRESHOLD_WARNING = 1;
    private static final String BLUETOOTH_STATE = "android.bluetooth.intent.BLUETOOTH_STATE";
    private static final String BLUETOOTH_STATE_CHANGED_ACTION = "android.bluetooth.intent.action.BLUETOOTH_STATE_CHANGED";
    private static final int BLUETOOTH_STATE_CONNECTED = 2;
    private static final int BLUETOOTH_STATE_ERROR = -1;
    private static final int BLUETOOTH_STATE_OFF = 0;
    private static final int BLUETOOTH_STATE_ON = 1;
    private static final int EVENT_BATTERY_CLOSE = 4;
    private static final int EVENT_DATA_ACTIVITY = 3;
    private static final int EVENT_DATA_CONN_STATE_CHANGED = 2;
    private static final String IMAGENT_STATUS_INT = "STATUS_INT";
    private static final boolean SHOW_LOW_BATTERY_WARNING = false;
    private static final String TAG = "StatusBarPolicy";
    private static StatusBarPolicy sInstance = null;
    private static final int sWifiTemporarilyNotConnectedImage = 17302178;
    private IBinder mAlarmClockIcon;
    private IconData mAlarmClockIconData;
    private IconData mBatteryData;
    private IBinder mBatteryIcon;
    private int mBatteryLevel;
    private TextView mBatteryLevelTextView;
    private int mBatteryPlugged;
    private View mBatteryView;
    private int mBatteryViewSequence;
    private int mBluetoothA2dpState;
    private IconData mBluetoothData;
    private boolean mBluetoothEnabled;
    private int mBluetoothHeadsetState;
    private IBinder mBluetoothIcon;
    private IBinder mCdmaRoamingIndicatorIcon;
    private IconData mCdmaRoamingIndicatorIconData;
    private IBinder mClockIcon;
    private final Context mContext;
    private IconData mDataData;
    private IBinder mDataIcon;
    private boolean mDataIconVisible;
    private IconData mGpsEnabledIconData;
    private IconData mGpsFixIconData;
    private IBinder mGpsIcon;
    private AlertDialog mLowBatteryDialog;
    private TelephonyManager mPhone;
    private IconData mPhoneData;
    private IconData mPhoneEvdoData;
    private IBinder mPhoneEvdoIcon;
    private IBinder mPhoneIcon;
    private final StatusBarService mService;
    ServiceState mServiceState;
    private IBinder mSyncActiveIcon;
    private IBinder mSyncFailingIcon;
    private IconData mTTYModeEnableIconData;
    private IBinder mTTYModeIcon;
    private IconData mVolumeData;
    private IBinder mVolumeIcon;
    private boolean mVolumeVisible;
    private IconData mWifiData;
    private IBinder mWifiIcon;
    private static final int[] sSignalImages = {R.drawable.btn_zoom_down_disabled, R.drawable.btn_zoom_down_normal, R.drawable.btn_zoom_down_selected, R.drawable.btn_zoom_page_normal, R.drawable.btn_zoom_up};
    private static final int[] sSignalImages_r = {R.drawable.btn_toggle_off_disabled_focused_holo_light, R.drawable.btn_toggle_off_disabled_holo_light, R.drawable.btn_toggle_off_focused_holo_light, R.drawable.btn_toggle_off_normal_holo_light, R.drawable.btn_toggle_off_pressed_holo_light};
    private static final int[] sSignalImages_cdma = {R.drawable.btn_zoom_up_disabled_focused, R.drawable.btn_zoom_up_normal, R.drawable.btn_zoom_up_pressed, R.drawable.btn_zoom_up_selected, R.drawable.button_inset};
    private static final int[] sRoamingIndicatorImages_cdma = {R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark, R.drawable.btn_toggle_on_pressed_holo_dark};
    private static final int[] sSignalImages_evdo = {R.drawable.cab_background_bottom_holo_dark, R.drawable.cab_background_bottom_holo_light, R.drawable.cab_background_bottom_material, R.drawable.cab_background_bottom_mtrl_alpha, R.drawable.cab_background_top_holo_dark};
    private static final int[] sDataNetType_g = {R.drawable.btn_switch_to_off_mtrl_00002, R.drawable.btn_switch_to_off_mtrl_00009, R.drawable.btn_switch_to_on_mtrl_00007, R.drawable.btn_switch_to_on_mtrl_00002};
    private static final int[] sDataNetType_3g = {R.drawable.btn_star_on_pressed_holo_dark, R.drawable.btn_switch_to_off_mtrl_00006, R.drawable.btn_switch_to_on_mtrl_00004, R.drawable.btn_switch_to_off_mtrl_00011};
    private static final int[] sDataNetType_e = {R.drawable.btn_star_on_pressed_holo_light, R.drawable.btn_switch_to_off_mtrl_00007, R.drawable.btn_switch_to_on_mtrl_00005, R.drawable.btn_switch_to_off_mtrl_00012};
    private static final int[] sDataNetType_evdo = {R.drawable.btn_switch_to_off_mtrl_00001, R.drawable.btn_switch_to_off_mtrl_00008, R.drawable.btn_switch_to_on_mtrl_00006, R.drawable.btn_switch_to_on_mtrl_00001, R.drawable.btn_switch_to_off_mtrl_00004};
    private static final int[] sDataNetType_1xrtt = {R.drawable.btn_star_on_normal_holo_light, R.drawable.btn_switch_to_off_mtrl_00005, R.drawable.btn_switch_to_on_mtrl_00003, R.drawable.btn_switch_to_off_mtrl_00010, R.drawable.btn_switch_to_off_mtrl_00003};
    private static final int[] sWifiSignalImages = {R.drawable.car_seekbar_track_light, R.drawable.car_switch_thumb, R.drawable.car_switch_track, R.drawable.chooser_action_button_bg};
    private final Handler mHandler = new StatusBarHandler();
    private boolean mBatteryFirst = true;
    private int mBatteryThreshold = 0;
    private int[] mBatteryThresholds = {20, 15, -1};
    private boolean mBatteryShowLowOnEndCall = SHOW_LOW_BATTERY_WARNING;
    private boolean mSentLowBatteryBroadcast = SHOW_LOW_BATTERY_WARNING;
    private int[] mDataIconList = sDataNetType_g;
    IccCard.State mSimState = IccCard.State.READY;
    int mPhoneState = 0;
    int mDataState = 0;
    int mDataActivity = 0;
    private int mLastWifiSignalLevel = -1;
    private boolean mIsWifiConnected = SHOW_LOW_BATTERY_WARNING;
    private BroadcastReceiver mIntentReceiver = new BroadcastReceiver() { // from class: com.android.server.status.StatusBarPolicy.1
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action.equals("android.intent.action.TIME_TICK")) {
                StatusBarPolicy.this.updateClock();
                return;
            }
            if (action.equals("android.intent.action.TIME_SET")) {
                StatusBarPolicy.this.updateClock();
                return;
            }
            if (action.equals("android.intent.action.CONFIGURATION_CHANGED")) {
                StatusBarPolicy.this.updateClock();
                return;
            }
            if (action.equals("android.intent.action.TIMEZONE_CHANGED")) {
                String tz = intent.getStringExtra("time-zone");
                StatusBarPolicy.this.mCalendar = Calendar.getInstance(TimeZone.getTimeZone(tz));
                StatusBarPolicy.this.updateClock();
                return;
            }
            if (action.equals("android.intent.action.ALARM_CHANGED")) {
                StatusBarPolicy.this.updateAlarm(intent);
                return;
            }
            if (action.equals("android.intent.action.SYNC_STATE_CHANGED")) {
                StatusBarPolicy.this.updateSyncState(intent);
                return;
            }
            if (action.equals("android.intent.action.BATTERY_CHANGED")) {
                StatusBarPolicy.this.updateBattery(intent);
                return;
            }
            if (action.equals(StatusBarPolicy.BLUETOOTH_STATE_CHANGED_ACTION)) {
                StatusBarPolicy.this.updateBluetooth(intent);
                return;
            }
            if (action.equals("android.net.wifi.STATE_CHANGE") || action.equals("android.net.wifi.WIFI_STATE_CHANGED") || action.equals("android.net.wifi.RSSI_CHANGED")) {
                StatusBarPolicy.this.updateWifi(intent);
                return;
            }
            if (action.equals("android.location.GPS_ENABLED_CHANGE") || action.equals("android.location.GPS_FIX_CHANGE")) {
                StatusBarPolicy.this.updateGps(intent);
                return;
            }
            if (action.equals("android.media.RINGER_MODE_CHANGED") || action.equals("android.media.VIBRATE_SETTING_CHANGED")) {
                StatusBarPolicy.this.updateVolume();
            } else if (action.equals("android.intent.action.SIM_STATE_CHANGED")) {
                StatusBarPolicy.this.updateSimState(intent);
            } else if (action.equals("com.android.internal.telephony.cdma.intent.action.TTY_ENABLED_CHANGE")) {
                StatusBarPolicy.this.updateTTY(intent);
            }
        }
    };
    private DialogInterface.OnDismissListener mLowBatteryListener = new DialogInterface.OnDismissListener() { // from class: com.android.server.status.StatusBarPolicy.3
        @Override // android.content.DialogInterface.OnDismissListener
        public void onDismiss(DialogInterface dialog) {
            StatusBarPolicy.this.mLowBatteryDialog = null;
            StatusBarPolicy.this.mBatteryLevelTextView = null;
        }
    };
    private PhoneStateListener mPhoneStateListener = new PhoneStateListener() { // from class: com.android.server.status.StatusBarPolicy.4
        @Override // android.telephony.PhoneStateListener
        public void onSignalStrengthsChanged(SignalStrength signalStrength) {
            StatusBarPolicy.this.mSignalStrength = signalStrength;
            StatusBarPolicy.this.updateSignalStrength();
        }

        @Override // android.telephony.PhoneStateListener
        public void onServiceStateChanged(ServiceState state) {
            StatusBarPolicy.this.mServiceState = state;
            StatusBarPolicy.this.updateSignalStrength();
            StatusBarPolicy.this.updateCdmaRoamingIcon();
            StatusBarPolicy.this.updateDataIcon();
        }

        @Override // android.telephony.PhoneStateListener
        public void onCallStateChanged(int state, String incomingNumber) {
            StatusBarPolicy.this.updateCallState(state);
        }

        @Override // android.telephony.PhoneStateListener
        public void onDataConnectionStateChanged(int state) {
            StatusBarPolicy.this.mDataState = state;
            StatusBarPolicy.this.updateDataNetType();
            StatusBarPolicy.this.updateDataIcon();
        }

        @Override // android.telephony.PhoneStateListener
        public void onDataActivity(int direction) {
            StatusBarPolicy.this.mDataActivity = direction;
            StatusBarPolicy.this.updateDataIcon();
        }
    };
    SignalStrength mSignalStrength = new SignalStrength();
    private final IBatteryStats mBatteryStats = BatteryStatsService.getService();
    private Calendar mCalendar = Calendar.getInstance(TimeZone.getDefault());
    private IconData mClockData = IconData.makeText("clock", "");

    private StatusBarPolicy(Context context, StatusBarService service) {
        this.mContext = context;
        this.mService = service;
        this.mClockIcon = service.addIcon(this.mClockData, null);
        service.setIconVisibility(this.mClockIcon, SHOW_LOW_BATTERY_WARNING);
        updateClock();
        this.mBatteryData = IconData.makeIcon("battery", null, R.drawable.btn_star_on_focused_holo_dark, 0, 0);
        this.mBatteryIcon = service.addIcon(this.mBatteryData, null);
        this.mAlarmClockIconData = IconData.makeIcon("alarm_clock", null, R.drawable.btn_search_dialog_default, 0, 0);
        this.mAlarmClockIcon = service.addIcon(this.mAlarmClockIconData, null);
        service.setIconVisibility(this.mAlarmClockIcon, SHOW_LOW_BATTERY_WARNING);
        this.mPhone = (TelephonyManager) context.getSystemService("phone");
        this.mPhoneData = IconData.makeIcon("phone_signal", null, R.drawable.cab_background_top_material, 0, 0);
        this.mPhoneIcon = service.addIcon(this.mPhoneData, null);
        service.setIconVisibility(this.mPhoneIcon, SHOW_LOW_BATTERY_WARNING);
        this.mPhoneEvdoData = IconData.makeIcon("phone_evdo_signal", null, R.drawable.cab_background_bottom_holo_dark, 0, 0);
        this.mPhoneEvdoIcon = service.addIcon(this.mPhoneEvdoData, null);
        service.setIconVisibility(this.mPhoneEvdoIcon, SHOW_LOW_BATTERY_WARNING);
        ((TelephonyManager) this.mContext.getSystemService("phone")).listen(this.mPhoneStateListener, 481);
        this.mDataData = IconData.makeIcon("data_connection", null, R.drawable.btn_switch_to_off_mtrl_00002, 0, 0);
        this.mDataIcon = service.addIcon(this.mDataData, null);
        service.setIconVisibility(this.mDataIcon, SHOW_LOW_BATTERY_WARNING);
        this.mWifiData = IconData.makeIcon("wifi", null, sWifiSignalImages[0], 0, 0);
        this.mWifiIcon = service.addIcon(this.mWifiData, null);
        service.setIconVisibility(this.mWifiIcon, SHOW_LOW_BATTERY_WARNING);
        this.mTTYModeEnableIconData = IconData.makeIcon("tty", null, R.drawable.cab_background_top_mtrl_alpha, 0, 0);
        this.mTTYModeIcon = service.addIcon(this.mTTYModeEnableIconData, null);
        service.setIconVisibility(this.mTTYModeIcon, SHOW_LOW_BATTERY_WARNING);
        this.mCdmaRoamingIndicatorIconData = IconData.makeIcon("cdma_eri", null, R.drawable.btn_toggle_on_pressed_holo_dark, 0, 0);
        this.mCdmaRoamingIndicatorIcon = service.addIcon(this.mCdmaRoamingIndicatorIconData, null);
        service.setIconVisibility(this.mCdmaRoamingIndicatorIcon, SHOW_LOW_BATTERY_WARNING);
        this.mBluetoothData = IconData.makeIcon("bluetooth", null, R.drawable.stat_sys_data_bluetooth, 0, 0);
        this.mBluetoothIcon = service.addIcon(this.mBluetoothData, null);
        this.mBluetoothEnabled = SHOW_LOW_BATTERY_WARNING;
        this.mBluetoothA2dpState = 0;
        this.mBluetoothHeadsetState = 0;
        this.mService.setIconVisibility(this.mBluetoothIcon, this.mBluetoothEnabled);
        this.mGpsEnabledIconData = IconData.makeIcon("gps", null, R.drawable.btn_toggle_holo_light, 0, 0);
        this.mGpsFixIconData = IconData.makeIcon("gps", null, R.drawable.btn_toggle_material, 0, 0);
        this.mGpsIcon = service.addIcon(this.mGpsEnabledIconData, null);
        service.setIconVisibility(this.mGpsIcon, SHOW_LOW_BATTERY_WARNING);
        this.mSyncActiveIcon = service.addIcon(IconData.makeIcon("sync_active", null, R.drawable.btn_square_overlay, 0, 0), null);
        this.mSyncFailingIcon = service.addIcon(IconData.makeIcon("sync_failing", null, R.drawable.btn_search_dialog_voice_pressed, 0, 0), null);
        service.setIconVisibility(this.mSyncActiveIcon, SHOW_LOW_BATTERY_WARNING);
        service.setIconVisibility(this.mSyncFailingIcon, SHOW_LOW_BATTERY_WARNING);
        this.mVolumeData = IconData.makeIcon("volume", null, R.drawable.btn_toggle_on_normal_holo_dark, 0, 0);
        this.mVolumeIcon = service.addIcon(this.mVolumeData, null);
        service.setIconVisibility(this.mVolumeIcon, SHOW_LOW_BATTERY_WARNING);
        updateVolume();
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.TIME_TICK");
        filter.addAction("android.intent.action.TIME_SET");
        filter.addAction("android.intent.action.CONFIGURATION_CHANGED");
        filter.addAction("android.intent.action.BATTERY_CHANGED");
        filter.addAction("android.intent.action.TIMEZONE_CHANGED");
        filter.addAction("android.intent.action.ALARM_CHANGED");
        filter.addAction("android.intent.action.SYNC_STATE_CHANGED");
        filter.addAction("android.media.RINGER_MODE_CHANGED");
        filter.addAction("android.media.VIBRATE_SETTING_CHANGED");
        filter.addAction("android.net.wifi.WIFI_STATE_CHANGED");
        filter.addAction("android.net.wifi.supplicant.CONNECTION_CHANGE");
        filter.addAction("android.net.wifi.STATE_CHANGE");
        filter.addAction("android.net.wifi.RSSI_CHANGED");
        filter.addAction("android.location.GPS_ENABLED_CHANGE");
        filter.addAction("android.location.GPS_FIX_CHANGE");
        filter.addAction("android.intent.action.SIM_STATE_CHANGED");
        filter.addAction("com.android.internal.telephony.cdma.intent.action.TTY_ENABLED_CHANGE");
        filter.addAction(BLUETOOTH_STATE_CHANGED_ACTION);
        this.mContext.registerReceiver(this.mIntentReceiver, filter, null, this.mHandler);
    }

    public static void installIcons(Context context, StatusBarService service) {
        sInstance = new StatusBarPolicy(context, service);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateClock() {
        this.mCalendar.setTimeInMillis(System.currentTimeMillis());
        this.mClockData.text = DateFormat.getTimeFormat(this.mContext).format(this.mCalendar.getTime());
        this.mService.updateIcon(this.mClockIcon, this.mClockData, null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateAlarm(Intent intent) {
        boolean alarmSet = intent.getBooleanExtra("alarmSet", SHOW_LOW_BATTERY_WARNING);
        this.mService.setIconVisibility(this.mAlarmClockIcon, alarmSet);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateSyncState(Intent intent) {
        boolean z = SHOW_LOW_BATTERY_WARNING;
        boolean isActive = intent.getBooleanExtra("active", SHOW_LOW_BATTERY_WARNING);
        int imAgentState = intent.getIntExtra(IMAGENT_STATUS_INT, 0);
        StatusBarService statusBarService = this.mService;
        IBinder iBinder = this.mSyncActiveIcon;
        if (isActive && imAgentState > 0) {
            z = true;
        }
        statusBarService.setIconVisibility(iBinder, z);
    }

    private void pickNextBatteryLevel(int level) {
        int N = this.mBatteryThresholds.length;
        int i = 0;
        while (true) {
            if (i >= N) {
                break;
            }
            if (level < this.mBatteryThresholds[i]) {
                i++;
            } else {
                this.mBatteryThreshold = i;
                break;
            }
        }
        if (this.mBatteryThreshold >= N) {
            this.mBatteryThreshold = N - 1;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateBattery(Intent intent) {
        this.mBatteryData.iconId = intent.getIntExtra("icon-small", 0);
        this.mBatteryData.iconLevel = intent.getIntExtra("level", 0);
        this.mService.updateIcon(this.mBatteryIcon, this.mBatteryData, null);
        int plugged = intent.getIntExtra("plugged", 0);
        int level = intent.getIntExtra("level", -1);
        int oldPlugged = this.mBatteryPlugged;
        int oldThreshold = this.mBatteryThreshold;
        pickNextBatteryLevel(level);
        this.mBatteryPlugged = plugged;
        this.mBatteryLevel = level;
        if (this.mBatteryFirst) {
            this.mBatteryFirst = SHOW_LOW_BATTERY_WARNING;
        }
        if (plugged == 0 && ((oldPlugged != 0 && level < this.mBatteryThresholds[1]) || (this.mBatteryThreshold > oldThreshold && this.mBatteryThreshold > 1))) {
            this.mSentLowBatteryBroadcast = true;
            Intent batIntent = new Intent("android.intent.action.BATTERY_LOW");
            batIntent.addFlags(536870912);
            this.mContext.sendBroadcast(batIntent);
            return;
        }
        if (this.mBatteryThreshold < 1 && this.mSentLowBatteryBroadcast) {
            this.mSentLowBatteryBroadcast = SHOW_LOW_BATTERY_WARNING;
            Intent batIntent2 = new Intent("android.intent.action.BATTERY_OKAY");
            batIntent2.addFlags(536870912);
            this.mContext.sendBroadcast(batIntent2);
        }
    }

    private void showBatteryView() {
        closeLastBatteryView();
        if (this.mLowBatteryDialog != null) {
            this.mLowBatteryDialog.dismiss();
        }
        int level = this.mBatteryLevel;
        View v = View.inflate(this.mContext, R.layout.action_bar_home, null);
        this.mBatteryView = v;
        int pixelFormat = -3;
        Drawable bg = v.getBackground();
        if (bg != null) {
            pixelFormat = bg.getOpacity();
        }
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, 2005, 30, pixelFormat);
        TypedArray a = this.mContext.obtainStyledAttributes(com.android.internal.R.styleable.Theme);
        lp.dimAmount = a.getFloat(2, 0.5f);
        a.recycle();
        lp.setTitle("Battery");
        TextView levelTextView = (TextView) v.findViewById(R.id.KEYCODE_TV_INPUT_HDMI_1);
        levelTextView.setText(this.mContext.getString(R.string.config_defaultFieldClassificationService, Integer.valueOf(level)));
        setBatteryLevel(v, R.id.KEYCODE_TV_INPUT_VGA_1, 100 - level, 0, 0);
        setBatteryLevel(v, R.id.KEYCODE_TV_MEDIA_CONTEXT_MENU, level, R.drawable.$chooser_direct_share_icon_placeholder__0, level);
        WindowManagerImpl.getDefault().addView(v, lp);
        scheduleCloseBatteryView();
    }

    private void setBatteryLevel(View parent, int id, int height, int background, int level) {
        ImageView v = (ImageView) parent.findViewById(id);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
        lp.weight = height;
        if (background != 0) {
            v.setBackgroundResource(background);
            Drawable bkg = v.getBackground();
            bkg.setLevel(level);
        }
    }

    private void showLowBatteryWarning() {
        closeLastBatteryView();
        int level = this.mBatteryThresholds[this.mBatteryThreshold > 1 ? this.mBatteryThreshold - 1 : 0];
        CharSequence levelText = this.mContext.getString(R.string.config_defaultMusicRecognitionService, Integer.valueOf(level));
        if (this.mBatteryLevelTextView != null) {
            this.mBatteryLevelTextView.setText(levelText);
            return;
        }
        View v = View.inflate(this.mContext, R.layout.accessibility_shortcut_chooser_item, null);
        this.mBatteryLevelTextView = (TextView) v.findViewById(R.id.KEYCODE_TV_INPUT_HDMI_1);
        this.mBatteryLevelTextView.setText(levelText);
        AlertDialog.Builder b = new AlertDialog.Builder(this.mContext);
        b.setCancelable(true);
        b.setTitle(R.string.config_defaultListenerAccessPackages);
        b.setView(v);
        b.setIcon(R.drawable.ic_dialog_alert);
        b.setPositiveButton(R.string.ok, (DialogInterface.OnClickListener) null);
        final Intent intent = new Intent("android.intent.action.POWER_USAGE_SUMMARY");
        intent.setFlags(1484783616);
        if (intent.resolveActivity(this.mContext.getPackageManager()) != null) {
            b.setNegativeButton(R.string.config_defaultNearbyFastPairSettingsDevicesComponent, new DialogInterface.OnClickListener() { // from class: com.android.server.status.StatusBarPolicy.2
                @Override // android.content.DialogInterface.OnClickListener
                public void onClick(DialogInterface dialog, int which) {
                    StatusBarPolicy.this.mContext.startActivity(intent);
                    if (StatusBarPolicy.this.mLowBatteryDialog != null) {
                        StatusBarPolicy.this.mLowBatteryDialog.dismiss();
                    }
                }
            });
        }
        AlertDialog d = b.create();
        d.setOnDismissListener(this.mLowBatteryListener);
        d.getWindow().setType(2003);
        d.show();
        this.mLowBatteryDialog = d;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateCallState(int state) {
        this.mPhoneState = state;
        if (this.mPhoneState == 0) {
            if (this.mBatteryShowLowOnEndCall) {
                if (this.mBatteryPlugged == 0) {
                    showLowBatteryWarning();
                }
                this.mBatteryShowLowOnEndCall = SHOW_LOW_BATTERY_WARNING;
                return;
            }
            return;
        }
        if (this.mLowBatteryDialog != null) {
            this.mLowBatteryDialog.dismiss();
            this.mBatteryShowLowOnEndCall = true;
        }
    }

    private void scheduleCloseBatteryView() {
        Message m = this.mHandler.obtainMessage(4);
        int i = this.mBatteryViewSequence + 1;
        this.mBatteryViewSequence = i;
        m.arg1 = i;
        this.mHandler.sendMessageDelayed(m, 3000L);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void closeLastBatteryView() {
        if (this.mBatteryView != null) {
            WindowManagerImpl.getDefault().removeView(this.mBatteryView);
            this.mBatteryView = null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateSimState(Intent intent) {
        String stateExtra = intent.getStringExtra("ss");
        if ("ABSENT".equals(stateExtra)) {
            this.mSimState = IccCard.State.ABSENT;
        } else if ("READY".equals(stateExtra)) {
            this.mSimState = IccCard.State.READY;
        } else if ("LOCKED".equals(stateExtra)) {
            String lockedReason = intent.getStringExtra("reason");
            if ("PIN".equals(lockedReason)) {
                this.mSimState = IccCard.State.PIN_REQUIRED;
            } else if ("PUK".equals(lockedReason)) {
                this.mSimState = IccCard.State.PUK_REQUIRED;
            } else {
                this.mSimState = IccCard.State.NETWORK_LOCKED;
            }
        } else {
            this.mSimState = IccCard.State.UNKNOWN;
        }
        updateDataIcon();
    }

    private boolean isCdma() {
        if (this.mPhone == null || this.mPhone.getPhoneType() != 2) {
            return SHOW_LOW_BATTERY_WARNING;
        }
        return true;
    }

    private boolean hasService() {
        if (this.mServiceState == null) {
            return SHOW_LOW_BATTERY_WARNING;
        }
        switch (this.mServiceState.getState()) {
        }
        return SHOW_LOW_BATTERY_WARNING;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateSignalStrength() {
        int[] iconList;
        int levelDbm;
        int levelEcio;
        int iconLevel;
        int levelEvdoEcio;
        int levelEvdoSnr;
        if (!hasService()) {
            if (Settings.System.getInt(this.mContext.getContentResolver(), "airplane_mode_on", 0) == 1) {
                this.mPhoneData.iconId = R.drawable.cab_background_top_holo_light;
            } else {
                this.mPhoneData.iconId = R.drawable.cab_background_top_material;
            }
            this.mService.updateIcon(this.mPhoneIcon, this.mPhoneData, null);
            this.mService.setIconVisibility(this.mPhoneEvdoIcon, SHOW_LOW_BATTERY_WARNING);
            return;
        }
        if (!isCdma()) {
            int asu = this.mSignalStrength.getGsmSignalStrength();
            if (asu <= 0 || asu == 99) {
                iconLevel = 0;
            } else if (asu >= 16) {
                iconLevel = 4;
            } else if (asu >= 8) {
                iconLevel = 3;
            } else {
                iconLevel = asu >= 4 ? 2 : 1;
            }
            iconList = this.mPhone.isNetworkRoaming() ? sSignalImages_r : sSignalImages;
        } else {
            iconList = sSignalImages_cdma;
            int cdmaDbm = this.mSignalStrength.getCdmaDbm();
            int cdmaEcio = this.mSignalStrength.getCdmaEcio();
            if (cdmaDbm >= -75) {
                levelDbm = 4;
            } else if (cdmaDbm >= -85) {
                levelDbm = 3;
            } else if (cdmaDbm >= -95) {
                levelDbm = 2;
            } else {
                levelDbm = cdmaDbm >= -100 ? 1 : 0;
            }
            if (cdmaEcio >= -90) {
                levelEcio = 4;
            } else if (cdmaEcio >= -110) {
                levelEcio = 3;
            } else if (cdmaEcio >= -130) {
                levelEcio = 2;
            } else {
                levelEcio = cdmaEcio >= -150 ? 1 : 0;
            }
            iconLevel = levelDbm < levelEcio ? levelDbm : levelEcio;
        }
        if (this.mServiceState.getRadioTechnology() == 7 || this.mServiceState.getRadioTechnology() == 8) {
            int[] evdoIconList = sSignalImages_evdo;
            int evdoEcio = this.mSignalStrength.getEvdoEcio();
            int evdoSnr = this.mSignalStrength.getEvdoSnr();
            if (evdoEcio >= -650) {
                levelEvdoEcio = 4;
            } else if (evdoEcio >= -750) {
                levelEvdoEcio = 3;
            } else if (evdoEcio >= -900) {
                levelEvdoEcio = 2;
            } else {
                levelEvdoEcio = evdoEcio >= -1050 ? 1 : 0;
            }
            if (evdoSnr > 7) {
                levelEvdoSnr = 4;
            } else if (evdoSnr > 5) {
                levelEvdoSnr = 3;
            } else if (evdoSnr > 3) {
                levelEvdoSnr = 2;
            } else {
                levelEvdoSnr = evdoSnr > 1 ? 1 : 0;
            }
            int evdoIconLevel = levelEvdoEcio < levelEvdoSnr ? levelEvdoEcio : levelEvdoSnr;
            this.mPhoneEvdoData.iconId = evdoIconList[evdoIconLevel];
            this.mService.updateIcon(this.mPhoneEvdoIcon, this.mPhoneEvdoData, null);
            this.mService.setIconVisibility(this.mPhoneEvdoIcon, true);
        } else {
            this.mService.setIconVisibility(this.mPhoneEvdoIcon, SHOW_LOW_BATTERY_WARNING);
        }
        this.mPhoneData.iconId = iconList[iconLevel];
        this.mService.updateIcon(this.mPhoneIcon, this.mPhoneData, null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateDataNetType() {
        int net = this.mPhone.getNetworkType();
        switch (net) {
            case 2:
                this.mDataIconList = sDataNetType_e;
                break;
            case 3:
                this.mDataIconList = sDataNetType_3g;
                break;
            case 4:
                this.mDataIconList = sDataNetType_1xrtt;
                break;
            case WindowManagerService.H.ADD_STARTING /* 5 */:
            case WindowManagerService.H.REMOVE_STARTING /* 6 */:
                this.mDataIconList = sDataNetType_evdo;
                break;
            case WindowManagerService.H.FINISHED_STARTING /* 7 */:
                this.mDataIconList = sDataNetType_1xrtt;
                break;
            default:
                this.mDataIconList = sDataNetType_g;
                break;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateDataIcon() {
        int iconId;
        int iconId2;
        boolean visible = true;
        if (!isCdma()) {
            if (this.mSimState == IccCard.State.READY || this.mSimState == IccCard.State.UNKNOWN) {
                if (hasService() && this.mDataState == 2) {
                    switch (this.mDataActivity) {
                        case 1:
                            iconId2 = this.mDataIconList[1];
                            break;
                        case 2:
                            iconId2 = this.mDataIconList[2];
                            break;
                        case 3:
                            iconId2 = this.mDataIconList[3];
                            break;
                        default:
                            iconId2 = this.mDataIconList[0];
                            break;
                    }
                    this.mDataData.iconId = iconId2;
                    this.mService.updateIcon(this.mDataIcon, this.mDataData, null);
                } else {
                    visible = SHOW_LOW_BATTERY_WARNING;
                }
            } else {
                this.mDataData.iconId = R.drawable.btn_toggle_off;
                this.mService.updateIcon(this.mDataIcon, this.mDataData, null);
            }
        } else if (hasService() && this.mDataState == 2) {
            switch (this.mDataActivity) {
                case 1:
                    iconId = this.mDataIconList[1];
                    break;
                case 2:
                    iconId = this.mDataIconList[2];
                    break;
                case 3:
                    iconId = this.mDataIconList[3];
                    break;
                case 4:
                    iconId = this.mDataIconList[4];
                    break;
                default:
                    iconId = this.mDataIconList[0];
                    break;
            }
            this.mDataData.iconId = iconId;
            this.mService.updateIcon(this.mDataIcon, this.mDataData, null);
        } else {
            visible = SHOW_LOW_BATTERY_WARNING;
        }
        long ident = Binder.clearCallingIdentity();
        try {
            this.mBatteryStats.notePhoneDataConnectionState(this.mPhone.getNetworkType(), visible);
        } catch (RemoteException e) {
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
        if (this.mDataIconVisible != visible) {
            this.mService.setIconVisibility(this.mDataIcon, visible);
            this.mDataIconVisible = visible;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateVolume() {
        AudioManager audioManager = (AudioManager) this.mContext.getSystemService("audio");
        int ringerMode = audioManager.getRingerMode();
        boolean visible = ringerMode == 0 || ringerMode == 1;
        int iconId = audioManager.shouldVibrate(0) ? 17302141 : 17302142;
        this.mService.updateVolumeButton();
        if (visible) {
            this.mVolumeData.iconId = iconId;
            this.mService.updateIcon(this.mVolumeIcon, this.mVolumeData, null);
        }
        if (visible != this.mVolumeVisible) {
            this.mService.setIconVisibility(this.mVolumeIcon, visible);
            this.mVolumeVisible = visible;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateBluetooth(Intent intent) {
        int iconId = R.drawable.stat_sys_data_bluetooth;
        String action = intent.getAction();
        if (action.equals(BLUETOOTH_STATE_CHANGED_ACTION)) {
            int state = intent.getIntExtra(BLUETOOTH_STATE, 0);
            this.mBluetoothEnabled = state != 0;
            if (state == 2) {
                iconId = R.drawable.btn_star_on_focused_holo_light;
            } else if (state == -1) {
                iconId = R.drawable.btn_star_on_normal_holo_dark;
            }
            this.mBluetoothData.iconId = iconId;
            this.mService.updateIcon(this.mBluetoothIcon, this.mBluetoothData, null);
            this.mService.setIconVisibility(this.mBluetoothIcon, this.mBluetoothEnabled);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateWifi(Intent intent) {
        int iconId;
        String action = intent.getAction();
        if (action.equals("android.net.wifi.WIFI_STATE_CHANGED")) {
            boolean enabled = intent.getIntExtra("wifi_state", 4) == 3;
            if (!enabled) {
                this.mService.setIconVisibility(this.mWifiIcon, SHOW_LOW_BATTERY_WARNING);
                return;
            }
            return;
        }
        if (action.equals("android.net.wifi.supplicant.CONNECTION_CHANGE")) {
            boolean enabled2 = intent.getBooleanExtra("connected", SHOW_LOW_BATTERY_WARNING);
            if (!enabled2) {
                this.mService.setIconVisibility(this.mWifiIcon, SHOW_LOW_BATTERY_WARNING);
                return;
            }
            return;
        }
        if (action.equals("android.net.wifi.STATE_CHANGE")) {
            NetworkInfo networkInfo = (NetworkInfo) intent.getParcelableExtra("networkInfo");
            if (networkInfo != null && networkInfo.isConnected()) {
                this.mIsWifiConnected = true;
                if (this.mLastWifiSignalLevel == -1) {
                    iconId = sWifiSignalImages[0];
                } else {
                    iconId = sWifiSignalImages[this.mLastWifiSignalLevel];
                }
                this.mService.setIconVisibility(this.mWifiIcon, true);
            } else {
                this.mLastWifiSignalLevel = -1;
                this.mIsWifiConnected = SHOW_LOW_BATTERY_WARNING;
                iconId = sWifiSignalImages[0];
                this.mService.setIconVisibility(this.mWifiIcon, SHOW_LOW_BATTERY_WARNING);
            }
            this.mWifiData.iconId = iconId;
            this.mService.updateIcon(this.mWifiIcon, this.mWifiData, null);
            return;
        }
        if (action.equals("android.net.wifi.RSSI_CHANGED")) {
            int newRssi = intent.getIntExtra("newRssi", -200);
            int newSignalLevel = WifiManager.calculateSignalLevel(newRssi, sWifiSignalImages.length);
            if (newSignalLevel != this.mLastWifiSignalLevel) {
                this.mLastWifiSignalLevel = newSignalLevel;
                if (this.mIsWifiConnected) {
                    this.mWifiData.iconId = sWifiSignalImages[newSignalLevel];
                } else {
                    this.mWifiData.iconId = 17302178;
                }
                this.mService.updateIcon(this.mWifiIcon, this.mWifiData, null);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateGps(Intent intent) {
        String action = intent.getAction();
        boolean enabled = intent.getBooleanExtra("enabled", SHOW_LOW_BATTERY_WARNING);
        if (action.equals("android.location.GPS_FIX_CHANGE") && enabled) {
            this.mService.updateIcon(this.mGpsIcon, this.mGpsFixIconData, null);
            this.mService.setIconVisibility(this.mGpsIcon, true);
        } else if (action.equals("android.location.GPS_ENABLED_CHANGE") && !enabled) {
            this.mService.setIconVisibility(this.mGpsIcon, SHOW_LOW_BATTERY_WARNING);
        } else {
            this.mService.updateIcon(this.mGpsIcon, this.mGpsEnabledIconData, null);
            this.mService.setIconVisibility(this.mGpsIcon, true);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateTTY(Intent intent) {
        intent.getAction();
        boolean enabled = intent.getBooleanExtra("ttyEnabled", SHOW_LOW_BATTERY_WARNING);
        Log.i(TAG, "updateTTY: enabled: " + enabled);
        if (enabled) {
            Log.i(TAG, "updateTTY: set TTY on");
            this.mService.updateIcon(this.mTTYModeIcon, this.mTTYModeEnableIconData, null);
            this.mService.setIconVisibility(this.mTTYModeIcon, true);
        } else {
            Log.i(TAG, "updateTTY: set TTY off");
            this.mService.setIconVisibility(this.mTTYModeIcon, SHOW_LOW_BATTERY_WARNING);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void updateCdmaRoamingIcon() {
        if (!hasService()) {
            this.mService.setIconVisibility(this.mCdmaRoamingIndicatorIcon, SHOW_LOW_BATTERY_WARNING);
            return;
        }
        if (!isCdma()) {
            this.mService.setIconVisibility(this.mCdmaRoamingIndicatorIcon, SHOW_LOW_BATTERY_WARNING);
            return;
        }
        int[] iconList = sRoamingIndicatorImages_cdma;
        int iconIndex = this.mPhone.getCdmaEriIconIndex();
        int iconMode = this.mPhone.getCdmaEriIconMode();
        if (iconIndex != -1) {
            if (iconMode != -1) {
                if (iconIndex == 1) {
                    Log.d(TAG, "Cdma ROAMING_INDICATOR_OFF, removing ERI icon");
                    this.mService.setIconVisibility(this.mCdmaRoamingIndicatorIcon, SHOW_LOW_BATTERY_WARNING);
                    return;
                }
                switch (iconMode) {
                    case 0:
                        this.mCdmaRoamingIndicatorIconData.iconId = iconList[iconIndex];
                        this.mService.updateIcon(this.mCdmaRoamingIndicatorIcon, this.mCdmaRoamingIndicatorIconData, null);
                        this.mService.setIconVisibility(this.mCdmaRoamingIndicatorIcon, true);
                        break;
                    case 1:
                        this.mCdmaRoamingIndicatorIconData.iconId = R.drawable.btn_toggle_on_pressed_holo_light;
                        this.mService.updateIcon(this.mCdmaRoamingIndicatorIcon, this.mCdmaRoamingIndicatorIconData, null);
                        this.mService.setIconVisibility(this.mCdmaRoamingIndicatorIcon, true);
                        break;
                }
                this.mService.updateIcon(this.mPhoneIcon, this.mPhoneData, null);
                return;
            }
            Log.e(TAG, "getCdmeEriIconMode returned null, skipping ERI icon update");
            return;
        }
        Log.e(TAG, "getCdmaEriIconIndex returned null, skipping ERI icon update");
    }

    private class StatusBarHandler extends Handler {
        private StatusBarHandler() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case 4:
                    if (msg.arg1 == StatusBarPolicy.this.mBatteryViewSequence) {
                        StatusBarPolicy.this.closeLastBatteryView();
                        break;
                    }
                    break;
            }
        }
    }
}
