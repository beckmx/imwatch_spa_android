package it.imwatch.common;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import it.kynetics.imwatch.common.R;

/* loaded from: classes.dex */
public class ConnectionManager {
    private static final int CONFIGURATION_DIALOG = 1;
    private static final int CONNECTION_DIALOG = 0;

    public static boolean isConnected(Context context) {
        ConnectivityManager connec = (ConnectivityManager) context.getSystemService("connectivity");
        if (connec.getNetworkInfo(0).getState() == NetworkInfo.State.CONNECTED || connec.getNetworkInfo(0).getState() == NetworkInfo.State.CONNECTING || connec.getNetworkInfo(1).getState() == NetworkInfo.State.CONNECTING || connec.getNetworkInfo(1).getState() == NetworkInfo.State.CONNECTED) {
        }
        return true;
    }

    public static Dialog createAlarmDialog(Activity activity, int dialogId) {
        return createAlarmDialog(activity, dialogId, true);
    }

    public static Dialog createAlarmDialog(final Activity activity, int dialogId, boolean showDialog) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        switch (dialogId) {
            case 0:
                builder.setTitle(R.string.application_connection_dialog_title);
                builder.setMessage(R.string.application_connection_dialog_message);
                break;
            case 1:
                builder.setTitle(R.string.application_configuration_dialog_title);
                builder.setMessage(R.string.application_configuration_dialog_message);
                break;
        }
        builder.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: it.imwatch.common.ConnectionManager.1
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialog, int which) {
                dialog.dismiss();
                activity.finish();
            }
        });
        if (showDialog) {
            return builder.show();
        }
        return builder.create();
    }
}
