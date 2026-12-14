package it.kynetics.imwatch.iws.profile.pba;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Contacts;
import android.text.TextUtils;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.PBAM;
import com.stonestreetone.bluetopiapm.ServerNotReachableException;
import dalvik.system.TemporaryDirectory;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.devm.DevmHelper;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.pba.Signal;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.VCardBufferReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.sourceforge.cardme.vcard.VCard;
import net.sourceforge.cardme.vcard.features.FormattedNameFeature;
import net.sourceforge.cardme.vcard.features.TelephoneFeature;
import net.sourceforge.cardme.vcard.types.parameters.TelephoneParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XTelephoneParameterType;

/* loaded from: classes.dex */
public class PbaHelper {
    private static final int ERROR_CALL_IN_PROGRESS = -3;
    private static final int ERROR_DOWNLOAD_ALREADY_STOPPED = -2;
    private static final int ERROR_DOWNLOAD_IN_PROGRESS = -1;
    private static final String OBJ_NAME_PAR_STR = "telecom/pb.vcf";
    private static final int OK_CLOSE = 0;
    private static final int OK_STATUS = 0;
    private static final int START_INDEX_ZERO = 0;
    private static final int UNLIMITED_COUNT = 65535;
    private File mBufferFile;
    private ExecutorService mExecutorService;
    private final ImWatchService mIwService;
    private PBAM.PhonebookAccessClientManager mPbaManager;
    private volatile boolean mThreadSuspended;
    private static final String TAG = PbaHelper.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private final Object mConnLock = new Object();
    private final Object mDataLock = new Object();
    private final Object mSizeLock = new Object();
    private final Object mSuspendLock = new Object();
    private final Object mExeSynToken = new Object();
    private final AtomicBoolean mConnected = new AtomicBoolean(false);
    private final AtomicReference<BluetoothAddress> mConnectedAddress = new AtomicReference<>();

    private class PbaEventCallbackHandler extends PbaClientEventCallbackAdapter {
        private PbaEventCallbackHandler() {
        }

        @Override // it.kynetics.imwatch.iws.profile.pba.PbaClientEventCallbackAdapter
        public void connectionStatusEvent(BluetoothAddress bluetoothAddress, PBAM.ConnectionStatus connectionStatus) {
            super.connectionStatusEvent(bluetoothAddress, connectionStatus);
            PbaHelper.this.handleConnectionStatusEvent(bluetoothAddress, connectionStatus);
        }

        @Override // it.kynetics.imwatch.iws.profile.pba.PbaClientEventCallbackAdapter
        public void disconnectedEvent(BluetoothAddress bluetoothAddress, int i) {
            super.disconnectedEvent(bluetoothAddress, i);
            PbaHelper.this.handleDisconnectedEvent(i);
        }

        @Override // it.kynetics.imwatch.iws.profile.pba.PbaClientEventCallbackAdapter
        public void phoneBookSizeEvent(BluetoothAddress bluetoothAddress, int i, int i2) {
            super.phoneBookSizeEvent(bluetoothAddress, i, i2);
            PbaHelper.this.handlePhoneBookSizeEvent(i, i2);
        }

        @Override // it.kynetics.imwatch.iws.profile.pba.PbaClientEventCallbackAdapter
        public void vCardDataEvent(BluetoothAddress bluetoothAddress, int i, boolean z, int i2, byte[] bArr) {
            super.vCardDataEvent(bluetoothAddress, i, z, i2, bArr);
            if (PbaHelper.VERBOSE) {
                Log.v(PbaHelper.TAG, String.format("vCardDataEvent:\n\t> Status: %1$d, isFinal: %2$b, newMissedCalls: %3$d, data (size): %4$d", Integer.valueOf(i), Boolean.valueOf(z), Integer.valueOf(i2), Integer.valueOf(bArr.length)));
            }
            try {
                PbaHelper.this.handleVCardDataEvent(z, bArr);
            } catch (IwsException e) {
                Log.e(PbaHelper.TAG, "Error while handling vCard data reception!", e);
                PbaHelper.this.cancelDownload();
            }
        }
    }

    private class PhoneBookPullerRunnable implements Runnable {
        private PhoneBookPullerRunnable() {
        }

