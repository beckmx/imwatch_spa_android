package com.android.server;

import android.content.Context;
import android.content.res.Configuration;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.util.SparseArray;
import android.view.Display;
import android.view.KeyEvent;
import android.view.RawInputEvent;
import com.android.server.InputDevice;

/* loaded from: classes.dex */
public abstract class KeyInputQueue {
    public static final int FILTER_ABORT = -1;
    public static final int FILTER_KEEP = 1;
    public static final int FILTER_REMOVE = 0;
    static final String TAG = "KeyInputQueue";
    QueuedEvent mCache;
    int mCacheCount;
    final QueuedEvent mFirst;
    final QueuedEvent mLast;
    PowerManager.WakeLock mWakeLock;
    static final int[] KEY_90_MAP = {20, 22, 22, 19, 19, 21, 21, 20};
    static final int[] KEY_180_MAP = {20, 19, 22, 21, 19, 20, 21, 22};
    static final int[] KEY_270_MAP = {20, 21, 21, 19, 19, 22, 22, 20};
    SparseArray<InputDevice> mDevices = new SparseArray<>();
    int mGlobalMetaState = 0;
    boolean mHaveGlobalMetaState = false;
    Display mDisplay = null;
    int mOrientation = 0;
    int[] mKeyRotationMap = null;
    Thread mThread = new Thread("InputDeviceReader") { // from class: com.android.server.KeyInputQueue.1
        /* JADX WARN: Removed duplicated region for block: B:115:0x0009 A[SYNTHETIC] */
        /* JADX WARN: Removed duplicated region for block: B:12:0x0043 A[SYNTHETIC] */
        @Override // java.lang.Thread, java.lang.Runnable
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        public void run() {
            /*
                Method dump skipped, instructions count: 839
                To view this dump add '--comments-level debug' option
            */
            throw new UnsupportedOperationException("Method not decompiled: com.android.server.KeyInputQueue.AnonymousClass1.run():void");
        }
    };

    public interface FilterCallback {
        int filterEvent(QueuedEvent queuedEvent);
    }

    public static native boolean getAbsoluteInfo(int i, int i2, InputDevice.AbsoluteInfo absoluteInfo);

    public static native int getDeviceClasses(int i);

    public static native String getDeviceName(int i);

    public static native int getKeycodeState(int i);

    public static native int getKeycodeState(int i, int i2);

    public static native int getScancodeState(int i);

    public static native int getScancodeState(int i, int i2);

    public static native int getSwitchState(int i);

    public static native int getSwitchState(int i, int i2);

    public static native boolean hasKeys(int[] iArr, boolean[] zArr);

    /* JADX INFO: Access modifiers changed from: private */
    public static native boolean readEvent(RawInputEvent rawInputEvent);

    abstract boolean preprocessEvent(InputDevice inputDevice, RawInputEvent rawInputEvent);

    static class QueuedEvent {
        int classType;
        Object event;
        int flags;
        boolean inQueue;
        InputDevice inputDevice;
        QueuedEvent next;
        QueuedEvent prev;
        long when;

        QueuedEvent() {
        }

        void copyFrom(QueuedEvent that) {
            this.inputDevice = that.inputDevice;
            this.when = that.when;
            this.flags = that.flags;
            this.classType = that.classType;
            this.event = that.event;
        }

        public String toString() {
            return "QueuedEvent{" + Integer.toHexString(System.identityHashCode(this)) + " " + this.event + "}";
        }
    }

    KeyInputQueue(Context context) {
        PowerManager pm = (PowerManager) context.getSystemService("power");
        this.mWakeLock = pm.newWakeLock(1, TAG);
        this.mWakeLock.setReferenceCounted(false);
        this.mFirst = new QueuedEvent();
        this.mLast = new QueuedEvent();
        this.mFirst.next = this.mLast;
        this.mLast.prev = this.mFirst;
        this.mThread.start();
    }

    public void setDisplay(Display display) {
        this.mDisplay = display;
    }

