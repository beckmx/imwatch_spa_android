package it.kynetics.imwatch.iws.utils;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.activities.CallActivity;

/* loaded from: classes.dex */
public final class BluetoothNotificationUtil {
    private static final String BLUETOOTH_STATE = "android.bluetooth.intent.BLUETOOTH_STATE";
    private static final String BLUETOOTH_STATE_CHANGED_ACTION = "android.bluetooth.intent.action.BLUETOOTH_STATE_CHANGED";
    private static final int BLUETOOTH_STATE_CONNECTED = 2;
    private static final int BLUETOOTH_STATE_ERROR = -1;
    private static final int BLUETOOTH_STATE_OFF = 0;
    private static final int BLUETOOTH_STATE_ON = 1;
    private static final int MESSAGE_NOTIFICATION_ID = 3;
    private static final String TAG = BluetoothNotificationUtil.class.getSimpleName();
    private static boolean isPanConnected = false;
    private static boolean isHfpConnected = false;
    private static boolean isMapConnected = false;
    private static boolean isBluetoothOn = false;

    /* renamed from: it.kynetics.imwatch.iws.utils.BluetoothNotificationUtil$1, reason: invalid class name */
    static /* synthetic */ class AnonymousClass1 {
        static final /* synthetic */ int[] $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothNotificationUtil$IwsNotificationStatus;
        static final /* synthetic */ int[] $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothProfileType = new int[BluetoothProfileType.values().length];

        static {
            try {
                $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothProfileType[BluetoothProfileType.CALLS.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothProfileType[BluetoothProfileType.TETHERING.ordinal()] = 2;
            } catch (NoSuchFieldError e2) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothProfileType[BluetoothProfileType.MESSAGES.ordinal()] = BluetoothNotificationUtil.MESSAGE_NOTIFICATION_ID;
            } catch (NoSuchFieldError e3) {
            }
            $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothNotificationUtil$IwsNotificationStatus = new int[IwsNotificationStatus.values().length];
            try {
                $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothNotificationUtil$IwsNotificationStatus[IwsNotificationStatus.CALL_ON.ordinal()] = 1;
            } catch (NoSuchFieldError e4) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothNotificationUtil$IwsNotificationStatus[IwsNotificationStatus.BLUETOOTH_ON.ordinal()] = 2;
            } catch (NoSuchFieldError e5) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothNotificationUtil$IwsNotificationStatus[IwsNotificationStatus.BLUETOOTH_CONNECTED.ordinal()] = BluetoothNotificationUtil.MESSAGE_NOTIFICATION_ID;
            } catch (NoSuchFieldError e6) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothNotificationUtil$IwsNotificationStatus[IwsNotificationStatus.NEW_MESSAGE.ordinal()] = 4;
            } catch (NoSuchFieldError e7) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothNotificationUtil$IwsNotificationStatus[IwsNotificationStatus.BLUETOOTH_ERROR.ordinal()] = 5;
            } catch (NoSuchFieldError e8) {
            }
        }
    }

    public enum IwsNotificationStatus {
        CALL_ON,
        BLUETOOTH_ON,
        BLUETOOTH_CONNECTED,
        NEW_MESSAGE,
        BLUETOOTH_ERROR
    }

    private BluetoothNotificationUtil() {
    }

    private static boolean atLeastOneProfileConnected() {
        return isHfpConnected || isPanConnected || isMapConnected;
    }

    public static void cancelNotification(Context context, int i) {
        if (i == 2) {
            isBluetoothOn = false;
            sendStatusChangeBroadcast(context, 0);
        }
        if (DebugHelper.isVerboseDebug()) {
            Log.v(TAG, "Hiding notification. Id: " + i);
        }
        ((NotificationManager) context.getSystemService("notification")).cancel(i);
    }

    public static void notifyConnection(Context context, BluetoothProfileType bluetoothProfileType) {
        isBluetoothOn = true;
        switch (AnonymousClass1.$SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothProfileType[bluetoothProfileType.ordinal()]) {
            case 1:
                isHfpConnected = true;
                break;
            case 2:
                isPanConnected = true;
                break;
            case MESSAGE_NOTIFICATION_ID /* 3 */:
                isMapConnected = true;
                break;
        }
        if (DebugHelper.isDebug()) {
            Log.d(TAG, bluetoothProfileType.toString() + " connection. BT=" + isBluetoothOn + " CALLS=" + isHfpConnected + " TETH=" + isPanConnected + " MAP=" + isMapConnected);
        }
        showNotification(context, IwsNotificationStatus.BLUETOOTH_CONNECTED, null, 2);
    }

    public static void notifyDisconnection(Context context, BluetoothProfileType bluetoothProfileType) {
        switch (AnonymousClass1.$SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothProfileType[bluetoothProfileType.ordinal()]) {
            case 1:
                isHfpConnected = false;
                break;
            case 2:
                isPanConnected = false;
                break;
            case MESSAGE_NOTIFICATION_ID /* 3 */:
                isMapConnected = false;
                break;
        }
        if (DebugHelper.isDebug()) {
            Log.d(TAG, bluetoothProfileType.toString() + " disconnection. BT=" + isBluetoothOn + " CALLS=" + isHfpConnected + " TETH=" + isPanConnected + " MAP=" + isMapConnected);
        }
        if (atLeastOneProfileConnected()) {
            showNotification(context, IwsNotificationStatus.BLUETOOTH_CONNECTED, null, 2);
        } else if (isBluetoothOn) {
            showNotification(context, IwsNotificationStatus.BLUETOOTH_ON, null, 2);
        } else {
            cancelNotification(context, 2);
        }
    }

    private static void sendStatusChangeBroadcast(Context context, int i) {
        Intent intent = new Intent(BLUETOOTH_STATE_CHANGED_ACTION);
        intent.putExtra(BLUETOOTH_STATE, i);
        context.sendStickyBroadcast(intent);
    }

    public static void showNotification(Context context, IwsNotificationStatus iwsNotificationStatus) {
        showNotification(context, iwsNotificationStatus, null, null, BLUETOOTH_STATE_ERROR);
    }

    public static void showNotification(Context context, IwsNotificationStatus iwsNotificationStatus, String str, int i) {
        showNotification(context, iwsNotificationStatus, str, null, i);
    }

    public static void showNotification(Context context, IwsNotificationStatus iwsNotificationStatus, String str, String str2, int i) {
        Log.v(TAG, "Showing notification. Status: " + iwsNotificationStatus.name() + ", id: " + i);
        NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
        Intent intent = null;
        int i2 = 0;
        switch (AnonymousClass1.$SwitchMap$it$kynetics$imwatch$iws$utils$BluetoothNotificationUtil$IwsNotificationStatus[iwsNotificationStatus.ordinal()]) {
            case 1:
                i2 = R.drawable.ic_notif_call_on;
                str2 = context.getString(R.string.current_call);
                intent = new Intent(context, (Class<?>) CallActivity.class);
                intent.setFlags(536870912);
                break;
            case 2:
                sendStatusChangeBroadcast(context, 1);
                return;
            case MESSAGE_NOTIFICATION_ID /* 3 */:
                sendStatusChangeBroadcast(context, 2);
                return;
            case 4:
                i2 = R.drawable.picture_emergency;
                str = context.getString(R.string.new_message);
                str2 = context.getString(R.string.new_message_summary);
                i = MESSAGE_NOTIFICATION_ID;
                break;
            case 5:
                sendStatusChangeBroadcast(context, BLUETOOTH_STATE_ERROR);
                return;
        }
        Notification notification = new Notification(i2, null, 0L);
        PendingIntent activity = PendingIntent.getActivity(context, 0, intent, 0);
        notification.flags |= 2;
        notification.setLatestEventInfo(context, str, str2, activity);
        notification.iconLevel = 0;
        notificationManager.notify(i, notification);
    }
}
