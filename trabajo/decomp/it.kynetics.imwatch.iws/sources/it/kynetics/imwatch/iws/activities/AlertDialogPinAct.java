package it.kynetics.imwatch.iws.activities;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.widget.TextView;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.R;

/* loaded from: classes.dex */
public class AlertDialogPinAct extends Activity {
    private static final ComponentName SERVICE_COMPONENT = new ComponentName("it.kynetics.imwatch.iws", "it.kynetics.imwatch.iws.ImWatchService");
    private ImWatchService.LocalBinder mBinder;
    private final ServiceConnection mServiceConnection = new ServiceConnection() { // from class: it.kynetics.imwatch.iws.activities.AlertDialogPinAct.3
        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
            AlertDialogPinAct.this.mBinder = (ImWatchService.LocalBinder) iBinder;
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName componentName) {
            AlertDialogPinAct.this.mBinder = null;
        }
    };

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.activity_alert_dialog);
        final String stringExtra = getIntent().getStringExtra(ImWatchService.ALERT_DIALOG_ADDRESS);
        int intExtra = getIntent().getIntExtra(ImWatchService.ALERT_DIALOG_PASSKEY, 0);
        String stringExtra2 = getIntent().getStringExtra(ImWatchService.ALERT_DIALOG_NAME);
        Intent intent = new Intent();
        intent.setComponent(SERVICE_COMPONENT);
        intent.putExtra("sourceClassName", AlertDialogPinAct.class.getName());
        bindService(intent, this.mServiceConnection, 1);
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setIcon(android.R.drawable.ic_dialog_info);
        builder.setTitle(R.string.bluetooth_pairing_request);
        builder.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.AlertDialogPinAct.1
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                AlertDialogPinAct.this.mBinder.sendUserConfirmation(stringExtra, true);
                AlertDialogPinAct.this.finish();
            }
        });
        builder.setNegativeButton(android.R.string.cancel, new DialogInterface.OnClickListener() { // from class: it.kynetics.imwatch.iws.activities.AlertDialogPinAct.2
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                AlertDialogPinAct.this.mBinder.sendUserConfirmation(stringExtra, false);
                AlertDialogPinAct.this.finish();
            }
        });
        builder.setMessage(String.format(getString(R.string.bluetooth_confirm_passkey_msg), stringExtra2, Integer.valueOf(intExtra)));
        AlertDialog create = builder.create();
        create.show();
        ((TextView) create.findViewById(android.R.id.message)).setTextSize(20.0f);
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        unbindService(this.mServiceConnection);
    }
}
