package com.android.server.am;

import android.R;
import android.content.Context;
import android.os.Handler;
import android.os.Message;

/* loaded from: classes.dex */
class FactoryErrorDialog extends BaseErrorDialog {
    private final Handler mHandler;

    public FactoryErrorDialog(Context context, CharSequence msg) {
        super(context);
        this.mHandler = new Handler() { // from class: com.android.server.am.FactoryErrorDialog.1
            @Override // android.os.Handler
            public void handleMessage(Message msg2) {
                throw new RuntimeException("Rebooting from failed factory test");
            }
        };
        setCancelable(false);
        setTitle(context.getText(R.string.config_defaultNearbySharingComponent));
        setMessage(msg);
        setButton(context.getText(R.string.config_defaultNetworkScorerPackageName), this.mHandler.obtainMessage(0));
        getWindow().setTitle("Factory Error");
    }

    @Override // android.app.Dialog
    public void onStop() {
    }
}
