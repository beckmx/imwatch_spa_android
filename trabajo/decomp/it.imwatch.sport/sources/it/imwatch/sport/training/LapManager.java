package it.imwatch.sport.training;

import java.text.DecimalFormat;
import java.util.ArrayList;

/* loaded from: classes.dex */
public class LapManager {
    private ArrayList<Long> lapsLengths = new ArrayList<>();
    private long lastLapStartTime = -1;
    private long lastpauseStartTime = -1;
    private long currentLapPauseLength = 0;

    public long markLap(long now) {
        if (this.lastLapStartTime == -1) {
            this.lastLapStartTime = now;
            return -1L;
        }
        long currentLapLength = (now - this.lastLapStartTime) - this.currentLapPauseLength;
        this.currentLapPauseLength = 0L;
        this.lastpauseStartTime = -1L;
        this.lastLapStartTime = now;
        this.lapsLengths.add(Long.valueOf(currentLapLength));
        return currentLapLength;
    }

    public void startPause(long now) {
        this.lastpauseStartTime = now;
    }

    public void stopPause(long now) {
        if (this.lastpauseStartTime != -1) {
            this.currentLapPauseLength += now - this.lastpauseStartTime;
            this.lastpauseStartTime = -1L;
        }
    }

    public void stopTraining(long now) {
        stopPause(now);
        markLap(now);
    }

    public ArrayList<Long> getLapsLengths() {
        return this.lapsLengths;
    }

    public void reset() {
        this.lapsLengths.clear();
        this.lastLapStartTime = -1L;
        this.lastpauseStartTime = -1L;
        this.currentLapPauseLength = 0L;
    }

    public boolean isInPause() {
        return this.lastpauseStartTime != -1;
    }

    public static StringBuilder formatTime(long milliseconds) {
        if (milliseconds % 1000 > 500) {
            milliseconds += 1000;
        }
        int hours = (((int) milliseconds) / 1000) / 3600;
        int minutes = ((((int) milliseconds) / 1000) % 3600) / 60;
        int seconds = (((int) milliseconds) / 1000) % 60;
        DecimalFormat fmt = new DecimalFormat("00");
        StringBuilder s = new StringBuilder();
        if (hours > 0) {
            s.append(hours).append(':');
        }
        s.append(fmt.format(minutes)).append(':').append(fmt.format(seconds));
        return s;
    }
}