        @Override // java.lang.Runnable
        public void run() {
            try {
                if (PbaHelper.VERBOSE) {
                    Log.v(PbaHelper.TAG, "Create PhonebookAccessClientManager");
                }
                PbaHelper.this.establishPBAPConnection();
                PbaHelper.this.pullPhoneAddressbook();
            } catch (IwsCodedException e) {
                PbaHelper.this.sendBroadcast(Signal.BROKEN, e.getMessage());
            } catch (IwsException e2) {
                PbaHelper.this.sendBroadcast(Signal.BROKEN, e2.getMessage());
            } catch (InterruptedException e3) {
                PbaHelper.this.sendBroadcast(Signal.ABORTED, e3.getMessage());
            }
            synchronized (PbaHelper.this.mExeSynToken) {
                PbaHelper.this.mExecutorService = null;
            }
        }
    }

    public PbaHelper(ImWatchService imWatchService) throws IwsException {
        this.mIwService = imWatchService;
        TemporaryDirectory.setUpDirectory(Environment.getDataDirectory());
        try {
            this.mPbaManager = new PBAM.PhonebookAccessClientManager(new PbaEventCallbackHandler());
        } catch (ServerNotReachableException e) {
            throw new IwsException("Unable to reach PBAP server", (Throwable) e);
        }
    }

    private static boolean addPhoneType(ContentValues contentValues, List<String> list, boolean z) {
        int i = ERROR_DOWNLOAD_IN_PROGRESS;
        String str = null;
        boolean z2 = false;
        boolean z3 = false;
        String str2 = null;
        if (list != null && list.size() > 0) {
            for (String str3 : list) {
                if (!z && "PREF".equalsIgnoreCase(str3)) {
                    z = true;
                    z2 = true;
                    if (z3) {
                        break;
                    }
                }
                if (!z3 && "FAX".equalsIgnoreCase(str3)) {
                    z3 = true;
                    if (z2 || z) {
                        break;
                    }
                }
            }
            str2 = list.get(0);
            if ("PREF".equalsIgnoreCase(str2) || "FAX".equalsIgnoreCase(str2)) {
                if (list.size() > 1) {
                    str2 = list.get(1);
                    if ("PREF".equalsIgnoreCase(str2) || "FAX".equalsIgnoreCase(str2)) {
                        str2 = list.size() > 2 ? list.get(2) : null;
                    }
                } else {
                    str2 = null;
                }
            }
            if ("HOME".equalsIgnoreCase(str2)) {
                i = 1;
            } else if ("WORK".equalsIgnoreCase(str2)) {
                i = 3;
            } else if ("CELL".equalsIgnoreCase(str2)) {
                i = 2;
            } else if ("PAGER".equalsIgnoreCase(str2)) {
                i = 6;
            }
        }
        if (i < 0) {
            if (str2 != null) {
                i = 0;
                str = str2;
            } else {
                i = 1;
            }
        }
        if (z3) {
            if (i == 1) {
                i = 5;
            } else if (i == 3) {
                i = 4;
            }
        }
        if (z2) {
            contentValues.put("isprimary", "1");
        }
        if (i == 0) {
            if (TextUtils.isGraphic(str)) {
                contentValues.put("label", str);
            } else {
                i = 7;
            }
        }
        contentValues.put("type", Integer.valueOf(i));
        return z;
    }

