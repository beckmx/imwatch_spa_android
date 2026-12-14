package it.kynetics.imwatch.iws.activities;

import android.content.Context;
import android.content.Intent;
import android.preference.Preference;
import android.text.Html;
import it.kynetics.imwatch.iws.R;

/* loaded from: classes.dex */
public class BluetootDevicePreference extends Preference {
    private final String btAddress;
    private String color;
    private String deviceName;
    private final Context mContext;

    private class BtDevicePrefClickListener implements Preference.OnPreferenceClickListener {
        private BtDevicePrefClickListener() {
        }

        @Override // android.preference.Preference.OnPreferenceClickListener
        public boolean onPreferenceClick(Preference preference) {
            Intent intent = new Intent(BluetootDevicePreference.this.mContext, (Class<?>) BluetoothDevicePropertiesActivity.class);
            intent.putExtra(BluetootDevicePreference.this.mContext.getString(R.string.bt_device_info_extra), BluetootDevicePreference.this.btAddress);
            BluetootDevicePreference.this.mContext.startActivity(intent);
            return true;
        }
    }

    public BluetootDevicePreference(Context context, String str, String str2) {
        super(context);
        this.mContext = context;
        this.btAddress = str;
        this.deviceName = str2;
        setTitle(Html.fromHtml(String.format("<font color=\"%s\">%s</font>", this.color, this.deviceName)));
        setSummary(this.btAddress);
        setOnPreferenceClickListener(new BtDevicePrefClickListener());
    }

    public String getAddress() {
        return this.btAddress;
    }

    @Override // android.preference.Preference
    public void setEnabled(boolean z) {
        if (z) {
            setTitle(Html.fromHtml(String.format("<font color=\"%s\">%s</font>", this.color, this.deviceName)));
        } else {
            setTitle(this.deviceName);
        }
        super.setEnabled(z);
    }

    public void setWarning(boolean z) {
        if (z) {
            setWidgetLayoutResource(R.layout.warning_image);
        } else {
            setWidgetLayoutResource(R.layout.no_warning_image);
        }
    }
}
