package laser.testcompass;

/* loaded from: classes.dex */
public class I2cNativeLib {
    static {
        System.loadLibrary("i2c-jni");
    }

    public native void closeBus();

    public native Vector3D getAccel();

    public native Vector3D getAttitude();

    public native Vector3D getRawAccel();

    public native Vector3D getRawMagnet();

    public native int getVector3d(int i, Vector3D vector3D);

    public native boolean isAccelCalibrated();

    public native boolean isAccelCalibrating();

    public native boolean isMagnetCalibrated();

    public native boolean isMagnetCalibrating();

    public native boolean isOpen();

    public native int openBus(int i);

    public native boolean readAccel();

    public native boolean readMagnet();

    public native void startAccelCalibration();

    public native void startMagnetCalibration();

    public native void stopAccelCalibration();

    public native void stopMagnetCalibration();
}
