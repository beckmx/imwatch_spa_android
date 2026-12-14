package com.android.server;

import android.app.ActivityManagerNative;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Message;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.ResultReceiver;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.EventLog;
import android.util.Log;
import android.util.PrintWriterPrinter;
import android.util.Printer;
import android.view.IWindowManager;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputBinding;
import android.view.inputmethod.InputMethodInfo;
import com.android.internal.R;
import com.android.internal.os.HandlerCaller;
import com.android.internal.view.IInputContext;
import com.android.internal.view.IInputMethod;
import com.android.internal.view.IInputMethodCallback;
import com.android.internal.view.IInputMethodClient;
import com.android.internal.view.IInputMethodManager;
import com.android.internal.view.IInputMethodSession;
import com.android.internal.view.InputBindResult;
import com.android.server.WindowManagerService;
import com.android.server.status.IconData;
import com.android.server.status.StatusBarService;
import java.io.FileDescriptor;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.xmlpull.v1.XmlPullParserException;

/* loaded from: classes.dex */
public class InputMethodManagerService extends IInputMethodManager.Stub implements ServiceConnection, Handler.Callback {
    static final boolean DEBUG = false;
    static final int LOG_IMF_FORCE_RECONNECT_IME = 32000;
    static final int MSG_ATTACH_TOKEN = 1040;
    static final int MSG_BIND_INPUT = 1010;
    static final int MSG_BIND_METHOD = 3010;
    static final int MSG_CREATE_SESSION = 1050;
    static final int MSG_HIDE_SOFT_INPUT = 1030;
    static final int MSG_RESTART_INPUT = 2010;
    static final int MSG_SHOW_IM_PICKER = 1;
    static final int MSG_SHOW_SOFT_INPUT = 1020;
    static final int MSG_START_INPUT = 2000;
    static final int MSG_UNBIND_INPUT = 1000;
    static final int MSG_UNBIND_METHOD = 3000;
    static final String TAG = "InputManagerService";
    static final long TIME_TO_RECONNECT = 10000;
    boolean mBoundToMethod;
    final HandlerCaller mCaller;
    final Context mContext;
    EditorInfo mCurAttribute;
    ClientState mCurClient;
    IBinder mCurFocusedWindow;
    String mCurId;
    IInputContext mCurInputContext;
    Intent mCurIntent;
    IInputMethod mCurMethod;
    String mCurMethodId;
    int mCurSeq;
    IBinder mCurToken;
    AlertDialog.Builder mDialogBuilder;
    SessionState mEnabledSession;
    boolean mHaveConnection;
    InputMethodInfo[] mIms;
    final IconData mInputMethodData;
    final IBinder mInputMethodIcon;
    boolean mInputShown;
    CharSequence[] mItems;
    long mLastBindTime;
    final SettingsObserver mSettingsObserver;
    boolean mShowExplicitlyRequested;
    boolean mShowForced;
    boolean mShowRequested;
    final StatusBarService mStatusBar;
    AlertDialog mSwitchingDialog;
    final InputBindResult mNoBinding = new InputBindResult((IInputMethodSession) null, (String) null, -1);
    final ArrayList<InputMethodInfo> mMethodList = new ArrayList<>();
    final HashMap<String, InputMethodInfo> mMethodMap = new HashMap<>();
    final TextUtils.SimpleStringSplitter mStringColonSplitter = new TextUtils.SimpleStringSplitter(':');
    final HashMap<IBinder, ClientState> mClients = new HashMap<>();
    boolean mScreenOn = true;
    final Handler mHandler = new Handler(this);
    final IWindowManager mIWindowManager = IWindowManager.Stub.asInterface(ServiceManager.getService("window"));

    class SessionState {
        final ClientState client;
        final IInputMethod method;
        final IInputMethodSession session;

        public String toString() {
            return "SessionState{uid " + this.client.uid + " pid " + this.client.pid + " method " + Integer.toHexString(System.identityHashCode(this.method)) + " session " + Integer.toHexString(System.identityHashCode(this.session)) + "}";
        }

        SessionState(ClientState _client, IInputMethod _method, IInputMethodSession _session) {
            this.client = _client;
            this.method = _method;
            this.session = _session;
        }
    }

    class ClientState {
        final InputBinding binding;
        final IInputMethodClient client;
        SessionState curSession;
        final IInputContext inputContext;
        final int pid;
        boolean sessionRequested;
        final int uid;

        public String toString() {
            return "ClientState{" + Integer.toHexString(System.identityHashCode(this)) + " uid " + this.uid + " pid " + this.pid + "}";
        }

        ClientState(IInputMethodClient _client, IInputContext _inputContext, int _uid, int _pid) {
            this.client = _client;
            this.inputContext = _inputContext;
            this.uid = _uid;
            this.pid = _pid;
            this.binding = new InputBinding(null, this.inputContext.asBinder(), this.uid, this.pid);
        }
    }

    class SettingsObserver extends ContentObserver {
        SettingsObserver(Handler handler) {
            super(handler);
            ContentResolver resolver = InputMethodManagerService.this.mContext.getContentResolver();
            resolver.registerContentObserver(Settings.Secure.getUriFor("default_input_method"), InputMethodManagerService.DEBUG, this);
        }

        @Override // android.database.ContentObserver
        public void onChange(boolean selfChange) {
            synchronized (InputMethodManagerService.this.mMethodMap) {
                InputMethodManagerService.this.updateFromSettingsLocked();
            }
        }
    }

