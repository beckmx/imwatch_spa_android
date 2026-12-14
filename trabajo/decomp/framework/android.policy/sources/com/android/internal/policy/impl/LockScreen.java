package com.android.internal.policy.impl;

import android.R;
import android.content.Context;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.android.internal.policy.impl.KeyguardUpdateMonitor;
import com.android.internal.telephony.IccCard;
import com.android.internal.widget.LockPatternUtils;
import java.util.Date;

/* loaded from: classes.dex */
class LockScreen extends LinearLayout implements KeyguardScreen, KeyguardUpdateMonitor.InfoCallback, KeyguardUpdateMonitor.SimStateCallback, KeyguardUpdateMonitor.ConfigurationChangeCallback {
    private View mAlarmSpacer;
    private TextView mAlarmText;
    private ViewGroup mBatteryInfoGroup;
    private ImageView mBatteryInfoIcon;
    private View mBatteryInfoSpacer;
    private TextView mBatteryInfoText;
    private int mBatteryLevel;
    private final KeyguardScreenCallback mCallback;
    private TextView mDate;
    private Button mEmergencyCallButton;
    private TextView mHeaderSimBad1;
    private TextView mHeaderSimBad2;
    private TextView mHeaderSimOk1;
    private TextView mHeaderSimOk2;
    private TextView mLockInstructions;
    private final LockPatternUtils mLockPatternUtils;
    private ViewGroup mNextAlarmGroup;
    private View[] mOnlyVisibleWhenSimNotOk;
    private View[] mOnlyVisibleWhenSimOk;
    private boolean mPluggedIn;
    private ViewGroup mScreenLockedMessageGroup;
    private boolean mShowingBatteryInfo;
    private boolean mSimOk;
    private TextView mTime;
    private final KeyguardUpdateMonitor mUpdateMonitor;