    public void getInputConfiguration(Configuration config) {
        synchronized (this.mFirst) {
            config.touchscreen = 1;
            config.keyboard = 1;
            config.navigation = 1;
            int N = this.mDevices.size();
            for (int i = 0; i < N; i++) {
                InputDevice d = this.mDevices.valueAt(i);
                if (d != null) {
                    if ((d.classes & 4) != 0) {
                        config.touchscreen = 3;
                    }
                    if ((d.classes & 2) != 0) {
                        config.keyboard = 2;
                    }
                    if ((d.classes & 8) != 0) {
                        config.navigation = 3;
                    }
                }
            }
        }
    }

    public static KeyEvent newKeyEvent(InputDevice device, long downTime, long eventTime, boolean down, int keycode, int repeatCount, int scancode, int flags) {
        return new KeyEvent(downTime, eventTime, down ? 0 : 1, keycode, repeatCount, device != null ? device.mMetaKeysState : 0, device != null ? device.id : -1, scancode, flags | 8);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final int makeMetaState(int keycode, boolean down, int old) {
        int mask;
        switch (keycode) {
            case 57:
                mask = 16;
                break;
            case 58:
                mask = 32;
                break;
            case 59:
                mask = 64;
                break;
            case 60:
                mask = 128;
                break;
            case 61:
            case 62:
            default:
                return old;
            case 63:
                mask = 4;
                break;
        }
        int result = (down ? old | mask : (mask ^ (-1)) & old) & (-4);
        if ((result & 48) != 0) {
            result |= 2;
        }
        if ((result & 192) != 0) {
            result |= 1;
        }
        return result;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void computeGlobalMetaStateLocked() {
        int i = this.mDevices.size();
        this.mGlobalMetaState = 0;
        while (true) {
            i--;
            if (i >= 0) {
                this.mGlobalMetaState = this.mDevices.valueAt(i).mMetaKeysState | this.mGlobalMetaState;
            } else {
                this.mHaveGlobalMetaState = true;
                return;
            }
        }
    }

    InputDevice getInputDevice(int deviceId) {
        InputDevice inputDeviceLocked;
        synchronized (this.mFirst) {
            inputDeviceLocked = getInputDeviceLocked(deviceId);
        }
        return inputDeviceLocked;
    }

    private InputDevice getInputDeviceLocked(int deviceId) {
        return this.mDevices.get(deviceId);
    }

    public void setOrientation(int orientation) {
        synchronized (this.mFirst) {
            this.mOrientation = orientation;
            switch (orientation) {
                case 1:
                    this.mKeyRotationMap = KEY_90_MAP;
                    break;
                case 2:
                    this.mKeyRotationMap = KEY_180_MAP;
                    break;
                case 3:
                    this.mKeyRotationMap = KEY_270_MAP;
                    break;
                default:
                    this.mKeyRotationMap = null;
                    break;
            }
        }
    }

    public int rotateKeyCode(int keyCode) {
        int rotateKeyCodeLocked;
        synchronized (this.mFirst) {
            rotateKeyCodeLocked = rotateKeyCodeLocked(keyCode);
        }
        return rotateKeyCodeLocked;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int rotateKeyCodeLocked(int keyCode) {
        int[] map = this.mKeyRotationMap;
        if (map != null) {
            int N = map.length;
            for (int i = 0; i < N; i += 2) {
                if (map[i] == keyCode) {
                    return map[i + 1];
                }
            }
        }
        return keyCode;
    }

    boolean hasEvents() {
        boolean z;
        synchronized (this.mFirst) {
            z = this.mFirst.next != this.mLast;
        }
        return z;
    }

    QueuedEvent getEvent(long timeoutMS) {
        long begin = SystemClock.uptimeMillis();
        long end = begin + timeoutMS;
        long now = begin;
        synchronized (this.mFirst) {
            while (this.mFirst.next == this.mLast && end > now) {
                try {
                    this.mWakeLock.release();
                    this.mFirst.wait(end - now);
                } catch (InterruptedException e) {
                }
                now = SystemClock.uptimeMillis();
                if (begin > now) {
                    begin = now;
                }
            }
            if (this.mFirst.next == this.mLast) {
                return null;
            }
            QueuedEvent p = this.mFirst.next;
            this.mFirst.next = p.next;
            this.mFirst.next.prev = this.mFirst;
            p.inQueue = false;
            return p;
        }
    }

    void recycleEvent(QueuedEvent ev) {
        synchronized (this.mFirst) {
            if (ev.event == ev.inputDevice.mAbs.currentMove) {
                ev.inputDevice.mAbs.currentMove = null;
            }
            if (ev.event == ev.inputDevice.mRel.currentMove) {
                ev.inputDevice.mRel.currentMove = null;
                ev.inputDevice.mRel.x = 0;
                ev.inputDevice.mRel.y = 0;
            }
            recycleLocked(ev);
        }
    }

    void filterQueue(FilterCallback cb) {
        synchronized (this.mFirst) {
            for (QueuedEvent cur = this.mLast.prev; cur.prev != null; cur = cur.prev) {
                switch (cb.filterEvent(cur)) {
                    case FILTER_ABORT /* -1 */:
                        return;
                    case 0:
                        cur.prev.next = cur.next;
                        cur.next.prev = cur.prev;
                        break;
                }
            }
        }
    }

    private QueuedEvent obtainLocked(InputDevice device, long when, int flags, int classType, Object event) {
        QueuedEvent ev;
        if (this.mCacheCount == 0) {
            ev = new QueuedEvent();
        } else {
            ev = this.mCache;
            ev.inQueue = false;
            this.mCache = ev.next;
            this.mCacheCount--;
        }
        ev.inputDevice = device;
        ev.when = when;
        ev.flags = flags;
        ev.classType = classType;
        ev.event = event;
        return ev;
    }

    private void recycleLocked(QueuedEvent ev) {
        if (ev.inQueue) {
            throw new RuntimeException("Event already in queue!");
        }
        if (this.mCacheCount < 10) {
            this.mCacheCount++;
            ev.next = this.mCache;
            this.mCache = ev;
            ev.inQueue = true;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void addLocked(InputDevice device, long when, int flags, int classType, Object event) {
        boolean poke = this.mFirst.next == this.mLast;
        QueuedEvent ev = obtainLocked(device, when, flags, classType, event);
        QueuedEvent p = this.mLast.prev;
        while (p != this.mFirst && ev.when < p.when) {
            p = p.prev;
        }
        ev.next = p.next;
        ev.prev = p;
        p.next = ev;
        ev.next.prev = ev;
        ev.inQueue = true;
        if (poke) {
            this.mFirst.notify();
            this.mWakeLock.acquire();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public InputDevice newInputDevice(int deviceId) {
        InputDevice.AbsoluteInfo absX;
        InputDevice.AbsoluteInfo absY;
        InputDevice.AbsoluteInfo absPressure;
        InputDevice.AbsoluteInfo absSize;
        int classes = getDeviceClasses(deviceId);
        String name = getDeviceName(deviceId);
        Log.i(TAG, "Device added: id=0x" + Integer.toHexString(deviceId) + ", name=" + name + ", classes=" + Integer.toHexString(classes));
        if ((classes & 4) != 0) {
            absX = loadAbsoluteInfo(deviceId, 0, "X");
            absY = loadAbsoluteInfo(deviceId, 1, "Y");
            absPressure = loadAbsoluteInfo(deviceId, 24, "Pressure");
            absSize = loadAbsoluteInfo(deviceId, 28, "Size");
        } else {
            absX = null;
            absY = null;
            absPressure = null;
            absSize = null;
        }
        return new InputDevice(deviceId, classes, name, absX, absY, absPressure, absSize);
    }

    private InputDevice.AbsoluteInfo loadAbsoluteInfo(int id, int channel, String name) {
        InputDevice.AbsoluteInfo info = new InputDevice.AbsoluteInfo();
        if (getAbsoluteInfo(id, channel, info) && info.minValue != info.maxValue) {
            Log.i(TAG, "  " + name + ": min=" + info.minValue + " max=" + info.maxValue + " flat=" + info.flat + " fuzz=" + info.fuzz);
            info.range = info.maxValue - info.minValue;
            return info;
        }
        Log.i(TAG, "  " + name + ": unknown values");
        return null;
    }
}
