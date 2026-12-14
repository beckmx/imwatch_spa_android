package org.achartengine.model;

import java.util.Date;

/* loaded from: classes.dex */
public class TimeSeries extends XYSeries {
    public TimeSeries(String title) {
        super(title);
    }

    public synchronized void add(Date x, double y) {
        super.add(x.getTime(), y);
    }
}
