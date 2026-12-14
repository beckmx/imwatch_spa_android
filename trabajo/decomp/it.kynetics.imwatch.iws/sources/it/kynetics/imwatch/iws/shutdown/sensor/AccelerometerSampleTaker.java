package it.kynetics.imwatch.iws.shutdown.sensor;

import java.util.concurrent.Callable;
import laser.testcompass.Vector3D;

/* loaded from: classes.dex */
public class AccelerometerSampleTaker implements Callable<Vector3D> {
    @Override // java.util.concurrent.Callable
    public Vector3D call() throws Exception {
        Sensor sensor = Sensor.getInstance();
        sensor.readAccel();
        return sensor.getAccel();
    }
}
