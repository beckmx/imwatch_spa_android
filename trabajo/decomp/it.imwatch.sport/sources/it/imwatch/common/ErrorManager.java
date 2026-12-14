package it.imwatch.common;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import it.kynetics.imwatch.common.R;

/* loaded from: classes.dex */
public class ErrorManager {
    public static Dialog createErrorDialog(Activity activity, String errorMessage, boolean closeActivity) {
        return createErrorDialog(activity, errorMessage, closeActivity, true);
    }

    public static Dialog createErrorDialog(final Activity activity, String errorMessage, final boolean closeActivity, boolean showDialog) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(R.string.application_configuration_dialog_title);
        builder.setMessage(errorMessage);
        builder.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: it.imwatch.common.ErrorManager.1
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialog, int which) {
                dialog.dismiss();
                if (closeActivity) {
                    activity.finish();
                }
            }
        });
        return showDialog ? builder.show() : builder.create();
    }

    public static Dialog createErrorDialog(Activity context, String errorMessage) {
        return createErrorDialog(context, errorMessage, true);
    }
}
