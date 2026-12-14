package it.imwatch.sport.util;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.bluetooth.spp.SppManager;
import it.imwatch.sport.bluetooth.spp.SppReaderRunnable;
import it.imwatch.sport.training.TrainingManager;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
public class SppService extends Service {
    IBinder binder = new LocalBinder();
    ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    SppReaderRunnable runner;
    private static final String TAG = SppService.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();

    @Override // android.app.Service
    public void onCreate() {
    }

    @Override // android.app.Service
    public IBinder onBind(Intent arg0) {
        return this.binder;
    }

    public class LocalBinder extends Binder {
        TrainingManager mTrainingManager = new TrainingManager();
        Wrapper mWrapper;
        SppManager spp;

        public LocalBinder() {
        }

        public void init(SppManager sppManager, Wrapper wrapper) {
            this.spp = sppManager;
            this.mWrapper = wrapper;
        }

        public void setSppManager(SppManager sppManager) {
            this.spp = sppManager;
        }

        public SppManager getSppManager() {
            return this.spp;
        }

        public Wrapper getWrapper() {
            return this.mWrapper;
        }

        public TrainingManager getTrainingManager() {
            return this.mTrainingManager;
        }

        public void initReaderRunner(SppManager spp, Wrapper wrapper) {
            SppService.this.runner = new SppReaderRunnable(spp, wrapper);
        }

        public void setActivityHandler(Handler handler) {
            if (Wrapper.isConnected) {
                SppService.this.runner.setActivityHandler(handler);
            }
            this.mTrainingManager.setActivityHandler(handler);
        }

        public void startReadingThread() {
            SppService.this.mExecutor.execute(SppService.this.runner);
        }

        public void stopReadingThread() {
            if (SppService.DEBUG) {
                Log.i(SppService.TAG, "Stopping reading thread");
            }
            if (SppService.this.runner != null) {
                SppService.this.runner.stopReadingThread();
            }
        }
    }
}
