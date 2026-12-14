package it.imwatch.launcher.bertha.fragments;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcelable;
import android.provider.CallLog;
import android.support.v4.app.FragmentActivity;
import android.support.v4.app.ListFragment;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.Toast;
import it.imwatch.common.RTLTextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.CallLogHandlerService;
import it.imwatch.launcher.bertha.LauncherActivity;
import it.imwatch.launcher.bertha.R;
import it.imwatch.launcher.bertha.adapters.CallLogAdapter;
import it.imwatch.launcher.bertha.utils.QuickAppsDBOpenHelper;
import it.imwatch.rtlhelper.RTLHelper;

/* loaded from: classes.dex */
public class CallLogFragment extends ListFragment {
    private static final String EXTRA_LIST_STATE = "list_state";
    private Parcelable mListState;
    private static final String TAG = CallLogFragment.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private final Handler mHandler = new Handler();
    private final ContentObserver mObserver = new ContentObserver(this.mHandler) { // from class: it.imwatch.launcher.bertha.fragments.CallLogFragment.1
        @Override // android.database.ContentObserver
        public void onChange(boolean z) {
            super.onChange(z);
            if (CallLogFragment.DEBUG) {
                Log.d(CallLogFragment.TAG, "Cursor content seems to have changed! selfChange=" + z);
            }
            if (1 == 0) {
                Log.w(CallLogFragment.TAG, "Error while requerying the cursor! Recreating it...");
                ((CallLogAdapter) CallLogFragment.this.getListAdapter()).getCursor().unregisterContentObserver(this);
                CallLogFragment.this.initializeAdapter();
            }
        }
    };

    /* JADX INFO: Access modifiers changed from: private */
    public void handleLogEntryOnLongPress(int i) {
        Cursor cursor = ((CallLogAdapter) getListAdapter()).getCursor();
        String str = null;
        long j = -1;
        if (cursor != null && cursor.moveToPosition(i)) {
            try {
                str = cursor.getString(cursor.getColumnIndexOrThrow("number"));
                j = cursor.getLong(cursor.getColumnIndexOrThrow(QuickAppsDBOpenHelper.COLUMN_ID));
            } catch (Exception e) {
            }
        }
        if (str != null && j >= 0) {
            String[] strArr = {getString(R.string.call_log_entry_call), getString(R.string.call_log_entry_remove)};
            final String str2 = str;
            final long j2 = j;
            AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
            builder.setItems(strArr, new DialogInterface.OnClickListener() { // from class: it.imwatch.launcher.bertha.fragments.CallLogFragment.3
                @Override // android.content.DialogInterface.OnClickListener
                public void onClick(DialogInterface dialogInterface, int i2) {
                    switch (i2) {
                        case 0:
                            ((LauncherActivity) CallLogFragment.this.getActivity()).callNumberIfBluetoothIsOn(str2);
                            break;
                        case 1:
                            CallLogFragment.this.removeLogEntry(j2);
                            break;
                    }
                    dialogInterface.dismiss();
                }
            });
            builder.show();
            return;
        }
        Toast.makeText(getActivity(), RTLHelper.convert(getString(R.string.call_log_details_error)), 0).show();
        String str3 = "unknown";
        if (cursor == null) {
            str3 = "cursor is null";
        } else if (cursor.getPosition() != i) {
            str3 = "cursor couldn't move to position " + i + " (count: " + cursor.getCount() + ")";
        }
        Log.e(TAG, "Unable to retrieve call log entry details for calling.\n\t> Error: " + str3);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void initializeAdapter() {
        Cursor query = getActivity().getContentResolver().query(CallLog.Calls.CONTENT_URI, new String[]{QuickAppsDBOpenHelper.COLUMN_ID, "name", "number", "date", "type", "new"}, null, null, "date DESC LIMIT 30");
        CallLogAdapter callLogAdapter = new CallLogAdapter(getActivity(), query);
        query.registerContentObserver(this.mObserver);
        setListAdapter(callLogAdapter);
    }

    private void initializeListView() {
        initializeAdapter();
        ListView listView = getListView();
        registerForContextMenu(listView);
        listView.setFastScrollEnabled(true);
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() { // from class: it.imwatch.launcher.bertha.fragments.CallLogFragment.2
            @Override // android.widget.AdapterView.OnItemLongClickListener
            public boolean onItemLongClick(AdapterView<?> adapterView, View view, int i, long j) {
                CallLogFragment.this.handleLogEntryOnLongPress(i);
                return true;
            }
        });
        if (this.mListState != null) {
            listView.onRestoreInstanceState(this.mListState);
            this.mListState = null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void removeLogEntry(long j) {
        Log.i(TAG, "Removing call log entry " + j);
        FragmentActivity activity = getActivity();
        if (activity == null) {
            Log.w(TAG, "The Activity is null! isAdded()=" + isAdded());
            return;
        }
        Intent intent = new Intent(activity, (Class<?>) CallLogHandlerService.class);
        intent.setAction(CallLogHandlerService.ACTION_LOG_REMOVE_ENTRY);
        intent.putExtra(CallLogHandlerService.EXTRA_ENTRY_ID, j);
        activity.startService(intent);
    }

    @Override // android.support.v4.app.Fragment
    public void onActivityCreated(Bundle bundle) {
        super.onActivityCreated(bundle);
        initializeListView();
    }

    @Override // android.support.v4.app.ListFragment, android.support.v4.app.Fragment
    public View onCreateView(LayoutInflater layoutInflater, ViewGroup viewGroup, Bundle bundle) {
        View inflate = layoutInflater.inflate(R.layout.frag_list, (ViewGroup) null);
        ((RTLTextView) inflate.findViewById(android.R.id.empty)).setRTLText(getString(R.string.empty_message), false);
        if (bundle != null && bundle.containsKey(EXTRA_LIST_STATE)) {
            this.mListState = bundle.getParcelable(EXTRA_LIST_STATE);
        }
        return inflate;
    }

    @Override // android.support.v4.app.Fragment
    public void onDestroy() {
        super.onDestroy();
        ((CallLogAdapter) getListAdapter()).getCursor().close();
    }

    @Override // android.support.v4.app.Fragment
    public void onSaveInstanceState(Bundle bundle) {
        super.onSaveInstanceState(bundle);
        if (bundle == null) {
            bundle = new Bundle();
        }
        bundle.putParcelable(EXTRA_LIST_STATE, getListView().onSaveInstanceState());
    }

    public void setAllAcknowledged() {
        Log.i(TAG, "Setting all call log entries as acknowledged");
        FragmentActivity activity = getActivity();
        if (activity == null) {
            Log.w(TAG, "The Activity is null! isAdded()=" + isAdded());
            return;
        }
        Intent intent = new Intent(activity, (Class<?>) CallLogHandlerService.class);
        intent.setAction(CallLogHandlerService.ACTION_LOG_ACK_ALL);
        activity.startService(intent);
    }
}
