package it.imwatch.sport.bluetooth.spp;

import android.util.Log;
import com.stonestreetone.bluetopiapm.SPPM;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.util.Wrapper;
import java.util.EnumSet;

/* loaded from: classes.dex */
public class SppCallbackAdapter implements SPPM.SerialPortClientManager.ClientEventCallback {
    private Wrapper mWrapper;
    private SppManager spp_manager;
    private static final String TAG = SppCallbackAdapter.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();

    public SppCallbackAdapter(SppManager spp, Wrapper wrapper) {
        this.spp_manager = spp;
        this.mWrapper = wrapper;
    }

    public void dataReceivedEvent(int dataLength) {
    }

    public void disconnectedEvent() {
        Log.w(TAG, "Device has disconnected");
        this.mWrapper.disconnectedEvent();
    }

    public void idpsStatusEvent(SPPM.IDPSState idpsState, SPPM.IDPSStatus idpsStatus) {
    }

    public void lineStatusChangedEvent(EnumSet<SPPM.LineStatus> lineStatus) {
    }

    public void nonSessionDataConfirmationEvent(int packetID, int transactionID, SPPM.DataConfirmationStatus status) {
    }

    public void nonSessionDataReceivedEvent(int lingoID, int commandID, byte[] data) {
    }

    public void portStatusChangedEvent(EnumSet<SPPM.PortStatus> portStatus, boolean breakSignal, int breakTimeout) {
    }

    public void sessionCloseEvent(int sessionID) {
    }

    public void sessionDataConfirmationEvent(int sessionID, int packetID, SPPM.DataConfirmationStatus status) {
    }

    public void sessionDataReceivedEvent(int sessionID, byte[] sessionData) {
    }

    public void sessionOpenRequestEvent(int maximumTransmitPacket, int maximumReceivePacket, int sessionID, int protocolIndex) {
    }

    public void transmitBufferEmptyEvent() {
    }

    public void connectionStatusEvent(SPPM.SerialPortClientManager.ConnectionStatus status, SPPM.ConnectionType type) {
        if (DEBUG) {
            Log.i(TAG, "Connection: " + status.toString());
        }
        this.mWrapper.dismissConnectingDialog();
        this.spp_manager.connectionStatusEvent(status);
        switch (AnonymousClass1.$SwitchMap$com$stonestreetone$bluetopiapm$SPPM$SerialPortClientManager$ConnectionStatus[status.ordinal()]) {
            case 1:
                break;
            default:
                this.mWrapper.showConnectionError();
                break;
        }
    }

    /* renamed from: it.imwatch.sport.bluetooth.spp.SppCallbackAdapter$1, reason: invalid class name */
    static /* synthetic */ class AnonymousClass1 {
        static final /* synthetic */ int[] $SwitchMap$com$stonestreetone$bluetopiapm$SPPM$SerialPortClientManager$ConnectionStatus = new int[SPPM.SerialPortClientManager.ConnectionStatus.values().length];

        static {
            try {
                $SwitchMap$com$stonestreetone$bluetopiapm$SPPM$SerialPortClientManager$ConnectionStatus[SPPM.SerialPortClientManager.ConnectionStatus.SUCCESS.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
        }
    }
}
