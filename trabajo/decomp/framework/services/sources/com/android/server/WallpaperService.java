package com.android.server;

import android.app.IWallpaperService;
import android.app.IWallpaperServiceCallback;
import android.backup.BackupManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Binder;
import android.os.FileObserver;
import android.os.ParcelFileDescriptor;
import android.os.RemoteCallbackList;
import android.os.RemoteException;
import android.util.Log;
import java.io.File;
import java.io.FileNotFoundException;

/* loaded from: classes.dex */
class WallpaperService extends IWallpaperService.Stub {
    private static final String HINT_HEIGHT = "hintHeight";
    private static final String HINT_WIDTH = "hintWidth";
    private static final String PREFERENCES = "wallpaper-hints";
    private final Context mContext;
    private int mHeight;
    private int mWidth;
    private static final String TAG = WallpaperService.class.getSimpleName();
    private static final File WALLPAPER_DIR = new File("/data/data/com.android.settings/files");
    private static final String WALLPAPER = "wallpaper";
    private static final File WALLPAPER_FILE = new File(WALLPAPER_DIR, WALLPAPER);
    private final RemoteCallbackList<IWallpaperServiceCallback> mCallbacks = new RemoteCallbackList<>();
    private final FileObserver mWallpaperObserver = new FileObserver(WALLPAPER_DIR.getAbsolutePath(), 264) { // from class: com.android.server.WallpaperService.1
        @Override // android.os.FileObserver
        public void onEvent(int event, String path) {
            if (path != null) {
                File changedFile = new File(WallpaperService.WALLPAPER_DIR, path);
                if (WallpaperService.WALLPAPER_FILE.equals(changedFile)) {
                    WallpaperService.this.notifyCallbacks();
                }
            }
        }
    };

    public WallpaperService(Context context) {
        this.mWidth = -1;
        this.mHeight = -1;
        Log.d(TAG, "WallpaperService startup");
        this.mContext = context;
        createFilesDir();
        this.mWallpaperObserver.startWatching();
        SharedPreferences preferences = this.mContext.getSharedPreferences(PREFERENCES, 0);
        this.mWidth = preferences.getInt(HINT_WIDTH, -1);
        this.mHeight = preferences.getInt(HINT_HEIGHT, -1);
    }

    protected void finalize() throws Throwable {
        super.finalize();
        this.mWallpaperObserver.stopWatching();
    }

    public void clearWallpaper() {
        File f = WALLPAPER_FILE;
        if (f.exists()) {
            f.delete();
        }
    }

    public void setDimensionHints(int width, int height) throws RemoteException {
        checkPermission("android.permission.SET_WALLPAPER_HINTS");
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width and height must be > 0");
        }
        if (width != this.mWidth || height != this.mHeight) {
            this.mWidth = width;
            this.mHeight = height;
            SharedPreferences preferences = this.mContext.getSharedPreferences(PREFERENCES, 0);
            SharedPreferences.Editor editor = preferences.edit();
            editor.putInt(HINT_WIDTH, width);
            editor.putInt(HINT_HEIGHT, height);
            editor.commit();
        }
    }

    public int getWidthHint() throws RemoteException {
        return this.mWidth;
    }

    public int getHeightHint() throws RemoteException {
        return this.mHeight;
    }

    public ParcelFileDescriptor getWallpaper(IWallpaperServiceCallback cb) {
        try {
            this.mCallbacks.register(cb);
            File f = WALLPAPER_FILE;
            if (f.exists()) {
                return ParcelFileDescriptor.open(f, 268435456);
            }
            return null;
        } catch (FileNotFoundException e) {
            Log.d(TAG, "Error getting wallpaper", e);
            return null;
        }
    }

    public ParcelFileDescriptor setWallpaper() {
        checkPermission("android.permission.SET_WALLPAPER");
        try {
            ParcelFileDescriptor fd = ParcelFileDescriptor.open(WALLPAPER_FILE, 939524096);
            long origId = Binder.clearCallingIdentity();
            BackupManager bm = new BackupManager(this.mContext);
            bm.dataChanged();
            Binder.restoreCallingIdentity(origId);
            return fd;
        } catch (FileNotFoundException e) {
            Log.d(TAG, "Error setting wallpaper", e);
            return null;
        }
    }

    private void createFilesDir() {
        if (!WALLPAPER_DIR.exists()) {
            WALLPAPER_DIR.mkdirs();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void notifyCallbacks() {
        int n = this.mCallbacks.beginBroadcast();
        for (int i = 0; i < n; i++) {
            try {
                this.mCallbacks.getBroadcastItem(i).onWallpaperChanged();
            } catch (RemoteException e) {
            }
        }
        this.mCallbacks.finishBroadcast();
        Intent intent = new Intent("android.intent.action.WALLPAPER_CHANGED");
        this.mContext.sendBroadcast(intent);
    }

    private void checkPermission(String permission) {
        if (this.mContext.checkCallingOrSelfPermission(permission) != 0) {
            throw new SecurityException("Access denied to process: " + Binder.getCallingPid() + ", must have permission " + permission);
        }
    }
}
