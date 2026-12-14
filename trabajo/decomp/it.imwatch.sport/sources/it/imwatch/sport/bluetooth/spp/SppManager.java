package it.imwatch.sport.bluetooth.spp;

import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.SPPM;
import com.stonestreetone.bluetopiapm.ServerNotReachableException;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.fragments.ChronometerFragment;
import it.imwatch.sport.util.SppService;
import it.imwatch.sport.util.Wrapper;
import java.util.EnumSet;

/* loaded from: classes.dex */
public class SppManager {
    private BluetoothAddress lastAddress;
    private int lastPort;
    private Wrapper mWrapper;
    private SPPM.SerialPortClientManager spp;
    private static final String TAG = SppManager.class.getSimpleName();
    private static boolean DEBUG = DebugHelper.isDebug();
    private boolean bound = false;
    private ServiceConnection mConnection = new ServiceConnection() { // from class: it.imwatch.sport.bluetooth.spp.SppManager.1
        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName className, IBinder service) {
            SppManager.this.bound = true;
            if (SppManager.DEBUG) {
                Log.i(SppManager.TAG, "Service connected");
            }
            SppService.LocalBinder binder = (SppService.LocalBinder) service;
            binder.init(SppManager.this, SppManager.this.mWrapper);
            binder.initReaderRunner(SppManager.this, SppManager.this.mWrapper);
            binder.startReadingThread();
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName arg0) {
            SppManager.this.bound = false;
        }
    };

    public SppManager(Wrapper wrapper) {
        this.mWrapper = wrapper;
        try {
            this.spp = new SPPM.SerialPortClientManager(new SppCallbackAdapter(this, this.mWrapper));
        } catch (ServerNotReachableException e) {
            Log.e(TAG, "Can not init SPP manager");
            e.printStackTrace();
        }
    }

    public boolean connectRemoteDevice(BluetoothAddress address, int port) {
        if (DEBUG) {
            Log.d(TAG, "Connecting to " + address.toString() + " at port number " + port);
        }
        int returnCode = this.spp.connectRemoteDevice(address, port, EnumSet.of(SPPM.SerialPortClientManager.ConnectionFlags.REQUIRE_AUTHENTICATION), false);
        switch (returnCode) {
            case 0:
                this.lastAddress = address;
                this.lastPort = port;
                return true;
            default:
                Log.e(TAG, "Connection can't be established");
                Log.e(TAG, "Error: " + returnCode);
                return false;
        }
    }

    public boolean connectionStatusEvent(SPPM.SerialPortClientManager.ConnectionStatus status) {
        if (this.bound) {
            this.mWrapper.getContext().unbindService(this.mConnection);
        }
        if (status == SPPM.SerialPortClientManager.ConnectionStatus.SUCCESS) {
            if (DEBUG) {
                Log.i(TAG, "Connection succesfull");
            }
            this.mWrapper.connectedEvent(this.lastAddress, this.lastPort);
            return true;
        }
        if (DEBUG) {
            Log.w(TAG, "Can not establish the connection");
        }
        return false;
    }

    public SPPM.SerialPortClientManager getSpp() {
        return this.spp;
    }

    public void disconnectDevice() {
        this.spp.disconnectRemoteDevice(0);
    }

    public void startBpmActivity() {
        Intent intent = new Intent(this.mWrapper.getContext(), (Class<?>) ChronometerFragment.class);
        intent.setFlags(268435456);
        this.mWrapper.getContext().startActivity(intent);
    }
}
