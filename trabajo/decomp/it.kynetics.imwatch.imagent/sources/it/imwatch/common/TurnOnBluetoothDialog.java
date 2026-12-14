package it.imwatch.common;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.RemoteException;
import android.util.Log;
import it.kynetics.imwatch.common.R;
import it.kynetics.imwatch.iws.IwsInterface;

/* loaded from: classes.dex */
public class TurnOnBluetoothDialog extends AlertDialog {
    private static final String TAG = TurnOnBluetoothDialog.class.getSimpleName();
    IwsInterface iws;
    OnBluetoothCallback mCallback;

    public interface OnBluetoothCallback {
        void onBluetoothOn();

        void onUserCancel(boolean z);
    }

    public TurnOnBluetoothDialog(Context context, IwsInterface iwsInterface, OnBluetoothCallback onBluetoothCallback) {
        super(context);
        this.iws = iwsInterface;
        this.mCallback = onBluetoothCallback;
    }

    public OnBluetoothCallback getCallback() {
        return this.mCallback;
    }

    @Override // android.app.AlertDialog, android.app.Dialog
    protected void onCreate(Bundle bundle) {
        setTitle(R.string.dialog_bluetooth_power_title);
        setMessage(getContext().getString(R.string.dialog_bluetooth_power_message));
        setButton(-1, getContext().getString(android.R.string.yes), new DialogInterface.OnClickListener() { // from class: it.imwatch.common.TurnOnBluetoothDialog.1
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                try {
                    if (!TurnOnBluetoothDialog.this.iws.isBluetoothOn()) {
                        TurnOnBluetoothDialog.this.iws.setBluetoothPower(true);
                    }
                    if (TurnOnBluetoothDialog.this.mCallback != null) {
                        if (TurnOnBluetoothDialog.this.iws.isBluetoothOn()) {
                            TurnOnBluetoothDialog.this.mCallback.onBluetoothOn();
                        } else {
                            TurnOnBluetoothDialog.this.mCallback.onUserCancel(false);
                        }
                    }
                } catch (RemoteException e) {
                    Log.e(TurnOnBluetoothDialog.TAG, "Exception while turning on Bluetooth...");
                }
            }
        });
        setButton(-2, getContext().getString(android.R.string.no), new DialogInterface.OnClickListener() { // from class: it.imwatch.common.TurnOnBluetoothDialog.2
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                try {
                    if (TurnOnBluetoothDialog.this.iws.isBluetoothOn() || TurnOnBluetoothDialog.this.mCallback == null) {
                        return;
                    }
                    TurnOnBluetoothDialog.this.mCallback.onUserCancel(true);
                } catch (RemoteException e) {
                    Log.e(TurnOnBluetoothDialog.TAG, "Exception while checking Bluetooth status on user canceling...");
                }
            }
        });
        super.onCreate(bundle);
    }

    public void setCallback(OnBluetoothCallback onBluetoothCallback) {
        this.mCallback = onBluetoothCallback;
    }
}
