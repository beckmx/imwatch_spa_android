package it.imwatch.sport.fragments;

import android.os.Bundle;
import android.support.v4.app.Fragment;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.R;
import it.imwatch.sport.activities.FragmentSportActivity;
import java.text.DecimalFormat;

/* loaded from: classes.dex */
public class CountdownFragment extends Fragment implements GeneralFragment, View.OnTouchListener {
    private static final String COUNTDOWN_END_TIME_KEY = "countdown_end_time";
    private static final int DIRECTION_DOWN = -1;
    private static final int DIRECTION_UP = 1;
    public static final int MAX_MILLIS = 35940000;
    public static final int MIN_MILLIS = 0;
    private long currentTime = 0;
    private int direction;
    private Increaser increaser;
    private Animation mAnimPushIn;
    private Animation mAnimPushOut;
    private TextView mBpm;
    private ImageButton mBtnMinus;
    private ImageButton mBtnPlus;
    private LinearLayout mButtonsLayout;
    private TextView mCountdownText;
    private TextView mStartStop;
    private LinearLayout mTimeLayout;
    private static String TAG = CountdownFragment.class.getSimpleName();
    private static boolean DEBUG = DebugHelper.isDebug();

    static /* synthetic */ long access$014(CountdownFragment x0, long x1) {
        long j = x0.currentTime + x1;
        x0.currentTime = j;
        return j;
    }

