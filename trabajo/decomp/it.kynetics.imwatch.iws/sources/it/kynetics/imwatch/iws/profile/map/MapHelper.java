package it.kynetics.imwatch.iws.profile.map;

import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.BluetopiaPMException;
import com.stonestreetone.bluetopiapm.MAPM;
import com.stonestreetone.bluetopiapm.ServerNotReachableException;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.exc.UnsupportedProfileException;
import it.kynetics.imwatch.iws.map.MapEventAttribute;
import it.kynetics.imwatch.iws.map.MapMessageBodyComponent;
import it.kynetics.imwatch.iws.map.MapMsgAttribute;
import it.kynetics.imwatch.iws.profile.AbstractProfileHelper;
import it.kynetics.imwatch.iws.profile.map.MapMessageExtractor;
import it.kynetics.imwatch.iws.profile.map.datatype.MapEvent;
import it.kynetics.imwatch.iws.profile.map.datatype.MapMessage;
import it.kynetics.imwatch.iws.profile.map.datatype.MapMessageBody;
import it.kynetics.imwatch.iws.utils.BluetoothProfileInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.text.ParseException;
import java.util.Calendar;
import java.util.EnumSet;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import org.xmlpull.v1.XmlPullParserException;

/* loaded from: classes.dex */
public class MapHelper extends AbstractProfileHelper<MAPM.ConnectionStatus> {
    private static final String NEW_MESSAGE_EVENT = "NewMessage";
    private static final int NOTIFICATION_WAKE_LOCK_TIMEOUT = 5000;
    private static final String NOTIFY_NEW_MESSAGE_ACTION = "it.kynetics.imwatch.messages.NOTIFY_NEW_MESSAGE";
    private static final String TAG = MapHelper.class.getSimpleName();
    private static final int THREAD_START_WAKE_LOCK_TIMEOUT = 2000;
    private boolean DEBUG;
    private BluetoothAddress[] connectedDevices;
    private final AtomicReference<MapExtractorHelper> extractorHelperRef;
    private byte[] mMessageListingBuffer;
    private final MAPM.MessageAccessClientManager mapManager;
    private final PowerManager.WakeLock notificationWl;
    private final PowerManager pm;
    private final ExecutorService retrieveMessagesExecutorService;
    private final ReentrantLock startThreadLock;
    private final Map<String, PowerManager.WakeLock> threadStartWlArray;

    private class ExtractorCallbackImpl implements MapMessageExtractor.ExtractorCallback {
        private ExtractorCallbackImpl() {
        }

        @Override // it.kynetics.imwatch.iws.profile.map.MapMessageExtractor.ExtractorCallback
        public void extractionFinished(MapMessage mapMessage) {
            long timeInMillis;
            if (mapMessage != null) {
                try {
                    try {
                        timeInMillis = MapXmlParser.getDateTime(mapMessage.getMsg().getAttribute(MapMsgAttribute.DATETIME));
                    } catch (ParseException e) {
                        Log.d(MapHelper.TAG, "Parsing original message date and time failed, using current date and time");
                        timeInMillis = GregorianCalendar.getInstance().getTimeInMillis();
                    }
                    Intent intent = new Intent(MapHelper.NOTIFY_NEW_MESSAGE_ACTION);
                    intent.putExtra(MapEventAttribute.MSG_TYPE.toString(), mapMessage.getMapEvent().getAttribute(MapEventAttribute.MSG_TYPE));
                    intent.putExtra(MapMsgAttribute.DATETIME.toString(), timeInMillis);
                    intent.putExtra(MapMsgAttribute.SENDER_NAME.toString(), mapMessage.getMsg().getAttribute(MapMsgAttribute.SENDER_NAME));
                    intent.putExtra(MapMessageBodyComponent.SENDER.toString(), mapMessage.getMsg().getAttribute(MapMsgAttribute.SENDER_ADDRESSING));
                    intent.putExtra(MapMessageBodyComponent.TEXT.toString(), mapMessage.getMessageBody().getComponent(MapMessageBodyComponent.TEXT));
                    Log.i(MapHelper.TAG, "SMS Message received correctly, sending to messages service");
                    synchronized (MapHelper.this.mImWatchSvcLock) {
                        MapHelper.this.mImWatchSvc.startService(intent);
                    }
                } finally {
                    ((MapExtractorHelper) MapHelper.this.extractorHelperRef.get()).getWakeLock().release();
                    MapHelper.this.extractorHelperRef.set(null);
                }
            }
        }

