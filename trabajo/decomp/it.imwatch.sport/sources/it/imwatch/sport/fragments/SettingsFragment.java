package it.imwatch.sport.fragments;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.support.v4.app.Fragment;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.R;
import it.imwatch.sport.activities.FragmentSportActivity;

/* loaded from: classes.dex */
public class SettingsFragment extends Fragment implements GeneralFragment, View.OnTouchListener {
    private static final int DIRECTION_DOWN = -1;
    private static final int DIRECTION_UP = 1;
    private static final String MAX_HR_KEY = "MAX_HR_KEY";
    public static final int MAX_MILLIS = 300;
    private static final String MIN_HR_KEY = "MIN_HR_KEY";
    public static final int MIN_MILLIS = 0;
    private int bpmValue = 0;
    private int direction;
    private Increaser increaser;
    private RadioGroup mBpmGroup;
    private RadioButton mBpmMax;
    private int mBpmMaxValue;
    private RadioButton mBpmMin;
    private int mBpmMinValue;
    private ImageButton mBtnMinus;
    private ImageButton mBtnPlus;
    private static String TAG = SettingsFragment.class.getSimpleName();
    private static boolean DEBUG = DebugHelper.isDebug();

    static /* synthetic */ int access$112(SettingsFragment x0, int x1) {
        int i = x0.bpmValue + x1;
        x0.bpmValue = i;
        return i;
    }

    @Override // android.support.v4.app.Fragment
    public void onAttach(Activity activity) {
        super.onAttach(activity);
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity.getApplicationContext());
        int max = prefs.getInt(MAX_HR_KEY, -1);
        int min = prefs.getInt(MIN_HR_KEY, -1);
        if (max == -1 || min == -1) {
            this.mBpmMaxValue = getResources().getInteger(R.integer.bpm_max_beep);
            this.mBpmMinValue = getResources().getInteger(R.integer.bpm_min_beep);
        } else {
            this.mBpmMaxValue = max;
            this.mBpmMinValue = min;
        }
    }

    @Override // android.support.v4.app.Fragment
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.settings_fragment, container, false);
        this.mBtnPlus = (ImageButton) v.findViewById(R.id.btnPlus);
        this.mBtnMinus = (ImageButton) v.findViewById(R.id.btnMinus);
        this.mBtnMinus.setOnTouchListener(this);
        this.mBtnPlus.setOnTouchListener(this);
        this.mBpmGroup = (RadioGroup) v.findViewById(R.id.bpmRadioGroup);
        this.mBpmMax = (RadioButton) v.findViewById(R.id.bpmMaxBeep);
        this.mBpmMin = (RadioButton) v.findViewById(R.id.bpmMinBeep);
        this.mBpmMax.setText(new StringBuilder().append(this.mBpmMaxValue));
        this.mBpmMin.setText(new StringBuilder().append(this.mBpmMinValue));
        if (this.mBpmMax.isChecked()) {
            this.bpmValue = this.mBpmMaxValue;
        } else if (this.mBpmMin.isChecked()) {
            this.bpmValue = this.mBpmMinValue;
        } else if (DEBUG) {
            Log.d(TAG, "No button is selected");
        }
        this.mBpmGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() { // from class: it.imwatch.sport.fragments.SettingsFragment.1
            @Override // android.widget.RadioGroup.OnCheckedChangeListener
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                switch (checkedId) {
                    case R.id.bpmMaxBeep /* 2131099689 */:
                        String currentBpm = SettingsFragment.this.mBpmMax.getText().toString();
                        SettingsFragment.this.bpmValue = Integer.parseInt(currentBpm);
                        break;
                    case R.id.bpmMinBeep /* 2131099690 */:
                        String currentBpm2 = SettingsFragment.this.mBpmMin.getText().toString();
                        SettingsFragment.this.bpmValue = Integer.parseInt(currentBpm2);
                        break;
                }
            }
        });
        return v;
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
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateChrono(long milliseconds) {
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public void updateCountDown(long milliseconds) {
    }

    @Override // it.imwatch.sport.fragments.GeneralFragment
    public int getIconResId() {
        return R.drawable.tab_icon_settings;
    }

    private boolean isPointInsideView(float x, float y, View view) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        int viewX = location[0];
        int viewY = location[1];
        return x > ((float) viewX) && x < ((float) (view.getWidth() + viewX)) && y > ((float) viewY) && y < ((float) (view.getHeight() + viewY));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateCurrentRadioButton() {
        StringBuilder s = new StringBuilder();
        s.append(this.bpmValue);
        if (this.mBpmMax.isChecked()) {
            this.mBpmMaxValue = this.bpmValue;
            this.mBpmMax.setText(s.toString());
        } else if (this.mBpmMin.isChecked()) {
            this.mBpmMinValue = this.bpmValue;
            this.mBpmMin.setText(s.toString());
        } else if (DEBUG) {
            Log.d(TAG, "No button is selected");
        }
        FragmentSportActivity activity = (FragmentSportActivity) getActivity();
        activity.setMinMaxValue(this.mBpmMinValue, this.mBpmMaxValue);
    }

    public int getMaxValue() {
        return this.mBpmMaxValue;
    }

    public int getMinValue() {
        return this.mBpmMinValue;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void saveCurrentValues() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getView().getContext());
        SharedPreferences.Editor edit = prefs.edit();
        edit.putInt(MAX_HR_KEY, this.mBpmMaxValue);
        edit.putInt(MIN_HR_KEY, this.mBpmMinValue);
        edit.commit();
    }

    private class Increaser extends Thread {
        private int deltaValue;
        private boolean increaserRunning;
        private int millisInterval;

        private Increaser() {
            this.increaserRunning = true;
            this.deltaValue = 1;
            this.millisInterval = 400;
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            int updatesWithLastDelta = 0;
            while (this.increaserRunning) {
                SettingsFragment.access$112(SettingsFragment.this, this.deltaValue * SettingsFragment.this.direction);
                if (SettingsFragment.this.bpmValue >= 300) {
                    SettingsFragment.this.bpmValue = SettingsFragment.MAX_MILLIS;
                } else if (SettingsFragment.this.bpmValue <= 0) {
                    SettingsFragment.this.bpmValue = 0;
                } else if (SettingsFragment.this.bpmValue >= SettingsFragment.this.mBpmMinValue || !SettingsFragment.this.mBpmMax.isChecked()) {
                    if (SettingsFragment.this.bpmValue > SettingsFragment.this.mBpmMaxValue && SettingsFragment.this.mBpmMin.isChecked()) {
                        SettingsFragment.this.bpmValue = SettingsFragment.this.mBpmMaxValue;
                    }
                } else {
                    SettingsFragment.this.bpmValue = SettingsFragment.this.mBpmMinValue;
                }
                updatesWithLastDelta++;
                if (updatesWithLastDelta >= 5 && this.millisInterval > 50) {
                    updatesWithLastDelta = 0;
                    this.millisInterval /= 2;
                }
                SettingsFragment.this.getActivity().runOnUiThread(new Runnable() { // from class: it.imwatch.sport.fragments.SettingsFragment.Increaser.1
                    @Override // java.lang.Runnable
                    public void run() {
                        SettingsFragment.this.updateCurrentRadioButton();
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
            SettingsFragment.this.saveCurrentValues();
        }
    }
}