    @Override // android.support.v4.app.Fragment
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.countdown_fragment, container, false);
        this.mBpm = (TextView) v.findViewById(R.id.bpm);
        this.mCountdownText = (TextView) v.findViewById(R.id.countdown);
        this.mStartStop = (TextView) v.findViewById(R.id.textStartStop);
        this.mBtnPlus = (ImageButton) v.findViewById(R.id.btnPlus);
        this.mBtnMinus = (ImageButton) v.findViewById(R.id.btnMinus);
        this.mTimeLayout = (LinearLayout) v.findViewById(R.id.timeLayout);
        this.mButtonsLayout = (LinearLayout) v.findViewById(R.id.buttonsLayout);
        this.mTimeLayout.setOnClickListener(new View.OnClickListener() { // from class: it.imwatch.sport.fragments.CountdownFragment.1
            @Override // android.view.View.OnClickListener
            public void onClick(View v2) {
                if (CountdownFragment.this.currentTime != 0 || ((FragmentSportActivity) CountdownFragment.this.getActivity()).getTrainingManager().isCountdownRunning()) {
                    CountdownFragment.this.toggleCounter();
                }
            }
        });
        this.mBtnMinus.setOnTouchListener(this);
        this.mBtnPlus.setOnTouchListener(this);
        this.mAnimPushIn = AnimationUtils.loadAnimation(getActivity(), R.anim.push_in);
        this.mAnimPushOut = AnimationUtils.loadAnimation(getActivity(), R.anim.push_out);
        this.mBpm.setText("--");
        updateCurrentSetTimeView();
        updateCountdownViews(false);
        return v;
    }

    @Override // android.support.v4.app.Fragment
    public void onResume() {
        super.onResume();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toggleCounter() {
        if (!((FragmentSportActivity) getActivity()).getTrainingManager().isCountdownRunning()) {
            ((FragmentSportActivity) getActivity()).getTrainingManager().startCountDown(this.currentTime);
            updateCountdownViews(true);
        } else {
            ((FragmentSportActivity) getActivity()).getTrainingManager().stopCountDown();
            updateCountdownViews(true);
        }
    }

    private void updateCountdownViews(boolean animate) {
        if (((FragmentSportActivity) getActivity()).getTrainingManager() != null) {
            this.mButtonsLayout.setVisibility(((FragmentSportActivity) getActivity()).getTrainingManager().isCountdownRunning() ? 8 : 0);
            this.mBpm.setVisibility(((FragmentSportActivity) getActivity()).getTrainingManager().isCountdownRunning() ? 0 : 8);
            if (animate) {
                this.mButtonsLayout.startAnimation(((FragmentSportActivity) getActivity()).getTrainingManager().isCountdownRunning() ? this.mAnimPushOut : this.mAnimPushIn);
                this.mBpm.startAnimation(((FragmentSportActivity) getActivity()).getTrainingManager().isCountdownRunning() ? this.mAnimPushIn : this.mAnimPushOut);
            }
            this.mStartStop.setText(((FragmentSportActivity) getActivity()).getTrainingManager().isCountdownRunning() ? R.string.stop_label : R.string.start_label);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateCurrentSetTimeView() {
        long hours = (this.currentTime / 1000) / 3600;
        long minutes = ((this.currentTime / 1000) % 3600) / 60;
        long seconds = (this.currentTime / 1000) % 60;
        DecimalFormat fmt = new DecimalFormat("00");
        StringBuilder s = new StringBuilder();
        s.append(hours).append(':').append(fmt.format(minutes)).append(':').append(fmt.format(seconds));
        this.mCountdownText.setText(s.toString());
        if (this.currentTime == 0) {
            updateCountdownViews(false);
        }
    }

    private boolean isPointInsideView(float x, float y, View view) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        int viewX = location[0];
        int viewY = location[1];
        return x > ((float) viewX) && x < ((float) (view.getWidth() + viewX)) && y > ((float) viewY) && y < ((float) (view.getHeight() + viewY));
    }

    @Override // android.view.View.OnTouchListener
    public boolean onTouch(View v, MotionEvent event) {
        if (v.equals(this.mBtnMinus)) {
            this.direction = -1;
        } else {
            if (v.equals(this.mBtnPlus)) {
                this.direction = 1;
            }
            return false;
        }
        if (event.getAction() == 0) {
            this.increaser = new Increaser();
            this.increaser.start();
        } else if (event.getAction() == 3 || event.getAction() == 1 || (event.getAction() == 2 && !isPointInsideView(event.getRawX(), event.getRawY(), v))) {
            if (this.increaser != null) {
                this.increaser.doStop();
            }
            this.increaser = null;
        }
        return false;
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateBpm(int bpm) {
        if (bpm == 0) {
            this.mBpm.setText("--");
        } else {
            this.mBpm.setText(String.valueOf(bpm));
        }
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateChrono(long milliseconds) {
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateCountDown(long milliseconds) {
        this.currentTime = milliseconds;
        updateCurrentSetTimeView();
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public int getIconResId() {
        return R.drawable.tab_icon_countdown;
    }

    private class Increaser extends Thread {
        private int deltaValue;
        private boolean increaserRunning;
        private int millisInterval;

        private Increaser() {
            this.increaserRunning = true;
            this.deltaValue = 60000;
            this.millisInterval = 400;
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            int updatesWithLastDelta = 0;
            while (this.increaserRunning) {
                CountdownFragment.access$014(CountdownFragment.this, this.deltaValue * CountdownFragment.this.direction);
                if (CountdownFragment.this.currentTime > 35940000) {
                    CountdownFragment.this.currentTime = 0L;
                } else if (CountdownFragment.this.currentTime < 0) {
                    CountdownFragment.this.currentTime = 35940000L;
                }
                updatesWithLastDelta++;
                if (updatesWithLastDelta >= 5 && this.millisInterval > 50) {
                    updatesWithLastDelta = 0;
                    this.millisInterval /= 2;
                }
                CountdownFragment.this.getActivity().runOnUiThread(new Runnable() { // from class: it.imwatch.sport.fragments.CountdownFragment.Increaser.1
                    @Override // java.lang.Runnable
                    public void run() {
                        CountdownFragment.this.updateCurrentSetTimeView();
                    }
                });
                try {
                    sleep(this.millisInterval);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }

        public void doStop() {
            this.increaserRunning = false;
        }
    }
}