    private String capitalize(String str) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append(Character.toUpperCase(str.charAt(0)));
            if (str.length() > 1) {
                sb.append(str.substring(1).toLowerCase());
            }
            return sb.toString();
        } catch (Exception e) {
            return str;
        }
    }

    private static boolean empty(Iterator<?> it2) {
        return it2 == null || !it2.hasNext();
    }

    private static boolean empty(List<?> list) {
        return list == null || list.isEmpty();
    }

    private static boolean empty(FormattedNameFeature formattedNameFeature) {
        if (formattedNameFeature == null) {
            return true;
        }
        String formattedName = formattedNameFeature.getFormattedName();
        return TextUtils.isEmpty(formattedName) || !TextUtils.isGraphic(formattedName);
    }

    private static boolean empty(TelephoneFeature telephoneFeature) {
        return (telephoneFeature != null && telephoneFeature.hasTelephone() && TextUtils.isGraphic(telephoneFeature.getTelephone())) ? false : true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void establishPBAPConnection() throws IwsException, InterruptedException {
        EnumSet of = EnumSet.of(PBAM.ConnectionFlags.REQUIRE_AUTHENTICATION);
        this.mConnected.set(false);
        synchronized (this.mConnLock) {
            if (VERBOSE) {
                Log.v(TAG, "Connecting PBAP...");
            }
            DevmHelper devmHelper = this.mIwService.getDevmHelper();
            BluetoothDeviceInfo bluetoothDeviceInfo = devmHelper.getBluetoothDeviceInfo(devmHelper.queryRemoteProperties(devmHelper.getPreferredAddressDevice()));
            if (bluetoothDeviceInfo == null) {
                sendBroadcast(Signal.NO_SELECTED_DEVICE, "No preferred Bluetooth device selected");
                return;
            }
            int connectRemoteDevice = this.mPbaManager.connectRemoteDevice(bluetoothDeviceInfo.getAddress(), bluetoothDeviceInfo.getProfilesInfo().get(BluetoothProfileType.ADDRESS_BOOK).getPort(), of, false);
            if (connectRemoteDevice != 0) {
                Log.e(TAG, "Error connecting PBAP: " + connectRemoteDevice);
                throw new IwsCodedException(connectRemoteDevice, "Unable to establish a PBA connection");
            }
            long currentTimeMillis = System.currentTimeMillis();
            if (VERBOSE) {
                Log.v(TAG, "Waiting on PBA connection completion...");
            }
            this.mConnLock.wait();
            if (VERBOSE) {
                Log.v(TAG, String.format("PBA connection completion completed (elapsed time: %d)", Long.valueOf(System.currentTimeMillis() - currentTimeMillis)));
            }
            if (!this.mConnected.get()) {
                throw new IwsCodedException(connectRemoteDevice, "Unable to verify the PBA connection state");
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleConnectionStatusEvent(BluetoothAddress bluetoothAddress, PBAM.ConnectionStatus connectionStatus) {
        if (VERBOSE) {
            Log.v(TAG, String.format("handleConnectionStatusEvent (status: %s) on thread %d", connectionStatus.name(), Integer.valueOf(Thread.currentThread().hashCode())));
        }
        if (connectionStatus == PBAM.ConnectionStatus.SUCCESS) {
            if (VERBOSE) {
                Log.v(TAG, "ConnectRemoteDevice... connected!");
            }
            this.mConnected.set(true);
            this.mConnectedAddress.set(bluetoothAddress);
        }
        synchronized (this.mConnLock) {
            this.mConnLock.notifyAll();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleDisconnectedEvent(int i) {
        if (VERBOSE) {
            Log.v(TAG, String.format("handleDisconnectedEvent (reason: %d) on thread %d", Integer.valueOf(i), Integer.valueOf(Thread.currentThread().hashCode())));
        }
        if (i != 0) {
            cancelDownload();
            sendBroadcast(Signal.BROKEN, String.valueOf(i));
        }
        this.mConnectedAddress.set(null);
        this.mConnected.set(false);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handlePhoneBookSizeEvent(int i, int i2) {
        if (VERBOSE) {
            Log.v(TAG, String.format("handlePhoneBookSizeEvent (%d) on thread %d", Integer.valueOf(i2), Integer.valueOf(Thread.currentThread().hashCode())));
        }
        Signal signal = Signal.SIZE;
        String[] strArr = new String[1];
        strArr[0] = i == 0 ? String.valueOf(i2) : "UNKNOWN";
        sendBroadcast(signal, strArr);
        synchronized (this.mSizeLock) {
            this.mSizeLock.notifyAll();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleVCardDataEvent(boolean z, byte[] bArr) throws IwsException {
        FileOutputStream fileOutputStream;
        if (VERBOSE) {
            Log.v(TAG, String.format("handleVCardDataEvent on thread %d", Integer.valueOf(Thread.currentThread().hashCode())));
        }
        if (this.mBufferFile == null) {
            Log.d(TAG, "Initializing vCard buffer file...");
            try {
                this.mBufferFile = File.createTempFile("pbap-vcards", "buffer");
            } catch (IOException e) {
                throw new IwsException("Unable to create the buffer file", e);
            }
        } else if (!this.mBufferFile.exists()) {
            Log.i(TAG, "Ignoring a chunk of vCard data after an I/O error");
            return;
        }
        FileOutputStream fileOutputStream2 = null;
        try {
            try {
                fileOutputStream = new FileOutputStream(this.mBufferFile, true);
            } catch (IOException e2) {
                e = e2;
            }
        } catch (Throwable th) {
            th = th;
        }
        try {
            fileOutputStream.write(bArr);
            if (fileOutputStream != null) {
                try {
                    fileOutputStream.close();
                } catch (IOException e3) {
                    Log.w(TAG, "Unable to close the buffer file! This could lead to pretty much anything", e3);
                }
            }
            if (z) {
                synchronized (this.mDataLock) {
                    this.mDataLock.notifyAll();
                }
            }
        } catch (IOException e4) {
            e = e4;
            fileOutputStream2 = fileOutputStream;
            this.mBufferFile = new File("/this/can't/exist/TROLOLOL");
            throw new IwsException("Unable to write to buffer file", e);
        } catch (Throwable th2) {
            th = th2;
            fileOutputStream2 = fileOutputStream;
            if (fileOutputStream2 != null) {
                try {
                    fileOutputStream2.close();
                } catch (IOException e5) {
                    Log.w(TAG, "Unable to close the buffer file! This could lead to pretty much anything", e5);
                }
            }
            throw th;
        }
    }

    private void insertContactPhoto(byte[] bArr, ContentResolver contentResolver, Uri uri) {
        Uri withAppendedPath = Uri.withAppendedPath(uri, "photo");
        ContentValues contentValues = new ContentValues();
        contentValues.put("data", bArr);
        contentValues.put("download_required", (Integer) 0);
        contentValues.put("exists_on_server", (Integer) 0);
        try {
            contentResolver.insert(withAppendedPath, contentValues);
        } catch (Exception e) {
            Log.w(TAG, "Unable to store a photo in the Contacts database", e);
        }
    }

    private void insertPhoneNumbers(Map<String, List<String>> map, boolean z, ContentResolver contentResolver, Uri uri) {
        Uri withAppendedPath = Uri.withAppendedPath(uri, "phones");
        for (Map.Entry<String, List<String>> entry : map.entrySet()) {
            ContentValues contentValues = new ContentValues();
            contentValues.put("number", normalize(entry.getKey()));
            z = addPhoneType(contentValues, entry.getValue(), z);
            try {
                contentResolver.insert(withAppendedPath, contentValues);
            } catch (Exception e) {
                Log.w(TAG, "Unable to store a phone number in the Contacts database", e);
            }
        }
    }

    private String normalize(String str) {
        if (str == null) {
            return "";
        }
        String replaceAll = str.replaceAll("[\\(\\) \t]", "");
        if (replaceAll.startsWith("00")) {
            replaceAll = replaceAll.replaceFirst("00", "+");
        }
        return replaceAll;
    }

    private void parseAndStoreVCards() throws IwsException {
        try {
            VCardBufferReader vCardBufferReader = new VCardBufferReader(this.mBufferFile);
            int i = 0;
            while (vCardBufferReader.hasNext() && !Thread.currentThread().isInterrupted()) {
                VCard next = vCardBufferReader.next();
                if (next == null) {
                    sendBroadcast(Signal.CARD_STORED, String.valueOf(i));
                } else {
                    i++;
                    try {
                        synchronized (this.mSuspendLock) {
                            if (this.mThreadSuspended) {
                                synchronized (this) {
                                    while (this.mThreadSuspended) {
                                        this.mSuspendLock.wait();
                                    }
                                }
                            }
                        }
                        storeCard(next);
                    } catch (Exception e) {
                        Log.w(TAG, "Unable to insert contact into database.", e);
                    }
                    sendBroadcast(Signal.CARD_STORED, String.valueOf(i));
                }
            }
        } catch (IOException e2) {
            throw new IwsException("Error parsing/storing vCards", e2);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void pullPhoneAddressbook() throws IwsException, InterruptedException {
        boolean isHeld;
        BluetoothAddress bluetoothAddress = this.mConnectedAddress.get();
        if (bluetoothAddress == null) {
            throw new IllegalStateException("PBAP is not connected");
        }
        PowerManager.WakeLock newWakeLock = ((PowerManager) this.mIwService.getSystemService("power")).newWakeLock(536870918, TAG);
        newWakeLock.setReferenceCounted(false);
        newWakeLock.acquire(600000L);
        try {
            pullvCardsFromPBAP();
            if (this.mConnected.get()) {
                if (VERBOSE) {
                    Log.v(TAG, String.format("Disconnecting PBAP on thread: %d", Integer.valueOf(Thread.currentThread().hashCode())));
                }
                int disconnect = this.mPbaManager.disconnect(bluetoothAddress);
                if (disconnect != 0) {
                    throw new IwsCodedException(disconnect, "Error while disconnecting PBAP");
                }
            }
            if (this.mBufferFile == null || !this.mBufferFile.exists()) {
                sendBroadcast(Signal.BROKEN, "No data received");
                if (isHeld) {
                    return;
                } else {
                    return;
                }
            }
            Log.d(TAG, "Deleted " + this.mIwService.getContentResolver().delete(Contacts.People.CONTENT_URI, null, null) + " contact rows");
            parseAndStoreVCards();
            sendBroadcast(Signal.COMPLETED, new String[0]);
            if (this.mConnected.get()) {
                this.mPbaManager.disconnect(bluetoothAddress);
            }
            if (newWakeLock.isHeld()) {
                newWakeLock.release();
            }
        } finally {
            if (this.mConnected.get()) {
                this.mPbaManager.disconnect(bluetoothAddress);
            }
            if (newWakeLock.isHeld()) {
                newWakeLock.release();
            }
        }
    }

    private void pullvCardsFromPBAP() throws IwsCodedException, InterruptedException {
        if (VERBOSE) {
            Log.v(TAG, "pullPhoneBookSize on thread: " + Thread.currentThread().hashCode());
        }
        synchronized (this.mSizeLock) {
            int pullPhoneBookSize = this.mPbaManager.pullPhoneBookSize(this.mConnectedAddress.get());
            if (pullPhoneBookSize != 0) {
                throw new IwsCodedException(pullPhoneBookSize);
            }
            this.mSizeLock.wait();
        }
        EnumSet of = EnumSet.of(PBAM.Filter.FN);
        of.add(PBAM.Filter.N);
        of.add(PBAM.Filter.TEL);
        synchronized (this.mDataLock) {
            if (VERBOSE) {
                Log.v(TAG, "pullPhoneBook on thread: " + Thread.currentThread().hashCode());
            }
            int pullPhoneBook = this.mPbaManager.pullPhoneBook(this.mConnectedAddress.get(), OBJ_NAME_PAR_STR, of, (PBAM.VCardFormat) null, UNLIMITED_COUNT, 0);
            if (pullPhoneBook != 0) {
                throw new IwsCodedException(pullPhoneBook, "Unable to request the phonebook data to phone");
            }
            this.mDataLock.wait();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void sendBroadcast(Signal signal, String... strArr) {
        if (VERBOSE) {
            Log.v(TAG, "Sending broadcast Signal: " + signal.name());
        }
        Intent intent = new Intent();
        intent.setAction(Signal.class.getPackage().getName() + "." + signal.name());
        int length = strArr.length;
        int i = 0;
        int i2 = 0;
        while (i < length) {
            intent.putExtra(String.valueOf(i2), strArr[i]);
            i++;
            i2++;
        }
        this.mIwService.sendOrderedBroadcast(intent, null);
    }

    private void storeCard(VCard vCard) {
        ArrayList arrayList;
        if (vCard == null || empty(vCard.getTelephoneNumbers())) {
            return;
        }
        String formattedName = empty(vCard.getFormattedName()) ? null : vCard.getFormattedName().getFormattedName();
        ContentValues contentValues = new ContentValues();
        HashMap hashMap = new HashMap();
        Iterator<TelephoneFeature> telephoneNumbers = vCard.getTelephoneNumbers();
        TelephoneFeature telephoneFeature = null;
        while (telephoneNumbers.hasNext()) {
            telephoneFeature = telephoneNumbers.next();
            if (!empty(telephoneFeature)) {
                List<TelephoneParameterType> telephoneParameterTypesList = telephoneFeature.getTelephoneParameterTypesList();
                List<XTelephoneParameterType> extendedTelephoneParameterTypesList = telephoneFeature.getExtendedTelephoneParameterTypesList();
                if (!telephoneParameterTypesList.isEmpty()) {
                    arrayList = new ArrayList();
                    Iterator<TelephoneParameterType> it2 = telephoneParameterTypesList.iterator();
                    while (it2.hasNext()) {
                        String description = it2.next().getDescription();
                        if (description == null && TextUtils.isGraphic(description)) {
                            arrayList.add(description);
                        }
                    }
                } else if (extendedTelephoneParameterTypesList == null || extendedTelephoneParameterTypesList.isEmpty()) {
                    arrayList = null;
                } else {
                    arrayList = new ArrayList();
                    for (XTelephoneParameterType xTelephoneParameterType : extendedTelephoneParameterTypesList) {
                        String xtendedTypeName = xTelephoneParameterType.getXtendedTypeName();
                        if (xtendedTypeName != null && !TextUtils.isGraphic(xtendedTypeName)) {
                            arrayList.add(capitalize(xtendedTypeName.substring(xtendedTypeName.toUpperCase().startsWith("X-") ? 2 : 0)));
                        } else if (xTelephoneParameterType.hasXtendedTypeValue()) {
                            arrayList.add(capitalize(xTelephoneParameterType.getXtendedTypeValue().substring(xtendedTypeName.toUpperCase().startsWith("X-") ? 2 : 0)));
                        } else {
                            String description2 = xTelephoneParameterType.getDescription();
                            if (description2 != null && !TextUtils.isGraphic(description2)) {
                                arrayList.add(description2);
                            }
                        }
                    }
                }
                String telephone = telephoneFeature.getTelephone();
                if (empty(arrayList)) {
                    arrayList = null;
                }
                hashMap.put(telephone, arrayList);
            }
        }
        if (telephoneFeature != null && empty(telephoneFeature)) {
            telephoneFeature = null;
        }
        if (formattedName == null && telephoneFeature != null) {
            formattedName = telephoneFeature.getTelephone();
        }
        if (formattedName == null || telephoneFeature == null) {
            return;
        }
        contentValues.put("name", formattedName);
        ContentResolver contentResolver = this.mIwService.getContentResolver();
        insertPhoneNumbers(hashMap, false, contentResolver, contentResolver.insert(Contacts.People.CONTENT_URI, contentValues));
    }

    public int cancelDownload() {
        int i;
        synchronized (this.mExeSynToken) {
            if (isDownloading()) {
                this.mExecutorService.shutdownNow();
                i = 0;
            } else {
                i = ERROR_DOWNLOAD_ALREADY_STOPPED;
            }
        }
        return i;
    }

    public void dispose() throws IwsException {
        if (DEBUG) {
            Log.i(TAG, "Disposing this instance of PbaHelper.");
        }
        this.mPbaManager.dispose();
    }

    public int downloadPhoneBook() {
        int i = 0;
        synchronized (this.mExeSynToken) {
            if (this.mExecutorService != null) {
                i = ERROR_DOWNLOAD_IN_PROGRESS;
            } else {
                this.mExecutorService = Executors.newSingleThreadExecutor();
                if (this.mIwService.getHfpHelper().isCalling()) {
                    sendBroadcast(Signal.ABORTED, new String[0]);
                    i = ERROR_CALL_IN_PROGRESS;
                } else {
                    this.mExecutorService.execute(new PhoneBookPullerRunnable());
                }
            }
        }
        return i;
    }

    public BluetoothAddress getConnectedAddress() {
        return this.mConnectedAddress.get();
    }

    public boolean isDownloading() {
        boolean z;
        synchronized (this.mExeSynToken) {
            z = (this.mExecutorService == null || this.mExecutorService.isShutdown()) ? false : true;
        }
        return z;
    }

    public void setPbaThreadSuspended(boolean z) {
        synchronized (this.mSuspendLock) {
            if (isDownloading()) {
                if (DEBUG) {
                    Log.d(TAG, "Suspend contacts downloading: " + z);
                }
                this.mThreadSuspended = z;
                if (!this.mThreadSuspended) {
                    this.mSuspendLock.notifyAll();
                }
            }
        }
    }
}
