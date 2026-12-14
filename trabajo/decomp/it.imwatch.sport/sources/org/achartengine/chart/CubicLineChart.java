package org.achartengine.chart;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import org.achartengine.model.Point;
import org.achartengine.model.XYMultipleSeriesDataset;
import org.achartengine.renderer.XYMultipleSeriesRenderer;

/* loaded from: classes.dex */
public class CubicLineChart extends LineChart {
    public static final String TYPE = "Cubic";
    private float firstMultiplier;
    private Point p1;
    private Point p2;
    private Point p3;
    private float secondMultiplier;

    public CubicLineChart() {
        this.p1 = new Point();
        this.p2 = new Point();
        this.p3 = new Point();
        this.firstMultiplier = 0.33f;
        this.secondMultiplier = 1.0f - this.firstMultiplier;
    }

    public CubicLineChart(XYMultipleSeriesDataset dataset, XYMultipleSeriesRenderer renderer, float smoothness) {
        super(dataset, renderer);
        this.p1 = new Point();
        this.p2 = new Point();
        this.p3 = new Point();
        this.firstMultiplier = smoothness;
        this.secondMultiplier = 1.0f - this.firstMultiplier;
    }

    @Override // org.achartengine.chart.AbstractChart
    protected void drawPath(Canvas canvas, float[] points, Paint paint, boolean circular) {
        Path p = new Path();
        float x = points[0];
        float y = points[1];
        p.moveTo(x, y);
        int length = points.length;
        if (circular) {
            length -= 4;
        }
        for (int i = 0; i < length; i += 2) {
            int nextIndex = i + 2 < length ? i + 2 : i;
            int nextNextIndex = i + 4 < length ? i + 4 : nextIndex;
            calc(points, this.p1, i, nextIndex, this.secondMultiplier);
            this.p2.setX(points[nextIndex]);
            this.p2.setY(points[nextIndex + 1]);
            calc(points, this.p3, nextIndex, nextNextIndex, this.firstMultiplier);
            p.cubicTo(this.p1.getX(), this.p1.getY(), this.p2.getX(), this.p2.getY(), this.p3.getX(), this.p3.getY());
        }
        if (circular) {
            for (int i2 = length; i2 < length + 4; i2 += 2) {
                p.lineTo(points[i2], points[i2 + 1]);
            }
            p.lineTo(points[0], points[1]);
        }
        canvas.drawPath(p, paint);
    }

    private void calc(float[] points, Point result, int index1, int index2, float multiplier) {
        float p1x = points[index1];
        float p1y = points[index1 + 1];
        float p2x = points[index2];
        float p2y = points[index2 + 1];
        float diffX = p2x - p1x;
        float diffY = p2y - p1y;
        result.setX((diffX * multiplier) + p1x);
        result.setY((diffY * multiplier) + p1y);
    }

    @Override // org.achartengine.chart.LineChart, org.achartengine.chart.XYChart
    public String getChartType() {
        return TYPE;
    }
}
