package org.achartengine.model;

import java.io.Serializable;
import java.util.Iterator;
import java.util.SortedMap;
import org.achartengine.util.IndexXYMap;
import org.achartengine.util.XYEntry;

/* loaded from: classes.dex */
public class XYSeries implements Serializable {
    private double mMaxX;
    private double mMaxY;
    private double mMinX;
    private double mMinY;
    private final int mScaleNumber;
    private String mTitle;
    private final IndexXYMap<Double, Double> mXY;

    public XYSeries(String title) {
        this(title, 0);
    }

    public XYSeries(String title, int scaleNumber) {
        this.mXY = new IndexXYMap<>();
        this.mMinX = Double.MAX_VALUE;
        this.mMaxX = -1.7976931348623157E308d;
        this.mMinY = Double.MAX_VALUE;
        this.mMaxY = -1.7976931348623157E308d;
        this.mTitle = title;
        this.mScaleNumber = scaleNumber;
        initRange();
    }

    public int getScaleNumber() {
        return this.mScaleNumber;
    }

    private void initRange() {
        this.mMinX = Double.MAX_VALUE;
        this.mMaxX = -1.7976931348623157E308d;
        this.mMinY = Double.MAX_VALUE;
        this.mMaxY = -1.7976931348623157E308d;
        int length = getItemCount();
        for (int k = 0; k < length; k++) {
            double x = getX(k);
            double y = getY(k);
            updateRange(x, y);
        }
    }

    private void updateRange(double x, double y) {
        this.mMinX = Math.min(this.mMinX, x);
        this.mMaxX = Math.max(this.mMaxX, x);
        this.mMinY = Math.min(this.mMinY, y);
        this.mMaxY = Math.max(this.mMaxY, y);
    }

    public String getTitle() {
        return this.mTitle;
    }

    public void setTitle(String title) {
        this.mTitle = title;
    }

    public synchronized void add(double x, double y) {
        this.mXY.put(Double.valueOf(x), Double.valueOf(y));
        updateRange(x, y);
    }

    public synchronized void remove(int index) {
        XYEntry<Double, Double> removedEntry = this.mXY.removeByIndex(index);
        double removedX = removedEntry.getKey().doubleValue();
        double removedY = removedEntry.getValue().doubleValue();
        if (removedX == this.mMinX || removedX == this.mMaxX || removedY == this.mMinY || removedY == this.mMaxY) {
            initRange();
        }
    }

    public synchronized void clear() {
        this.mXY.clear();
        initRange();
    }

    public synchronized double getX(int index) {
        return this.mXY.getXByIndex(index).doubleValue();
    }

    public synchronized double getY(int index) {
        return this.mXY.getYByIndex(index).doubleValue();
    }

    public synchronized SortedMap<Double, Double> getRange(double start, double stop, int beforeAfterPoints) {
        SortedMap<Double, Double> headMap = this.mXY.headMap(Double.valueOf(start));
        if (!headMap.isEmpty()) {
            start = headMap.lastKey().doubleValue();
        }
        SortedMap<Double, Double> tailMap = this.mXY.tailMap(Double.valueOf(stop));
        if (!tailMap.isEmpty()) {
            Iterator<Double> tailIterator = tailMap.keySet().iterator();
            Double next = tailIterator.next();
            if (tailIterator.hasNext()) {
                stop = tailIterator.next().doubleValue();
            } else {
                stop += next.doubleValue();
            }
        }
        return this.mXY.subMap(Double.valueOf(start), Double.valueOf(stop));
    }

    public int getIndexForKey(double key) {
        return this.mXY.getIndexForKey(Double.valueOf(key));
    }

    public synchronized int getItemCount() {
        return this.mXY.size();
    }

    public double getMinX() {
        return this.mMinX;
    }

    public double getMinY() {
        return this.mMinY;
    }

    public double getMaxX() {
        return this.mMaxX;
    }

    public double getMaxY() {
        return this.mMaxY;
    }
}
