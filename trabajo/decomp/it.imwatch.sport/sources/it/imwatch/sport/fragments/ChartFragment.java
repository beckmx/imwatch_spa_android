package it.imwatch.sport.fragments;

import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.support.v4.app.Fragment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.R;
import java.util.Date;
import java.util.TimeZone;
import org.achartengine.ChartFactory;
import org.achartengine.GraphicalView;
import org.achartengine.chart.PointStyle;
import org.achartengine.chart.TimeChart;
import org.achartengine.model.TimeSeries;
import org.achartengine.model.XYMultipleSeriesDataset;
import org.achartengine.renderer.XYMultipleSeriesRenderer;
import org.achartengine.renderer.XYSeriesRenderer;

/* loaded from: classes.dex */
public class ChartFragment extends Fragment implements GeneralFragment {
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final String TAG = ChartFragment.class.getSimpleName();
    private int bpm;
    private TextView bpm_textView;
    private long chrono_time;
    private GraphicalView mChart;
    private TimeSeries time_series;
    private Handler updateHandler;
    private final int INTERVAL_BETWEEN_REFRESH = 3;
    private int mIntervalBetweenBpmRefresh = 0;
    private XYMultipleSeriesDataset mDataset = new XYMultipleSeriesDataset();
    private XYMultipleSeriesRenderer mRenderer = new XYMultipleSeriesRenderer();

    private void initChart() {
        this.mRenderer.setAxisTitleTextSize(4.0f);
        this.mRenderer.setChartTitle("");
        this.mRenderer.setLabelsTextSize(10.0f);
        this.mRenderer.setLegendTextSize(4.0f);
        this.mRenderer.setShowLegend(false);
        XYSeriesRenderer r = new XYSeriesRenderer();
        r.setColor(-65536);
        r.setPointStyle(PointStyle.POINT);
        r.setFillPoints(true);
        this.mRenderer.addSeriesRenderer(r);
        this.mRenderer.setZoomEnabled(false, false);
        this.mRenderer.setClickEnabled(true);
        this.mRenderer.setSelectableBuffer(100);
        this.mRenderer.setPanEnabled(true, true);
        this.mRenderer.setYLabelsAlign(Paint.Align.RIGHT);
        this.mRenderer.setAxesColor(-16777216);
        this.mRenderer.setAntialiasing(true);
        this.mRenderer.setXLabelsColor(-16777216);
        this.mRenderer.setYLabelsColor(0, -16777216);
        this.mRenderer.setDisplayChartValues(false);
        this.mRenderer.setApplyBackgroundColor(true);
        this.mRenderer.setBackgroundColor(0);
        this.mRenderer.setMarginsColor(getResources().getColor(R.color.transparent_background));
        this.mRenderer.setMargins(new int[]{10, 22, 0, 10});
        this.mRenderer.setYAxisMin(30.0d);
        this.mRenderer.setYAxisMax(210.0d);
        this.mRenderer.setInScroll(true);
        XYSeriesRenderer seriesRenderer = (XYSeriesRenderer) this.mRenderer.getSeriesRendererAt(0);
        seriesRenderer.setLineWidth(2.0f);
        this.time_series = new TimeSeries("Time-BPM");
        this.mDataset.addSeries(this.time_series);
    }

    private void addGraphPoint(int bpm) {
        TimeZone tz = TimeZone.getDefault();
        Date now = new Date();
        int offsetFromUtc = tz.getOffset(now.getTime());
        java.sql.Date date = new java.sql.Date(this.chrono_time + TimeChart.DAY);
        this.time_series.add(new java.sql.Date(date.getTime() - offsetFromUtc), bpm);
        this.mIntervalBetweenBpmRefresh++;
        if (this.mIntervalBetweenBpmRefresh == 3) {
            this.mChart.repaint();
            this.mIntervalBetweenBpmRefresh = 0;
        }
    }

    @Override // android.support.v4.app.Fragment
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override // android.support.v4.app.Fragment
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.chart_fragment, container, false);
        this.bpm_textView = (TextView) v.findViewById(R.id.bpm);
        this.bpm_textView.setText("--");
        return v;
    }

    @Override // android.support.v4.app.Fragment
    public void onResume() {
        initChart();
        LinearLayout layout = (LinearLayout) getView().findViewById(R.id.chart);
        this.mChart = ChartFactory.getTimeChartView(getView().getContext(), this.mDataset, this.mRenderer, "H:mm:ss");
        this.mChart.setDrawingCacheEnabled(true);
        layout.addView(this.mChart);
        super.onResume();
    }

    @Override // android.support.v4.app.Fragment
    public void onPause() {
        super.onPause();
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateBpm(int bpm) {
        this.bpm = bpm;
        if (bpm == 0) {
            this.bpm_textView.setText("--");
        } else {
            this.bpm_textView.setText("" + bpm);
        }
        if (bpm > 30) {
            addGraphPoint(bpm);
        }
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateCountDown(long milliseconds) {
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateChrono(long milliseconds) {
        this.chrono_time = milliseconds;
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public int getIconResId() {
        return R.drawable.tab_icon_chart;
    }
}
