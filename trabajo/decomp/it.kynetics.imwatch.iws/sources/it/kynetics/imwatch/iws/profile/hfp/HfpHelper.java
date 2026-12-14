package it.kynetics.imwatch.iws.profile.hfp;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.media.AsyncPlayer;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Parcelable;
import android.os.PowerManager;
import android.os.RemoteException;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.provider.CallLog;
import android.text.TextUtils;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.HFRM;
import com.stonestreetone.bluetopiapm.ServerNotReachableException;
import it.imwatch.call.CallStatusInterface;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.common.util.DevicePropertiesHelper;
import it.imwatch.common.util.PhoneNumberHelpers;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.IwsConstants;
import it.kynetics.imwatch.iws.IwsHfpCallback;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.Status;
import it.kynetics.imwatch.iws.activities.CallActivity;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.profile.AbstractProfileHelper;
import it.kynetics.imwatch.iws.utils.BluetoothNotificationUtil;
import it.kynetics.imwatch.iws.utils.BluetoothProfileInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.GraphicError;
import it.kynetics.imwatch.util.CallerInfo;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/* loaded from: classes.dex */
public final class HfpHelper extends AbstractProfileHelper<HFRM.ConnectionStatus> {
    private static final String ACTION_CALL_FINISHED = "it.kynetics.imwatch.music.musicservicecommand.call_finished";
    private static final String ACTION_CALL_INCOMING = "it.kynetics.imwatch.music.musicservicecommand.incoming_call";
    private static final boolean AS_CONTROLLER = true;
    private static final String CALLSETUP_STRING = "CALLSETUP";
    private static final int CALLSETUP_VALUE_INCOMING_CALL_PROCESS = 1;
    private static final int CALLSETUP_VALUE_NOT_IN_CALLSETUP = 0;
    private static final int CALLSETUP_VALUE_OUTGOING_CALL_NOTIFYING_REMOTE = 3;
    private static final int CALLSETUP_VALUE_OUTGOING_CALL_SETUP = 2;
    public static final int CALL_ERROR_CODE = -1000;
    private static final long CALL_FINISH_TIMEOUT = 5000;
    private static final int CALL_NOTIFICATION_ID = 1;
    private static final String CALL_STRING = "CALL";
    private static final int CALL_VALUE_IN_CALL = 1;
    private static final int CALL_VALUE_NOT_IN_CALL = 0;
    private static final String EXTRA_CALLDIRECTION = "callDirection";
    private static final String EXTRA_MISSED = "missed";
    private static final String EXTRA_PHONENUMBER = "phoneNumber";
    private AsyncPlayer mAsyncPlayer;
    private final AudioManager mAudioManager;
    private final AtomicLong mCallAbsStartTime;
    private final AtomicLong mCallStartTime;
    private final Map<Integer, IwsHfpCallback> mCallbacks;
    private final AtomicReference<Bundle> mCurrentCallInfo;
    private final AtomicReference<HFRM.DisconnectedReason> mDisconnectionStatus;
    private final PowerManager.WakeLock mFullWakeLock;
    private AtomicBoolean mGotCallerID;
    private final HFRM.HandsFreeServerManager mHfrManager;
    private long mLastCallDuration;
    private final PowerManager.WakeLock mPartialWakeLock;
    private Status mStatus;
    private final Object mStatusLock;
    private static final String TAG = HfpHelper.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    /* renamed from: it.kynetics.imwatch.iws.profile.hfp.HfpHelper$1, reason: invalid class name */
    static /* synthetic */ class AnonymousClass1 {
        static final /* synthetic */ int[] $SwitchMap$com$stonestreetone$bluetopiapm$HFRM$DisconnectedReason = new int[HFRM.DisconnectedReason.values().length];

        static {
            try {
                $SwitchMap$com$stonestreetone$bluetopiapm$HFRM$DisconnectedReason[HFRM.DisconnectedReason.SUCCESS.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
            try {
                $SwitchMap$com$stonestreetone$bluetopiapm$HFRM$DisconnectedReason[HFRM.DisconnectedReason.SERVICE_LEVEL_CONNECTION_ERROR.ordinal()] = 2;
            } catch (NoSuchFieldError e2) {
            }
            $SwitchMap$it$kynetics$imwatch$iws$Status = new int[Status.values().length];
            try {
                $SwitchMap$it$kynetics$imwatch$iws$Status[Status.FINISHED.ordinal()] = 1;
            } catch (NoSuchFieldError e3) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$Status[Status.UNKNOWN.ordinal()] = 2;
            } catch (NoSuchFieldError e4) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$Status[Status.DIALING.ordinal()] = HfpHelper.CALLSETUP_VALUE_OUTGOING_CALL_NOTIFYING_REMOTE;
            } catch (NoSuchFieldError e5) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$Status[Status.NOTIFYING_REMOTE.ordinal()] = 4;
            } catch (NoSuchFieldError e6) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$Status[Status.IN_CALL.ordinal()] = 5;
            } catch (NoSuchFieldError e7) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$Status[Status.INCOMING_CALL.ordinal()] = 6;
            } catch (NoSuchFieldError e8) {
            }
        }
    }

    private class HfpEventCallback extends HfpEventCallbackAdapter {
        private HfpEventCallback() {
        }

        /* synthetic */ HfpEventCallback(HfpHelper hfpHelper, AnonymousClass1 anonymousClass1) {
            this();
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void audioConnectedEvent(BluetoothAddress bluetoothAddress) {
            super.audioConnectedEvent(bluetoothAddress);
            HfpHelper.this.handleAudioConnectedEvent(bluetoothAddress);
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void callLineIdentificationNotificationIndicationEvent(BluetoothAddress bluetoothAddress, String str) {
            super.callLineIdentificationNotificationIndicationEvent(bluetoothAddress, str);
            HfpHelper.this.handleCallLineIdNotificationEvent(str);
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void connectedEvent(BluetoothAddress bluetoothAddress) {
            super.connectedEvent(bluetoothAddress);
            HfpHelper.this.connectedEvent(bluetoothAddress);
            HfpHelper.this.mCallAbsStartTime.set(0L);
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void connectionStatusEvent(BluetoothAddress bluetoothAddress, HFRM.ConnectionStatus connectionStatus) {
            super.connectionStatusEvent(bluetoothAddress, connectionStatus);
            HfpHelper.this.handleConnectionStatusEvent(bluetoothAddress, connectionStatus);
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void controlIndicatorStatusIndicationEvent(BluetoothAddress bluetoothAddress, String str, int i, int i2, int i3) {
            super.controlIndicatorStatusIndicationEvent(bluetoothAddress, str, i, i2, i3);
            HfpHelper.this.handleControlIndicatorStatusIndicationEvent(str, i);
            HfpHelper.this.sendExternalBroadcast(str, i);
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void controlIndicatorStatusIndicationEvent(BluetoothAddress bluetoothAddress, String str, boolean z) {
            super.controlIndicatorStatusIndicationEvent(bluetoothAddress, str, z);
            HfpHelper.this.handleControlIndicatorStatusIndicationEvent(str, z ? 1 : 0);
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void currentCallsListConfirmationEvent(BluetoothAddress bluetoothAddress, HFRM.CurrentCallListEntry currentCallListEntry) {
            super.currentCallsListConfirmationEvent(bluetoothAddress, currentCallListEntry);
            if (HfpHelper.this.mGotCallerID.get()) {
                if (HfpHelper.VERBOSE) {
                    Log.v(HfpHelper.TAG, "Ignoring this currentCallsListConfirmationEvent");
                }
            } else {
                HfpHelper.this.mGotCallerID.set(HfpHelper.AS_CONTROLLER);
                HfpHelper.this.startCallActivity(currentCallListEntry.getPhoneNumber(), currentCallListEntry.getCallDirection().name());
            }
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void disconnectedEvent(BluetoothAddress bluetoothAddress, HFRM.DisconnectedReason disconnectedReason) {
            synchronized (HfpHelper.this.mStatusLock) {
                if (HfpHelper.this.isCalling()) {
                    HfpHelper.this.hangUpCall();
                }
            }
            super.disconnectedEvent(bluetoothAddress, disconnectedReason);
            HfpHelper.this.handleDisconnectedEvent(bluetoothAddress, disconnectedReason);
        }

        @Override // it.kynetics.imwatch.iws.profile.hfp.HfpEventCallbackAdapter
        public void serviceLevelConnectionEstablishedEvent(BluetoothAddress bluetoothAddress, EnumSet<HFRM.AudioGatewayServerManager.SupportedFeatures> enumSet, EnumSet<HFRM.AudioGatewayServerManager.MultipartyFeatures> enumSet2) {
            super.serviceLevelConnectionEstablishedEvent(bluetoothAddress, enumSet, enumSet2);
            HfpHelper.this.handleServiceLevelConnectionEstablishedEvent(bluetoothAddress, enumSet);
        }
    }

    public HfpHelper(ImWatchService imWatchService) throws ServerNotReachableException {
        super(imWatchService, BluetoothProfileType.CALLS);
        this.mDisconnectionStatus = new AtomicReference<>();
        this.mCurrentCallInfo = new AtomicReference<>();
        this.mCallStartTime = new AtomicLong();
        this.mCallAbsStartTime = new AtomicLong();
        this.mStatus = Status.FINISHED;
        this.mStatusLock = new Object();
        this.mCallbacks = new ConcurrentHashMap();
        this.mLastCallDuration = 0L;
        this.mGotCallerID = new AtomicBoolean(false);
        if (DEBUG) {
            Log.i(TAG, "Initializing HfpHelper...");
        }
        this.mHfrManager = new HFRM.HandsFreeServerManager(AS_CONTROLLER, new HfpEventCallback(this, null));
        this.mAudioManager = (AudioManager) imWatchService.getSystemService("audio");
        PowerManager powerManager = (PowerManager) imWatchService.getSystemService("power");
        this.mFullWakeLock = powerManager.newWakeLock(268435482, TAG + "_callSetupWakeLock");
        this.mFullWakeLock.setReferenceCounted(false);
        this.mPartialWakeLock = powerManager.newWakeLock(1, TAG + "_callWakeLock");
    }

    private void addAnsweredCallToLog(Bundle bundle) {
        CallerInfo callerInfo;
        if (DEBUG) {
            Log.i(TAG, "Adding answered call to call log...");
        }
        if (bundle == null || bundle.isEmpty()) {
            Log.w(TAG, "The current call won't be logged because we haven't got any info on it.");
            return;
        }
        String string = bundle.getString(EXTRA_PHONENUMBER);
        int androidCallType = getAndroidCallType(bundle.getString(EXTRA_CALLDIRECTION));
        if (string == null || string.length() <= 0) {
            Log.w(TAG, "The current missed call won't be logged because we haven't got the caller's phone number.");
            return;
        }
        synchronized (this.mImWatchSvcLock) {
            callerInfo = CallerInfo.getCallerInfo(this.mImWatchSvc, string);
        }
        String str = callerInfo.name;
        int i = callerInfo.numberType;
        String str2 = callerInfo.numberLabel;
        if (DEBUG) {
            Log.d(TAG, "Call info:\n\t> number: " + string + "\n\t> timestamp: " + SimpleDateFormat.getDateTimeInstance().format(new Date(this.mCallAbsStartTime.get())) + "\n\t> type: " + androidCallType + "\n\t> ack'd: false\n\t> cachedName: " + str + "\n\t> cachedNumType: " + i + "\n\t> cachedNumLabel: " + str2);
        }
        synchronized (this.mImWatchSvcLock) {
            addCallToLog(this.mImWatchSvc, string, this.mCallAbsStartTime.get(), this.mLastCallDuration, androidCallType, false, str, i, str2);
        }
    }

    private static void addCallToLog(Context context, String str, long j, long j2, int i, boolean z, String str2, int i2, String str3) {
        if (context == null) {
            throw new NullPointerException("The provided Context must be non-null.");
        }
        ContentResolver contentResolver = context.getContentResolver();
        if (str == null) {
            throw new IllegalArgumentException("The number must not be null.");
        }
        if (j < 0) {
            j = System.currentTimeMillis();
        }
        if (j2 < 0) {
            j2 = 0;
        }
        if (i != 1 && i != 2 && i != CALLSETUP_VALUE_OUTGOING_CALL_NOTIFYING_REMOTE) {
            i = 1;
        }
        ContentValues contentValues = new ContentValues();
        contentValues.put("number", str);
        contentValues.put("date", Long.valueOf(j));
        contentValues.put("duration", Long.valueOf(j2));
        contentValues.put("type", Integer.valueOf(i));
        contentValues.put("new", Integer.valueOf(!z ? 1 : 0));
        contentValues.put("name", str2);
        contentValues.put("numbertype", Integer.valueOf(i2));
        contentValues.put("numberlabel", str3);
        contentResolver.insert(CallLog.Calls.CONTENT_URI, contentValues);
    }

    private void addMissedCallToLog(Bundle bundle) {
        CallerInfo callerInfo;
        if (DEBUG) {
            Log.i(TAG, "Adding missed call to call log...");
        }
        if (bundle == null || bundle.isEmpty()) {
            Log.i(TAG, "The current missed call won't be logged because we haven't got any info on it.");
            return;
        }
        String string = bundle.getString(EXTRA_PHONENUMBER);
        if (string == null || string.length() <= 0) {
            Log.w(TAG, "The current missed call won't be logged because we haven't got the caller's phone number.");
            return;
        }
        synchronized (this.mImWatchSvcLock) {
            callerInfo = CallerInfo.getCallerInfo(this.mImWatchSvc, string);
        }
        String str = callerInfo.name;
        int i = callerInfo.numberType;
        String str2 = callerInfo.numberLabel;
        if (DEBUG) {
            Log.d(TAG, "Call info:\n\t> number: " + string + "\n\t> timestamp: " + SimpleDateFormat.getDateTimeInstance().format(new Date(this.mCallAbsStartTime.get())) + "\n\t> type: " + CALLSETUP_VALUE_OUTGOING_CALL_NOTIFYING_REMOTE + "\n\t> ack'd: false\n\t> cachedName: " + str + "\n\t> cachedNumType: " + i + "\n\t> cachedNumLabel: " + str2);
        }
        synchronized (this.mImWatchSvcLock) {
            addCallToLog(this.mImWatchSvc, string, this.mCallAbsStartTime.get(), 0L, CALLSETUP_VALUE_OUTGOING_CALL_NOTIFYING_REMOTE, false, str, i, str2);
        }
    }

    private void changeState(Status status) {
        if (DEBUG) {
            Log.i(TAG, "Changing from [" + this.mStatus.toString() + "] to [" + status.toString() + "]");
        }
        this.mStatus = status;
        if (status == Status.FINISHED) {
            this.mGotCallerID.set(false);
        }
        for (IwsHfpCallback iwsHfpCallback : this.mCallbacks.values()) {
            try {
                if (status == Status.IN_CALL) {
                    iwsHfpCallback.onStatusChange(Status.IN_CALL);
                } else if (status == Status.NOTIFYING_REMOTE) {
                    iwsHfpCallback.onStatusChange(Status.NOTIFYING_REMOTE);
                } else if (status == Status.FINISHED) {
                    iwsHfpCallback.onStatusChange(Status.FINISHED);
                }
            } catch (RemoteException e) {
                Log.w(TAG, "Error notifying a callback interface of 'not in call setup' status change.", e);
            }
        }
    }

    private static int getAndroidCallType(String str) {
        try {
            return HFRM.CallDirection.valueOf(str) == HFRM.CallDirection.MOBILE_ORIGINATED ? 2 : 1;
        } catch (Exception e) {
            if (!DEBUG) {
                return 2;
            }
            Log.d(TAG, "Error when parsing a call direction string: " + str, e);
            return 2;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleAudioConnectedEvent(BluetoothAddress bluetoothAddress) {
        if (PreferenceManager.getDefaultSharedPreferences(this.mImWatchSvc).getBoolean(this.mImWatchSvc.getString(R.string.call_voice_enabled), DevicePropertiesHelper.isCallVoiceAvailable())) {
            return;
        }
        this.mHfrManager.releaseSCOAudioConnection(bluetoothAddress);
    }

    private void handleCallInCallEvent() {
        stopRingtone();
        synchronized (this.mStatusLock) {
            manageWakeLock(Status.IN_CALL);
            changeState(Status.IN_CALL);
            manageAudio();
            this.mCallStartTime.set(SystemClock.uptimeMillis());
        }
        this.mCallAbsStartTime.set(System.currentTimeMillis());
        Intent intent = new Intent(CallStatusInterface.ACTION_CALL_STATUS_CHANGED);
        intent.putExtra(CallStatusInterface.EXTRA_CALL_ONGOING, AS_CONTROLLER);
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc.sendStickyBroadcast(intent);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleCallLineIdNotificationEvent(String str) {
        if (this.mGotCallerID.get()) {
            if (VERBOSE) {
                Log.v(TAG, "Ignoring this CallLineIdNotificationEvent");
            }
        } else if (str != null && TextUtils.isGraphic(str)) {
            this.mGotCallerID.set(AS_CONTROLLER);
            startCallActivity(str, HFRM.CallDirection.MOBILE_TERMINATED.name());
        } else if (VERBOSE) {
            Log.w(TAG, "Ignoring this CallLineIdNotificationEvent because it doesn't have a phone number!");
        }
    }

    private void handleCallNotInCallEvent() {
        boolean isHfpInCall;
        synchronized (this.mImWatchSvcLock) {
            BluetoothNotificationUtil.cancelNotification(this.mImWatchSvc, 1);
        }
        synchronized (this.mStatusLock) {
            isHfpInCall = isHfpInCall();
        }
        if (this.mCallAbsStartTime.get() <= 0) {
            Log.i(TAG, "HFP call NOT ACTIVE. No info on if we were in-call before (no call start time)");
            this.mCurrentCallInfo.set(null);
            return;
        }
        this.mLastCallDuration = System.currentTimeMillis() - this.mCallAbsStartTime.get();
        Log.i(TAG, "HFP call ENDED." + (DEBUG ? " Duration (ms): " + this.mLastCallDuration : ""));
        this.mLastCallDuration /= 1000;
        if (isHfpInCall) {
            Intent intent = new Intent(ACTION_CALL_FINISHED);
            intent.putExtra(EXTRA_MISSED, false);
            Bundle bundle = this.mCurrentCallInfo.get();
            if (bundle != null) {
                Log.d(TAG, "No call info available!");
                if (bundle.getString(EXTRA_PHONENUMBER) != null) {
                    intent.putExtra(EXTRA_PHONENUMBER, bundle.getString(EXTRA_PHONENUMBER));
                }
                if (bundle.getString(EXTRA_CALLDIRECTION) != null) {
                    intent.putExtra(EXTRA_CALLDIRECTION, bundle.getString(EXTRA_CALLDIRECTION));
                }
            }
            addAnsweredCallToLog(bundle);
            synchronized (this.mImWatchSvcLock) {
                this.mImWatchSvc.sendBroadcast(intent);
            }
            synchronized (this.mImWatchSvcLock) {
                if (DEBUG) {
                    Log.d(TAG, "Unsuspending the PBA sync (if any)");
                }
                this.mImWatchSvc.getPbaHelper().setPbaThreadSuspended(false);
            }
            Intent intent2 = new Intent(CallStatusInterface.ACTION_CALL_STATUS_CHANGED);
            intent2.putExtra(CallStatusInterface.EXTRA_CALL_ONGOING, false);
            synchronized (this.mImWatchSvcLock) {
                this.mImWatchSvc.sendStickyBroadcast(intent2);
            }
        }
        synchronized (this.mStatusLock) {
            manageWakeLock(Status.FINISHED);
            changeState(Status.FINISHED);
            manageAudio();
        }
        this.mCurrentCallInfo.set(null);
    }

    private void handleCallSetupIncomingCall() {
        Log.i(TAG, "Incoming call setup started.");
        synchronized (this.mStatusLock) {
            manageWakeLock(Status.INCOMING_CALL);
            changeState(Status.INCOMING_CALL);
            manageAudio();
        }
        if (DEBUG) {
            Log.i(TAG, "Trying to query current call...");
        }
        try {
            this.mHfrManager.queryRemoteCurrentCallsList(getConnectedAddress());
        } catch (IwsException e) {
            synchronized (this.mImWatchSvcLock) {
                GraphicError.showErrorToast(this.mImWatchSvc, e);
                Log.w(TAG, "Error querying the remote current calls list.", e);
            }
        }
        this.mCallAbsStartTime.set(System.currentTimeMillis());
        synchronized (this.mImWatchSvcLock) {
            BluetoothNotificationUtil.showNotification(this.mImWatchSvc, BluetoothNotificationUtil.IwsNotificationStatus.CALL_ON, this.mImWatchSvc.getString(R.string.current_call), 1);
        }
        playRingtone();
    }

    private void handleCallSetupNotInCallSetup() {
        Log.i(TAG, "Call setup 'not in call setup' handling started.");
        if (!isHfpInCall()) {
            Intent intent = new Intent(ACTION_CALL_FINISHED);
            boolean z = false;
            Bundle bundle = this.mCurrentCallInfo.get();
            if (bundle != null) {
                z = HFRM.CallDirection.MOBILE_TERMINATED.name().equals(bundle.getString(EXTRA_CALLDIRECTION));
                if (bundle.getString(EXTRA_PHONENUMBER) != null) {
                    intent.putExtra(EXTRA_PHONENUMBER, bundle.getString(EXTRA_PHONENUMBER));
                }
                if (bundle.getString(EXTRA_CALLDIRECTION) != null) {
                    intent.putExtra(EXTRA_CALLDIRECTION, bundle.getString(EXTRA_CALLDIRECTION));
                }
            } else {
                Log.w(TAG, "We haven't got any info about the call that's just ended");
            }
            if (this.mStatus != Status.FINISHED && this.mStatus != Status.IN_CALL) {
                Log.i(TAG, "Call has ended without the " + (z ? "user" : "callee") + " answering.");
                if (z) {
                    addMissedCallToLog(bundle);
                } else {
                    addAnsweredCallToLog(bundle);
                }
                intent.putExtra(EXTRA_MISSED, z);
                synchronized (this.mImWatchSvcLock) {
                    this.mImWatchSvc.sendBroadcast(intent);
                }
            }
            this.mCurrentCallInfo.set(null);
            synchronized (this.mImWatchSvcLock) {
                BluetoothNotificationUtil.cancelNotification(this.mImWatchSvc, 1);
            }
        }
        synchronized (this.mStatusLock) {
            if (this.mStatus != Status.IN_CALL) {
                manageWakeLock(Status.FINISHED);
                changeState(Status.FINISHED);
                manageAudio();
            }
        }
        stopRingtone();
    }

    private void handleCallSetupOutgoingAlertingRemote() {
        Log.i(TAG, "Outgoing call status changed: alerting remote party.");
        synchronized (this.mStatusLock) {
            changeState(Status.NOTIFYING_REMOTE);
            manageAudio();
        }
    }

    private void handleCallSetupOutgoingCallSetup() {
        synchronized (this.mStatusLock) {
            manageWakeLock(Status.DIALING);
            changeState(Status.DIALING);
            manageAudio();
        }
        this.mCallAbsStartTime.set(System.currentTimeMillis());
        if (DEBUG) {
            Log.i(TAG, "Trying to query current call...");
        }
        try {
            this.mHfrManager.queryRemoteCurrentCallsList(getConnectedAddress());
        } catch (IwsException e) {
            synchronized (this.mImWatchSvcLock) {
                GraphicError.showErrorToast(this.mImWatchSvc, e);
                Log.w(TAG, "Error querying the remote current calls list.", e);
            }
        }
        synchronized (this.mImWatchSvcLock) {
            BluetoothNotificationUtil.showNotification(this.mImWatchSvc, BluetoothNotificationUtil.IwsNotificationStatus.CALL_ON, this.mImWatchSvc.getString(R.string.current_call), 1);
        }
        startCallActivity(null, null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleControlIndicatorStatusIndicationEvent(String str, int i) {
        boolean isHfpInCall;
        if (!CALLSETUP_STRING.equals(str)) {
            if (CALL_STRING.equals(str)) {
                handleHfpCallEvent(i);
                return;
            } else {
                if (VERBOSE) {
                    Log.v(TAG, "Ignoring HFP event: " + str);
                    return;
                }
                return;
            }
        }
        if (this.mStatus == Status.FINISHED && i == 0) {
            return;
        }
        synchronized (this.mStatusLock) {
            isHfpInCall = isHfpInCall();
        }
        if (!isHfpInCall || i == 0) {
            handleHfpCallSetupEvent(i);
        } else {
            Log.i(TAG, "Ignoring CALL_SETUP " + i + " event because we're in-call");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleDisconnectedEvent(BluetoothAddress bluetoothAddress, HFRM.DisconnectedReason disconnectedReason) {
        if (DEBUG) {
            Log.i(TAG, "HFP disconnection event received. Reason: " + disconnectedReason.name());
        }
        synchronized (this.mImWatchSvcLock) {
            BluetoothNotificationUtil.cancelNotification(this.mImWatchSvc, 1);
        }
        Intent intent = new Intent(CallStatusInterface.ACTION_CALL_STATUS_CHANGED);
        intent.putExtra(CallStatusInterface.EXTRA_CALL_ONGOING, false);
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc.sendStickyBroadcast(intent);
        }
        synchronized (this.mStatusLock) {
            manageWakeLock(Status.FINISHED);
            changeState(Status.FINISHED);
            manageAudio();
        }
        this.mCurrentCallInfo.set(null);
        this.mDisconnectionStatus.set(disconnectedReason);
        super.disconnectedEvent(bluetoothAddress, this);
    }

    private void handleHfpCallEvent(int i) {
        switch (i) {
            case 0:
                handleCallNotInCallEvent();
                return;
            case 1:
                handleCallInCallEvent();
                return;
            default:
                throw new IndexOutOfBoundsException("The Call status " + i + " is not valid!");
        }
    }

    private void handleHfpCallSetupEvent(int i) {
        switch (i) {
            case 0:
                handleCallSetupNotInCallSetup();
                return;
            case 1:
                handleCallSetupIncomingCall();
                return;
            case 2:
                handleCallSetupOutgoingCallSetup();
                return;
            case CALLSETUP_VALUE_OUTGOING_CALL_NOTIFYING_REMOTE /* 3 */:
                handleCallSetupOutgoingAlertingRemote();
                return;
            default:
                throw new IndexOutOfBoundsException("The Call Setup status " + i + " is not valid!");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleServiceLevelConnectionEstablishedEvent(BluetoothAddress bluetoothAddress, EnumSet<HFRM.AudioGatewayServerManager.SupportedFeatures> enumSet) {
        int enableRemoteCallLineIdentificationNotification = this.mHfrManager.enableRemoteCallLineIdentificationNotification(bluetoothAddress, AS_CONTROLLER);
        if (enableRemoteCallLineIdentificationNotification != 0) {
            Log.w(TAG, "Cannot enable Remote Call Line Identification Notifications. Error: " + enableRemoteCallLineIdentificationNotification);
        }
        if (enumSet.contains(HFRM.AudioGatewayServerManager.SupportedFeatures.SOUND_ENHANCEMENT)) {
            if (DEBUG) {
                Log.d(TAG, "Phone supports echo cancellation, disabling it");
            }
            int disableRemoteEchoCancellationNoiseReduction = this.mHfrManager.disableRemoteEchoCancellationNoiseReduction(bluetoothAddress);
            if (disableRemoteEchoCancellationNoiseReduction != 0) {
                synchronized (this.mImWatchSvcLock) {
                    GraphicError.showErrorToast(this.mImWatchSvc, new IwsCodedException(disableRemoteEchoCancellationNoiseReduction, this.mImWatchSvc.getString(R.string.err_failed_to_disable_echo_cancellation)));
                }
                Log.w(TAG, "Error disabling phone's echo cancellation. Return code: " + disableRemoteEchoCancellationNoiseReduction);
            }
        }
    }

    private void manageAudio() {
        boolean z;
        switch (AnonymousClass1.$SwitchMap$it$kynetics$imwatch$iws$Status[this.mStatus.ordinal()]) {
            case CALLSETUP_VALUE_OUTGOING_CALL_NOTIFYING_REMOTE /* 3 */:
                z = AS_CONTROLLER;
                break;
            case 4:
                z = AS_CONTROLLER;
                break;
            case 5:
                z = AS_CONTROLLER;
                break;
            default:
                z = false;
                break;
        }
        if (DEBUG) {
            Log.d(TAG, "Turning Bluetooth SCO audio " + (z ? "on" : "off"));
        }
        this.mAudioManager.setBluetoothScoOn(z);
        if (z) {
            this.mAudioManager.setMicrophoneMute(false);
        }
    }

    private void manageWakeLock(Status status) {
        switch (AnonymousClass1.$SwitchMap$it$kynetics$imwatch$iws$Status[status.ordinal()]) {
            case 1:
                if (this.mFullWakeLock.isHeld()) {
                    this.mFullWakeLock.release();
                }
                if (this.mPartialWakeLock.isHeld()) {
                    this.mPartialWakeLock.release();
                }
                if (isCalling()) {
                    this.mFullWakeLock.acquire(CALL_FINISH_TIMEOUT);
                    break;
                }
                break;
            case CALLSETUP_VALUE_OUTGOING_CALL_NOTIFYING_REMOTE /* 3 */:
                if (!this.mFullWakeLock.isHeld()) {
                    this.mFullWakeLock.acquire();
                }
                if (this.mPartialWakeLock.isHeld()) {
                    this.mPartialWakeLock.release();
                    break;
                }
                break;
            case 5:
                if (this.mFullWakeLock.isHeld()) {
                    this.mFullWakeLock.release();
                }
                if (!this.mPartialWakeLock.isHeld()) {
                    this.mPartialWakeLock.acquire();
                    break;
                }
                break;
            case 6:
                if (!this.mFullWakeLock.isHeld()) {
                    this.mFullWakeLock.acquire();
                }
                if (this.mPartialWakeLock.isHeld()) {
                    this.mPartialWakeLock.release();
                    break;
                }
                break;
        }
    }

    private boolean playRingtone() {
        Uri actualDefaultRingtoneUri;
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc.sendBroadcast(new Intent(ACTION_CALL_INCOMING));
        }
        if (this.mAsyncPlayer == null) {
            this.mAsyncPlayer = new AsyncPlayer(TAG);
        }
        synchronized (this.mImWatchSvcLock) {
            actualDefaultRingtoneUri = RingtoneManager.getActualDefaultRingtoneUri(this.mImWatchSvc, 1);
        }
        if (actualDefaultRingtoneUri == null) {
            if (DEBUG) {
                Log.d(TAG, "Could not play ringtone");
            }
            return false;
        }
        if (DEBUG) {
            Log.d(TAG, "Starting to play ringtone");
        }
        long clearCallingIdentity = Binder.clearCallingIdentity();
        try {
            synchronized (this.mImWatchSvcLock) {
                this.mAsyncPlayer.play(this.mImWatchSvc, actualDefaultRingtoneUri, AS_CONTROLLER, 2);
            }
            return AS_CONTROLLER;
        } finally {
            Binder.restoreCallingIdentity(clearCallingIdentity);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void sendExternalBroadcast(String str, int i) {
        Intent intent = null;
        if (str.equals("SIGNAL")) {
            intent = new Intent(IwsConstants.ACTION_SIGNAL_CHANGED);
            intent.putExtra(IwsConstants.EXTRA_SIGNAL_CHANGED_VALUE, i);
        } else if (str.equals("SERVICE")) {
            intent = new Intent(IwsConstants.ACTION_PHONE_SERVICE_CHANGED);
            intent.putExtra(IwsConstants.EXTRA_PHONE_SERVICE_CHANGED_VALUE, i);
        } else if (str.equals("BATTCHG")) {
            intent = new Intent(IwsConstants.ACTION_BATTERY_PHONE_CHANGED);
            intent.putExtra(IwsConstants.EXTRA_BATTERY_PHONE_CHANGED_VALUE, i);
        }
        if (this.mImWatchSvc == null || intent == null) {
            return;
        }
        this.mImWatchSvc.sendStickyBroadcast(intent);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void startCallActivity(String str, String str2) {
        Intent intent;
        Bundle bundle = new Bundle();
        bundle.putString(EXTRA_PHONENUMBER, str);
        bundle.putString(EXTRA_CALLDIRECTION, str2);
        this.mCurrentCallInfo.set(bundle);
        synchronized (this.mImWatchSvcLock) {
            if (DEBUG) {
                Log.d(TAG, "Suspending the PBA sync (if any)");
            }
            this.mImWatchSvc.getPbaHelper().setPbaThreadSuspended(AS_CONTROLLER);
        }
        Log.d(TAG, "Starting CallActivity. Phone number: " + PhoneNumberHelpers.getPhoneNumberSafe(str) + ", direction: " + str2);
        synchronized (this.mImWatchSvcLock) {
            BluetoothNotificationUtil.showNotification(this.mImWatchSvc, BluetoothNotificationUtil.IwsNotificationStatus.CALL_ON, str, 1);
        }
        synchronized (this.mImWatchSvcLock) {
            intent = new Intent(this.mImWatchSvc, (Class<?>) CallActivity.class);
        }
        intent.setFlags(1342177280);
        intent.putExtra(Status.EXTRA_CALL_STATUS, (Parcelable) (this.mStatus == Status.INCOMING_CALL ? Status.INCOMING_CALL : Status.DIALING));
        intent.putExtra(IwsConstants.EXTRA_PHONE_NUMBER, str);
        Log.d(TAG, "Starting the call Activity...");
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc.startActivity(intent);
        }
    }

    private boolean stopRingtone() {
        if (this.mAsyncPlayer == null) {
            if (DEBUG) {
                Log.d(TAG, "Could not stop the ringtone");
            }
            return false;
        }
        if (DEBUG) {
            Log.d(TAG, "Stopping the ringtone");
        }
        long clearCallingIdentity = Binder.clearCallingIdentity();
        try {
            this.mAsyncPlayer.stop();
            this.mAsyncPlayer = null;
            Binder.restoreCallingIdentity(clearCallingIdentity);
            return AS_CONTROLLER;
        } catch (Throwable th) {
            Binder.restoreCallingIdentity(clearCallingIdentity);
            throw th;
        }
    }

    public void addCallbackHandler(IwsHfpCallback iwsHfpCallback) {
        if (iwsHfpCallback == null) {
            return;
        }
        try {
            this.mCallbacks.put(Integer.valueOf(iwsHfpCallback.getKey()), iwsHfpCallback);
        } catch (RemoteException e) {
            Log.w(TAG, "Could not add an HFP callback handler.", e);
        }
        if (isCalling()) {
            return;
        }
        try {
            iwsHfpCallback.onStatusChange(Status.FINISHED);
        } catch (RemoteException e2) {
            Log.w(TAG, "Error while notifying a callback that the call is finished");
        }
    }

    public int answerIncomingCall() {
        if (DEBUG) {
            Log.i(TAG, "Answering incoming call.");
        }
        try {
            return this.mHfrManager.answerIncomingCall(super.getConnectedAddress());
        } catch (IwsException e) {
            synchronized (this.mImWatchSvcLock) {
                GraphicError.showErrorToast(this.mImWatchSvc, e);
                Log.w(TAG, "Error answering incoming call.", e);
                return CALL_ERROR_CODE;
            }
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected final void blockingDisconnect(BluetoothAddress bluetoothAddress) throws IwsCodedException {
        String string;
        if (DEBUG) {
            Log.i(TAG, "Started blocking HFP disconnect from " + bluetoothAddress.toString());
        }
        super.blockingDisconnect(bluetoothAddress);
        HFRM.DisconnectedReason disconnectedReason = this.mDisconnectionStatus.get();
        switch (AnonymousClass1.$SwitchMap$com$stonestreetone$bluetopiapm$HFRM$DisconnectedReason[disconnectedReason.ordinal()]) {
            case 1:
                if (DEBUG) {
                    Log.i(TAG, "HFP blocking disconnection succeeded.");
                    return;
                }
                return;
            case 2:
                return;
            default:
                if (DEBUG) {
                    Log.i(TAG, "HFP blocking disconnection FAILED. Reason: " + disconnectedReason.name());
                }
                synchronized (this.mImWatchSvcLock) {
                    string = this.mImWatchSvc.getString(R.string.err_disconnection_callback_failed);
                }
                throw new IwsCodedException(disconnectedReason.ordinal(), String.format("%s%s%s", getErrorPrefix(), string, disconnectedReason.name()));
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected final int connectRemoteDevice(BluetoothAddress bluetoothAddress, BluetoothProfileInfo bluetoothProfileInfo) {
        if (DEBUG) {
            Log.i(TAG, "Connecting HFP to remote device " + bluetoothAddress.toString());
        }
        int connectRemoteDevice = this.mHfrManager.connectRemoteDevice(bluetoothAddress, bluetoothProfileInfo.getPort(), EnumSet.of(HFRM.ConnectionFlags.REQUIRE_AUTHENTICATION), AS_CONTROLLER);
        switch (connectRemoteDevice) {
            case 0:
                super.handleConnectionStatusEvent(bluetoothAddress, HFRM.ConnectionStatus.SUCCESS);
                return connectRemoteDevice;
            case 1:
                super.handleConnectionStatusEvent(bluetoothAddress, HFRM.ConnectionStatus.FAILURE_TIMEOUT);
                return connectRemoteDevice;
            case 2:
                super.handleConnectionStatusEvent(bluetoothAddress, HFRM.ConnectionStatus.FAILURE_REFUSED);
                return connectRemoteDevice;
            default:
                super.handleConnectionStatusEvent(bluetoothAddress, HFRM.ConnectionStatus.FAILURE_UNKNOWN);
                return connectRemoteDevice;
        }
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public final String connectionStatusName(HFRM.ConnectionStatus connectionStatus) {
        if (connectionStatus != null) {
            return connectionStatus.name();
        }
        return null;
    }

    public int dialPhoneNumber(String str) {
        if (DEBUG) {
            Log.i(TAG, "Dialing phone number: " + str);
        }
        try {
            return this.mHfrManager.dialPhoneNumber(super.getConnectedAddress(), str);
        } catch (IwsException e) {
            synchronized (this.mImWatchSvcLock) {
                GraphicError.showErrorToast(this.mImWatchSvc, e);
                Log.w(TAG, "Error dialing phone number.", e);
                return CALL_ERROR_CODE;
            }
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected final int disconnectRemoteDevice(BluetoothAddress bluetoothAddress) {
        if (DEBUG) {
            Log.i(TAG, "Disconnecting HFP from remote device " + bluetoothAddress.toString());
        }
        try {
            return this.mHfrManager.disconnectDevice(bluetoothAddress);
        } catch (NullPointerException e) {
            return -1;
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public void dispose() throws IwsException {
        super.dispose();
        if (DEBUG) {
            Log.i(TAG, "Disposing this instance of HfpHelper.");
        }
        BluetoothAddress connectedAddress = super.getConnectedAddress();
        if (connectedAddress != null) {
            blockingDisconnect(connectedAddress);
        }
        this.mHfrManager.dispose();
    }

    public long getAbsoluteCallStartTime() {
        return this.mCallAbsStartTime.get();
    }

    public long getCallStartTime() {
        return this.mCallStartTime.get();
    }

    public Bundle getCurrentCallInfo() {
        return this.mCurrentCallInfo.get();
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected String getTag() {
        return TAG;
    }

    public int hangUpCall() {
        if (DEBUG) {
            Log.i(TAG, "Hanging up an active call (if any).");
        }
        Iterator<IwsHfpCallback> it2 = this.mCallbacks.values().iterator();
        while (it2.hasNext()) {
            try {
                it2.next().onStatusChange(Status.HANGING_UP);
            } catch (RemoteException e) {
                Log.w(TAG, "Error notifying a callback interface of 'not in call setup' status change.", e);
            }
        }
        try {
            BluetoothAddress connectedAddress = super.getConnectedAddress();
            if (connectedAddress != null) {
                return this.mHfrManager.hangUpCall(connectedAddress);
            }
            return -1;
        } catch (Exception e2) {
            synchronized (this.mImWatchSvcLock) {
                GraphicError.showErrorToast(this.mImWatchSvc, e2);
                Log.w(TAG, "Error hanging up call.", e2);
                return CALL_ERROR_CODE;
            }
        }
    }

    public boolean isCalling() {
        boolean z;
        synchronized (this.mStatusLock) {
            switch (this.mStatus) {
                case FINISHED:
                case UNKNOWN:
                    z = false;
                    break;
                default:
                    z = AS_CONTROLLER;
                    break;
            }
        }
        return z;
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public final boolean isConnectionSuccessfull(HFRM.ConnectionStatus connectionStatus) {
        if (connectionStatus == HFRM.ConnectionStatus.SUCCESS) {
            return AS_CONTROLLER;
        }
        return false;
    }

    public boolean isHfpInCall() {
        if (this.mStatus == Status.IN_CALL) {
            return AS_CONTROLLER;
        }
        return false;
    }

    public void muteRingtone() {
        stopRingtone();
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected final void notifyDisconnection() {
        if (DEBUG) {
            Log.i(TAG, "Notifying HFP disconnection.");
        }
        super.notifyDisconnection();
        Iterator<IwsHfpCallback> it2 = this.mCallbacks.values().iterator();
        while (it2.hasNext()) {
            try {
                it2.next().onHfpDisconnected();
            } catch (RemoteException e) {
                Log.w(TAG, "Error notifying HFP disconnection callback", e);
            }
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public String preferenceKey(Context context) {
        return context.getString(R.string.bt_call);
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected final BluetoothAddress[] queryConnectedDevices() {
        try {
            return this.mHfrManager.queryConnectedDevices();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public void removeCallbackHandler(IwsHfpCallback iwsHfpCallback) {
        if (iwsHfpCallback == null) {
            return;
        }
        try {
            this.mCallbacks.remove(Integer.valueOf(iwsHfpCallback.getKey()));
        } catch (RemoteException e) {
            Log.w(TAG, "Could not remove an HFP callback handler.", e);
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected final void tryDisconnect(BluetoothAddress bluetoothAddress) throws IwsCodedException {
        if (DEBUG) {
            Log.i(TAG, "Trying to disconnect HFP from device " + bluetoothAddress.toString());
        }
        this.mDisconnectionStatus.set(null);
        super.tryDisconnect(bluetoothAddress);
    }
}
