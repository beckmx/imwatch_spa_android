package com.android.server;

import android.R;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Environment;
import android.os.IMountService;
import android.os.RemoteException;
import android.os.SystemProperties;
import com.android.internal.app.ExternalMediaFormatActivity;
import com.android.internal.app.UsbStorageActivity;
import com.android.internal.app.UsbStorageStopActivity;

/* loaded from: classes.dex */
class MountService extends IMountService.Stub {
    private static final String TAG = "MountService";
    private boolean mAutoStartUms;
    BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() { // from class: com.android.server.MountService.1
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            if (intent.getAction().equals("android.intent.action.BOOT_COMPLETED")) {
                Thread thread = new Thread(MountService.this.mListener, MountListener.class.getName());
                thread.start();
            }
        }
    };
    private Context mContext;
    private MountListener mListener;
    private Notification mMediaStorageNotification;
    private boolean mMounted;
    private boolean mPlaySounds;
    private boolean mShowSafeUnmountNotificationWhenUnmounted;
    private Notification mUsbStorageNotification;

    public MountService(Context context) {
        this.mContext = context;
        this.mContext.registerReceiver(this.mBroadcastReceiver, new IntentFilter("android.intent.action.BOOT_COMPLETED"), null, null);
        this.mListener = new MountListener(this);
        this.mShowSafeUnmountNotificationWhenUnmounted = false;
        this.mPlaySounds = false;
        this.mAutoStartUms = SystemProperties.get("persist.service.mount.umsauto", "0").equals("1");
    }

    public boolean getMassStorageEnabled() throws RemoteException {
        return this.mListener.getMassStorageEnabled();
    }

    public void setMassStorageEnabled(boolean enable) throws RemoteException {
        this.mListener.setMassStorageEnabled(enable);
    }

    public boolean getMassStorageConnected() throws RemoteException {
        return this.mListener.getMassStorageConnected();
    }

    public void mountMedia(String mountPath) throws RemoteException {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.MOUNT_UNMOUNT_FILESYSTEMS") != 0) {
            throw new SecurityException("Requires MOUNT_UNMOUNT_FILESYSTEMS permission");
        }
        this.mListener.mountMedia(mountPath);
    }

    public void unmountMedia(String mountPath) throws RemoteException {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.MOUNT_UNMOUNT_FILESYSTEMS") != 0) {
            throw new SecurityException("Requires MOUNT_UNMOUNT_FILESYSTEMS permission");
        }
        this.mShowSafeUnmountNotificationWhenUnmounted = true;
        this.mListener.ejectMedia(mountPath);
    }

    public void formatMedia(String formatPath) throws RemoteException {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.MOUNT_FORMAT_FILESYSTEMS") != 0) {
            throw new SecurityException("Requires MOUNT_FORMAT_FILESYSTEMS permission");
        }
        this.mListener.formatMedia(formatPath);
    }

    public boolean getPlayNotificationSounds() {
        return this.mPlaySounds;
    }

    public void setPlayNotificationSounds(boolean enabled) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.WRITE_SETTINGS") != 0) {
            throw new SecurityException("Requires WRITE_SETTINGS permission");
        }
        this.mPlaySounds = enabled;
        SystemProperties.set("persist.service.mount.playsnd", enabled ? "1" : "0");
    }

    public boolean getAutoStartUms() {
        return this.mAutoStartUms;
    }

    public void setAutoStartUms(boolean enabled) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.WRITE_SETTINGS") != 0) {
            throw new SecurityException("Requires WRITE_SETTINGS permission");
        }
        this.mAutoStartUms = enabled;
        SystemProperties.set("persist.service.mount.umsauto", enabled ? "1" : "0");
    }

    void updateUsbMassStorageNotification(boolean suppressIfConnected, boolean sound) {
        try {
            if (getMassStorageConnected() && !suppressIfConnected) {
                Intent intent = new Intent();
                intent.setClass(this.mContext, UsbStorageActivity.class);
                PendingIntent pi = PendingIntent.getActivity(this.mContext, 0, intent, 0);
                setUsbStorageNotification(R.string.config_rearDisplayPhysicalAddress, R.string.config_recentsComponentName, R.drawable.btn_switch_to_on_mtrl_00008, sound, true, pi);
            } else {
                setUsbStorageNotification(0, 0, 0, false, false, null);
            }
        } catch (RemoteException e) {
        }
    }

    void handlePossibleExplicitUnmountBroadcast(String path) {
        if (this.mMounted) {
            this.mMounted = false;
            Intent intent = new Intent("android.intent.action.MEDIA_UNMOUNTED", Uri.parse("file://" + path));
            this.mContext.sendBroadcast(intent);
        }
    }

    void notifyUmsConnected() {
        String storageState = Environment.getExternalStorageState();
        if (!storageState.equals("removed") && !storageState.equals("bad_removal") && !storageState.equals("checking")) {
            if (this.mAutoStartUms) {
                try {
                    setMassStorageEnabled(true);
                } catch (RemoteException e) {
                }
            } else {
                updateUsbMassStorageNotification(false, true);
            }
        }
        Intent intent = new Intent("android.intent.action.UMS_CONNECTED");
        this.mContext.sendBroadcast(intent);
    }

    void notifyUmsDisconnected() {
        updateUsbMassStorageNotification(false, false);
        Intent intent = new Intent("android.intent.action.UMS_DISCONNECTED");
        this.mContext.sendBroadcast(intent);
    }

    void notifyMediaRemoved(String path) {
        updateUsbMassStorageNotification(true, false);
        setMediaStorageNotification(R.string.config_systemImageEditor, R.string.config_systemTelevisionRemoteService, R.drawable.btn_toggle_off, true, false, null);
        handlePossibleExplicitUnmountBroadcast(path);
        Intent intent = new Intent("android.intent.action.MEDIA_REMOVED", Uri.parse("file://" + path));
        this.mContext.sendBroadcast(intent);
    }

    void notifyMediaUnmounted(String path) {
        if (this.mShowSafeUnmountNotificationWhenUnmounted) {
            setMediaStorageNotification(R.string.config_supervisedUserCreationPackage, R.string.config_systemGameService, R.drawable.btn_search_dialog_voice, true, true, null);
            this.mShowSafeUnmountNotificationWhenUnmounted = false;
        } else {
            setMediaStorageNotification(0, 0, 0, false, false, null);
        }
        updateUsbMassStorageNotification(false, false);
        Intent intent = new Intent("android.intent.action.MEDIA_UNMOUNTED", Uri.parse("file://" + path));
        this.mContext.sendBroadcast(intent);
    }

    void notifyMediaChecking(String path) {
        setMediaStorageNotification(R.string.config_sensorUseStartedActivity, R.string.config_sensorUseStartedActivity_hwToggle, R.drawable.btn_search_dialog_voice, true, false, null);
        updateUsbMassStorageNotification(true, false);
        Intent intent = new Intent("android.intent.action.MEDIA_CHECKING", Uri.parse("file://" + path));
        this.mContext.sendBroadcast(intent);
    }

    void notifyMediaNoFs(String path) {
        Intent intent = new Intent();
        intent.setClass(this.mContext, ExternalMediaFormatActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this.mContext, 0, intent, 0);
        setMediaStorageNotification(R.string.config_servicesExtensionPackage, R.string.config_sharedConnectivityServiceIntentAction, R.drawable.btn_toggle_off, true, false, pi);
        updateUsbMassStorageNotification(false, false);
        this.mContext.sendBroadcast(new Intent("android.intent.action.MEDIA_NOFS", Uri.parse("file://" + path)));
    }

    void notifyMediaMounted(String path, boolean readOnly) {
        setMediaStorageNotification(0, 0, 0, false, false, null);
        updateUsbMassStorageNotification(false, false);
        Intent intent = new Intent("android.intent.action.MEDIA_MOUNTED", Uri.parse("file://" + path));
        intent.putExtra("read-only", readOnly);
        this.mMounted = true;
        this.mContext.sendBroadcast(intent);
    }

    void notifyMediaShared(String path) {
        Intent intent = new Intent();
        intent.setClass(this.mContext, UsbStorageStopActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this.mContext, 0, intent, 0);
        setUsbStorageNotification(R.string.config_retailDemoPackage, R.string.config_retailDemoPackageSignature, R.drawable.stat_sys_warning, false, true, pi);
        handlePossibleExplicitUnmountBroadcast(path);
        this.mContext.sendBroadcast(new Intent("android.intent.action.MEDIA_SHARED", Uri.parse("file://" + path)));
    }

    void notifyMediaBadRemoval(String path) {
        updateUsbMassStorageNotification(true, false);
        setMediaStorageNotification(R.string.config_slicePermissionComponent, R.string.config_somnambulatorComponent, R.drawable.stat_sys_warning, true, true, null);
        handlePossibleExplicitUnmountBroadcast(path);
        Intent intent = new Intent("android.intent.action.MEDIA_BAD_REMOVAL", Uri.parse("file://" + path));
        this.mContext.sendBroadcast(intent);
        Intent intent2 = new Intent("android.intent.action.MEDIA_REMOVED", Uri.parse("file://" + path));
        this.mContext.sendBroadcast(intent2);
    }

    void notifyMediaUnmountable(String path) {
        Intent intent = new Intent();
        intent.setClass(this.mContext, ExternalMediaFormatActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this.mContext, 0, intent, 0);
        setMediaStorageNotification(R.string.config_sharedConnectivityServicePackage, R.string.config_signalAttributionPath, R.drawable.btn_toggle_off, true, false, pi);
        updateUsbMassStorageNotification(false, false);
        handlePossibleExplicitUnmountBroadcast(path);
        this.mContext.sendBroadcast(new Intent("android.intent.action.MEDIA_UNMOUNTABLE", Uri.parse("file://" + path)));
    }

    void notifyMediaEject(String path) {
        Intent intent = new Intent("android.intent.action.MEDIA_EJECT", Uri.parse("file://" + path));
        this.mContext.sendBroadcast(intent);
    }

    /* JADX WARN: Code restructure failed: missing block: B:27:0x0005, code lost:
    
        if (r9.mUsbStorageNotification == null) goto L6;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private synchronized void setUsbStorageNotification(int r10, int r11, int r12, boolean r13, boolean r14, android.app.PendingIntent r15) {
        /*
            r9 = this;
            monitor-enter(r9)
            if (r14 != 0) goto L9
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            if (r6 != 0) goto L9
        L7:
            monitor-exit(r9)
            return
        L9:
            android.content.Context r6 = r9.mContext     // Catch: java.lang.Throwable -> L71
            java.lang.String r7 = "notification"
            java.lang.Object r3 = r6.getSystemService(r7)     // Catch: java.lang.Throwable -> L71
            android.app.NotificationManager r3 = (android.app.NotificationManager) r3     // Catch: java.lang.Throwable -> L71
            if (r3 == 0) goto L7
            if (r14 == 0) goto L65
            android.content.res.Resources r4 = android.content.res.Resources.getSystem()     // Catch: java.lang.Throwable -> L71
            java.lang.CharSequence r5 = r4.getText(r10)     // Catch: java.lang.Throwable -> L71
            java.lang.CharSequence r1 = r4.getText(r11)     // Catch: java.lang.Throwable -> L71
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            if (r6 != 0) goto L38
            android.app.Notification r6 = new android.app.Notification     // Catch: java.lang.Throwable -> L71
            r6.<init>()     // Catch: java.lang.Throwable -> L71
            r9.mUsbStorageNotification = r6     // Catch: java.lang.Throwable -> L71
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            r6.icon = r12     // Catch: java.lang.Throwable -> L71
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            r7 = 0
            r6.when = r7     // Catch: java.lang.Throwable -> L71
        L38:
            if (r13 == 0) goto L74
            boolean r6 = r9.mPlaySounds     // Catch: java.lang.Throwable -> L71
            if (r6 == 0) goto L74
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            int r7 = r6.defaults     // Catch: java.lang.Throwable -> L71
            r7 = r7 | 1
            r6.defaults = r7     // Catch: java.lang.Throwable -> L71
        L46:
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            r7 = 2
            r6.flags = r7     // Catch: java.lang.Throwable -> L71
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            r6.tickerText = r5     // Catch: java.lang.Throwable -> L71
            if (r15 != 0) goto L5e
            android.content.Intent r0 = new android.content.Intent     // Catch: java.lang.Throwable -> L71
            r0.<init>()     // Catch: java.lang.Throwable -> L71
            android.content.Context r6 = r9.mContext     // Catch: java.lang.Throwable -> L71
            r7 = 0
            r8 = 0
            android.app.PendingIntent r15 = android.app.PendingIntent.getBroadcast(r6, r7, r0, r8)     // Catch: java.lang.Throwable -> L71
        L5e:
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            android.content.Context r7 = r9.mContext     // Catch: java.lang.Throwable -> L71
            r6.setLatestEventInfo(r7, r5, r1, r15)     // Catch: java.lang.Throwable -> L71
        L65:
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            int r2 = r6.icon     // Catch: java.lang.Throwable -> L71
            if (r14 == 0) goto L7d
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            r3.notify(r2, r6)     // Catch: java.lang.Throwable -> L71
            goto L7
        L71:
            r6 = move-exception
            monitor-exit(r9)
            throw r6
        L74:
            android.app.Notification r6 = r9.mUsbStorageNotification     // Catch: java.lang.Throwable -> L71
            int r7 = r6.defaults     // Catch: java.lang.Throwable -> L71
            r7 = r7 & (-2)
            r6.defaults = r7     // Catch: java.lang.Throwable -> L71
            goto L46
        L7d:
            r3.cancel(r2)     // Catch: java.lang.Throwable -> L71
            goto L7
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.MountService.setUsbStorageNotification(int, int, int, boolean, boolean, android.app.PendingIntent):void");
    }

    private synchronized boolean getMediaStorageNotificationDismissable() {
        boolean z;
        if (this.mMediaStorageNotification != null) {
            z = (this.mMediaStorageNotification.flags & 16) == 16;
        }
        return z;
    }

    /* JADX WARN: Code restructure failed: missing block: B:33:0x0005, code lost:
    
        if (r9.mMediaStorageNotification == null) goto L6;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private synchronized void setMediaStorageNotification(int r10, int r11, int r12, boolean r13, boolean r14, android.app.PendingIntent r15) {
        /*
            r9 = this;
            monitor-enter(r9)
            if (r13 != 0) goto L9
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            if (r6 != 0) goto L9
        L7:
            monitor-exit(r9)
            return
        L9:
            android.content.Context r6 = r9.mContext     // Catch: java.lang.Throwable -> L7f
            java.lang.String r7 = "notification"
            java.lang.Object r3 = r6.getSystemService(r7)     // Catch: java.lang.Throwable -> L7f
            android.app.NotificationManager r3 = (android.app.NotificationManager) r3     // Catch: java.lang.Throwable -> L7f
            if (r3 == 0) goto L7
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            if (r6 == 0) goto L22
            if (r13 == 0) goto L22
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            int r2 = r6.icon     // Catch: java.lang.Throwable -> L7f
            r3.cancel(r2)     // Catch: java.lang.Throwable -> L7f
        L22:
            if (r13 == 0) goto L73
            android.content.res.Resources r4 = android.content.res.Resources.getSystem()     // Catch: java.lang.Throwable -> L7f
            java.lang.CharSequence r5 = r4.getText(r10)     // Catch: java.lang.Throwable -> L7f
            java.lang.CharSequence r1 = r4.getText(r11)     // Catch: java.lang.Throwable -> L7f
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            if (r6 != 0) goto L41
            android.app.Notification r6 = new android.app.Notification     // Catch: java.lang.Throwable -> L7f
            r6.<init>()     // Catch: java.lang.Throwable -> L7f
            r9.mMediaStorageNotification = r6     // Catch: java.lang.Throwable -> L7f
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            r7 = 0
            r6.when = r7     // Catch: java.lang.Throwable -> L7f
        L41:
            boolean r6 = r9.mPlaySounds     // Catch: java.lang.Throwable -> L7f
            if (r6 == 0) goto L82
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            int r7 = r6.defaults     // Catch: java.lang.Throwable -> L7f
            r7 = r7 | 1
            r6.defaults = r7     // Catch: java.lang.Throwable -> L7f
        L4d:
            if (r14 == 0) goto L8b
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            r7 = 16
            r6.flags = r7     // Catch: java.lang.Throwable -> L7f
        L55:
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            r6.tickerText = r5     // Catch: java.lang.Throwable -> L7f
            if (r15 != 0) goto L68
            android.content.Intent r0 = new android.content.Intent     // Catch: java.lang.Throwable -> L7f
            r0.<init>()     // Catch: java.lang.Throwable -> L7f
            android.content.Context r6 = r9.mContext     // Catch: java.lang.Throwable -> L7f
            r7 = 0
            r8 = 0
            android.app.PendingIntent r15 = android.app.PendingIntent.getBroadcast(r6, r7, r0, r8)     // Catch: java.lang.Throwable -> L7f
        L68:
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            r6.icon = r12     // Catch: java.lang.Throwable -> L7f
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            android.content.Context r7 = r9.mContext     // Catch: java.lang.Throwable -> L7f
            r6.setLatestEventInfo(r7, r5, r1, r15)     // Catch: java.lang.Throwable -> L7f
        L73:
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            int r2 = r6.icon     // Catch: java.lang.Throwable -> L7f
            if (r13 == 0) goto L91
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            r3.notify(r2, r6)     // Catch: java.lang.Throwable -> L7f
            goto L7
        L7f:
            r6 = move-exception
            monitor-exit(r9)
            throw r6
        L82:
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            int r7 = r6.defaults     // Catch: java.lang.Throwable -> L7f
            r7 = r7 & (-2)
            r6.defaults = r7     // Catch: java.lang.Throwable -> L7f
            goto L4d
        L8b:
            android.app.Notification r6 = r9.mMediaStorageNotification     // Catch: java.lang.Throwable -> L7f
            r7 = 2
            r6.flags = r7     // Catch: java.lang.Throwable -> L7f
            goto L55
        L91:
            r3.cancel(r2)     // Catch: java.lang.Throwable -> L7f
            goto L7
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.MountService.setMediaStorageNotification(int, int, int, boolean, boolean, android.app.PendingIntent):void");
    }
}
