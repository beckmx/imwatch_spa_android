package com.android.server.am;

import android.R;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.os.Handler;
import android.os.Message;
import android.util.Log;

/* loaded from: classes.dex */
class AppNotRespondingDialog extends BaseErrorDialog {
    static final int FORCE_CLOSE = 1;
    private static final String TAG = "AppNotRespondingDialog";
    static final int WAIT = 2;
    static final int WAIT_AND_REPORT = 3;
    private final Handler mHandler;
    private final ProcessRecord mProc;
    private final ActivityManagerService mService;

    public AppNotRespondingDialog(ActivityManagerService service, Context context, ProcessRecord app, HistoryRecord activity) {
        super(context);
        int resid;
        this.mHandler = new Handler() { // from class: com.android.server.am.AppNotRespondingDialog.1
            @Override // android.os.Handler
            public void handleMessage(Message msg) {
                Intent appErrorIntent = null;
                switch (msg.what) {
                    case 1:
                        AppNotRespondingDialog.this.mService.killAppAtUsersRequest(AppNotRespondingDialog.this.mProc, AppNotRespondingDialog.this, true);
                        break;
                    case 2:
                    case 3:
                        synchronized (AppNotRespondingDialog.this.mService) {
                            ProcessRecord app2 = AppNotRespondingDialog.this.mProc;
                            if (msg.what == 3) {
                                appErrorIntent = AppNotRespondingDialog.this.mService.createAppErrorIntentLocked(app2);
                            }
                            app2.notResponding = false;
                            app2.notRespondingReport = null;
                            if (app2.anrDialog == AppNotRespondingDialog.this) {
                                app2.anrDialog = null;
                            }
                        }
                        break;
                }
                if (appErrorIntent != null) {
                    try {
                        AppNotRespondingDialog.this.getContext().startActivity(appErrorIntent);
                    } catch (ActivityNotFoundException e) {
                        Log.w(AppNotRespondingDialog.TAG, "bug report receiver dissappeared", e);
                    }
                }
            }
        };
        this.mService = service;
        this.mProc = app;
        Resources res = context.getResources();
        setCancelable(false);
        CharSequence name1 = activity != null ? activity.info.loadLabel(context.getPackageManager()) : null;
        CharSequence name2 = null;
        if (app.pkgList.size() == 1 && (name2 = context.getPackageManager().getApplicationLabel(app.info)) != null) {
            if (name1 != null) {
                resid = R.string.config_keyguardComponent;
            } else {
                name1 = name2;
                name2 = app.processName;
                resid = R.string.config_mainBuiltInDisplayCutoutRectApproximation;
            }
        } else if (name1 != null) {
            name2 = app.processName;
            resid = R.string.config_mainBuiltInDisplayCutout;
        } else {
            name1 = app.processName;
            resid = R.string.config_mainDisplayShape;
        }
        setMessage(name2 != null ? res.getString(resid, name1.toString(), name2.toString()) : res.getString(resid, name1.toString()));
        setButton(-1, res.getText(R.string.config_managed_provisioning_package), this.mHandler.obtainMessage(1));
        setButton(-3, res.getText(R.string.config_misprovisionedBrandValue), this.mHandler.obtainMessage(2));
        if (app.errorReportReceiver != null) {
            setButton(-2, res.getText(R.string.config_mediaProjectionPermissionDialogComponent), this.mHandler.obtainMessage(3));
        }
        setTitle(res.getText(R.string.config_isoImagePath));
        getWindow().addFlags(1073741824);
        getWindow().setTitle("Application Not Responding: " + app.info.processName);
    }

    @Override // android.app.Dialog
    public void onStop() {
    }
}
