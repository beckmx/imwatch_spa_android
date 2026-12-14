package it.kynetics.imwatch.iws.shutdown.sensor;

import java.util.Iterator;
import laser.testcompass.Vector3D;

/* loaded from: classes.dex */
public class Vector3DStandardDeviation {
    private final LimitedLinkedList<SamplesPack> mPacksList;
    private final int mRequiredPacks;
    private Vector3D mUpdatedStandardDeviation;

    public Vector3DStandardDeviation(int i) {
        this.mRequiredPacks = i;
        this.mPacksList = new LimitedLinkedList<>(i);
    }

    private double standardDeviation(int i, double d, double d2) {
        double d3 = i;
        return (1.0d / d3) * Math.sqrt((d3 * d2) - (d * d));
    }

    private void updateStandardDeviation() {
        Vector3D vector3D = new Vector3D();
        Vector3D vector3D2 = new Vector3D();
        Iterator it2 = this.mPacksList.iterator();
        while (it2.hasNext()) {
            SamplesPack samplesPack = (SamplesPack) it2.next();
            vector3D.add(samplesPack.getSum());
            vector3D2.add(samplesPack.getSquaresSum());
        }
        int requiredSamples = this.mRequiredPacks * this.mPacksList.element().requiredSamples();
        this.mUpdatedStandardDeviation = new Vector3D(standardDeviation(requiredSamples, vector3D.X, vector3D2.X), standardDeviation(requiredSamples, vector3D.Y, vector3D2.Y), standardDeviation(requiredSamples, vector3D.Z, vector3D2.Z));
    }

    public void addPack(SamplesPack samplesPack) {
        this.mPacksList.add(samplesPack);
        if (isValid()) {
            updateStandardDeviation();
        }
    }

    public Vector3D getStandardDeviation() {
        if (isValid()) {
            return this.mUpdatedStandardDeviation;
        }
        throw new IllegalStateException("Standard deviation is not valid yet, collect more samples packs");
    }

    public boolean isValid() {
        return this.mPacksList.size() == this.mRequiredPacks;
    }
}
