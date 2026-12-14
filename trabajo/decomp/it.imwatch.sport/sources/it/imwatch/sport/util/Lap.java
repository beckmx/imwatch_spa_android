package it.imwatch.sport.util;

/* loaded from: classes.dex */
public class Lap {
    private int bpmAvg;
    private int bpmMax;
    private boolean isSelected = false;
    private long time;

    public Lap(int max, int avg, long time) {
        this.bpmMax = max;
        this.bpmAvg = avg;
        this.time = time;
    }

    public int getBpmMax() {
        return this.bpmMax;
    }

    public int getBpmAvg() {
        return this.bpmAvg;
    }

    public long getTime() {
        return this.time;
    }

    public boolean isSelected() {
        return this.isSelected;
    }

    public void setSelected(boolean selected) {
        this.isSelected = selected;
    }
}