    class ScreenOnOffReceiver extends BroadcastReceiver {
        ScreenOnOffReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            if (intent.getAction().equals("android.intent.action.SCREEN_ON")) {
                InputMethodManagerService.this.mScreenOn = true;
            } else if (intent.getAction().equals("android.intent.action.SCREEN_OFF")) {
                InputMethodManagerService.this.mScreenOn = InputMethodManagerService.DEBUG;
            } else {
                if (intent.getAction().equals("android.intent.action.CLOSE_SYSTEM_DIALOGS")) {
                    InputMethodManagerService.this.hideInputMethodMenu();
                    return;
                }
                Log.w(InputMethodManagerService.TAG, "Unexpected intent " + intent);
            }
            try {
                if (InputMethodManagerService.this.mCurClient != null && InputMethodManagerService.this.mCurClient.client != null) {
                    InputMethodManagerService.this.mCurClient.client.setActive(InputMethodManagerService.this.mScreenOn);
                }
            } catch (RemoteException e) {
                Log.w(InputMethodManagerService.TAG, "Got RemoteException sending 'screen on/off' notification to pid " + InputMethodManagerService.this.mCurClient.pid + " uid " + InputMethodManagerService.this.mCurClient.uid);
            }
        }
    }

    class PackageReceiver extends BroadcastReceiver {
        PackageReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            List<InputMethodInfo> enabled;
            synchronized (InputMethodManagerService.this.mMethodMap) {
                InputMethodManagerService.this.buildInputMethodListLocked(InputMethodManagerService.this.mMethodList, InputMethodManagerService.this.mMethodMap);
                InputMethodInfo curIm = null;
                String curInputMethodId = Settings.Secure.getString(context.getContentResolver(), "default_input_method");
                int N = InputMethodManagerService.this.mMethodList.size();
                if (curInputMethodId != null) {
                    for (int i = 0; i < N; i++) {
                        if (InputMethodManagerService.this.mMethodList.get(i).getId().equals(curInputMethodId)) {
                            curIm = InputMethodManagerService.this.mMethodList.get(i);
                        }
                    }
                }
                boolean changed = InputMethodManagerService.DEBUG;
                Uri uri = intent.getData();
                String pkg = uri != null ? uri.getSchemeSpecificPart() : null;
                if (curIm != null && curIm.getPackageName().equals(pkg)) {
                    ServiceInfo si = null;
                    try {
                        si = InputMethodManagerService.this.mContext.getPackageManager().getServiceInfo(curIm.getComponent(), 0);
                    } catch (PackageManager.NameNotFoundException e) {
                    }
                    if (si == null) {
                        Log.i(InputMethodManagerService.TAG, "Current input method removed: " + curInputMethodId);
                        List<InputMethodInfo> enabled2 = InputMethodManagerService.this.getEnabledInputMethodListLocked();
                        if (enabled2 != null && enabled2.size() > 0) {
                            changed = true;
                            String curInputMethodId2 = enabled2.get(0).getId();
                            Log.i(InputMethodManagerService.TAG, "Switching to: " + curInputMethodId2);
                            Settings.Secure.putString(InputMethodManagerService.this.mContext.getContentResolver(), "default_input_method", curInputMethodId2);
                        } else if (curIm != null) {
                            changed = true;
                            Log.i(InputMethodManagerService.TAG, "Unsetting current input method");
                            Settings.Secure.putString(InputMethodManagerService.this.mContext.getContentResolver(), "default_input_method", "");
                        }
                    }
                } else if (curIm == null && (enabled = InputMethodManagerService.this.getEnabledInputMethodListLocked()) != null && enabled.size() > 0) {
                    changed = true;
                    String curInputMethodId3 = enabled.get(0).getId();
                    Log.i(InputMethodManagerService.TAG, "New default input method: " + curInputMethodId3);
                    Settings.Secure.putString(InputMethodManagerService.this.mContext.getContentResolver(), "default_input_method", curInputMethodId3);
                }
                if (changed) {
                    InputMethodManagerService.this.updateFromSettingsLocked();
                }
            }
        }
    }

    class MethodCallback extends IInputMethodCallback.Stub {
        final IInputMethod mMethod;

        MethodCallback(IInputMethod method) {
            this.mMethod = method;
        }

        public void finishedEvent(int seq, boolean handled) throws RemoteException {
        }

        public void sessionCreated(IInputMethodSession session) throws RemoteException {
            InputMethodManagerService.this.onSessionCreated(this.mMethod, session);
        }
    }

    public InputMethodManagerService(Context context, StatusBarService statusBar) {
        this.mContext = context;
        this.mCaller = new HandlerCaller(context, new HandlerCaller.Callback() { // from class: com.android.server.InputMethodManagerService.1
            public void executeMessage(Message msg) {
                InputMethodManagerService.this.handleMessage(msg);
            }
        });
        IntentFilter packageFilt = new IntentFilter();
        packageFilt.addAction("android.intent.action.PACKAGE_ADDED");
        packageFilt.addAction("android.intent.action.PACKAGE_CHANGED");
        packageFilt.addAction("android.intent.action.PACKAGE_REMOVED");
        packageFilt.addAction("android.intent.action.PACKAGE_RESTARTED");
        packageFilt.addDataScheme("package");
        this.mContext.registerReceiver(new PackageReceiver(), packageFilt);
        IntentFilter screenOnOffFilt = new IntentFilter();
        screenOnOffFilt.addAction("android.intent.action.SCREEN_ON");
        screenOnOffFilt.addAction("android.intent.action.SCREEN_OFF");
        screenOnOffFilt.addAction("android.intent.action.CLOSE_SYSTEM_DIALOGS");
        this.mContext.registerReceiver(new ScreenOnOffReceiver(), screenOnOffFilt);
        buildInputMethodListLocked(this.mMethodList, this.mMethodMap);
        String enabledStr = Settings.Secure.getString(this.mContext.getContentResolver(), "enabled_input_methods");
        Log.i(TAG, "Enabled input methods: " + enabledStr);
        if (enabledStr == null) {
            Log.i(TAG, "Enabled input methods has not been set, enabling all");
            InputMethodInfo defIm = null;
            StringBuilder sb = new StringBuilder(256);
            int N = this.mMethodList.size();
            for (int i = 0; i < N; i++) {
                InputMethodInfo imi = this.mMethodList.get(i);
                Log.i(TAG, "Adding: " + imi.getId());
                if (i > 0) {
                    sb.append(':');
                }
                sb.append(imi.getId());
                if (defIm == null && imi.getIsDefaultResourceId() != 0) {
                    try {
                        Resources res = this.mContext.createPackageContext(imi.getPackageName(), 0).getResources();
                        if (res.getBoolean(imi.getIsDefaultResourceId())) {
                            defIm = imi;
                            Log.i(TAG, "Selected default: " + imi.getId());
                        }
                    } catch (PackageManager.NameNotFoundException e) {
                    } catch (Resources.NotFoundException e2) {
                    }
                }
            }
            if (defIm == null && N > 0) {
                InputMethodInfo defIm2 = this.mMethodList.get(0);
                defIm = defIm2;
                Log.i(TAG, "No default found, using " + defIm.getId());
            }
            Settings.Secure.putString(this.mContext.getContentResolver(), "enabled_input_methods", sb.toString());
            if (defIm != null) {
                Settings.Secure.putString(this.mContext.getContentResolver(), "default_input_method", defIm.getId());
            }
        }
        this.mStatusBar = statusBar;
        this.mInputMethodData = IconData.makeIcon("ime", null, 0, 0, 0);
        this.mInputMethodIcon = statusBar.addIcon(this.mInputMethodData, null);
        statusBar.setIconVisibility(this.mInputMethodIcon, DEBUG);
        this.mSettingsObserver = new SettingsObserver(this.mHandler);
        updateFromSettingsLocked();
    }

    public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        try {
            return super.onTransact(code, data, reply, flags);
        } catch (RuntimeException e) {
            if (!(e instanceof SecurityException)) {
                Log.e(TAG, "Input Method Manager Crash", e);
            }
            throw e;
        }
    }

    public void systemReady() {
    }

    public List<InputMethodInfo> getInputMethodList() {
        ArrayList arrayList;
        synchronized (this.mMethodMap) {
            arrayList = new ArrayList(this.mMethodList);
        }
        return arrayList;
    }

    public List<InputMethodInfo> getEnabledInputMethodList() {
        List<InputMethodInfo> enabledInputMethodListLocked;
        synchronized (this.mMethodMap) {
            enabledInputMethodListLocked = getEnabledInputMethodListLocked();
        }
        return enabledInputMethodListLocked;
    }

    List<InputMethodInfo> getEnabledInputMethodListLocked() {
        ArrayList<InputMethodInfo> res = new ArrayList<>();
        String enabledStr = Settings.Secure.getString(this.mContext.getContentResolver(), "enabled_input_methods");
        if (enabledStr != null) {
            TextUtils.SimpleStringSplitter splitter = this.mStringColonSplitter;
            splitter.setString(enabledStr);
            while (splitter.hasNext()) {
                InputMethodInfo info = this.mMethodMap.get(splitter.next());
                if (info != null) {
                    res.add(info);
                }
            }
        }
        return res;
    }

    public void addClient(IInputMethodClient client, IInputContext inputContext, int uid, int pid) {
        synchronized (this.mMethodMap) {
            this.mClients.put(client.asBinder(), new ClientState(client, inputContext, uid, pid));
        }
    }

    public void removeClient(IInputMethodClient client) {
        synchronized (this.mMethodMap) {
            this.mClients.remove(client.asBinder());
        }
    }

    void executeOrSendMessage(IInterface target, Message msg) {
        if (target.asBinder() instanceof Binder) {
            this.mCaller.sendMessage(msg);
        } else {
            handleMessage(msg);
            msg.recycle();
        }
    }

    void unbindCurrentClientLocked() {
        if (this.mCurClient != null) {
            if (this.mBoundToMethod) {
                this.mBoundToMethod = DEBUG;
                if (this.mCurMethod != null) {
                    executeOrSendMessage(this.mCurMethod, this.mCaller.obtainMessageO(MSG_UNBIND_INPUT, this.mCurMethod));
                }
            }
            executeOrSendMessage(this.mCurClient.client, this.mCaller.obtainMessageIO(MSG_UNBIND_METHOD, this.mCurSeq, this.mCurClient.client));
            this.mCurClient.sessionRequested = DEBUG;
            try {
                this.mCurClient.client.setActive(DEBUG);
            } catch (RemoteException e) {
                Log.w(TAG, "Got RemoteException sending setActive(false) notification to pid " + this.mCurClient.pid + " uid " + this.mCurClient.uid);
            }
            this.mCurClient = null;
            hideInputMethodMenuLocked();
        }
    }

    private int getImeShowFlags() {
        if (this.mShowForced) {
            int flags = 0 | 3;
            return flags;
        }
        if (!this.mShowExplicitlyRequested) {
            return 0;
        }
        int flags2 = 0 | 1;
        return flags2;
    }

    private int getAppShowFlags() {
        if (this.mShowForced) {
            int flags = 0 | 2;
            return flags;
        }
        if (this.mShowExplicitlyRequested) {
            return 0;
        }
        int flags2 = 0 | 1;
        return flags2;
    }

    InputBindResult attachNewInputLocked(boolean initial, boolean needResult) {
        if (!this.mBoundToMethod) {
            executeOrSendMessage(this.mCurMethod, this.mCaller.obtainMessageOO(MSG_BIND_INPUT, this.mCurMethod, this.mCurClient.binding));
            this.mBoundToMethod = true;
        }
        SessionState session = this.mCurClient.curSession;
        if (initial) {
            executeOrSendMessage(session.method, this.mCaller.obtainMessageOOO(MSG_START_INPUT, session, this.mCurInputContext, this.mCurAttribute));
        } else {
            executeOrSendMessage(session.method, this.mCaller.obtainMessageOOO(MSG_RESTART_INPUT, session, this.mCurInputContext, this.mCurAttribute));
        }
        if (this.mShowRequested) {
            showCurrentInputLocked(getAppShowFlags(), null);
        }
        if (needResult) {
            return new InputBindResult(session.session, this.mCurId, this.mCurSeq);
        }
        return null;
    }

    InputBindResult startInputLocked(IInputMethodClient client, IInputContext inputContext, EditorInfo attribute, boolean initial, boolean needResult) {
        if (this.mCurMethodId == null) {
            return this.mNoBinding;
        }
        ClientState cs = this.mClients.get(client.asBinder());
        if (cs == null) {
            throw new IllegalArgumentException("unknown client " + client.asBinder());
        }
        try {
            if (!this.mIWindowManager.inputMethodClientHasFocus(cs.client)) {
                Log.w(TAG, "Starting input on non-focused client " + cs.client + " (uid=" + cs.uid + " pid=" + cs.pid + ")");
                return null;
            }
        } catch (RemoteException e) {
        }
        if (this.mCurClient != cs) {
            unbindCurrentClientLocked();
            if (this.mScreenOn) {
                try {
                    cs.client.setActive(this.mScreenOn);
                } catch (RemoteException e2) {
                    Log.w(TAG, "Got RemoteException sending setActive notification to pid " + cs.pid + " uid " + cs.uid);
                }
            }
        }
        this.mCurSeq++;
        if (this.mCurSeq <= 0) {
            this.mCurSeq = 1;
        }
        this.mCurClient = cs;
        this.mCurInputContext = inputContext;
        this.mCurAttribute = attribute;
        if (this.mCurId != null && this.mCurId.equals(this.mCurMethodId)) {
            if (cs.curSession != null) {
                return attachNewInputLocked(initial, needResult);
            }
            if (this.mHaveConnection) {
                if (this.mCurMethod != null) {
                    if (!cs.sessionRequested) {
                        cs.sessionRequested = true;
                        executeOrSendMessage(this.mCurMethod, this.mCaller.obtainMessageOO(MSG_CREATE_SESSION, this.mCurMethod, new MethodCallback(this.mCurMethod)));
                    }
                    return new InputBindResult((IInputMethodSession) null, this.mCurId, this.mCurSeq);
                }
                if (SystemClock.uptimeMillis() < this.mLastBindTime + TIME_TO_RECONNECT) {
                    return new InputBindResult((IInputMethodSession) null, this.mCurId, this.mCurSeq);
                }
                EventLog.writeEvent(LOG_IMF_FORCE_RECONNECT_IME, this.mCurMethodId, Long.valueOf(SystemClock.uptimeMillis() - this.mLastBindTime), 0);
            }
        }
        InputMethodInfo info = this.mMethodMap.get(this.mCurMethodId);
        if (info == null) {
            throw new IllegalArgumentException("Unknown id: " + this.mCurMethodId);
        }
        unbindCurrentMethodLocked(DEBUG);
        this.mCurIntent = new Intent("android.view.InputMethod");
        this.mCurIntent.setComponent(info.getComponent());
        if (this.mContext.bindService(this.mCurIntent, this, 1)) {
            this.mLastBindTime = SystemClock.uptimeMillis();
            this.mHaveConnection = true;
            this.mCurId = info.getId();
            this.mCurToken = new Binder();
            try {
                this.mIWindowManager.addWindowToken(this.mCurToken, 2011);
            } catch (RemoteException e3) {
            }
            return new InputBindResult((IInputMethodSession) null, this.mCurId, this.mCurSeq);
        }
        this.mCurIntent = null;
        Log.w(TAG, "Failure connecting to input method service: " + this.mCurIntent);
        return null;
    }

    public InputBindResult startInput(IInputMethodClient client, IInputContext inputContext, EditorInfo attribute, boolean initial, boolean needResult) {
        InputBindResult startInputLocked;
        synchronized (this.mMethodMap) {
            long ident = Binder.clearCallingIdentity();
            try {
                startInputLocked = startInputLocked(client, inputContext, attribute, initial, needResult);
            } finally {
                Binder.restoreCallingIdentity(ident);
            }
        }
        return startInputLocked;
    }

    public void finishInput(IInputMethodClient client) {
    }

    @Override // android.content.ServiceConnection
    public void onServiceConnected(ComponentName name, IBinder service) {
        synchronized (this.mMethodMap) {
            if (this.mCurIntent != null && name.equals(this.mCurIntent.getComponent())) {
                this.mCurMethod = IInputMethod.Stub.asInterface(service);
                if (this.mCurClient != null) {
                    executeOrSendMessage(this.mCurMethod, this.mCaller.obtainMessageOO(MSG_ATTACH_TOKEN, this.mCurMethod, this.mCurToken));
                    if (this.mCurClient != null) {
                        executeOrSendMessage(this.mCurMethod, this.mCaller.obtainMessageOO(MSG_CREATE_SESSION, this.mCurMethod, new MethodCallback(this.mCurMethod)));
                    }
                }
            }
        }
    }

    void onSessionCreated(IInputMethod method, IInputMethodSession session) {
        synchronized (this.mMethodMap) {
            if (this.mCurMethod != null && method != null && this.mCurMethod.asBinder() == method.asBinder() && this.mCurClient != null) {
                this.mCurClient.curSession = new SessionState(this.mCurClient, method, session);
                this.mCurClient.sessionRequested = DEBUG;
                InputBindResult res = attachNewInputLocked(true, true);
                if (res.method != null) {
                    executeOrSendMessage(this.mCurClient.client, this.mCaller.obtainMessageOO(MSG_BIND_METHOD, this.mCurClient.client, res));
                }
            }
        }
    }

    void unbindCurrentMethodLocked(boolean reportToClient) {
        if (this.mHaveConnection) {
            this.mContext.unbindService(this);
            this.mHaveConnection = DEBUG;
        }
        if (this.mCurToken != null) {
            try {
                this.mIWindowManager.removeWindowToken(this.mCurToken);
            } catch (RemoteException e) {
            }
            this.mCurToken = null;
        }
        this.mCurId = null;
        clearCurMethodLocked();
        if (reportToClient && this.mCurClient != null) {
            executeOrSendMessage(this.mCurClient.client, this.mCaller.obtainMessageIO(MSG_UNBIND_METHOD, this.mCurSeq, this.mCurClient.client));
        }
    }

    void clearCurMethodLocked() {
        if (this.mCurMethod != null) {
            for (ClientState cs : this.mClients.values()) {
                cs.sessionRequested = DEBUG;
                cs.curSession = null;
            }
            this.mCurMethod = null;
        }
        this.mStatusBar.setIconVisibility(this.mInputMethodIcon, DEBUG);
    }

    @Override // android.content.ServiceConnection
    public void onServiceDisconnected(ComponentName name) {
        synchronized (this.mMethodMap) {
            if (this.mCurMethod != null && this.mCurIntent != null && name.equals(this.mCurIntent.getComponent())) {
                clearCurMethodLocked();
                this.mLastBindTime = SystemClock.uptimeMillis();
                this.mShowRequested = this.mInputShown;
                this.mInputShown = DEBUG;
                if (this.mCurClient != null) {
                    executeOrSendMessage(this.mCurClient.client, this.mCaller.obtainMessageIO(MSG_UNBIND_METHOD, this.mCurSeq, this.mCurClient.client));
                }
            }
        }
    }

    public void updateStatusIcon(IBinder token, String packageName, int iconId) {
        long ident = Binder.clearCallingIdentity();
        if (token != null) {
            try {
                if (this.mCurToken == token) {
                    synchronized (this.mMethodMap) {
                        if (iconId == 0) {
                            this.mStatusBar.setIconVisibility(this.mInputMethodIcon, DEBUG);
                        } else if (packageName != null) {
                            this.mInputMethodData.iconId = iconId;
                            this.mInputMethodData.iconPackage = packageName;
                            this.mStatusBar.updateIcon(this.mInputMethodIcon, this.mInputMethodData, null);
                            this.mStatusBar.setIconVisibility(this.mInputMethodIcon, true);
                        }
                    }
                    return;
                }
            } finally {
                Binder.restoreCallingIdentity(ident);
            }
        }
        Log.w(TAG, "Ignoring setInputMethod of token: " + token);
    }

    void updateFromSettingsLocked() {
        String id = Settings.Secure.getString(this.mContext.getContentResolver(), "default_input_method");
        if (id != null && id.length() > 0) {
            try {
                setInputMethodLocked(id);
                return;
            } catch (IllegalArgumentException e) {
                Log.w(TAG, "Unknown input method from prefs: " + id, e);
                this.mCurMethodId = null;
                unbindCurrentMethodLocked(true);
                return;
            }
        }
        this.mCurMethodId = null;
        unbindCurrentMethodLocked(true);
    }

    void setInputMethodLocked(String id) {
        InputMethodInfo info = this.mMethodMap.get(id);
        if (info == null) {
            throw new IllegalArgumentException("Unknown id: " + this.mCurMethodId);
        }
        if (!id.equals(this.mCurMethodId)) {
            long ident = Binder.clearCallingIdentity();
            try {
                this.mCurMethodId = id;
                Settings.Secure.putString(this.mContext.getContentResolver(), "default_input_method", id);
                if (ActivityManagerNative.isSystemReady()) {
                    Intent intent = new Intent("android.intent.action.INPUT_METHOD_CHANGED");
                    intent.putExtra("input_method_id", id);
                    this.mContext.sendBroadcast(intent);
                }
                unbindCurrentClientLocked();
            } finally {
                Binder.restoreCallingIdentity(ident);
            }
        }
    }

    public boolean showSoftInput(IInputMethodClient client, int flags, ResultReceiver resultReceiver) {
        long ident = Binder.clearCallingIdentity();
        try {
            synchronized (this.mMethodMap) {
                if (this.mCurClient == null || client == null || this.mCurClient.client.asBinder() != client.asBinder()) {
                    try {
                        if (!this.mIWindowManager.inputMethodClientHasFocus(client)) {
                            Log.w(TAG, "Ignoring showSoftInput of: " + client);
                            return DEBUG;
                        }
                    } catch (RemoteException e) {
                        return DEBUG;
                    }
                }
                return showCurrentInputLocked(flags, resultReceiver);
            }
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
    }

    boolean showCurrentInputLocked(int flags, ResultReceiver resultReceiver) {
        this.mShowRequested = true;
        if ((flags & 1) == 0) {
            this.mShowExplicitlyRequested = true;
        }
        if ((flags & 2) != 0) {
            this.mShowExplicitlyRequested = true;
            this.mShowForced = true;
        }
        if (this.mCurMethod != null) {
            executeOrSendMessage(this.mCurMethod, this.mCaller.obtainMessageIOO(MSG_SHOW_SOFT_INPUT, getImeShowFlags(), this.mCurMethod, resultReceiver));
            this.mInputShown = true;
            return true;
        }
        if (!this.mHaveConnection || SystemClock.uptimeMillis() >= this.mLastBindTime + TIME_TO_RECONNECT) {
            return DEBUG;
        }
        EventLog.writeEvent(LOG_IMF_FORCE_RECONNECT_IME, this.mCurMethodId, Long.valueOf(SystemClock.uptimeMillis() - this.mLastBindTime), 1);
        this.mContext.unbindService(this);
        this.mContext.bindService(this.mCurIntent, this, 1);
        return DEBUG;
    }

    public boolean hideSoftInput(IInputMethodClient client, int flags, ResultReceiver resultReceiver) {
        long ident = Binder.clearCallingIdentity();
        try {
            synchronized (this.mMethodMap) {
                if (this.mCurClient == null || client == null || this.mCurClient.client.asBinder() != client.asBinder()) {
                    try {
                        if (!this.mIWindowManager.inputMethodClientHasFocus(client)) {
                            Log.w(TAG, "Ignoring hideSoftInput of: " + client);
                            return DEBUG;
                        }
                    } catch (RemoteException e) {
                        return DEBUG;
                    }
                }
                return hideCurrentInputLocked(flags, resultReceiver);
            }
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
    }

    boolean hideCurrentInputLocked(int flags, ResultReceiver resultReceiver) {
        boolean res;
        if ((flags & 1) != 0 && (this.mShowExplicitlyRequested || this.mShowForced)) {
            return DEBUG;
        }
        if (this.mShowForced && (flags & 2) != 0) {
            return DEBUG;
        }
        if (this.mInputShown && this.mCurMethod != null) {
            executeOrSendMessage(this.mCurMethod, this.mCaller.obtainMessageOO(MSG_HIDE_SOFT_INPUT, this.mCurMethod, resultReceiver));
            res = true;
        } else {
            res = DEBUG;
        }
        this.mInputShown = DEBUG;
        this.mShowRequested = DEBUG;
        this.mShowExplicitlyRequested = DEBUG;
        this.mShowForced = DEBUG;
        return res;
    }

    public void windowGainedFocus(IInputMethodClient client, IBinder windowToken, boolean viewHasFocus, boolean isTextEditor, int softInputMode, boolean first, int windowFlags) {
        long ident = Binder.clearCallingIdentity();
        try {
            synchronized (this.mMethodMap) {
                if (this.mCurClient == null || client == null || this.mCurClient.client.asBinder() != client.asBinder()) {
                    try {
                        if (!this.mIWindowManager.inputMethodClientHasFocus(client)) {
                            Log.w(TAG, "Client not active, ignoring focus gain of: " + client);
                            return;
                        }
                    } catch (RemoteException e) {
                    }
                }
                if (this.mCurFocusedWindow == windowToken) {
                    Log.w(TAG, "Window already focused, ignoring focus gain of: " + client);
                    return;
                }
                this.mCurFocusedWindow = windowToken;
                switch (softInputMode & 15) {
                    case 0:
                        if (!isTextEditor || (softInputMode & 240) != 16) {
                            if (WindowManager.LayoutParams.mayUseInputMethod(windowFlags)) {
                                hideCurrentInputLocked(2, null);
                                break;
                            }
                        } else if (isTextEditor && (softInputMode & 240) == 16 && (softInputMode & 256) != 0) {
                            showCurrentInputLocked(1, null);
                            break;
                        }
                        break;
                    case 2:
                        if ((softInputMode & 256) != 0) {
                            hideCurrentInputLocked(0, null);
                            break;
                        }
                        break;
                    case 3:
                        hideCurrentInputLocked(0, null);
                        break;
                    case WindowManagerService.H.ANIMATE /* 4 */:
                        if ((softInputMode & 256) != 0) {
                            showCurrentInputLocked(1, null);
                            break;
                        }
                        break;
                    case WindowManagerService.H.ADD_STARTING /* 5 */:
                        showCurrentInputLocked(1, null);
                        break;
                }
            }
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
    }

    public void showInputMethodPickerFromClient(IInputMethodClient client) {
        synchronized (this.mMethodMap) {
            if (this.mCurClient == null || client == null || this.mCurClient.client.asBinder() != client.asBinder()) {
                Log.w(TAG, "Ignoring showInputMethodDialogFromClient of: " + client);
            }
            this.mHandler.sendEmptyMessage(1);
        }
    }

    public void setInputMethod(IBinder token, String id) {
        synchronized (this.mMethodMap) {
            if (token == null) {
                if (this.mContext.checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != 0) {
                    throw new SecurityException("Using null token requires permission android.permission.WRITE_SECURE_SETTINGS");
                }
            } else if (this.mCurToken != token) {
                Log.w(TAG, "Ignoring setInputMethod of token: " + token);
                return;
            }
            long ident = Binder.clearCallingIdentity();
            try {
                setInputMethodLocked(id);
            } finally {
                Binder.restoreCallingIdentity(ident);
            }
        }
    }

    public void hideMySoftInput(IBinder token, int flags) {
        synchronized (this.mMethodMap) {
            if (token != null) {
                if (this.mCurToken == token) {
                    long ident = Binder.clearCallingIdentity();
                    try {
                        hideCurrentInputLocked(flags, null);
                        return;
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                }
            }
            Log.w(TAG, "Ignoring hideInputMethod of token: " + token);
        }
    }

    public void showMySoftInput(IBinder token, int flags) {
        synchronized (this.mMethodMap) {
            if (token != null) {
                if (this.mCurToken == token) {
                    long ident = Binder.clearCallingIdentity();
                    try {
                        showCurrentInputLocked(flags, null);
                        return;
                    } finally {
                        Binder.restoreCallingIdentity(ident);
                    }
                }
            }
            Log.w(TAG, "Ignoring hideInputMethod of token: " + token);
        }
    }

    void setEnabledSessionInMainThread(SessionState session) {
        if (this.mEnabledSession != session) {
            if (this.mEnabledSession != null) {
                try {
                    this.mEnabledSession.method.setSessionEnabled(this.mEnabledSession.session, DEBUG);
                } catch (RemoteException e) {
                }
            }
            this.mEnabledSession = session;
            try {
                session.method.setSessionEnabled(session.session, true);
            } catch (RemoteException e2) {
            }
        }
    }

    @Override // android.os.Handler.Callback
    public boolean handleMessage(Message msg) {
        switch (msg.what) {
            case 1:
                showInputMethodMenu();
                return true;
            case MSG_UNBIND_INPUT /* 1000 */:
                try {
                    ((IInputMethod) msg.obj).unbindInput();
                } catch (RemoteException e) {
                }
                return true;
            case MSG_BIND_INPUT /* 1010 */:
                HandlerCaller.SomeArgs args = (HandlerCaller.SomeArgs) msg.obj;
                try {
                    ((IInputMethod) args.arg1).bindInput((InputBinding) args.arg2);
                } catch (RemoteException e2) {
                }
                return true;
            case MSG_SHOW_SOFT_INPUT /* 1020 */:
                HandlerCaller.SomeArgs args2 = (HandlerCaller.SomeArgs) msg.obj;
                try {
                    ((IInputMethod) args2.arg1).showSoftInput(msg.arg1, (ResultReceiver) args2.arg2);
                } catch (RemoteException e3) {
                }
                return true;
            case MSG_HIDE_SOFT_INPUT /* 1030 */:
                HandlerCaller.SomeArgs args3 = (HandlerCaller.SomeArgs) msg.obj;
                try {
                    ((IInputMethod) args3.arg1).hideSoftInput(0, (ResultReceiver) args3.arg2);
                } catch (RemoteException e4) {
                }
                return true;
            case MSG_ATTACH_TOKEN /* 1040 */:
                HandlerCaller.SomeArgs args4 = (HandlerCaller.SomeArgs) msg.obj;
                try {
                    ((IInputMethod) args4.arg1).attachToken((IBinder) args4.arg2);
                } catch (RemoteException e5) {
                }
                return true;
            case MSG_CREATE_SESSION /* 1050 */:
                HandlerCaller.SomeArgs args5 = (HandlerCaller.SomeArgs) msg.obj;
                try {
                    ((IInputMethod) args5.arg1).createSession((IInputMethodCallback) args5.arg2);
                } catch (RemoteException e6) {
                }
                return true;
            case MSG_START_INPUT /* 2000 */:
                HandlerCaller.SomeArgs args6 = (HandlerCaller.SomeArgs) msg.obj;
                try {
                    SessionState session = (SessionState) args6.arg1;
                    setEnabledSessionInMainThread(session);
                    session.method.startInput((IInputContext) args6.arg2, (EditorInfo) args6.arg3);
                } catch (RemoteException e7) {
                }
                return true;
            case MSG_RESTART_INPUT /* 2010 */:
                HandlerCaller.SomeArgs args7 = (HandlerCaller.SomeArgs) msg.obj;
                try {
                    SessionState session2 = (SessionState) args7.arg1;
                    setEnabledSessionInMainThread(session2);
                    session2.method.restartInput((IInputContext) args7.arg2, (EditorInfo) args7.arg3);
                } catch (RemoteException e8) {
                }
                return true;
            case MSG_UNBIND_METHOD /* 3000 */:
                try {
                    ((IInputMethodClient) msg.obj).onUnbindMethod(msg.arg1);
                } catch (RemoteException e9) {
                }
                return true;
            case MSG_BIND_METHOD /* 3010 */:
                HandlerCaller.SomeArgs args8 = (HandlerCaller.SomeArgs) msg.obj;
                try {
                    ((IInputMethodClient) args8.arg1).onBindMethod((InputBindResult) args8.arg2);
                } catch (RemoteException e10) {
                    Log.w(TAG, "Client died receiving input method " + args8.arg2);
                }
                return true;
            default:
                return DEBUG;
        }
    }

    void buildInputMethodListLocked(ArrayList<InputMethodInfo> list, HashMap<String, InputMethodInfo> map) {
        list.clear();
        map.clear();
        PackageManager pm = this.mContext.getPackageManager();
        List<ResolveInfo> services = pm.queryIntentServices(new Intent("android.view.InputMethod"), 128);
        for (int i = 0; i < services.size(); i++) {
            ResolveInfo ri = services.get(i);
            ServiceInfo si = ri.serviceInfo;
            ComponentName compName = new ComponentName(si.packageName, si.name);
            if ("android.permission.BIND_INPUT_METHOD".equals(si.permission)) {
                try {
                    InputMethodInfo p = new InputMethodInfo(this.mContext, ri);
                    list.add(p);
                    map.put(p.getId(), p);
                } catch (IOException e) {
                    Log.w(TAG, "Unable to load input method " + compName, e);
                } catch (XmlPullParserException e2) {
                    Log.w(TAG, "Unable to load input method " + compName, e2);
                }
            } else {
                Log.w(TAG, "Skipping input method " + compName + ": it does not require the permission android.permission.BIND_INPUT_METHOD");
            }
        }
    }

    void showInputMethodMenu() {
        hideInputMethodMenu();
        Context context = this.mContext;
        PackageManager pm = context.getPackageManager();
        String lastInputMethodId = Settings.Secure.getString(context.getContentResolver(), "default_input_method");
        List<InputMethodInfo> immis = getEnabledInputMethodList();
        int N = immis == null ? 0 : immis.size();
        this.mItems = new CharSequence[N];
        this.mIms = new InputMethodInfo[N];
        for (int i = 0; i < N; i++) {
            InputMethodInfo property = immis.get(i);
            this.mItems[i] = property.loadLabel(pm);
            this.mIms[i] = property;
        }
        int checkedItem = 0;
        int i2 = 0;
        while (true) {
            if (i2 >= N) {
                break;
            }
            if (!this.mIms[i2].getId().equals(lastInputMethodId)) {
                i2++;
            } else {
                checkedItem = i2;
                break;
            }
        }
        new DialogInterface.OnClickListener() { // from class: com.android.server.InputMethodManagerService.2
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialog, int which) {
                InputMethodManagerService.this.hideInputMethodMenu();
            }
        };
        TypedArray a = context.obtainStyledAttributes(null, R.styleable.DialogPreference, android.R.attr.alertDialogStyle, 0);
        this.mDialogBuilder = new AlertDialog.Builder(context).setTitle(android.R.string.config_secondaryDisplayShape).setOnCancelListener(new DialogInterface.OnCancelListener() { // from class: com.android.server.InputMethodManagerService.3
            @Override // android.content.DialogInterface.OnCancelListener
            public void onCancel(DialogInterface dialog) {
                InputMethodManagerService.this.hideInputMethodMenu();
            }
        }).setIcon(a.getDrawable(0));
        a.recycle();
        this.mDialogBuilder.setSingleChoiceItems(this.mItems, checkedItem, new DialogInterface.OnClickListener() { // from class: com.android.server.InputMethodManagerService.4
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialog, int which) {
                synchronized (InputMethodManagerService.this.mMethodMap) {
                    InputMethodInfo im = InputMethodManagerService.this.mIms[which];
                    InputMethodManagerService.this.hideInputMethodMenu();
                    InputMethodManagerService.this.setInputMethodLocked(im.getId());
                }
            }
        });
        synchronized (this.mMethodMap) {
            this.mSwitchingDialog = this.mDialogBuilder.create();
            this.mSwitchingDialog.getWindow().setType(2012);
            this.mSwitchingDialog.show();
        }
    }

    void hideInputMethodMenu() {
        synchronized (this.mMethodMap) {
            hideInputMethodMenuLocked();
        }
    }

    void hideInputMethodMenuLocked() {
        if (this.mSwitchingDialog != null) {
            this.mSwitchingDialog.dismiss();
            this.mSwitchingDialog = null;
        }
        this.mDialogBuilder = null;
        this.mItems = null;
        this.mIms = null;
    }

    public boolean setInputMethodEnabled(String id, boolean enabled) {
        synchronized (this.mMethodMap) {
            if (this.mContext.checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != 0) {
                throw new SecurityException("Requires permission android.permission.WRITE_SECURE_SETTINGS");
            }
            long ident = Binder.clearCallingIdentity();
            try {
                InputMethodInfo imm = this.mMethodMap.get(id);
                if (imm == null && imm == null) {
                    throw new IllegalArgumentException("Unknown id: " + this.mCurMethodId);
                }
                StringBuilder builder = new StringBuilder(256);
                boolean removed = DEBUG;
                String firstId = null;
                String enabledStr = Settings.Secure.getString(this.mContext.getContentResolver(), "enabled_input_methods");
                if (enabledStr != null) {
                    TextUtils.SimpleStringSplitter splitter = this.mStringColonSplitter;
                    splitter.setString(enabledStr);
                    while (splitter.hasNext()) {
                        String curId = splitter.next();
                        if (curId.equals(id)) {
                            if (enabled) {
                                return true;
                            }
                            removed = true;
                        } else if (!enabled) {
                            if (firstId == null) {
                                firstId = curId;
                            }
                            if (builder.length() > 0) {
                                builder.append(':');
                            }
                            builder.append(curId);
                        }
                    }
                }
                if (enabled) {
                    Settings.Secure.putString(this.mContext.getContentResolver(), "enabled_input_methods", (enabledStr == null || enabledStr.length() == 0) ? id : enabledStr + ':' + id);
                    return DEBUG;
                }
                if (!removed) {
                    return DEBUG;
                }
                Settings.Secure.putString(this.mContext.getContentResolver(), "enabled_input_methods", builder.toString());
                String selId = Settings.Secure.getString(this.mContext.getContentResolver(), "default_input_method");
                if (id.equals(selId)) {
                    Settings.Secure.putString(this.mContext.getContentResolver(), "default_input_method", firstId != null ? firstId : "");
                }
                return true;
            } finally {
                Binder.restoreCallingIdentity(ident);
            }
        }
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        ClientState client;
        IInputMethod method;
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump InputMethodManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        Printer p = new PrintWriterPrinter(pw);
        synchronized (this.mMethodMap) {
            p.println("Current Input Method Manager state:");
            int N = this.mMethodList.size();
            p.println("  Input Methods:");
            for (int i = 0; i < N; i++) {
                InputMethodInfo info = this.mMethodList.get(i);
                p.println("  InputMethod #" + i + ":");
                info.dump(p, "    ");
            }
            p.println("  Clients:");
            for (ClientState ci : this.mClients.values()) {
                p.println("  Client " + ci + ":");
                p.println("    client=" + ci.client);
                p.println("    inputContext=" + ci.inputContext);
                p.println("    sessionRequested=" + ci.sessionRequested);
                p.println("    curSession=" + ci.curSession);
            }
            p.println("  mInputMethodIcon=" + this.mInputMethodIcon);
            p.println("  mInputMethodData=" + this.mInputMethodData);
            p.println("  mCurMethodId=" + this.mCurMethodId);
            client = this.mCurClient;
            p.println("  mCurClient=" + client + " mCurSeq=" + this.mCurSeq);
            p.println("  mCurFocusedWindow=" + this.mCurFocusedWindow);
            p.println("  mCurId=" + this.mCurId + " mHaveConnect=" + this.mHaveConnection + " mBoundToMethod=" + this.mBoundToMethod);
            p.println("  mCurToken=" + this.mCurToken);
            p.println("  mCurIntent=" + this.mCurIntent);
            method = this.mCurMethod;
            p.println("  mCurMethod=" + this.mCurMethod);
            p.println("  mEnabledSession=" + this.mEnabledSession);
            p.println("  mShowRequested=" + this.mShowRequested + " mShowExplicitlyRequested=" + this.mShowExplicitlyRequested + " mShowForced=" + this.mShowForced + " mInputShown=" + this.mInputShown);
            p.println("  mScreenOn=" + this.mScreenOn);
        }
        if (client != null) {
            p.println(" ");
            pw.flush();
            try {
                client.client.asBinder().dump(fd, args);
            } catch (RemoteException e) {
                p.println("Input method client dead: " + e);
            }
        }
        if (method != null) {
            p.println(" ");
            pw.flush();
            try {
                method.asBinder().dump(fd, args);
            } catch (RemoteException e2) {
                p.println("Input method service dead: " + e2);
            }
        }
    }
}
