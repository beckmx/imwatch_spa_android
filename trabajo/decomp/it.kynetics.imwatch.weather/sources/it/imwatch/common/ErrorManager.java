package it.imwatch.common;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import it.kynetics.imwatch.common.R;

/* loaded from: classes.dex */
public class ErrorManager {
    public static Dialog createErrorDialog(Activity activity, String str) {
        return createErrorDialog(activity, str, true);
    }

    public static Dialog createErrorDialog(Activity activity, String str, boolean z) {
        return createErrorDialog(activity, str, z, true);
    }

    public static Dialog createErrorDialog(final Activity activity, String str, final boolean z, boolean z2) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(R.string.application_configuration_dialog_title);
        builder.setMessage(str);
        builder.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: it.imwatch.common.ErrorManager.1
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                dialogInterface.dismiss();
                if (z) {
                    activity.finish();
                }
            }
        });
        return z2 ? builder.show() : builder.create();
    }
}
