package com.android.internal.policy.impl;

import android.R;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import com.android.internal.policy.impl.KeyguardUpdateMonitor;
import com.android.internal.widget.LinearLayoutWithDefaultTouchRecepient;
import com.android.internal.widget.LockPatternUtils;
import com.android.internal.widget.LockPatternView;
import java.util.List;

/* loaded from: classes.dex */
class UnlockScreen extends LinearLayoutWithDefaultTouchRecepient implements KeyguardScreen, KeyguardUpdateMonitor.ConfigurationChangeCallback {
    private static final int PATTERN_CLEAR_TIMEOUT_MS = 2000;
    private static final String TAG = "UnlockScreen";
    private static final int UNLOCK_PATTERN_WAKE_INTERVAL_MS = 7000;
    private final KeyguardScreenCallback mCallback;
    private Runnable mCancelPatternRunnable;
    private CountDownTimer mCountdownTimer;
    private boolean mCreatedInPortrait;
    private int mFailedPatternAttemptsSinceLastTimeout;
    private ViewGroup mFooterForgotPattern;
    private ViewGroup mFooterNormal;
    private Button mForgotPatternButton;
    private long mLastPokeTime;
    private final LockPatternUtils mLockPatternUtils;
    private LockPatternView mLockPatternView;
    private ServiceConnection mServiceConnection;
    private int mTotalFailedPatternAttempts;
    private TextView mUnlockHeader;
    private ImageView mUnlockIcon;
    private final KeyguardUpdateMonitor mUpdateMonitor;

    enum FooterMode {
        Normal,
        ForgotLockPattern,
        VerifyUnlocked
    }

    static /* synthetic */ int access$708(UnlockScreen x0) {
        int i = x0.mTotalFailedPatternAttempts;
        x0.mTotalFailedPatternAttempts = i + 1;
        return i;
    }

