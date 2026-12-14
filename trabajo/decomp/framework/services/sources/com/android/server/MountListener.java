package com.android.server;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.Environment;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/* loaded from: classes.dex */
final class MountListener implements Runnable {
    private static final String TAG = "MountListener";
    private static final String VOLD_CMD_DISABLE_UMS = "disable_ums";
    private static final String VOLD_CMD_EJECT_MEDIA = "eject_media:";
    private static final String VOLD_CMD_ENABLE_UMS = "enable_ums";
    private static final String VOLD_CMD_FORMAT_MEDIA = "format_media:";
    private static final String VOLD_CMD_MOUNT_VOLUME = "mount_volume:";
    private static final String VOLD_CMD_SEND_UMS_STATUS = "send_ums_status";
    private static final String VOLD_EVT_BAD_REMOVAL = "volume_badremoval:";
    private static final String VOLD_EVT_CHECKING = "volume_checking:";
    private static final String VOLD_EVT_DAMAGED = "volume_damaged:";
    private static final String VOLD_EVT_EJECTING = "volume_ejecting:";
    private static final String VOLD_EVT_MOUNTED = "volume_mounted:";
    private static final String VOLD_EVT_MOUNTED_RO = "volume_mounted_ro:";
    private static final String VOLD_EVT_NOFS = "volume_nofs:";
    private static final String VOLD_EVT_NOMEDIA = "volume_nomedia:";
    private static final String VOLD_EVT_UMS = "volume_ums";
    private static final String VOLD_EVT_UMS_CONNECTED = "ums_connected";
    private static final String VOLD_EVT_UMS_DISABLED = "ums_disabled";
    private static final String VOLD_EVT_UMS_DISCONNECTED = "ums_disconnected";
    private static final String VOLD_EVT_UMS_ENABLED = "ums_enabled";
    private static final String VOLD_EVT_UNMOUNTED = "volume_unmounted:";
    private static final String VOLD_SOCKET = "vold";
    private OutputStream mOutputStream;
    private MountService mService;
    private boolean mUmsConnected;
    private boolean mUmsEnabled;

    MountListener(MountService service) {
        this.mService = service;
    }

    private void handleEvent(String event) {
        Log.d(TAG, "handleEvent " + event);
        int colonIndex = event.indexOf(58);
        String path = colonIndex > 0 ? event.substring(colonIndex + 1) : null;
        if (event.equals(VOLD_EVT_UMS_ENABLED)) {
            this.mUmsEnabled = true;
            return;
        }
        if (event.equals(VOLD_EVT_UMS_DISABLED)) {
            this.mUmsEnabled = false;
            return;
        }
        if (event.equals(VOLD_EVT_UMS_CONNECTED)) {
            this.mUmsConnected = true;
            this.mService.notifyUmsConnected();
            return;
        }
        if (event.equals(VOLD_EVT_UMS_DISCONNECTED)) {
            this.mUmsConnected = false;
            this.mService.notifyUmsDisconnected();
            return;
        }
        if (event.startsWith(VOLD_EVT_NOMEDIA)) {
            this.mService.notifyMediaRemoved(path);
            return;
        }
        if (event.startsWith(VOLD_EVT_UNMOUNTED)) {
            this.mService.notifyMediaUnmounted(path);
            return;
        }
        if (event.startsWith(VOLD_EVT_CHECKING)) {
            this.mService.notifyMediaChecking(path);
            return;
        }
        if (event.startsWith(VOLD_EVT_NOFS)) {
            this.mService.notifyMediaNoFs(path);
            return;
        }
        if (event.startsWith(VOLD_EVT_MOUNTED)) {
            this.mService.notifyMediaMounted(path, false);
            return;
        }
        if (event.startsWith(VOLD_EVT_MOUNTED_RO)) {
            this.mService.notifyMediaMounted(path, true);
            return;
        }
        if (event.startsWith(VOLD_EVT_UMS)) {
            this.mService.notifyMediaShared(path);
            return;
        }
        if (event.startsWith(VOLD_EVT_BAD_REMOVAL)) {
            this.mService.notifyMediaBadRemoval(path);
            this.mService.notifyMediaEject(path);
        } else if (event.startsWith(VOLD_EVT_DAMAGED)) {
            this.mService.notifyMediaUnmountable(path);
        } else if (event.startsWith(VOLD_EVT_EJECTING)) {
            this.mService.notifyMediaEject(path);
        }
    }