        @Override // it.kynetics.imwatch.iws.profile.map.MapMessageExtractor.ExtractorCallback
        public void extractionStarted(MapMessageExtractor mapMessageExtractor, Thread thread) {
            PowerManager.WakeLock newWakeLock = MapHelper.this.pm.newWakeLock(1, MapHelper.TAG + "-" + thread.getName() + "-handle" + mapMessageExtractor.getHandle());
            newWakeLock.acquire();
            MapHelper.this.startThreadLock.lock();
            try {
                ((PowerManager.WakeLock) MapHelper.this.threadStartWlArray.get(mapMessageExtractor.getHandle())).release();
                MapHelper.this.threadStartWlArray.remove(mapMessageExtractor.getHandle());
                MapHelper.this.startThreadLock.unlock();
                MapHelper.this.extractorHelperRef.set(new MapExtractorHelper(mapMessageExtractor, thread, newWakeLock));
            } catch (Throwable th) {
                MapHelper.this.startThreadLock.unlock();
                throw th;
            }
        }
    }

    private class MapEventCallback extends MapEventCallbackAdaper {
        private MapEventCallback() {
        }

        @Override // it.kynetics.imwatch.iws.profile.map.MapEventCallbackAdaper
        public void connectionStatusEvent(MAPM.ConnectionType connectionType, BluetoothAddress bluetoothAddress, int i, MAPM.ConnectionStatus connectionStatus) {
            super.connectionStatusEvent(connectionType, bluetoothAddress, i, connectionStatus);
            MapHelper.this.connectionStatusEvent(bluetoothAddress, i, connectionStatus);
        }

        @Override // it.kynetics.imwatch.iws.profile.map.MapEventCallbackAdaper
        public void disconnectedEvent(MAPM.ConnectionType connectionType, BluetoothAddress bluetoothAddress, int i) {
            Log.d(MapHelper.TAG, "Map disconnected");
            MapHelper.this.disconnectionStatusEvent(bluetoothAddress);
        }

        @Override // it.kynetics.imwatch.iws.profile.map.MapEventCallbackAdaper
        public void getMessageListingResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, boolean z, Calendar calendar, boolean z2, int i2, boolean z3, int i3, byte[] bArr) {
            super.getMessageListingResponseEvent(bluetoothAddress, i, responseStatusCode, z, calendar, z2, i2, z3, i3, bArr);
            MapHelper.this.getMessageListingResponseEvent(responseStatusCode, z3, bArr);
        }

