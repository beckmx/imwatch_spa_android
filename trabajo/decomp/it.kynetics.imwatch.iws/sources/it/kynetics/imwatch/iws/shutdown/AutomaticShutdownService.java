package it.kynetics.imwatch.iws.shutdown;

import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;
import it.kynetics.imwatch.iws.shutdown.sensor.AccelerometerSamplesPackTaker;
import it.kynetics.imwatch.iws.shutdown.sensor.SamplesPack;
import it.kynetics.imwatch.iws.shutdown.sensor.Sensor;
import it.kynetics.imwatch.iws.shutdown.sensor.Vector3DStandardDeviation;
import java.text.DecimalFormat;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.locks.ReentrantLock;
import laser.testcompass.Vector3D;
import net.sourceforge.cardme.util.VCardUtils;

/* loaded from: classes.dex */
public class AutomaticShutdownService extends Service {
    static final String CHOICE_ID_EXTRA = "choice_id";
    private static final String EXTRA_PLUGGED = "plugged";
    static final String RESTART_COUNTING = "restart_counting";
    private static final double THRESHOLD = 0.07d;
    ScreenOnBroadcastReceiver mScreenOnReceiver;
    private PowerManager pm;
    private Vector3DStandardDeviation standardDeviation;
    private PowerManager.WakeLock startServicewl;
    private PowerManager.WakeLock startShutdownWl;
    private static final Sensor sensor = Sensor.getInstance();
    private static final String TAG = AutomaticShutdownService.class.getSimpleName();
    private ShutdownChoice previousChoice = ShutdownChoice.NEVER;
    private ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final ReentrantLock lock = new ReentrantLock();

    private class RunNewSamplesPackTask implements Runnable {
        private RunNewSamplesPackTask() {
        }

        @Override // java.lang.Runnable
        public void run() {
            PowerManager.WakeLock newWakeLock = AutomaticShutdownService.this.pm.newWakeLock(1, AutomaticShutdownService.TAG + "-SamplesTask");
            AutomaticShutdownService.this.lock.lock();
            newWakeLock.acquire();
            try {
                Log.d(AutomaticShutdownService.TAG, "Starting samples acquisition");
                Future submit = AutomaticShutdownService.this.executorService.submit(new AccelerometerSamplesPackTaker());
                try {
                    try {
                        AutomaticShutdownService.this.standardDeviation.addPack((SamplesPack) submit.get());
                        if (AutomaticShutdownService.this.standardDeviation.isValid()) {
                            Log.d(AutomaticShutdownService.TAG, "Standard deviation is valid");
                            DecimalFormat decimalFormat = new DecimalFormat("#.###");
                            Vector3D standardDeviation = AutomaticShutdownService.this.standardDeviation.getStandardDeviation();
                            StringBuilder sb = new StringBuilder("Standard deviation:");
                            sb.append(VCardUtils.LF).append("X = ").append(decimalFormat.format(standardDeviation.X));
                            sb.append(VCardUtils.LF).append("Y = ").append(decimalFormat.format(standardDeviation.Y));
                            sb.append(VCardUtils.LF).append("Z = ").append(decimalFormat.format(standardDeviation.Z));
                            Log.d(AutomaticShutdownService.TAG, sb.toString());
                            if (standardDeviation.X <= AutomaticShutdownService.THRESHOLD && standardDeviation.Y <= AutomaticShutdownService.THRESHOLD && standardDeviation.Z <= AutomaticShutdownService.THRESHOLD) {
                                Log.i(AutomaticShutdownService.TAG, "I'm lying idle, shutdown!");
                                Intent intent = new Intent("it.kynetics.imwatch.action.SHUTDOWN");
                                AutomaticShutdownService.this.startShutdownWl = AutomaticShutdownService.this.pm.newWakeLock(1, AutomaticShutdownService.TAG + "-StartShutdown");
                                AutomaticShutdownService.this.startShutdownWl.setReferenceCounted(false);
                                AutomaticShutdownService.this.startShutdownWl.acquire(5000L);
                                AutomaticShutdownService.this.startService(intent);
                            }
                        }
                    } catch (InterruptedException e) {
                        Log.w(AutomaticShutdownService.TAG, "Samples acquisition interrupted");
                        submit.cancel(true);
                    }
                } catch (ExecutionException e2) {
                    Log.w(AutomaticShutdownService.TAG, "Samples acquisition failed", e2);
                }
            } finally {
                newWakeLock.release();
                AutomaticShutdownService.this.lock.unlock();
            }
        }
    }

    private boolean isCharging() {
        int intExtra = registerReceiver(null, new IntentFilter("android.intent.action.BATTERY_CHANGED")).getIntExtra(EXTRA_PLUGGED, -1);
        return (intExtra == 1) || (intExtra == 2);
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override // android.app.Service
    public void onCreate() {
        Log.d(TAG, "onCreate");
        super.onCreate();
        this.pm = (PowerManager) getSystemService("power");
        this.startServicewl = this.pm.newWakeLock(1, TAG);
        this.startServicewl.setReferenceCounted(false);
        if (!sensor.isOpen() && sensor.init() != 0) {
            Log.d(TAG, "Failed to init sensors");
        }
        IntentFilter intentFilter = new IntentFilter("android.intent.action.SCREEN_ON");
        intentFilter.addAction("android.intent.action.SCREEN_OFF");
        this.mScreenOnReceiver = new ScreenOnBroadcastReceiver(this);
        registerReceiver(this.mScreenOnReceiver, intentFilter);
    }

    @Override // android.app.Service
    public void onDestroy() {
        if (sensor.isOpen()) {
            sensor.close();
        }
        if (this.startShutdownWl != null && this.startShutdownWl.isHeld()) {
            this.startShutdownWl.release();
        }
        super.onDestroy();
    }

    @Override // android.app.Service
    public void onStart(Intent intent, int i) {
        this.lock.lock();
        this.startServicewl.acquire();
        try {
            super.onStart(intent, i);
            if (intent != null && intent.hasExtra(CHOICE_ID_EXTRA)) {
                Log.d("ZZZ", "Action: " + intent.getAction());
                ShutdownChoice choice = ShutdownChoice.getChoice(intent.getIntExtra(CHOICE_ID_EXTRA, 0));
                if (choice == ShutdownChoice.NEVER) {
                    this.standardDeviation = null;
                    this.previousChoice = choice;
                    Log.i(TAG, "Automatic shutdown check stopped");
                } else {
                    if (choice != this.previousChoice) {
                        this.standardDeviation = new Vector3DStandardDeviation(choice.getTries());
                        this.previousChoice = choice;
                        Log.i(TAG, "New automatic shutdown check started");
                    }
                    if (!isCharging()) {
                        new Thread(new RunNewSamplesPackTask()).start();
                    }
                }
            }
        } finally {
            this.startServicewl.release();
            this.lock.unlock();
        }
    }

    public void resetStandardDeviation() {
        if (this.previousChoice != ShutdownChoice.NEVER) {
            this.standardDeviation = new Vector3DStandardDeviation(this.previousChoice.getTries());
        }
    }
}
