package it.imwatch.iws.util;

import android.os.Handler;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;

/* loaded from: classes.dex */
public class CallTimer extends Handler {
    private long mLastReportedTime;
    private OnTickListener mListener;
    private long mStartTime;
    private boolean mTimerRunning;
    private static final String TAG = CallTimer.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private PeriodicTimerCallback mTimerCallback = new PeriodicTimerCallback();
    private long mInterval = 1000;

    public interface OnTickListener {
        void onTickForCallTimeElapsed(long j);
    }

    private class PeriodicTimerCallback implements Runnable {
        private PeriodicTimerCallback() {
        }

        @Override // java.lang.Runnable
        public void run() {
            if (CallTimer.VERBOSE) {
                Log.v(CallTimer.TAG, "PeriodicTimerCallback#run() is now running");
            }
            CallTimer.this.mTimerRunning = false;
            CallTimer.this.periodicUpdateTimer();
        }
    }

    public CallTimer(OnTickListener onTickListener) {
        this.mListener = onTickListener;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void periodicUpdateTimer() {
        if (this.mTimerRunning) {
            if (DEBUG) {
                Log.d(TAG, "periodicUpdateTimer: timer already running, bail");
                return;
            }
            return;
        }
        this.mTimerRunning = true;
        long currentTimeMillis = System.currentTimeMillis();
        long j = this.mLastReportedTime + this.mInterval;
        while (currentTimeMillis >= j) {
            j += this.mInterval;
        }
        if (!postDelayed(this.mTimerCallback, j - currentTimeMillis)) {
            Log.e(TAG, "Unable to post the timer update!");
        } else if (VERBOSE) {
            Log.v(TAG, "periodicUpdateTimer() scheduled in " + (j - currentTimeMillis) + " ms, at " + j + " (now is " + currentTimeMillis + ")");
        }
        this.mLastReportedTime = j;
        updateElapsedTime();
    }

    private void updateElapsedTime() {
        if (this.mListener != null) {
            long callDuration = getCallDuration();
            if (callDuration >= this.mInterval) {
                this.mListener.onTickForCallTimeElapsed(callDuration);
            } else if (VERBOSE) {
                Log.v(TAG, "Skipping first update callback because the timer has just started");
            }
        }
    }

    public void cancelTimer() {
        if (DEBUG) {
            Log.d(TAG, "Canceling the Call Timer...");
        }
        removeCallbacks(this.mTimerCallback);
        this.mStartTime = Long.MIN_VALUE;
        this.mTimerRunning = false;
    }

    long getCallDuration() {
        long currentTimeMillis = System.currentTimeMillis() - this.mStartTime;
        if (currentTimeMillis < 0) {
            Log.w(TAG, "Negative duration! This means we're not calling resetTimer() before starting it...");
            currentTimeMillis = 0;
        }
        if (VERBOSE) {
            Log.v(TAG, "updateElapsedTime() - Call duration [ms]: " + currentTimeMillis);
        }
        return currentTimeMillis;
    }

    public void resetTimer() {
        if (DEBUG) {
            Log.i(TAG, "Resetting call timer");
        }
        this.mStartTime = System.currentTimeMillis();
        this.mLastReportedTime = this.mStartTime - this.mInterval;
    }

    public void startTimer() {
        resetTimer();
        periodicUpdateTimer();
    }
}
