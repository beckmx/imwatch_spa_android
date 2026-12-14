package it.kynetics.imwatch.iws.profile.pan;

import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.PANM;
import com.stonestreetone.bluetopiapm.ServerNotReachableException;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.devm.DevmHelper;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.profile.AbstractProfileHelper;
import it.kynetics.imwatch.iws.utils.BluetoothProfileInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.GraphicError;
import it.kynetics.imwatch.iws.wakeagent.ImAgentStatus;
import it.kynetics.imwatch.iws.wakeagent.TetheringConnectionStatus;
import it.kynetics.imwatch.util.SystemPropertiesProxy;
import java.util.EnumSet;

/* loaded from: classes.dex */
public final class PanHelper extends AbstractProfileHelper<PANM.ConnectionStatus> {
    private static final String ACTION_PAN_STATUS_CHANGE = "it.imwatch.tethering.status_change";
    private static final String DHCPCD_TETHERING_NATIVE_SERVICE = "dhcpcd_ss1vnet0";
    private static final long DHCP_WAIT_TIME = 5000;
    private static final long DHCP_WAKELOCK_TIMEOUT = 20000;
    private static final String EXTRA_CONNECTED = "connected";
    private static final String START_NATIVE_SERVICE_PROPERTY = "ctl.start";
    private static final String STOP_NATIVE_SERVICE_PROPERTY = "ctl.stop";
    private static DevmHelper mDevmHelper;
    private final PowerManager.WakeLock dhcpWakeLock;
    private final PANM panManager;
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final String TAG = PanHelper.class.getSimpleName();

