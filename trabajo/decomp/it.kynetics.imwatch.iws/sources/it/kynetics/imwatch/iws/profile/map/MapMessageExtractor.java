package it.kynetics.imwatch.iws.profile.map;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.BluetopiaPMException;
import com.stonestreetone.bluetopiapm.MAPM;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.map.MapEventAttribute;
import it.kynetics.imwatch.iws.map.MapMsgAttribute;
import it.kynetics.imwatch.iws.profile.map.datatype.MapEvent;
import it.kynetics.imwatch.iws.profile.map.datatype.MapMessage;
import it.kynetics.imwatch.iws.profile.map.datatype.MapMessageBody;
import it.kynetics.imwatch.iws.profile.map.datatype.MapMsg;
import java.util.Calendar;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/* loaded from: classes.dex */
public class MapMessageExtractor implements Runnable {
    private static final int CHANGE_FOLDER_TIMEOUT = 5;
    private static final int FOLDER_LISTING_TIMEOUT = 5;
    private static final int GET_MESSAGE_TIMEOUT = 10;
    private static final int MAX_MESSAGES_NUMBER = 1;
    private static final short MAX_SUBJECT_LENGTH = Short.MAX_VALUE;
    private static final String TAG = MapMessageExtractor.class.getSimpleName();
    private final ExtractorCallback extractorCallback;
    private final int instanceID;
    private final MapEvent mapEventNotificaton;
    private final MAPM.MessageAccessClientManager mapManager;
    private MapMessageBody messageBody;
    private List<MapMsg> msgs;
    private final BluetoothAddress remoteDeviceAddress;
    private MapMsg currentMsg = null;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition setFolderFinished = this.lock.newCondition();
    private final Condition getFolderListingFinished = this.lock.newCondition();
    private final Condition getMessageFinished = this.lock.newCondition();

    public interface ExtractorCallback {
        void extractionFinished(MapMessage mapMessage);

        void extractionStarted(MapMessageExtractor mapMessageExtractor, Thread thread);
    }

    public MapMessageExtractor(ExtractorCallback extractorCallback, MAPM.MessageAccessClientManager messageAccessClientManager, BluetoothAddress bluetoothAddress, int i, MapEvent mapEvent) {
        this.extractorCallback = extractorCallback;
        this.mapManager = messageAccessClientManager;
        this.remoteDeviceAddress = bluetoothAddress;
        this.instanceID = i;
        this.mapEventNotificaton = mapEvent;
    }

    private void requestAndWaitFolderChange() throws BluetopiaPMException, IwsException, InterruptedException {
        this.lock.lock();
        try {
            String queryCurrentFolder = this.mapManager.queryCurrentFolder(this.remoteDeviceAddress, this.instanceID);
            Log.d(TAG, "Current folder is " + queryCurrentFolder);
            String attribute = this.mapEventNotificaton.getAttribute(MapEventAttribute.FOLDER);
            if (queryCurrentFolder == null || !queryCurrentFolder.equals(attribute)) {
                Log.d(TAG, "Changing folder to " + attribute);
                if (this.mapManager.setFolderAbsolute(this.remoteDeviceAddress, this.instanceID, attribute) != 0) {
                    throw new IwsException("Failed to change folder");
                }
                if (!this.setFolderFinished.await(5L, TimeUnit.SECONDS)) {
                    throw new IwsException("Failed to change message folder in 5 seconds");
                }
            }
        } finally {
            this.lock.unlock();
        }
    }

    private void requestAndWaitGetMessage() throws IwsException, InterruptedException {
        this.lock.lock();
        try {
            String attribute = this.mapEventNotificaton.getAttribute(MapEventAttribute.HANDLE);
            Log.d(TAG, "Retrieving message with handle " + attribute);
            if (this.mapManager.getMessage(this.remoteDeviceAddress, this.instanceID, attribute, false, MAPM.CharSet.UTF8, MAPM.FractionRequest.FIRST) != 0) {
                throw new IwsException("Failed to get message");
            }
            if (this.getMessageFinished.await(10L, TimeUnit.SECONDS) ? false : true) {
                throw new IwsException("Failed to retrieve message in 10");
            }
        } finally {
            this.lock.unlock();
        }
    }

    private void requestAndWaitMessageListing() throws IwsException, InterruptedException {
        this.lock.lock();
        try {
            EnumSet allOf = EnumSet.allOf(MAPM.MessageListingParameter.class);
            allOf.remove(MAPM.MessageListingParameter.ATTACHMENT_SIZE);
            EnumSet.of(MAPM.MessageType.SMS_GSM, MAPM.MessageType.SMS_CDMA);
            if (this.mapManager.getMessageListing(this.remoteDeviceAddress, this.instanceID, (String) null, 1, 0, new MAPM.ListingInfo(MAX_SUBJECT_LENGTH, allOf, (EnumSet) null, (Calendar) null, (Calendar) null, (MAPM.FilterReadStatus) null, (String) null, (String) null, (MAPM.FilterPriority) null)) != 0) {
                throw new IwsException("Failed to get folder listing");
            }
            if (!this.getFolderListingFinished.await(5L, TimeUnit.SECONDS)) {
                throw new IwsException("Failed to get folder listing in 5 seconds");
            }
            String attribute = this.mapEventNotificaton.getAttribute(MapEventAttribute.HANDLE);
            Iterator<MapMsg> it2 = this.msgs.iterator();
            while (true) {
                if (!it2.hasNext()) {
                    break;
                }
                MapMsg next = it2.next();
                if (attribute.equals(next.getAttribute(MapMsgAttribute.HANDLE))) {
                    this.currentMsg = next;
                    break;
                }
            }
            if (this.currentMsg == null) {
                throw new IwsException("Unable to find the message we are trying to retrieve in its folder");
            }
        } finally {
            this.lock.unlock();
        }
    }

    public String getHandle() {
        return this.mapEventNotificaton.getAttribute(MapEventAttribute.HANDLE);
    }

    void notifyFolderChange() {
        this.lock.lock();
        try {
            this.setFolderFinished.signalAll();
        } finally {
            this.lock.unlock();
        }
    }

    void notifyGetMessage(MapMessageBody mapMessageBody) {
        this.lock.lock();
        try {
            this.messageBody = mapMessageBody;
            this.getMessageFinished.signalAll();
        } finally {
            this.lock.unlock();
        }
    }

    void notifyMessageListing(List<MapMsg> list) {
        this.lock.lock();
        try {
            this.msgs = list;
            this.getFolderListingFinished.signalAll();
        } finally {
            this.lock.unlock();
        }
    }

    @Override // java.lang.Runnable
    public void run() {
        this.extractorCallback.extractionStarted(this, Thread.currentThread());
        try {
            try {
                requestAndWaitFolderChange();
                requestAndWaitMessageListing();
                requestAndWaitGetMessage();
                this.extractorCallback.extractionFinished(new MapMessage(this.mapEventNotificaton, this.currentMsg, this.messageBody));
            } catch (Exception e) {
                e.printStackTrace();
                this.extractorCallback.extractionFinished(null);
            }
        } catch (Throwable th) {
            this.extractorCallback.extractionFinished(null);
            throw th;
        }
    }
}
