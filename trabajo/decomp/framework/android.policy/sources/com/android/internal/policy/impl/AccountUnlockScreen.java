package com.android.internal.policy.impl;

import android.R;
import android.accounts.AccountsServiceConstants;
import android.accounts.IAccountsService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Rect;
import android.os.IBinder;
import android.os.RemoteException;
import android.text.Editable;
import android.text.InputFilter;
import android.text.LoginFilter;
import android.text.TextWatcher;
import android.util.Log;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.TextView;
import com.android.internal.widget.LockPatternUtils;

/* loaded from: classes.dex */
public class AccountUnlockScreen extends RelativeLayout implements KeyguardScreen, View.OnClickListener, ServiceConnection, TextWatcher {
    private static final int AWAKE_POKE_MILLIS = 30000;
    private static final String LOCK_PATTERN_CLASS = "com.android.settings.ChooseLockPattern";
    private static final String LOCK_PATTERN_PACKAGE = "com.android.settings";
    private IAccountsService mAccountsService;
    private final KeyguardScreenCallback mCallback;
    private Button mEmergencyCall;
    private TextView mInstructions;
    private final LockPatternUtils mLockPatternUtils;
    private EditText mLogin;
    private Button mOk;
    private EditText mPassword;
    private TextView mTopHeader;

    public AccountUnlockScreen(Context context, KeyguardScreenCallback callback, LockPatternUtils lockPatternUtils) {
        super(context);
        this.mCallback = callback;
        this.mLockPatternUtils = lockPatternUtils;
        LayoutInflater.from(context).inflate(R.layout.alert_dialog_leanback_button_panel_side, (ViewGroup) this, true);
        this.mTopHeader = (TextView) findViewById(R.id.KEYCODE_VIDEO_APP_2);
        this.mInstructions = (TextView) findViewById(R.id.KEYCODE_VIDEO_APP_4);
        this.mLogin = (EditText) findViewById(R.id.KEYCODE_VIDEO_APP_5);
        this.mLogin.setFilters(new InputFilter[]{new LoginFilter.UsernameFilterGeneric()});
        this.mLogin.addTextChangedListener(this);
        this.mPassword = (EditText) findViewById(R.id.KEYCODE_VIDEO_APP_6);
        this.mPassword.addTextChangedListener(this);
        this.mOk = (Button) findViewById(R.id.KEYCODE_VIDEO_APP_7);
        this.mOk.setOnClickListener(this);
        this.mEmergencyCall = (Button) findViewById(R.id.KEYCODE_VIDEO_APP_1);
        this.mEmergencyCall.setOnClickListener(this);
        Log.v("AccountUnlockScreen", "debug: Connecting to accounts service");
        boolean connected = this.mContext.bindService(AccountsServiceConstants.SERVICE_INTENT, this, 1);
        if (!connected) {
            Log.v("AccountUnlockScreen", "debug: Couldn't connect to accounts service");
            throw new IllegalStateException("couldn't bind to accounts service");
        }
    }

    @Override // android.text.TextWatcher
    public void afterTextChanged(Editable s) {
    }

    @Override // android.text.TextWatcher
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override // android.text.TextWatcher
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        this.mCallback.pokeWakelock(AWAKE_POKE_MILLIS);
    }

    @Override // android.view.ViewGroup
    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        return this.mLogin.requestFocus(direction, previouslyFocusedRect);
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
        this.mLogin.setText("");
        this.mPassword.setText("");
        this.mLogin.requestFocus();
    }

    @Override // com.android.internal.policy.impl.KeyguardScreen
    public void cleanUp() {
        this.mContext.unbindService(this);
    }

    @Override // android.view.View.OnClickListener
    public void onClick(View v) {
        this.mCallback.pokeWakelock();
        if (v == this.mOk) {
            if (checkPassword()) {
                this.mLockPatternUtils.setPermanentlyLocked(false);
                Intent intent = new Intent();
                intent.setClassName(LOCK_PATTERN_PACKAGE, LOCK_PATTERN_CLASS);
                intent.setFlags(268435456);
                this.mContext.startActivity(intent);
                this.mCallback.keyguardDone(true);
            } else {
                this.mInstructions.setText(R.string.config_defaultContextualSearchEnabled);
                this.mPassword.setText("");
            }
        }
        if (v == this.mEmergencyCall) {
            this.mCallback.takeEmergencyCallAction();
        }
    }

    @Override // android.view.ViewGroup, android.view.View
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() != 0 || event.getKeyCode() != 4) {
            return super.dispatchKeyEvent(event);
        }
        this.mCallback.goToLockScreen();
        return true;
    }

    private String findIntendedAccount(String username) {
        int i;
        try {
            String[] accounts = this.mAccountsService.getAccounts();
            if (accounts == null) {
                return null;
            }
            String bestAccount = null;
            int bestScore = 0;
            for (String a : accounts) {
                int score = 0;
                if (username.equals(a)) {
                    score = 4;
                } else if (username.equalsIgnoreCase(a)) {
                    score = 3;
                } else if (username.indexOf(64) < 0 && (i = a.indexOf(64)) >= 0) {
                    String aUsername = a.substring(0, i);
                    if (username.equals(aUsername)) {
                        score = 2;
                    } else if (username.equalsIgnoreCase(aUsername)) {
                        score = 1;
                    }
                }
                if (score > bestScore) {
                    bestAccount = a;
                    bestScore = score;
                } else if (score == bestScore) {
                    bestAccount = null;
                }
            }
            return bestAccount;
        } catch (RemoteException e) {
            return null;
        }
    }

    private boolean checkPassword() {
        String login = this.mLogin.getText().toString();
        String password = this.mPassword.getText().toString();
        try {
            String account = findIntendedAccount(login);
            if (account == null) {
                return false;
            }
            return this.mAccountsService.shouldUnlock(account, password);
        } catch (RemoteException e) {
            return false;
        }
    }

    @Override // android.content.ServiceConnection
    public void onServiceConnected(ComponentName name, IBinder service) {
        Log.v("AccountUnlockScreen", "debug: About to grab as interface");
        this.mAccountsService = IAccountsService.Stub.asInterface(service);
    }

    @Override // android.content.ServiceConnection
    public void onServiceDisconnected(ComponentName name) {
        this.mAccountsService = null;
    }
}
