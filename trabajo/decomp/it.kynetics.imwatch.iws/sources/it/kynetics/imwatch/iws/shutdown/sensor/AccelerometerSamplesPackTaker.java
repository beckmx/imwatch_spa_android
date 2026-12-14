package it.kynetics.imwatch.iws.shutdown.sensor;

import android.util.Log;
import java.util.LinkedList;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import laser.testcompass.Vector3D;

/* loaded from: classes.dex */
public class AccelerometerSamplesPackTaker implements Callable<SamplesPack> {
    private static final int SAMPLES_PERIOD = 100;
    private static final TimeUnit SAMPLES_UNIT = TimeUnit.MILLISECONDS;
    private static final String TAG = "AccelSamplesPackTaker";

    /* JADX WARN: Can't rename method to resolve collision */
    @Override // java.util.concurrent.Callable
    public SamplesPack call() throws Exception {
        ScheduledExecutorService newSingleThreadScheduledExecutor = Executors.newSingleThreadScheduledExecutor();
        LinkedList linkedList = new LinkedList();
        SamplesPack samplesPack = new SamplesPack();
        for (int i = 0; i < samplesPack.requiredSamples(); i++) {
            linkedList.add(newSingleThreadScheduledExecutor.schedule(new AccelerometerSampleTaker(), i * SAMPLES_PERIOD, SAMPLES_UNIT));
        }
        newSingleThreadScheduledExecutor.shutdown();
        while (!linkedList.isEmpty()) {
            samplesPack.addSample((Vector3D) ((ScheduledFuture) linkedList.remove()).get());
        }
        Log.d(TAG, "Acquired new accelerometer samples pack: " + samplesPack.toString());
        return samplesPack;
    }
}
