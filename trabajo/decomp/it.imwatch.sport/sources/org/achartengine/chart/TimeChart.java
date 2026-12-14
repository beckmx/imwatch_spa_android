package org.achartengine.chart;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.achartengine.model.XYMultipleSeriesDataset;
import org.achartengine.renderer.XYMultipleSeriesRenderer;

/* loaded from: classes.dex */
public class TimeChart extends LineChart {
    public static final long DAY = 86400000;
    public static final String TYPE = "Time";
    private String mDateFormat;
    private Double mStartPoint;
    private boolean mXAxisSmart;

    TimeChart() {
        this.mXAxisSmart = true;
    }

    public TimeChart(XYMultipleSeriesDataset dataset, XYMultipleSeriesRenderer renderer) {
        super(dataset, renderer);
        this.mXAxisSmart = true;
    }

    public String getDateFormat() {
        return this.mDateFormat;
    }

    public void setDateFormat(String format) {
        this.mDateFormat = format;
    }

    public boolean isXAxisSmart() {
        return this.mXAxisSmart;
    }

    public void setXAxisSmart(boolean smart) {
        this.mXAxisSmart = smart;
    }

    @Override // org.achartengine.chart.XYChart
    protected void drawXLabels(List<Double> xLabels, Double[] xTextLabelLocations, Canvas canvas, Paint paint, int left, int top, int bottom, double xPixelsPerUnit, double minX, double maxX) {
        int length = xLabels.size();
        if (length > 0) {
            boolean showLabels = this.mRenderer.isShowLabels();
            boolean showGridY = this.mRenderer.isShowGridY();
            DateFormat format = getDateFormat(xLabels.get(0).doubleValue(), xLabels.get(length - 1).doubleValue());
            for (int i = 0; i < length; i++) {
                long label = Math.round(xLabels.get(i).doubleValue());
                float xLabel = (float) (left + ((label - minX) * xPixelsPerUnit));
                if (showLabels) {
                    paint.setColor(this.mRenderer.getXLabelsColor());
                    canvas.drawLine(xLabel, bottom, xLabel, bottom + (this.mRenderer.getLabelsTextSize() / 3.0f), paint);
                    drawText(canvas, format.format(new Date(label)), xLabel, bottom + ((this.mRenderer.getLabelsTextSize() * 4.0f) / 3.0f), paint, this.mRenderer.getXLabelsAngle());
                }
                if (showGridY) {
                    paint.setColor(this.mRenderer.getGridColor());
                    canvas.drawLine(xLabel, bottom, xLabel, top, paint);
                }
            }
        }
        drawXTextLabels(xTextLabelLocations, canvas, paint, true, left, top, bottom, xPixelsPerUnit, minX, maxX);
    }

    private DateFormat getDateFormat(double start, double end) {
        if (this.mDateFormat != null) {
            try {
                return new SimpleDateFormat(this.mDateFormat);
            } catch (Exception e) {
            }
        }
        DateFormat dateInstance = SimpleDateFormat.getDateInstance(2);
        double diff = end - start;
        if (diff > 8.64E7d && diff < 4.32E8d) {
            DateFormat format = SimpleDateFormat.getDateTimeInstance(3, 3);
            return format;
        }
        if (diff < 8.64E7d) {
            DateFormat format2 = SimpleDateFormat.getTimeInstance(2);
            return format2;
        }
        return dateInstance;
    }

    @Override // org.achartengine.chart.LineChart, org.achartengine.chart.XYChart
    public String getChartType() {
        return TYPE;
    }

    @Override // org.achartengine.chart.XYChart
    protected List<Double> getXLabels(double min, double max, int count) {
        if (!this.mXAxisSmart) {
            return super.getXLabels(min, max, count);
        }
        if (this.mStartPoint == null) {
            this.mStartPoint = Double.valueOf((min - (min % 8.64E7d)) + 8.64E7d + (new Date(Math.round(min)).getTimezoneOffset() * 60 * 1000));
        }
        if (count > 25) {
            count = 25;
        }
        double cycleMath = (max - min) / count;
        double cycle = 8.64E7d;
        if (cycleMath <= 8.64E7d) {
            while (cycleMath < cycle / 2.0d) {
                cycle /= 2.0d;
            }
        } else {
            while (cycleMath > cycle) {
                cycle *= 2.0d;
            }
        }
        List<Double> result = new ArrayList<>();
        double val = this.mStartPoint.doubleValue() - (Math.floor((this.mStartPoint.doubleValue() - min) / cycle) * cycle);
        int i = 0;
        while (true) {
            int i2 = i;
            if (val >= max) {
                return result;
            }
            i = i2 + 1;
            if (i2 <= count) {
                result.add(Double.valueOf(val));
                val += cycle;
            } else {
                return result;
            }
        }
    }
}