    LockScreen(Context context, LockPatternUtils lockPatternUtils, KeyguardUpdateMonitor updateMonitor, KeyguardScreenCallback callback) {
        super(context);
        this.mSimOk = true;
        this.mShowingBatteryInfo = false;
        this.mPluggedIn = false;
        this.mBatteryLevel = 100;
        this.mLockPatternUtils = lockPatternUtils;
        this.mUpdateMonitor = updateMonitor;
        this.mCallback = callback;
        LayoutInflater inflater = LayoutInflater.from(context);
        inflater.inflate(R.layout.alert_dialog_material, (ViewGroup) this, true);
        this.mSimOk = isSimOk(updateMonitor.getSimState());
        this.mShowingBatteryInfo = updateMonitor.shouldShowBatteryInfo();
        this.mPluggedIn = updateMonitor.isDevicePluggedIn();
        this.mBatteryLevel = updateMonitor.getBatteryLevel();
        this.mHeaderSimOk1 = (TextView) findViewById(R.id.KEYCODE_VIDEO_APP_8);
        this.mHeaderSimOk2 = (TextView) findViewById(R.id.KEYCODE_VOICE_ASSIST);
        this.mHeaderSimBad1 = (TextView) findViewById(R.id.KEYCODE_VOLUME_DOWN);
        this.mHeaderSimBad2 = (TextView) findViewById(R.id.KEYCODE_VOLUME_MUTE);
        this.mTime = (TextView) findViewById(R.id.inputExtractAction);
        this.mDate = (TextView) findViewById(R.id.accessibilityActionShowTextSuggestions);
        this.mBatteryInfoGroup = (ViewGroup) findViewById(R.id.KEYCODE_VOLUME_UP);
        this.mBatteryInfoIcon = (ImageView) findViewById(R.id.KEYCODE_W);
        this.mBatteryInfoText = (TextView) findViewById(R.id.KEYCODE_WINDOW);
        this.mBatteryInfoSpacer = findViewById(R.id.KEYCODE_X);
        this.mNextAlarmGroup = (ViewGroup) findViewById(R.id.KEYCODE_Y);
        this.mAlarmText = (TextView) findViewById(R.id.KEYCODE_YEN);
        this.mAlarmSpacer = findViewById(R.id.KEYCODE_Z);
        this.mScreenLockedMessageGroup = (ViewGroup) findViewById(R.id.KEYCODE_ZENKAKU_HANKAKU);
        this.mLockInstructions = (TextView) findViewById(R.id.KEYCODE_ZOOM_IN);
        this.mEmergencyCallButton = (Button) findViewById(R.id.KEYCODE_ZOOM_OUT);
        this.mEmergencyCallButton.setOnClickListener(new View.OnClickListener() { // from class: com.android.internal.policy.impl.LockScreen.1
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                LockScreen.this.mCallback.takeEmergencyCallAction();
            }
        });
        this.mOnlyVisibleWhenSimOk = new View[]{this.mHeaderSimOk1, this.mHeaderSimOk2, this.mBatteryInfoGroup, this.mBatteryInfoSpacer, this.mNextAlarmGroup, this.mAlarmSpacer, this.mScreenLockedMessageGroup, this.mLockInstructions};
        this.mOnlyVisibleWhenSimNotOk = new View[]{this.mHeaderSimBad1, this.mHeaderSimBad2, this.mEmergencyCallButton};
        setFocusable(true);
        setFocusableInTouchMode(true);
        setDescendantFocusability(393216);
        refreshBatteryDisplay();
        refreshAlarmDisplay();
        refreshTimeAndDateDisplay();
        refreshUnlockIntructions();
        refreshViewsWRTSimOk();
        refreshSimOkHeaders(this.mUpdateMonitor.getTelephonyPlmn(), this.mUpdateMonitor.getTelephonySpn());
        updateMonitor.registerInfoCallback(this);
        updateMonitor.registerSimStateCallback(this);
        updateMonitor.registerConfigurationChangeCallback(this);
    }

    @Override // android.view.View, android.view.KeyEvent.Callback
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == 82) {
            this.mCallback.goToUnlockScreen();
            return false;
        }
        return false;
    }

    private void refreshViewsWRTSimOk() {
        if (this.mSimOk) {
            for (int i = 0; i < this.mOnlyVisibleWhenSimOk.length; i++) {
                View view = this.mOnlyVisibleWhenSimOk[i];
                if (view == null) {
                    throw new RuntimeException("index " + i + " null");
                }
                view.setVisibility(0);
            }
            for (int i2 = 0; i2 < this.mOnlyVisibleWhenSimNotOk.length; i2++) {
                View view2 = this.mOnlyVisibleWhenSimNotOk[i2];
                view2.setVisibility(8);
            }
            refreshSimOkHeaders(this.mUpdateMonitor.getTelephonyPlmn(), this.mUpdateMonitor.getTelephonySpn());
            refreshAlarmDisplay();
            refreshBatteryDisplay();
            return;
        }
        for (int i3 = 0; i3 < this.mOnlyVisibleWhenSimOk.length; i3++) {
            View view3 = this.mOnlyVisibleWhenSimOk[i3];
            view3.setVisibility(8);
        }
        for (int i4 = 0; i4 < this.mOnlyVisibleWhenSimNotOk.length; i4++) {
            View view4 = this.mOnlyVisibleWhenSimNotOk[i4];
            view4.setVisibility(0);
        }
        refreshSimBadInfo();
    }

    private void refreshSimBadInfo() {
        IccCard.State simState = this.mUpdateMonitor.getSimState();
        if (simState == IccCard.State.PUK_REQUIRED) {
            this.mHeaderSimBad1.setText(R.string.config_defaultAccessibilityService);
            this.mHeaderSimBad2.setText(R.string.config_defaultAmbientContextConsentComponent);
        } else if (simState == IccCard.State.ABSENT) {
            this.mHeaderSimBad1.setText(R.string.config_dataUsageSummaryComponent);
            this.mHeaderSimBad2.setVisibility(8);
        } else {
            this.mHeaderSimBad1.setVisibility(8);
            this.mHeaderSimBad2.setVisibility(8);
        }
    }

    private void refreshUnlockIntructions() {
        if (this.mLockPatternUtils.isLockPatternEnabled() || this.mUpdateMonitor.getSimState() == IccCard.State.PIN_REQUIRED || this.mUpdateMonitor.getSimState() == IccCard.State.ABSENT) {
            this.mLockInstructions.setText(R.string.config_controlsPackage);
        } else {
            this.mLockInstructions.setText(R.string.config_credentialManagerReceiverComponent);
        }
    }

    private void refreshAlarmDisplay() {
        String nextAlarmText = this.mLockPatternUtils.getNextAlarm();
        CharSequence plmn = this.mUpdateMonitor.getTelephonyPlmn();
        boolean showingPlmn = (plmn == null || TextUtils.isEmpty(plmn)) ? false : true;
        boolean wontFit = !this.mUpdateMonitor.isInPortrait() && showingPlmn;
        if (nextAlarmText != null && this.mSimOk && !wontFit) {
            setAlarmInfoVisible(true);
            this.mAlarmText.setText(nextAlarmText);
        } else {
            setAlarmInfoVisible(false);
        }
    }

    private void setAlarmInfoVisible(boolean visible) {
        int visibilityFlag = visible ? 0 : 8;
        this.mNextAlarmGroup.setVisibility(visibilityFlag);
        this.mAlarmSpacer.setVisibility(visibilityFlag);
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.InfoCallback
    public void onRefreshBatteryInfo(boolean showBatteryInfo, boolean pluggedIn, int batteryLevel) {
        this.mShowingBatteryInfo = showBatteryInfo;
        this.mPluggedIn = pluggedIn;
        this.mBatteryLevel = batteryLevel;
        refreshBatteryDisplay();
    }

    private void refreshBatteryDisplay() {
        if (!this.mShowingBatteryInfo || !this.mSimOk) {
            this.mBatteryInfoGroup.setVisibility(8);
            this.mBatteryInfoSpacer.setVisibility(8);
            return;
        }
        this.mBatteryInfoGroup.setVisibility(0);
        this.mBatteryInfoSpacer.setVisibility(0);
        if (this.mPluggedIn) {
            this.mBatteryInfoIcon.setImageResource(R.drawable.ic_lock_idle_charging);
            if (this.mBatteryLevel >= 100) {
                this.mBatteryInfoText.setText(R.string.config_customResolverActivity);
                return;
            } else {
                this.mBatteryInfoText.setText(getContext().getString(R.string.config_customCountryDetector, Integer.valueOf(this.mBatteryLevel)));
                return;
            }
        }
        this.mBatteryInfoIcon.setImageResource(R.drawable.ic_lock_idle_low_battery);
        this.mBatteryInfoText.setText(R.string.config_customVpnAlwaysOnDisconnectedDialogComponent);
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.InfoCallback
    public void onTimeChanged() {
        refreshTimeAndDateDisplay();
    }

    private void refreshTimeAndDateDisplay() {
        Date now = new Date();
        this.mTime.setText(DateFormat.getTimeFormat(getContext()).format(now));
        this.mDate.setText(DateFormat.getDateFormat(getContext()).format(now));
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.InfoCallback
    public void onRefreshCarrierInfo(CharSequence plmn, CharSequence spn) {
        refreshSimOkHeaders(plmn, spn);
        refreshAlarmDisplay();
    }

    private void refreshSimOkHeaders(CharSequence plmn, CharSequence spn) {
        IccCard.State simState = this.mUpdateMonitor.getSimState();
        if (simState == IccCard.State.READY) {
            if (plmn != null && !TextUtils.isEmpty(plmn)) {
                this.mHeaderSimOk1.setVisibility(0);
                this.mHeaderSimOk1.setText(plmn);
            } else {
                this.mHeaderSimOk1.setVisibility(8);
            }
            if (spn != null && !TextUtils.isEmpty(spn)) {
                this.mHeaderSimOk2.setVisibility(0);
                this.mHeaderSimOk2.setText(spn);
                return;
            } else {
                this.mHeaderSimOk2.setVisibility(8);
                return;
            }
        }
        if (simState == IccCard.State.PIN_REQUIRED) {
            this.mHeaderSimOk1.setVisibility(0);
            this.mHeaderSimOk1.setText(R.string.config_defaultAmbientContextDetectionService);
            this.mHeaderSimOk2.setVisibility(8);
        } else if (simState == IccCard.State.ABSENT) {
            this.mHeaderSimOk1.setVisibility(0);
            this.mHeaderSimOk1.setText(R.string.config_customVpnConfirmDialogComponent);
            this.mHeaderSimOk2.setVisibility(8);
        } else if (simState == IccCard.State.NETWORK_LOCKED) {
            this.mHeaderSimOk1.setVisibility(0);
            this.mHeaderSimOk1.setText(R.string.config_defaultAccessibilityNotificationSound);
            this.mHeaderSimOk2.setVisibility(8);
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.SimStateCallback
    public void onSimStateChanged(IccCard.State simState) {
        this.mSimOk = isSimOk(simState);
        refreshViewsWRTSimOk();
        refreshUnlockIntructions();
    }

    private boolean isSimOk(IccCard.State simState) {
        boolean missingAndNotProvisioned = !this.mUpdateMonitor.isDeviceProvisioned() && simState == IccCard.State.ABSENT;
        return (missingAndNotProvisioned || simState == IccCard.State.PUK_REQUIRED) ? false : true;
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.ConfigurationChangeCallback
    public void onOrientationChange(boolean inPortrait) {
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.ConfigurationChangeCallback
    public void onKeyboardChange(boolean isKeyboardOpen) {
        if (isKeyboardOpen) {
            this.mCallback.goToUnlockScreen();
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public boolean needsInput() {
        return false;
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void onPause() {
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void onResume() {
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void cleanUp() {
        this.mUpdateMonitor.removeCallback(this);
    }
}
