package org.achartengine.chart;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import org.achartengine.model.XYMultipleSeriesDataset;
import org.achartengine.model.XYSeries;
import org.achartengine.renderer.SimpleSeriesRenderer;
import org.achartengine.renderer.XYMultipleSeriesRenderer;

/* loaded from: classes.dex */
public class BarChart extends XYChart {
    private static final int SHAPE_WIDTH = 12;
    public static final String TYPE = "Bar";
    protected Type mType;

    public enum Type {
        DEFAULT,
        STACKED
    }

    BarChart() {
        this.mType = Type.DEFAULT;
    }

    public BarChart(XYMultipleSeriesDataset dataset, XYMultipleSeriesRenderer renderer, Type type) {
        super(dataset, renderer);
        this.mType = Type.DEFAULT;
        this.mType = type;
    }

    @Override // org.achartengine.chart.XYChart
    protected ClickableArea[] clickableAreasForPoints(float[] points, double[] values, float yAxisValue, int seriesIndex, int startIndex) {
        int seriesNr = this.mDataset.getSeriesCount();
        int length = points.length;
        ClickableArea[] ret = new ClickableArea[length / 2];
        float halfDiffX = getHalfDiffX(points, length, seriesNr);
        for (int i = 0; i < length; i += 2) {
            float x = points[i];
            float y = points[i + 1];
            if (this.mType == Type.STACKED) {
                ret[i / 2] = new ClickableArea(new RectF(x - halfDiffX, y, x + halfDiffX, yAxisValue), values[i], values[i + 1]);
            } else {
                float startX = (x - (seriesNr * halfDiffX)) + (seriesIndex * 2 * halfDiffX);
                ret[i / 2] = new ClickableArea(new RectF(startX, y, (2.0f * halfDiffX) + startX, yAxisValue), values[i], values[i + 1]);
            }
        }
        return ret;
    }

    @Override // org.achartengine.chart.XYChart
    public void drawSeries(Canvas canvas, Paint paint, float[] points, SimpleSeriesRenderer seriesRenderer, float yAxisValue, int seriesIndex, int startIndex) {
        int seriesNr = this.mDataset.getSeriesCount();
        int length = points.length;
        paint.setColor(seriesRenderer.getColor());
        paint.setStyle(Paint.Style.FILL);
        float halfDiffX = getHalfDiffX(points, length, seriesNr);
        for (int i = 0; i < length; i += 2) {
            float x = points[i];
            float y = points[i + 1];
            drawBar(canvas, x, yAxisValue, x, y, halfDiffX, seriesNr, seriesIndex, paint);
        }
        paint.setColor(seriesRenderer.getColor());
    }

    protected void drawBar(Canvas canvas, float xMin, float yMin, float xMax, float yMax, float halfDiffX, int seriesNr, int seriesIndex, Paint paint) {
        int scale = this.mDataset.getSeriesAt(seriesIndex).getScaleNumber();
        if (this.mType == Type.STACKED) {
            drawBar(canvas, xMin - halfDiffX, yMax, xMax + halfDiffX, yMin, scale, seriesIndex, paint);
        } else {
            float startX = (xMin - (seriesNr * halfDiffX)) + (seriesIndex * 2 * halfDiffX);
            drawBar(canvas, startX, yMax, startX + (2.0f * halfDiffX), yMin, scale, seriesIndex, paint);
        }
    }

