package it.kynetics.imwatch.iws.profile.hfp;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.HFRM;
import it.imwatch.common.util.DebugHelper;
import java.util.EnumSet;

/* loaded from: classes.dex */
public class HfpEventCallbackAdapter implements HFRM.HandsFreeServerManager.HandsFreeEventCallback {
    private static final String TAG = HfpEventCallbackAdapter.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();

    public void arbitraryResponseIndicationEvent(BluetoothAddress bluetoothAddress, String str) {
        if (DEBUG) {
            Log.d(TAG, "arbitraryResponseIndicationEvent");
        }
    }

    public void audioConnectedEvent(BluetoothAddress bluetoothAddress) {
        if (DEBUG) {
            Log.d(TAG, "audioConnectedEvent");
        }
    }

    public void audioConnectionStatusEvent(BluetoothAddress bluetoothAddress, boolean z) {
        if (DEBUG) {
            Log.d(TAG, "audioConnectionStatusEvent");
        }
    }

    public void audioDataEvent(BluetoothAddress bluetoothAddress, byte[] bArr) {
        if (DEBUG) {
            Log.d(TAG, "audioDataEvent");
        }
    }

    public void audioDisconnectedEvent(BluetoothAddress bluetoothAddress) {
        if (DEBUG) {
            Log.d(TAG, "audioDisconnectedEvent");
        }
    }

    public void callHoldMultipartySupportConfirmationEvent(BluetoothAddress bluetoothAddress, EnumSet<HFRM.AudioGatewayServerManager.MultipartyFeatures> enumSet) {
        if (DEBUG) {
            Log.d(TAG, "callHoldMultipartySupportConfirmationEvent");
        }
    }

    public void callLineIdentificationNotificationIndicationEvent(BluetoothAddress bluetoothAddress, String str) {
        if (DEBUG) {
            Log.d(TAG, "callLineIdentificationNotificationIndicationEvent");
        }
    }

    public void callWaitingNotificationIndicationEvent(BluetoothAddress bluetoothAddress, String str) {
        if (DEBUG) {
            Log.d(TAG, "callWaitingNotificationIndicationEvent");
        }
    }

    public void commandResultEvent(BluetoothAddress bluetoothAddress, HFRM.ExtendedResult extendedResult, int i) {
        if (DEBUG) {
            Log.d(TAG, "commandResultEvent: resultType = " + extendedResult.toString() + ", resultValue = " + i);
        }
    }

    public void connectedEvent(BluetoothAddress bluetoothAddress) {
        if (DEBUG) {
            Log.d(TAG, "connectedEvent");
        }
    }

    public void connectionStatusEvent(BluetoothAddress bluetoothAddress, HFRM.ConnectionStatus connectionStatus) {
        if (DEBUG) {
            Log.d(TAG, "connectionStatusEvent. status = " + connectionStatus);
        }
    }

    public void controlIndicatorStatusConfirmationEvent(BluetoothAddress bluetoothAddress, String str, int i, int i2, int i3) {
        if (DEBUG) {
            Log.d(TAG, "controlIndicatorStatusConfirmationEvent");
        }
    }

    public void controlIndicatorStatusConfirmationEvent(BluetoothAddress bluetoothAddress, String str, boolean z) {
        if (DEBUG) {
            Log.d(TAG, "controlIndicatorStatusConfirmationEvent");
        }
    }

    public void controlIndicatorStatusIndicationEvent(BluetoothAddress bluetoothAddress, String str, int i, int i2, int i3) {
        if (DEBUG) {
            Log.d(TAG, "controlIndicatorStatusIndicationEvent: name = " + str + ", value = " + i + ", rangeMinimum = " + i2 + ", rangeMaximum = " + i3);
        }
    }

    public void controlIndicatorStatusIndicationEvent(BluetoothAddress bluetoothAddress, String str, boolean z) {
        if (DEBUG) {
            Log.d(TAG, "controlIndicatorStatusIndicationEventname: name = " + str + ", value = " + Boolean.toString(z));
        }
    }