    private void writeCommand(String command) {
        writeCommand2(command, null);
    }

    private void writeCommand2(String command, String argument) {
        synchronized (this) {
            if (this.mOutputStream == null) {
                Log.e(TAG, "No connection to vold", new IllegalStateException());
            } else {
                StringBuilder builder = new StringBuilder(command);
                if (argument != null) {
                    builder.append(argument);
                }
                builder.append((char) 0);
                try {
                    this.mOutputStream.write(builder.toString().getBytes());
                } catch (IOException ex) {
                    Log.e(TAG, "IOException in writeCommand", ex);
                }
            }
        }
    }

    private void listenToSocket() {
        LocalSocket socket = null;
        try {
            LocalSocket socket2 = new LocalSocket();
            try {
                LocalSocketAddress address = new LocalSocketAddress(VOLD_SOCKET, LocalSocketAddress.Namespace.RESERVED);
                socket2.connect(address);
                InputStream inputStream = socket2.getInputStream();
                this.mOutputStream = socket2.getOutputStream();
                byte[] buffer = new byte[100];
                writeCommand(VOLD_CMD_SEND_UMS_STATUS);
                mountMedia(Environment.getExternalStorageDirectory().getAbsolutePath());
                while (true) {
                    int count = inputStream.read(buffer);
                    if (count < 0) {
                        break;
                    }
                    int start = 0;
                    for (int i = 0; i < count; i++) {
                        if (buffer[i] == 0) {
                            String event = new String(buffer, start, i - start);
                            handleEvent(event);
                            start = i + 1;
                        }
                    }
                }
                socket = socket2;
            } catch (IOException e) {
                socket = socket2;
            }
        } catch (IOException e2) {
        }
        synchronized (this) {
            if (this.mOutputStream != null) {
                try {
                    this.mOutputStream.close();
                } catch (IOException e3) {
                    Log.w(TAG, "IOException closing output stream");
                }
                this.mOutputStream = null;
            }
        }
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException e4) {
                Log.w(TAG, "IOException closing socket");
            }
        }
        Log.e(TAG, "Failed to connect to vold", new IllegalStateException());
        SystemClock.sleep(2000L);
    }

    @Override // java.lang.Runnable
    public void run() {
        if ("simulator".equals(SystemProperties.get("ro.product.device"))) {
            SystemProperties.set("EXTERNAL_STORAGE_STATE", "mounted");
            this.mService.notifyMediaMounted(Environment.getExternalStorageDirectory().getPath(), false);
        } else {
            while (true) {
                try {
                    listenToSocket();
                } catch (Throwable t) {
                    Log.e(TAG, "Fatal error " + t + " in MountListener thread!");
                    return;
                }
            }
        }
    }

    boolean getMassStorageEnabled() {
        return this.mUmsEnabled;
    }

    void setMassStorageEnabled(boolean enable) {
        writeCommand(enable ? VOLD_CMD_ENABLE_UMS : VOLD_CMD_DISABLE_UMS);
    }

    boolean getMassStorageConnected() {
        return this.mUmsConnected;
    }

    public void mountMedia(String mountPoint) {
        writeCommand2(VOLD_CMD_MOUNT_VOLUME, mountPoint);
    }

    public void ejectMedia(String mountPoint) {
        writeCommand2(VOLD_CMD_EJECT_MEDIA, mountPoint);
    }

    public void formatMedia(String mountPoint) {
        writeCommand2(VOLD_CMD_FORMAT_MEDIA, mountPoint);
    }
}