    private void drawBar(Canvas canvas, float xMin, float yMin, float xMax, float yMax, int scale, int seriesIndex, Paint paint) {
        SimpleSeriesRenderer renderer = this.mRenderer.getSeriesRendererAt(seriesIndex);
        if (renderer.isGradientEnabled()) {
            float minY = (float) toScreenPoint(new double[]{0.0d, renderer.getGradientStopValue()}, scale)[1];
            float maxY = (float) toScreenPoint(new double[]{0.0d, renderer.getGradientStartValue()}, scale)[1];
            float gradientMinY = Math.max(minY, yMin);
            float gradientMaxY = Math.min(maxY, yMax);
            int gradientMinColor = renderer.getGradientStopColor();
            int gradientMaxColor = renderer.getGradientStartColor();
            int gradientStartColor = gradientMaxColor;
            int gradientStopColor = gradientMinColor;
            if (yMin < minY) {
                paint.setColor(gradientMinColor);
                canvas.drawRect(Math.round(xMin), Math.round(yMin), Math.round(xMax), Math.round(gradientMinY), paint);
            } else {
                gradientStopColor = getGradientPartialColor(gradientMinColor, gradientMaxColor, (maxY - gradientMinY) / (maxY - minY));
            }
            if (yMax > maxY) {
                paint.setColor(gradientMaxColor);
                canvas.drawRect(Math.round(xMin), Math.round(gradientMaxY), Math.round(xMax), Math.round(yMax), paint);
            } else {
                gradientStartColor = getGradientPartialColor(gradientMaxColor, gradientMinColor, (gradientMaxY - minY) / (maxY - minY));
            }
            GradientDrawable gradient = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{gradientStartColor, gradientStopColor});
            gradient.setBounds(Math.round(xMin), Math.round(gradientMinY), Math.round(xMax), Math.round(gradientMaxY));
            gradient.draw(canvas);
            return;
        }
        if (Math.abs(yMin - yMax) < 1.0f) {
            if (yMin < yMax) {
                yMax = yMin + 1.0f;
            } else {
                yMax = yMin - 1.0f;
            }
        }
        canvas.drawRect(Math.round(xMin), Math.round(yMin), Math.round(xMax), Math.round(yMax), paint);
    }

    private int getGradientPartialColor(int minColor, int maxColor, float fraction) {
        int alpha = Math.round((Color.alpha(minColor) * fraction) + ((1.0f - fraction) * Color.alpha(maxColor)));
        int r = Math.round((Color.red(minColor) * fraction) + ((1.0f - fraction) * Color.red(maxColor)));
        int g = Math.round((Color.green(minColor) * fraction) + ((1.0f - fraction) * Color.green(maxColor)));
        int b = Math.round((Color.blue(minColor) * fraction) + ((1.0f - fraction) * Color.blue(maxColor)));
        return Color.argb(alpha, r, g, b);
    }

    @Override // org.achartengine.chart.XYChart
    protected void drawChartValuesText(Canvas canvas, XYSeries series, SimpleSeriesRenderer renderer, Paint paint, float[] points, int seriesIndex, int startIndex) {
        int seriesNr = this.mDataset.getSeriesCount();
        float halfDiffX = getHalfDiffX(points, points.length, seriesNr);
        for (int i = 0; i < points.length; i += 2) {
            int index = startIndex + (i / 2);
            if (!isNullValue(series.getY(index))) {
                float x = points[i];
                if (this.mType == Type.DEFAULT) {
                    x += ((seriesIndex * 2) * halfDiffX) - ((seriesNr - 1.5f) * halfDiffX);
                }
                drawText(canvas, getLabel(series.getY(index)), x, points[i + 1] - renderer.getChartValuesSpacing(), paint, 0.0f);
            }
        }
    }

    @Override // org.achartengine.chart.AbstractChart
    public int getLegendShapeWidth(int seriesIndex) {
        return 12;
    }

    @Override // org.achartengine.chart.AbstractChart
    public void drawLegendShape(Canvas canvas, SimpleSeriesRenderer renderer, float x, float y, int seriesIndex, Paint paint) {
        canvas.drawRect(x, y - 6.0f, x + 12.0f, y + 6.0f, paint);
    }

    protected float getHalfDiffX(float[] points, int length, int seriesNr) {
        int div = length;
        if (length > 2) {
            div = length - 2;
        }
        float halfDiffX = (points[length - 2] - points[0]) / div;
        if (halfDiffX == 0.0f) {
            halfDiffX = 10.0f;
        }
        if (this.mType != Type.STACKED) {
            halfDiffX /= seriesNr;
        }
        return (float) (halfDiffX / (getCoeficient() * (1.0d + this.mRenderer.getBarSpacing())));
    }

    protected float getCoeficient() {
        return 1.0f;
    }

    @Override // org.achartengine.chart.XYChart
    protected boolean isRenderNullValues() {
        return true;
    }

    @Override // org.achartengine.chart.XYChart
    public double getDefaultMinimum() {
        return 0.0d;
    }

    @Override // org.achartengine.chart.XYChart
    public String getChartType() {
        return TYPE;
    }
}
