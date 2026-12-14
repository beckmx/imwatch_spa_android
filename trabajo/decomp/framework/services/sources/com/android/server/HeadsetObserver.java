package com.android.server;

import android.app.ActivityManagerNative;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Message;
import android.os.PowerManager;
import android.os.UEventObserver;
import android.util.Log;
import java.io.FileNotFoundException;
import java.io.FileReader;

/* loaded from: classes.dex */
class HeadsetObserver extends UEventObserver {
    private static final String HEADSET_NAME_PATH = "/sys/class/switch/h2w/name";
    private static final String HEADSET_STATE_PATH = "/sys/class/switch/h2w/state";
    private static final String HEADSET_UEVENT_MATCH = "DEVPATH=/devices/virtual/switch/h2w";
    private static final boolean LOG = false;
    private static final String TAG = HeadsetObserver.class.getSimpleName();
    private AudioManager mAudioManager;
    private boolean mAudioRouteNeedsUpdate;
    private final Context mContext;
    private final Handler mHandler = new Handler() { // from class: com.android.server.HeadsetObserver.1
        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            HeadsetObserver.this.updateAudioRoute();
            HeadsetObserver.this.mWakeLock.release();
        }
    };
    private String mHeadsetName;
    private int mHeadsetState;
    private final PowerManager.WakeLock mWakeLock;

    public HeadsetObserver(Context context) {
        this.mContext = context;
        PowerManager pm = (PowerManager) context.getSystemService("power");
        this.mWakeLock = pm.newWakeLock(1, "HeadsetObserver");
        this.mWakeLock.setReferenceCounted(false);
        startObserving(HEADSET_UEVENT_MATCH);
        init();
    }

    public void onUEvent(UEventObserver.UEvent event) {
        try {
            update(event.get("SWITCH_NAME"), Integer.parseInt(event.get("SWITCH_STATE")));
        } catch (NumberFormatException e) {
            Log.e(TAG, "Could not parse switch state from event " + event);
        }
    }

    private final synchronized void init() {
        char[] buffer = new char[1024];
        String newName = this.mHeadsetName;
        int newState = this.mHeadsetState;
        try {
            FileReader file = new FileReader(HEADSET_STATE_PATH);
            int len = file.read(buffer, 0, 1024);
            newState = Integer.valueOf(new String(buffer, 0, len).trim()).intValue();
            FileReader file2 = new FileReader(HEADSET_NAME_PATH);
            int len2 = file2.read(buffer, 0, 1024);
            newName = new String(buffer, 0, len2).trim();
        } catch (FileNotFoundException e) {
            Log.w(TAG, "This kernel does not have wired headset support");
        } catch (Exception e2) {
            Log.e(TAG, "", e2);
        }
        this.mAudioManager = (AudioManager) this.mContext.getSystemService("audio");
        update(newName, newState);
    }

    private final synchronized void update(String newName, int newState) {
        if (newName != this.mHeadsetName || newState != this.mHeadsetState) {
            boolean isUnplug = newState == 0 && this.mHeadsetState == 1;
            this.mHeadsetName = newName;
            this.mHeadsetState = newState;
            this.mAudioRouteNeedsUpdate = true;
            sendIntent(isUnplug);
            if (isUnplug) {
                this.mWakeLock.acquire();
                this.mHandler.sendEmptyMessageDelayed(0, 1000L);
            } else {
                updateAudioRoute();
            }
        }
    }

    private final synchronized void sendIntent(boolean isUnplug) {
        Intent intent = new Intent("android.intent.action.HEADSET_PLUG");
        intent.addFlags(1073741824);
        intent.putExtra("state", this.mHeadsetState);
        intent.putExtra("name", this.mHeadsetName);
        ActivityManagerNative.broadcastStickyIntent(intent, (String) null);
        if (isUnplug) {
            this.mContext.sendBroadcast(new Intent("android.media.AUDIO_BECOMING_NOISY"));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final synchronized void updateAudioRoute() {
        if (this.mAudioRouteNeedsUpdate) {
            this.mAudioManager.setWiredHeadsetOn(this.mHeadsetState == 1);
            this.mAudioRouteNeedsUpdate = false;
        }
    }
}
