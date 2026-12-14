package it.imwatch.sport.activities;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.PowerManager;
import android.os.SystemClock;
import android.support.v4.app.Fragment;
import android.support.v4.app.FragmentActivity;
import android.support.v4.view.PagerAdapter;
import android.support.v4.view.ViewPager;
import android.util.Log;
import android.view.KeyEvent;
import android.widget.ImageView;
import com.viewpagerindicator.IconPagerAdapter;
import com.viewpagerindicator.TabPageIndicator;
import it.imwatch.common.Configuration;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.R;
import it.imwatch.sport.bluetooth.spp.SppManager;
import it.imwatch.sport.fragments.ChartFragment;
import it.imwatch.sport.fragments.ChronometerFragment;
import it.imwatch.sport.fragments.CountdownFragment;
import it.imwatch.sport.fragments.FragmentPagerAdapter;
import it.imwatch.sport.fragments.GeneralFragment;
import it.imwatch.sport.fragments.SettingsFragment;
import it.imwatch.sport.training.TrainingManager;
import it.imwatch.sport.util.SppService;
import it.imwatch.sport.util.Wrapper;
import java.sql.Date;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.TimeZone;

/* loaded from: classes.dex */
public class FragmentSportActivity extends FragmentActivity {
    private static final int BEEP_SOUND = 2131034112;
    private static final int END_TRAINING_DIALOG_ID = 0;
    private static final int INTERVAL_HEART_MAX_ALARM = 10000;
    private static final int VISUAL_ALARM_REPEAT_COUNT = 3;
    private static final int VISUAL_ALARM_SLEEP_MILLIS = 400;
    private PowerManager.WakeLock alarmWakeLock;
    private IconPagerAdapter fragmentAdapter;
    private ArrayList<Fragment> fragments;
    private ImageView mAlarmView;
    private int mBpmMaxValue;
    private int mBpmMinValue;
    TrainingManager mTrainingManager;
    private Wrapper mWrapper;
    private ViewPager pager;
    private TabPageIndicator pagerindicator;
    private SppManager sppManager;
    private SppService.LocalBinder spp_service;
    private Handler updateHandler;
    private PowerManager.WakeLock wl;
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final String TAG = FragmentSportActivity.class.getSimpleName();
    private long actualInterval = SystemClock.elapsedRealtime();
    private boolean bound = false;
    private ServiceConnection mConnection = new ServiceConnection() { // from class: it.imwatch.sport.activities.FragmentSportActivity.4
        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName className, IBinder service) {
            FragmentSportActivity.this.bound = true;
            if (FragmentSportActivity.DEBUG) {
                Log.i(FragmentSportActivity.TAG, "Service connected");
            }
            FragmentSportActivity.this.spp_service = (SppService.LocalBinder) service;
            FragmentSportActivity.this.spp_service.setActivityHandler(FragmentSportActivity.this.updateHandler);
            FragmentSportActivity.this.mWrapper = FragmentSportActivity.this.spp_service.getWrapper();
            FragmentSportActivity.this.mTrainingManager = FragmentSportActivity.this.spp_service.getTrainingManager();
            if (FragmentSportActivity.this.mTrainingManager.isChronoRunning() || FragmentSportActivity.this.mTrainingManager.isCountdownRunning()) {
                if (FragmentSportActivity.DEBUG) {
                    Log.i(FragmentSportActivity.TAG, "I'm still training my self. No need to reset!");
                    return;
                }
                return;
            }
            FragmentSportActivity.this.mTrainingManager.reset();
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName arg0) {
            FragmentSportActivity.this.bound = false;
        }
    };

    private enum ALARM_TYPE {
        COUNTDOWN,
        HR_LIMIT
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.fragment_activity);
        PowerManager pm = (PowerManager) getSystemService("power");
        this.wl = pm.newWakeLock(6, TAG);
        this.alarmWakeLock = pm.newWakeLock(268435466, TAG + "a");
        this.mAlarmView = (ImageView) findViewById(R.id.alarmView);
        this.pager = (ViewPager) findViewById(R.id.pager);
        this.fragments = new ArrayList<>(3);
        this.updateHandler = new Handler() { // from class: it.imwatch.sport.activities.FragmentSportActivity.1
            @Override // android.os.Handler
            public void handleMessage(Message msg) {
                switch (msg.what) {
                    case 0:
                        FragmentSportActivity.this.updateFragmentBpm(msg.arg1);
                        break;
                    case 1:
                        FragmentSportActivity.this.updateChrono();
                        break;
                    case 2:
                        FragmentSportActivity.this.updateCountdown(msg.arg1);
                        break;
                    case 3:
                        FragmentSportActivity.this.playAlarmSound(ALARM_TYPE.COUNTDOWN);
                        break;
                }
            }
        };
        CountdownFragment countdown = new CountdownFragment();
        this.fragments.add(countdown);
        ChronometerFragment temp = new ChronometerFragment();
        this.fragments.add(temp);
        ChartFragment chart = new ChartFragment();
        this.fragments.add(chart);
        SettingsFragment settings = new SettingsFragment();
        this.fragments.add(settings);
        this.fragmentAdapter = new FragmentPagerAdapter(getSupportFragmentManager(), this.fragments, R.drawable.stopwatch);
        this.pager.setAdapter((PagerAdapter) this.fragmentAdapter);
        this.pager.setCurrentItem(1);
        this.pagerindicator = (TabPageIndicator) findViewById(R.id.indicator);
        this.pagerindicator.setViewPager(this.pager, this.pager.getCurrentItem());
        this.mBpmMaxValue = getResources().getInteger(R.integer.bpm_max_beep);
        this.mBpmMinValue = getResources().getInteger(R.integer.bpm_min_beep);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void playAlarmSound(ALARM_TYPE type) {
        AudioManager am = (AudioManager) getSystemService("audio");
        switch (am.getRingerMode()) {
            case 2:
                MediaPlayer mp = MediaPlayer.create(this, R.raw.hr_beep);
                switch (type) {
                    case COUNTDOWN:
                        mp.start();
                        break;
                    case HR_LIMIT:
                        if (this.actualInterval == 0) {
                            this.actualInterval = SystemClock.elapsedRealtime();
                        }
                        if (SystemClock.elapsedRealtime() - this.actualInterval > Configuration.NOTIFICATION_WAKE_LOCK_TIMEOUT_MILLIS) {
                            startVisualAlarm();
                            mp.start();
                            this.actualInterval = 0L;
                            break;
                        }
                        break;
                    default:
                        if (DEBUG) {
                            Log.w(TAG, "Invalid alarm sound");
                            break;
                        }
                        break;
                }
            default:
                if (DEBUG) {
                    Log.i(TAG, "Silent mode. No need to play sound");
                    break;
                }
                break;
        }
    }

    private void startVisualAlarm() {
        Thread t = new Thread() { // from class: it.imwatch.sport.activities.FragmentSportActivity.2
            @Override // java.lang.Thread, java.lang.Runnable
            public void run() {
                if (!FragmentSportActivity.this.alarmWakeLock.isHeld()) {
                    FragmentSportActivity.this.alarmWakeLock.acquire();
                }
                for (int i = 0; i < 3; i++) {
                    FragmentSportActivity.this.runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.FragmentSportActivity.2.1
                        @Override // java.lang.Runnable
                        public void run() {
                            FragmentSportActivity.this.mAlarmView.setVisibility(0);
                        }
                    });
                    try {
                        sleep(400L);
                    } catch (InterruptedException e) {
                    }
                    FragmentSportActivity.this.runOnUiThread(new Runnable() { // from class: it.imwatch.sport.activities.FragmentSportActivity.2.2
                        @Override // java.lang.Runnable
                        public void run() {
                            FragmentSportActivity.this.mAlarmView.setVisibility(8);
                        }
                    });
                    try {
                        sleep(400L);
                    } catch (InterruptedException e2) {
                    }
                }
                if (FragmentSportActivity.this.alarmWakeLock.isHeld()) {
                    FragmentSportActivity.this.alarmWakeLock.release();
                }
            }
        };
        t.start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateFragmentBpm(int bpm) {
        this.mTrainingManager.addBpmValue(bpm);
        Iterator i$ = this.fragments.iterator();
        while (i$.hasNext()) {
            GeneralFragment fragment = (GeneralFragment) i$.next();
            fragment.updateBpm(bpm);
        }
        if (bpm <= this.mBpmMinValue || bpm >= this.mBpmMaxValue) {
            if (DEBUG) {
                Log.w(TAG, "Limit reached! From:" + this.mBpmMinValue + " To:" + this.mBpmMaxValue);
            }
            playAlarmSound(ALARM_TYPE.HR_LIMIT);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateChrono() {
        Iterator i$ = this.fragments.iterator();
        while (i$.hasNext()) {
            GeneralFragment fragment = (GeneralFragment) i$.next();
            fragment.updateChrono(this.mTrainingManager.getElapsedTime());
        }
    }

    protected void updateCountdown(long remainingMillis) {
        Iterator i$ = this.fragments.iterator();
        while (i$.hasNext()) {
            GeneralFragment fragment = (GeneralFragment) i$.next();
            fragment.updateCountDown(remainingMillis);
        }
    }

    public void changeChronometerState() {
        if (this.mTrainingManager.isChronoRunning()) {
            pauseTraining();
        } else {
            startTraining();
        }
    }

    private void pauseTraining() {
        this.mTrainingManager.pause();
    }

    public boolean isChronoRunning() {
        return this.mTrainingManager != null && this.mTrainingManager.isChronoRunning();
    }

    public long getElapsedTime() {
        if (this.mTrainingManager != null) {
            return this.mTrainingManager.getElapsedTime();
        }
        return 0L;
    }

    public void startTraining() {
        this.mTrainingManager.start();
        if (DEBUG) {
            Log.i(TAG, "Chronometer started");
        }
        Thread t = new Thread(new Runnable() { // from class: it.imwatch.sport.activities.FragmentSportActivity.3
            @Override // java.lang.Runnable
            public void run() {
                while (FragmentSportActivity.this.mTrainingManager.isChronoRunning()) {
                    FragmentSportActivity.this.updateHandler.sendEmptyMessage(1);
                    try {
                        Thread.sleep(1000L);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }
                Log.e(FragmentSportActivity.TAG, "Thread stopped");
            }
        });
        t.start();
    }

    public void resetTraining() {
        this.mTrainingManager.reset();
        if (DEBUG) {
            Log.i(TAG, "Chronometer stopped");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void stopTraining() {
        this.mTrainingManager.stop();
        DateFormat formatter = new SimpleDateFormat("H:mm:ss:SSS");
        formatter.setTimeZone(TimeZone.getTimeZone("GMT"));
        String text = "Recorded laps: " + this.mTrainingManager.getLapCount();
        for (int i = 0; i < this.mTrainingManager.getLapCount(); i++) {
            Date date = new Date(this.mTrainingManager.getLaps().get(i).longValue());
            text = text + "\n" + i + ") " + formatter.format((java.util.Date) date) + " AVG: " + this.mTrainingManager.getAverageBpmForLap(i) + " MAX: " + this.mTrainingManager.getMaxBpmForLap(i);
        }
        Log.d(TAG, text);
        Intent intent = new Intent(this, (Class<?>) LapActivity.class);
        startActivity(intent);
        finish();
    }

    public long markLap() {
        long lapDuration = this.mTrainingManager.markLap();
        return lapDuration;
    }

    public int getCompletedLaps() {
        return this.mTrainingManager.getLapCount();
    }

    public void setMinMaxValue(int min, int max) {
        this.mBpmMinValue = min;
        this.mBpmMaxValue = max;
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    public void onResume() {
        super.onResume();
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    public void onStart() {
        if (!this.wl.isHeld()) {
            this.wl.acquire();
        }
        if (!this.bound) {
            Intent intent = new Intent(this, (Class<?>) SppService.class);
            bindService(intent, this.mConnection, 1);
        }
        super.onStart();
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    protected void onStop() {
        if (this.wl.isHeld()) {
            this.wl.release();
        }
        super.onStop();
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    protected void onDestroy() {
        if (Wrapper.isConnected) {
            this.mWrapper.stopReadingThread();
            this.mWrapper.disconnectDevice();
        }
        unbindService(this.mConnection);
        super.onDestroy();
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity, android.view.KeyEvent.Callback
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode != 4 && keyCode != 3) {
            return super.onKeyDown(keyCode, event);
        }
        showDialog(0);
        return true;
    }

    @Override // android.app.Activity
    protected Dialog onCreateDialog(int id) {
        if (id != 0) {
            return super.onCreateDialog(id);
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("");
        builder.setMessage(R.string.dialog_stop_text);
        builder.setPositiveButton(R.string.dialog_stop_button, new DialogInterface.OnClickListener() { // from class: it.imwatch.sport.activities.FragmentSportActivity.5
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialog, int which) {
                FragmentSportActivity.this.stopTraining();
            }
        });
        builder.setNegativeButton(R.string.dialog_continue_button, new DialogInterface.OnClickListener() { // from class: it.imwatch.sport.activities.FragmentSportActivity.6
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialog, int which) {
                FragmentSportActivity.this.dismissDialog(0);
            }
        });
        return builder.create();
    }

    public TrainingManager getTrainingManager() {
        return this.mTrainingManager;
    }
}