        @Override // it.kynetics.imwatch.iws.profile.map.MapEventCallbackAdaper
        public void getMessageResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, MAPM.FractionDeliver fractionDeliver, boolean z, byte[] bArr) {
            super.getMessageResponseEvent(bluetoothAddress, i, responseStatusCode, fractionDeliver, z, bArr);
            MapHelper.this.getMessageResponseEvent(responseStatusCode, bArr);
        }

        @Override // it.kynetics.imwatch.iws.profile.map.MapEventCallbackAdaper
        public void notificationIndicationEvent(BluetoothAddress bluetoothAddress, int i, boolean z, byte[] bArr) {
            super.notificationIndicationEvent(bluetoothAddress, i, z, bArr);
            if (bArr == null) {
                return;
            }
            MapHelper.this.notificationIndicationEvent(bluetoothAddress, i, z, bArr);
        }

        @Override // it.kynetics.imwatch.iws.profile.map.MapEventCallbackAdaper
        public void setFolderResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, String str) {
            super.setFolderResponseEvent(bluetoothAddress, i, responseStatusCode, str);
            MapHelper.this.setFolderResponseEvent(responseStatusCode);
        }
    }

    public MapHelper(ImWatchService imWatchService) throws ServerNotReachableException {
        super(imWatchService, BluetoothProfileType.MESSAGES);
        this.DEBUG = DebugHelper.isDebug();
        this.mMessageListingBuffer = new byte[0];
        this.startThreadLock = new ReentrantLock();
        this.connectedDevices = new BluetoothAddress[0];
        this.extractorHelperRef = new AtomicReference<>();
        this.mapManager = new MAPM.MessageAccessClientManager(new MapEventCallback());
        this.retrieveMessagesExecutorService = Executors.newSingleThreadExecutor();
        this.pm = (PowerManager) imWatchService.getSystemService("power");
        this.notificationWl = this.pm.newWakeLock(1, TAG + "-notification");
        this.notificationWl.setReferenceCounted(false);
        this.threadStartWlArray = new HashMap(1);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void disconnectionStatusEvent(BluetoothAddress bluetoothAddress) {
        super.disconnectedEvent(bluetoothAddress, this);
        this.connectedDevices = new BluetoothAddress[0];
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected void blockingDisconnect(BluetoothAddress bluetoothAddress) throws IwsCodedException {
        String string;
        int disconnectRemoteDevice = disconnectRemoteDevice(bluetoothAddress);
        if (disconnectRemoteDevice != 0) {
            synchronized (this.mImWatchSvcLock) {
                string = this.mImWatchSvc.getString(R.string.err_disconnection_failed);
            }
            throw new IwsCodedException(disconnectRemoteDevice, String.format("%s%s%d", getErrorPrefix(), string, Integer.valueOf(disconnectRemoteDevice)));
        }
        Log.d(TAG, "Profile disconnected successfully");
        this.connectedDevices = new BluetoothAddress[0];
        super.notifyDisconnection();
        super.disconnectedEvent(bluetoothAddress, this);
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected int connectRemoteDevice(BluetoothAddress bluetoothAddress, BluetoothProfileInfo bluetoothProfileInfo) {
        return this.mapManager.connectRemoteDevice(bluetoothAddress, bluetoothProfileInfo.getPort(), bluetoothProfileInfo.getInstanceID(), EnumSet.of(MAPM.ConnectionFlags.REQUIRE_AUTHENTICATION), false);
    }

    public void connectionStatusEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ConnectionStatus connectionStatus) {
        this.mapManager.enableNotifications(bluetoothAddress, i, true);
        if (connectionStatus == MAPM.ConnectionStatus.SUCCESS) {
            this.connectedDevices = new BluetoothAddress[]{bluetoothAddress};
            this.mapManager.enableNotifications(bluetoothAddress, i, true);
            Log.d(TAG, "Map Connected");
            super.connectedEvent(bluetoothAddress);
        }
        super.handleConnectionStatusEvent(bluetoothAddress, connectionStatus);
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public String connectionStatusName(MAPM.ConnectionStatus connectionStatus) {
        return connectionStatus.name();
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected int disconnectRemoteDevice(BluetoothAddress bluetoothAddress) {
        try {
            return this.mapManager.disconnect(MAPM.ConnectionCategory.MESSAGE_ACCESS, bluetoothAddress, parseRemoteMessageAccessServices(bluetoothAddress).getInstanceID());
        } catch (UnsupportedProfileException e) {
            return -1;
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public void dispose() throws IwsException {
        super.dispose();
        if (this.extractorHelperRef.get() != null) {
            this.extractorHelperRef.get().getThread().interrupt();
        }
        BluetoothAddress connectedAddress = super.getConnectedAddress();
        if (connectedAddress != null) {
            blockingDisconnect(connectedAddress);
        }
        this.mapManager.dispose();
    }

    public void getMessageListingResponseEvent(MAPM.ResponseStatusCode responseStatusCode, boolean z, byte[] bArr) {
        byte[] bArr2;
        if (responseStatusCode != MAPM.ResponseStatusCode.SUCCESS) {
            Log.d(TAG, "Get message listing failed");
            this.extractorHelperRef.get().getThread().interrupt();
            return;
        }
        if (!z) {
            Log.e(TAG, "Other content need to be retrieved. Appending this one...");
            byte[] bArr3 = new byte[this.mMessageListingBuffer.length + bArr.length];
            System.arraycopy(this.mMessageListingBuffer, 0, bArr3, 0, this.mMessageListingBuffer.length);
            System.arraycopy(bArr, 0, bArr3, this.mMessageListingBuffer.length, bArr.length);
            this.mMessageListingBuffer = bArr3;
            return;
        }
        Log.e(TAG, "This is the last packet. Parsing...");
        if (bArr != null) {
            bArr2 = new byte[this.mMessageListingBuffer.length + bArr.length];
            System.arraycopy(this.mMessageListingBuffer, 0, bArr2, 0, this.mMessageListingBuffer.length);
            System.arraycopy(bArr, 0, bArr2, this.mMessageListingBuffer.length, bArr.length);
        } else {
            bArr2 = this.mMessageListingBuffer;
            try {
                Thread.sleep(3000L);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        try {
            this.extractorHelperRef.get().getExtractor().notifyMessageListing(new MapXmlParser().parseMessages(new ByteArrayInputStream(bArr2)));
        } catch (IOException e2) {
            Log.e(TAG, "Error reading message listing", e2);
            this.extractorHelperRef.get().getThread().interrupt();
        } catch (XmlPullParserException e3) {
            Log.e(TAG, "Error parsing message listing", e3);
            this.extractorHelperRef.get().getThread().interrupt();
        }
        this.mMessageListingBuffer = new byte[0];
    }

    public void getMessageResponseEvent(MAPM.ResponseStatusCode responseStatusCode, byte[] bArr) {
        if (responseStatusCode != MAPM.ResponseStatusCode.SUCCESS) {
            Log.d(TAG, "Message receive failed");
            this.extractorHelperRef.get().getThread().interrupt();
            return;
        }
        BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(new ByteArrayInputStream(bArr)));
        MapMessageBody parse = MessageTxtParser.getInstance().parse(bufferedReader);
        try {
            bufferedReader.close();
            this.extractorHelperRef.get().getExtractor().notifyGetMessage(parse);
        } catch (IOException e) {
            Log.e(TAG, "Error closing message body reader", e);
            this.extractorHelperRef.get().getThread().interrupt();
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected String getTag() {
        return TAG;
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public boolean isConnectionSuccessfull(MAPM.ConnectionStatus connectionStatus) {
        return connectionStatus == MAPM.ConnectionStatus.SUCCESS;
    }

    public void notificationIndicationEvent(BluetoothAddress bluetoothAddress, int i, boolean z, byte[] bArr) {
        this.notificationWl.acquire(5000L);
        try {
            if (bArr == null) {
                return;
            }
            for (MapEvent mapEvent : new MapXmlParser().parseEvents(new ByteArrayInputStream(bArr))) {
                String attribute = mapEvent.getAttribute(MapEventAttribute.FOLDER);
                if (mapEvent.getAttribute(MapEventAttribute.TYPE).equals(NEW_MESSAGE_EVENT)) {
                    if (attribute.toUpperCase(Locale.US).contains("INBOX")) {
                        if (this.DEBUG) {
                            Log.w(TAG, "This message comes from: " + attribute);
                        }
                        if (this.DEBUG) {
                            Log.w(TAG, mapEvent.getAttribute(MapEventAttribute.TYPE) + ": This event could be good");
                        }
                        String attribute2 = mapEvent.getAttribute(MapEventAttribute.FOLDER);
                        String attribute3 = mapEvent.getAttribute(MapEventAttribute.HANDLE);
                        if (attribute2 == null || attribute3 == null) {
                            Log.d(TAG, "Undefined folder or handle of new message");
                        } else {
                            try {
                                MAPM.MessageType valueOf = MAPM.MessageType.valueOf(mapEvent.getAttribute(MapEventAttribute.MSG_TYPE));
                                if (valueOf == MAPM.MessageType.SMS_GSM || valueOf == MAPM.MessageType.SMS_CDMA) {
                                    this.startThreadLock.lock();
                                    try {
                                        try {
                                            this.retrieveMessagesExecutorService.submit(new MapMessageExtractor(new ExtractorCallbackImpl(), this.mapManager, bluetoothAddress, i, mapEvent));
                                            PowerManager.WakeLock newWakeLock = this.pm.newWakeLock(1, TAG + "-threadstart-handle" + attribute3);
                                            newWakeLock.setReferenceCounted(false);
                                            newWakeLock.acquire(2000L);
                                            this.threadStartWlArray.put(attribute3, newWakeLock);
                                            this.startThreadLock.unlock();
                                        } catch (RejectedExecutionException e) {
                                            Log.d(TAG, "Unable to start extractor thread");
                                            this.startThreadLock.unlock();
                                        }
                                    } catch (Throwable th) {
                                        this.startThreadLock.unlock();
                                        throw th;
                                    }
                                } else {
                                    Log.w(TAG, "Message type not supported yet");
                                }
                            } catch (NumberFormatException e2) {
                                Log.d(TAG, "Failed to parse handle as integer");
                            } catch (IllegalArgumentException e3) {
                                Log.d(TAG, "Unknown message type");
                            }
                        }
                    } else if (this.DEBUG) {
                        Log.w(TAG, "This message doesn't come out from the inbox. It comes from: " + attribute);
                    }
                } else if (this.DEBUG) {
                    Log.w(TAG, mapEvent.getAttribute(MapEventAttribute.TYPE) + ": This event is not for a message received");
                }
            }
        } catch (IOException e4) {
            Log.e(TAG, "Error reading message notifcation", e4);
        } catch (XmlPullParserException e5) {
            Log.e(TAG, "Error parsing message notification", e5);
        } finally {
            this.notificationWl.release();
        }
    }

    public MAPM.MessageAccessServices parseRemoteMessageAccessServices(BluetoothAddress bluetoothAddress) throws UnsupportedProfileException {
        try {
            for (MAPM.MessageAccessServices messageAccessServices : this.mapManager.parseRemoteMessageAccessServices(bluetoothAddress)) {
                if (messageAccessServices.getSupportedMessageTypes().contains(MAPM.SupportedMessageType.SMS_GSM)) {
                    return messageAccessServices;
                }
            }
            throw new UnsupportedProfileException("No service supporting SMS on this device");
        } catch (NullPointerException e) {
            throw new UnsupportedProfileException();
        } catch (BluetopiaPMException e2) {
            throw new UnsupportedProfileException((Throwable) e2);
        }
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    public String preferenceKey(Context context) {
        return context.getString(R.string.bt_messages);
    }

    @Override // it.kynetics.imwatch.iws.profile.AbstractProfileHelper
    protected BluetoothAddress[] queryConnectedDevices() {
        return this.connectedDevices;
    }

    public void setFolderResponseEvent(MAPM.ResponseStatusCode responseStatusCode) {
        if (responseStatusCode == MAPM.ResponseStatusCode.SUCCESS) {
            this.extractorHelperRef.get().getExtractor().notifyFolderChange();
        } else {
            Log.d(TAG, "Change folder failed");
            this.extractorHelperRef.get().getThread().interrupt();
        }
    }
}
