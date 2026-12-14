package com.android.internal.policy.impl;

import android.R;
import android.app.Dialog;
import android.app.StatusBarManager;
import android.content.Context;
import android.os.Bundle;
import android.os.LocalPowerManager;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import com.android.internal.app.ShutdownThread;
import com.android.internal.telephony.ITelephony;

/* loaded from: classes.dex */
public class PowerDialog extends Dialog implements View.OnClickListener, View.OnKeyListener {
    private static final String TAG = "PowerDialog";
    private static StatusBarManager sStatusBar;
    private Button mKeyguard;
    private Button mPower;
    private LocalPowerManager mPowerManager;
    private Button mRadioPower;
    private Button mSilent;

    public PowerDialog(Context context, LocalPowerManager powerManager) {
        super(context);
        this.mPowerManager = powerManager;
    }

    @Override // android.app.Dialog
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Context context = getContext();
        if (sStatusBar == null) {
            sStatusBar = (StatusBarManager) context.getSystemService("statusbar");
        }
        setContentView(R.layout.app_permission_item_money);
        getWindow().setType(2008);
        getWindow().setFlags(4, 4);
        getWindow().setFlags(131072, 131072);
        setTitle(context.getText(R.string.accessibility_shortcut_single_service_warning));
        this.mKeyguard = (Button) findViewById(R.id.actionDone);
        this.mPower = (Button) findViewById(R.id.actionGo);
        this.mRadioPower = (Button) findViewById(R.id.actionNone);
        this.mSilent = (Button) findViewById(R.id.actionNext);
        if (this.mKeyguard != null) {
            this.mKeyguard.setOnKeyListener(this);
            this.mKeyguard.setOnClickListener(this);
        }
        if (this.mPower != null) {
            this.mPower.setOnClickListener(this);
        }
        if (this.mRadioPower != null) {
            this.mRadioPower.setOnClickListener(this);
        }
        if (this.mSilent != null) {
            this.mSilent.setOnClickListener(this);
            this.mSilent.setVisibility(8);
        }
        CharSequence text = context.getText(R.string.accessibility_shortcut_warning_dialog_title);
        this.mKeyguard.setText(text);
        this.mKeyguard.requestFocus();
        try {
            ITelephony phone = ITelephony.Stub.asInterface(ServiceManager.checkService("phone"));
            if (phone != null) {
                text = phone.isRadioOn() ? context.getText(R.string.accessibility_shortcut_toogle_warning) : context.getText(R.string.accessibility_shortcut_spoken_feedback);
            }
        } catch (RemoteException e) {
        }
        this.mRadioPower.setText(text);
    }

    @Override // android.view.View.OnClickListener
    public void onClick(View v) {
        dismiss();
        if (v == this.mPower) {
            ShutdownThread.shutdown(getContext(), true);
            return;
        }
        if (v == this.mRadioPower) {
            try {
                ITelephony phone = ITelephony.Stub.asInterface(ServiceManager.checkService("phone"));
                if (phone != null) {
                    phone.toggleRadioOnOff();
                    return;
                }
                return;
            } catch (RemoteException e) {
                return;
            }
        }
        if (v != this.mSilent && v == this.mKeyguard && v.isInTouchMode()) {
            dismiss();
            this.mPowerManager.goToSleep(SystemClock.uptimeMillis() + 1);
        }
    }

    @Override // android.view.View.OnKeyListener
    public boolean onKey(View v, int keyCode, KeyEvent event) {
        if (keyCode != 23 || event.getAction() != 1) {
            return false;
        }
        dismiss();
        this.mPowerManager.goToSleep(event.getEventTime() + 1);
        return true;
    }

    @Override // android.app.Dialog
    public void show() {
        super.show();
        Log.d(TAG, "show... disabling expand");
        sStatusBar.disable(1);
    }

    @Override // android.app.Dialog, android.content.DialogInterface
    public void dismiss() {
        super.dismiss();
        Log.d(TAG, "dismiss... reenabling expand");
        sStatusBar.disable(0);
    }
}
