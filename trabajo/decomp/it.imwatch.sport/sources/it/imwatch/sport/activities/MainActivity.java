package it.imwatch.sport.activities;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.PowerManager;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.R;
import it.imwatch.sport.bluetooth.BluetoothRemoteDevice;
import it.imwatch.sport.util.DevicesListAdapter;
import it.imwatch.sport.util.Wrapper;

/* loaded from: classes.dex */
public class MainActivity extends Activity {
    ProgressDialog connectingDialog;
    ListView devicesList;
    ProgressDialog loadingDialog;
    private Button mSkipButton;
    private Wrapper mWrapper;
    PowerManager.WakeLock wl;
    private static final String TAG = MainActivity.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();

    @Override // android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);
        PowerManager pm = (PowerManager) getSystemService("power");
        this.wl = pm.newWakeLock(6, TAG);
        this.devicesList = (ListView) findViewById(R.id.devices_list);
        this.devicesList.setOnItemClickListener(new AdapterView.OnItemClickListener() { // from class: it.imwatch.sport.activities.MainActivity.1
            @Override // android.widget.AdapterView.OnItemClickListener
            public void onItemClick(AdapterView<?> arg0, View arg1, int position, long arg3) {
                BluetoothRemoteDevice device = (BluetoothRemoteDevice) MainActivity.this.devicesList.getItemAtPosition(position);
                TextView name = (TextView) arg1.findViewById(R.id.name);
                name.setTextAppearance(MainActivity.this.getApplicationContext(), R.style.DeviceRowConnectedStyle);
                TextView add = (TextView) arg1.findViewById(R.id.address);
                add.setTextAppearance(MainActivity.this.getApplicationContext(), R.style.DeviceRowConnectedStyle);
                ImageView star = (ImageView) arg1.findViewById(R.id.star);
                star.setImageResource(R.drawable.star_red);
                if (MainActivity.this.mWrapper.isSearching()) {
                    MainActivity.this.mWrapper.stopSearching(true);
                }
                if (MainActivity.DEBUG) {
                    Log.d(MainActivity.TAG, "Sending request to device: " + device.getName() + " " + device.getAddress().toString());
                }
                MainActivity.this.mWrapper.pairWithDevice(device.getAddress());
            }
        });
        this.mWrapper = new Wrapper(getApplicationContext(), this);
        if (!this.mWrapper.isSearching()) {
            this.mWrapper.searchNewDevices();
        }
        this.mSkipButton = (Button) findViewById(R.id.skipButton);
        this.mSkipButton.setOnClickListener(new View.OnClickListener() { // from class: it.imwatch.sport.activities.MainActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.startFragmentActivity();
            }
        });
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
    }

    @Override // android.app.Activity
    public void onStart() {
        if (!this.wl.isHeld()) {
            this.wl.acquire();
        }
        super.onStart();
    }

    @Override // android.app.Activity
    public void onStop() {
        if (this.wl.isHeld()) {
            this.wl.release();
        }
        super.onStop();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        if (this.mWrapper.isSearching()) {
            this.mWrapper.stopSearching(true);
        }
        this.mWrapper.disposeDeviceManager();
        super.onDestroy();
    }

    public void startFragmentActivity() {
        Intent intent = new Intent(this, (Class<?>) FragmentSportActivity.class);
        startActivity(intent);
        finish();
    }

    public void showBluetoothOff() {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.3
            @Override // java.lang.Runnable
            public void run() {
                AlertDialog.Builder miaAlert = new AlertDialog.Builder(MainActivity.this);
                miaAlert.setTitle(R.string.error);
                miaAlert.setMessage(R.string.ask_turn_on_bt);
                miaAlert.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: it.imwatch.sport.activities.MainActivity.3.1
                    @Override // android.content.DialogInterface.OnClickListener
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.cancel();
                    }
                });
                AlertDialog alert = miaAlert.create();
                alert.show();
            }
        });
    }

    public void showNoSupport() {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.4
            @Override // java.lang.Runnable
            public void run() {
                AlertDialog.Builder miaAlert = new AlertDialog.Builder(MainActivity.this);
                miaAlert.setTitle(R.string.error);
                miaAlert.setMessage(R.string.not_compatible);
                miaAlert.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: it.imwatch.sport.activities.MainActivity.4.1
                    @Override // android.content.DialogInterface.OnClickListener
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.cancel();
                    }
                });
                AlertDialog alert = miaAlert.create();
                try {
                    alert.show();
                } catch (Exception e) {
                }
            }
        });
    }

    public void showConnectingDialog() {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.5
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.DEBUG) {
                    Log.v(MainActivity.TAG, "Showing connecting dialog");
                }
                if (MainActivity.this.loadingDialog != null && MainActivity.this.loadingDialog.isShowing()) {
                    MainActivity.this.loadingDialog.dismiss();
                }
                MainActivity.this.connectingDialog = ProgressDialog.show(MainActivity.this, "", MainActivity.this.getString(R.string.connecting));
            }
        });
    }

    public void dismissLoadingDialog() {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.6
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.this.loadingDialog != null && MainActivity.this.loadingDialog.isShowing()) {
                    MainActivity.this.loadingDialog.dismiss();
                }
            }
        });
    }

    public void dismissAnyDialog() {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.7
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.this.loadingDialog != null && MainActivity.this.loadingDialog.isShowing()) {
                    MainActivity.this.loadingDialog.dismiss();
                }
                if (MainActivity.this.connectingDialog != null && MainActivity.this.connectingDialog.isShowing()) {
                    MainActivity.this.connectingDialog.dismiss();
                }
            }
        });
    }

    public void dismissConnectingDialog() {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.8
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.this.connectingDialog != null && MainActivity.this.connectingDialog.isShowing()) {
                    MainActivity.this.connectingDialog.dismiss();
                }
            }
        });
    }

    public void showLoadingDialog() {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.9
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.DEBUG) {
                    Log.v(MainActivity.TAG, "Showing loading dialog");
                }
                if (MainActivity.this.loadingDialog == null || !MainActivity.this.loadingDialog.isShowing()) {
                    MainActivity.this.loadingDialog = ProgressDialog.show(MainActivity.this, "", MainActivity.this.getString(R.string.loading));
                }
            }
        });
    }

    public void showConnectionError() {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.10
            @Override // java.lang.Runnable
            public void run() {
                MainActivity.this.mWrapper.refreshList();
                if (MainActivity.DEBUG) {
                    Log.v(MainActivity.TAG, "Showing alert dialog");
                }
                AlertDialog.Builder miaAlert = new AlertDialog.Builder(MainActivity.this);
                miaAlert.setTitle(R.string.error);
                miaAlert.setMessage(R.string.connection_error);
                miaAlert.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() { // from class: it.imwatch.sport.activities.MainActivity.10.1
                    @Override // android.content.DialogInterface.OnClickListener
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.cancel();
                    }
                });
                AlertDialog alert = miaAlert.create();
                try {
                    alert.show();
                } catch (Exception e) {
                }
            }
        });
    }

    public void setDevicesListAdapter(final BluetoothRemoteDevice[] devices) {
        runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.MainActivity.11
            @Override // java.lang.Runnable
            public void run() {
                TextView searching = (TextView) MainActivity.this.findViewById(R.id.searching);
                if (devices.length > 0) {
                    searching.setVisibility(8);
                } else {
                    searching.setVisibility(0);
                }
                DevicesListAdapter adapter = new DevicesListAdapter(MainActivity.this.getApplicationContext(), devices, MainActivity.this.mWrapper);
                MainActivity.this.devicesList.setAdapter((ListAdapter) adapter);
                adapter.notifyDataSetChanged();
            }
        });
    }
}
