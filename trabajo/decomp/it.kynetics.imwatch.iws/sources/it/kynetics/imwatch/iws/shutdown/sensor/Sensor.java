package it.kynetics.imwatch.iws.shutdown.sensor;

import java.util.concurrent.locks.ReentrantLock;
import laser.testcompass.I2cNativeLib;
import laser.testcompass.Vector3D;

/* loaded from: classes.dex */
public class Sensor {
    private static final Sensor INSTANCE = new Sensor();
    private static final int VEC_CODE_ACCEL = 1;
    private static final int VEC_CODE_ATTITUDE = 7;
    private static final int VEC_CODE_MAG = 6;
    private static final int VEC_CODE_RAWACCEL = 0;
    private static final int VEC_CODE_RAWMAG = 2;
    private static final int VEC_CODE_RAWMAGMAX = 3;
    private static final int VEC_CODE_RAWMAGMIN = 4;
    private static final int VEC_CODE_RAWMAGREF = 5;
    private static final int VEC_CODE_UNCOMPENSATEDATTITUDE = 8;
    private I2cNativeLib i2c_jni = new I2cNativeLib();
    private final ReentrantLock lock = new ReentrantLock();

    private Sensor() {
    }

    public static Sensor getInstance() {
        return INSTANCE;
    }

    public void close() {
        this.lock.lock();
        try {
            this.i2c_jni.closeBus();
        } finally {
            this.lock.unlock();
        }
    }

    public Vector3D getAccel() {
        this.lock.lock();
        try {
            Vector3D vector3D = new Vector3D();
            this.i2c_jni.getVector3d(1, vector3D);
            return vector3D;
        } finally {
            this.lock.unlock();
        }
    }

    public Vector3D getAccelRaw() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(0, vector3D);
        return vector3D;
    }

    public Vector3D getAttitude() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(VEC_CODE_ATTITUDE, vector3D);
        return vector3D;
    }

    public Vector3D getMag() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(VEC_CODE_MAG, vector3D);
        return vector3D;
    }

    public Vector3D getMagMaxRaw() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(VEC_CODE_RAWMAGMAX, vector3D);
        return vector3D;
    }

    public Vector3D getMagMinRaw() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(4, vector3D);
        return vector3D;
    }

    public Vector3D getMagRaw() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(2, vector3D);
        return vector3D;
    }

    public Vector3D getMagRefRaw() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(VEC_CODE_RAWMAGREF, vector3D);
        return vector3D;
    }

    public Vector3D getUncompensatedAttitude() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(8, vector3D);
        return vector3D;
    }

    public double getUncompensatedYaw() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(8, vector3D);
        return vector3D.Z;
    }

    public double getYaw() {
        Vector3D vector3D = new Vector3D();
        this.i2c_jni.getVector3d(VEC_CODE_ATTITUDE, vector3D);
        return vector3D.Z;
    }

    public int init() {
        this.lock.lock();
        try {
            return this.i2c_jni.openBus(0);
        } finally {
            this.lock.unlock();
        }
    }

    public boolean isAccelCalibrated() {
        return this.i2c_jni.isAccelCalibrated();
    }

    public boolean isAccelCalibrating() {
        return this.i2c_jni.isAccelCalibrating();
    }

    public boolean isMagnetCalibrated() {
        return this.i2c_jni.isMagnetCalibrated();
    }

    public boolean isMagnetCalibrating() {
        return this.i2c_jni.isMagnetCalibrating();
    }

    public boolean isOpen() {
        this.lock.lock();
        try {
            return this.i2c_jni.isOpen();
        } finally {
            this.lock.unlock();
        }
    }

    public void read() {
        this.i2c_jni.readAccel();
        this.i2c_jni.readMagnet();
    }

    public void readAccel() {
        this.lock.lock();
        try {
            this.i2c_jni.readAccel();
        } finally {
            this.lock.unlock();
        }
    }

    public void startAccelCalibration() {
        this.i2c_jni.startAccelCalibration();
    }

    public void startMagnetCalibration() {
        this.i2c_jni.startMagnetCalibration();
    }

    public void stopAccelCalibration() {
        this.i2c_jni.stopAccelCalibration();
    }

    public void stopMagnetCalibration() {
        this.i2c_jni.stopMagnetCalibration();
    }
}
