package it.imwatch.sport.util;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import it.imwatch.sport.R;
import it.imwatch.sport.training.LapManager;

/* loaded from: classes.dex */
public class LapListAdapter extends BaseAdapter {
    private Context mContext;
    private LayoutInflater mInflater;
    private Lap[] mLaps;

    public LapListAdapter(Context context, Lap[] laps) {
        this.mInflater = LayoutInflater.from(context);
        this.mContext = context;
        this.mLaps = laps;
    }

    @Override // android.widget.Adapter
    public int getCount() {
        return this.mLaps.length;
    }

    @Override // android.widget.Adapter
    public Object getItem(int arg0) {
        return this.mLaps[arg0];
    }

    @Override // android.widget.Adapter
    public long getItemId(int position) {
        return 0L;
    }

    @Override // android.widget.Adapter
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder holder;
        if (convertView == null) {
            convertView = this.mInflater.inflate(R.layout.lap_row, (ViewGroup) null);
            holder = new Holder();
            holder.txtLapNumber = (TextView) convertView.findViewById(R.id.lapLabel);
            holder.txtLapTime = (TextView) convertView.findViewById(R.id.lapTime);
            convertView.setTag(holder);
        } else {
            holder = (Holder) convertView.getTag();
        }
        Lap l = this.mLaps[position];
        StringBuilder s = LapManager.formatTime(l.getTime());
        holder.txtLapNumber.setText(this.mContext.getString(R.string.lap) + " " + (position + 1));
        holder.txtLapTime.setText(s);
        if (l.isSelected()) {
            holder.txtLapNumber.setTextColor(-65536);
            holder.txtLapTime.setTextColor(-65536);
        } else {
            holder.txtLapNumber.setTextColor(-16777216);
            holder.txtLapTime.setTextColor(-16777216);
        }
        return convertView;
    }

    static class Holder {
        TextView txtLapNumber;
        TextView txtLapTime;

        Holder() {
        }
    }
}
