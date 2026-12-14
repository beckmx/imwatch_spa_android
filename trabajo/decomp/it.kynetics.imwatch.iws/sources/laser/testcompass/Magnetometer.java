package laser.testcompass;

import android.os.Handler;
import android.util.Log;
import java.io.IOException;

/* loaded from: classes.dex */
public class Magnetometer {
    static int VEC_CODE_RAWACCEL = 0;
    static int VEC_CODE_ACCEL = 1;
    static int VEC_CODE_RAWMAG = 2;
    static int VEC_CODE_RAWMAGMAX = 3;
    static int VEC_CODE_RAWMAGMIN = 4;
    static int VEC_CODE_RAWMAGREF = 5;
    static int VEC_CODE_MAG = 6;
    static int VEC_CODE_ATTITUDE = 7;
    static int VEC_CODE_UNCOMPENSATEDATTITUDE = 8;
    static int mReadInterval = 10;
    private I2cNativeLib mI2cJni = new I2cNativeLib();
    private Handler mHandler = new Handler();
    final Runnable mUpdateRunnable = new Runnable() { // from class: laser.testcompass.Magnetometer.1
        @Override // java.lang.Runnable
        public void run() {
            Magnetometer magnetometer = Magnetometer.this;
            if (magnetometer.isOpen()) {
                magnetometer.read();
                Magnetometer.this.mHandler.postDelayed(Magnetometer.this.mUpdateRunnable, Magnetometer.mReadInterval);
            }
        }
    };

    public void close() {
        this.mI2cJni.closeBus();
    }

    public Vector3D getAccel() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_ACCEL, vector3D);
        return vector3D;
    }

    public Vector3D getAccelRaw() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_RAWACCEL, vector3D);
        return vector3D;
    }

    public Vector3D getAttitude() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_ATTITUDE, vector3D);
        return vector3D;
    }

    public Vector3D getMag() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_MAG, vector3D);
        return vector3D;
    }

    public Vector3D getMagMaxRaw() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_RAWMAGMAX, vector3D);
        return vector3D;
    }

    public Vector3D getMagMinRaw() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_RAWMAGMIN, vector3D);
        return vector3D;
    }

    public Vector3D getMagRaw() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_RAWMAG, vector3D);
        return vector3D;
    }

    public Vector3D getMagRefRaw() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_RAWMAGREF, vector3D);
        return vector3D;
    }

    public Vector3D getUncompensatedAttitude() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_UNCOMPENSATEDATTITUDE, vector3D);
        return vector3D;
    }

    public double getUncompensatedYaw() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_UNCOMPENSATEDATTITUDE, vector3D);
        return vector3D.Z;
    }

    public double getYaw() {
        Vector3D vector3D = new Vector3D(0.0d, 0.0d, 0.0d);
        this.mI2cJni.getVector3d(VEC_CODE_ATTITUDE, vector3D);
        return vector3D.Z;
    }

    public int init() {
        return init(true);
    }

    public int init(boolean z) {
        try {
            Runtime.getRuntime().exec("chmod 777 /dev/i2c-0");
        } catch (IOException e) {
            Log.w("Magnetometer", "Unable to set permissions for the I2C bus device");
        }
        int openBus = this.mI2cJni.openBus(0);
        if (z) {
            this.mHandler.postDelayed(this.mUpdateRunnable, mReadInterval);
        }
        return openBus;
    }

    public boolean isAccelCalibrated() {
        return this.mI2cJni.isAccelCalibrated();
    }

    public boolean isAccelCalibrating() {
        return this.mI2cJni.isAccelCalibrating();
    }

    public boolean isMagnetCalibrated() {
        return this.mI2cJni.isMagnetCalibrated();
    }

    public boolean isMagnetCalibrating() {
        return this.mI2cJni.isMagnetCalibrating();
    }

    public boolean isOpen() {
        return this.mI2cJni.isOpen();
    }

    public void pause() {
        this.mHandler.removeCallbacks(this.mUpdateRunnable);
    }

    public void read() {
        this.mI2cJni.readAccel();
        this.mI2cJni.readMagnet();
    }

    public void resume() {
        this.mHandler.postDelayed(this.mUpdateRunnable, mReadInterval);
    }

    public void startAccelCalibration() {
        this.mI2cJni.startAccelCalibration();
    }

    public void startMagnetCalibration() {
        this.mI2cJni.startMagnetCalibration();
    }

    public void stopAccelCalibration() {
        this.mI2cJni.stopAccelCalibration();
    }

    public void stopMagnetCalibration() {
        this.mI2cJni.stopMagnetCalibration();
    }
}
