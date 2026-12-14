package it.imwatch.launcher.bertha.adapters;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.support.v4.widget.CursorAdapter;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import it.imwatch.common.RTLTextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.common.util.PhoneNumberHelpers;
import it.imwatch.launcher.bertha.CallLogHandlerService;
import it.imwatch.launcher.bertha.LauncherActivity;
import it.imwatch.launcher.bertha.R;
import it.imwatch.launcher.bertha.utils.QuickAppsDBOpenHelper;
import it.imwatch.rtlhelper.RTLHelper;
import java.text.DateFormat;
import java.util.Date;

/* loaded from: classes.dex */
public class CallLogAdapter extends CursorAdapter {
    private static final String TAG = CallLogAdapter.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();

    public CallLogAdapter(Context context, Cursor cursor) {
        super(context, cursor, 3);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleCallBtnOnClick(View view, Context context, Cursor cursor) {
        Integer num = null;
        try {
            num = Integer.valueOf(Integer.parseInt((String) view.getTag()));
        } catch (Exception e) {
        }
        if (num == null || !(context instanceof LauncherActivity)) {
            return;
        }
        LauncherActivity launcherActivity = (LauncherActivity) context;
        if (DEBUG) {
            Log.d(TAG, "Item with pos=" + num + " call button clicked.");
        }
        if (cursor.moveToPosition(num.intValue())) {
            launcherActivity.callNumberIfBluetoothIsOn(cursor.getString(cursor.getColumnIndexOrThrow("number")));
        } else {
            Log.w(TAG, "Unable to move the cursor to position " + num);
            Toast.makeText(context, RTLHelper.convert(context.getString(R.string.call_log_details_error)), 0).show();
        }
    }

    private void removeLogEntry(int i) {
        Log.i(TAG, "Removing call log entry " + i);
        Intent intent = new Intent(this.mContext, (Class<?>) CallLogHandlerService.class);
        intent.setAction(CallLogHandlerService.ACTION_LOG_REMOVE_ENTRY);
        intent.putExtra(CallLogHandlerService.EXTRA_ENTRY_ID, i);
        this.mContext.startService(intent);
    }

    @Override // android.support.v4.widget.CursorAdapter
    public void bindView(View view, Context context, Cursor cursor) {
        if (DEBUG) {
            Log.v(TAG, "Binding row View for row " + cursor.getPosition());
        }
        RTLTextView rTLTextView = (RTLTextView) view.findViewById(R.id.txt_contact_name);
        TextView textView = (TextView) view.findViewById(R.id.txt_timestamp);
        ImageView imageView = (ImageView) view.findViewById(R.id.img_type);
        ImageButton imageButton = (ImageButton) view.findViewById(R.id.btn_call);
        View findViewById = view.findViewById(R.id.divider);
        CharSequence string = cursor.getString(cursor.getColumnIndexOrThrow("name"));
        String string2 = cursor.getString(cursor.getColumnIndex("number"));
        if (string == null || !TextUtils.isGraphic(string)) {
            string = (string2 == null || !TextUtils.isGraphic(string2)) ? context.getText(R.string.private_num) : string2;
        }
        if (DEBUG) {
            Log.v(TAG, "Call log entry data: ID=" + cursor.getInt(cursor.getColumnIndex(QuickAppsDBOpenHelper.COLUMN_ID)) + ", cachedName/number=" + PhoneNumberHelpers.getPhoneNumberSafe(string, DEBUG));
        }
        rTLTextView.setRTLText(string, false);
        textView.setText(DateFormat.getDateTimeInstance(3, 3).format(new Date(cursor.getLong(cursor.getColumnIndexOrThrow("date")))));
        int i = R.drawable.ic_call_incoming_holo_dark;
        int i2 = cursor.getInt(cursor.getColumnIndex("type"));
        if (i2 == 3) {
            i = R.drawable.ic_call_missed_holo_dark;
        } else if (i2 == 2) {
            i = R.drawable.ic_call_outgoing_holo_dark;
        }
        imageView.setImageResource(i);
        if (string2 == null || !TextUtils.isGraphic(string2)) {
            imageButton.setTag(null);
            imageButton.setVisibility(8);
            findViewById.setVisibility(8);
        } else {
            imageButton.setTag(Integer.toString(cursor.getPosition()));
            imageButton.setVisibility(0);
            findViewById.setVisibility(0);
        }
    }

    @Override // android.support.v4.widget.CursorAdapter
    public View newView(final Context context, final Cursor cursor, ViewGroup viewGroup) {
        View inflate = ((LayoutInflater) context.getSystemService("layout_inflater")).inflate(R.layout.call_log_row, viewGroup, false);
        ((ImageButton) inflate.findViewById(R.id.btn_call)).setOnClickListener(new View.OnClickListener() { // from class: it.imwatch.launcher.bertha.adapters.CallLogAdapter.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                CallLogAdapter.this.handleCallBtnOnClick(view, context, cursor);
            }
        });
        return inflate;
    }

    public boolean requery() {
        return (this.mCursor == null || this.mCursor.isClosed() || !this.mCursor.requery()) ? false : true;
    }

    public void setEntryAcknowledged(int i) {
        Log.i(TAG, "Setting call log entry " + i + " as acknowledged");
        Intent intent = new Intent(this.mContext, (Class<?>) CallLogHandlerService.class);
        intent.setAction(CallLogHandlerService.ACTION_LOG_ACK_ENTRY);
        intent.putExtra(CallLogHandlerService.EXTRA_ENTRY_ID, i);
        this.mContext.startService(intent);
    }
}
