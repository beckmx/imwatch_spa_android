package it.kynetics.imwatch.imagent;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.support.v4.view.MotionEventCompat;
import android.text.TextUtils;
import android.util.Log;
import it.imwatch.call.CallStatusInterface;
import it.imwatch.common.ConnectionManager;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.imagent.installer.AppInstaller;
import it.kynetics.imwatch.imagent.installer.OnDeletedPackage;
import it.kynetics.imwatch.imagent.json.InstallAppItem;
import it.kynetics.imwatch.imagent.json.InstallAppRequest;
import it.kynetics.imwatch.imagent.json.UpdateApp;
import it.kynetics.imwatch.imagent.json.UpdateDeviceError;
import it.kynetics.imwatch.imagent.json.UpdateDeviceRequest;
import it.kynetics.imwatch.imagent.json.UpdateDeviceResponse;
import it.kynetics.imwatch.imagent.ntp.NtpRequest;
import it.kynetics.imwatch.imagent.otherapps.OtherAppsService;
import it.kynetics.imwatch.imagent.update.UpdateServiceConnection;
import it.kynetics.imwatch.iws.IwsConstants;
import it.kynetics.imwatch.ssl.DummySSLSocketFactoryApache;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.conn.ClientConnectionManager;
import org.apache.http.conn.scheme.Scheme;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.DefaultHttpClient;
import org.apache.http.message.BasicHeader;
import org.apache.http.params.HttpConnectionParams;

