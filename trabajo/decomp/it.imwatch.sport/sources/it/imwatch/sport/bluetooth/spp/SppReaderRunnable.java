package it.imwatch.sport.bluetooth.spp;

import android.os.Handler;
import android.os.Message;
import android.util.Log;
import com.stonestreetone.bluetopiapm.SPPM;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.util.Wrapper;

/* loaded from: classes.dex */
public class SppReaderRunnable implements Runnable {
    private Handler activityHandler;
    private boolean breakWhile = true;
    private Wrapper mWrapper;
    private SPPM.SerialPortClientManager spp;
    private static final String TAG = SppReaderRunnable.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();

    public SppReaderRunnable(SppManager sp, Wrapper wrapper) {
        this.mWrapper = wrapper;
        this.spp = sp.getSpp();
    }

    public void setActivityHandler(Handler handler) {
        this.activityHandler = handler;
    }

    @Override // java.lang.Runnable
    public void run() {
        int offset = 0;
        ZephyrMessageParser messageParser = new ZephyrMessageParser();
        byte[] buffer = new byte[messageParser.getFrameSize()];
        if (DEBUG) {
            Log.i(TAG, "Start reading data...");
        }
        while (this.breakWhile) {
            try {
                int bytesRead = this.spp.readData(buffer, offset, messageParser.getFrameSize() - offset, 0);
                if (bytesRead == -1) {
                    Log.e(TAG, "Buffer output is not clear");
                }
                offset += bytesRead;
                if (offset >= messageParser.getFrameSize()) {
                    if (!messageParser.isValid(buffer)) {
                        int index = messageParser.findNextAlignment(buffer);
                        if (index == -1) {
                            offset = 0;
                        } else {
                            offset = messageParser.getFrameSize() - index;
                            System.arraycopy(buffer, index, buffer, 0, offset);
                        }
                    } else {
                        offset = 0;
                        messageParser.parseBuffer(buffer);
                        if (this.activityHandler != null && messageParser.lastHeartRate != 0) {
                            Message msg = this.activityHandler.obtainMessage();
                            msg.what = 0;
                            msg.arg1 = messageParser.lastHeartRate;
                            this.activityHandler.sendMessage(msg);
                        }
                        buffer = new byte[messageParser.getFrameSize()];
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Exception reading data", e);
                this.mWrapper.catchReaderException();
                if (this.activityHandler != null) {
                    Message msg2 = this.activityHandler.obtainMessage();
                    msg2.what = 0;
                    msg2.arg1 = 0;
                    this.activityHandler.sendMessage(msg2);
                }
            }
        }
        if (DEBUG) {
            Log.w(TAG, "Reader stopped");
        }
        this.breakWhile = true;
    }

    public void stopReadingThread() {
        this.breakWhile = false;
    }
}