    public void currentCallsListConfirmationEvent(BluetoothAddress bluetoothAddress, HFRM.CurrentCallListEntry currentCallListEntry) {
        if (DEBUG) {
            Log.d(TAG, "currentCallsListConfirmationEvent");
        }
    }

    public void disconnectedEvent(BluetoothAddress bluetoothAddress, HFRM.DisconnectedReason disconnectedReason) {
        if (DEBUG) {
            Log.d(TAG, "disconnectedEvent");
        }
    }

    public void inBandRingToneSettingIndicationEvent(BluetoothAddress bluetoothAddress, boolean z) {
        if (DEBUG) {
            Log.d(TAG, "inBandRingToneSettingIndicationEvent");
        }
    }

    public void incomingCallStateConfirmationEvent(BluetoothAddress bluetoothAddress, HFRM.CallState callState) {
        if (DEBUG) {
            Log.d(TAG, "incomingCallStateConfirmationEvent");
        }
    }

    public void incomingCallStateIndicationEvent(BluetoothAddress bluetoothAddress, HFRM.CallState callState) {
        if (DEBUG) {
            Log.d(TAG, "incomingCallStateIndicationEvent");
        }
    }

    public void incomingConnectionRequestEvent(BluetoothAddress bluetoothAddress) {
        if (DEBUG) {
            Log.d(TAG, "incomingConnectionRequestEvent");
        }
    }

    public void microphoneGainIndicationEvent(BluetoothAddress bluetoothAddress, int i) {
        if (DEBUG) {
            Log.d(TAG, "microphoneGainIndicationEvent");
        }
    }

    public void networkOperatorSelectionConfirmationEvent(BluetoothAddress bluetoothAddress, HFRM.NetworkMode networkMode, String str) {
        if (DEBUG) {
            Log.d(TAG, "networkOperatorSelectionConfirmationEvent");
        }
    }

    public void responseHoldStatusConfirmationEvent(BluetoothAddress bluetoothAddress, HFRM.CallState callState) {
        if (DEBUG) {
            Log.d(TAG, "responseHoldStatusConfirmationEvent");
        }
    }

    public void ringIndicationEvent(BluetoothAddress bluetoothAddress) {
        if (DEBUG) {
            Log.d(TAG, "ringIndicationEvent");
        }
    }

    public void serviceLevelConnectionEstablishedEvent(BluetoothAddress bluetoothAddress, EnumSet<HFRM.AudioGatewayServerManager.SupportedFeatures> enumSet, EnumSet<HFRM.AudioGatewayServerManager.MultipartyFeatures> enumSet2) {
        if (DEBUG) {
            Log.d(TAG, "serviceLevelConnectionEstablishedEvent: remoteSupportedFeatures = " + enumSet.toString() + ", remoteCallHoldMultipartySupport = " + enumSet2.toString());
        }
    }

    public void speakerGainIndicationEvent(BluetoothAddress bluetoothAddress, int i) {
        if (DEBUG) {
            Log.d(TAG, "speakerGainIndicationEvent");
        }
    }

    public void subscriberNumberInformationConfirmationEvent(BluetoothAddress bluetoothAddress, HFRM.SubscriberNumberInformation subscriberNumberInformation) {
        if (DEBUG) {
            Log.d(TAG, "subscriberNumberInformationConfirmationEvent");
        }
    }

    public void voiceRecognitionIndicationEvent(BluetoothAddress bluetoothAddress, boolean z) {
        if (DEBUG) {
            Log.d(TAG, "voiceRecognitionIndicationEvent");
        }
    }

    public void voiceTagRequestConfirmationEvent(BluetoothAddress bluetoothAddress, String str) {
        if (DEBUG) {
            Log.d(TAG, "voiceTagRequestConfirmationEvent");
        }
    }
}
