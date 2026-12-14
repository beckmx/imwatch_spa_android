package it.imwatch.sport.util;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import it.imwatch.sport.R;
import it.imwatch.sport.bluetooth.BluetoothRemoteDevice;

/* loaded from: classes.dex */
public class DevicesListAdapter extends BaseAdapter {
    private BluetoothRemoteDevice[] devices;
    private Context mContext;
    private LayoutInflater mInflater;
    private Wrapper mWrapper;

    public DevicesListAdapter(Context context, BluetoothRemoteDevice[] dvcs, Wrapper wrapper) {
        this.mContext = context;
        this.mInflater = LayoutInflater.from(context);
        this.devices = dvcs;
        this.mWrapper = wrapper;
    }

    @Override // android.widget.Adapter
    public int getCount() {
        return this.devices.length;
    }

    @Override // android.widget.Adapter
    public Object getItem(int arg0) {
        return this.devices[arg0];
    }

    @Override // android.widget.Adapter
    public long getItemId(int position) {
        return 0L;
    }

    @Override // android.widget.Adapter
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = this.mInflater.inflate(R.layout.device_row, (ViewGroup) null);
        }
        if (this.devices != null && position <= this.devices.length) {
            TextView deviceName = (TextView) convertView.findViewById(R.id.name);
            deviceName.setText(this.devices[position].getName());
            TextView deviceAddress = (TextView) convertView.findViewById(R.id.address);
            deviceAddress.setText(this.devices[position].getAddress().toString());
            ImageView star = (ImageView) convertView.findViewById(R.id.star);
            BluetoothRemoteDevice device = this.devices[position];
            if (this.mWrapper.isThePreferredDevice(device.getAddress())) {
                star.setVisibility(0);
                if (this.mWrapper.isThePreferredDeviceConnected()) {
                    deviceName.setTextAppearance(this.mWrapper.getContext(), R.style.DeviceRowConnectedStyle);
                    deviceAddress.setTextAppearance(this.mWrapper.getContext(), R.style.DeviceRowConnectedStyle);
                    star.setImageResource(R.drawable.star_red);
                } else {
                    deviceName.setTextAppearance(this.mWrapper.getContext(), R.style.DeviceRowStyle);
                    deviceAddress.setTextAppearance(this.mWrapper.getContext(), R.style.DeviceRowStyle);
                    star.setImageResource(R.drawable.star_white);
                }
            } else {
                star.setVisibility(8);
            }
        }
        return convertView;
    }
}
