package it.imwatch.accel;

import android.content.Context;
import android.os.Handler;
import android.util.Log;
import laser.testcompass.Magnetometer;
import laser.testcompass.Vector3D;

/* loaded from: classes.dex */
public class SimpleShakeDetector {
    private static final String TAG = "SimpleShakeDetector";
    Context mContext;
    OnShakeListener mListener;
    boolean mStopped;
    Runnable mUpdateRunnable;
    public static int NO_MOVEMENT = 5;
    public static int UPDATE_INTERVAL = 10;
    public final float THRESHOLD = 10.0f;
    public final int MIN_GESTURE_SIZE = 14;
    Magnetometer mMagnetometer = new Magnetometer();
    Handler handler = new Handler();
    int mSteps = 0;
    int mStepsNoMov = 0;

    public interface OnShakeListener {
        void onShakeDetected(int i);
    }

    public SimpleShakeDetector(Context context, OnShakeListener onShakeListener, boolean z) {
        this.mStopped = false;
        this.mContext = context;
        this.mListener = onShakeListener;
        this.mStopped = z ? false : true;
        this.mMagnetometer.init(z);
        this.mUpdateRunnable = new Runnable() { // from class: it.imwatch.accel.SimpleShakeDetector.1
            @Override // java.lang.Runnable
            public void run() {
                Vector3D accel = SimpleShakeDetector.this.mMagnetometer.getAccel();
                SimpleShakeDetector.this.onNewSensorValue((float) accel.X, (float) accel.Y, (float) accel.Z);
                if (SimpleShakeDetector.this.mStopped) {
                    return;
                }
                SimpleShakeDetector.this.handler.postDelayed(SimpleShakeDetector.this.mUpdateRunnable, SimpleShakeDetector.UPDATE_INTERVAL);
            }
        };
        if (this.mStopped) {
            return;
        }
        this.handler.postDelayed(this.mUpdateRunnable, UPDATE_INTERVAL);
    }

    private float calcVectorNorm(float[] fArr) {
        return Math.abs(((float) Math.sqrt(((fArr[0] * fArr[0]) + (fArr[1] * fArr[1])) + (fArr[2] * fArr[2]))) - 9.8f);
    }

    public OnShakeListener getListener() {
        return this.mListener;
    }

    public boolean isActive() {
        return !this.mStopped && this.mMagnetometer.isOpen();
    }

    void onNewSensorValue(float f, float f2, float f3) {
        if (calcVectorNorm(new float[]{f, f2, f3}) >= 10.0f) {
            this.mSteps++;
            this.mStepsNoMov = 0;
        } else {
            this.mStepsNoMov++;
        }
        if (this.mStepsNoMov >= NO_MOVEMENT) {
            if (this.mSteps >= 14) {
                onShakeDetected(this.mSteps);
            }
            this.mSteps = 0;
            this.mStepsNoMov = 0;
        }
    }

    void onShakeDetected(int i) {
        if (this.mListener != null) {
            this.mListener.onShakeDetected(i);
        }
        Log.d(TAG, "Shake detected");
    }

    public void pause() {
        if (this.mStopped) {
            return;
        }
        this.mStopped = true;
        this.handler.removeCallbacks(this.mUpdateRunnable);
        this.mMagnetometer.pause();
    }

    public void resume() {
        if (this.mStopped) {
            this.mStopped = false;
            this.mMagnetometer.resume();
            this.handler.postDelayed(this.mUpdateRunnable, UPDATE_INTERVAL);
        }
    }

    public void setListener(OnShakeListener onShakeListener) {
        this.mListener = onShakeListener;
    }
}
