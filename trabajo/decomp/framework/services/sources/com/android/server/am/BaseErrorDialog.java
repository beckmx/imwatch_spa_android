package com.android.server.am;

import android.R;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Message;
import android.view.KeyEvent;
import android.widget.Button;

/* loaded from: classes.dex */
class BaseErrorDialog extends AlertDialog {
    private boolean mConsuming;
    private Handler mHandler;

    public BaseErrorDialog(Context context) {
        super(context, R.style.Widget.Holo);
        this.mHandler = new Handler() { // from class: com.android.server.am.BaseErrorDialog.1
            @Override // android.os.Handler
            public void handleMessage(Message msg) {
                if (msg.what == 0) {
                    BaseErrorDialog.this.mConsuming = false;
                    BaseErrorDialog.this.setEnabled(true);
                }
            }
        };
        this.mConsuming = true;
        getWindow().setType(2003);
        getWindow().setFlags(131072, 131072);
        getWindow().setTitle("Error Dialog");
        setIcon(R.drawable.ic_dialog_alert);
    }

    @Override // android.app.Dialog
    public void onStart() {
        super.onStart();
        setEnabled(false);
        this.mHandler.sendMessageDelayed(this.mHandler.obtainMessage(0), 1000L);
    }

    @Override // android.app.Dialog, android.view.Window.Callback
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (this.mConsuming) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setEnabled(boolean enabled) {
        Button b = (Button) findViewById(R.id.button1);
        if (b != null) {
            b.setEnabled(enabled);
        }
        Button b2 = (Button) findViewById(R.id.button2);
        if (b2 != null) {
            b2.setEnabled(enabled);
        }
    }
}
