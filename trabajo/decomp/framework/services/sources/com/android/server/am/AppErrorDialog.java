package com.android.server.am;

import android.R;
import android.content.Context;
import android.content.res.Resources;
import android.os.Handler;
import android.os.Message;

/* loaded from: classes.dex */
class AppErrorDialog extends BaseErrorDialog {
    static final int DEBUG = 1;
    static final long DISMISS_TIMEOUT = 300000;
    static final int FORCE_QUIT = 0;
    static final int FORCE_QUIT_AND_REPORT = 2;
    private static final String TAG = "AppErrorDialog";
    private final Handler mHandler;
    private final ProcessRecord mProc;
    private final AppErrorResult mResult;

    public AppErrorDialog(Context context, AppErrorResult result, ProcessRecord app, int flags, String shortMsg, String longMsg) {
        super(context);
        CharSequence name;
        this.mHandler = new Handler() { // from class: com.android.server.am.AppErrorDialog.1
            @Override // android.os.Handler
            public void handleMessage(Message msg) {
                synchronized (AppErrorDialog.this.mProc) {
                    if (AppErrorDialog.this.mProc != null && AppErrorDialog.this.mProc.crashDialog == AppErrorDialog.this) {
                        AppErrorDialog.this.mProc.crashDialog = null;
                    }
                }
                AppErrorDialog.this.mResult.set(msg.what);
                AppErrorDialog.this.dismiss();
            }
        };
        Resources res = context.getResources();
        this.mProc = app;
        this.mResult = result;
        if (app.pkgList.size() == 1 && (name = context.getPackageManager().getApplicationLabel(app.info)) != null) {
            setMessage(res.getString(R.string.config_incidentReportApproverPackage, name.toString(), app.info.processName));
        } else {
            setMessage(res.getString(R.string.config_inputEventCompatProcessorOverrideClassName, app.processName.toString()));
        }
        setCancelable(false);
        setButton(-1, res.getText(R.string.config_managed_provisioning_package), this.mHandler.obtainMessage(0));
        if ((flags & 1) != 0) {
            setButton(-3, res.getText(R.string.config_misprovisionedDeviceModel), this.mHandler.obtainMessage(1));
        }
        if (app.errorReportReceiver != null) {
            setButton(-2, res.getText(R.string.config_mediaProjectionPermissionDialogComponent), this.mHandler.obtainMessage(2));
        }
        setTitle(res.getText(R.string.config_inCallNotificationSound));
        getWindow().addFlags(1073741824);
        getWindow().setTitle("Application Error: " + app.info.processName);
        this.mHandler.sendMessageDelayed(this.mHandler.obtainMessage(0), DISMISS_TIMEOUT);
    }

    @Override // android.app.Dialog
    public void onStop() {
    }
}