    /* renamed from: it.kynetics.imwatch.iws.profile.pan.PanHelper$3, reason: invalid class name */
    static /* synthetic */ class AnonymousClass3 {
        static final /* synthetic */ int[] $SwitchMap$com$stonestreetone$bluetopiapm$PANM$ServiceType = new int[PANM.ServiceType.values().length];

        static {
            try {
                $SwitchMap$com$stonestreetone$bluetopiapm$PANM$ServiceType[PANM.ServiceType.NETWORK_ACCESS_POINT.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
        }
    }

    public PanHelper(ImWatchService imWatchService) throws ServerNotReachableException {
        super(imWatchService, BluetoothProfileType.TETHERING);
        this.panManager = new PANM(new PanEventCallbackAdapter() { // from class: it.kynetics.imwatch.iws.profile.pan.PanHelper.1
            @Override // it.kynetics.imwatch.iws.profile.pan.PanEventCallbackAdapter
            public void connectedEvent(BluetoothAddress bluetoothAddress, PANM.ServiceType serviceType) {
                super.connectedEvent(bluetoothAddress, serviceType);
                PanHelper.this.connectedEvent(bluetoothAddress);
            }

            @Override // it.kynetics.imwatch.iws.profile.pan.PanEventCallbackAdapter
            public void connectionStatusEvent(BluetoothAddress bluetoothAddress, PANM.ServiceType serviceType, PANM.ConnectionStatus connectionStatus) {
                super.connectionStatusEvent(bluetoothAddress, serviceType, connectionStatus);
                PanHelper.this.connectionStatusEvent(bluetoothAddress, serviceType, connectionStatus);
            }

            @Override // it.kynetics.imwatch.iws.profile.pan.PanEventCallbackAdapter
            public void disconnectedEvent(BluetoothAddress bluetoothAddress, PANM.ServiceType serviceType) {
                super.disconnectedEvent(bluetoothAddress, serviceType);
                PanHelper.this.disconnectedEvent(bluetoothAddress, serviceType);
            }
        });
        this.dhcpWakeLock = ((PowerManager) imWatchService.getSystemService("power")).newWakeLock(1, TAG);
        mDevmHelper = imWatchService.getDevmHelper();
    }

    private void acquireIP() {
        if (!this.dhcpWakeLock.isHeld()) {
            this.dhcpWakeLock.acquire(DHCP_WAKELOCK_TIMEOUT);
        }
        synchronized (this.mImWatchSvcLock) {
            SystemPropertiesProxy.set(this.mImWatchSvc, START_NATIVE_SERVICE_PROPERTY, DHCPCD_TETHERING_NATIVE_SERVICE);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void connectionStatusEvent(BluetoothAddress bluetoothAddress, PANM.ServiceType serviceType, PANM.ConnectionStatus connectionStatus) {
        switch (AnonymousClass3.$SwitchMap$com$stonestreetone$bluetopiapm$PANM$ServiceType[serviceType.ordinal()]) {
            case 1:
                handleConnectionStatusEvent(bluetoothAddress, connectionStatus);
                return;
            default:
                synchronized (this.mImWatchSvcLock) {
                    GraphicError.showErrorToast(this.mImWatchSvc, new IwsCodedException(serviceType.ordinal(), super.getErrorPrefix() + this.mImWatchSvc.getString(R.string.err_connected_to_wrong_service_type) + serviceType.toString()));
                }
                return;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void disconnectedEvent(BluetoothAddress bluetoothAddress, PANM.ServiceType serviceType) {
        sendStatusChangeBroadcast(false);
        releaseIP();
        super.disconnectedEvent(bluetoothAddress, this);
    }

    private void releaseIP() {
        if (!this.dhcpWakeLock.isHeld()) {
            this.dhcpWakeLock.acquire(DHCP_WAKELOCK_TIMEOUT);
        }
        synchronized (this.mImWatchSvcLock) {
            SystemPropertiesProxy.set(this.mImWatchSvc, STOP_NATIVE_SERVICE_PROPERTY, DHCPCD_TETHERING_NATIVE_SERVICE);
        }
    }

    private void sendStatusChangeBroadcast(boolean z) {
        Intent intent = new Intent(ACTION_PAN_STATUS_CHANGE);
        intent.putExtra(EXTRA_CONNECTED, z);
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc.sendBroadcast(intent);
        }
    }

    private void startImAgentService() {
        final ImWatchService imWatchService;
        if (DEBUG) {
            Log.d(TAG, "Starting imAgent for a previous failure");
        }
        if (ImAgentStatus.getImAgentRunning()) {
            Log.d(TAG, "i'm Agent is already running, no need to start it.");
            return;
        }
        synchronized (this.mImWatchSvcLock) {
            imWatchService = this.mImWatchSvc;
        }
        new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.profile.pan.PanHelper.2
            @Override // java.lang.Runnable
            public void run() {
                try {
                    Thread.sleep(PanHelper.DHCP_WAIT_TIME);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                Intent intent = new Intent("android.intent.action.MAIN");
                intent.setAction("it.kynetics.imwatch.ACTION_WAKE_UP_SETTINGS");
                imWatchService.sendBroadcast(intent);
            }
        }).start();
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected int connectRemoteDevice(BluetoothAddress bluetoothAddress, BluetoothProfileInfo bluetoothProfileInfo) {
        int connectRemoteDevice = this.panManager.connectRemoteDevice(bluetoothAddress, PANM.ServiceType.PERSONAL_AREA_NETWORK_USER, PANM.ServiceType.NETWORK_ACCESS_POINT, EnumSet.of(PANM.ConnectionFlags.REQUIRE_AUTHENTICATION), true);
        switch (connectRemoteDevice) {
            case 0:
                connectionStatusEvent(bluetoothAddress, PANM.ServiceType.NETWORK_ACCESS_POINT, PANM.ConnectionStatus.SUCCESS);
                return connectRemoteDevice;
            case 1:
                connectionStatusEvent(bluetoothAddress, PANM.ServiceType.NETWORK_ACCESS_POINT, PANM.ConnectionStatus.FAILURE_TIMEOUT);
                return connectRemoteDevice;
            case 2:
                connectionStatusEvent(bluetoothAddress, PANM.ServiceType.NETWORK_ACCESS_POINT, PANM.ConnectionStatus.FAILURE_REFUSED);
                return connectRemoteDevice;
            default:
                connectionStatusEvent(bluetoothAddress, PANM.ServiceType.NETWORK_ACCESS_POINT, PANM.ConnectionStatus.FAILURE_UNKNOWN);
                return connectRemoteDevice;
        }
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public String connectionStatusName(PANM.ConnectionStatus connectionStatus) {
        return connectionStatus.name();
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected int disconnectRemoteDevice(BluetoothAddress bluetoothAddress) {
        try {
            return this.panManager.disconnectRemoteDevice(bluetoothAddress);
        } catch (NullPointerException e) {
            mDevmHelper.rebootBluetooth();
            return -1;
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public void dispose() throws IwsException {
        super.dispose();
        BluetoothAddress connectedAddress = super.getConnectedAddress();
        if (connectedAddress != null) {
            blockingDisconnect(connectedAddress);
        }
        this.panManager.dispose();
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected String getTag() {
        return TAG;
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public void handleConnectionStatusEvent(BluetoothAddress bluetoothAddress, PANM.ConnectionStatus connectionStatus) {
        if (connectionStatus == PANM.ConnectionStatus.SUCCESS) {
            acquireIP();
            sendStatusChangeBroadcast(true);
            if (TetheringConnectionStatus.mAgentHasFailed) {
                startImAgentService();
            }
        }
        super.handleConnectionStatusEvent(bluetoothAddress, (BluetoothAddress) connectionStatus);
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public boolean isConnectionSuccessfull(PANM.ConnectionStatus connectionStatus) {
        return connectionStatus == PANM.ConnectionStatus.SUCCESS;
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public String preferenceKey(Context context) {
        return context.getString(R.string.bt_tethering);
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected final BluetoothAddress[] queryConnectedDevices() {
        return this.panManager.queryConnectedDevices();
    }
}
