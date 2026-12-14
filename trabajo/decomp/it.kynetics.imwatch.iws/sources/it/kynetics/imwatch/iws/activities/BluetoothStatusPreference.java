package it.kynetics.imwatch.iws.activities;

import android.content.Context;
import android.os.Handler;
import android.os.Message;
import android.preference.Preference;
import android.text.Html;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import it.kynetics.imwatch.iws.R;
import net.sourceforge.cardme.util.VCardUtils;

/* loaded from: classes.dex */
public class BluetoothStatusPreference extends Preference {
    private STATE connection;
    private String error;
    private int error_code;
    String error_gen;
    public Handler handler;
    private ImageView img_error;
    private String infoError;
    private TextView info_textView;

    public enum STATE {
        ERROR,
        IDLE
    }

    public BluetoothStatusPreference(Context context) {
        super(context);
        this.infoError = "";
        this.connection = STATE.IDLE;
        this.error_gen = super.getContext().getString(R.string.err_generic);
        this.handler = new Handler() { // from class: it.kynetics.imwatch.iws.activities.BluetoothStatusPreference.1
            @Override // android.os.Handler
            public void handleMessage(Message message) {
                BluetoothStatusPreference.this.setError(message.what);
                switch (message.what) {
                    case 4:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_bt_off_mobile);
                        break;
                    case 5:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_remote_device_pairing_failed);
                        break;
                    default:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_connection_callback_failed);
                        break;
                }
                BluetoothStatusPreference.this.notifyChanged();
            }
        };
    }

    public BluetoothStatusPreference(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        this.infoError = "";
        this.connection = STATE.IDLE;
        this.error_gen = super.getContext().getString(R.string.err_generic);
        this.handler = new Handler() { // from class: it.kynetics.imwatch.iws.activities.BluetoothStatusPreference.1
            @Override // android.os.Handler
            public void handleMessage(Message message) {
                BluetoothStatusPreference.this.setError(message.what);
                switch (message.what) {
                    case 4:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_bt_off_mobile);
                        break;
                    case 5:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_remote_device_pairing_failed);
                        break;
                    default:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_connection_callback_failed);
                        break;
                }
                BluetoothStatusPreference.this.notifyChanged();
            }
        };
    }

    public BluetoothStatusPreference(Context context, AttributeSet attributeSet, int i) {
        super(context, attributeSet, i);
        this.infoError = "";
        this.connection = STATE.IDLE;
        this.error_gen = super.getContext().getString(R.string.err_generic);
        this.handler = new Handler() { // from class: it.kynetics.imwatch.iws.activities.BluetoothStatusPreference.1
            @Override // android.os.Handler
            public void handleMessage(Message message) {
                BluetoothStatusPreference.this.setError(message.what);
                switch (message.what) {
                    case 4:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_bt_off_mobile);
                        break;
                    case 5:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_remote_device_pairing_failed);
                        break;
                    default:
                        BluetoothStatusPreference.this.error_code = message.what;
                        BluetoothStatusPreference.this.error = BluetoothStatusPreference.this.getContext().getString(R.string.err_connection_callback_failed);
                        break;
                }
                BluetoothStatusPreference.this.notifyChanged();
            }
        };
    }

    public Handler getHandler() {
        return this.handler;
    }

    @Override // android.preference.Preference
    protected void onBindView(View view) {
        super.onBindView(view);
        this.img_error = (ImageView) view.findViewById(R.id.img_error);
        this.info_textView = (TextView) view.findViewById(R.id.info_connection);
        switch (this.connection) {
            case ERROR:
                this.infoError = "<b>" + this.error_gen + "</b>" + VCardUtils.SP + this.error_code + ": " + this.error;
                this.img_error.setVisibility(0);
                this.info_textView.setVisibility(0);
                this.connection = STATE.IDLE;
                break;
            case IDLE:
                this.img_error.setVisibility(8);
                this.info_textView.setVisibility(8);
                break;
        }
        this.info_textView.setText(Html.fromHtml(this.infoError));
    }

    public void setError(int i) {
        this.error_code = i;
        this.connection = STATE.ERROR;
        super.notifyChanged();
    }
}
