package it.imwatch.sport.training;

import java.util.ArrayList;
import java.util.Iterator;

/* loaded from: classes.dex */
public class HRManager {
    private ArrayList<Integer> bpmValues = new ArrayList<>();
    private ArrayList<Integer> lapIndexValues = new ArrayList<>();
    private boolean isInPause = true;

    public void start() {
        this.isInPause = false;
    }

    public void pause() {
        this.isInPause = true;
    }

    public void stop() {
        this.isInPause = true;
        markLap();
    }

    public void reset() {
        this.bpmValues.clear();
        this.isInPause = true;
    }

    public void addBPMValue(int newBPM) {
        if (!this.isInPause) {
            this.bpmValues.add(Integer.valueOf(newBPM));
        }
    }

    public int getMinBPMValue() {
        if (this.bpmValues.size() == 0) {
            return -1;
        }
        int minValue = Integer.MAX_VALUE;
        Iterator i$ = this.bpmValues.iterator();
        while (i$.hasNext()) {
            Integer val = i$.next();
            if (val.intValue() < minValue) {
                minValue = val.intValue();
            }
        }
        return minValue;
    }

    public int getMaxBPMValue() {
        if (this.bpmValues.size() == 0) {
            return -1;
        }
        int maxValue = Integer.MIN_VALUE;
        Iterator i$ = this.bpmValues.iterator();
        while (i$.hasNext()) {
            Integer val = i$.next();
            if (val.intValue() > maxValue) {
                maxValue = val.intValue();
            }
        }
        return maxValue;
    }

    public int getAvgBPMValue() {
        if (this.bpmValues.size() == 0) {
            return -1;
        }
        long sum = 0;
        Iterator i$ = this.bpmValues.iterator();
        while (i$.hasNext()) {
            Integer val = i$.next();
            sum += val.intValue();
        }
        return (int) (sum / this.bpmValues.size());
    }

    protected void markLap() {
        this.lapIndexValues.add(Integer.valueOf(this.bpmValues.size() == 0 ? 0 : this.bpmValues.size() - 1));
    }

    protected int getTotalLap() {
        return this.lapIndexValues.size();
    }

    public int getAverageBpmForLap(int index) {
        int bpmBeforeIndex;
        if (this.bpmValues.size() == 0) {
            return -1;
        }
        int bpmAfterIndex = this.lapIndexValues.get(index).intValue();
        long sum = 0;
        if (index == 0) {
            bpmBeforeIndex = 0;
        } else {
            bpmBeforeIndex = this.lapIndexValues.get(index - 1).intValue();
        }
        if (bpmBeforeIndex == bpmAfterIndex) {
            return this.bpmValues.get(bpmBeforeIndex).intValue();
        }
        for (int i = bpmBeforeIndex; i < bpmAfterIndex; i++) {
            sum += this.bpmValues.get(i).intValue();
        }
        return (int) (sum / (bpmAfterIndex - bpmBeforeIndex));
    }

    public int getMaxBpmForLap(int index) {
        int bpmBeforeIndex;
        if (this.bpmValues.size() == 0) {
            return -1;
        }
        int bpmAfterIndex = this.lapIndexValues.get(index).intValue();
        long sum = 0;
        if (index == 0) {
            bpmBeforeIndex = 0;
        } else {
            bpmBeforeIndex = this.lapIndexValues.get(index - 1).intValue();
        }
        if (bpmBeforeIndex == bpmAfterIndex) {
            return this.bpmValues.get(bpmBeforeIndex).intValue();
        }
        for (int i = bpmBeforeIndex; i < bpmAfterIndex; i++) {
            if (sum < this.bpmValues.get(i).intValue()) {
                sum = this.bpmValues.get(i).intValue();
            }
        }
        return (int) sum;
    }
}
