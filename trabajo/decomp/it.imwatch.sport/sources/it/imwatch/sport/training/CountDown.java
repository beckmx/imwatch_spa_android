package it.imwatch.sport.training;

import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Message;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.imwatch.common.util.DebugHelper;

/* loaded from: classes.dex */
public class CountDown {
    private static final long UPDATE_INTERVAL = 1000;
    private CountDownTimer mCountDown;
    private Handler mHandler;
    private static final String TAG = CountDown.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private boolean mIsCountdownRunning = false;
    int[] alarms = {60000, 10000, 9000, 8000, 7000, 6000, 5000, 4000, Configuration.DOWNLOAD_CONNECTION_TIMEOUT_MILLIS, 2000, 1000};

    public void stop() {
        if (this.mCountDown != null) {
            this.mCountDown.cancel();
        }
        this.mCountDown = null;
        this.mIsCountdownRunning = false;
    }

    public boolean isCountdownRunning() {
        return this.mIsCountdownRunning;
    }

    public void start(long time) {
        this.mCountDown = new CountDownTimer(time, UPDATE_INTERVAL) { // from class: it.imwatch.sport.training.CountDown.1
            @Override // android.os.CountDownTimer
            public void onTick(long millisUntilFinished) {
                CountDown.this.checkForAlarms(millisUntilFinished);
                Message msg = CountDown.this.mHandler.obtainMessage();
                msg.what = 2;
                msg.arg1 = (int) millisUntilFinished;
                CountDown.this.mHandler.sendMessage(msg);
            }

            @Override // android.os.CountDownTimer
            public void onFinish() {
                CountDown.this.mIsCountdownRunning = false;
                Message msg = CountDown.this.mHandler.obtainMessage();
                msg.what = 2;
                msg.arg1 = 0;
                CountDown.this.mHandler.sendMessage(msg);
            }
        };
        this.mCountDown.start();
        this.mIsCountdownRunning = true;
    }

    protected void checkForAlarms(long millisUntilFinished) {
        boolean isInaAlarmInterval = false;
        int i = 0;
        while (true) {
            if (i >= this.alarms.length) {
                break;
            }
            int alarmTime = this.alarms[i];
            if (Math.abs(millisUntilFinished - alarmTime) > 500) {
                i++;
            } else {
                isInaAlarmInterval = true;
                break;
            }
        }
        if (isInaAlarmInterval) {
            if (DEBUG) {
                Log.w(TAG, "Countdown alarm found!");
            }
            if (this.mHandler != null) {
                Message msg = this.mHandler.obtainMessage();
                msg.what = 3;
                msg.arg1 = 0;
                this.mHandler.sendMessage(msg);
            }
        }
    }

    public void setActivityHandler(Handler handler) {
        this.mHandler = handler;
    }
}
