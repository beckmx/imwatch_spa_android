package it.kynetics.imwatch.iws.shutdown.sensor;

import java.util.ArrayList;
import laser.testcompass.Vector3D;

/* loaded from: classes.dex */
public class SamplesPack {
    private static final int NEW_SAMPLES_COUNT = 10;
    private final ArrayList<Vector3D> newSamplesPack = new ArrayList<>(NEW_SAMPLES_COUNT);
    private final Vector3D sum = new Vector3D();
    private final Vector3D squaresSum = new Vector3D();

    public void addSample(Vector3D vector3D) {
        if (this.newSamplesPack.size() >= NEW_SAMPLES_COUNT) {
            throw new IllegalStateException("SamplesPack is already full!");
        }
        this.newSamplesPack.add(vector3D);
        this.sum.add(vector3D);
        this.squaresSum.add(new Vector3D(vector3D.X * vector3D.X, vector3D.Y * vector3D.Y, vector3D.Z * vector3D.Z));
    }

    public Vector3D getSquaresSum() {
        return this.squaresSum;
    }

    public Vector3D getSum() {
        return this.sum;
    }

    public boolean isComplete() {
        return this.newSamplesPack.size() == NEW_SAMPLES_COUNT;
    }

    public int requiredSamples() {
        return NEW_SAMPLES_COUNT;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder("Samples pack: ");
        sb.append(" samples #: ").append(this.newSamplesPack.size());
        sb.append(", sum: ").append(this.sum.toString());
        sb.append(", squares sum: ").append(this.squaresSum.toString());
        return sb.toString();
    }
}
