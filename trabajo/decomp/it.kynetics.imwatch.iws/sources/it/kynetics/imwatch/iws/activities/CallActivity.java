package it.kynetics.imwatch.iws.activities;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.RemoteException;
import android.preference.PreferenceManager;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.Toast;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;
import it.imwatch.accel.SimpleShakeDetector;
import it.imwatch.common.Configuration;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.common.util.DevicePropertiesHelper;
import it.imwatch.common.util.PhoneNumberHelpers;
import it.imwatch.iws.util.CallTimer;
import it.imwatch.iws.util.FontHelper;
import it.imwatch.iws.widget.FontTextView;
import it.imwatch.rtlhelper.RTLHelper;
import it.kynetics.imwatch.iws.IwsConstants;
import it.kynetics.imwatch.iws.IwsHfpCallback;
import it.kynetics.imwatch.iws.IwsInterface;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.Status;
import it.kynetics.imwatch.iws.utils.BindServiceManager;
import it.kynetics.imwatch.iws.utils.ImWatchServiceConnection;
import it.kynetics.imwatch.util.CallerInfo;
import java.util.Locale;

/* loaded from: classes.dex */
public class CallActivity extends Activity implements CallTimer.OnTickListener {
    private static final String ACTION_CALL_FINISHED = "it.kynetics.imwatch.music.musicservicecommand.call_finished";
    private static final boolean PROFILING = false;
    private ImageButton btn_answer;
    private ImageButton btn_hangup;
    private CallFinishedReceiver mCallFinishedReceiver;
    private CallTimer mCallTimer;
    private Handler mHandler;
    private IwsInterface mImWatchSvc;
    private SimpleShakeDetector mShakeDetector;
    private FontTextView txt_call_name;
    private FontTextView txt_call_number;
    private FontTextView txt_call_status;
    private static final String TAG = CallActivity.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private final ScreenBroadcastReceiver mScreenReceiver = new ScreenBroadcastReceiver();
    private boolean mIsPaused = false;
    private boolean mIsStarting = true;
    private final IwsHfpCallback mIwsCallback = new IwsHfpCallback.Stub() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.1
        @Override // it.kynetics.imwatch.iws.IwsHfpCallback
        public int getKey() {
            return hashCode();
        }

        @Override // it.kynetics.imwatch.iws.IwsHfpCallback
        public void onHfpDisconnected() {
            if (CallActivity.VERBOSE) {
                Log.d(CallActivity.TAG, "HFP Disconnected callback received");
            }
            CallActivity.this.handleCallFinished();
        }

