package it.imwatch.sport.fragments;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.support.v4.app.Fragment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.R;
import it.imwatch.sport.activities.FragmentSportActivity;
import it.imwatch.sport.training.LapManager;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

/* loaded from: classes.dex */
public class ChronometerFragment extends Fragment implements GeneralFragment {
    private int bpm;
    private TextView mBpm;
    private TextView mChrono;
    private Button mLapReset;
    private TextView mLapTime;
    private TextView mStartStop;
    private LinearLayout mTimeLayout;
    private static String TAG = ChronometerFragment.class.getSimpleName();
    private static boolean DEBUG = DebugHelper.isDebug();
    private boolean mDisplayingLapTime = false;
    private Handler mHandler = new Handler();
    private Runnable mDismissLapTimeTask = new Runnable() { // from class: it.imwatch.sport.fragments.ChronometerFragment.1
        @Override // java.lang.Runnable
        public void run() {
            try {
                ChronometerFragment.this.mLapTime.setVisibility(4);
                ChronometerFragment.this.mChrono.setVisibility(0);
                ChronometerFragment.this.mStartStop.setText(((FragmentSportActivity) ChronometerFragment.this.getActivity()).isChronoRunning() ? R.string.stop_label : R.string.start_label);
                ChronometerFragment.this.mDisplayingLapTime = false;
            } catch (NullPointerException e) {
            }
        }
    };

    @Override // android.support.v4.app.Fragment
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.chronometer_fragment, container, false);
        this.mBpm = (TextView) v.findViewById(R.id.bpm);
        this.mChrono = (TextView) v.findViewById(R.id.chronometer);
        this.mLapTime = (TextView) v.findViewById(R.id.lapTime);
        this.mStartStop = (TextView) v.findViewById(R.id.textStartStop);
        this.mLapReset = (Button) v.findViewById(R.id.lapResetButton);
        this.mTimeLayout = (LinearLayout) v.findViewById(R.id.timeLayout);
        this.mTimeLayout.setOnClickListener(new View.OnClickListener() { // from class: it.imwatch.sport.fragments.ChronometerFragment.2
            @Override // android.view.View.OnClickListener
            public void onClick(View v2) {
                if (ChronometerFragment.this.mDisplayingLapTime) {
                    ChronometerFragment.this.mLapTime.setVisibility(4);
                    ChronometerFragment.this.mChrono.setVisibility(0);
                    ChronometerFragment.this.mStartStop.setText(((FragmentSportActivity) ChronometerFragment.this.getActivity()).isChronoRunning() ? R.string.stop_label : R.string.start_label);
                    ChronometerFragment.this.mHandler.removeCallbacks(ChronometerFragment.this.mDismissLapTimeTask);
                    ChronometerFragment.this.mDisplayingLapTime = false;
                    return;
                }
                ((FragmentSportActivity) ChronometerFragment.this.getActivity()).changeChronometerState();
                ChronometerFragment.this.updateCountdownViews();
            }
        });
        this.mLapReset.setOnClickListener(new View.OnClickListener() { // from class: it.imwatch.sport.fragments.ChronometerFragment.3
            @Override // android.view.View.OnClickListener
            public void onClick(View v2) {
                boolean isChronoRunning = ((FragmentSportActivity) ChronometerFragment.this.getActivity()).isChronoRunning();
                if (((FragmentSportActivity) ChronometerFragment.this.getActivity()).getElapsedTime() == 0) {
                }
                if (isChronoRunning) {
                    ChronometerFragment.this.markLap();
                } else {
                    ChronometerFragment.this.resetChrono();
                }
            }
        });
        this.mBpm.setText("--");
        this.mChrono.setText("0:00:00");
        return v;
    }

    @Override // android.support.v4.app.Fragment
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        updateCountdownViews();
    }

    protected void resetChrono() {
        ((FragmentSportActivity) getActivity()).resetTraining();
        updateChrono(0L);
        updateCountdownViews();
    }

    protected void markLap() {
        long lapDuration = ((FragmentSportActivity) getActivity()).markLap();
        if (lapDuration > 0) {
            this.mDisplayingLapTime = true;
            this.mLapTime.setText(LapManager.formatTime(lapDuration));
            this.mLapTime.setVisibility(0);
            this.mChrono.setVisibility(4);
            int lapNumber = ((FragmentSportActivity) getActivity()).getCompletedLaps();
            StringBuilder sbStartStop = new StringBuilder();
            sbStartStop.append(getActivity().getString(R.string.lap)).append(" ").append(lapNumber);
            this.mStartStop.setText(sbStartStop.toString());
            this.mHandler.removeCallbacks(this.mDismissLapTimeTask);
            this.mHandler.postDelayed(this.mDismissLapTimeTask, 3000L);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateCountdownViews() {
        boolean isChronoRunning = ((FragmentSportActivity) getActivity()).isChronoRunning();
        boolean isChronoResetted = ((FragmentSportActivity) getActivity()).getElapsedTime() == 0;
        int drawableId = (isChronoResetted || isChronoRunning) ? R.drawable.lap_image : R.drawable.reset_image;
        this.mLapReset.setEnabled(isChronoRunning || !isChronoResetted);
        Drawable drawable = getActivity().getResources().getDrawable(drawableId);
        int drawablePaddingTop = (this.mLapReset.getHeight() - drawable.getIntrinsicHeight()) / 2;
        if (drawablePaddingTop < 0) {
            drawablePaddingTop = 10;
        }
        drawable.setBounds(0, drawablePaddingTop, drawable.getIntrinsicWidth(), drawable.getIntrinsicHeight() + drawablePaddingTop);
        this.mLapReset.setCompoundDrawables(null, drawable, null, null);
        this.mStartStop.setText(isChronoRunning ? R.string.stop_label : R.string.start_label);
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateBpm(int bpm) {
        this.bpm = bpm;
        if (bpm == 0) {
            this.mBpm.setText("--");
        } else {
            this.mBpm.setText(String.valueOf(bpm));
        }
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateChrono(long milliseconds) {
        Date date = new java.sql.Date(milliseconds);
        DateFormat formatter = new SimpleDateFormat("H:mm:ss");
        formatter.setTimeZone(TimeZone.getTimeZone("GMT"));
        String dateFormatted = formatter.format(date);
        if (this.mChrono != null) {
            this.mChrono.setText(dateFormatted);
        }
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateCountDown(long milliseconds) {
    }

    private int getHour(long milliseconds) {
        return ((((int) milliseconds) / 1000) / 60) / 60;
    }

    private int getMinute(long milliseconds) {
        return ((int) ((milliseconds / 1000) / 60)) % 60;
    }

    private int getSeconds(long milliseconds) {
        return ((int) (milliseconds / 1000)) % 60;
    }

    private int getDecimalSeconds(long milliseconds) {
        return ((int) milliseconds) % 100;
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public int getIconResId() {
        return R.drawable.tab_icon_stopwatch;
    }
}