    static /* synthetic */ int access$808(UnlockScreen x0) {
        int i = x0.mFailedPatternAttemptsSinceLastTimeout;
        x0.mFailedPatternAttemptsSinceLastTimeout = i + 1;
        return i;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateFooter(FooterMode mode) {
        switch (mode) {
            case Normal:
                this.mFooterNormal.setVisibility(0);
                this.mFooterForgotPattern.setVisibility(8);
                break;
            case ForgotLockPattern:
                this.mFooterNormal.setVisibility(8);
                this.mFooterForgotPattern.setVisibility(0);
                break;
            case VerifyUnlocked:
                this.mFooterNormal.setVisibility(8);
                this.mFooterForgotPattern.setVisibility(8);
                break;
        }
    }

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    /* JADX WARN: Multi-variable type inference failed */
    UnlockScreen(Context context, LockPatternUtils lockPatternUtils, KeyguardUpdateMonitor updateMonitor, KeyguardScreenCallback callback, int totalFailedAttempts) {
        super(context);
        this.mFailedPatternAttemptsSinceLastTimeout = 0;
        this.mTotalFailedPatternAttempts = 0;
        this.mCountdownTimer = null;
        this.mLastPokeTime = -7000L;
        this.mCancelPatternRunnable = new Runnable() { // from class: com.android.internal.policy.impl.UnlockScreen.1
            @Override // java.lang.Runnable
            public void run() {
                UnlockScreen.this.mLockPatternView.clearPattern();
            }
        };
        this.mLockPatternUtils = lockPatternUtils;
        this.mUpdateMonitor = updateMonitor;
        this.mCallback = callback;
        this.mTotalFailedPatternAttempts = totalFailedAttempts;
        this.mFailedPatternAttemptsSinceLastTimeout = totalFailedAttempts % 5;
        if (this.mUpdateMonitor.isInPortrait()) {
            LayoutInflater.from(context).inflate(R.layout.alert_dialog_title_material, (ViewGroup) this, true);
        } else {
            LayoutInflater.from(context).inflate(R.layout.alert_dialog_progress_material, (ViewGroup) this, true);
        }
        this.mUnlockIcon = (ImageView) findViewById(R.id.accessibility_performAction_title);
        this.mLockPatternView = findViewById(R.id.accessibility_permission_enable_uninstall_button);
        this.mUnlockHeader = (TextView) findViewById(R.id.aboveThumb);
        this.mUnlockHeader.setText(R.string.config_customAdbPublicKeyConfirmationComponent);
        this.mFooterNormal = (ViewGroup) findViewById(R.id.accessibility_permissionDialog_description);
        this.mFooterForgotPattern = (ViewGroup) findViewById(R.id.accessibility_permissionDialog_title);
        View.OnClickListener emergencyClick = new View.OnClickListener() { // from class: com.android.internal.policy.impl.UnlockScreen.2
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                UnlockScreen.this.mCallback.takeEmergencyCallAction();
            }
        };
        Button emergencyAlone = (Button) findViewById(R.id.accessibility_permissionDialog_icon);
        emergencyAlone.setFocusable(false);
        emergencyAlone.setOnClickListener(emergencyClick);
        Button emergencyTogether = (Button) findViewById(R.id.accessibility_permission_enable_deny_button);
        emergencyTogether.setFocusable(false);
        emergencyTogether.setOnClickListener(emergencyClick);
        this.mForgotPatternButton = (Button) findViewById(R.id.accessibility_permission_enable_allow_button);
        this.mForgotPatternButton.setText(R.string.config_defaultAutofillService);
        this.mForgotPatternButton.setOnClickListener(new View.OnClickListener() { // from class: com.android.internal.policy.impl.UnlockScreen.3
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                UnlockScreen.this.mLockPatternUtils.setPermanentlyLocked(true);
                UnlockScreen.this.mCallback.goToUnlockScreen();
            }
        });
        setDefaultTouchRecepient(this.mLockPatternView);
        this.mLockPatternView.setSaveEnabled(false);
        this.mLockPatternView.setFocusable(false);
        this.mLockPatternView.setOnPatternListener(new UnlockPatternListener());
        this.mLockPatternView.setInStealthMode(!this.mLockPatternUtils.isVisiblePatternEnabled());
        this.mLockPatternView.setTactileFeedbackEnabled(this.mLockPatternUtils.isTactileFeedbackEnabled());
        updateFooter(FooterMode.Normal);
        this.mCreatedInPortrait = updateMonitor.isInPortrait();
        updateMonitor.registerConfigurationChangeCallback(this);
        setFocusableInTouchMode(true);
    }

    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode != 4) {
            return false;
        }
        this.mCallback.goToLockScreen();
        return true;
    }

    public boolean dispatchTouchEvent(MotionEvent ev) {
        boolean result = super.dispatchTouchEvent(ev);
        if (result && SystemClock.elapsedRealtime() - this.mLastPokeTime > 6900) {
            this.mLastPokeTime = SystemClock.elapsedRealtime();
            this.mCallback.pokeWakelock(UNLOCK_PATTERN_WAKE_INTERVAL_MS);
        }
        return result;
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.ConfigurationChangeCallback
    public void onOrientationChange(boolean inPortrait) {
        if (inPortrait != this.mCreatedInPortrait) {
            this.mCallback.recreateMe();
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.ConfigurationChangeCallback
    public void onKeyboardChange(boolean isKeyboardOpen) {
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public boolean needsInput() {
        return false;
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void onPause() {
        if (this.mCountdownTimer != null) {
            this.mCountdownTimer.cancel();
            this.mCountdownTimer = null;
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void onResume() {
        this.mUnlockHeader.setText(R.string.config_customAdbPublicKeyConfirmationComponent);
        this.mUnlockIcon.setVisibility(0);
        this.mLockPatternView.enableInput();
        this.mLockPatternView.setEnabled(true);
        this.mLockPatternView.clearPattern();
        this.mForgotPatternButton.setVisibility(this.mCallback.doesFallbackUnlockScreenExist() ? 0 : 4);
        long deadline = this.mLockPatternUtils.getLockoutAttemptDeadline();
        if (deadline != 0) {
            handleAttemptLockout(deadline);
        }
        if (this.mCallback.isVerifyUnlockOnly()) {
            updateFooter(FooterMode.VerifyUnlocked);
        } else if (this.mTotalFailedPatternAttempts < 5) {
            updateFooter(FooterMode.Normal);
        } else {
            updateFooter(FooterMode.ForgotLockPattern);
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void cleanUp() {
        this.mUpdateMonitor.removeCallback(this);
    }

    private class UnlockPatternListener implements LockPatternView.OnPatternListener {
        private UnlockPatternListener() {
        }

        public void onPatternStart() {
            UnlockScreen.this.mLockPatternView.removeCallbacks(UnlockScreen.this.mCancelPatternRunnable);
        }

        public void onPatternCleared() {
        }

        public void onPatternDetected(List<LockPatternView.Cell> pattern) {
            if (UnlockScreen.this.mLockPatternUtils.checkPattern(pattern)) {
                UnlockScreen.this.mLockPatternView.setDisplayMode(LockPatternView.DisplayMode.Correct);
                UnlockScreen.this.mUnlockIcon.setVisibility(8);
                UnlockScreen.this.mUnlockHeader.setText("");
                UnlockScreen.this.mCallback.keyguardDone(true);
                return;
            }
            UnlockScreen.this.mCallback.pokeWakelock(UnlockScreen.UNLOCK_PATTERN_WAKE_INTERVAL_MS);
            UnlockScreen.this.mLockPatternView.setDisplayMode(LockPatternView.DisplayMode.Wrong);
            if (pattern.size() >= 3) {
                UnlockScreen.access$708(UnlockScreen.this);
                UnlockScreen.access$808(UnlockScreen.this);
                UnlockScreen.this.mCallback.reportFailedPatternAttempt();
            }
            if (UnlockScreen.this.mFailedPatternAttemptsSinceLastTimeout >= 5) {
                long deadline = UnlockScreen.this.mLockPatternUtils.setLockoutAttemptDeadline();
                UnlockScreen.this.handleAttemptLockout(deadline);
            } else {
                UnlockScreen.this.mUnlockIcon.setVisibility(0);
                UnlockScreen.this.mUnlockHeader.setText(R.string.config_customAdbWifiNetworkConfirmationSecondaryUserComponent);
                UnlockScreen.this.mLockPatternView.postDelayed(UnlockScreen.this.mCancelPatternRunnable, 2000L);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Type inference failed for: r0v2, types: [com.android.internal.policy.impl.UnlockScreen$4] */
    public void handleAttemptLockout(long elapsedRealtimeDeadline) {
        this.mLockPatternView.clearPattern();
        this.mLockPatternView.setEnabled(false);
        long elapsedRealtime = SystemClock.elapsedRealtime();
        this.mCountdownTimer = new CountDownTimer(elapsedRealtimeDeadline - elapsedRealtime, 1000L) { // from class: com.android.internal.policy.impl.UnlockScreen.4
            @Override // android.os.CountDownTimer
            public void onTick(long millisUntilFinished) {
                int secondsRemaining = (int) (millisUntilFinished / 1000);
                UnlockScreen.this.mUnlockHeader.setText(UnlockScreen.this.getContext().getString(R.string.config_defaultAugmentedAutofillService, Integer.valueOf(secondsRemaining)));
            }

            @Override // android.os.CountDownTimer
            public void onFinish() {
                UnlockScreen.this.mLockPatternView.setEnabled(true);
                UnlockScreen.this.mUnlockHeader.setText(R.string.config_customAdbPublicKeyConfirmationComponent);
                UnlockScreen.this.mUnlockIcon.setVisibility(0);
                UnlockScreen.this.mFailedPatternAttemptsSinceLastTimeout = 0;
                UnlockScreen.this.updateFooter(FooterMode.ForgotLockPattern);
            }
        }.start();
    }
}
