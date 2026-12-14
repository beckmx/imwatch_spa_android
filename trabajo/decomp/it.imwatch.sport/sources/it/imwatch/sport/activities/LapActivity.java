package it.imwatch.sport.activities;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.R;
import it.imwatch.sport.training.LapManager;
import it.imwatch.sport.training.TrainingManager;
import it.imwatch.sport.util.Lap;
import it.imwatch.sport.util.LapListAdapter;
import it.imwatch.sport.util.SppService;

/* loaded from: classes.dex */
public class LapActivity extends Activity {
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final String TAG = LapActivity.class.getSimpleName();
    private TextView mBpmAvg;
    private TextView mBpmMax;
    private ListView mLapList;
    private TextView mTotTime;
    TrainingManager mTrainingManager;
    private SppService.LocalBinder spp_service;
    private boolean bound = false;
    private int mSelectedLap = -1;
    private ServiceConnection mConnection = new ServiceConnection() { // from class: it.imwatch.sport.activities.LapActivity.3
        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName className, IBinder service) {
            LapActivity.this.bound = true;
            if (LapActivity.DEBUG) {
                Log.i(LapActivity.TAG, "Service connected");
            }
            LapActivity.this.spp_service = (SppService.LocalBinder) service;
            LapActivity.this.mTrainingManager = LapActivity.this.spp_service.getTrainingManager();
            LapActivity.this.refreshActivity();
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName arg0) {
            LapActivity.this.bound = false;
        }
    };

    @Override // android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.lap_activity);
        this.mBpmMax = (TextView) findViewById(R.id.bpmMax);
        this.mBpmAvg = (TextView) findViewById(R.id.bpmAvg);
        this.mTotTime = (TextView) findViewById(R.id.totTime);
        this.mLapList = (ListView) findViewById(R.id.lapList);
        ((RelativeLayout) findViewById(R.id.relativeLayout1)).setOnClickListener(new View.OnClickListener() { // from class: it.imwatch.sport.activities.LapActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                if (LapActivity.this.mSelectedLap != -1) {
                    ((Lap) LapActivity.this.mLapList.getAdapter().getItem(LapActivity.this.mSelectedLap)).setSelected(false);
                    ((LapListAdapter) LapActivity.this.mLapList.getAdapter()).notifyDataSetChanged();
                    LapActivity.this.mSelectedLap = -1;
                    LapActivity.this.displayLapStats();
                }
            }
        });
    }

    @Override // android.app.Activity
    public void onStart() {
        if (this.bound) {
            unbindService(this.mConnection);
        }
        Intent intent = new Intent(this, (Class<?>) SppService.class);
        bindService(intent, this.mConnection, 1);
        super.onStart();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        unbindService(this.mConnection);
        super.onDestroy();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshActivity() {
        this.mTotTime.setText(LapManager.formatTime(this.mTrainingManager.getElapsedTime()));
        this.mSelectedLap = -1;
        displayLapStats();
        Lap[] listLaps = new Lap[this.mTrainingManager.getLaps().size()];
        for (int i = 0; i < this.mTrainingManager.getLaps().size(); i++) {
            Lap l = new Lap(this.mTrainingManager.getMaxBpmForLap(i), this.mTrainingManager.getAverageBpmForLap(i), this.mTrainingManager.getLaps().get(i).longValue());
            listLaps[i] = l;
        }
        LapListAdapter adapter = new LapListAdapter(this, listLaps);
        this.mLapList.setAdapter((ListAdapter) adapter);
        this.mLapList.setOnItemClickListener(new AdapterView.OnItemClickListener() { // from class: it.imwatch.sport.activities.LapActivity.2
            @Override // android.widget.AdapterView.OnItemClickListener
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Lap currentLap = (Lap) LapActivity.this.mLapList.getAdapter().getItem(position);
                if (position == LapActivity.this.mSelectedLap) {
                    LapActivity.this.mSelectedLap = -1;
                    currentLap.setSelected(false);
                } else {
                    if (LapActivity.this.mSelectedLap != -1) {
                        ((Lap) LapActivity.this.mLapList.getAdapter().getItem(LapActivity.this.mSelectedLap)).setSelected(false);
                    }
                    LapActivity.this.mSelectedLap = position;
                    currentLap.setSelected(true);
                }
                ((LapListAdapter) LapActivity.this.mLapList.getAdapter()).notifyDataSetChanged();
                LapActivity.this.displayLapStats();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void displayLapStats() {
        int maxBpm;
        int avgBpm;
        if (this.mSelectedLap == -1) {
            maxBpm = this.mTrainingManager.getMaxBpm();
            avgBpm = this.mTrainingManager.getAverageBpm();
        } else {
            Lap selectedLap = (Lap) this.mLapList.getAdapter().getItem(this.mSelectedLap);
            maxBpm = selectedLap.getBpmMax();
            avgBpm = selectedLap.getBpmAvg();
        }
        if (maxBpm == -1) {
            this.mBpmMax.setText(new StringBuilder().append("--"));
        } else {
            this.mBpmMax.setText(String.valueOf(maxBpm));
        }
        if (avgBpm == -1) {
            this.mBpmAvg.setText(new StringBuilder().append("--"));
        } else {
            this.mBpmAvg.setText(String.valueOf(avgBpm));
        }
    }
}
