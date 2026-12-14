package it.kynetics.imwatch.iws.activities;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.stonestreetone.bluetopiapm.BluetopiaPMException;
import com.stonestreetone.bluetopiapm.DEVM;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.devm.DevmHelper;
import java.util.Timer;
import java.util.TimerTask;

/* loaded from: classes.dex */
public class SyncStatusActivity extends Activity {
    static final /* synthetic */ boolean $assertionsDisabled;
    private static final String ACTION_PAN_STATUS_CHANGE = "it.imwatch.tethering.status_change";
    private static final String ACTION_WATCH_REGISTERED = "it.kynetics.imwatch.iws.IMWATCH_REGISTERED";
    private static final String BLUETOOTH_STATE = "android.bluetooth.intent.BLUETOOTH_STATE";
    private static final String BLUETOOTH_STATE_CHANGED_ACTION = "android.bluetooth.intent.action.BLUETOOTH_STATE_CHANGED";
    private static final boolean DEBUG;
    private static final String TAG;
    private TextView mBluetoothStatusView;
    private DEVM mDevm;
    private TextView mGeneralErrorView;
    private TextView mPhoneStatusView;
    private TextView mRegisteredCloudView;
    private TextView mTetheringStatusView;
    private TextView[] mTextViewArray;
    private int mBluetoothStatus = 0;
    private boolean mCloudRegistered = false;
    private final BroadcastReceiver mBluetoothReceiver = new BroadcastReceiver() { // from class: it.kynetics.imwatch.iws.activities.SyncStatusActivity.1
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            if (SyncStatusActivity.BLUETOOTH_STATE_CHANGED_ACTION.equals(intent.getAction())) {
                SyncStatusActivity.this.mBluetoothStatus = intent.getIntExtra(SyncStatusActivity.BLUETOOTH_STATE, 0);
            } else if (!SyncStatusActivity.ACTION_PAN_STATUS_CHANGE.equals(intent.getAction())) {
                SyncStatusActivity.this.mCloudRegistered = true;
                SyncStatusActivity.this.removeStickyBroadcast(intent);
            } else if (SyncStatusActivity.DEBUG) {
                Log.d(SyncStatusActivity.TAG, "Tethering connection status has changed");
            }
            SyncStatusActivity.this.runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.SyncStatusActivity.1.1
                @Override // java.lang.Runnable
                public void run() {
                    SyncStatusActivity.this.checkStatus();
                }
            });
        }
    };

    static {
        $assertionsDisabled = !SyncStatusActivity.class.desiredAssertionStatus();
        TAG = SyncStatusActivity.class.getSimpleName();
        DEBUG = DebugHelper.isDebug();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void acquireLock() {
        while (!this.mDevm.acquireLock()) {
            try {
                Thread.sleep(200L);
            } catch (InterruptedException e) {
                throw new AssertionError();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void checkStatus() {
        boolean z = false;
        if (this.mBluetoothStatus == 0) {
            this.mBluetoothStatusView.setText(R.string.sync_status_bluetooth_off);
            this.mBluetoothStatusView.setPaintFlags(0);
            this.mBluetoothStatusView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.not_done, 0, 0, 0);
            if (0 == 0) {
                setActiveStep(this.mBluetoothStatusView);
            }
            z = true;
        } else {
            this.mBluetoothStatusView.setPaintFlags(this.mBluetoothStatusView.getPaintFlags() | 16);
            this.mBluetoothStatusView.setText(R.string.sync_status_bluetooth_on);
            this.mBluetoothStatusView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.done, 0, 0, 0);
        }
        if (!isPhonePaired()) {
            this.mPhoneStatusView.setText(R.string.sync_status_phone_not_paired);
            this.mPhoneStatusView.setPaintFlags(0);
            this.mPhoneStatusView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.not_done, 0, 0, 0);
            if (!z) {
                setActiveStep(this.mPhoneStatusView);
            }
            z = true;
        } else if (isPhoneConnected()) {
            this.mPhoneStatusView.setPaintFlags(this.mPhoneStatusView.getPaintFlags() | 16);
            this.mPhoneStatusView.setText(R.string.sync_status_phone_paired);
            this.mPhoneStatusView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.done, 0, 0, 0);
        } else {
            this.mPhoneStatusView.setText(R.string.sync_status_phone_paired_not_connected);
            this.mPhoneStatusView.setPaintFlags(0);
            this.mPhoneStatusView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.not_done, 0, 0, 0);
            if (!z) {
                setActiveStep(this.mPhoneStatusView);
            }
            z = true;
        }
        if (!isTetheringEnabled()) {
            this.mTetheringStatusView.setText(R.string.sync_status_tethering_disabled);
            this.mTetheringStatusView.setPaintFlags(0);
            this.mTetheringStatusView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.not_done, 0, 0, 0);
            if (!z) {
                setActiveStep(this.mTetheringStatusView);
            }
            z = true;
        } else if (isTetheringConnected()) {
            this.mTetheringStatusView.setPaintFlags(this.mPhoneStatusView.getPaintFlags() | 16);
            this.mTetheringStatusView.setText(R.string.sync_status_tethering_connected);
            this.mTetheringStatusView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.done, 0, 0, 0);
        } else {
            this.mTetheringStatusView.setText(R.string.sync_status_tethering_disconnected);
            this.mTetheringStatusView.setPaintFlags(0);
            this.mTetheringStatusView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.not_done, 0, 0, 0);
            if (!z) {
                setActiveStep(this.mTetheringStatusView);
            }
            z = true;
        }
        if (this.mCloudRegistered) {
            this.mRegisteredCloudView.setPaintFlags(this.mPhoneStatusView.getPaintFlags() | 16);
            this.mRegisteredCloudView.setText(R.string.sync_status_registered);
            this.mRegisteredCloudView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.done, 0, 0, 0);
            if (!z) {
                setActiveStep(null);
            }
            return;
        }
        this.mRegisteredCloudView.setText(R.string.sync_status_not_registered);
        this.mRegisteredCloudView.setPaintFlags(0);
        this.mRegisteredCloudView.setCompoundDrawablesWithIntrinsicBounds(R.drawable.not_done, 0, 0, 0);
        if (!z) {
            setActiveStep(this.mRegisteredCloudView);
        }
    }

    private boolean isPhoneConnected() {
        return this.mBluetoothStatus == 2;
    }

    private boolean isPhonePaired() {
        return !TextUtils.isEmpty(getSharedPreferences(DevmHelper.BTINFO_PREF_FILE_NAME, 0).getString(DevmHelper.BTINFO_PREF_BT_ADDR_KEY, ""));
    }

    private boolean isTetheringConnected() {
        NetworkInfo activeNetworkInfo = ((ConnectivityManager) getSystemService("connectivity")).getActiveNetworkInfo();
        return activeNetworkInfo != null && activeNetworkInfo.isConnected();
    }

    private boolean isTetheringEnabled() {
        return PreferenceManager.getDefaultSharedPreferences(this).getBoolean(getString(R.string.bt_tethering), false);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openBluetoothActivity() {
        startActivity(new Intent(this, (Class<?>) BluetoothActivity.class));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openDevicePropertiesActivity() {
        String string = getSharedPreferences(DevmHelper.BTINFO_PREF_FILE_NAME, 0).getString(DevmHelper.BTINFO_PREF_BT_ADDR_KEY, "");
        Intent intent = new Intent(this, (Class<?>) BluetoothDevicePropertiesActivity.class);
        intent.putExtra(getString(R.string.bt_device_info_extra), string);
        startActivity(intent);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void releaseLock() {
        this.mDevm.releaseLock();
    }

    private void setActiveStep(TextView textView) {
        for (TextView textView2 : this.mTextViewArray) {
            if (textView2.equals(textView)) {
                textView2.setTypeface(null, 1);
                textView2.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 2.0f));
                textView2.setBackgroundResource(R.drawable.sync_status_text_view);
                textView2.setCompoundDrawablesWithIntrinsicBounds(R.drawable.current_action, 0, 0, 0);
                textView2.setEnabled(true);
            } else {
                textView2.setTypeface(null, 0);
                textView2.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1.3f));
                textView2.setBackgroundResource(0);
                textView2.setEnabled(false);
            }
        }
    }

    private void showError() {
        Animation loadAnimation = AnimationUtils.loadAnimation(this, R.anim.slide_in);
        if (!$assertionsDisabled && loadAnimation == null) {
            throw new AssertionError();
        }
        this.mGeneralErrorView.startAnimation(loadAnimation);
        this.mGeneralErrorView.setVisibility(0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showInstructionsActivity() {
        startActivity(new Intent(this, (Class<?>) RegisterInstructionsActivity.class));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void turnBluetoothOn() {
        new Timer().schedule(new TimerTask() { // from class: it.kynetics.imwatch.iws.activities.SyncStatusActivity.6
            @Override // java.util.TimerTask, java.lang.Runnable
            public void run() {
                SyncStatusActivity.this.acquireLock();
                SyncStatusActivity.this.mDevm.powerOnDevice();
                SyncStatusActivity.this.releaseLock();
                SharedPreferences.Editor edit = PreferenceManager.getDefaultSharedPreferences(SyncStatusActivity.this).edit();
                edit.putBoolean(SyncStatusActivity.this.getString(R.string.bt_enabled), true);
                edit.commit();
            }
        }, 0L);
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.sync_status_activity);
        this.mCloudRegistered = getIntent().getBooleanExtra("KEY_CLOUD_REGISTERED", false);
        this.mBluetoothStatusView = (TextView) findViewById(R.id.sync_status_bluetooth);
        this.mBluetoothStatusView.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.SyncStatusActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SyncStatusActivity.this.mBluetoothStatusView.setText(SyncStatusActivity.this.getString(R.string.sync_status_bluetooth_turning_on));
                SyncStatusActivity.this.turnBluetoothOn();
            }
        });
        this.mPhoneStatusView = (TextView) findViewById(R.id.sync_status_phone_status);
        this.mPhoneStatusView.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.SyncStatusActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SyncStatusActivity.this.openBluetoothActivity();
            }
        });
        this.mTetheringStatusView = (TextView) findViewById(R.id.sync_status_tethering);
        this.mTetheringStatusView.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.SyncStatusActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SyncStatusActivity.this.openDevicePropertiesActivity();
            }
        });
        this.mRegisteredCloudView = (TextView) findViewById(R.id.sync_status_registered);
        this.mRegisteredCloudView.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.SyncStatusActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SyncStatusActivity.this.showInstructionsActivity();
            }
        });
        this.mGeneralErrorView = (TextView) findViewById(R.id.sync_status_general_error);
        this.mTextViewArray = new TextView[]{this.mBluetoothStatusView, this.mPhoneStatusView, this.mTetheringStatusView, this.mRegisteredCloudView};
        for (TextView textView : this.mTextViewArray) {
            textView.setEnabled(false);
        }
        try {
            this.mDevm = new DEVM((DEVM.EventCallback) null, (DEVM.AuthenticationCallback) null);
        } catch (BluetopiaPMException e) {
            if (DEBUG) {
                Log.e(TAG, "ERROR", e);
            }
            showError();
        }
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        acquireLock();
        this.mDevm.dispose();
        releaseLock();
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        this.mCloudRegistered = getIntent().getBooleanExtra("KEY_CLOUD_REGISTERED", false);
        checkStatus();
        super.onNewIntent(intent);
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        unregisterReceiver(this.mBluetoothReceiver);
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        IntentFilter intentFilter = new IntentFilter(BLUETOOTH_STATE_CHANGED_ACTION);
        IntentFilter intentFilter2 = new IntentFilter(ACTION_PAN_STATUS_CHANGE);
        IntentFilter intentFilter3 = new IntentFilter(ACTION_WATCH_REGISTERED);
        registerReceiver(this.mBluetoothReceiver, intentFilter);
        registerReceiver(this.mBluetoothReceiver, intentFilter2);
        registerReceiver(this.mBluetoothReceiver, intentFilter3);
        checkStatus();
    }
}
