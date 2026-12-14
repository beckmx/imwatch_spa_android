package it.kynetics.imwatch.iws.activities;

import android.content.Context;
import android.os.Handler;
import android.os.Message;
import android.preference.CheckBoxPreference;
import android.text.Html;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.utils.BluetoothProfileConnectionStatus;

/* loaded from: classes.dex */
public class BluetoothCheckboxPreference extends CheckBoxPreference {
    private String address;
    private BluetoothProfileConnectionStatus connection;
    String error;
    public Handler handler;
    private ImageView img_error;
    private ImageView img_supported;
    private String infoError;
    private String infoText;
    private TextView info_textview;
    String status;
    private boolean supported;

    public BluetoothCheckboxPreference(Context context) {
        super(context);
        this.status = super.getContext().getString(R.string.bluetooth_tethering_status) + ": ";
        this.error = super.getContext().getString(R.string.err_generic);
        this.supported = true;
        this.handler = new Handler() { // from class: it.kynetics.imwatch.iws.activities.BluetoothCheckboxPreference.1
            @Override // android.os.Handler
            public void handleMessage(Message message) {
                switch (message.what) {
                    case 0:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.CONNECTED;
                        break;
                    case 1:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.NOT_CONNECTED;
                        break;
                    case 2:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.ERROR;
                        break;
                }
                if (message.obj != null) {
                    BluetoothCheckboxPreference.this.infoError = "" + message.obj;
                }
                BluetoothCheckboxPreference.this.notifyChanged();
            }
        };
    }

    public BluetoothCheckboxPreference(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        this.status = super.getContext().getString(R.string.bluetooth_tethering_status) + ": ";
        this.error = super.getContext().getString(R.string.err_generic);
        this.supported = true;
        this.handler = new Handler() { // from class: it.kynetics.imwatch.iws.activities.BluetoothCheckboxPreference.1
            @Override // android.os.Handler
            public void handleMessage(Message message) {
                switch (message.what) {
                    case 0:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.CONNECTED;
                        break;
                    case 1:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.NOT_CONNECTED;
                        break;
                    case 2:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.ERROR;
                        break;
                }
                if (message.obj != null) {
                    BluetoothCheckboxPreference.this.infoError = "" + message.obj;
                }
                BluetoothCheckboxPreference.this.notifyChanged();
            }
        };
    }

    public BluetoothCheckboxPreference(Context context, AttributeSet attributeSet, int i) {
        super(context, attributeSet, i);
        this.status = super.getContext().getString(R.string.bluetooth_tethering_status) + ": ";
        this.error = super.getContext().getString(R.string.err_generic);
        this.supported = true;
        this.handler = new Handler() { // from class: it.kynetics.imwatch.iws.activities.BluetoothCheckboxPreference.1
            @Override // android.os.Handler
            public void handleMessage(Message message) {
                switch (message.what) {
                    case 0:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.CONNECTED;
                        break;
                    case 1:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.NOT_CONNECTED;
                        break;
                    case 2:
                        BluetoothCheckboxPreference.this.connection = BluetoothProfileConnectionStatus.ERROR;
                        break;
                }
                if (message.obj != null) {
                    BluetoothCheckboxPreference.this.infoError = "" + message.obj;
                }
                BluetoothCheckboxPreference.this.notifyChanged();
            }
        };
    }

    private void disableAll() {
        this.img_supported.setVisibility(0);
        this.info_textview.setVisibility(8);
        this.img_error.setVisibility(8);
        setChecked(false);
        super.notifyChanged();
    }

    public Handler getHandler() {
        return this.handler;
    }

    @Override // android.preference.CheckBoxPreference, android.preference.Preference
    protected void onBindView(View view) {
        super.onBindView(view);
        this.info_textview = (TextView) view.findViewById(R.id.info_connection);
        this.img_supported = (ImageView) view.findViewById(R.id.img_supported);
        this.img_error = (ImageView) view.findViewById(R.id.img_error);
        if (!this.supported) {
            disableAll();
            return;
        }
        this.img_supported.setVisibility(8);
        if (!super.isChecked()) {
            this.info_textview.setVisibility(8);
            this.img_error.setVisibility(8);
            return;
        }
        if (this.connection != null) {
            switch (this.connection) {
                case CONNECTED:
                    this.infoText = this.status + super.getContext().getString(R.string.bluetooth_device_profile_connected);
                    this.img_error.setVisibility(8);
                    break;
                case NOT_CONNECTED:
                    this.infoText = this.status + "<b>" + super.getContext().getString(R.string.bluetooth_device_profile_not_connected) + "</b>";
                    this.img_error.setVisibility(8);
                    break;
                case ERROR:
                    this.infoText = "<b>" + this.error + "</b>: " + this.infoError;
                    this.img_error.setVisibility(0);
                    break;
            }
            this.info_textview.setText(Html.fromHtml(this.infoText));
        }
    }

    public void setAddress(String str) {
        this.address = str;
    }

    public void setConnected(boolean z) {
        if (z) {
            this.connection = BluetoothProfileConnectionStatus.CONNECTED;
        } else {
            this.connection = BluetoothProfileConnectionStatus.NOT_CONNECTED;
        }
        super.notifyChanged();
    }

    public void setError(String str) {
        this.infoError = str;
        this.connection = BluetoothProfileConnectionStatus.ERROR;
        super.notifyChanged();
    }

    public void setSupported(boolean z) {
        this.supported = z;
        super.notifyChanged();
    }
}