/* loaded from: classes.dex */
public class ImAgentService extends Service {
    public static final String ACTION_CLOUD_SYNC_STATUS_CHANGE = "android.intent.action.SYNC_STATE_CHANGED";
    private static final String AGENT_INTENT_ACTION = "it.kynetics.imwatch.action.UPDATE";
    private static final String AGENT_INTENT_CATEGORY = "it.kynetics.imwatch.category.IMCLOUD";
    public static final String CONFIRM_REGISTRATION = "CONFIRM_REGISTRATION";
    public static final int CONNECTION_TIMEOUT = 10000;
    public static final String EXTRA_AGENT_ACTIVE = "active";
    public static final String IMCLOUD_BASE_URL = "https://www.imcloud.com/";
    public static final String IMCLOUD_CONFIRM_DEVICE_URL = "https://www.imcloud.com/imenterprise/confirmdevice";
    private static final String IMCLOUD_UPDATE_DEVICE_URL = "https://www.imcloud.com/imenterprise/updatedevice";
    public static final String KEY_CLOUD_REGISTERED = "KEY_CLOUD_REGISTERED";
    protected static final String KEY_DEVICE_PASSWORD = "KEY_DEVICE_ID";
    public static final String KEY_OFFLINE = "KEY_OFFLINE";
    public static final int MESSAGE_NOTIFICATION = 1;
    private static final int MSG_ERROR = 101;
    public static final int MSG_SUCCESS = 0;
    private static final int MSG_TIMEOUT_EXPIRED = 100;
    private static final int OFFLINE_NOTIFICATION = 2;
    protected static final String PREFERENCES_OFFLINE = "it.kynetics.imwatch.imagent.offline";
    protected static final String PREFERENCES_PASSWORD = "it.kynetics.imwatch.imagent.pass";
    public static final String PREFERENCES_REGISTRATION = "it.kynetics.imwatch.imagent.registration";
    public static final int READ_TIMEOUT = 60000;
    private static final long RETRY_TIME = 3000;
    private static final int RETRY_VALUE = 3;
    private static final int TIMEOUT_MILLIS = 5000;
    private static PowerManager.WakeLock wakeLock;
    private volatile int currentApp;
    private String deviceId;
    private String devicePassword;
    private ExecutorService executorService;
    private ClientConnectionManager mConnectionManager;
    private OtherAppsService mService;
    private OtherAppsService.LocalBinder otherAppsbinder;
    public static final String TAG = ImAgentService.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private volatile ImAgentServiceState currentState = ImAgentServiceState.IDLE;
    private Map<ImAgentServiceState, List<UpdateApp>> apps = new HashMap();
    private Map<String, String> thirdPartsApps = new HashMap();
    private Map<String, UpdateServiceConnection> updateConnections = new HashMap();
    private MessageHandler messageHandler = new MessageHandler();
    private boolean offline = true;
    private boolean isImAgentInterrupted = false;
    private BroadcastReceiver mCallReceiver = new BroadcastReceiver() { // from class: it.kynetics.imwatch.imagent.ImAgentService.1
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            Log.d(ImAgentService.TAG, "Received " + intent.getAction());
            if (intent.getExtras() == null || !intent.hasExtra(CallStatusInterface.EXTRA_CALL_ONGOING)) {
                return;
            }
            boolean booleanExtra = intent.getBooleanExtra(CallStatusInterface.EXTRA_CALL_ONGOING, false);
            Log.d(ImAgentService.TAG, "Received with extra : " + booleanExtra);
            if (!ImAgentService.this.executorService.isShutdown() && booleanExtra) {
                ImAgentService.this.executorService.shutdownNow();
                if (ImAgentService.this.mConnectionManager != null) {
                    ImAgentService.this.mConnectionManager.shutdown();
                }
                ImAgentService.this.isImAgentInterrupted = true;
                Log.d(ImAgentService.TAG, "ImAgent interrupted: call broadcast received");
                return;
            }
            if (booleanExtra || !ImAgentService.this.isImAgentInterrupted) {
                return;
            }
            ImAgentService.this.isImAgentInterrupted = false;
            if (!ImAgentService.wakeLock.isHeld()) {
                ImAgentService.wakeLock.acquire();
                Log.d(ImAgentService.TAG, "Wake lock acquired!");
            }
            ImAgentService.this.executorService = Executors.newSingleThreadExecutor();
            ImAgentService.this.executorService.execute(new StartTask());
            Log.d(ImAgentService.TAG, "ImAgent restarted from call broadcast receiver");
        }
    };

    /* renamed from: it.kynetics.imwatch.imagent.ImAgentService$4, reason: invalid class name */
    static /* synthetic */ class AnonymousClass4 {
        static final /* synthetic */ int[] $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError = new int[UpdateDeviceError.values().length];

        static {
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.NEW_NON_BLOCKING_FIRMWARE.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.SUCCESS.ordinal()] = 2;
            } catch (NoSuchFieldError e2) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.DEVICE.ordinal()] = 3;
            } catch (NoSuchFieldError e3) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.FIRMWARE_MISSING_OR_INCORRECT.ordinal()] = 4;
            } catch (NoSuchFieldError e4) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.FIRMWARE_OLD.ordinal()] = 5;
            } catch (NoSuchFieldError e5) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.GENERAL.ordinal()] = 6;
            } catch (NoSuchFieldError e6) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.PASSWORD.ordinal()] = 7;
            } catch (NoSuchFieldError e7) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.TIME.ordinal()] = 8;
            } catch (NoSuchFieldError e8) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.WAITING_CONFIRMATION.ordinal()] = 9;
            } catch (NoSuchFieldError e9) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[UpdateDeviceError.NEW_TERMS.ordinal()] = 10;
            } catch (NoSuchFieldError e10) {
            }
            $SwitchMap$it$kynetics$imwatch$imagent$ImAgentServiceState = new int[ImAgentServiceState.values().length];
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$ImAgentServiceState[ImAgentServiceState.UPDATE.ordinal()] = 1;
            } catch (NoSuchFieldError e11) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$ImAgentServiceState[ImAgentServiceState.UNINSTALL_APK.ordinal()] = 2;
            } catch (NoSuchFieldError e12) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$ImAgentServiceState[ImAgentServiceState.IDLE.ordinal()] = 3;
            } catch (NoSuchFieldError e13) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$ImAgentServiceState[ImAgentServiceState.CONTACT_CLOUD.ordinal()] = 4;
            } catch (NoSuchFieldError e14) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$ImAgentServiceState[ImAgentServiceState.NOTIFY_OTHER_APPS.ordinal()] = 5;
            } catch (NoSuchFieldError e15) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$imagent$ImAgentServiceState[ImAgentServiceState.NTP_UPDATE.ordinal()] = 6;
            } catch (NoSuchFieldError e16) {
            }
        }
    }

    @SuppressLint({"HandlerLeak"})
    private class MessageHandler extends Handler {
        private MessageHandler() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message message) {
            if (message.arg1 != ImAgentService.this.currentApp || ImAgentService.this.currentState == ImAgentServiceState.IDLE || ImAgentService.this.currentState == ImAgentServiceState.CONTACT_CLOUD) {
                return;
            }
            String id = ((UpdateApp) ((List) ImAgentService.this.apps.get(ImAgentService.this.currentState)).get(ImAgentService.this.currentApp)).getId();
            UpdateServiceConnection updateServiceConnection = (UpdateServiceConnection) ImAgentService.this.updateConnections.get(id);
            if (updateServiceConnection != null) {
                try {
                    ImAgentService.this.unbindService(updateServiceConnection);
                } catch (Exception e) {
                }
            }
            ImAgentService.access$608(ImAgentService.this);
            if (message.what == 0) {
                Log.i(ImAgentService.TAG, "Action [" + ImAgentService.this.currentState + "] App [" + id + "]: Success.");
            } else if (message.what == ImAgentService.MSG_TIMEOUT_EXPIRED) {
                Log.e(ImAgentService.TAG, "Action [" + ImAgentService.this.currentState + "] App [" + id + "]: Timeout expired.");
            } else if (message.what == ImAgentService.MSG_ERROR) {
                Log.e(ImAgentService.TAG, "Action [" + ImAgentService.this.currentState + "] App [" + id + "]: Error.");
            }
            switch (ImAgentService.this.currentState) {
                case UPDATE:
                    ImAgentService.this.updateCurrentApp();
                    return;
                case UNINSTALL_APK:
                    ImAgentService.this.uninstallCurrentApp();
                    return;
                default:
                    throw new RuntimeException("State [" + ImAgentService.this.currentState + "] not handled");
            }
        }
    }

    private class StartTask implements Runnable {
        private StartTask() {
        }

        @Override // java.lang.Runnable
        public void run() {
            if (ImAgentService.this.currentState == ImAgentServiceState.IDLE) {
                ImAgentService.this.changeState();
            }
        }
    }

    static /* synthetic */ int access$608(ImAgentService imAgentService) {
        int i = imAgentService.currentApp;
        imAgentService.currentApp = i + 1;
        return i;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void changeState() {
        this.currentState = this.currentState.next();
        Log.i(TAG, "Current state [" + this.currentState + "]");
        this.currentApp = 0;
        doAction();
    }

    private void contactCloud() {
        sendStatusChangeBroadcast(true, 0);
        for (int i = 0; i < 3 && !Thread.interrupted(); i++) {
            Log.i(TAG, "Searching for imcloud updates at [https://www.imcloud.com/imenterprise/updatedevice]...");
            try {
                Thread.sleep(RETRY_TIME);
                this.apps = new HashMap();
                this.currentApp = 0;
                this.apps.put(ImAgentServiceState.UNINSTALL_APK, new ArrayList());
                this.apps.put(ImAgentServiceState.UPDATE, new ArrayList());
                boolean isConnected = ConnectionManager.isConnected(this);
                Log.i(TAG, "Connection retry = " + i);
                if (isConnected) {
                    String firmwareVersion = getFirmwareVersion();
                    if (this.deviceId == null || firmwareVersion == null) {
                        Log.e(TAG, "Something is null: DEVICEID: " + this.deviceId + " FW: " + firmwareVersion);
                    } else {
                        UpdateDeviceResponse parse = UpdateDeviceResponse.parse(sendJsonRequest(IMCLOUD_UPDATE_DEVICE_URL, new UpdateDeviceRequest(this.deviceId, this.devicePassword, firmwareVersion).toJSON()));
                        if (parse != null) {
                            sendStatusChangeBroadcast(true, 1);
                            UpdateDeviceError error = parse.getError();
                            NotificationManager notificationManager = (NotificationManager) getSystemService("notification");
                            Log.d(TAG, "Response received from imcloud [" + error.getMessage() + "]");
                            Notification notification = null;
                            Intent intent = null;
                            String str = null;
                            String str2 = null;
                            boolean z = false;
                            switch (AnonymousClass4.$SwitchMap$it$kynetics$imwatch$imagent$json$UpdateDeviceError[error.ordinal()]) {
                                case 1:
                                    z = true;
                                    str = getResources().getString(R.string.notification_title_new_firmware);
                                    str2 = getResources().getString(R.string.notification_text_new_firmware);
                                    notification = new Notification(R.drawable.ic_notif_new_fw_update, str, System.currentTimeMillis());
                                    intent = new Intent(this, (Class<?>) MessageActivity.class);
                                    intent.putExtra(MessageActivity.EXTRA_MESSAGE_CODE, 5);
                                case 2:
                                    if (!z) {
                                        notificationManager.cancel(1);
                                    }
                                    if (DEBUG) {
                                        Log.i(TAG, "Data received from i'm Cloud");
                                    }
                                    if (this.devicePassword == null || !this.devicePassword.equals(parse.getNewPassword())) {
                                        this.devicePassword = parse.getNewPassword();
                                        SharedPreferences.Editor edit = getSharedPreferences(PREFERENCES_PASSWORD, 0).edit();
                                        edit.putString(KEY_DEVICE_PASSWORD, this.devicePassword);
                                        edit.commit();
                                        Log.i(TAG, "device password saved");
                                    }
                                    PackageManager packageManager = getPackageManager();
                                    ArrayList arrayList = new ArrayList();
                                    for (UpdateApp updateApp : parse.getApps()) {
                                        int i2 = -1;
                                        Iterator<PackageInfo> it2 = packageManager.getInstalledPackages(0).iterator();
                                        while (true) {
                                            if (it2.hasNext()) {
                                                PackageInfo next = it2.next();
                                                if (updateApp.getId().equals(next.packageName)) {
                                                    i2 = next.versionCode;
                                                }
                                            }
                                        }
                                        if (updateApp.isInstalled()) {
                                            if (updateApp.getVersion() > i2) {
                                                arrayList.add(new InstallAppItem(updateApp.getId(), updateApp.getName(), updateApp.getVersion(), updateApp.getVersionName(), updateApp.isInstalled(), updateApp.getApk(), updateApp.getSizeInBytes()));
                                                this.apps.get(ImAgentServiceState.UPDATE).add(updateApp);
                                            }
                                            this.apps.get(ImAgentServiceState.UPDATE).add(updateApp);
                                        } else if (i2 > -1) {
                                            this.apps.get(ImAgentServiceState.UNINSTALL_APK).add(updateApp);
                                        }
                                    }
                                    this.apps.get(ImAgentServiceState.UPDATE).add(0, new UpdateApp("it.kynetics.imwatch.imarket", null, 0, null, true, false, false, null, new InstallAppRequest(arrayList).toJSON(), 0L));
                                    if (DEBUG) {
                                        Log.i(TAG, "[" + arrayList.size() + "] apps to download");
                                        break;
                                    }
                                    break;
                                case 3:
                                    str = getResources().getString(R.string.notification_title_update_error);
                                    str2 = getResources().getString(R.string.notification_text_update_error);
                                    notification = new Notification(R.drawable.ic_notif_register, str, System.currentTimeMillis());
                                    intent = new Intent(this, (Class<?>) MessageActivity.class);
                                    intent.putExtra(MessageActivity.EXTRA_MESSAGE_CODE, 1);
                                    break;
                                case 5:
                                    str = getResources().getString(R.string.notification_title_new_firmware);
                                    str2 = getResources().getString(R.string.notification_text_new_firmware);
                                    notification = new Notification(R.drawable.ic_notif_new_blocking_fw_update, str, System.currentTimeMillis());
                                    intent = new Intent(this, (Class<?>) MessageActivity.class);
                                    intent.putExtra(MessageActivity.EXTRA_MESSAGE_CODE, 0);
                                    break;
                                case MotionEventCompat.ACTION_HOVER_MOVE /* 7 */:
                                    str = getResources().getString(R.string.notification_title_update_error);
                                    str2 = getResources().getString(R.string.notification_text_update_error);
                                    notification = new Notification(R.drawable.ic_notif_register, str, System.currentTimeMillis());
                                    intent = new Intent(this, (Class<?>) MessageActivity.class);
                                    intent.putExtra(MessageActivity.EXTRA_MESSAGE_CODE, 2);
                                    break;
                                case MotionEventCompat.ACTION_HOVER_ENTER /* 9 */:
                                    if (getSharedPreferences(PREFERENCES_REGISTRATION, 0).getBoolean(CONFIRM_REGISTRATION, false)) {
                                        Executors.newSingleThreadExecutor().execute(new ConfirmExecutor(this, this.deviceId, firmwareVersion));
                                        break;
                                    } else {
                                        String userEmail = parse.getUserEmail();
                                        str = getResources().getString(R.string.notification_title_confirmation);
                                        str2 = getResources().getString(R.string.notification_text_confirmation);
                                        notification = new Notification(R.drawable.ic_notif_confirm, str, System.currentTimeMillis());
                                        intent = new Intent(this, (Class<?>) MessageActivity.class);
                                        intent.putExtra(MessageActivity.EXTRA_MESSAGE_CODE, 3);
                                        intent.putExtra(MessageActivity.EXTRA_DEVICE_ID, this.deviceId);
                                        intent.putExtra(MessageActivity.EXTRA_FIRMWARE, firmwareVersion);
                                        intent.putExtra(MessageActivity.EXTRA_USER_MAIL, userEmail);
                                        break;
                                    }
                                case MotionEventCompat.ACTION_HOVER_EXIT /* 10 */:
                                    str = getResources().getString(R.string.notification_title_new_terms);
                                    str2 = getResources().getString(R.string.notification_text_new_terms);
                                    notification = new Notification(R.drawable.ic_notif_termsandconditions, str, System.currentTimeMillis());
                                    intent = new Intent(this, (Class<?>) MessageActivity.class);
                                    intent.putExtra(MessageActivity.EXTRA_MESSAGE_CODE, 4);
                                    break;
                            }
                            if (notification != null) {
                                notification.setLatestEventInfo(this, str, str2, PendingIntent.getActivity(this, 0, intent, 268435456));
                                notificationManager.notify(1, notification);
                            }
                            this.offline = false;
                        } else {
                            this.offline = true;
                        }
                    }
                } else {
                    this.offline = true;
                }
            } catch (SocketException e) {
                Log.e(TAG, "imcloud service unreachable");
                this.offline = true;
            } catch (UnknownHostException e2) {
                Log.e(TAG, "imcloud service unreachable");
                this.offline = true;
            } catch (Exception e3) {
                Log.e(TAG, "Error contacting cloud", e3);
                this.offline = true;
            }
        }
        if (DEBUG) {
            Log.i(TAG, "[" + this.apps.get(ImAgentServiceState.UNINSTALL_APK).size() + "] apps to uninstall");
            Log.i(TAG, "[" + this.apps.get(ImAgentServiceState.UPDATE).size() + "] apps to update");
        }
        changeState();
        showOfflineNotification(this.offline);
    }

    private void doAction() {
        switch (this.currentState) {
            case UPDATE:
                updateCurrentApp();
                break;
            case UNINSTALL_APK:
                uninstallCurrentApp();
                break;
            case IDLE:
                this.executorService.shutdownNow();
                break;
            case CONTACT_CLOUD:
                contactCloud();
                break;
            case NOTIFY_OTHER_APPS:
                notifyOtherApps();
                break;
            case NTP_UPDATE:
                ntpUpdate();
                break;
        }
    }

    private String getFirmwareVersion() {
        String str = Build.VERSION.INCREMENTAL;
        int indexOf = str.indexOf(95);
        String substring = indexOf == -1 ? "0.0.0" : str.substring(0, indexOf);
        Log.d(TAG, "Full firmware version = " + str + ", reduced firmware version = " + substring);
        return substring;
    }

    private boolean isUpdatePermitted(Intent intent) {
        boolean z = false;
        if (intent.getExtras() != null && intent.hasExtra("startFromPanHelper")) {
            z = intent.getBooleanExtra("startFromPanHelper", false);
        }
        return getSharedPreferences(PREFERENCES_OFFLINE, 0).getBoolean(KEY_OFFLINE, true) || !z;
    }

    public static boolean isWatchAlreadyRegistered(Context context) {
        return !TextUtils.isEmpty(context.getSharedPreferences(PREFERENCES_PASSWORD, 0).getString(KEY_DEVICE_PASSWORD, null));
    }

    private void notifyIWSFailed(boolean z) {
        Intent intent = new Intent(IwsConstants.ACTION_IMAGENT_FAILED);
        intent.putExtra(IwsConstants.AGENT_FAILED_KEY, z);
        intent.setPackage("it.kynetics.imwatch.iws");
        sendBroadcast(intent);
    }

    private void notifyOtherApps() {
        ServiceConnection serviceConnection = new ServiceConnection() { // from class: it.kynetics.imwatch.imagent.ImAgentService.2
            @Override // android.content.ServiceConnection
            public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
                ImAgentService.this.otherAppsbinder = (OtherAppsService.LocalBinder) iBinder;
                ImAgentService.this.mService = ImAgentService.this.otherAppsbinder.getService();
                ImAgentService.this.mService.init(ImAgentService.this, ImAgentService.this.thirdPartsApps);
            }

            @Override // android.content.ServiceConnection
            public void onServiceDisconnected(ComponentName componentName) {
                Log.i(ImAgentService.TAG, "Service disconnected!");
            }
        };
        Log.i(TAG, "Binding OtherAppsService from imagent");
        Intent intent = new Intent(getApplicationContext(), (Class<?>) OtherAppsService.class);
        intent.setAction(ImAgentConstants.ACTION_FILTER_OTHERAPPS);
        bindService(intent, serviceConnection, 1);
        changeState();
    }

    private void ntpUpdate() {
        NtpRequest ntpRequest = new NtpRequest(this);
        if (ntpRequest.isAutoTimeEnabled()) {
            if (ntpRequest.getTime() != 0) {
                SystemClock.setCurrentTimeMillis(ntpRequest.getTime());
                if (DEBUG) {
                    Log.i(TAG, "NTP: Time setted");
                }
            } else if (DEBUG) {
                Log.d(TAG, "NTP: Error during the ntp request");
            }
        } else if (DEBUG) {
            Log.d(TAG, "NTP: Auto time is not enabled");
        }
        changeState();
    }

    private String sendJsonRequest(String str, String str2) throws Exception {
        DefaultHttpClient defaultHttpClient = new DefaultHttpClient();
        defaultHttpClient.getConnectionManager().getSchemeRegistry().register(new Scheme("https", new DummySSLSocketFactoryApache(), 443));
        HttpConnectionParams.setConnectionTimeout(defaultHttpClient.getParams(), 10000);
        HttpConnectionParams.setSoTimeout(defaultHttpClient.getParams(), READ_TIMEOUT);
        HttpPost httpPost = new HttpPost(str);
        StringEntity stringEntity = new StringEntity(str2);
        stringEntity.setContentEncoding(new BasicHeader("Content-Type", "application/json"));
        httpPost.setEntity(stringEntity);
        this.mConnectionManager = defaultHttpClient.getConnectionManager();
        HttpResponse execute = defaultHttpClient.execute(httpPost);
        if (Thread.interrupted()) {
            throw new InterruptedException();
        }
        if (execute != null) {
            return new BufferedReader(new InputStreamReader(execute.getEntity().getContent())).readLine();
        }
        return null;
    }

    private void sendStatusChangeBroadcast(boolean z, int i) {
        Intent intent = new Intent("android.intent.action.SYNC_STATE_CHANGED");
        intent.putExtra("active", z);
        intent.putExtra(ImAgentConstants.IMAGENT_STATUS_INT, i);
        sendBroadcast(intent);
    }

    private void showOfflineNotification(boolean z) {
        NotificationManager notificationManager = (NotificationManager) getSystemService("notification");
        if (z) {
            String string = getResources().getString(R.string.notification_title_offline);
            String string2 = getString(R.string.notification_text_offline);
            Notification notification = new Notification(R.drawable.ic_notif_offline, string, System.currentTimeMillis());
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("it.kynetics.imwatch.iws", "it.kynetics.imwatch.iws.activities.SyncStatusActivity"));
            intent.putExtra(KEY_CLOUD_REGISTERED, isWatchAlreadyRegistered(this));
            notification.setLatestEventInfo(this, string, string2, PendingIntent.getActivity(this, 0, intent, 134217728));
            notificationManager.notify(2, notification);
        } else {
            notificationManager.cancel(2);
        }
        notifyIWSFailed(z);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void uninstallCurrentApp() {
        if (this.apps.get(this.currentState).size() == this.currentApp) {
            Log.i(TAG, "Task [" + this.currentState + "] done");
            changeState();
            return;
        }
        try {
            AppInstaller.uninstall(getPackageManager(), this.apps.get(this.currentState).get(this.currentApp).getId(), new OnDeletedPackage() { // from class: it.kynetics.imwatch.imagent.ImAgentService.3
                @Override // it.kynetics.imwatch.imagent.installer.OnDeletedPackage
                public void packageDeleted(boolean z) {
                    Message message = new Message();
                    message.what = 0;
                    message.arg1 = ImAgentService.this.currentApp;
                    ImAgentService.this.messageHandler.sendMessage(message);
                    Intent intent = new Intent("it.kynetic.imwatch.launcher.DELETE_APP");
                    intent.putExtra("package", ((UpdateApp) ((List) ImAgentService.this.apps.get(ImAgentService.this.currentState)).get(ImAgentService.this.currentApp)).getId());
                    ImAgentService.this.sendBroadcast(intent);
                }
            });
        } catch (Exception e) {
            Message message = new Message();
            message.what = MSG_ERROR;
            message.arg1 = this.currentApp;
            this.messageHandler.sendMessage(message);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code restructure failed: missing block: B:24:0x0035, code lost:
    
        r4 = new android.os.Message();
        r4.what = it.kynetics.imwatch.imagent.ImAgentService.MSG_ERROR;
        r4.arg1 = r10.currentApp;
        r10.messageHandler.sendMessage(r4);
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public void updateCurrentApp() {
        /*
            Method dump skipped, instructions count: 358
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: it.kynetics.imwatch.imagent.ImAgentService.updateCurrentApp():void");
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "Service created.");
        wakeLock = ((PowerManager) getSystemService("power")).newWakeLock(1, TAG);
    }

    @Override // android.app.Service
    public void onDestroy() {
        super.onDestroy();
        for (UpdateServiceConnection updateServiceConnection : this.updateConnections.values()) {
            if (updateServiceConnection != null) {
                try {
                    unbindService(updateServiceConnection);
                } catch (Exception e) {
                }
            }
        }
    }

    @Override // android.app.Service
    public void onStart(Intent intent, int i) {
        boolean z = false;
        if (DEBUG) {
            Log.d(TAG, "Service started.");
        }
        if (!wakeLock.isHeld()) {
            wakeLock.acquire();
            Log.d(TAG, "Wake lock acquired!");
        }
        super.onStart(intent, i);
        this.isImAgentInterrupted = false;
        this.executorService = Executors.newSingleThreadExecutor();
        Intent registerReceiver = registerReceiver(this.mCallReceiver, new IntentFilter(CallStatusInterface.ACTION_CALL_STATUS_CHANGED));
        if (registerReceiver != null && registerReceiver.getBooleanExtra(CallStatusInterface.EXTRA_CALL_ONGOING, false)) {
            z = true;
        }
        if (z) {
            this.isImAgentInterrupted = true;
            this.currentState = ImAgentServiceState.NOTIFY_OTHER_APPS;
            changeState();
            return;
        }
        this.deviceId = null;
        this.devicePassword = null;
        if (this.currentState == ImAgentServiceState.IDLE && isUpdatePermitted(intent)) {
            try {
                this.deviceId = Settings.Secure.getString(getContentResolver(), "android_id");
                this.devicePassword = getSharedPreferences(PREFERENCES_PASSWORD, 0).getString(KEY_DEVICE_PASSWORD, null);
                Log.i(TAG, "Device id [" + this.deviceId + "]");
            } catch (Exception e) {
                Log.e(TAG, "Error", e);
            }
            this.executorService.execute(new StartTask());
        }
    }

    public void releaseWakeLock() {
        if (wakeLock.isHeld()) {
            wakeLock.release();
            Log.d(TAG, "Wake lock released!");
        }
    }
}
