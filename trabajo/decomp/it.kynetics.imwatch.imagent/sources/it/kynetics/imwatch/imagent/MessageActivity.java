package it.kynetics.imwatch.imagent;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
public class MessageActivity extends Activity {
    private static final String CLOUD_LANDING_PAGE = "www.imcloud.com";
    public static final String EXTRA_DEVICE_ID = "EXTRA_DEVICE_ID";
    public static final String EXTRA_FIRMWARE = "EXTRA_FIRMWARE";
    public static final String EXTRA_MESSAGE_CODE = "EXTRA_MESSAGE_CODE";
    public static final String EXTRA_USER_MAIL = "EXTRA_USER_MAIL";
    public static final int MESSAGE_CODE_CONFIRMATION = 3;
    public static final int MESSAGE_CODE_DEVICE_NOT_FOUND = 1;
    public static final int MESSAGE_CODE_NEW_FIRMWARE = 0;
    public static final int MESSAGE_CODE_NEW_NON_BLOCKING_FIRMWARE = 5;
    public static final int MESSAGE_CODE_NEW_TERMS = 4;
    public static final int MESSAGE_CODE_REGISTER_AGAIN_DEVICE = 2;
    private Button btnConfirm;
    private Button btnDeny;
    private ExecutorService executorService = Executors.newSingleThreadExecutor();
    private TextView txtFirmware;
    private TextView txtUserMail;

    /* JADX INFO: Access modifiers changed from: private */
    public void confirm(String str, String str2) {
        notifyConfirmationIws();
        this.executorService.execute(new ConfirmExecutor(this, str, str2));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void deleteConfirmNotification() {
        ((NotificationManager) getSystemService("notification")).cancel(1);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void editKeyConfRegPref(boolean z) {
        SharedPreferences.Editor edit = getSharedPreferences(ImAgentService.PREFERENCES_REGISTRATION, 0).edit();
        edit.putBoolean(ImAgentService.CONFIRM_REGISTRATION, z);
        edit.commit();
    }

    private void notifyConfirmationIws() {
        Intent intent = new Intent();
        intent.setPackage("it.kynetics.imwatch.iws");
        intent.setAction("it.kynetics.imwatch.iws.IMWATCH_REGISTERED");
        ((NotificationManager) getSystemService("notification")).cancel(27);
        sendStickyBroadcast(intent);
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        requestWindowFeature(1);
        setContentView(R.layout.message);
        getWindow().setLayout(-1, -1);
        this.txtFirmware = (TextView) findViewById(R.id.txtFirmwareDescription);
        this.txtUserMail = (TextView) findViewById(R.id.txtUserEmail);
        this.btnConfirm = (Button) findViewById(R.id.btnConfirm);
        this.btnDeny = (Button) findViewById(R.id.btnDeny);
        Bundle extras = getIntent().getExtras();
        boolean z = false;
        int i = extras.getInt(EXTRA_MESSAGE_CODE);
        final String string = extras.getString(EXTRA_DEVICE_ID);
        final String string2 = extras.getString(EXTRA_FIRMWARE);
        String string3 = extras.getString(EXTRA_USER_MAIL);
        this.txtUserMail.setVisibility(8);
        switch (i) {
            case 0:
                this.txtFirmware.setText(getString(R.string.message_new_firmware));
                break;
            case 1:
                this.txtFirmware.setText(getString(R.string.message_register_device) + "\n\n" + CLOUD_LANDING_PAGE);
                if (ImAgentService.IMCLOUD_BASE_URL.contains("test")) {
                    this.txtFirmware.setText(((Object) this.txtFirmware.getText()) + "\n(test)");
                    break;
                }
                break;
            case 2:
                this.txtFirmware.setText(getString(R.string.message_remove_device));
                break;
            case 3:
                this.txtUserMail.setVisibility(0);
                this.txtUserMail.setText(string3);
                this.txtFirmware.setText(R.string.message_confirmation);
                z = true;
                break;
            case 4:
                this.txtFirmware.setText(getString(R.string.message_new_terms));
                break;
            case 5:
                this.txtFirmware.setText(getString(R.string.message_new_firmware));
                break;
            default:
                new AssertionError("Message code not supported");
                break;
        }
        if (!z) {
            this.btnDeny.setVisibility(8);
            this.btnConfirm.setText(getString(android.R.string.ok));
            this.btnConfirm.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.imagent.MessageActivity.3
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    MessageActivity.this.finish();
                }
            });
        } else {
            this.btnConfirm.setText(getString(R.string.confirm));
            this.btnConfirm.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.imagent.MessageActivity.1
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    MessageActivity.this.editKeyConfRegPref(true);
                    MessageActivity.this.deleteConfirmNotification();
                    MessageActivity.this.confirm(string, string2);
                    MessageActivity.this.finish();
                }
            });
            this.btnDeny.setVisibility(0);
            this.btnDeny.setOnClickListener(new View.OnClickListener() { // from class: it.kynetics.imwatch.imagent.MessageActivity.2
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    MessageActivity.this.editKeyConfRegPref(false);
                    MessageActivity.this.finish();
                }
            });
        }
    }
}
