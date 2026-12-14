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

    public OnBluetoothCallback getCallback() {
        return this.mCallback;
    }

    public void setCallback(OnBluetoothCallback callback) {
        this.mCallback = callback;
    }

    public TurnOnBluetoothDialog(Context context, IwsInterface iwsService, OnBluetoothCallback bluetoothCallback) {
        super(context);
        this.iws = iwsService;
        this.mCallback = bluetoothCallback;
    }

    @Override // android.app.AlertDialog, android.app.Dialog
    protected void onCreate(Bundle savedInstaceState) {
        setTitle(R.string.dialog_bluetooth_power_title);
        setMessage(getContext().getString(R.string.dialog_bluetooth_power_message));
        setButton(-1, getContext().getString(android.R.string.yes), new DialogInterface.OnClickListener() { // from class: it.imwatch.common.TurnOnBluetoothDialog.1
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialog, int which) {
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
            public void onClick(DialogInterface dialog, int which) {
                try {
                    if (!TurnOnBluetoothDialog.this.iws.isBluetoothOn() && TurnOnBluetoothDialog.this.mCallback != null) {
                        TurnOnBluetoothDialog.this.mCallback.onUserCancel(true);
                    }
                } catch (RemoteException e) {
                    Log.e(TurnOnBluetoothDialog.TAG, "Exception while checking Bluetooth status on user canceling...");
                }
            }
        });
        super.onCreate(savedInstaceState);
    }
}
