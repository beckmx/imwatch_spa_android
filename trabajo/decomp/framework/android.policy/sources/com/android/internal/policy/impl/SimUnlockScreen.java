package com.android.internal.policy.impl;

import android.R;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.text.Editable;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.android.internal.policy.impl.KeyguardUpdateMonitor;
import com.android.internal.telephony.ITelephony;

/* loaded from: classes.dex */
public class SimUnlockScreen extends LinearLayout implements KeyguardScreen, View.OnClickListener, KeyguardUpdateMonitor.ConfigurationChangeCallback {
    private static final char[] DIGITS = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9'};
    private static final int DIGIT_PRESS_WAKE_MILLIS = 5000;
    private View mBackSpaceButton;
    private final KeyguardScreenCallback mCallback;
    private final boolean mCreatedWithKeyboardOpen;
    private TextView mEmergencyCallButton;
    private int mEnteredDigits;
    private final int[] mEnteredPin;
    private TextView mHeaderText;
    private TextView mOkButton;
    private TextView mPinText;
    private ProgressDialog mSimUnlockProgressDialog;
    private final KeyguardUpdateMonitor mUpdateMonitor;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public SimUnlockScreen(Context context, KeyguardUpdateMonitor updateMonitor, KeyguardScreenCallback callback) {
        super(context);
        this.mEnteredPin = new int[]{0, 0, 0, 0, 0, 0, 0, 0};
        this.mEnteredDigits = 0;
        this.mSimUnlockProgressDialog = null;
        this.mUpdateMonitor = updateMonitor;
        this.mCallback = callback;
        this.mCreatedWithKeyboardOpen = this.mUpdateMonitor.isKeyboardOpen();
        if (this.mCreatedWithKeyboardOpen) {
            LayoutInflater.from(context).inflate(R.layout.alert_dialog_progress, (ViewGroup) this, true);
        } else {
            LayoutInflater.from(context).inflate(R.layout.alert_dialog_progress_holo, (ViewGroup) this, true);
            new TouchInput();
        }
        this.mHeaderText = (TextView) findViewById(R.id.aboveThumb);
        this.mPinText = (TextView) findViewById(R.id.SHIFT);
        this.mBackSpaceButton = findViewById(R.id.SYM);
        this.mBackSpaceButton.setOnClickListener(this);
        this.mEmergencyCallButton = (TextView) findViewById(R.id.KEYCODE_VIDEO_APP_1);
        this.mOkButton = (TextView) findViewById(R.id.KEYCODE_VIDEO_APP_7);
        this.mHeaderText.setText(R.string.config_carrierAppInstallDialogComponent);
        this.mPinText.setFocusable(false);
        this.mEmergencyCallButton.setOnClickListener(this);
        this.mOkButton.setOnClickListener(this);
        this.mUpdateMonitor.registerConfigurationChangeCallback(this);
        setFocusableInTouchMode(true);
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public boolean needsInput() {
        return true;
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void onPause() {
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void onResume() {
        this.mHeaderText.setText(R.string.config_carrierAppInstallDialogComponent);
        this.mPinText.setText("");
        this.mEnteredDigits = 0;
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void cleanUp() {
        if (this.mSimUnlockProgressDialog != null) {
            this.mSimUnlockProgressDialog.hide();
        }
        this.mUpdateMonitor.removeCallback(this);
    }

    private abstract class CheckSimPin extends Thread {
        private final String mPin;

        abstract void onSimLockChangedResponse(boolean z);

        protected CheckSimPin(String pin) {
            this.mPin = pin;
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            try {
                final boolean result = ITelephony.Stub.asInterface(ServiceManager.checkService("phone")).supplyPin(this.mPin);
                SimUnlockScreen.this.post(new Runnable() { // from class: com.android.internal.policy.impl.SimUnlockScreen.CheckSimPin.1
                    @Override // java.lang.Runnable
                    public void run() {
                        CheckSimPin.this.onSimLockChangedResponse(result);
                    }
                });
            } catch (RemoteException e) {
                SimUnlockScreen.this.post(new Runnable() { // from class: com.android.internal.policy.impl.SimUnlockScreen.CheckSimPin.2
                    @Override // java.lang.Runnable
                    public void run() {
                        CheckSimPin.this.onSimLockChangedResponse(false);
                    }
                });
            }
        }
    }

    @Override // android.view.View.OnClickListener
    public void onClick(View v) {
        if (v == this.mBackSpaceButton) {
            Editable digits = this.mPinText.getEditableText();
            int len = digits.length();
            if (len > 0) {
                digits.delete(len - 1, len);
                this.mEnteredDigits--;
            }
            this.mCallback.pokeWakelock();
            return;
        }
        if (v == this.mEmergencyCallButton) {
            this.mCallback.takeEmergencyCallAction();
        } else if (v == this.mOkButton) {
            checkPin();
        }
    }

    private Dialog getSimUnlockProgressDialog() {
        if (this.mSimUnlockProgressDialog == null) {
            this.mSimUnlockProgressDialog = new ProgressDialog(this.mContext);
            this.mSimUnlockProgressDialog.setMessage(this.mContext.getString(R.string.config_defaultAppPredictionService));
            this.mSimUnlockProgressDialog.setIndeterminate(true);
            this.mSimUnlockProgressDialog.setCancelable(false);
            this.mSimUnlockProgressDialog.getWindow().setType(2009);
            this.mSimUnlockProgressDialog.getWindow().setFlags(4, 4);
        }
        return this.mSimUnlockProgressDialog;
    }

    /* JADX WARN: Type inference failed for: r0v2, types: [com.android.internal.policy.impl.SimUnlockScreen$1] */
    private void checkPin() {
        if (this.mEnteredDigits < 4) {
            this.mHeaderText.setText(R.string.PERSOSUBSTATE_SIM_NS_SP_ENTRY);
            this.mPinText.setText("");
            this.mEnteredDigits = 0;
            this.mCallback.pokeWakelock();
            return;
        }
        getSimUnlockProgressDialog().show();
        new CheckSimPin(this.mPinText.getText().toString()) { // from class: com.android.internal.policy.impl.SimUnlockScreen.1
            @Override // com.android.internal.policy.impl.SimUnlockScreen.CheckSimPin
            void onSimLockChangedResponse(boolean success) {
                if (SimUnlockScreen.this.mSimUnlockProgressDialog != null) {
                    SimUnlockScreen.this.mSimUnlockProgressDialog.hide();
                }
                if (success) {
                    SimUnlockScreen.this.mUpdateMonitor.reportSimPinUnlocked();
                    SimUnlockScreen.this.mCallback.goToUnlockScreen();
                } else {
                    SimUnlockScreen.this.mHeaderText.setText(R.string.config_chooseAccountActivity);
                    SimUnlockScreen.this.mPinText.setText("");
                    SimUnlockScreen.this.mEnteredDigits = 0;
                    SimUnlockScreen.this.mCallback.pokeWakelock();
                }
            }
        }.start();
    }

    @Override // android.view.View, android.view.KeyEvent.Callback
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == 4) {
            this.mCallback.goToLockScreen();
            return true;
        }
        char match = event.getMatch(DIGITS);
        if (match != 0) {
            reportDigit(match - '0');
            return true;
        }
        if (keyCode == 67) {
            if (this.mEnteredDigits > 0) {
                this.mPinText.onKeyDown(keyCode, event);
                this.mEnteredDigits--;
            }
            return true;
        }
        if (keyCode == 66) {
            checkPin();
            return true;
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void reportDigit(int digit) {
        if (this.mEnteredDigits == 0) {
            this.mPinText.setText("");
        }
        if (this.mEnteredDigits != 8) {
            this.mPinText.append(Integer.toString(digit));
            int[] iArr = this.mEnteredPin;
            int i = this.mEnteredDigits;
            this.mEnteredDigits = i + 1;
            iArr[i] = digit;
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.ConfigurationChangeCallback
    public void onOrientationChange(boolean inPortrait) {
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.ConfigurationChangeCallback
    public void onKeyboardChange(boolean isKeyboardOpen) {
        if (isKeyboardOpen != this.mCreatedWithKeyboardOpen) {
            this.mCallback.recreateMe();
        }
    }

    private class TouchInput implements View.OnClickListener {
        private TextView mCancelButton;
        private TextView mEight;
        private TextView mFive;
        private TextView mFour;
        private TextView mNine;
        private TextView mOne;
        private TextView mSeven;
        private TextView mSix;
        private TextView mThree;
        private TextView mTwo;
        private TextView mZero;

        private TouchInput() {
            this.mZero = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_performAction_description);
            this.mOne = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_button_chooser_grid);
            this.mTwo = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_button_prompt);
            this.mThree = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_button_prompt_prologue);
            this.mFour = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_button_target_icon);
            this.mFive = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_button_target_label);
            this.mSix = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_controlScreen_description);
            this.mSeven = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_controlScreen_icon);
            this.mEight = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_controlScreen_title);
            this.mNine = (TextView) SimUnlockScreen.this.findViewById(R.id.accessibility_magnification_thumbnail_view);
            this.mCancelButton = (TextView) SimUnlockScreen.this.findViewById(R.id.KEYCODE_TV_POWER);
            this.mZero.setText("0");
            this.mOne.setText("1");
            this.mTwo.setText("2");
            this.mThree.setText("3");
            this.mFour.setText("4");
            this.mFive.setText("5");
            this.mSix.setText("6");
            this.mSeven.setText("7");
            this.mEight.setText("8");
            this.mNine.setText("9");
            this.mZero.setOnClickListener(this);
            this.mOne.setOnClickListener(this);
            this.mTwo.setOnClickListener(this);
            this.mThree.setOnClickListener(this);
            this.mFour.setOnClickListener(this);
            this.mFive.setOnClickListener(this);
            this.mSix.setOnClickListener(this);
            this.mSeven.setOnClickListener(this);
            this.mEight.setOnClickListener(this);
            this.mNine.setOnClickListener(this);
            this.mCancelButton.setOnClickListener(this);
        }

        @Override // android.view.View.OnClickListener
        public void onClick(View v) {
            if (v == this.mCancelButton) {
                SimUnlockScreen.this.mCallback.goToLockScreen();
                return;
            }
            int digit = checkDigit(v);
            if (digit >= 0) {
                SimUnlockScreen.this.mCallback.pokeWakelock(SimUnlockScreen.DIGIT_PRESS_WAKE_MILLIS);
                SimUnlockScreen.this.reportDigit(digit);
            }
        }

        private int checkDigit(View v) {
            if (v == this.mZero) {
                return 0;
            }
            if (v == this.mOne) {
                return 1;
            }
            if (v == this.mTwo) {
                return 2;
            }
            if (v == this.mThree) {
                return 3;
            }
            if (v == this.mFour) {
                return 4;
            }
            if (v == this.mFive) {
                return 5;
            }
            if (v == this.mSix) {
                return 6;
            }
            if (v == this.mSeven) {
                return 7;
            }
            if (v == this.mEight) {
                return 8;
            }
            if (v != this.mNine) {
                return -1;
            }
            return 9;
        }
    }
}
