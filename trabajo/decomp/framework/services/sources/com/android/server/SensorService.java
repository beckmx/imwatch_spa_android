package com.android.server;

import android.content.Context;
import android.hardware.ISensorService;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import com.android.internal.app.IBatteryStats;
import com.android.server.am.BatteryStatsService;
import java.util.ArrayList;
import java.util.Iterator;

/* loaded from: classes.dex */
class SensorService extends ISensorService.Stub {
    private static final boolean DEBUG = false;
    private static final int SENSOR_DISABLE = -1;
    static final String TAG = SensorService.class.getSimpleName();
    private static final boolean localLOGV = false;
    final IBatteryStats mBatteryStats = BatteryStatsService.getService();
    ArrayList<Listener> mListeners = new ArrayList<>();

    private static native boolean _sensors_control_activate(int i, boolean z);

    private static native int _sensors_control_init();

    private static native Bundle _sensors_control_open();

    private static native int _sensors_control_set_delay(int i);

    private static native int _sensors_control_wake();

    private final class Listener implements IBinder.DeathRecipient {
        final IBinder mToken;
        int mSensors = 0;
        int mDelay = Integer.MAX_VALUE;

        Listener(IBinder token) {
            this.mToken = token;
        }

        void addSensor(int sensor, int delay) {
            this.mSensors |= 1 << sensor;
            if (this.mDelay > delay) {
                this.mDelay = delay;
            }
        }

        void removeSensor(int sensor) {
            this.mSensors &= (1 << sensor) ^ (-1);
        }

        boolean hasSensor(int sensor) {
            if ((this.mSensors & (1 << sensor)) != 0) {
                return true;
            }
            return SensorService.DEBUG;
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            synchronized (SensorService.this.mListeners) {
                SensorService.this.mListeners.remove(this);
                this.mToken.unlinkToDeath(this, 0);
                for (int sensor = 0; sensor < 32 && this.mSensors != 0; sensor++) {
                    if (hasSensor(sensor)) {
                        removeSensor(sensor);
                        try {
                            SensorService.this.deactivateIfUnused(sensor);
                        } catch (RemoteException e) {
                            Log.w(SensorService.TAG, "RemoteException in binderDied");
                        }
                    }
                }
                SensorService.this.mListeners.notify();
            }
        }
    }

    public SensorService(Context context) {
        _sensors_control_init();
    }

    public Bundle getDataChannel() throws RemoteException {
        return _sensors_control_open();
    }

    public boolean enableSensor(IBinder binder, String name, int sensor, int enable) throws RemoteException {
        int uid = Binder.getCallingUid();
        long identity = Binder.clearCallingIdentity();
        if (enable == -1) {
            this.mBatteryStats.noteStopSensor(uid, sensor);
        } else {
            this.mBatteryStats.noteStartSensor(uid, sensor);
        }
        Binder.restoreCallingIdentity(identity);
        if (binder == null) {
            Log.w(TAG, "listener is null (sensor=" + name + ", id=" + sensor + ")");
            return DEBUG;
        }
        synchronized (this.mListeners) {
            if (enable != -1) {
                if (!_sensors_control_activate(sensor, true)) {
                    Log.w(TAG, "could not enable sensor " + sensor);
                    return DEBUG;
                }
            }
            Listener l = null;
            int minDelay = enable;
            Iterator i$ = this.mListeners.iterator();
            while (i$.hasNext()) {
                Listener listener = i$.next();
                if (binder == listener.mToken) {
                    l = listener;
                }
                if (minDelay > listener.mDelay) {
                    minDelay = listener.mDelay;
                }
            }
            if (l == null && enable != -1) {
                l = new Listener(binder);
                binder.linkToDeath(l, 0);
                this.mListeners.add(l);
                this.mListeners.notify();
            }
            if (l == null) {
                Log.w(TAG, "listener with binder " + binder + ", doesn't exist (sensor=" + name + ", id=" + sensor + ")");
                return DEBUG;
            }
            if (minDelay >= 0) {
                _sensors_control_set_delay(minDelay);
            }
            if (enable != -1) {
                l.addSensor(sensor, enable);
            } else {
                l.removeSensor(sensor);
                deactivateIfUnused(sensor);
                if (l.mSensors == 0) {
                    this.mListeners.remove(l);
                    binder.unlinkToDeath(l, 0);
                    this.mListeners.notify();
                }
            }
            if (this.mListeners.size() == 0) {
                _sensors_control_wake();
            }
            return true;
        }
    }

    void deactivateIfUnused(int sensor) throws RemoteException {
        int size = this.mListeners.size();
        for (int i = 0; i < size; i++) {
            if (this.mListeners.get(i).hasSensor(sensor)) {
                return;
            }
        }
        _sensors_control_activate(sensor, DEBUG);
    }
}