        @Override // it.kynetics.imwatch.iws.IwsHfpCallback
        public void onStatusChange(Status status) throws RemoteException {
            switch (AnonymousClass14.$SwitchMap$it$kynetics$imwatch$iws$Status[status.ordinal()]) {
                case 1:
                    CallActivity.this.handleInCallStatus();
                    break;
                case 2:
                    CallActivity.this.handleNotifyingRemote();
                    break;
                case 3:
                    CallActivity.this.handleCallFinished();
                    break;
            }
        }
    };
    private final BindServiceManager<ImWatchServiceConnection> mBindMgr = new BindServiceManager<>(new ImWatchServiceConnection() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.2
        @Override // it.kynetics.imwatch.iws.utils.ImWatchServiceConnection, android.content.ServiceConnection
        public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
            if (CallActivity.VERBOSE) {
                Log.d(CallActivity.TAG, "onServiceConnected started...");
            }
            super.onServiceConnected(componentName, iBinder);
            CallActivity.this.mImWatchSvc = super.getImWatchService();
            try {
                if (CallActivity.VERBOSE) {
                    Log.v(CallActivity.TAG, "Registering callback interface...");
                }
                CallActivity.this.mImWatchSvc.addCallbackHandler(CallActivity.this.mIwsCallback);
            } catch (RemoteException e) {
                Log.w(CallActivity.TAG, "Unable to register IWS Callback interface", e);
            }
            if (CallActivity.DEBUG) {
                Log.d(CallActivity.TAG, "i'm Watch Service binding done");
            }
        }

        @Override // it.kynetics.imwatch.iws.utils.ImWatchServiceConnection, android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName componentName) {
            super.onServiceDisconnected(componentName);
            if (CallActivity.this.mIsPaused) {
                return;
            }
            Log.w(CallActivity.TAG, "The i'm Watch Service has disconnected when it shouldn't! Closing the Activity");
            try {
                CallActivity.this.unbindService(this);
            } catch (Exception e) {
            }
            CallActivity.this.finish();
        }
    });
    private final Runnable mSwitchToFinishedUiRunnable = new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.3
        @Override // java.lang.Runnable
        public void run() {
            CallActivity.this.switchUIToStatus(Status.FINISHED);
        }
    };
    private Status mStatus = Status.UNKNOWN;
    private final PhoneNumberUtil mUtil = PhoneNumberUtil.getInstance();

    private class CallFinishedReceiver extends BroadcastReceiver {
        private CallFinishedReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            Log.i(CallActivity.TAG, "Call Finished broadcast received");
            CallActivity.this.mHandler.post(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.CallFinishedReceiver.1
                @Override // java.lang.Runnable
                public void run() {
                    CallActivity.this.handleCallFinished();
                }
            });
        }
    }

    class ScreenBroadcastReceiver extends BroadcastReceiver {
        ScreenBroadcastReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            PowerManager.WakeLock newWakeLock = ((PowerManager) context.getSystemService("power")).newWakeLock(1, "stocazzoE100");
            newWakeLock.acquire();
            Log.i(CallActivity.TAG, "**** Screen is now " + (intent.getAction().equals("android.intent.action.SCREEN_ON") ? "ON ****" : "OFF ****"));
            newWakeLock.release();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void answerIncomingCall() {
        if (this.mStatus != Status.INCOMING_CALL) {
            Log.e(TAG, "Inconsistent status: trying to answer an incoming call in status " + this.mStatus.name());
            return;
        }
        try {
            if (DEBUG) {
                Log.i(TAG, "Trying to answer call as per user request.");
            }
            this.mImWatchSvc.answerIncomingCall();
        } catch (RemoteException e) {
            Log.e(TAG, "Error while trying to answer the call.", e);
            Toast.makeText(this, "Errore: " + e.getLocalizedMessage(), 1).show();
        }
    }

    private void checkExtras(Intent intent) {
        if (intent == null) {
            return;
        }
        Log.d(TAG, "Checking extras...");
        Status status = (Status) intent.getParcelableExtra(Status.EXTRA_CALL_STATUS);
        final String stringExtra = intent.getStringExtra(IwsConstants.EXTRA_PHONE_NUMBER);
        if (status == null && stringExtra == null) {
            Log.d(TAG, "The intent extras contains an unknown status (or no status at all)");
            switchUIToStatus(Status.UNKNOWN);
            return;
        }
        if (status != null) {
            Log.d(TAG, "The intent extras contain a call status: " + status.name());
            switch (status) {
                case NOTIFYING_REMOTE:
                    try {
                        if (this.mImWatchSvc != null) {
                            switchUIToStatus(this.mImWatchSvc.isCalling() ? Status.IN_CALL : Status.DIALING);
                            if (DEBUG) {
                                Log.d(TAG, "The i'm Watch service is not bound, cannot determine status right now. Will update as soon as we get an HFP callback.");
                                break;
                            }
                        }
                    } catch (RemoteException e) {
                        Log.w(TAG, "Error while determining the calling status from IWS", e);
                        finish();
                        break;
                    }
                    break;
                case FINISHED:
                    switchUIToStatus(Status.FINISHED);
                    break;
                case INCOMING_CALL:
                    switchUIToStatus(Status.INCOMING_CALL);
                    break;
                case DIALING:
                    switchUIToStatus(Status.DIALING);
                    break;
            }
        } else if (DEBUG) {
            Log.d(TAG, "The intent extras does NOT contain a call status");
        }
        if (stringExtra == null || !TextUtils.isGraphic(stringExtra)) {
            if (DEBUG) {
                Log.d(TAG, "The intent extras does NOT contain a phone number");
            }
            this.txt_call_number.setVisibility(4);
        } else {
            Log.d(TAG, "The intent extras contain a phone number: " + PhoneNumberHelpers.getPhoneNumberSafe(stringExtra));
            Thread thread = new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.7
                @Override // java.lang.Runnable
                public void run() {
                    if (CallActivity.VERBOSE) {
                        Log.v(CallActivity.TAG, "Phone number formatter thread started!");
                    }
                    final String formatPhoneNumber = CallActivity.this.formatPhoneNumber(stringExtra);
                    CallActivity.this.runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.7.1
                        @Override // java.lang.Runnable
                        public void run() {
                            if (CallActivity.DEBUG) {
                                Log.d(CallActivity.TAG, "Formatted number: " + formatPhoneNumber);
                            }
                            CallActivity.this.txt_call_number.setText(formatPhoneNumber);
                            CallActivity.this.txt_call_number.setVisibility(0);
                            CallActivity.this.findCallerIDAsync(stringExtra);
                        }
                    });
                }
            });
            thread.setName("NumberFormatter");
            thread.setPriority(1);
            thread.run();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void findCallerIDAsync(final String str) {
        new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.10
            @Override // java.lang.Runnable
            public void run() {
                Log.d(CallActivity.TAG, "Finding call data. Number: " + PhoneNumberHelpers.getPhoneNumberSafe(str));
                String callerId = CallerInfo.getCallerId(CallActivity.this, str);
                if (callerId.equals(str)) {
                    callerId = CallActivity.this.getString(R.string.unknown);
                }
                final String str2 = callerId;
                CallActivity.this.runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.10.1
                    @Override // java.lang.Runnable
                    public void run() {
                        CallActivity.this.txt_call_name.setRTLText(str2, false);
                    }
                });
            }
        }).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String formatPhoneNumber(String str) {
        if (VERBOSE) {
            Log.v(TAG, "Formatting phone number started");
        }
        try {
            String country = Locale.getDefault().getCountry();
            if (TextUtils.isEmpty(country)) {
                country = "US";
            }
            if (VERBOSE) {
                Log.v(TAG, "Parsing phone number...");
            }
            Phonenumber.PhoneNumber parseAndKeepRawInput = this.mUtil.parseAndKeepRawInput(str, country);
            if (parseAndKeepRawInput.hasCountryCode()) {
                int countryCode = parseAndKeepRawInput.getCountryCode();
                if (VERBOSE) {
                    Log.v(TAG, "Getting region code for country code " + countryCode);
                }
                country = this.mUtil.getRegionCodeForCountryCode(countryCode);
            }
            Log.d(TAG, "Formatting phone number. Number: " + PhoneNumberHelpers.getPhoneNumberSafe(str) + ", regionCode: " + country);
            return this.mUtil.formatInOriginalFormat(parseAndKeepRawInput, country);
        } catch (NumberParseException e) {
            Log.i(TAG, "Unable to parse phone number, returning the original value", e);
            return str;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleCallFinished() {
        Log.i(TAG, "Call status changed: 'not in call'.");
        runOnUiThread(this.mSwitchToFinishedUiRunnable);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleInCallStatus() {
        Log.i(TAG, "Call status changed: 'in call'.");
        runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.9
            @Override // java.lang.Runnable
            public void run() {
                CallActivity.this.switchUIToStatus(Status.IN_CALL);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleNotifyingRemote() {
        Log.i(TAG, "Call status changed: 'notifying remote'.");
        runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.8
            @Override // java.lang.Runnable
            public void run() {
                CallActivity.this.switchUIToStatus(Status.NOTIFYING_REMOTE);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void hangUpCall() {
        try {
            if (DEBUG) {
                Log.i(TAG, "Trying to hang up call as per user request.");
            }
            this.mImWatchSvc.hangUpCall();
            switchUIToStatus(Status.HANGING_UP);
        } catch (RemoteException e) {
            Log.e(TAG, "Error while trying to hang up the call.", e);
            Toast.makeText(this, "Errore: " + e.getLocalizedMessage(), 1).show();
        }
    }

    private void initializeSensors() {
        if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean("enable_shake_to_reject", true)) {
            if (DEBUG) {
                Log.d(TAG, "Shake detector activated");
            }
            this.mShakeDetector = new SimpleShakeDetector(this, new SimpleShakeDetector.OnShakeListener() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.4
                @Override // it.imwatch.accel.SimpleShakeDetector.OnShakeListener
                public void onShakeDetected(int i) {
                    if (CallActivity.DEBUG) {
                        Log.d(CallActivity.TAG, "Shake detected (STEPS: " + i + "): stopCall");
                    }
                    Toast.makeText(CallActivity.this, RTLHelper.convert(CallActivity.this.getString(R.string.rejected_call_by_gesture)), 1).show();
                    CallActivity.this.mHandler.postDelayed(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.4.1
                        @Override // java.lang.Runnable
                        public void run() {
                            CallActivity.this.hangUpCall();
                        }
                    }, 100L);
                }
            }, false);
        } else if (DEBUG) {
            Log.d(TAG, "Shake detector NOT activated");
        }
    }

    private void initializeUI() {
        this.txt_call_name = (FontTextView) findViewById(R.id.txt_call_name);
        this.txt_call_number = (FontTextView) findViewById(R.id.txt_call_number);
        this.txt_call_status = (FontTextView) findViewById(R.id.txt_call_status);
        this.btn_answer = (ImageButton) findViewById(R.id.btn_answer);
        this.btn_hangup = (ImageButton) findViewById(R.id.btn_hangup);
        this.btn_answer.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                CallActivity.this.answerIncomingCall();
            }
        });
        this.btn_hangup.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                CallActivity.this.mHandler.postDelayed(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.6.1
                    @Override // java.lang.Runnable
                    public void run() {
                        CallActivity.this.hangUpCall();
                    }
                }, 100L);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void switchUIToStatus(Status status) {
        if (status == null) {
            Log.w(TAG, "Trying to transition to a null status");
            return;
        }
        if (DEBUG) {
            Log.i(TAG, "Transitioning from status " + this.mStatus.name() + " to " + status.name());
        }
        switch (status) {
            case IN_CALL:
                this.txt_call_status.setText("00:00");
                this.txt_call_status.setTypeface(FontHelper.getRobotoBold(this));
                this.txt_call_status.setTextSize(0, getResources().getDimensionPixelSize(R.dimen.call_text_callduration));
                this.btn_answer.setVisibility(8);
                this.btn_hangup.setEnabled(true);
                if (this.mStatus != Status.IN_CALL && this.mStatus != Status.NOTIFYING_REMOTE) {
                    this.mCallTimer.startTimer();
                    break;
                }
                break;
            case NOTIFYING_REMOTE:
                this.txt_call_status.setText("00:00");
                this.txt_call_status.setTypeface(FontHelper.getRobotoBold(this));
                this.txt_call_status.setTextSize(0, getResources().getDimensionPixelSize(R.dimen.call_text_callduration));
                this.btn_answer.setVisibility(8);
                this.btn_hangup.setEnabled(true);
                if (this.mStatus != Status.IN_CALL && this.mStatus != Status.NOTIFYING_REMOTE) {
                    this.mCallTimer.startTimer();
                    break;
                }
                break;
            case FINISHED:
                this.mHandler.removeCallbacks(this.mSwitchToFinishedUiRunnable);
                this.txt_call_status.setText(R.string.call_status_call_ended);
                this.txt_call_status.setTypeface(FontHelper.getRobotoRegular(this));
                this.txt_call_status.setTextSize(0, getResources().getDimensionPixelSize(R.dimen.call_text_small));
                this.btn_answer.setVisibility(8);
                this.btn_hangup.setEnabled(false);
                this.mCallTimer.cancelTimer();
                this.mHandler.postDelayed(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.11
                    @Override // java.lang.Runnable
                    public void run() {
                        CallActivity.this.finish();
                    }
                }, 750L);
                break;
            case INCOMING_CALL:
                this.txt_call_status.setText(R.string.call_status_incoming_call);
                this.txt_call_status.setTypeface(FontHelper.getRobotoRegular(this));
                this.txt_call_status.setTextSize(0, getResources().getDimensionPixelSize(R.dimen.call_text_small));
                if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean(getString(R.string.call_voice_enabled), DevicePropertiesHelper.isCallVoiceAvailable())) {
                    this.btn_answer.setVisibility(0);
                } else {
                    this.btn_answer.setVisibility(8);
                }
                this.btn_hangup.setEnabled(true);
                break;
            case DIALING:
                this.txt_call_status.setText(R.string.call_status_dialing);
                this.txt_call_status.setTypeface(FontHelper.getRobotoRegular(this));
                this.txt_call_status.setTextSize(0, getResources().getDimensionPixelSize(R.dimen.call_text_small));
                this.btn_answer.setVisibility(8);
                this.btn_hangup.setEnabled(true);
                break;
            case HANGING_UP:
                this.txt_call_status.setText(R.string.call_status_hanging_up);
                this.txt_call_status.setTypeface(FontHelper.getRobotoRegular(this));
                this.txt_call_status.setTextSize(0, getResources().getDimensionPixelSize(R.dimen.call_text_small));
                this.btn_answer.setVisibility(8);
                this.btn_hangup.setEnabled(false);
                this.mCallTimer.cancelTimer();
                this.mHandler.postDelayed(this.mSwitchToFinishedUiRunnable, Configuration.NOTIFICATION_WAKE_LOCK_TIMEOUT_MILLIS);
                break;
            case UNKNOWN:
                this.txt_call_name.setRTLText(getString(R.string.unknown), false);
                this.txt_call_number.setText("");
                this.txt_call_status.setText(R.string.call_status_in_call);
                this.txt_call_status.setTextSize(0, getResources().getDimensionPixelSize(R.dimen.call_text_small));
                this.btn_answer.setVisibility(8);
                this.btn_hangup.setEnabled(false);
                this.mCallTimer.cancelTimer();
                break;
        }
        if (status != Status.INCOMING_CALL) {
            this.mHandler.postDelayed(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.13
                @Override // java.lang.Runnable
                public void run() {
                    if (CallActivity.this.mShakeDetector == null || !CallActivity.this.mShakeDetector.isActive()) {
                        return;
                    }
                    if (CallActivity.DEBUG) {
                        Log.d(CallActivity.TAG, "Stopping the shake detector");
                    }
                    CallActivity.this.mShakeDetector.pause();
                }
            }, 200L);
        } else if (this.mStatus != Status.INCOMING_CALL || this.mIsStarting) {
            this.mHandler.postDelayed(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.CallActivity.12
                @Override // java.lang.Runnable
                public void run() {
                    if (CallActivity.this.mShakeDetector != null) {
                        if (CallActivity.DEBUG) {
                            Log.d(CallActivity.TAG, "Starting the shake detector");
                        }
                        CallActivity.this.mShakeDetector.resume();
                    }
                }
            }, 200L);
            this.mIsStarting = false;
        } else if (VERBOSE) {
            Log.v(TAG, "Ignoring this transition for shake detector management");
        }
        this.mStatus = status;
        if (VERBOSE) {
            Log.i(TAG, "Transition to status " + status.name() + " completed.");
        }
    }

    @Override // android.app.Activity
    public void onCreate(Bundle bundle) {
        if (VERBOSE) {
            Log.i(TAG, "onCreate()");
        }
        super.onCreate(bundle);
        if (VERBOSE) {
            IntentFilter intentFilter = new IntentFilter("android.intent.action.SCREEN_ON");
            intentFilter.addAction("android.intent.action.SCREEN_OFF");
            registerReceiver(this.mScreenReceiver, intentFilter);
        }
        setContentView(R.layout.in_call);
        initializeUI();
        this.mCallTimer = new CallTimer(this);
        this.mHandler = new Handler();
        this.mCallFinishedReceiver = new CallFinishedReceiver();
        Log.v(TAG, "Initialize the shake detector");
        initializeSensors();
        onNewIntent(getIntent());
        bindService(this.mBindMgr.getServiceIntent(), this.mBindMgr.getServiceConn(), 1);
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        if (VERBOSE) {
            Log.i(TAG, "onDestroy()");
        }
        super.onDestroy();
        try {
            this.mImWatchSvc.removeCallbackHandler(this.mIwsCallback);
        } catch (RemoteException e) {
            Log.e(TAG, "Error unregistering the IWS callback", e);
        } catch (Exception e2) {
        }
        try {
            ImWatchServiceConnection serviceConn = this.mBindMgr.getServiceConn();
            if (serviceConn != null && serviceConn.isBound()) {
                unbindService(serviceConn);
            }
        } catch (Exception e3) {
        }
        if (VERBOSE) {
            try {
                unregisterReceiver(this.mScreenReceiver);
            } catch (Exception e4) {
            }
        }
    }

    @Override // android.app.Activity, android.view.KeyEvent.Callback
    public boolean onKeyDown(int i, KeyEvent keyEvent) {
        if (i != 4) {
            return super.onKeyDown(i, keyEvent);
        }
        if (this.mStatus == Status.INCOMING_CALL) {
            try {
                Log.i(TAG, "Trying to mute the ringtone as per user request");
                this.mImWatchSvc.muteRingtone();
            } catch (RemoteException e) {
                Log.e(TAG, "Unable to mute the ringtone", e);
            }
        }
        return true;
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getExtras() != null) {
            checkExtras(intent);
        } else {
            Log.i(TAG, "onResume(): no extras found in the Intent");
            switchUIToStatus(Status.UNKNOWN);
        }
    }

    @Override // android.app.Activity
    protected void onPause() {
        if (VERBOSE) {
            Log.i(TAG, "onPause()");
        }
        super.onPause();
        this.mIsPaused = true;
    }

    @Override // android.app.Activity
    protected void onResume() {
        if (VERBOSE) {
            Log.i(TAG, "onResume()");
        }
        super.onResume();
        this.mIsPaused = false;
    }

    @Override // android.app.Activity
    protected void onStart() {
        super.onStart();
        if (this.mShakeDetector != null && this.mStatus == Status.INCOMING_CALL) {
            this.mShakeDetector.resume();
        }
        registerReceiver(this.mCallFinishedReceiver, new IntentFilter(ACTION_CALL_FINISHED));
    }

    @Override // android.app.Activity
    protected void onStop() {
        super.onStop();
        if (this.mShakeDetector != null) {
            this.mShakeDetector.pause();
        }
        unregisterReceiver(this.mCallFinishedReceiver);
    }

    @Override // it.imwatch.iws.util.CallTimer.OnTickListener
    public void onTickForCallTimeElapsed(long j) {
        if (this.mStatus != Status.IN_CALL && this.mStatus != Status.NOTIFYING_REMOTE) {
            Log.w(TAG, "Received a call timer tick even if we're not in call!");
            this.mCallTimer.cancelTimer();
            switchUIToStatus(this.mStatus);
        }
        this.txt_call_status.setText(DateUtils.formatElapsedTime(j / 1000));
    }
}
