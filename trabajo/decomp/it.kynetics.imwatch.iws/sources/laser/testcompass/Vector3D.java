package laser.testcompass;

import java.util.Arrays;

/* loaded from: classes.dex */
public class Vector3D {
    public double X;
    public double Y;
    public double Z;

    public Vector3D() {
        this.X = 0.0d;
        this.Y = 0.0d;
        this.Z = 0.0d;
    }

    public Vector3D(double d, double d2, double d3) {
        this.X = d;
        this.Y = d2;
        this.Z = d3;
    }

    public Vector3D add(Vector3D vector3D) {
        this.X += vector3D.X;
        this.Y += vector3D.Y;
        this.Z += vector3D.Z;
        return this;
    }

    public double getMagnitude() {
        return Math.sqrt((this.X * this.X) + (this.Y * this.Y) + (this.Z * this.Z));
    }

    public Vector3D getNormalized() {
        double magnitude = getMagnitude();
        if (magnitude == 0.0d) {
            magnitude = 1.0d;
        }
        return new Vector3D(this.X / magnitude, this.Y / magnitude, this.Z / magnitude);
    }

    public String toString() {
        return Arrays.toString(new double[]{this.X, this.Y, this.Z});
    }
}
