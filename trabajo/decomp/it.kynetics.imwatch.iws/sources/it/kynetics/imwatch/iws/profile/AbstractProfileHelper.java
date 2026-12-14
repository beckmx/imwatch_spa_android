package it.kynetics.imwatch.iws.profile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Message;
import android.os.PowerManager;
import android.preference.PreferenceManager;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.HFRM;
import com.stonestreetone.bluetopiapm.MAPM;
import com.stonestreetone.bluetopiapm.PANM;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.activities.BluetoothDeviceCallbackInterface;
import it.kynetics.imwatch.iws.devm.DevmHelper;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.exc.IwsHfpException;
import it.kynetics.imwatch.iws.exc.IwsMapException;
import it.kynetics.imwatch.iws.exc.IwsPanException;
import it.kynetics.imwatch.iws.utils.AlarmConnectionManager;
import it.kynetics.imwatch.iws.utils.BluetoothAdapterPowerStatus;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;
import it.kynetics.imwatch.iws.utils.BluetoothNotificationUtil;
import it.kynetics.imwatch.iws.utils.BluetoothProfileConnectionStatus;
import it.kynetics.imwatch.iws.utils.BluetoothProfileInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileSupport;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.GraphicError;
import it.kynetics.imwatch.iws.utils.ProfilesConnectionStatus;
import java.util.Arrays;
import java.util.Iterator;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/* loaded from: classes.dex */
public abstract class AbstractProfileHelper<T> {
    private static final long BLOCKING_WAIT_TIME = 100;
    private static final int MAX_RETRIES = 500;
    private static final long PERIODIC_CONNECTIONS_CHECK_TIME = 10;
    private Handler bluetoothActivityHandler;
    private final String mErrorPrefix;
    protected ImWatchService mImWatchSvc;
    private final BluetoothProfileType mProfileType;
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    protected final Object mImWatchSvcLock = new Object();
    private final ReentrantLock mLock = new ReentrantLock();
    private final Condition mCond = this.mLock.newCondition();
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final CopyOnWriteArrayList<BluetoothDeviceCallbackInterface> mBtDevClbkListeners = new CopyOnWriteArrayList<>();
    private final AtomicReference<T> mConnectionStatus = new AtomicReference<>();
    private final AtomicBoolean mDuringDisconnection = new AtomicBoolean();

