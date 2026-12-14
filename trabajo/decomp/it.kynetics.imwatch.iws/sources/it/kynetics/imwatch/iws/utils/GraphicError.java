package it.kynetics.imwatch.iws.utils;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Message;
import com.stonestreetone.bluetopiapm.PANM;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.exc.IwsHfpException;
import it.kynetics.imwatch.iws.exc.IwsMapException;
import it.kynetics.imwatch.iws.exc.IwsPanException;

/* loaded from: classes.dex */
public class GraphicError {
    private static final GraphicError INSTANCE = new GraphicError();
    private String callAddress;
    private Handler calls;
    private Handler messages;
    private String messagesAddress;
    private ImWatchService service;
    private Handler status;
    private Handler tethering;
    private String tetheringAddress;
    private UiHandler uiHandler;

    private class UiHandler extends Handler {
        private static final int DISPLAY_UI_TOAST = 0;

        private UiHandler(Looper looper) {
            super(looper);
        }

        @Override // android.os.Handler
        public void handleMessage(Message message) {
            switch (message.what) {
                case 0:
                    new IwsException();
                    ErrorInfo errorInfo = (ErrorInfo) message.obj;
                    Context context = errorInfo.getContext();
                    Exception exception = errorInfo.getException();
                    if (exception instanceof IwsCodedException) {
                        IwsCodedException iwsCodedException = (IwsCodedException) exception;
                        if (GraphicError.this.status != null) {
                            Message obtainMessage = GraphicError.this.status.obtainMessage();
                            obtainMessage.what = iwsCodedException.getErrorCode();
                            GraphicError.this.status.sendMessage(obtainMessage);
                        }
                    }
                    if ((exception instanceof IwsPanException) && GraphicError.this.tethering != null && GraphicError.this.service != null) {
                        IwsPanException iwsPanException = (IwsPanException) exception;
                        if (iwsPanException.getAddress().equals(GraphicError.this.tetheringAddress)) {
                            GraphicError.this.service.setPanConnected(false);
                            if (iwsPanException.getStatus() == PANM.ConnectionStatus.FAILURE_REFUSED) {
                                Message obtainMessage2 = GraphicError.this.tethering.obtainMessage();
                                obtainMessage2.what = 2;
                                obtainMessage2.obj = context.getString(R.string.bluetooth_tethering_phone_disabled);
                                GraphicError.this.tethering.sendMessage(obtainMessage2);
                            } else {
                                Message obtainMessage3 = GraphicError.this.tethering.obtainMessage();
                                obtainMessage3.what = 2;
                                obtainMessage3.obj = context.getString(R.string.bluetooth_tethering_phone_error);
                                GraphicError.this.tethering.sendMessage(obtainMessage3);
                            }
                        }
                    }
                    if ((exception instanceof IwsMapException) && GraphicError.this.messages != null && GraphicError.this.service != null) {
                        if (((IwsMapException) exception).getAddress().equals(GraphicError.this.messagesAddress)) {
                            GraphicError.this.service.setMapConnected(false);
                            Message obtainMessage4 = GraphicError.this.messages.obtainMessage();
                            obtainMessage4.what = 2;
                            obtainMessage4.obj = context.getString(R.string.bluetooth_messages_error);
                            GraphicError.this.messages.sendMessage(obtainMessage4);
                        }
                    }
                    if ((exception instanceof IwsHfpException) && GraphicError.this.calls != null && GraphicError.this.service != null && ((IwsHfpException) exception).getAddress().equals(GraphicError.this.callAddress)) {
                        GraphicError.this.service.setHfpConnected(false);
                        Message obtainMessage5 = GraphicError.this.calls.obtainMessage();
                        obtainMessage5.what = 2;
                        obtainMessage5.obj = context.getString(R.string.bluetooth_tethering_phone_error);
                        GraphicError.this.calls.sendMessage(obtainMessage5);
                        break;
                    }
                    break;
            }
        }
    }

    private GraphicError() {
        HandlerThread handlerThread = new HandlerThread(UiHandler.class.getSimpleName());
        handlerThread.start();
        this.uiHandler = new UiHandler(handlerThread.getLooper());
    }

    public static void setCallHandler(Handler handler, String str) {
        INSTANCE.calls = handler;
        INSTANCE.callAddress = str;
    }

    public static void setImWatchService(ImWatchService imWatchService) {
        INSTANCE.service = imWatchService;
    }

    public static void setMessagesHandler(Handler handler, String str) {
        INSTANCE.messages = handler;
        INSTANCE.messagesAddress = str;
    }

    public static void setStatusHandler(Handler handler, String str) {
        INSTANCE.status = handler;
    }

    public static void setTetheringHandler(Handler handler, String str) {
        INSTANCE.tethering = handler;
        INSTANCE.tetheringAddress = str;
    }

    public static synchronized void showErrorToast(Context context, Exception exc) {
        synchronized (GraphicError.class) {
            Message obtainMessage = INSTANCE.uiHandler.obtainMessage(0);
            obtainMessage.obj = new ErrorInfo(context, exc);
            INSTANCE.uiHandler.sendMessage(obtainMessage);
        }
    }
}
