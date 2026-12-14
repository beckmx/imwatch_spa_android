package it.imwatch.sport.training;

import android.os.Handler;
import java.util.ArrayList;

/* loaded from: classes.dex */
public class TrainingManager {
    private LapManager mLapManager = new LapManager();
    private HRManager mHRManager = new HRManager();
    private Chronometer mChrono = new Chronometer();
    private CountDown mCountDown = new CountDown();

    public void start() {
        long now = System.currentTimeMillis();
        if (this.mLapManager.isInPause()) {
            this.mLapManager.stopPause(now);
        } else {
            this.mLapManager.markLap(now);
        }
        this.mHRManager.start();
        this.mChrono.start();
    }

    public void pause() {
        long now = System.currentTimeMillis();
        this.mLapManager.startPause(now);
        this.mHRManager.pause();
        this.mChrono.pause();
    }

    public long markLap() {
        long millis = this.mLapManager.markLap(System.currentTimeMillis());
        markHrLap();
        return millis;
    }

    public void markHrLap() {
        this.mHRManager.markLap();
    }

    public void stop() {
        long now = System.currentTimeMillis();
        this.mLapManager.stopTraining(now);
        this.mHRManager.stop();
        this.mChrono.pause();
        this.mCountDown.stop();
    }

    public void reset() {
        System.currentTimeMillis();
        this.mLapManager.reset();
        this.mHRManager.reset();
        this.mChrono.reset();
        this.mCountDown.stop();
    }

    public long getElapsedTime() {
        return this.mChrono.getTime();
    }

    public boolean isChronoRunning() {
        return this.mChrono.isRunning();
    }

    public void addBpmValue(int bpm) {
        this.mHRManager.addBPMValue(bpm);
    }

    public int getLapCount() {
        return this.mLapManager.getLapsLengths().size();
    }

    public ArrayList<Long> getLaps() {
        return this.mLapManager.getLapsLengths();
    }

    public int getAverageBpmForLap(int index) {
        return this.mHRManager.getAverageBpmForLap(index);
    }

    public int getMaxBpmForLap(int index) {
        return this.mHRManager.getMaxBpmForLap(index);
    }

    public int getMaxBpm() {
        return this.mHRManager.getMaxBPMValue();
    }

    public int getAverageBpm() {
        return this.mHRManager.getAvgBPMValue();
    }

    public boolean isCountdownRunning() {
        return this.mCountDown.isCountdownRunning();
    }

    public void stopCountDown() {
        this.mCountDown.stop();
    }

    public void startCountDown(long time) {
        this.mCountDown.start(time);
    }

    public void setActivityHandler(Handler handler) {
        this.mCountDown.setActivityHandler(handler);
    }
}