    protected AbstractProfileHelper(ImWatchService imWatchService, BluetoothProfileType bluetoothProfileType) {
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc = imWatchService;
        }
        this.mProfileType = bluetoothProfileType;
        this.mErrorPrefix = bluetoothProfileType.toString() + ": ";
    }

    private void _checkConnection(boolean z, PowerManager.WakeLock wakeLock) {
        SharedPreferences defaultSharedPreferences;
        DevmHelper devmHelper;
        boolean z2;
        boolean z3 = false;
        if (DEBUG) {
            Log.d(getProfileType().toString(), "Checking " + getProfileType().toString() + " (Screen " + (z ? "ON" : "OFF") + ")");
        }
        if (!z) {
            if (wakeLock.isHeld()) {
                wakeLock.release();
            } else {
                wakeLock.acquire();
            }
        }
        synchronized (this.mImWatchSvcLock) {
            defaultSharedPreferences = PreferenceManager.getDefaultSharedPreferences(this.mImWatchSvc);
        }
        try {
            synchronized (this.mImWatchSvcLock) {
                devmHelper = this.mImWatchSvc.getDevmHelper();
            }
            if (devmHelper.getDevicePowerStatus() == BluetoothAdapterPowerStatus.ON && devmHelper.getPreferredAddressDevice() != null) {
                z3 = true;
            }
            if (z3) {
                synchronized (this.mImWatchSvcLock) {
                    z2 = defaultSharedPreferences.getBoolean(preferenceKey(this.mImWatchSvc), false);
                }
                if (z2 && getConnectionStatus() == BluetoothProfileConnectionStatus.NOT_CONNECTED) {
                    if (connectProfile(z, wakeLock)) {
                        return;
                    }
                } else if (!z2 && getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED) {
                    disconnectProfile();
                }
            }
        } catch (Exception e) {
            synchronized (this.mImWatchSvcLock) {
                GraphicError.showErrorToast(this.mImWatchSvc, e);
                if (VERBOSE) {
                    Log.d(getTag(), "Error while following the profile status.", e);
                }
                if (e instanceof IwsCodedException) {
                    Log.e(getTag(), "Has Bluetooth chip gone nuts? WTF!");
                    synchronized (this.mImWatchSvcLock) {
                        BluetoothNotificationUtil.showNotification(this.mImWatchSvc, BluetoothNotificationUtil.IwsNotificationStatus.BLUETOOTH_ERROR, null, -1);
                    }
                }
            }
        }
        if (z || !wakeLock.isHeld()) {
            return;
        }
        wakeLock.release();
    }

    private boolean connectProfile(boolean z, PowerManager.WakeLock wakeLock) throws IwsException {
        BluetoothAddress preferredAddressDevice;
        BluetoothDeviceInfo bluetoothDeviceInfo;
        synchronized (this.mImWatchSvcLock) {
            preferredAddressDevice = this.mImWatchSvc.getDevmHelper().getPreferredAddressDevice();
        }
        Log.i(getTag(), "Connecting to currently preferred device: " + preferredAddressDevice.toString());
        synchronized (this.mImWatchSvcLock) {
            bluetoothDeviceInfo = this.mImWatchSvc.getDevmHelper().getBluetoothDeviceInfo(this.mImWatchSvc.getDevmHelper().queryRemoteProperties(preferredAddressDevice));
        }
        if (bluetoothDeviceInfo == null) {
            if (DEBUG) {
                Log.d(getTag(), "No Bluetooth device info available yet, waiting");
            }
            if (z || !wakeLock.isHeld()) {
                return true;
            }
            wakeLock.release();
            return true;
        }
        BluetoothProfileInfo bluetoothProfileInfo = bluetoothDeviceInfo.getProfilesInfo().get(getProfileType());
        if (bluetoothProfileInfo.getSupport() != BluetoothProfileSupport.NOT_SUPPORTED) {
            blockingConnect(preferredAddressDevice, bluetoothProfileInfo);
            return false;
        }
        if (DEBUG) {
            Log.i(getTag(), "Bluetooth profile not supported!");
        }
        if (z || !wakeLock.isHeld()) {
            return true;
        }
        wakeLock.release();
        return true;
    }

    private void launchException(BluetoothAddress bluetoothAddress, int i) throws IwsException {
        String string;
        String string2;
        Throwable th = null;
        synchronized (this.mImWatchSvcLock) {
            string = this.mImWatchSvc.getString(R.string.err_connection_callback_not_received);
        }
        if (i >= MAX_RETRIES) {
            th = getTag().equals("PanHelper") ? new IwsPanException(String.format("%s%s", this.mErrorPrefix, string), (PANM.ConnectionStatus) this.mConnectionStatus.get(), bluetoothAddress.toString()) : getTag().equals("HfpHelper") ? new IwsHfpException(String.format("%s%s", this.mErrorPrefix, string), (HFRM.ConnectionStatus) this.mConnectionStatus.get(), bluetoothAddress.toString()) : new IwsMapException(String.format("%s%s", this.mErrorPrefix, string), (MAPM.ConnectionStatus) this.mConnectionStatus.get(), bluetoothAddress.toString());
        } else if (this.mConnectionStatus.get() != null && !isConnectionSuccessfull(this.mConnectionStatus.get())) {
            synchronized (this.mImWatchSvcLock) {
                string2 = this.mImWatchSvc.getString(R.string.err_connection_callback_failed);
            }
            th = getTag().equals("PanHelper") ? new IwsPanException(String.format("%s%s%s", this.mErrorPrefix, string2, connectionStatusName(this.mConnectionStatus.get())), (PANM.ConnectionStatus) this.mConnectionStatus.get(), bluetoothAddress.toString()) : getTag().equals("HfpHelper") ? new IwsHfpException(String.format("%s%s%s", this.mErrorPrefix, string2, connectionStatusName(this.mConnectionStatus.get())), (HFRM.ConnectionStatus) this.mConnectionStatus.get(), bluetoothAddress.toString()) : new IwsMapException(String.format("%s%s", this.mErrorPrefix, string2), (MAPM.ConnectionStatus) this.mConnectionStatus.get(), bluetoothAddress.toString());
        }
        if (th != null) {
            adviseExceptionBluetoothActivity(bluetoothAddress);
            throw th;
        }
    }

    private int tryConnect(BluetoothAddress bluetoothAddress, BluetoothProfileInfo bluetoothProfileInfo) throws IwsCodedException {
        Log.i(getTag(), "Trying to connect to " + bluetoothAddress.toString());
        this.mConnectionStatus.set(null);
        return connectRemoteDevice(bluetoothAddress, bluetoothProfileInfo);
    }

    public void addCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface) {
        if (bluetoothDeviceCallbackInterface == null) {
            return;
        }
        this.mBtDevClbkListeners.add(bluetoothDeviceCallbackInterface);
    }

    public void adviseExceptionBluetoothActivity(BluetoothAddress bluetoothAddress) {
        synchronized (this.mImWatchSvcLock) {
            this.bluetoothActivityHandler = this.mImWatchSvc.getBluetoothActivityHandler();
        }
        if (this.bluetoothActivityHandler != null) {
            Message obtainMessage = this.bluetoothActivityHandler.obtainMessage();
            obtainMessage.what = 2;
            obtainMessage.obj = bluetoothAddress.toString();
            this.bluetoothActivityHandler.sendMessage(obtainMessage);
        }
    }

    protected void blockingConnect(BluetoothAddress bluetoothAddress, BluetoothProfileInfo bluetoothProfileInfo) throws IwsException {
        launchException(bluetoothAddress, tryConnect(bluetoothAddress, bluetoothProfileInfo));
    }

    protected void blockingDisconnect(BluetoothAddress bluetoothAddress) throws IwsCodedException {
        synchronized (this.mDuringDisconnection) {
            tryDisconnect(bluetoothAddress);
            while (this.mDuringDisconnection.get()) {
                try {
                    this.mDuringDisconnection.wait(BLOCKING_WAIT_TIME);
                } catch (InterruptedException e) {
                    throw new AssertionError();
                }
            }
        }
    }

    public void checkConnection(PowerManager.WakeLock wakeLock) {
        _checkConnection(AlarmConnectionManager.mIsScreenOn, wakeLock);
    }

    public void connectBeforeAgent(Handler handler) {
        PowerManager powerManager;
        SharedPreferences defaultSharedPreferences;
        DevmHelper devmHelper;
        boolean z;
        BluetoothAddress preferredAddressDevice;
        BluetoothDeviceInfo bluetoothDeviceInfo;
        synchronized (this.mImWatchSvcLock) {
            powerManager = (PowerManager) this.mImWatchSvc.getSystemService("power");
        }
        PowerManager.WakeLock newWakeLock = powerManager.newWakeLock(1, "BeforeAgent");
        newWakeLock.acquire();
        boolean z2 = true;
        if (DEBUG) {
            Log.i(getTag(), "Must connect Tethering before launching the agent");
        }
        synchronized (this.mImWatchSvcLock) {
            defaultSharedPreferences = PreferenceManager.getDefaultSharedPreferences(this.mImWatchSvc);
        }
        try {
            synchronized (this.mImWatchSvcLock) {
                devmHelper = this.mImWatchSvc.getDevmHelper();
            }
            if (devmHelper.getDevicePowerStatus() == BluetoothAdapterPowerStatus.ON && devmHelper.getPreferredAddressDevice() != null) {
                synchronized (this.mImWatchSvcLock) {
                    z = defaultSharedPreferences.getBoolean(preferenceKey(this.mImWatchSvc), false);
                }
                if (z && getConnectionStatus() == BluetoothProfileConnectionStatus.NOT_CONNECTED) {
                    synchronized (this.mImWatchSvcLock) {
                        preferredAddressDevice = this.mImWatchSvc.getDevmHelper().getPreferredAddressDevice();
                    }
                    Log.i(getTag(), "Connecting to currently preferred device: " + preferredAddressDevice.toString());
                    synchronized (this.mImWatchSvcLock) {
                        bluetoothDeviceInfo = this.mImWatchSvc.getDevmHelper().getBluetoothDeviceInfo(this.mImWatchSvc.getDevmHelper().queryRemoteProperties(preferredAddressDevice));
                    }
                    if (bluetoothDeviceInfo == null) {
                        if (DEBUG) {
                            Log.d(getTag(), "No Bluetooth device info available yet, waiting");
                        }
                        handler.sendEmptyMessage(2);
                        newWakeLock.release();
                        return;
                    }
                    BluetoothProfileInfo bluetoothProfileInfo = bluetoothDeviceInfo.getProfilesInfo().get(getProfileType());
                    if (bluetoothProfileInfo.getSupport() == BluetoothProfileSupport.NOT_SUPPORTED) {
                        if (DEBUG) {
                            Log.i(getTag(), "Bluetooth profile not supported!");
                        }
                        handler.sendEmptyMessage(2);
                        newWakeLock.release();
                        return;
                    }
                    blockingConnect(preferredAddressDevice, bluetoothProfileInfo);
                } else {
                    Log.i(getTag(), "Tethering not connected. Aborting imAgent routine");
                    z2 = false;
                }
            } else {
                Log.i(getTag(), "Tethering not connected. Aborting imAgent routine");
                z2 = false;
            }
        } catch (Exception e) {
            synchronized (this.mImWatchSvcLock) {
                GraphicError.showErrorToast(this.mImWatchSvc, e);
                if (VERBOSE) {
                    Log.d(getTag(), "Error while following the profile status.", e);
                }
                z2 = false;
            }
        }
        if (z2) {
            handler.sendEmptyMessage(1);
        } else {
            handler.sendEmptyMessage(2);
        }
        newWakeLock.release();
    }

    protected abstract int connectRemoteDevice(BluetoothAddress bluetoothAddress, BluetoothProfileInfo bluetoothProfileInfo);

    /* JADX INFO: Access modifiers changed from: protected */
    public void connectedEvent(BluetoothAddress bluetoothAddress) {
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc.getDevmHelper().connectedEvent(bluetoothAddress);
        }
        switch (getProfileType()) {
            case CALLS:
                ProfilesConnectionStatus.setCallsConnected(true);
                break;
            case TETHERING:
                ProfilesConnectionStatus.setTetheringConnected(true);
                break;
            case MESSAGES:
                ProfilesConnectionStatus.setMapConnected(true);
                break;
        }
        notifyConnection();
    }

    public void connectionSetpointChanged() {
        this.mLock.lock();
        try {
            this.mCond.signalAll();
        } finally {
            this.mLock.unlock();
        }
    }

    protected abstract String connectionStatusName(T t);

    public void disconnectProfile() throws IwsException {
        if (DEBUG) {
            Log.w(getProfileType().toString(), "Manually disconnecting the profile");
        }
        blockingDisconnect(getConnectedAddress());
    }

    public void disconnectProfile(BluetoothAddress bluetoothAddress) throws IwsCodedException {
        if (DEBUG) {
            Log.w(getProfileType().toString(), "Manually disconnecting the profile");
        }
        blockingDisconnect(bluetoothAddress);
    }

    protected abstract int disconnectRemoteDevice(BluetoothAddress bluetoothAddress);

    protected void disconnectedEvent(BluetoothAddress bluetoothAddress, AbstractProfileHelper abstractProfileHelper) {
        synchronized (this.mDuringDisconnection) {
            this.mDuringDisconnection.set(false);
            notifyDisconnection();
            this.mDuringDisconnection.notifyAll();
        }
        switch (this.mProfileType) {
            case CALLS:
                synchronized (this.mImWatchSvcLock) {
                    this.mImWatchSvc.setHfpConnected(false);
                }
                ProfilesConnectionStatus.setCallsConnected(false);
                break;
            case TETHERING:
                synchronized (this.mImWatchSvcLock) {
                    this.mImWatchSvc.setPanConnected(false);
                }
                ProfilesConnectionStatus.setTetheringConnected(false);
                break;
            case MESSAGES:
                synchronized (this.mImWatchSvcLock) {
                    this.mImWatchSvc.setMapConnected(false);
                }
                ProfilesConnectionStatus.setMapConnected(false);
                break;
        }
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc.handleDisconnectedEvent(this.mProfileType);
        }
    }

    protected void dispose() throws IwsException {
        this.mExecutor.shutdown();
        while (!this.mExecutor.isTerminated()) {
            try {
                Thread.sleep(BLOCKING_WAIT_TIME);
            } catch (InterruptedException e) {
                throw new AssertionError();
            }
        }
    }

    public final BluetoothAddress getConnectedAddress() throws IwsException {
        String string;
        String string2;
        BluetoothAddress[] queryConnectedDevices = queryConnectedDevices();
        if (VERBOSE) {
            Log.d(getTag(), "Currently connected devices = " + Arrays.toString(queryConnectedDevices));
        }
        if (queryConnectedDevices == null) {
            synchronized (this.mImWatchSvcLock) {
                string2 = this.mImWatchSvc.getString(R.string.err_query_connected_devices_failed);
            }
            throw new IwsException(this.mErrorPrefix + string2);
        }
        if (queryConnectedDevices.length <= 1) {
            if (queryConnectedDevices.length == 0) {
                return null;
            }
            return queryConnectedDevices[0];
        }
        synchronized (this.mImWatchSvcLock) {
            string = this.mImWatchSvc.getString(R.string.err_more_than_one_device_connected);
        }
        throw new IwsException(this.mErrorPrefix + string);
    }

    public BluetoothProfileConnectionStatus getConnectionStatus() throws IwsException {
        return getConnectedAddress() != null ? BluetoothProfileConnectionStatus.CONNECTED : BluetoothProfileConnectionStatus.NOT_CONNECTED;
    }

    protected final String getErrorPrefix() {
        return this.mErrorPrefix;
    }

    final BluetoothProfileType getProfileType() {
        return this.mProfileType;
    }

    protected abstract String getTag();

    /* JADX INFO: Access modifiers changed from: protected */
    public void handleConnectionStatusEvent(BluetoothAddress bluetoothAddress, T t) {
        this.mConnectionStatus.set(t);
        if (!isConnectionSuccessfull(t)) {
            if (this.mConnectionStatus.get() instanceof PANM.ConnectionStatus) {
                synchronized (this.mImWatchSvcLock) {
                    this.mImWatchSvc.setPanConnected(false);
                }
                ProfilesConnectionStatus.setTetheringConnected(false);
            }
            if (this.mConnectionStatus.get() instanceof HFRM.ConnectionStatus) {
                synchronized (this.mImWatchSvcLock) {
                    this.mImWatchSvc.setHfpConnected(false);
                }
                ProfilesConnectionStatus.setCallsConnected(false);
                return;
            }
            return;
        }
        if (this.mConnectionStatus.get() instanceof PANM.ConnectionStatus) {
            synchronized (this.mImWatchSvcLock) {
                this.mImWatchSvc.setPanConnected(true);
            }
            ProfilesConnectionStatus.setTetheringConnected(true);
        }
        if (this.mConnectionStatus.get() instanceof HFRM.ConnectionStatus) {
            synchronized (this.mImWatchSvcLock) {
                this.mImWatchSvc.setHfpConnected(true);
            }
            ProfilesConnectionStatus.setCallsConnected(true);
        }
        if (this.mConnectionStatus.get() instanceof MAPM.ConnectionStatus) {
            synchronized (this.mImWatchSvcLock) {
                this.mImWatchSvc.setMapConnected(true);
            }
            ProfilesConnectionStatus.setMapConnected(true);
        }
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc.handleConnectedEvent(this.mProfileType);
            this.bluetoothActivityHandler = this.mImWatchSvc.getBluetoothActivityHandler();
        }
        if (this.bluetoothActivityHandler != null) {
            Message obtainMessage = this.bluetoothActivityHandler.obtainMessage();
            obtainMessage.what = 1;
            obtainMessage.obj = bluetoothAddress.toString();
            this.bluetoothActivityHandler.sendMessage(obtainMessage);
        }
    }

    protected abstract boolean isConnectionSuccessfull(T t);

    protected void notifyConnection() {
        Iterator<BluetoothDeviceCallbackInterface> it2 = this.mBtDevClbkListeners.iterator();
        while (it2.hasNext()) {
            it2.next().connectionStatusChanged(this.mProfileType, BluetoothProfileConnectionStatus.CONNECTED);
        }
        synchronized (this.mImWatchSvcLock) {
            BluetoothNotificationUtil.notifyConnection(this.mImWatchSvc, this.mProfileType);
        }
    }

    protected void notifyDisconnection() {
        Iterator<BluetoothDeviceCallbackInterface> it2 = this.mBtDevClbkListeners.iterator();
        while (it2.hasNext()) {
            it2.next().connectionStatusChanged(this.mProfileType, BluetoothProfileConnectionStatus.NOT_CONNECTED);
        }
        synchronized (this.mImWatchSvcLock) {
            BluetoothNotificationUtil.notifyDisconnection(this.mImWatchSvc, this.mProfileType);
        }
    }

    public abstract String preferenceKey(Context context);

    protected abstract BluetoothAddress[] queryConnectedDevices();

    public void removeCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface) {
        if (bluetoothDeviceCallbackInterface == null) {
            return;
        }
        this.mBtDevClbkListeners.remove(bluetoothDeviceCallbackInterface);
    }

    public void setServiceInstance(ImWatchService imWatchService) {
        if (imWatchService == null) {
            throw new NullPointerException("The service cannot be null");
        }
        synchronized (this.mImWatchSvcLock) {
            this.mImWatchSvc = imWatchService;
        }
    }

    protected void tryDisconnect(BluetoothAddress bluetoothAddress) throws IwsCodedException {
        String string;
        this.mDuringDisconnection.set(true);
        int disconnectRemoteDevice = disconnectRemoteDevice(bluetoothAddress);
        if (disconnectRemoteDevice != 0) {
            this.mDuringDisconnection.set(false);
            synchronized (this.mImWatchSvcLock) {
                string = this.mImWatchSvc.getString(R.string.err_disconnection_failed);
            }
            throw new IwsCodedException(disconnectRemoteDevice, String.format("%s%s%d", this.mErrorPrefix, string, Integer.valueOf(disconnectRemoteDevice)));
        }
    }

    protected void waitForSignal() throws InterruptedException {
        this.mLock.lock();
        try {
            if (this.mCond.await(PERIODIC_CONNECTIONS_CHECK_TIME, TimeUnit.SECONDS) && DEBUG) {
                Log.d(getTag(), "Signal received!");
            }
        } finally {
            this.mLock.unlock();
        }
    }
}
