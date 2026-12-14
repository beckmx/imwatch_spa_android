package com.android.server;

import android.R;
import android.app.ActivityManagerNative;
import android.app.IActivityManager;
import android.content.Context;
import android.content.res.CompatibilityInfo;
import android.content.res.Configuration;
import android.graphics.Matrix;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Region;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.os.Process;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.os.TokenWatcher;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.EventLog;
import android.util.Log;
import android.util.SparseIntArray;
import android.view.Display;
import android.view.Gravity;
import android.view.IApplicationToken;
import android.view.IOnKeyguardExitResult;
import android.view.IRotationWatcher;
import android.view.IWindow;
import android.view.IWindowManager;
import android.view.IWindowSession;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.RawInputEvent;
import android.view.Surface;
import android.view.SurfaceSession;
import android.view.View;
import android.view.WindowManager;
import android.view.WindowManagerPolicy;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.animation.Transformation;
import com.android.internal.app.IBatteryStats;
import com.android.internal.policy.PolicyManager;
import com.android.internal.view.IInputContext;
import com.android.internal.view.IInputMethodClient;
import com.android.internal.view.IInputMethodManager;
import com.android.server.AttributeCache;
import com.android.server.KeyInputQueue;
import com.android.server.Watchdog;
import com.android.server.am.BatteryStatsService;
import java.io.BufferedWriter;
import java.io.FileDescriptor;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/* loaded from: classes.dex */
public class WindowManagerService extends IWindowManager.Stub implements Watchdog.Monitor {
    static final boolean BLUR = true;
    private static final float CHEEK_THRESHOLD = 0.6f;
    static final boolean DEBUG = false;
    static final boolean DEBUG_ANIM = false;
    static final boolean DEBUG_APP_TRANSITIONS = false;
    static final boolean DEBUG_FOCUS = false;
    static final boolean DEBUG_INPUT = false;
    static final boolean DEBUG_INPUT_METHOD = false;
    static final boolean DEBUG_LAYERS = false;
    static final boolean DEBUG_ORIENTATION = false;
    static final boolean DEBUG_REORDER = false;
    static final boolean DEBUG_STARTING_WINDOW = false;
    static final boolean DEBUG_VISIBILITY = false;
    static final int DEFAULT_DIM_DURATION = 200;
    static final int DEFAULT_FADE_IN_OUT_DURATION = 400;
    static final int DIM_DURATION_MULTIPLIER = 6;
    private static final int EVENT_CHEEK = 0;
    private static final int EVENT_IGNORE_DURATION = 300;
    private static final int EVENT_NONE = 0;
    private static final int EVENT_UNKNOWN = 0;
    static final int INJECT_FAILED = 0;
    static final int INJECT_NO_PERMISSION = -1;
    static final int INJECT_SUCCEEDED = 1;
    static final int KEY_REPEAT_DELAY = 50;
    static final int KEY_REPEAT_FIRST_DELAY = 750;
    static final int LOG_WM_NO_SURFACE_MEMORY = 31000;
    static final int MAX_ANIMATION_DURATION = 10000;
    static final int MIN_TIME_BETWEEN_USERACTIVITIES = 1000;
    static final boolean PROFILE_ORIENTATION = false;
    static final boolean SHOW_TRANSACTIONS = false;
    private static final String SYSTEM_DEBUGGABLE = "ro.debuggable";
    private static final String SYSTEM_SECURE = "ro.secure";
    static final String TAG = "WindowManager";
    static final int TYPE_LAYER_MULTIPLIER = 10000;
    static final int TYPE_LAYER_OFFSET = 1000;
    static final int UPDATE_FOCUS_NORMAL = 0;
    static final int UPDATE_FOCUS_PLACING_SURFACES = 2;
    static final int UPDATE_FOCUS_WILL_ASSIGN_LAYERS = 1;
    static final int UPDATE_FOCUS_WILL_PLACE_SURFACES = 3;
    static final int WINDOW_LAYER_MULTIPLIER = 5;
    static final boolean localLOGV = false;
    static final Animation sDummyAnimation = new DummyAnimation();
    final IActivityManager mActivityManager;
    boolean mAnimationPending;
    final ArrayList<AppWindowToken> mAppTokens;
    boolean mAppTransitionReady;
    boolean mAppTransitionTimeout;
    int mAppsFreezingScreen;
    boolean mBackgroundFillerShown;
    Surface mBackgroundFillerSurface;
    final IBatteryStats mBatteryStats;
    boolean mBlurShown;
    Surface mBlurSurface;
    final ArrayList<AppWindowToken> mClosingApps;
    Rect mCompatibleScreenFrame;
    final Context mContext;
    WindowState mCurrentFocus;
    final ArrayList<WindowState> mDestroySurface;
    private DimAnimator mDimAnimator;
    Display mDisplay;
    boolean mDisplayEnabled;
    boolean mDisplayFrozen;
    private float mEventSize;
    private int mEventState;
    final ArrayList<AppWindowToken> mExitingAppTokens;
    final ArrayList<WindowToken> mExitingTokens;
    boolean mFatTouch;
    final ArrayList<AppWindowToken> mFinishedStarting;
    AppWindowToken mFocusedApp;
    ArrayList<WindowState> mForceRemoves;
    int mForcedAppOrientation;
    long mFreezeGcPending;
    SurfaceSession mFxSession;
    H mH;
    final boolean mHaveInputMethods;
    Session mHoldingScreenOn;
    private boolean mInLayout;
    boolean mInTouchMode;
    int mInputMethodAnimLayerAdjustment;
    final ArrayList<WindowState> mInputMethodDialogs;
    IInputMethodManager mInputMethodManager;
    WindowState mInputMethodTarget;
    boolean mInputMethodTargetWaitingAnim;
    WindowState mInputMethodWindow;
    final InputDispatcherThread mInputThread;
    final KeyWaiter mKeyWaiter;
    final TokenWatcher mKeyguardDisabled;
    long mLastBatteryStatsCallTime;
    WindowState mLastFocus;
    int mLastRotationFlags;
    long mLastTouchEventTime;
    int mLastTouchEventType;
    long mLastUserActivityCallTime;
    boolean mLayoutNeeded;
    final boolean mLimitedAlphaCompositing;
    ArrayList<WindowState> mLosingFocus;
    int mMinWaitTimeBetweenTouchEvents;
    int mNextAppTransition;
    final ArrayList<AppWindowToken> mOpeningApps;
    final ArrayList<WindowState> mPendingRemove;
    final WindowManagerPolicy mPolicy;
    PowerManagerService mPowerManager;
    final KeyQ mQueue;
    int mRequestedRotation;
    final ArrayList<WindowState> mResizingWindows;
    int mRotation;
    ArrayList<IRotationWatcher> mRotationWatchers;
    boolean mSafeMode;
    PowerManager.WakeLock mScreenFrozenLock;
    int mScreenLayout;
    final HashSet<Session> mSessions;
    boolean mSkipAppTransitionAnimation;
    boolean mStartingIconInTransition;
    boolean mSystemBooted;
    final Configuration mTempConfiguration;
    final Rect mTempRect;
    final float[] mTmpFloats;
    final ArrayList<WindowToken> mTokenList;
    final HashMap<IBinder, WindowToken> mTokenMap;
    int mTransactionSequence;
    float mTransitionAnimationScale;
    WindowState mUpcomingInputMethodTarget;
    private ViewServer mViewServer;
    private boolean mWaitingUntilKeyguardReenabled;
    float mWindowAnimationScale;
    final HashMap<IBinder, WindowState> mWindowMap;
    final ArrayList mWindows;
    boolean mWindowsFreezingScreen;

    public static WindowManagerService main(Context context, PowerManagerService pm, boolean haveInputMethods) {
        WMThread thr = new WMThread(context, pm, haveInputMethods);
        thr.start();
        synchronized (thr) {
            while (thr.mService == null) {
                try {
                    thr.wait();
                } catch (InterruptedException e) {
                }
            }
        }
        return thr.mService;
    }

    static class WMThread extends Thread {
        private final Context mContext;
        private final boolean mHaveInputMethods;
        private final PowerManagerService mPM;
        WindowManagerService mService;

        public WMThread(Context context, PowerManagerService pm, boolean haveInputMethods) {
            super(WindowManagerService.TAG);
            this.mContext = context;
            this.mPM = pm;
            this.mHaveInputMethods = haveInputMethods;
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            Looper.prepare();
            WindowManagerService s = new WindowManagerService(this.mContext, this.mPM, this.mHaveInputMethods);
            Process.setThreadPriority(-4);
            synchronized (this) {
                this.mService = s;
                notifyAll();
            }
            Looper.loop();
        }
    }

    static class PolicyThread extends Thread {
        private final Context mContext;
        private final PowerManagerService mPM;
        private final WindowManagerPolicy mPolicy;
        boolean mRunning;
        private final WindowManagerService mService;

        public PolicyThread(WindowManagerPolicy policy, WindowManagerService service, Context context, PowerManagerService pm) {
            super("WindowManagerPolicy");
            this.mRunning = false;
            this.mPolicy = policy;
            this.mService = service;
            this.mContext = context;
            this.mPM = pm;
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            Looper.prepare();
            Process.setThreadPriority(-2);
            this.mPolicy.init(this.mContext, this.mService, this.mPM);
            synchronized (this) {
                this.mRunning = WindowManagerService.BLUR;
                notifyAll();
            }
            Looper.loop();
        }
    }

    private WindowManagerService(Context context, PowerManagerService pm, boolean haveInputMethods) {
        this.mMinWaitTimeBetweenTouchEvents = 28;
        this.mLastTouchEventTime = 0L;
        this.mLastTouchEventType = 0;
        this.mLastUserActivityCallTime = 0L;
        this.mLastBatteryStatsCallTime = 0L;
        this.mWaitingUntilKeyguardReenabled = false;
        this.mKeyguardDisabled = new TokenWatcher(new Handler(), "WindowManagerService.mKeyguardDisabled") { // from class: com.android.server.WindowManagerService.1
            @Override // android.os.TokenWatcher
            public void acquired() {
                WindowManagerService.this.mPolicy.enableKeyguard(false);
            }

            @Override // android.os.TokenWatcher
            public void released() {
                synchronized (WindowManagerService.this.mKeyguardDisabled) {
                    WindowManagerService.this.mPolicy.enableKeyguard(WindowManagerService.BLUR);
                    WindowManagerService.this.mWaitingUntilKeyguardReenabled = false;
                    WindowManagerService.this.mKeyguardDisabled.notifyAll();
                }
            }
        };
        this.mPolicy = PolicyManager.makeNewWindowManager();
        this.mSessions = new HashSet<>();
        this.mWindowMap = new HashMap<>();
        this.mTokenMap = new HashMap<>();
        this.mTokenList = new ArrayList<>();
        this.mExitingTokens = new ArrayList<>();
        this.mAppTokens = new ArrayList<>();
        this.mExitingAppTokens = new ArrayList<>();
        this.mFinishedStarting = new ArrayList<>();
        this.mWindows = new ArrayList();
        this.mResizingWindows = new ArrayList<>();
        this.mPendingRemove = new ArrayList<>();
        this.mDestroySurface = new ArrayList<>();
        this.mLosingFocus = new ArrayList<>();
        this.mDimAnimator = null;
        this.mTransactionSequence = 0;
        this.mTmpFloats = new float[9];
        this.mDisplayEnabled = false;
        this.mSystemBooted = false;
        this.mRotation = 0;
        this.mRequestedRotation = 0;
        this.mForcedAppOrientation = -1;
        this.mRotationWatchers = new ArrayList<>();
        this.mLayoutNeeded = BLUR;
        this.mAnimationPending = false;
        this.mDisplayFrozen = false;
        this.mWindowsFreezingScreen = false;
        this.mFreezeGcPending = 0L;
        this.mAppsFreezingScreen = 0;
        this.mNextAppTransition = 0;
        this.mAppTransitionReady = false;
        this.mAppTransitionTimeout = false;
        this.mStartingIconInTransition = false;
        this.mSkipAppTransitionAnimation = false;
        this.mOpeningApps = new ArrayList<>();
        this.mClosingApps = new ArrayList<>();
        this.mFatTouch = false;
        this.mH = new H();
        this.mCurrentFocus = null;
        this.mLastFocus = null;
        this.mInputMethodTarget = null;
        this.mUpcomingInputMethodTarget = null;
        this.mInputMethodWindow = null;
        this.mInputMethodDialogs = new ArrayList<>();
        this.mFocusedApp = null;
        this.mWindowAnimationScale = 1.0f;
        this.mTransitionAnimationScale = 1.0f;
        this.mKeyWaiter = new KeyWaiter();
        this.mInTouchMode = false;
        this.mTempRect = new Rect();
        this.mTempConfiguration = new Configuration();
        this.mScreenLayout = 0;
        this.mCompatibleScreenFrame = new Rect();
        this.mBackgroundFillerSurface = null;
        this.mBackgroundFillerShown = false;
        this.mEventState = 0;
        this.mInLayout = false;
        this.mContext = context;
        this.mHaveInputMethods = haveInputMethods;
        this.mLimitedAlphaCompositing = context.getResources().getBoolean(R.mipmap.sym_def_app_icon);
        this.mPowerManager = pm;
        this.mPowerManager.setPolicy(this.mPolicy);
        PowerManager pmc = (PowerManager) context.getSystemService("power");
        this.mScreenFrozenLock = pmc.newWakeLock(1, "SCREEN_FROZEN");
        this.mScreenFrozenLock.setReferenceCounted(false);
        this.mActivityManager = ActivityManagerNative.getDefault();
        this.mBatteryStats = BatteryStatsService.getService();
        this.mWindowAnimationScale = Settings.System.getFloat(context.getContentResolver(), "window_animation_scale", this.mWindowAnimationScale);
        this.mTransitionAnimationScale = Settings.System.getFloat(context.getContentResolver(), "transition_animation_scale", this.mTransitionAnimationScale);
        int max_events_per_sec = 35;
        try {
            max_events_per_sec = Integer.parseInt(SystemProperties.get("windowsmgr.max_events_per_sec"));
            if (max_events_per_sec < 1) {
                max_events_per_sec = 35;
            }
        } catch (NumberFormatException e) {
        }
        this.mMinWaitTimeBetweenTouchEvents = 1000 / max_events_per_sec;
        this.mQueue = new KeyQ();
        this.mInputThread = new InputDispatcherThread();
        PolicyThread thr = new PolicyThread(this.mPolicy, this, context, pm);
        thr.start();
        synchronized (thr) {
            while (!thr.mRunning) {
                try {
                    thr.wait();
                } catch (InterruptedException e2) {
                }
            }
        }
        this.mInputThread.start();
        Watchdog.getInstance().addMonitor(this);
    }

    public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        try {
            return super.onTransact(code, data, reply, flags);
        } catch (RuntimeException e) {
            if (!(e instanceof SecurityException)) {
                Log.e(TAG, "Window Manager Crash", e);
            }
            throw e;
        }
    }

    private void placeWindowAfter(Object pos, WindowState window) {
        int i = this.mWindows.indexOf(pos);
        this.mWindows.add(i + 1, window);
    }

    private void placeWindowBefore(Object pos, WindowState window) {
        int i = this.mWindows.indexOf(pos);
        this.mWindows.add(i, window);
    }

    private int findIdxBasedOnAppTokens(WindowState win) {
        ArrayList localmWindows = this.mWindows;
        int jmax = localmWindows.size();
        if (jmax == 0) {
            return -1;
        }
        for (int j = jmax - 1; j >= 0; j--) {
            WindowState wentry = (WindowState) localmWindows.get(j);
            if (wentry.mAppToken == win.mAppToken) {
                return j;
            }
        }
        return -1;
    }

    private void addWindowToListInOrderLocked(WindowState win, boolean addToToken) {
        Object obj;
        int NC;
        Object obj2;
        Object obj3;
        IWindow iWindow = win.mClient;
        WindowToken token = win.mToken;
        ArrayList localmWindows = this.mWindows;
        int N = localmWindows.size();
        Object attached = win.mAttachedWindow;
        if (attached == null) {
            int tokenWindowsPos = token.windows.size();
            if (token.appWindowToken != null) {
                int index = tokenWindowsPos - 1;
                if (index >= 0) {
                    if (win.mAttrs.type == 1) {
                        placeWindowBefore(token.windows.get(0), win);
                        tokenWindowsPos = 0;
                    } else {
                        AppWindowToken atoken = win.mAppToken;
                        if (atoken != null && token.windows.get(index) == atoken.startingWindow) {
                            placeWindowBefore(token.windows.get(index), win);
                            tokenWindowsPos--;
                        } else {
                            int newIdx = findIdxBasedOnAppTokens(win);
                            if (newIdx != -1) {
                                localmWindows.add(newIdx + 1, win);
                            }
                        }
                    }
                } else {
                    int i = this.mAppTokens.size() - 1;
                    Object obj4 = null;
                    while (true) {
                        if (i < 0) {
                            break;
                        }
                        AppWindowToken t = this.mAppTokens.get(i);
                        if (t == token) {
                            i--;
                            break;
                        }
                        if (t.windows.size() > 0) {
                            Object pos = t.windows.get(0);
                            obj3 = pos;
                        } else {
                            obj3 = obj4;
                        }
                        i--;
                        obj4 = obj3;
                    }
                    if (obj4 != null) {
                        WindowToken atoken2 = this.mTokenMap.get(((WindowState) obj4).mClient.asBinder());
                        if (atoken2 != null && atoken2.windows.size() > 0) {
                            WindowState bottom = atoken2.windows.get(0);
                            if (bottom.mSubLayer < 0) {
                                obj2 = bottom;
                                placeWindowBefore(obj2, win);
                            }
                        }
                        obj2 = obj4;
                        placeWindowBefore(obj2, win);
                    } else {
                        while (true) {
                            if (i < 0) {
                                break;
                            }
                            AppWindowToken t2 = this.mAppTokens.get(i);
                            int NW = t2.windows.size();
                            if (NW > 0) {
                                Object pos2 = t2.windows.get(NW - 1);
                                obj4 = pos2;
                                break;
                            }
                            i--;
                        }
                        if (obj4 != null) {
                            WindowToken atoken3 = this.mTokenMap.get(((WindowState) obj4).mClient.asBinder());
                            if (atoken3 != null && (NC = atoken3.windows.size()) > 0) {
                                WindowState top = atoken3.windows.get(NC - 1);
                                if (top.mSubLayer >= 0) {
                                    obj = top;
                                    placeWindowAfter(obj, win);
                                }
                            }
                            obj = obj4;
                            placeWindowAfter(obj, win);
                        } else {
                            int myLayer = win.mBaseLayer;
                            int i2 = 0;
                            while (i2 < N && ((WindowState) localmWindows.get(i2)).mBaseLayer <= myLayer) {
                                i2++;
                            }
                            localmWindows.add(i2, win);
                        }
                    }
                }
            } else {
                int myLayer2 = win.mBaseLayer;
                int i3 = N - 1;
                while (true) {
                    if (i3 < 0) {
                        break;
                    }
                    if (((WindowState) localmWindows.get(i3)).mBaseLayer > myLayer2) {
                        i3--;
                    } else {
                        i3++;
                        break;
                    }
                }
                if (i3 < 0) {
                    i3 = 0;
                }
                localmWindows.add(i3, win);
            }
            if (addToToken) {
                token.windows.add(tokenWindowsPos, win);
            }
        } else {
            int NA = token.windows.size();
            int sublayer = win.mSubLayer;
            int largestSublayer = Integer.MIN_VALUE;
            Object windowWithLargestSublayer = null;
            int i4 = 0;
            while (true) {
                if (i4 >= NA) {
                    break;
                }
                WindowState w = token.windows.get(i4);
                int wSublayer = w.mSubLayer;
                if (wSublayer >= largestSublayer) {
                    largestSublayer = wSublayer;
                    windowWithLargestSublayer = w;
                }
                if (sublayer < 0) {
                    if (wSublayer < sublayer) {
                        i4++;
                    } else {
                        if (addToToken) {
                            token.windows.add(i4, win);
                        }
                        placeWindowBefore(wSublayer >= 0 ? attached : w, win);
                    }
                } else if (wSublayer <= sublayer) {
                    i4++;
                } else {
                    if (addToToken) {
                        token.windows.add(i4, win);
                    }
                    placeWindowBefore(w, win);
                }
            }
            if (i4 >= NA) {
                if (addToToken) {
                    token.windows.add(win);
                }
                if (sublayer < 0) {
                    placeWindowBefore(attached, win);
                } else {
                    placeWindowAfter(largestSublayer >= 0 ? windowWithLargestSublayer : attached, win);
                }
            }
        }
        if (win.mAppToken != null && addToToken) {
            win.mAppToken.allAppWindows.add(win);
        }
    }

    static boolean canBeImeTarget(WindowState w) {
        int fl = w.mAttrs.flags & 131080;
        if (fl == 0 || fl == 131080) {
            return w.isVisibleOrAdding();
        }
        return false;
    }

    int findDesiredInputMethodWindowIndexLocked(boolean willMove) {
        WindowState curTarget;
        ArrayList localmWindows = this.mWindows;
        int N = localmWindows.size();
        WindowState w = null;
        int i = N;
        while (true) {
            if (i <= 0) {
                break;
            }
            i--;
            w = (WindowState) localmWindows.get(i);
            if (canBeImeTarget(w)) {
                if (!willMove && w.mAttrs.type == 3 && i > 0) {
                    WindowState wb = (WindowState) localmWindows.get(i - 1);
                    if (wb.mAppToken == w.mAppToken && canBeImeTarget(wb)) {
                        i--;
                        w = wb;
                    }
                }
            }
        }
        this.mUpcomingInputMethodTarget = w;
        if (willMove && w != null && (curTarget = this.mInputMethodTarget) != null && curTarget.mAppToken != null) {
            AppWindowToken token = curTarget.mAppToken;
            WindowState highestTarget = null;
            int highestPos = 0;
            if (token.animating || token.animation != null) {
                for (int pos = localmWindows.indexOf(curTarget); pos >= 0; pos--) {
                    WindowState win = (WindowState) localmWindows.get(pos);
                    if (win.mAppToken != token) {
                        break;
                    }
                    if (!win.mRemoved && (highestTarget == null || win.mAnimLayer > highestTarget.mAnimLayer)) {
                        highestTarget = win;
                        highestPos = pos;
                    }
                }
            }
            if (highestTarget != null) {
                if (this.mNextAppTransition != 0) {
                    this.mInputMethodTargetWaitingAnim = BLUR;
                    this.mInputMethodTarget = highestTarget;
                    return highestPos + 1;
                }
                if (highestTarget.isAnimating() && highestTarget.mAnimLayer > w.mAnimLayer) {
                    this.mInputMethodTarget = highestTarget;
                    return highestPos + 1;
                }
            }
        }
        if (w != null) {
            if (willMove) {
                RuntimeException e = new RuntimeException();
                e.fillInStackTrace();
                this.mInputMethodTarget = w;
                if (w.mAppToken != null) {
                    setInputMethodAnimLayerAdjustment(w.mAppToken.animLayerAdjustment);
                } else {
                    setInputMethodAnimLayerAdjustment(0);
                }
            }
            return i + 1;
        }
        if (willMove) {
            RuntimeException e2 = new RuntimeException();
            e2.fillInStackTrace();
            this.mInputMethodTarget = null;
            setInputMethodAnimLayerAdjustment(0);
        }
        return -1;
    }

    void addInputMethodWindowToListLocked(WindowState win) {
        int pos = findDesiredInputMethodWindowIndexLocked(BLUR);
        if (pos >= 0) {
            win.mTargetAppToken = this.mInputMethodTarget.mAppToken;
            this.mWindows.add(pos, win);
            moveInputMethodDialogsLocked(pos + 1);
        } else {
            win.mTargetAppToken = null;
            addWindowToListInOrderLocked(win, BLUR);
            moveInputMethodDialogsLocked(pos);
        }
    }

    void setInputMethodAnimLayerAdjustment(int adj) {
        this.mInputMethodAnimLayerAdjustment = adj;
        WindowState imw = this.mInputMethodWindow;
        if (imw != null) {
            imw.mAnimLayer = imw.mLayer + adj;
            int wi = imw.mChildWindows.size();
            while (wi > 0) {
                wi--;
                WindowState cw = (WindowState) imw.mChildWindows.get(wi);
                cw.mAnimLayer = cw.mLayer + adj;
            }
        }
        int di = this.mInputMethodDialogs.size();
        while (di > 0) {
            di--;
            WindowState imw2 = this.mInputMethodDialogs.get(di);
            imw2.mAnimLayer = imw2.mLayer + adj;
        }
    }

    private int tmpRemoveWindowLocked(int interestingPos, WindowState win) {
        int wpos = this.mWindows.indexOf(win);
        if (wpos >= 0) {
            if (wpos < interestingPos) {
                interestingPos--;
            }
            this.mWindows.remove(wpos);
            int NC = win.mChildWindows.size();
            while (NC > 0) {
                NC--;
                WindowState cw = (WindowState) win.mChildWindows.get(NC);
                int cpos = this.mWindows.indexOf(cw);
                if (cpos >= 0) {
                    if (cpos < interestingPos) {
                        interestingPos--;
                    }
                    this.mWindows.remove(cpos);
                }
            }
        }
        return interestingPos;
    }

    private void reAddWindowToListInOrderLocked(WindowState win) {
        addWindowToListInOrderLocked(win, false);
        int wpos = this.mWindows.indexOf(win);
        if (wpos >= 0) {
            this.mWindows.remove(wpos);
            reAddWindowLocked(wpos, win);
        }
    }

    void logWindowList(String prefix) {
        int N = this.mWindows.size();
        while (N > 0) {
            N--;
            Log.v(TAG, prefix + "#" + N + ": " + this.mWindows.get(N));
        }
    }

    void moveInputMethodDialogsLocked(int pos) {
        ArrayList<WindowState> dialogs = this.mInputMethodDialogs;
        int N = dialogs.size();
        for (int i = 0; i < N; i++) {
            pos = tmpRemoveWindowLocked(pos, dialogs.get(i));
        }
        if (pos >= 0) {
            AppWindowToken targetAppToken = this.mInputMethodTarget.mAppToken;
            if (pos < this.mWindows.size()) {
                WindowState wp = (WindowState) this.mWindows.get(pos);
                if (wp == this.mInputMethodWindow) {
                    pos++;
                }
            }
            for (int i2 = 0; i2 < N; i2++) {
                WindowState win = dialogs.get(i2);
                win.mTargetAppToken = targetAppToken;
                pos = reAddWindowLocked(pos, win);
            }
            return;
        }
        for (int i3 = 0; i3 < N; i3++) {
            WindowState win2 = dialogs.get(i3);
            win2.mTargetAppToken = null;
            reAddWindowToListInOrderLocked(win2);
        }
    }

    boolean moveInputMethodWindowsIfNeededLocked(boolean needAssignLayers) {
        WindowState imWin = this.mInputMethodWindow;
        int DN = this.mInputMethodDialogs.size();
        if (imWin == null && DN == 0) {
            return false;
        }
        int imPos = findDesiredInputMethodWindowIndexLocked(BLUR);
        if (imPos >= 0) {
            int N = this.mWindows.size();
            WindowState firstImWin = imPos < N ? (WindowState) this.mWindows.get(imPos) : null;
            WindowState baseImWin = imWin != null ? imWin : this.mInputMethodDialogs.get(0);
            if (baseImWin.mChildWindows.size() > 0) {
                WindowState cw = (WindowState) baseImWin.mChildWindows.get(0);
                if (cw.mSubLayer < 0) {
                    baseImWin = cw;
                }
            }
            if (firstImWin == baseImWin) {
                int pos = imPos + 1;
                while (pos < N && ((WindowState) this.mWindows.get(pos)).mIsImWindow) {
                    pos++;
                }
                int pos2 = pos + 1;
                while (pos2 < N && !((WindowState) this.mWindows.get(pos2)).mIsImWindow) {
                    pos2++;
                }
                if (pos2 >= N) {
                    return false;
                }
            }
            if (imWin != null) {
                int imPos2 = tmpRemoveWindowLocked(imPos, imWin);
                imWin.mTargetAppToken = this.mInputMethodTarget.mAppToken;
                reAddWindowLocked(imPos2, imWin);
                if (DN > 0) {
                    moveInputMethodDialogsLocked(imPos2 + 1);
                }
            } else {
                moveInputMethodDialogsLocked(imPos);
            }
        } else if (imWin != null) {
            tmpRemoveWindowLocked(0, imWin);
            imWin.mTargetAppToken = null;
            reAddWindowToListInOrderLocked(imWin);
            if (DN > 0) {
                moveInputMethodDialogsLocked(-1);
            }
        } else {
            moveInputMethodDialogsLocked(-1);
        }
        if (needAssignLayers) {
            assignLayersLocked();
        }
        return BLUR;
    }

    void adjustInputMethodDialogsLocked() {
        moveInputMethodDialogsLocked(findDesiredInputMethodWindowIndexLocked(BLUR));
    }

    public int addWindow(Session session, IWindow client, WindowManager.LayoutParams attrs, int viewVisibility, Rect outContentInsets) {
        int res = this.mPolicy.checkAddPermission(attrs);
        if (res != 0) {
            return res;
        }
        boolean reportNewConfig = false;
        WindowState attachedWindow = null;
        synchronized (this.mWindowMap) {
            try {
                if (this.mDisplay == null) {
                    WindowManager wm = (WindowManager) this.mContext.getSystemService("window");
                    this.mDisplay = wm.getDefaultDisplay();
                    this.mQueue.setDisplay(this.mDisplay);
                    reportNewConfig = BLUR;
                }
                if (this.mWindowMap.containsKey(client.asBinder())) {
                    Log.w(TAG, "Window " + client + " is already added");
                    return -5;
                }
                if (attrs.type >= 1000 && attrs.type <= 1999) {
                    attachedWindow = windowForClientLocked((Session) null, attrs.token);
                    if (attachedWindow == null) {
                        Log.w(TAG, "Attempted to add window with token that is not a window: " + attrs.token + ".  Aborting.");
                        return -2;
                    }
                    if (attachedWindow.mAttrs.type >= 1000 && attachedWindow.mAttrs.type <= 1999) {
                        Log.w(TAG, "Attempted to add window with token that is a sub-window: " + attrs.token + ".  Aborting.");
                        return -2;
                    }
                }
                boolean addToken = false;
                WindowToken token = this.mTokenMap.get(attrs.token);
                if (token == null) {
                    if (attrs.type >= 1 && attrs.type <= 99) {
                        Log.w(TAG, "Attempted to add application window with unknown token " + attrs.token + ".  Aborting.");
                        return -1;
                    }
                    if (attrs.type == 2011) {
                        Log.w(TAG, "Attempted to add input method window with unknown token " + attrs.token + ".  Aborting.");
                        return -1;
                    }
                    token = new WindowToken(attrs.token, -1, false);
                    addToken = BLUR;
                } else if (attrs.type >= 1 && attrs.type <= 99) {
                    AppWindowToken atoken = token.appWindowToken;
                    if (atoken == null) {
                        Log.w(TAG, "Attempted to add window with non-application token " + token + ".  Aborting.");
                        return -3;
                    }
                    if (atoken.removed) {
                        Log.w(TAG, "Attempted to add window with exiting application token " + token + ".  Aborting.");
                        return -4;
                    }
                    if (attrs.type == 3 && atoken.firstWindowDrawn) {
                        return -6;
                    }
                } else if (attrs.type == 2011 && token.windowType != 2011) {
                    Log.w(TAG, "Attempted to add input method window with bad token " + attrs.token + ".  Aborting.");
                    return -1;
                }
                WindowState win = new WindowState(session, client, token, attachedWindow, attrs, viewVisibility);
                if (win.mDeathRecipient == null) {
                    Log.w(TAG, "Adding window client " + client.asBinder() + " that is dead, aborting.");
                    return -4;
                }
                this.mPolicy.adjustWindowParamsLw(win.mAttrs);
                int res2 = this.mPolicy.prepareAddWindowLw(win, attrs);
                if (res2 != 0) {
                    return res2;
                }
                int res3 = 0;
                Binder.clearCallingIdentity();
                if (addToken) {
                    this.mTokenMap.put(attrs.token, token);
                    this.mTokenList.add(token);
                }
                win.attach();
                this.mWindowMap.put(client.asBinder(), win);
                if (attrs.type == 3 && token.appWindowToken != null) {
                    token.appWindowToken.startingWindow = win;
                }
                boolean imMayMove = BLUR;
                if (attrs.type == 2011) {
                    this.mInputMethodWindow = win;
                    addInputMethodWindowToListLocked(win);
                    imMayMove = false;
                } else if (attrs.type == 2012) {
                    this.mInputMethodDialogs.add(win);
                    addWindowToListInOrderLocked(win, BLUR);
                    adjustInputMethodDialogsLocked();
                    imMayMove = false;
                } else {
                    addWindowToListInOrderLocked(win, BLUR);
                }
                win.mEnterAnimationPending = BLUR;
                this.mPolicy.getContentInsetHintLw(attrs, outContentInsets);
                if (this.mInTouchMode) {
                    res3 = 0 | 1;
                }
                if (win == null || win.mAppToken == null || !win.mAppToken.clientHidden) {
                    res3 |= 2;
                }
                boolean focusChanged = false;
                if (win.canReceiveKeys() && (focusChanged = updateFocusedWindowLocked(1))) {
                    imMayMove = false;
                }
                if (imMayMove) {
                    moveInputMethodWindowsIfNeededLocked(false);
                }
                assignLayersLocked();
                if (focusChanged && this.mCurrentFocus != null) {
                    this.mKeyWaiter.handleNewWindowLocked(this.mCurrentFocus);
                }
                long origId = Binder.clearCallingIdentity();
                if (reportNewConfig) {
                    sendNewConfiguration();
                } else if (win.isVisibleOrAdding() && updateOrientationFromAppTokensUnchecked(null, null) != null) {
                    sendNewConfiguration();
                }
                Binder.restoreCallingIdentity(origId);
                return res3;
            }
        }
    }

    public void removeWindow(Session session, IWindow client) {
        synchronized (this.mWindowMap) {
            WindowState win = windowForClientLocked(session, client);
            if (win != null) {
                removeWindowLocked(session, win);
            }
        }
    }

    public void removeWindowLocked(Session session, WindowState win) {
        long origId = Binder.clearCallingIdentity();
        boolean wasVisible = false;
        if (win.mSurface != null && !this.mDisplayFrozen) {
            wasVisible = win.isWinVisibleLw();
            if (wasVisible) {
                int transit = 2;
                if (win.getAttrs().type == 3) {
                    transit = 5;
                }
                if (applyAnimationLocked(win, transit, false)) {
                    win.mExiting = BLUR;
                }
            }
            if (win.mExiting || win.isAnimating()) {
                win.mExiting = BLUR;
                win.mRemoveOnExit = BLUR;
                this.mLayoutNeeded = BLUR;
                updateFocusedWindowLocked(3);
                performLayoutAndPlaceSurfacesLocked();
                if (win.mAppToken != null) {
                    win.mAppToken.updateReportedVisibilityLocked();
                }
                Binder.restoreCallingIdentity(origId);
                return;
            }
        }
        removeWindowInnerLocked(session, win);
        if (wasVisible && computeForcedAppOrientationLocked() != this.mForcedAppOrientation) {
            this.mH.sendMessage(this.mH.obtainMessage(18));
        }
        updateFocusedWindowLocked(0);
        Binder.restoreCallingIdentity(origId);
    }

    private void removeWindowInnerLocked(Session session, WindowState win) {
        this.mKeyWaiter.releasePendingPointerLocked(win.mSession);
        this.mKeyWaiter.releasePendingTrackballLocked(win.mSession);
        win.mRemoved = BLUR;
        if (this.mInputMethodTarget == win) {
            moveInputMethodWindowsIfNeededLocked(false);
        }
        this.mPolicy.removeWindowLw(win);
        win.removeLocked();
        this.mWindowMap.remove(win.mClient.asBinder());
        this.mWindows.remove(win);
        if (this.mInputMethodWindow == win) {
            this.mInputMethodWindow = null;
        } else if (win.mAttrs.type == 2012) {
            this.mInputMethodDialogs.remove(win);
        }
        WindowToken token = win.mToken;
        AppWindowToken atoken = win.mAppToken;
        token.windows.remove(win);
        if (atoken != null) {
            atoken.allAppWindows.remove(win);
        }
        if (token.windows.size() == 0) {
            if (!token.explicit) {
                this.mTokenMap.remove(token.token);
                this.mTokenList.remove(token);
            } else if (atoken != null) {
                atoken.firstWindowDrawn = false;
            }
        }
        if (atoken != null) {
            if (atoken.startingWindow == win) {
                atoken.startingWindow = null;
            } else if (atoken.allAppWindows.size() == 0 && atoken.startingData != null) {
                atoken.startingData = null;
            } else if (atoken.allAppWindows.size() == 1 && atoken.startingView != null) {
                Message m = this.mH.obtainMessage(6, atoken);
                this.mH.sendMessage(m);
            }
        }
        if (!this.mInLayout) {
            assignLayersLocked();
            this.mLayoutNeeded = BLUR;
            performLayoutAndPlaceSurfacesLocked();
            if (win.mAppToken != null) {
                win.mAppToken.updateReportedVisibilityLocked();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setTransparentRegionWindow(Session session, IWindow client, Region region) {
        long origId = Binder.clearCallingIdentity();
        try {
            synchronized (this.mWindowMap) {
                WindowState w = windowForClientLocked(session, client);
                if (w != null && w.mSurface != null) {
                    Surface.openTransaction();
                    try {
                        w.mSurface.setTransparentRegionHint(region);
                    } finally {
                        Surface.closeTransaction();
                    }
                }
            }
        } finally {
            Binder.restoreCallingIdentity(origId);
        }
    }

    void setInsetsWindow(Session session, IWindow client, int touchableInsets, Rect contentInsets, Rect visibleInsets) {
        long origId = Binder.clearCallingIdentity();
        try {
            synchronized (this.mWindowMap) {
                WindowState w = windowForClientLocked(session, client);
                if (w != null) {
                    w.mGivenInsetsPending = false;
                    w.mGivenContentInsets.set(contentInsets);
                    w.mGivenVisibleInsets.set(visibleInsets);
                    w.mTouchableInsets = touchableInsets;
                    this.mLayoutNeeded = BLUR;
                    performLayoutAndPlaceSurfacesLocked();
                }
            }
        } finally {
            Binder.restoreCallingIdentity(origId);
        }
    }

    public void getWindowDisplayFrame(Session session, IWindow client, Rect outDisplayFrame) {
        synchronized (this.mWindowMap) {
            WindowState win = windowForClientLocked(session, client);
            if (win == null) {
                outDisplayFrame.setEmpty();
            } else {
                outDisplayFrame.set(win.mDisplayFrame);
            }
        }
    }

    public int relayoutWindow(Session session, IWindow client, WindowManager.LayoutParams attrs, int requestedWidth, int requestedHeight, int viewVisibility, boolean insetsPending, Rect outFrame, Rect outContentInsets, Rect outVisibleInsets, Surface outSurface) {
        boolean displayed = false;
        long origId = Binder.clearCallingIdentity();
        synchronized (this.mWindowMap) {
            WindowState win = windowForClientLocked(session, client);
            if (win == null) {
                return 0;
            }
            win.mRequestedWidth = requestedWidth;
            win.mRequestedHeight = requestedHeight;
            if (attrs != null) {
                this.mPolicy.adjustWindowParamsLw(attrs);
            }
            int attrChanges = 0;
            int flagChanges = 0;
            if (attrs != null) {
                WindowManager.LayoutParams layoutParams = win.mAttrs;
                flagChanges = layoutParams.flags ^ attrs.flags;
                layoutParams.flags = flagChanges;
                attrChanges = win.mAttrs.copyFrom(attrs);
            }
            if ((attrChanges & 128) != 0) {
                win.mAlpha = attrs.alpha;
            }
            boolean scaledWindow = (win.mAttrs.flags & 16384) != 0;
            if (scaledWindow) {
                win.mHScale = attrs.width != requestedWidth ? attrs.width / requestedWidth : 1.0f;
                win.mVScale = attrs.height != requestedHeight ? attrs.height / requestedHeight : 1.0f;
            }
            boolean imMayMove = (131080 & flagChanges) != 0;
            boolean focusMayChange = (win.mViewVisibility == viewVisibility && (flagChanges & 8) == 0 && win.mRelayoutCalled) ? false : true;
            win.mRelayoutCalled = BLUR;
            int oldVisibility = win.mViewVisibility;
            win.mViewVisibility = viewVisibility;
            if (viewVisibility == 0 && (win.mAppToken == null || !win.mAppToken.clientHidden)) {
                displayed = !win.isVisibleLw();
                if (win.mExiting) {
                    win.mExiting = false;
                    win.mAnimation = null;
                }
                if (win.mDestroying) {
                    win.mDestroying = false;
                    this.mDestroySurface.remove(win);
                }
                if (oldVisibility == 8) {
                    win.mEnterAnimationPending = BLUR;
                }
                if (displayed && win.mSurface != null && !win.mDrawPending && !win.mCommitDrawPending && !this.mDisplayFrozen) {
                    applyEnterAnimationLocked(win);
                }
                if ((attrChanges & 8) != 0) {
                    win.destroySurfaceLocked();
                    displayed = BLUR;
                }
                try {
                    Surface surface = win.createSurfaceLocked();
                    if (surface != null) {
                        outSurface.copyFrom(surface);
                    } else {
                        outSurface.clear();
                    }
                    if (displayed) {
                        focusMayChange = BLUR;
                    }
                    if (win.mAttrs.type == 2011 && this.mInputMethodWindow == null) {
                        this.mInputMethodWindow = win;
                        imMayMove = BLUR;
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Exception thrown when creating surface for client " + client + " (" + ((Object) win.mAttrs.getTitle()) + ")", e);
                    Binder.restoreCallingIdentity(origId);
                    return 0;
                }
            } else {
                win.mEnterAnimationPending = false;
                if (win.mSurface != null && !win.mExiting) {
                    int transit = 2;
                    if (win.getAttrs().type == 3) {
                        transit = 5;
                    }
                    if (win.isWinVisibleLw() && applyAnimationLocked(win, transit, false)) {
                        win.mExiting = BLUR;
                        this.mKeyWaiter.finishedKey(session, client, BLUR, 0);
                    } else if (win.isAnimating()) {
                        win.mExiting = BLUR;
                    } else {
                        if (this.mInputMethodWindow == win) {
                            this.mInputMethodWindow = null;
                        }
                        win.destroySurfaceLocked();
                    }
                }
                outSurface.clear();
            }
            if (focusMayChange && updateFocusedWindowLocked(3)) {
                imMayMove = false;
            }
            boolean assignLayers = false;
            if (imMayMove && moveInputMethodWindowsIfNeededLocked(false)) {
                assignLayers = BLUR;
            }
            this.mLayoutNeeded = BLUR;
            win.mGivenInsetsPending = insetsPending;
            if (assignLayers) {
                assignLayersLocked();
            }
            Configuration newConfig = updateOrientationFromAppTokensLocked(null, null);
            performLayoutAndPlaceSurfacesLocked();
            if (win.mAppToken != null) {
                win.mAppToken.updateReportedVisibilityLocked();
            }
            outFrame.set(win.mFrame);
            outContentInsets.set(win.mContentInsets);
            outVisibleInsets.set(win.mVisibleInsets);
            boolean inTouchMode = this.mInTouchMode;
            if (newConfig != null) {
                sendNewConfiguration();
            }
            Binder.restoreCallingIdentity(origId);
            return (inTouchMode ? 1 : 0) | (displayed ? 2 : 0);
        }
    }

    public void finishDrawingWindow(Session session, IWindow client) {
        long origId = Binder.clearCallingIdentity();
        synchronized (this.mWindowMap) {
            WindowState win = windowForClientLocked(session, client);
            if (win != null && win.finishDrawingLocked()) {
                this.mLayoutNeeded = BLUR;
                performLayoutAndPlaceSurfacesLocked();
            }
        }
        Binder.restoreCallingIdentity(origId);
    }

    private AttributeCache.Entry getCachedAnimations(WindowManager.LayoutParams lp) {
        if (lp != null && lp.windowAnimations != 0) {
            String packageName = lp.packageName != null ? lp.packageName : "android";
            int resId = lp.windowAnimations;
            if (((-16777216) & resId) == 16777216) {
                packageName = "android";
            }
            return AttributeCache.instance().get(packageName, resId, com.android.internal.R.styleable.WindowAnimation);
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void applyEnterAnimationLocked(WindowState win) {
        int transit = 3;
        if (win.mEnterAnimationPending) {
            win.mEnterAnimationPending = false;
            transit = 1;
        }
        applyAnimationLocked(win, transit, BLUR);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean applyAnimationLocked(WindowState win, int transit, boolean isEntrance) {
        if (win.mLocalAnimating && win.mAnimationIsEntrance == isEntrance) {
            return BLUR;
        }
        if (!this.mDisplayFrozen) {
            int anim = this.mPolicy.selectAnimationLw(win, transit);
            int attr = -1;
            Animation a = null;
            if (anim != 0) {
                a = AnimationUtils.loadAnimation(this.mContext, anim);
            } else {
                switch (transit) {
                    case 1:
                        attr = 0;
                        break;
                    case 2:
                        attr = 1;
                        break;
                    case 3:
                        attr = 2;
                        break;
                    case H.ANIMATE /* 4 */:
                        attr = 3;
                        break;
                }
                if (attr >= 0) {
                    a = loadAnimation(win.mAttrs, attr);
                }
            }
            if (a != null) {
                win.setAnimation(a);
                win.mAnimationIsEntrance = isEntrance;
            }
        } else {
            win.clearAnimation();
        }
        if (win.mAnimation != null) {
            return BLUR;
        }
        return false;
    }

    private Animation loadAnimation(WindowManager.LayoutParams lp, int animAttr) {
        AttributeCache.Entry ent;
        int anim = 0;
        Context context = this.mContext;
        if (animAttr >= 0 && (ent = getCachedAnimations(lp)) != null) {
            context = ent.context;
            anim = ent.array.getResourceId(animAttr, 0);
        }
        if (anim != 0) {
            return AnimationUtils.loadAnimation(context, anim);
        }
        return null;
    }

    private boolean applyAnimationLocked(AppWindowToken wtoken, WindowManager.LayoutParams lp, int transit, boolean enter) {
        Animation a;
        if (!this.mDisplayFrozen) {
            if (lp != null && (lp.flags & 1048576) != 0) {
                a = new FadeInOutAnimation(enter);
            } else {
                int animAttr = 0;
                switch (transit) {
                    case 6:
                        if (!enter) {
                            animAttr = 5;
                            break;
                        } else {
                            animAttr = 4;
                            break;
                        }
                    case H.FINISHED_STARTING /* 7 */:
                        if (!enter) {
                            animAttr = 7;
                            break;
                        } else {
                            animAttr = 6;
                            break;
                        }
                    case H.REPORT_APPLICATION_TOKEN_WINDOWS /* 8 */:
                        if (!enter) {
                            animAttr = 9;
                            break;
                        } else {
                            animAttr = 8;
                            break;
                        }
                    case 9:
                        if (!enter) {
                            animAttr = 11;
                            break;
                        } else {
                            animAttr = 10;
                            break;
                        }
                    case 10:
                        if (!enter) {
                            animAttr = 13;
                            break;
                        } else {
                            animAttr = 12;
                            break;
                        }
                    case H.WINDOW_FREEZE_TIMEOUT /* 11 */:
                        if (!enter) {
                            animAttr = 15;
                            break;
                        } else {
                            animAttr = 14;
                            break;
                        }
                }
                a = loadAnimation(lp, animAttr);
            }
            if (a != null) {
                wtoken.setAnimation(a);
            }
        } else {
            wtoken.clearAnimation();
        }
        if (wtoken.animation != null) {
            return BLUR;
        }
        return false;
    }

    public void validateAppTokens(List tokens) {
        int v = tokens.size() - 1;
        int m = this.mAppTokens.size() - 1;
        while (v >= 0 && m >= 0) {
            AppWindowToken wtoken = this.mAppTokens.get(m);
            if (wtoken.removed) {
                m--;
            } else {
                if (tokens.get(v) != wtoken.token) {
                    Log.w(TAG, "Tokens out of sync: external is " + tokens.get(v) + " @ " + v + ", internal is " + wtoken.token + " @ " + m);
                }
                v--;
                m--;
            }
        }
        while (v >= 0) {
            Log.w(TAG, "External token not found: " + tokens.get(v) + " @ " + v);
            v--;
        }
        while (m >= 0) {
            AppWindowToken wtoken2 = this.mAppTokens.get(m);
            if (!wtoken2.removed) {
                Log.w(TAG, "Invalid internal token: " + wtoken2.token + " @ " + m);
            }
            m--;
        }
    }

    boolean checkCallingPermission(String permission, String func) {
        if (Binder.getCallingPid() != Process.myPid() && this.mContext.checkCallingPermission(permission) != 0) {
            String msg = "Permission Denial: " + func + " from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " requires " + permission;
            Log.w(TAG, msg);
            return false;
        }
        return BLUR;
    }

    AppWindowToken findAppWindowToken(IBinder token) {
        WindowToken wtoken = this.mTokenMap.get(token);
        if (wtoken == null) {
            return null;
        }
        return wtoken.appWindowToken;
    }

    public void addWindowToken(IBinder token, int type) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "addWindowToken()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            if (this.mTokenMap.get(token) != null) {
                Log.w(TAG, "Attempted to add existing input method token: " + token);
                return;
            }
            WindowToken wtoken = new WindowToken(token, type, BLUR);
            this.mTokenMap.put(token, wtoken);
            this.mTokenList.add(wtoken);
        }
    }

    public void removeWindowToken(IBinder token) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "removeWindowToken()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        long origId = Binder.clearCallingIdentity();
        synchronized (this.mWindowMap) {
            WindowToken wtoken = this.mTokenMap.remove(token);
            this.mTokenList.remove(wtoken);
            if (wtoken != null) {
                boolean delayed = false;
                if (!wtoken.hidden) {
                    wtoken.hidden = BLUR;
                    int N = wtoken.windows.size();
                    boolean changed = false;
                    for (int i = 0; i < N; i++) {
                        WindowState win = wtoken.windows.get(i);
                        if (win.isAnimating()) {
                            delayed = BLUR;
                        }
                        if (win.isVisibleNow()) {
                            applyAnimationLocked(win, 2, false);
                            this.mKeyWaiter.finishedKey(win.mSession, win.mClient, BLUR, 0);
                            changed = BLUR;
                        }
                    }
                    if (changed) {
                        this.mLayoutNeeded = BLUR;
                        performLayoutAndPlaceSurfacesLocked();
                        updateFocusedWindowLocked(0);
                    }
                    if (delayed) {
                        this.mExitingTokens.add(wtoken);
                    }
                }
            } else {
                Log.w(TAG, "Attempted to remove non-existing token: " + token);
            }
        }
        Binder.restoreCallingIdentity(origId);
    }

    public void addAppToken(int addPos, IApplicationToken token, int groupId, int requestedOrientation, boolean fullscreen) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "addAppToken()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            if (findAppWindowToken(token.asBinder()) != null) {
                Log.w(TAG, "Attempted to add existing app token: " + token);
                return;
            }
            AppWindowToken wtoken = new AppWindowToken(token);
            wtoken.groupId = groupId;
            wtoken.appFullscreen = fullscreen;
            wtoken.requestedOrientation = requestedOrientation;
            this.mAppTokens.add(addPos, wtoken);
            this.mTokenMap.put(token.asBinder(), wtoken);
            this.mTokenList.add(wtoken);
            wtoken.hidden = BLUR;
            wtoken.hiddenRequested = BLUR;
        }
    }

    public void setAppGroupId(IBinder token, int groupId) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "setAppStartingIcon()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            AppWindowToken wtoken = findAppWindowToken(token);
            if (wtoken == null) {
                Log.w(TAG, "Attempted to set group id of non-existing app token: " + token);
            } else {
                wtoken.groupId = groupId;
            }
        }
    }

    public int getOrientationFromWindowsLocked() {
        int req;
        int pos = this.mWindows.size() - 1;
        while (pos >= 0) {
            WindowState wtoken = (WindowState) this.mWindows.get(pos);
            pos--;
            if (wtoken.mAppToken != null) {
                return -1;
            }
            if (wtoken.isVisibleLw() && (req = wtoken.mAttrs.screenOrientation) != -1 && req != 3) {
                return req;
            }
        }
        return -1;
    }

    /* JADX WARN: Code restructure failed: missing block: B:12:0x0029, code lost:
    
        if (r7.hiddenRequested != false) goto L56;
     */
    /* JADX WARN: Code restructure failed: missing block: B:15:0x002d, code lost:
    
        if (r7.willBeHidden != false) goto L57;
     */
    /* JADX WARN: Code restructure failed: missing block: B:17:0x002f, code lost:
    
        r2 = com.android.server.WindowManagerService.BLUR;
        r0 = r7.groupId;
        r4 = r7.requestedOrientation;
     */
    /* JADX WARN: Code restructure failed: missing block: B:46:0x000f, code lost:
    
        continue;
     */
    /* JADX WARN: Code restructure failed: missing block: B:47:0x000f, code lost:
    
        continue;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public int getOrientationFromAppTokensLocked() {
        /*
            r11 = this;
            r10 = 3
            r9 = 1
            java.util.ArrayList<com.android.server.WindowManagerService$AppWindowToken> r8 = r11.mAppTokens
            int r8 = r8.size()
            int r6 = r8 - r9
            r0 = 0
            r4 = -1
            r1 = 0
            r2 = 0
            r3 = 0
        Lf:
            if (r6 < 0) goto L5e
            java.util.ArrayList<com.android.server.WindowManagerService$AppWindowToken> r8 = r11.mAppTokens
            java.lang.Object r7 = r8.get(r6)
            com.android.server.WindowManagerService$AppWindowToken r7 = (com.android.server.WindowManagerService.AppWindowToken) r7
            int r6 = r6 + (-1)
            if (r1 != 0) goto L25
            boolean r8 = r7.hidden
            if (r8 != 0) goto L25
            boolean r8 = r7.hiddenRequested
            if (r8 != 0) goto Lf
        L25:
            if (r2 != 0) goto L3e
            boolean r8 = r7.hiddenRequested
            if (r8 != 0) goto Lf
            boolean r8 = r7.willBeHidden
            if (r8 != 0) goto Lf
            r2 = 1
            int r0 = r7.groupId
            int r4 = r7.requestedOrientation
        L34:
            int r5 = r7.requestedOrientation
            boolean r3 = r7.appFullscreen
            if (r3 == 0) goto L48
            if (r5 == r10) goto L48
            r8 = r5
        L3d:
            return r8
        L3e:
            int r8 = r7.groupId
            if (r0 == r8) goto L34
            if (r4 == r10) goto L34
            if (r3 == 0) goto L34
            r8 = r4
            goto L3d
        L48:
            if (r5 == 0) goto L55
            if (r5 == r9) goto L55
            r8 = 4
            if (r5 == r8) goto L55
            r8 = 5
            if (r5 == r8) goto L55
            r8 = 2
            if (r5 != r8) goto L57
        L55:
            r8 = r5
            goto L3d
        L57:
            if (r5 != r10) goto L5c
            r8 = r9
        L5a:
            r1 = r1 | r8
            goto Lf
        L5c:
            r8 = 0
            goto L5a
        L5e:
            r8 = -1
            goto L3d
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.WindowManagerService.getOrientationFromAppTokensLocked():int");
    }

    public Configuration updateOrientationFromAppTokens(Configuration currentConfig, IBinder freezeThisOneIfNeeded) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "updateOrientationFromAppTokens()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        long ident = Binder.clearCallingIdentity();
        Configuration config = updateOrientationFromAppTokensUnchecked(currentConfig, freezeThisOneIfNeeded);
        Binder.restoreCallingIdentity(ident);
        return config;
    }

    Configuration updateOrientationFromAppTokensUnchecked(Configuration currentConfig, IBinder freezeThisOneIfNeeded) {
        Configuration config;
        synchronized (this.mWindowMap) {
            config = updateOrientationFromAppTokensLocked(currentConfig, freezeThisOneIfNeeded);
        }
        if (config != null) {
            this.mLayoutNeeded = BLUR;
            performLayoutAndPlaceSurfacesLocked();
        }
        return config;
    }

    Configuration updateOrientationFromAppTokensLocked(Configuration appConfig, IBinder freezeThisOneIfNeeded) {
        AppWindowToken wtoken;
        boolean changed = false;
        long ident = Binder.clearCallingIdentity();
        try {
            int req = computeForcedAppOrientationLocked();
            if (req != this.mForcedAppOrientation) {
                changed = BLUR;
                this.mForcedAppOrientation = req;
                this.mPolicy.setCurrentOrientationLw(req);
            }
            if (changed) {
                boolean changed2 = setRotationUncheckedLocked(-1000, this.mLastRotationFlags & (-2));
                if (changed2) {
                    if (freezeThisOneIfNeeded != null && (wtoken = findAppWindowToken(freezeThisOneIfNeeded)) != null) {
                        startAppFreezingScreenLocked(wtoken, 128);
                    }
                    return computeNewConfigurationLocked();
                }
            }
            if (appConfig != null) {
                this.mTempConfiguration.setToDefaults();
                if (computeNewConfigurationLocked(this.mTempConfiguration) && appConfig.diff(this.mTempConfiguration) != 0) {
                    Log.i(TAG, "Config changed: " + this.mTempConfiguration);
                    return new Configuration(this.mTempConfiguration);
                }
            }
            Binder.restoreCallingIdentity(ident);
            return null;
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
    }

    int computeForcedAppOrientationLocked() {
        int req = getOrientationFromWindowsLocked();
        if (req == -1) {
            return getOrientationFromAppTokensLocked();
        }
        return req;
    }

    public void setAppOrientation(IApplicationToken token, int requestedOrientation) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "setAppOrientation()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            AppWindowToken wtoken = findAppWindowToken(token.asBinder());
            if (wtoken == null) {
                Log.w(TAG, "Attempted to set orientation of non-existing app token: " + token);
            } else {
                wtoken.requestedOrientation = requestedOrientation;
            }
        }
    }

    public int getAppOrientation(IApplicationToken token) {
        synchronized (this.mWindowMap) {
            AppWindowToken wtoken = findAppWindowToken(token.asBinder());
            if (wtoken == null) {
                return -1;
            }
            return wtoken.requestedOrientation;
        }
    }

    public void setFocusedApp(IBinder token, boolean moveFocusNow) {
        boolean changed;
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "setFocusedApp()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            if (token == null) {
                changed = this.mFocusedApp != null;
                this.mFocusedApp = null;
                this.mKeyWaiter.tickle();
            } else {
                AppWindowToken newFocus = findAppWindowToken(token);
                if (newFocus == null) {
                    Log.w(TAG, "Attempted to set focus to non-existing app token: " + token);
                    return;
                } else {
                    changed = this.mFocusedApp != newFocus;
                    this.mFocusedApp = newFocus;
                    this.mKeyWaiter.tickle();
                }
            }
            if (moveFocusNow && changed) {
                long origId = Binder.clearCallingIdentity();
                updateFocusedWindowLocked(0);
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public void prepareAppTransition(int transit) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "prepareAppTransition()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            if (!this.mDisplayFrozen) {
                if (this.mNextAppTransition == 0) {
                    this.mNextAppTransition = transit;
                } else if (transit == 8 && this.mNextAppTransition == 9) {
                    this.mNextAppTransition = transit;
                } else if (transit == 6 && this.mNextAppTransition == 7) {
                    this.mNextAppTransition = transit;
                }
                this.mAppTransitionReady = false;
                this.mAppTransitionTimeout = false;
                this.mStartingIconInTransition = false;
                this.mSkipAppTransitionAnimation = false;
                this.mH.removeMessages(13);
                this.mH.sendMessageDelayed(this.mH.obtainMessage(13), 5000L);
            }
        }
    }

    public int getPendingAppTransition() {
        return this.mNextAppTransition;
    }

    public void executeAppTransition() {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "executeAppTransition()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            if (this.mNextAppTransition != 0) {
                this.mAppTransitionReady = BLUR;
                long origId = Binder.clearCallingIdentity();
                performLayoutAndPlaceSurfacesLocked();
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public void setAppStartingWindow(IBinder token, String pkg, int theme, CharSequence nonLocalizedLabel, int labelRes, int icon, IBinder transferFrom, boolean createIfNeeded) {
        AppWindowToken ttoken;
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "setAppStartingIcon()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            AppWindowToken wtoken = findAppWindowToken(token);
            if (wtoken == null) {
                Log.w(TAG, "Attempted to set icon of non-existing app token: " + token);
                return;
            }
            if (!this.mDisplayFrozen) {
                if (wtoken.startingData == null) {
                    if (transferFrom != null && (ttoken = findAppWindowToken(transferFrom)) != null) {
                        WindowState startingWindow = ttoken.startingWindow;
                        if (startingWindow != null) {
                            if (this.mStartingIconInTransition) {
                                this.mSkipAppTransitionAnimation = BLUR;
                            }
                            long origId = Binder.clearCallingIdentity();
                            wtoken.startingData = ttoken.startingData;
                            wtoken.startingView = ttoken.startingView;
                            wtoken.startingWindow = startingWindow;
                            ttoken.startingData = null;
                            ttoken.startingView = null;
                            ttoken.startingWindow = null;
                            ttoken.startingMoved = BLUR;
                            startingWindow.mToken = wtoken;
                            startingWindow.mRootToken = wtoken;
                            startingWindow.mAppToken = wtoken;
                            this.mWindows.remove(startingWindow);
                            ttoken.windows.remove(startingWindow);
                            ttoken.allAppWindows.remove(startingWindow);
                            addWindowToListInOrderLocked(startingWindow, BLUR);
                            wtoken.allAppWindows.add(startingWindow);
                            if (ttoken.allDrawn) {
                                wtoken.allDrawn = BLUR;
                            }
                            if (ttoken.firstWindowDrawn) {
                                wtoken.firstWindowDrawn = BLUR;
                            }
                            if (!ttoken.hidden) {
                                wtoken.hidden = false;
                                wtoken.hiddenRequested = false;
                                wtoken.willBeHidden = false;
                            }
                            if (wtoken.clientHidden != ttoken.clientHidden) {
                                wtoken.clientHidden = ttoken.clientHidden;
                                wtoken.sendAppVisibilityToClients();
                            }
                            if (ttoken.animation != null) {
                                wtoken.animation = ttoken.animation;
                                wtoken.animating = ttoken.animating;
                                wtoken.animLayerAdjustment = ttoken.animLayerAdjustment;
                                ttoken.animation = null;
                                ttoken.animLayerAdjustment = 0;
                                wtoken.updateLayers();
                                ttoken.updateLayers();
                            }
                            updateFocusedWindowLocked(3);
                            this.mLayoutNeeded = BLUR;
                            performLayoutAndPlaceSurfacesLocked();
                            Binder.restoreCallingIdentity(origId);
                            return;
                        }
                        if (ttoken.startingData != null) {
                            wtoken.startingData = ttoken.startingData;
                            ttoken.startingData = null;
                            ttoken.startingMoved = BLUR;
                            Message m = this.mH.obtainMessage(5, wtoken);
                            this.mH.sendMessageAtFrontOfQueue(m);
                            return;
                        }
                    }
                    if (createIfNeeded) {
                        this.mStartingIconInTransition = BLUR;
                        wtoken.startingData = new StartingData(pkg, theme, nonLocalizedLabel, labelRes, icon);
                        Message m2 = this.mH.obtainMessage(5, wtoken);
                        this.mH.sendMessageAtFrontOfQueue(m2);
                    }
                }
            }
        }
    }

    public void setAppWillBeHidden(IBinder token) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "setAppWillBeHidden()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            AppWindowToken wtoken = findAppWindowToken(token);
            if (wtoken == null) {
                Log.w(TAG, "Attempted to set will be hidden of non-existing app token: " + token);
            } else {
                wtoken.willBeHidden = BLUR;
            }
        }
    }

    boolean setTokenVisibilityLocked(AppWindowToken wtoken, WindowManager.LayoutParams lp, boolean visible, int transit, boolean performLayout) {
        boolean delayed = false;
        if (wtoken.clientHidden == visible) {
            wtoken.clientHidden = !visible ? BLUR : false;
            wtoken.sendAppVisibilityToClients();
        }
        wtoken.willBeHidden = false;
        if (wtoken.hidden == visible) {
            int N = wtoken.allAppWindows.size();
            boolean changed = false;
            boolean runningAppAnimation = false;
            if (transit != 0) {
                if (wtoken.animation == sDummyAnimation) {
                    wtoken.animation = null;
                }
                applyAnimationLocked(wtoken, lp, transit, visible);
                changed = BLUR;
                if (wtoken.animation != null) {
                    runningAppAnimation = BLUR;
                    delayed = true;
                }
            }
            for (int i = 0; i < N; i++) {
                WindowState win = wtoken.allAppWindows.get(i);
                if (win != wtoken.startingWindow) {
                    if (win.isAnimating()) {
                        delayed = BLUR;
                    }
                    if (visible) {
                        if (!win.isVisibleNow()) {
                            if (!runningAppAnimation) {
                                applyAnimationLocked(win, 1, BLUR);
                            }
                            changed = BLUR;
                        }
                    } else if (win.isVisibleNow()) {
                        if (!runningAppAnimation) {
                            applyAnimationLocked(win, 2, false);
                        }
                        this.mKeyWaiter.finishedKey(win.mSession, win.mClient, BLUR, 0);
                        changed = BLUR;
                    }
                }
            }
            boolean z = !visible ? BLUR : false;
            wtoken.hiddenRequested = z;
            wtoken.hidden = z;
            if (!visible) {
                unsetAppFreezingScreenLocked(wtoken, BLUR, BLUR);
            } else {
                WindowState swin = wtoken.startingWindow;
                if (swin != null && (swin.mDrawPending || swin.mCommitDrawPending)) {
                    swin.mPolicyVisibility = false;
                    swin.mPolicyVisibilityAfterAnim = false;
                }
            }
            if (changed && performLayout) {
                this.mLayoutNeeded = BLUR;
                updateFocusedWindowLocked(3);
                performLayoutAndPlaceSurfacesLocked();
            }
        }
        if (wtoken.animation != null) {
            return BLUR;
        }
        return delayed;
    }

    public void setAppVisibility(IBinder token, boolean visible) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "setAppVisibility()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            AppWindowToken wtoken = findAppWindowToken(token);
            if (wtoken == null) {
                Log.w(TAG, "Attempted to set visibility of non-existing app token: " + token);
                return;
            }
            if (!this.mDisplayFrozen && this.mNextAppTransition != 0) {
                if (wtoken.hiddenRequested == visible) {
                    wtoken.hiddenRequested = !visible;
                    wtoken.setDummyAnimation();
                    this.mOpeningApps.remove(wtoken);
                    this.mClosingApps.remove(wtoken);
                    wtoken.inPendingTransaction = BLUR;
                    if (visible) {
                        this.mOpeningApps.add(wtoken);
                        wtoken.allDrawn = false;
                        wtoken.startingDisplayed = false;
                        wtoken.startingMoved = false;
                        if (wtoken.clientHidden) {
                            wtoken.clientHidden = false;
                            wtoken.sendAppVisibilityToClients();
                        }
                    } else {
                        this.mClosingApps.add(wtoken);
                    }
                    return;
                }
                return;
            }
            long origId = Binder.clearCallingIdentity();
            setTokenVisibilityLocked(wtoken, null, visible, 0, BLUR);
            wtoken.updateReportedVisibilityLocked();
            Binder.restoreCallingIdentity(origId);
        }
    }

    void unsetAppFreezingScreenLocked(AppWindowToken wtoken, boolean unfreezeSurfaceNow, boolean force) {
        if (wtoken.freezingScreen) {
            int N = wtoken.allAppWindows.size();
            boolean unfrozeWindows = false;
            for (int i = 0; i < N; i++) {
                WindowState w = wtoken.allAppWindows.get(i);
                if (w.mAppFreezing) {
                    w.mAppFreezing = false;
                    if (w.mSurface != null && !w.mOrientationChanging) {
                        w.mOrientationChanging = BLUR;
                    }
                    unfrozeWindows = BLUR;
                }
            }
            if (force || unfrozeWindows) {
                wtoken.freezingScreen = false;
                this.mAppsFreezingScreen--;
            }
            if (unfreezeSurfaceNow) {
                if (unfrozeWindows) {
                    this.mLayoutNeeded = BLUR;
                    performLayoutAndPlaceSurfacesLocked();
                }
                if (this.mAppsFreezingScreen == 0 && !this.mWindowsFreezingScreen) {
                    stopFreezingDisplayLocked();
                }
            }
        }
    }

    public void startAppFreezingScreenLocked(AppWindowToken wtoken, int configChanges) {
        if (!wtoken.hiddenRequested) {
            if (!wtoken.freezingScreen) {
                wtoken.freezingScreen = BLUR;
                this.mAppsFreezingScreen++;
                if (this.mAppsFreezingScreen == 1) {
                    startFreezingDisplayLocked();
                    this.mH.removeMessages(17);
                    this.mH.sendMessageDelayed(this.mH.obtainMessage(17), 5000L);
                }
            }
            int N = wtoken.allAppWindows.size();
            for (int i = 0; i < N; i++) {
                WindowState w = wtoken.allAppWindows.get(i);
                w.mAppFreezing = BLUR;
            }
        }
    }

    public void startAppFreezingScreen(IBinder token, int configChanges) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "setAppFreezingScreen()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            if (configChanges == 0) {
                if (!this.mDisplayFrozen) {
                }
            }
            AppWindowToken wtoken = findAppWindowToken(token);
            if (wtoken == null || wtoken.appToken == null) {
                Log.w(TAG, "Attempted to freeze screen with non-existing app token: " + wtoken);
            } else {
                long origId = Binder.clearCallingIdentity();
                startAppFreezingScreenLocked(wtoken, configChanges);
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public void stopAppFreezingScreen(IBinder token, boolean force) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "setAppFreezingScreen()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            AppWindowToken wtoken = findAppWindowToken(token);
            if (wtoken != null && wtoken.appToken != null) {
                long origId = Binder.clearCallingIdentity();
                unsetAppFreezingScreenLocked(wtoken, BLUR, force);
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public void removeAppToken(IBinder token) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "removeAppToken()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        AppWindowToken wtoken = null;
        AppWindowToken startingToken = null;
        boolean delayed = false;
        long origId = Binder.clearCallingIdentity();
        synchronized (this.mWindowMap) {
            WindowToken basewtoken = this.mTokenMap.remove(token);
            this.mTokenList.remove(basewtoken);
            if (basewtoken != null && (wtoken = basewtoken.appWindowToken) != null) {
                delayed = setTokenVisibilityLocked(wtoken, null, false, 0, BLUR);
                wtoken.inPendingTransaction = false;
                this.mOpeningApps.remove(wtoken);
                if (this.mClosingApps.contains(wtoken)) {
                    delayed = BLUR;
                } else if (this.mNextAppTransition != 0) {
                    this.mClosingApps.add(wtoken);
                    delayed = BLUR;
                }
                if (delayed) {
                    this.mExitingAppTokens.add(wtoken);
                }
                this.mAppTokens.remove(wtoken);
                wtoken.removed = BLUR;
                if (wtoken.startingData != null) {
                    startingToken = wtoken;
                }
                unsetAppFreezingScreenLocked(wtoken, BLUR, BLUR);
                if (this.mFocusedApp == wtoken) {
                    this.mFocusedApp = null;
                    updateFocusedWindowLocked(0);
                    this.mKeyWaiter.tickle();
                }
            } else {
                Log.w(TAG, "Attempted to remove non-existing app token: " + token);
            }
            if (!delayed && wtoken != null) {
                wtoken.updateReportedVisibilityLocked();
            }
        }
        Binder.restoreCallingIdentity(origId);
        if (startingToken != null) {
            Message m = this.mH.obtainMessage(6, startingToken);
            this.mH.sendMessage(m);
        }
    }

    private boolean tmpRemoveAppWindowsLocked(WindowToken token) {
        int NW = token.windows.size();
        for (int i = 0; i < NW; i++) {
            WindowState win = token.windows.get(i);
            this.mWindows.remove(win);
            int j = win.mChildWindows.size();
            while (j > 0) {
                j--;
                this.mWindows.remove(win.mChildWindows.get(j));
            }
        }
        if (NW > 0) {
            return BLUR;
        }
        return false;
    }

    void dumpAppTokensLocked() {
        for (int i = this.mAppTokens.size() - 1; i >= 0; i--) {
            Log.v(TAG, "  #" + i + ": " + this.mAppTokens.get(i).token);
        }
    }

    void dumpWindowsLocked() {
        for (int i = this.mWindows.size() - 1; i >= 0; i--) {
            Log.v(TAG, "  #" + i + ": " + this.mWindows.get(i));
        }
    }

    private int findWindowOffsetLocked(int tokenPos) {
        int NW = this.mWindows.size();
        if (tokenPos >= this.mAppTokens.size()) {
            int i = NW;
            while (i > 0) {
                i--;
                if (((WindowState) this.mWindows.get(i)).getAppToken() != null) {
                    return i + 1;
                }
            }
        }
        while (tokenPos > 0) {
            AppWindowToken wtoken = this.mAppTokens.get(tokenPos - 1);
            int i2 = wtoken.windows.size();
            while (i2 > 0) {
                i2--;
                WindowState win = wtoken.windows.get(i2);
                int j = win.mChildWindows.size();
                while (j > 0) {
                    j--;
                    WindowState cwin = (WindowState) win.mChildWindows.get(j);
                    if (cwin.mSubLayer >= 0) {
                        for (int pos = NW - 1; pos >= 0; pos--) {
                            if (this.mWindows.get(pos) == cwin) {
                                return pos + 1;
                            }
                        }
                    }
                }
                for (int pos2 = NW - 1; pos2 >= 0; pos2--) {
                    if (this.mWindows.get(pos2) == win) {
                        return pos2 + 1;
                    }
                }
            }
            tokenPos--;
        }
        return 0;
    }

    private final int reAddWindowLocked(int index, WindowState win) {
        int NCW = win.mChildWindows.size();
        boolean added = false;
        for (int j = 0; j < NCW; j++) {
            WindowState cwin = (WindowState) win.mChildWindows.get(j);
            if (!added && cwin.mSubLayer >= 0) {
                this.mWindows.add(index, win);
                index++;
                added = BLUR;
            }
            this.mWindows.add(index, cwin);
            index++;
        }
        if (!added) {
            this.mWindows.add(index, win);
            return index + 1;
        }
        return index;
    }

    private final int reAddAppWindowsLocked(int index, WindowToken token) {
        int NW = token.windows.size();
        for (int i = 0; i < NW; i++) {
            index = reAddWindowLocked(index, token.windows.get(i));
        }
        return index;
    }

    public void moveAppToken(int index, IBinder token) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "moveAppToken()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            AppWindowToken wtoken = findAppWindowToken(token);
            if (wtoken == null || !this.mAppTokens.remove(wtoken)) {
                Log.w(TAG, "Attempting to reorder token that doesn't exist: " + token + " (" + wtoken + ")");
                return;
            }
            this.mAppTokens.add(index, wtoken);
            long origId = Binder.clearCallingIdentity();
            if (tmpRemoveAppWindowsLocked(wtoken)) {
                reAddAppWindowsLocked(findWindowOffsetLocked(index), wtoken);
                updateFocusedWindowLocked(3);
                this.mLayoutNeeded = BLUR;
                performLayoutAndPlaceSurfacesLocked();
            }
            Binder.restoreCallingIdentity(origId);
        }
    }

    private void removeAppTokensLocked(List<IBinder> tokens) {
        int N = tokens.size();
        int i = 0;
        while (i < N) {
            IBinder token = tokens.get(i);
            AppWindowToken wtoken = findAppWindowToken(token);
            if (!this.mAppTokens.remove(wtoken)) {
                Log.w(TAG, "Attempting to reorder token that doesn't exist: " + token + " (" + wtoken + ")");
                i--;
                N--;
            }
            i++;
        }
    }

    private void moveAppWindowsLocked(List<IBinder> tokens, int tokenPos) {
        int N = tokens.size();
        for (int i = 0; i < N; i++) {
            WindowToken token = this.mTokenMap.get(tokens.get(i));
            if (token != null) {
                tmpRemoveAppWindowsLocked(token);
            }
        }
        int pos = findWindowOffsetLocked(tokenPos);
        for (int i2 = 0; i2 < N; i2++) {
            WindowToken token2 = this.mTokenMap.get(tokens.get(i2));
            if (token2 != null) {
                pos = reAddAppWindowsLocked(pos, token2);
            }
        }
        updateFocusedWindowLocked(3);
        this.mLayoutNeeded = BLUR;
        performLayoutAndPlaceSurfacesLocked();
    }

    public void moveAppTokensToTop(List<IBinder> tokens) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "moveAppTokensToTop()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        long origId = Binder.clearCallingIdentity();
        synchronized (this.mWindowMap) {
            removeAppTokensLocked(tokens);
            int N = tokens.size();
            for (int i = 0; i < N; i++) {
                AppWindowToken wt = findAppWindowToken(tokens.get(i));
                if (wt != null) {
                    this.mAppTokens.add(wt);
                }
            }
            moveAppWindowsLocked(tokens, this.mAppTokens.size());
        }
        Binder.restoreCallingIdentity(origId);
    }

    public void moveAppTokensToBottom(List<IBinder> tokens) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "moveAppTokensToBottom()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        long origId = Binder.clearCallingIdentity();
        synchronized (this.mWindowMap) {
            removeAppTokensLocked(tokens);
            int N = tokens.size();
            int pos = 0;
            for (int i = 0; i < N; i++) {
                AppWindowToken wt = findAppWindowToken(tokens.get(i));
                if (wt != null) {
                    this.mAppTokens.add(pos, wt);
                    pos++;
                }
            }
            moveAppWindowsLocked(tokens, 0);
        }
        Binder.restoreCallingIdentity(origId);
    }

    public void disableKeyguard(IBinder token, String tag) {
        if (this.mContext.checkCallingPermission("android.permission.DISABLE_KEYGUARD") != 0) {
            throw new SecurityException("Requires DISABLE_KEYGUARD permission");
        }
        this.mKeyguardDisabled.acquire(token, tag);
    }

    public void reenableKeyguard(IBinder token) {
        if (this.mContext.checkCallingPermission("android.permission.DISABLE_KEYGUARD") != 0) {
            throw new SecurityException("Requires DISABLE_KEYGUARD permission");
        }
        synchronized (this.mKeyguardDisabled) {
            this.mKeyguardDisabled.release(token);
            if (!this.mKeyguardDisabled.isAcquired()) {
                this.mWaitingUntilKeyguardReenabled = BLUR;
                while (this.mWaitingUntilKeyguardReenabled) {
                    try {
                        this.mKeyguardDisabled.wait();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }
    }

    public void exitKeyguardSecurely(final IOnKeyguardExitResult callback) {
        if (this.mContext.checkCallingPermission("android.permission.DISABLE_KEYGUARD") != 0) {
            throw new SecurityException("Requires DISABLE_KEYGUARD permission");
        }
        this.mPolicy.exitKeyguardSecurely(new WindowManagerPolicy.OnKeyguardExitResult() { // from class: com.android.server.WindowManagerService.2
            public void onKeyguardExitResult(boolean success) {
                try {
                    callback.onKeyguardExitResult(success);
                } catch (RemoteException e) {
                }
            }
        });
    }

    public boolean inKeyguardRestrictedInputMode() {
        return this.mPolicy.inKeyguardRestrictedKeyInputMode();
    }

    static float fixScale(float scale) {
        if (scale < 0.0f) {
            scale = 0.0f;
        } else if (scale > 20.0f) {
            scale = 20.0f;
        }
        return Math.abs(scale);
    }

    public void setAnimationScale(int which, float scale) {
        if (!checkCallingPermission("android.permission.SET_ANIMATION_SCALE", "setAnimationScale()")) {
            throw new SecurityException("Requires SET_ANIMATION_SCALE permission");
        }
        if (scale < 0.0f) {
            scale = 0.0f;
        } else if (scale > 20.0f) {
            scale = 20.0f;
        }
        float scale2 = Math.abs(scale);
        switch (which) {
            case 0:
                this.mWindowAnimationScale = fixScale(scale2);
                break;
            case 1:
                this.mTransitionAnimationScale = fixScale(scale2);
                break;
        }
        this.mH.obtainMessage(14).sendToTarget();
    }

    public void setAnimationScales(float[] scales) {
        if (!checkCallingPermission("android.permission.SET_ANIMATION_SCALE", "setAnimationScale()")) {
            throw new SecurityException("Requires SET_ANIMATION_SCALE permission");
        }
        if (scales != null) {
            if (scales.length >= 1) {
                this.mWindowAnimationScale = fixScale(scales[0]);
            }
            if (scales.length >= 2) {
                this.mTransitionAnimationScale = fixScale(scales[1]);
            }
        }
        this.mH.obtainMessage(14).sendToTarget();
    }

    public float getAnimationScale(int which) {
        switch (which) {
            case 0:
                return this.mWindowAnimationScale;
            case 1:
                return this.mTransitionAnimationScale;
            default:
                return 0.0f;
        }
    }

    public float[] getAnimationScales() {
        return new float[]{this.mWindowAnimationScale, this.mTransitionAnimationScale};
    }

    public int getSwitchState(int sw) {
        if (!checkCallingPermission("android.permission.READ_INPUT_STATE", "getSwitchState()")) {
            throw new SecurityException("Requires READ_INPUT_STATE permission");
        }
        return KeyInputQueue.getSwitchState(sw);
    }

    public int getSwitchStateForDevice(int devid, int sw) {
        if (!checkCallingPermission("android.permission.READ_INPUT_STATE", "getSwitchStateForDevice()")) {
            throw new SecurityException("Requires READ_INPUT_STATE permission");
        }
        return KeyInputQueue.getSwitchState(devid, sw);
    }

    public int getScancodeState(int sw) {
        if (!checkCallingPermission("android.permission.READ_INPUT_STATE", "getScancodeState()")) {
            throw new SecurityException("Requires READ_INPUT_STATE permission");
        }
        return KeyInputQueue.getScancodeState(sw);
    }

    public int getScancodeStateForDevice(int devid, int sw) {
        if (!checkCallingPermission("android.permission.READ_INPUT_STATE", "getScancodeStateForDevice()")) {
            throw new SecurityException("Requires READ_INPUT_STATE permission");
        }
        return KeyInputQueue.getScancodeState(devid, sw);
    }

    public int getKeycodeState(int sw) {
        if (!checkCallingPermission("android.permission.READ_INPUT_STATE", "getKeycodeState()")) {
            throw new SecurityException("Requires READ_INPUT_STATE permission");
        }
        return KeyInputQueue.getKeycodeState(sw);
    }

    public int getKeycodeStateForDevice(int devid, int sw) {
        if (!checkCallingPermission("android.permission.READ_INPUT_STATE", "getKeycodeStateForDevice()")) {
            throw new SecurityException("Requires READ_INPUT_STATE permission");
        }
        return KeyInputQueue.getKeycodeState(devid, sw);
    }

    public boolean hasKeys(int[] keycodes, boolean[] keyExists) {
        return KeyInputQueue.hasKeys(keycodes, keyExists);
    }

    public void enableScreenAfterBoot() {
        synchronized (this.mWindowMap) {
            if (!this.mSystemBooted) {
                this.mSystemBooted = BLUR;
                performEnableScreen();
            }
        }
    }

    public void enableScreenIfNeededLocked() {
        if (!this.mDisplayEnabled && this.mSystemBooted) {
            this.mH.sendMessage(this.mH.obtainMessage(16));
        }
    }

    public void performEnableScreen() {
        synchronized (this.mWindowMap) {
            if (!this.mDisplayEnabled) {
                if (this.mSystemBooted) {
                    int N = this.mWindows.size();
                    for (int i = 0; i < N; i++) {
                        WindowState w = (WindowState) this.mWindows.get(i);
                        if (w.isVisibleLw() && !w.isDisplayedLw()) {
                            return;
                        }
                    }
                    this.mDisplayEnabled = BLUR;
                    try {
                        IBinder surfaceFlinger = ServiceManager.getService("SurfaceFlinger");
                        if (surfaceFlinger != null) {
                            Parcel data = Parcel.obtain();
                            data.writeInterfaceToken("android.ui.ISurfaceComposer");
                            surfaceFlinger.transact(1, data, null, 0);
                            data.recycle();
                        }
                    } catch (RemoteException e) {
                        Log.e(TAG, "Boot completed: SurfaceFlinger is dead!");
                    }
                    this.mPolicy.enableScreenAfterBoot();
                    setRotationUnchecked(-1000, false, this.mLastRotationFlags | 1);
                }
            }
        }
    }

    public void setInTouchMode(boolean mode) {
        synchronized (this.mWindowMap) {
            this.mInTouchMode = mode;
        }
    }

    public void setRotation(int rotation, boolean alwaysSendConfiguration, int animFlags) {
        if (!checkCallingPermission("android.permission.SET_ORIENTATION", "setRotation()")) {
            throw new SecurityException("Requires SET_ORIENTATION permission");
        }
        setRotationUnchecked(rotation, alwaysSendConfiguration, animFlags);
    }

    public void setRotationUnchecked(int rotation, boolean alwaysSendConfiguration, int animFlags) {
        boolean changed;
        long origId = Binder.clearCallingIdentity();
        synchronized (this.mWindowMap) {
            changed = setRotationUncheckedLocked(rotation, animFlags);
        }
        if (changed) {
            sendNewConfiguration();
            synchronized (this.mWindowMap) {
                this.mLayoutNeeded = BLUR;
                performLayoutAndPlaceSurfacesLocked();
            }
        } else if (alwaysSendConfiguration) {
            sendNewConfiguration();
        }
        Binder.restoreCallingIdentity(origId);
    }

    public boolean setRotationUncheckedLocked(int rotation, int animFlags) {
        if (rotation == -1000) {
            int rotation2 = this.mRequestedRotation;
        } else {
            this.mRequestedRotation = rotation;
            this.mLastRotationFlags = animFlags;
        }
        int rotation3 = this.mPolicy.rotationForOrientationLw(this.mForcedAppOrientation, this.mRotation, this.mDisplayEnabled);
        boolean changed = this.mDisplayEnabled && this.mRotation != rotation3;
        if (changed) {
            this.mRotation = rotation3;
            this.mWindowsFreezingScreen = BLUR;
            this.mH.removeMessages(11);
            this.mH.sendMessageDelayed(this.mH.obtainMessage(11), 2000L);
            startFreezingDisplayLocked();
            Log.i(TAG, "Setting rotation to " + rotation3 + ", animFlags=" + animFlags);
            this.mQueue.setOrientation(rotation3);
            if (this.mDisplayEnabled) {
                Surface.setOrientation(0, rotation3, animFlags);
            }
            for (int i = this.mWindows.size() - 1; i >= 0; i--) {
                WindowState w = (WindowState) this.mWindows.get(i);
                if (w.mSurface != null) {
                    w.mOrientationChanging = BLUR;
                }
            }
            for (int i2 = this.mRotationWatchers.size() - 1; i2 >= 0; i2--) {
                try {
                    this.mRotationWatchers.get(i2).onRotationChanged(rotation3);
                } catch (RemoteException e) {
                }
            }
        }
        return changed;
    }

    public int getRotation() {
        return this.mRotation;
    }

    public int watchRotation(IRotationWatcher watcher) {
        int i;
        final IBinder watcherBinder = watcher.asBinder();
        IBinder.DeathRecipient dr = new IBinder.DeathRecipient() { // from class: com.android.server.WindowManagerService.3
            @Override // android.os.IBinder.DeathRecipient
            public void binderDied() {
                synchronized (WindowManagerService.this.mWindowMap) {
                    int i2 = 0;
                    while (i2 < WindowManagerService.this.mRotationWatchers.size()) {
                        if (watcherBinder == WindowManagerService.this.mRotationWatchers.get(i2).asBinder()) {
                            IRotationWatcher removed = WindowManagerService.this.mRotationWatchers.remove(i2);
                            if (removed != null) {
                                removed.asBinder().unlinkToDeath(this, 0);
                            }
                            i2--;
                        }
                        i2++;
                    }
                }
            }
        };
        synchronized (this.mWindowMap) {
            try {
                watcher.asBinder().linkToDeath(dr, 0);
                this.mRotationWatchers.add(watcher);
            } catch (RemoteException e) {
            }
            i = this.mRotation;
        }
        return i;
    }

    public boolean startViewServer(int port) {
        if (!isSystemSecure() && checkCallingPermission("android.permission.DUMP", "startViewServer") && port >= 1024) {
            if (this.mViewServer != null) {
                if (!this.mViewServer.isRunning()) {
                    try {
                        return this.mViewServer.start();
                    } catch (IOException e) {
                        Log.w(TAG, "View server did not start");
                    }
                }
                return false;
            }
            try {
                this.mViewServer = new ViewServer(this, port);
                return this.mViewServer.start();
            } catch (IOException e2) {
                Log.w(TAG, "View server did not start");
                return false;
            }
        }
        return false;
    }

    private boolean isSystemSecure() {
        if ("1".equals(SystemProperties.get(SYSTEM_SECURE, "1")) && "0".equals(SystemProperties.get(SYSTEM_DEBUGGABLE, "0"))) {
            return BLUR;
        }
        return false;
    }

    public boolean stopViewServer() {
        if (!isSystemSecure() && checkCallingPermission("android.permission.DUMP", "stopViewServer") && this.mViewServer != null) {
            return this.mViewServer.stop();
        }
        return false;
    }

    public boolean isViewServerRunning() {
        if (!isSystemSecure() && checkCallingPermission("android.permission.DUMP", "isViewServerRunning")) {
            if (this.mViewServer == null || !this.mViewServer.isRunning()) {
                return false;
            }
            return BLUR;
        }
        return false;
    }

    boolean viewServerListWindows(Socket client) {
        Object[] windows;
        if (isSystemSecure()) {
            return false;
        }
        boolean result = BLUR;
        synchronized (this.mWindowMap) {
            windows = this.mWindows.toArray(new Object[this.mWindows.size()]);
        }
        BufferedWriter out = null;
        try {
            OutputStream clientStream = client.getOutputStream();
            BufferedWriter out2 = new BufferedWriter(new OutputStreamWriter(clientStream), 8192);
            try {
                for (Object obj : windows) {
                    WindowState w = (WindowState) obj;
                    out2.write(Integer.toHexString(System.identityHashCode(w)));
                    out2.write(32);
                    out2.append(w.mAttrs.getTitle());
                    out2.write(10);
                }
                out2.write("DONE.\n");
                out2.flush();
                if (out2 != null) {
                    try {
                        out2.close();
                    } catch (IOException e) {
                        result = false;
                    }
                }
            } catch (Exception e2) {
                out = out2;
                result = false;
                if (out != null) {
                    try {
                        out.close();
                    } catch (IOException e3) {
                        result = false;
                    }
                }
                return result;
            } catch (Throwable th) {
                th = th;
                out = out2;
                if (out != null) {
                    try {
                        out.close();
                    } catch (IOException e4) {
                    }
                }
                throw th;
            }
        } catch (Exception e5) {
        } catch (Throwable th2) {
            th = th2;
        }
        return result;
    }

    boolean viewServerWindowCommand(Socket client, String command, String parameters) {
        WindowState window;
        if (isSystemSecure()) {
            return false;
        }
        boolean success = BLUR;
        Parcel data = null;
        Parcel reply = null;
        try {
            try {
                int index = parameters.indexOf(32);
                if (index == -1) {
                    index = parameters.length();
                }
                String code = parameters.substring(0, index);
                int hashCode = "ffffffff".equals(code) ? -1 : Integer.parseInt(code, 16);
                parameters = index < parameters.length() ? parameters.substring(index + 1) : "";
                window = findWindow(hashCode);
            } catch (Exception e) {
                Log.w(TAG, "Could not send command " + command + " with parameters " + parameters, e);
                success = false;
                if (data != null) {
                    data.recycle();
                }
                if (reply != null) {
                    reply.recycle();
                }
            }
            if (window == null) {
                return false;
            }
            data = Parcel.obtain();
            data.writeInterfaceToken("android.view.IWindow");
            data.writeString(command);
            data.writeString(parameters);
            data.writeInt(1);
            ParcelFileDescriptor.fromSocket(client).writeToParcel(data, 0);
            reply = Parcel.obtain();
            IBinder binder = window.mClient.asBinder();
            binder.transact(1, data, reply, 0);
            reply.readException();
            if (data != null) {
                data.recycle();
            }
            if (reply != null) {
                reply.recycle();
            }
            return success;
        } finally {
            if (data != null) {
                data.recycle();
            }
            if (reply != null) {
                reply.recycle();
            }
        }
    }

    private WindowState findWindow(int hashCode) {
        if (hashCode == -1) {
            return getFocusedWindow();
        }
        synchronized (this.mWindowMap) {
            ArrayList windows = this.mWindows;
            int count = windows.size();
            for (int i = 0; i < count; i++) {
                WindowState w = (WindowState) windows.get(i);
                if (System.identityHashCode(w) == hashCode) {
                    return w;
                }
            }
            return null;
        }
    }

    void sendNewConfiguration() {
        try {
            this.mActivityManager.updateConfiguration((Configuration) null);
        } catch (RemoteException e) {
        }
    }

    public Configuration computeNewConfiguration() {
        Configuration computeNewConfigurationLocked;
        synchronized (this.mWindowMap) {
            computeNewConfigurationLocked = computeNewConfigurationLocked();
        }
        return computeNewConfigurationLocked;
    }

    Configuration computeNewConfigurationLocked() {
        Configuration config = new Configuration();
        if (!computeNewConfigurationLocked(config)) {
            return null;
        }
        Log.i(TAG, "Config changed: " + config);
        long now = SystemClock.uptimeMillis();
        if (this.mFreezeGcPending == 0) {
            this.mFreezeGcPending = now;
        } else if (now > this.mFreezeGcPending + 1000) {
            this.mH.removeMessages(15);
            Runtime.getRuntime().gc();
            this.mFreezeGcPending = now;
        }
        return config;
    }

    boolean computeNewConfigurationLocked(Configuration config) {
        if (this.mDisplay == null) {
            return false;
        }
        this.mQueue.getInputConfiguration(config);
        int dw = this.mDisplay.getWidth();
        int dh = this.mDisplay.getHeight();
        int orientation = 3;
        if (dw < dh) {
            orientation = 1;
        } else if (dw > dh) {
            orientation = 2;
        }
        config.orientation = orientation;
        DisplayMetrics dm = new DisplayMetrics();
        this.mDisplay.getMetrics(dm);
        CompatibilityInfo.updateCompatibleScreenFrame(dm, orientation, this.mCompatibleScreenFrame);
        if (this.mScreenLayout == 0) {
            int longSize = dw;
            int shortSize = dh;
            if (longSize < shortSize) {
                longSize = shortSize;
                shortSize = longSize;
            }
            int longSize2 = (int) (longSize / dm.density);
            int shortSize2 = (int) (shortSize / dm.density);
            if (longSize2 < 470) {
                this.mScreenLayout = 17;
            } else {
                if (longSize2 > 640 && shortSize2 >= 480) {
                    this.mScreenLayout = 3;
                } else {
                    this.mScreenLayout = 2;
                    if (shortSize2 > 321 || longSize2 > 570) {
                        this.mScreenLayout |= 268435456;
                    }
                }
                if ((longSize2 * 3) / 5 >= shortSize2 - 1) {
                    this.mScreenLayout |= 32;
                } else {
                    this.mScreenLayout |= 16;
                }
            }
        }
        config.screenLayout = this.mScreenLayout;
        config.keyboardHidden = 1;
        config.hardKeyboardHidden = 1;
        this.mPolicy.adjustConfigurationLw(config);
        return BLUR;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void wakeupIfNeeded(WindowState targetWin, int eventType) {
        long curTime = SystemClock.uptimeMillis();
        if (eventType == 3 || eventType == 1) {
            if (this.mLastTouchEventType != eventType || curTime - this.mLastUserActivityCallTime >= 1000) {
                this.mLastUserActivityCallTime = curTime;
                this.mLastTouchEventType = eventType;
            } else {
                return;
            }
        }
        if (targetWin == null || targetWin.mAttrs.type != 2004) {
            this.mPowerManager.userActivity(curTime, false, eventType, false);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int eventType(MotionEvent ev) {
        float size = ev.getSize();
        switch (ev.getAction()) {
            case 0:
                this.mEventSize = size;
                return this.mEventSize > CHEEK_THRESHOLD ? 1 : 2;
            case 1:
                if (size > this.mEventSize) {
                    this.mEventSize = size;
                }
                return this.mEventSize > CHEEK_THRESHOLD ? 1 : 4;
            case 2:
                int N = ev.getHistorySize();
                if (size > this.mEventSize) {
                    this.mEventSize = size;
                }
                if (this.mEventSize > CHEEK_THRESHOLD) {
                    return 1;
                }
                for (int i = 0; i < N; i++) {
                    float size2 = ev.getHistoricalSize(i);
                    if (size2 > this.mEventSize) {
                        this.mEventSize = size2;
                    }
                    if (this.mEventSize > CHEEK_THRESHOLD) {
                        return 1;
                    }
                }
                return ev.getEventTime() < ev.getDownTime() + 300 ? 2 : 3;
            default:
                return 0;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dispatchPointer(KeyInputQueue.QueuedEvent qev, MotionEvent ev, int pid, int uid) {
        WindowState out;
        Object targetObj = this.mKeyWaiter.waitForNextEventTarget(null, qev, ev, BLUR, false, pid, uid);
        int action = ev.getAction();
        if (action == 1) {
            this.mKeyWaiter.mMotionTarget = null;
            this.mPowerManager.logPointerUpEvent();
        } else if (action == 0) {
            this.mPowerManager.logPointerDownEvent();
        }
        if (targetObj == null) {
            if (action != 2) {
                Log.w(TAG, "No window to dispatch pointer action " + ev.getAction());
            }
            if (qev != null) {
                this.mQueue.recycleEvent(qev);
            }
            ev.recycle();
            return 0;
        }
        if (targetObj == this.mKeyWaiter.CONSUMED_EVENT_TOKEN) {
            if (qev != null) {
                this.mQueue.recycleEvent(qev);
            }
            ev.recycle();
            return 1;
        }
        WindowState target = (WindowState) targetObj;
        long eventTime = ev.getEventTime();
        if (uid != 0 && uid != target.mSession.mUid && this.mContext.checkPermission("android.permission.INJECT_EVENTS", pid, uid) != 0) {
            Log.w(TAG, "Permission denied: injecting pointer event from pid " + pid + " uid " + uid + " to window " + target + " owned by uid " + target.mSession.mUid);
            if (qev != null) {
                this.mQueue.recycleEvent(qev);
            }
            ev.recycle();
            return -1;
        }
        if ((target.mAttrs.flags & 32768) != 0) {
            boolean cheekPress = this.mPolicy.isCheekPressedAgainstScreen(ev);
            boolean returnFlag = false;
            if (action == 0) {
                this.mFatTouch = false;
                if (cheekPress) {
                    this.mFatTouch = BLUR;
                    returnFlag = BLUR;
                }
            } else if (action == 1) {
                if (this.mFatTouch) {
                    this.mFatTouch = false;
                    returnFlag = BLUR;
                } else if (cheekPress) {
                    ev.setAction(3);
                    action = 3;
                }
            } else if (action == 2) {
                if (this.mFatTouch) {
                    returnFlag = BLUR;
                } else if (cheekPress) {
                    ev.setAction(3);
                    action = 3;
                    this.mFatTouch = BLUR;
                }
            }
            if (returnFlag) {
                if (qev != null) {
                    this.mQueue.recycleEvent(qev);
                }
                ev.recycle();
                return 0;
            }
        }
        if (action == 2) {
            long nextEventTime = this.mLastTouchEventTime + this.mMinWaitTimeBetweenTouchEvents;
            long now = SystemClock.uptimeMillis();
            if (now < nextEventTime) {
                try {
                    Thread.sleep(nextEventTime - now);
                } catch (InterruptedException e) {
                }
                this.mLastTouchEventTime = nextEventTime;
            } else {
                this.mLastTouchEventTime = now;
            }
        }
        synchronized (this.mWindowMap) {
            if (qev != null && action == 2) {
                this.mKeyWaiter.bindTargetWindowLocked(target, 1, qev);
                ev = null;
            } else {
                if (action == 0 && (out = this.mKeyWaiter.mOutsideTouchTargets) != null) {
                    MotionEvent oev = MotionEvent.obtain(ev);
                    oev.setAction(4);
                    do {
                        Rect frame = out.mFrame;
                        oev.offsetLocation(-frame.left, -frame.top);
                        try {
                            out.mClient.dispatchPointer(oev, eventTime);
                        } catch (RemoteException e2) {
                            Log.i(TAG, "WINDOW DIED during outside motion dispatch: " + out);
                        }
                        oev.offsetLocation(frame.left, frame.top);
                        out = out.mNextOutsideTouch;
                    } while (out != null);
                    this.mKeyWaiter.mOutsideTouchTargets = null;
                }
                Rect frame2 = target.mFrame;
                ev.offsetLocation(-frame2.left, -frame2.top);
                this.mKeyWaiter.bindTargetWindowLocked(target);
            }
        }
        try {
            target.mClient.dispatchPointer(ev, eventTime);
            return 1;
        } catch (RemoteException e3) {
            Log.i(TAG, "WINDOW DIED during motion dispatch: " + target);
            this.mKeyWaiter.mMotionTarget = null;
            try {
                removeWindow(target.mSession, target.mClient);
            } catch (NoSuchElementException e4) {
            }
            return 0;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dispatchTrackball(KeyInputQueue.QueuedEvent qev, MotionEvent ev, int pid, int uid) {
        Object focusObj = this.mKeyWaiter.waitForNextEventTarget(null, qev, ev, false, false, pid, uid);
        if (focusObj == null) {
            Log.w(TAG, "No focus window, dropping trackball: " + ev);
            if (qev != null) {
                this.mQueue.recycleEvent(qev);
            }
            ev.recycle();
            return 0;
        }
        if (focusObj == this.mKeyWaiter.CONSUMED_EVENT_TOKEN) {
            if (qev != null) {
                this.mQueue.recycleEvent(qev);
            }
            ev.recycle();
            return 1;
        }
        WindowState focus = (WindowState) focusObj;
        if (uid != 0 && uid != focus.mSession.mUid && this.mContext.checkPermission("android.permission.INJECT_EVENTS", pid, uid) != 0) {
            Log.w(TAG, "Permission denied: injecting key event from pid " + pid + " uid " + uid + " to window " + focus + " owned by uid " + focus.mSession.mUid);
            if (qev != null) {
                this.mQueue.recycleEvent(qev);
            }
            ev.recycle();
            return -1;
        }
        long eventTime = ev.getEventTime();
        synchronized (this.mWindowMap) {
            if (qev != null) {
                if (ev.getAction() == 2) {
                    this.mKeyWaiter.bindTargetWindowLocked(focus, 2, qev);
                    ev = null;
                }
            }
            this.mKeyWaiter.bindTargetWindowLocked(focus);
        }
        try {
            focus.mClient.dispatchTrackball(ev, eventTime);
            return 1;
        } catch (RemoteException e) {
            Log.i(TAG, "WINDOW DIED during key dispatch: " + focus);
            try {
                removeWindow(focus.mSession, focus.mClient);
            } catch (NoSuchElementException e2) {
            }
            return 0;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dispatchKey(KeyEvent event, int pid, int uid) {
        Object focusObj = this.mKeyWaiter.waitForNextEventTarget(event, null, null, false, false, pid, uid);
        if (focusObj == null) {
            Log.w(TAG, "No focus window, dropping: " + event);
            return 0;
        }
        if (focusObj == this.mKeyWaiter.CONSUMED_EVENT_TOKEN) {
            return 1;
        }
        WindowState focus = (WindowState) focusObj;
        if (uid != 0 && uid != focus.mSession.mUid && this.mContext.checkPermission("android.permission.INJECT_EVENTS", pid, uid) != 0) {
            Log.w(TAG, "Permission denied: injecting key event from pid " + pid + " uid " + uid + " to window " + focus + " owned by uid " + focus.mSession.mUid);
            return -1;
        }
        synchronized (this.mWindowMap) {
            this.mKeyWaiter.bindTargetWindowLocked(focus);
        }
        this.mKeyWaiter.recordDispatchState(event, focus);
        try {
            focus.mClient.dispatchKey(event);
            return 1;
        } catch (RemoteException e) {
            Log.i(TAG, "WINDOW DIED during key dispatch: " + focus);
            try {
                removeWindow(focus.mSession, focus.mClient);
            } catch (NoSuchElementException e2) {
            }
            return 0;
        }
    }

    public void pauseKeyDispatching(IBinder _token) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "pauseKeyDispatching()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            WindowToken token = this.mTokenMap.get(_token);
            if (token != null) {
                this.mKeyWaiter.pauseDispatchingLocked(token);
            }
        }
    }

    public void resumeKeyDispatching(IBinder _token) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "resumeKeyDispatching()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            WindowToken token = this.mTokenMap.get(_token);
            if (token != null) {
                this.mKeyWaiter.resumeDispatchingLocked(token);
            }
        }
    }

    public void setEventDispatching(boolean enabled) {
        if (!checkCallingPermission("android.permission.MANAGE_APP_TOKENS", "resumeKeyDispatching()")) {
            throw new SecurityException("Requires MANAGE_APP_TOKENS permission");
        }
        synchronized (this.mWindowMap) {
            this.mKeyWaiter.setEventDispatchingLocked(enabled);
        }
    }

    public boolean injectKeyEvent(KeyEvent ev, boolean sync) {
        long downTime = ev.getDownTime();
        long eventTime = ev.getEventTime();
        int action = ev.getAction();
        int code = ev.getKeyCode();
        int repeatCount = ev.getRepeatCount();
        int metaState = ev.getMetaState();
        int deviceId = ev.getDeviceId();
        int scancode = ev.getScanCode();
        if (eventTime == 0) {
            eventTime = SystemClock.uptimeMillis();
        }
        if (downTime == 0) {
            downTime = eventTime;
        }
        KeyEvent newEvent = new KeyEvent(downTime, eventTime, action, code, repeatCount, metaState, deviceId, scancode, 8);
        int pid = Binder.getCallingPid();
        int uid = Binder.getCallingUid();
        long ident = Binder.clearCallingIdentity();
        int result = dispatchKey(newEvent, pid, uid);
        if (sync) {
            this.mKeyWaiter.waitForNextEventTarget(null, null, null, false, BLUR, pid, uid);
        }
        Binder.restoreCallingIdentity(ident);
        switch (result) {
            case -1:
                throw new SecurityException("Injecting to another application requires INJECT_EVENT permission");
            case 0:
            default:
                return false;
            case 1:
                return BLUR;
        }
    }

    public boolean injectPointerEvent(MotionEvent ev, boolean sync) {
        int pid = Binder.getCallingPid();
        int uid = Binder.getCallingUid();
        long ident = Binder.clearCallingIdentity();
        int result = dispatchPointer(null, ev, pid, uid);
        if (sync) {
            this.mKeyWaiter.waitForNextEventTarget(null, null, null, false, BLUR, pid, uid);
        }
        Binder.restoreCallingIdentity(ident);
        switch (result) {
            case -1:
                throw new SecurityException("Injecting to another application requires INJECT_EVENT permission");
            case 0:
            default:
                return false;
            case 1:
                return BLUR;
        }
    }

    public boolean injectTrackballEvent(MotionEvent ev, boolean sync) {
        int pid = Binder.getCallingPid();
        int uid = Binder.getCallingUid();
        long ident = Binder.clearCallingIdentity();
        int result = dispatchTrackball(null, ev, pid, uid);
        if (sync) {
            this.mKeyWaiter.waitForNextEventTarget(null, null, null, false, BLUR, pid, uid);
        }
        Binder.restoreCallingIdentity(ident);
        switch (result) {
            case -1:
                throw new SecurityException("Injecting to another application requires INJECT_EVENT permission");
            case 0:
            default:
                return false;
            case 1:
                return BLUR;
        }
    }

    private WindowState getFocusedWindow() {
        WindowState focusedWindowLocked;
        synchronized (this.mWindowMap) {
            focusedWindowLocked = getFocusedWindowLocked();
        }
        return focusedWindowLocked;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public WindowState getFocusedWindowLocked() {
        return this.mCurrentFocus;
    }

    final class KeyWaiter {
        public static final int RETURN_NOTHING = 0;
        public static final int RETURN_PENDING_POINTER = 1;
        public static final int RETURN_PENDING_TRACKBALL = 2;
        WindowState mMotionTarget;
        WindowState mOutsideTouchTargets;
        private DispatchState mDispatchState = null;
        final Object SKIP_TARGET_TOKEN = new Object();
        final Object CONSUMED_EVENT_TOKEN = new Object();
        private WindowState mLastWin = null;
        private IBinder mLastBinder = null;
        private boolean mFinished = WindowManagerService.BLUR;
        private boolean mGotFirstWindow = false;
        private boolean mEventDispatching = WindowManagerService.BLUR;
        private long mTimeToSwitch = 0;
        boolean mWasFrozen = false;

        KeyWaiter() {
        }

        public class DispatchState {
            private WindowState curFocus;
            private KeyEvent event;
            private boolean eventDispatching;
            private boolean finished;
            private WindowState focus;
            private boolean focusPaused;
            private boolean gotFirstWindow;
            private IBinder lastBinder;
            private WindowState lastWin;
            private long time = System.currentTimeMillis();
            private long timeToSwitch;
            private boolean wasFrozen;

            DispatchState(KeyEvent theEvent, WindowState theFocus) {
                this.focus = theFocus;
                this.event = theEvent;
                this.lastWin = KeyWaiter.this.mLastWin;
                this.lastBinder = KeyWaiter.this.mLastBinder;
                this.finished = KeyWaiter.this.mFinished;
                this.gotFirstWindow = KeyWaiter.this.mGotFirstWindow;
                this.eventDispatching = KeyWaiter.this.mEventDispatching;
                this.timeToSwitch = KeyWaiter.this.mTimeToSwitch;
                this.wasFrozen = KeyWaiter.this.mWasFrozen;
                this.curFocus = WindowManagerService.this.mCurrentFocus;
                if (theFocus == null || theFocus.mToken == null) {
                    Log.i(WindowManagerService.TAG, "focus " + theFocus + " mToken is null at event dispatch!");
                    this.focusPaused = false;
                } else {
                    this.focusPaused = theFocus.mToken.paused;
                }
            }

            public String toString() {
                return "{{" + this.event + " to " + this.focus + " @ " + this.time + " lw=" + this.lastWin + " lb=" + this.lastBinder + " fin=" + this.finished + " gfw=" + this.gotFirstWindow + " ed=" + this.eventDispatching + " tts=" + this.timeToSwitch + " wf=" + this.wasFrozen + " fp=" + this.focusPaused + " mcf=" + WindowManagerService.this.mCurrentFocus + "}}";
            }
        }

        public void recordDispatchState(KeyEvent theEvent, WindowState theFocus) {
            this.mDispatchState = new DispatchState(theEvent, theFocus);
        }

        /* JADX WARN: Removed duplicated region for block: B:105:0x0191  */
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        java.lang.Object waitForNextEventTarget(android.view.KeyEvent r32, com.android.server.KeyInputQueue.QueuedEvent r33, android.view.MotionEvent r34, boolean r35, boolean r36, int r37, int r38) {
            /*
                Method dump skipped, instructions count: 514
                To view this dump add '--comments-level debug' option
            */
            throw new UnsupportedOperationException("Method not decompiled: com.android.server.WindowManagerService.KeyWaiter.waitForNextEventTarget(android.view.KeyEvent, com.android.server.KeyInputQueue$QueuedEvent, android.view.MotionEvent, boolean, boolean, int, int):java.lang.Object");
        }

        Object findTargetWindow(KeyEvent nextKey, KeyInputQueue.QueuedEvent qev, MotionEvent nextMotion, boolean isPointerEvent, int callingPid, int callingUid) {
            WindowState target;
            WindowState focus;
            WindowState focus2;
            this.mOutsideTouchTargets = null;
            if (nextKey != null) {
                int keycode = nextKey.getKeyCode();
                int repeatCount = nextKey.getRepeatCount();
                boolean down = nextKey.getAction() != 1;
                boolean dispatch = WindowManagerService.this.mKeyWaiter.checkShouldDispatchKey(keycode);
                if (!dispatch) {
                    if (callingUid == 0 || WindowManagerService.this.mContext.checkPermission("android.permission.INJECT_EVENTS", callingPid, callingUid) == 0) {
                        WindowManagerService.this.mPolicy.interceptKeyTi((WindowManagerPolicy.WindowState) null, keycode, nextKey.getMetaState(), down, repeatCount);
                    }
                    Log.w(WindowManagerService.TAG, "Event timeout during app switch: dropping " + nextKey);
                    return this.SKIP_TARGET_TOKEN;
                }
                synchronized (WindowManagerService.this.mWindowMap) {
                    focus2 = WindowManagerService.this.getFocusedWindowLocked();
                }
                WindowManagerService.this.wakeupIfNeeded(focus2, 5);
                return ((callingUid == 0 || ((focus2 != null && callingUid == focus2.mSession.mUid) || WindowManagerService.this.mContext.checkPermission("android.permission.INJECT_EVENTS", callingPid, callingUid) == 0)) && WindowManagerService.this.mPolicy.interceptKeyTi(focus2, keycode, nextKey.getMetaState(), down, repeatCount)) ? this.CONSUMED_EVENT_TOKEN : focus2;
            }
            if (!isPointerEvent) {
                boolean dispatch2 = WindowManagerService.this.mKeyWaiter.checkShouldDispatchKey(-1);
                if (!dispatch2) {
                    Log.w(WindowManagerService.TAG, "Event timeout during app switch: dropping trackball " + nextMotion);
                    return this.SKIP_TARGET_TOKEN;
                }
                synchronized (WindowManagerService.this.mWindowMap) {
                    focus = WindowManagerService.this.getFocusedWindowLocked();
                }
                WindowManagerService.this.wakeupIfNeeded(focus, 5);
                return focus;
            }
            if (nextMotion == null) {
                return this.SKIP_TARGET_TOKEN;
            }
            boolean dispatch3 = WindowManagerService.this.mKeyWaiter.checkShouldDispatchKey(0);
            if (!dispatch3) {
                Log.w(WindowManagerService.TAG, "Event timeout during app switch: dropping pointer " + nextMotion);
                return this.SKIP_TARGET_TOKEN;
            }
            int action = nextMotion.getAction();
            float xf = nextMotion.getX();
            float yf = nextMotion.getY();
            nextMotion.getEventTime();
            boolean screenWasOff = (qev == null || (qev.flags & 536870912) == 0) ? false : true;
            synchronized (WindowManagerService.this.mWindowMap) {
                synchronized (this) {
                    if (action == 0) {
                        if (this.mMotionTarget != null) {
                            Log.w(WindowManagerService.TAG, "Pointer down received while already down in: " + this.mMotionTarget);
                            this.mMotionTarget = null;
                        }
                        int x = (int) xf;
                        int y = (int) yf;
                        ArrayList windows = WindowManagerService.this.mWindows;
                        int N = windows.size();
                        WindowState topErrWindow = null;
                        Rect tmpRect = WindowManagerService.this.mTempRect;
                        for (int i = N - 1; i >= 0; i--) {
                            WindowState child = (WindowState) windows.get(i);
                            int flags = child.mAttrs.flags;
                            if ((1073741824 & flags) != 0 && topErrWindow == null) {
                                topErrWindow = child;
                            }
                            if (child.isVisibleLw()) {
                                if ((flags & 16) != 0) {
                                    if ((262144 & flags) != 0) {
                                        child.mNextOutsideTouch = this.mOutsideTouchTargets;
                                        this.mOutsideTouchTargets = child;
                                    }
                                } else {
                                    tmpRect.set(child.mFrame);
                                    if (child.mTouchableInsets == 1) {
                                        tmpRect.left += child.mGivenContentInsets.left;
                                        tmpRect.top += child.mGivenContentInsets.top;
                                        tmpRect.right -= child.mGivenContentInsets.right;
                                        tmpRect.bottom -= child.mGivenContentInsets.bottom;
                                    } else if (child.mTouchableInsets == 2) {
                                        tmpRect.left += child.mGivenVisibleInsets.left;
                                        tmpRect.top += child.mGivenVisibleInsets.top;
                                        tmpRect.right -= child.mGivenVisibleInsets.right;
                                        tmpRect.bottom -= child.mGivenVisibleInsets.bottom;
                                    }
                                    int touchFlags = flags & 40;
                                    if (tmpRect.contains(x, y) || touchFlags == 0) {
                                        if (!screenWasOff || (flags & 64) != 0) {
                                            this.mMotionTarget = child;
                                        } else {
                                            this.mMotionTarget = null;
                                        }
                                        if (topErrWindow != null && this.mMotionTarget != topErrWindow) {
                                            this.mMotionTarget = null;
                                        }
                                    } else if ((262144 & flags) != 0) {
                                        child.mNextOutsideTouch = this.mOutsideTouchTargets;
                                        this.mOutsideTouchTargets = child;
                                    }
                                }
                            }
                        }
                        if (topErrWindow != null) {
                            this.mMotionTarget = null;
                        }
                    }
                    target = this.mMotionTarget;
                }
            }
            WindowManagerService.this.wakeupIfNeeded(target, WindowManagerService.this.eventType(nextMotion));
            return target != null ? target : this.SKIP_TARGET_TOKEN;
        }

        boolean checkShouldDispatchKey(int keycode) {
            synchronized (this) {
                if (WindowManagerService.this.mPolicy.isAppSwitchKeyTqTiLwLi(keycode)) {
                    this.mTimeToSwitch = 0L;
                    return WindowManagerService.BLUR;
                }
                if (this.mTimeToSwitch == 0 || this.mTimeToSwitch >= SystemClock.uptimeMillis()) {
                    return WindowManagerService.BLUR;
                }
                return false;
            }
        }

        void bindTargetWindowLocked(WindowState win, int pendingWhat, KeyInputQueue.QueuedEvent pendingMotion) {
            synchronized (this) {
                bindTargetWindowLockedLocked(win, pendingWhat, pendingMotion);
            }
        }

        void bindTargetWindowLocked(WindowState win) {
            synchronized (this) {
                bindTargetWindowLockedLocked(win, 0, null);
            }
        }

        void bindTargetWindowLockedLocked(WindowState win, int pendingWhat, KeyInputQueue.QueuedEvent pendingMotion) {
            this.mLastWin = win;
            this.mLastBinder = win.mClient.asBinder();
            this.mFinished = false;
            if (pendingMotion != null) {
                Session s = win.mSession;
                if (pendingWhat == 1) {
                    releasePendingPointerLocked(s);
                    s.mPendingPointerMove = pendingMotion;
                    s.mPendingPointerWindow = win;
                } else if (pendingWhat == 2) {
                    releasePendingTrackballLocked(s);
                    s.mPendingTrackballMove = pendingMotion;
                    s.mPendingTrackballWindow = win;
                }
            }
        }

        void releasePendingPointerLocked(Session s) {
            if (s.mPendingPointerMove != null) {
                WindowManagerService.this.mQueue.recycleEvent(s.mPendingPointerMove);
                s.mPendingPointerMove = null;
            }
        }

        void releasePendingTrackballLocked(Session s) {
            if (s.mPendingTrackballMove != null) {
                WindowManagerService.this.mQueue.recycleEvent(s.mPendingTrackballMove);
                s.mPendingTrackballMove = null;
            }
        }

        MotionEvent finishedKey(Session session, IWindow client, boolean force, int returnWhat) {
            if (client == null) {
                return null;
            }
            synchronized (this) {
                KeyInputQueue.QueuedEvent qev = null;
                WindowState win = null;
                if (returnWhat == 1) {
                    qev = session.mPendingPointerMove;
                    win = session.mPendingPointerWindow;
                    session.mPendingPointerMove = null;
                    session.mPendingPointerWindow = null;
                } else if (returnWhat == 2) {
                    qev = session.mPendingTrackballMove;
                    win = session.mPendingTrackballWindow;
                    session.mPendingTrackballMove = null;
                    session.mPendingTrackballWindow = null;
                }
                if (this.mLastBinder == client.asBinder()) {
                    if (this.mLastWin != null && (!this.mLastWin.mToken.paused || force || !this.mEventDispatching)) {
                        doFinishedKeyLocked(false);
                    } else {
                        this.mFinished = WindowManagerService.BLUR;
                        notifyAll();
                    }
                }
                if (qev == null) {
                    return null;
                }
                MotionEvent res = (MotionEvent) qev.event;
                WindowManagerService.this.mQueue.recycleEvent(qev);
                if (win != null && returnWhat == 1) {
                    res.offsetLocation(-win.mFrame.left, -win.mFrame.top);
                }
                return res;
            }
        }

        void tickle() {
            synchronized (this) {
                notifyAll();
            }
        }

        void handleNewWindowLocked(WindowState newWindow) {
            if (newWindow.canReceiveKeys()) {
                synchronized (this) {
                    newWindow.mToken.paused = false;
                    this.mGotFirstWindow = WindowManagerService.BLUR;
                    if ((newWindow.mAttrs.flags & 1073741824) != 0) {
                        this.mLastWin = null;
                        this.mLastBinder = null;
                        this.mMotionTarget = null;
                        this.mFinished = WindowManagerService.BLUR;
                    } else if (this.mLastWin != null) {
                        if (newWindow.mLayer >= this.mLastWin.mLayer) {
                            this.mLastWin.mToken.paused = false;
                            doFinishedKeyLocked(WindowManagerService.BLUR);
                        }
                        return;
                    }
                    notifyAll();
                }
            }
        }

        void pauseDispatchingLocked(WindowToken token) {
            synchronized (this) {
                token.paused = WindowManagerService.BLUR;
            }
        }

        void resumeDispatchingLocked(WindowToken token) {
            synchronized (this) {
                if (token.paused) {
                    token.paused = false;
                    if (this.mLastWin != null && this.mLastWin.mToken == token && this.mFinished) {
                        doFinishedKeyLocked(WindowManagerService.BLUR);
                    } else {
                        notifyAll();
                    }
                }
            }
        }

        void setEventDispatchingLocked(boolean enabled) {
            synchronized (this) {
                this.mEventDispatching = enabled;
                notifyAll();
            }
        }

        void appSwitchComing() {
            synchronized (this) {
                long now = SystemClock.uptimeMillis() + 500;
                if (this.mTimeToSwitch == 0 || now < this.mTimeToSwitch) {
                    this.mTimeToSwitch = now;
                }
                notifyAll();
            }
        }

        private final void doFinishedKeyLocked(boolean doRecycle) {
            if (this.mLastWin != null) {
                releasePendingPointerLocked(this.mLastWin.mSession);
                releasePendingTrackballLocked(this.mLastWin.mSession);
            }
            if (this.mLastWin == null || !this.mLastWin.mToken.paused || !this.mLastWin.isVisibleLw()) {
                this.mLastWin = null;
                this.mLastBinder = null;
            }
            this.mFinished = WindowManagerService.BLUR;
            notifyAll();
        }
    }

    private class KeyQ extends KeyInputQueue implements KeyInputQueue.FilterCallback {
        PowerManager.WakeLock mHoldingScreen;

        KeyQ() {
            super(WindowManagerService.this.mContext);
            PowerManager pm = (PowerManager) WindowManagerService.this.mContext.getSystemService("power");
            this.mHoldingScreen = pm.newWakeLock(10, "KEEP_SCREEN_ON_FLAG");
            this.mHoldingScreen.setReferenceCounted(false);
        }

        @Override // com.android.server.KeyInputQueue
        boolean preprocessEvent(InputDevice device, RawInputEvent event) {
            if (WindowManagerService.this.mPolicy.preprocessInputEventTq(event)) {
                return WindowManagerService.BLUR;
            }
            switch (event.type) {
                case 1:
                    boolean screenIsOff = !WindowManagerService.this.mPowerManager.screenIsOn();
                    boolean screenIsDim = !WindowManagerService.this.mPowerManager.screenIsBright();
                    int actions = WindowManagerService.this.mPolicy.interceptKeyTq(event, !screenIsOff);
                    if ((actions & 4) != 0) {
                        WindowManagerService.this.mPowerManager.goToSleep(event.when);
                    }
                    if (screenIsOff) {
                        event.flags |= 268435456;
                    }
                    if (screenIsDim) {
                        event.flags |= 536870912;
                    }
                    if ((actions & 2) != 0) {
                        WindowManagerService.this.mPowerManager.userActivity(event.when, false, 5, false);
                    }
                    if ((actions & 1) == 0) {
                        break;
                    } else {
                        if (event.value != 0 && WindowManagerService.this.mPolicy.isAppSwitchKeyTqTiLwLi(event.keycode)) {
                            filterQueue(this);
                            WindowManagerService.this.mKeyWaiter.appSwitchComing();
                        }
                        break;
                    }
                case 2:
                    boolean screenIsOff2 = !WindowManagerService.this.mPowerManager.screenIsOn();
                    boolean screenIsDim2 = !WindowManagerService.this.mPowerManager.screenIsBright();
                    if (screenIsOff2) {
                        if (!WindowManagerService.this.mPolicy.isWakeRelMovementTq(event.deviceId, device.classes, event)) {
                            break;
                        } else {
                            event.flags |= 268435456;
                        }
                    }
                    if (screenIsDim2) {
                        event.flags |= 536870912;
                    }
                    break;
                case 3:
                    boolean screenIsOff3 = !WindowManagerService.this.mPowerManager.screenIsOn();
                    boolean screenIsDim3 = !WindowManagerService.this.mPowerManager.screenIsBright();
                    if (screenIsOff3) {
                        if (!WindowManagerService.this.mPolicy.isWakeAbsMovementTq(event.deviceId, device.classes, event)) {
                            break;
                        } else {
                            event.flags |= 268435456;
                        }
                    }
                    if (screenIsDim3) {
                        event.flags |= 536870912;
                    }
                    break;
            }
            return WindowManagerService.BLUR;
        }

        @Override // com.android.server.KeyInputQueue.FilterCallback
        public int filterEvent(KeyInputQueue.QueuedEvent ev) {
            switch (ev.classType) {
                case 1:
                    KeyEvent ke = (KeyEvent) ev.event;
                    if (WindowManagerService.this.mPolicy.isMovementKeyTi(ke.getKeyCode())) {
                        Log.w("KeyInputQueue", "Dropping movement key during app switch: " + ke.getKeyCode() + ", action=" + ke.getAction());
                        return 0;
                    }
                    return -1;
                default:
                    return 1;
            }
        }

        void setHoldScreenLocked(boolean holding) {
            boolean state = this.mHoldingScreen.isHeld();
            if (holding != state) {
                if (holding) {
                    this.mHoldingScreen.acquire();
                } else {
                    WindowManagerService.this.mPolicy.screenOnStoppedLw();
                    this.mHoldingScreen.release();
                }
            }
        }
    }

    public boolean detectSafeMode() {
        this.mSafeMode = this.mPolicy.detectSafeMode();
        return this.mSafeMode;
    }

    public void systemReady() {
        this.mPolicy.systemReady();
    }

    private final class InputDispatcherThread extends Thread {
        static final int LONG_WAIT = 9999000;

        public InputDispatcherThread() {
            super("InputDispatcher");
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            while (true) {
                try {
                    process();
                } catch (Exception e) {
                    Log.e(WindowManagerService.TAG, "Exception in input dispatcher", e);
                }
            }
        }

        /*  JADX ERROR: NullPointerException in pass: RegionMakerVisitor
            java.lang.NullPointerException: Cannot invoke "jadx.core.dex.nodes.BlockNode.getSuccessors()" because "block" is null
            	at jadx.core.dex.nodes.MethodNode.isPreExitBlock(MethodNode.java:404)
            	at jadx.core.dex.visitors.regions.maker.SwitchRegionMaker.calcSwitchOut(SwitchRegionMaker.java:187)
            	at jadx.core.dex.visitors.regions.maker.SwitchRegionMaker.process(SwitchRegionMaker.java:61)
            	at jadx.core.dex.visitors.regions.maker.RegionMaker.traverse(RegionMaker.java:115)
            	at jadx.core.dex.visitors.regions.maker.RegionMaker.makeRegion(RegionMaker.java:69)
            	at jadx.core.dex.visitors.regions.maker.IfRegionMaker.process(IfRegionMaker.java:94)
            	at jadx.core.dex.visitors.regions.maker.RegionMaker.traverse(RegionMaker.java:109)
            	at jadx.core.dex.visitors.regions.maker.RegionMaker.makeRegion(RegionMaker.java:69)
            	at jadx.core.dex.visitors.regions.maker.LoopRegionMaker.makeEndlessLoop(LoopRegionMaker.java:281)
            	at jadx.core.dex.visitors.regions.maker.LoopRegionMaker.process(LoopRegionMaker.java:64)
            	at jadx.core.dex.visitors.regions.maker.RegionMaker.traverse(RegionMaker.java:92)
            	at jadx.core.dex.visitors.regions.maker.RegionMaker.makeRegion(RegionMaker.java:69)
            	at jadx.core.dex.visitors.regions.maker.RegionMaker.makeMthRegion(RegionMaker.java:49)
            	at jadx.core.dex.visitors.regions.RegionMakerVisitor.visit(RegionMakerVisitor.java:25)
            */
        /* JADX INFO: Infinite loop detected, blocks: 70, insns: 0 */
        private void process() {
            /*
                Method dump skipped, instructions count: 356
                To view this dump add '--comments-level debug' option
            */
            throw new UnsupportedOperationException("Method not decompiled: com.android.server.WindowManagerService.InputDispatcherThread.process():void");
        }
    }

    private final class Session extends IWindowSession.Stub implements IBinder.DeathRecipient {
        final IInputMethodClient mClient;
        final IInputContext mInputContext;
        KeyInputQueue.QueuedEvent mPendingPointerMove;
        WindowState mPendingPointerWindow;
        KeyInputQueue.QueuedEvent mPendingTrackballMove;
        WindowState mPendingTrackballWindow;
        SurfaceSession mSurfaceSession;
        int mNumWindow = 0;
        boolean mClientDead = false;
        final int mUid = Binder.getCallingUid();
        final int mPid = Binder.getCallingPid();
        final String mStringName = "Session{" + Integer.toHexString(System.identityHashCode(this)) + " uid " + this.mUid + "}";

        public Session(IInputMethodClient client, IInputContext inputContext) {
            this.mClient = client;
            this.mInputContext = inputContext;
            synchronized (WindowManagerService.this.mWindowMap) {
                if (WindowManagerService.this.mInputMethodManager == null && WindowManagerService.this.mHaveInputMethods) {
                    IBinder b = ServiceManager.getService("input_method");
                    WindowManagerService.this.mInputMethodManager = IInputMethodManager.Stub.asInterface(b);
                }
            }
            long ident = Binder.clearCallingIdentity();
            try {
                try {
                    if (WindowManagerService.this.mInputMethodManager != null) {
                        WindowManagerService.this.mInputMethodManager.addClient(client, inputContext, this.mUid, this.mPid);
                    } else {
                        client.setUsingInputMethod(false);
                    }
                    client.asBinder().linkToDeath(this, 0);
                } finally {
                    Binder.restoreCallingIdentity(ident);
                }
            } catch (RemoteException e) {
                try {
                    if (WindowManagerService.this.mInputMethodManager != null) {
                        WindowManagerService.this.mInputMethodManager.removeClient(client);
                    }
                } catch (RemoteException e2) {
                }
            }
        }

        public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            try {
                return super.onTransact(code, data, reply, flags);
            } catch (RuntimeException e) {
                if (!(e instanceof SecurityException)) {
                    Log.e(WindowManagerService.TAG, "Window Session Crash", e);
                }
                throw e;
            }
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            try {
                if (WindowManagerService.this.mInputMethodManager != null) {
                    WindowManagerService.this.mInputMethodManager.removeClient(this.mClient);
                }
            } catch (RemoteException e) {
            }
            synchronized (WindowManagerService.this.mWindowMap) {
                this.mClient.asBinder().unlinkToDeath(this, 0);
                this.mClientDead = WindowManagerService.BLUR;
                killSessionLocked();
            }
        }

        public int add(IWindow window, WindowManager.LayoutParams attrs, int viewVisibility, Rect outContentInsets) {
            return WindowManagerService.this.addWindow(this, window, attrs, viewVisibility, outContentInsets);
        }

        public void remove(IWindow window) {
            WindowManagerService.this.removeWindow(this, window);
        }

        public int relayout(IWindow window, WindowManager.LayoutParams attrs, int requestedWidth, int requestedHeight, int viewFlags, boolean insetsPending, Rect outFrame, Rect outContentInsets, Rect outVisibleInsets, Surface outSurface) {
            return WindowManagerService.this.relayoutWindow(this, window, attrs, requestedWidth, requestedHeight, viewFlags, insetsPending, outFrame, outContentInsets, outVisibleInsets, outSurface);
        }

        public void setTransparentRegion(IWindow window, Region region) {
            WindowManagerService.this.setTransparentRegionWindow(this, window, region);
        }

        public void setInsets(IWindow window, int touchableInsets, Rect contentInsets, Rect visibleInsets) {
            WindowManagerService.this.setInsetsWindow(this, window, touchableInsets, contentInsets, visibleInsets);
        }

        public void getDisplayFrame(IWindow window, Rect outDisplayFrame) {
            WindowManagerService.this.getWindowDisplayFrame(this, window, outDisplayFrame);
        }

        public void finishDrawing(IWindow window) {
            WindowManagerService.this.finishDrawingWindow(this, window);
        }

        public void finishKey(IWindow window) {
            WindowManagerService.this.mKeyWaiter.finishedKey(this, window, false, 0);
        }

        public MotionEvent getPendingPointerMove(IWindow window) {
            return WindowManagerService.this.mKeyWaiter.finishedKey(this, window, false, 1);
        }

        public MotionEvent getPendingTrackballMove(IWindow window) {
            return WindowManagerService.this.mKeyWaiter.finishedKey(this, window, false, 2);
        }

        public void setInTouchMode(boolean mode) {
            synchronized (WindowManagerService.this.mWindowMap) {
                WindowManagerService.this.mInTouchMode = mode;
            }
        }

        public boolean getInTouchMode() {
            boolean z;
            synchronized (WindowManagerService.this.mWindowMap) {
                z = WindowManagerService.this.mInTouchMode;
            }
            return z;
        }

        public boolean performHapticFeedback(IWindow window, int effectId, boolean always) {
            boolean performHapticFeedbackLw;
            synchronized (WindowManagerService.this.mWindowMap) {
                long ident = Binder.clearCallingIdentity();
                try {
                    performHapticFeedbackLw = WindowManagerService.this.mPolicy.performHapticFeedbackLw(WindowManagerService.this.windowForClientLocked(this, window), effectId, always);
                } finally {
                    Binder.restoreCallingIdentity(ident);
                }
            }
            return performHapticFeedbackLw;
        }

        void windowAddedLocked() {
            if (this.mSurfaceSession == null) {
                this.mSurfaceSession = new SurfaceSession();
                WindowManagerService.this.mSessions.add(this);
            }
            this.mNumWindow++;
        }

        void windowRemovedLocked() {
            this.mNumWindow--;
            killSessionLocked();
        }

        void killSessionLocked() {
            if (this.mNumWindow <= 0 && this.mClientDead) {
                WindowManagerService.this.mSessions.remove(this);
                if (this.mSurfaceSession != null) {
                    try {
                        this.mSurfaceSession.kill();
                    } catch (Exception e) {
                        Log.w(WindowManagerService.TAG, "Exception thrown when killing surface session " + this.mSurfaceSession + " in session " + this + ": " + e.toString());
                    }
                    this.mSurfaceSession = null;
                }
            }
        }

        void dump(PrintWriter pw, String prefix) {
            pw.print(prefix);
            pw.print("mNumWindow=");
            pw.print(this.mNumWindow);
            pw.print(" mClientDead=");
            pw.print(this.mClientDead);
            pw.print(" mSurfaceSession=");
            pw.println(this.mSurfaceSession);
            if (this.mPendingPointerWindow != null || this.mPendingPointerMove != null) {
                pw.print(prefix);
                pw.print("mPendingPointerWindow=");
                pw.print(this.mPendingPointerWindow);
                pw.print(" mPendingPointerMove=");
                pw.println(this.mPendingPointerMove);
            }
            if (this.mPendingTrackballWindow != null || this.mPendingTrackballMove != null) {
                pw.print(prefix);
                pw.print("mPendingTrackballWindow=");
                pw.print(this.mPendingTrackballWindow);
                pw.print(" mPendingTrackballMove=");
                pw.println(this.mPendingTrackballMove);
            }
        }

        public String toString() {
            return this.mStringName;
        }
    }

    private final class WindowState implements WindowManagerPolicy.WindowState {
        float mAlpha;
        int mAnimLayer;
        boolean mAnimating;
        Animation mAnimation;
        boolean mAnimationIsEntrance;
        boolean mAppFreezing;
        AppWindowToken mAppToken;
        boolean mAttachedHidden;
        final WindowState mAttachedWindow;
        final int mBaseLayer;
        final IWindow mClient;
        boolean mCommitDrawPending;
        boolean mContentInsetsChanged;
        final DeathRecipient mDeathRecipient;
        boolean mDestroying;
        boolean mDrawPending;
        boolean mEnterAnimationPending;
        boolean mExiting;
        boolean mGivenInsetsPending;
        boolean mHasDrawn;
        boolean mHasLocalTransformation;
        boolean mHasTransformation;
        boolean mHaveFrame;
        final boolean mIsImWindow;
        boolean mLastHidden;
        int mLastLayer;
        int mLastRequestedHeight;
        int mLastRequestedWidth;
        int mLayer;
        final boolean mLayoutAttached;
        boolean mLocalAnimating;
        WindowState mNextOutsideTouch;
        boolean mOrientationChanging;
        boolean mReadyToShow;
        boolean mRelayoutCalled;
        boolean mRemoveOnExit;
        boolean mRemoved;
        int mReqXPos;
        int mReqYPos;
        int mRequestedHeight;
        int mRequestedWidth;
        WindowToken mRootToken;
        final Session mSession;
        final int mSubLayer;
        Surface mSurface;
        AppWindowToken mTargetAppToken;
        WindowToken mToken;
        int mViewVisibility;
        boolean mVisibleInsetsChanged;
        final WindowManager.LayoutParams mAttrs = new WindowManager.LayoutParams();
        final ArrayList mChildWindows = new ArrayList();
        boolean mPolicyVisibility = WindowManagerService.BLUR;
        boolean mPolicyVisibilityAfterAnim = WindowManagerService.BLUR;
        final Rect mShownFrame = new Rect();
        final Rect mLastShownFrame = new Rect();
        final Rect mVisibleInsets = new Rect();
        final Rect mLastVisibleInsets = new Rect();
        final Rect mContentInsets = new Rect();
        final Rect mLastContentInsets = new Rect();
        final Rect mGivenContentInsets = new Rect();
        final Rect mGivenVisibleInsets = new Rect();
        int mTouchableInsets = 0;
        float mDsDx = 1.0f;
        float mDtDx = 0.0f;
        float mDsDy = 0.0f;
        float mDtDy = 1.0f;
        float mLastDsDx = 1.0f;
        float mLastDtDx = 0.0f;
        float mLastDsDy = 0.0f;
        float mLastDtDy = 1.0f;
        float mHScale = 1.0f;
        float mVScale = 1.0f;
        float mLastHScale = 1.0f;
        float mLastVScale = 1.0f;
        final Matrix mTmpMatrix = new Matrix();
        final Rect mFrame = new Rect();
        final Rect mLastFrame = new Rect();
        final Rect mContainingFrame = new Rect();
        final Rect mDisplayFrame = new Rect();
        final Rect mContentFrame = new Rect();
        final Rect mVisibleFrame = new Rect();
        float mShownAlpha = 1.0f;
        float mLastAlpha = 1.0f;
        final Transformation mTransformation = new Transformation();

        WindowState(Session s, IWindow c, WindowToken token, WindowState attachedWindow, WindowManager.LayoutParams a, int viewVisibility) {
            WindowToken parent;
            this.mAlpha = 1.0f;
            this.mSession = s;
            this.mClient = c;
            this.mToken = token;
            this.mAttrs.copyFrom(a);
            this.mViewVisibility = viewVisibility;
            DeathRecipient deathRecipient = new DeathRecipient();
            this.mAlpha = a.alpha;
            try {
                c.asBinder().linkToDeath(deathRecipient, 0);
                this.mDeathRecipient = deathRecipient;
                if (this.mAttrs.type >= 1000 && this.mAttrs.type <= 1999) {
                    this.mBaseLayer = (WindowManagerService.this.mPolicy.windowTypeToLayerLw(attachedWindow.mAttrs.type) * 10000) + 1000;
                    this.mSubLayer = WindowManagerService.this.mPolicy.subWindowTypeToLayerLw(a.type);
                    this.mAttachedWindow = attachedWindow;
                    this.mAttachedWindow.mChildWindows.add(this);
                    this.mLayoutAttached = this.mAttrs.type != 1003 ? WindowManagerService.BLUR : false;
                    this.mIsImWindow = (attachedWindow.mAttrs.type == 2011 || attachedWindow.mAttrs.type == 2012) ? WindowManagerService.BLUR : false;
                } else {
                    this.mBaseLayer = (WindowManagerService.this.mPolicy.windowTypeToLayerLw(a.type) * 10000) + 1000;
                    this.mSubLayer = 0;
                    this.mAttachedWindow = null;
                    this.mLayoutAttached = false;
                    this.mIsImWindow = (this.mAttrs.type == 2011 || this.mAttrs.type == 2012) ? WindowManagerService.BLUR : false;
                }
                WindowState appWin = this;
                while (appWin.mAttachedWindow != null) {
                    appWin = this.mAttachedWindow;
                }
                WindowToken appToken = appWin.mToken;
                while (appToken.appWindowToken == null && (parent = WindowManagerService.this.mTokenMap.get(appToken.token)) != null && appToken != parent) {
                    appToken = parent;
                }
                this.mRootToken = appToken;
                this.mAppToken = appToken.appWindowToken;
                this.mSurface = null;
                this.mRequestedWidth = 0;
                this.mRequestedHeight = 0;
                this.mLastRequestedWidth = 0;
                this.mLastRequestedHeight = 0;
                this.mReqXPos = 0;
                this.mReqYPos = 0;
                this.mLayer = 0;
                this.mAnimLayer = 0;
                this.mLastLayer = 0;
            } catch (RemoteException e) {
                this.mDeathRecipient = null;
                this.mAttachedWindow = null;
                this.mLayoutAttached = false;
                this.mIsImWindow = false;
                this.mBaseLayer = 0;
                this.mSubLayer = 0;
            }
        }

        void attach() {
            this.mSession.windowAddedLocked();
        }

        public void computeFrameLw(Rect pf, Rect df, Rect cf, Rect vf) {
            int w;
            int h;
            this.mHaveFrame = WindowManagerService.BLUR;
            Rect container = this.mContainingFrame;
            container.set(pf);
            Rect display = this.mDisplayFrame;
            display.set(df);
            if ((this.mAttrs.flags & 1048576) != 0) {
                container.intersect(WindowManagerService.this.mCompatibleScreenFrame);
                if ((this.mAttrs.flags & 512) == 0) {
                    display.intersect(WindowManagerService.this.mCompatibleScreenFrame);
                }
            }
            int pw = container.right - container.left;
            int ph = container.bottom - container.top;
            int i = this.mAttrs.flags;
            WindowManager.LayoutParams layoutParams = this.mAttrs;
            if ((i & 16384) != 0) {
                w = this.mAttrs.width < 0 ? pw : this.mAttrs.width;
                h = this.mAttrs.height < 0 ? ph : this.mAttrs.height;
            } else {
                int i2 = this.mAttrs.width;
                WindowManager.LayoutParams layoutParams2 = this.mAttrs;
                w = i2 == -1 ? pw : this.mRequestedWidth;
                int i3 = this.mAttrs.height;
                WindowManager.LayoutParams layoutParams3 = this.mAttrs;
                h = i3 == -1 ? ph : this.mRequestedHeight;
            }
            Rect content = this.mContentFrame;
            content.set(cf);
            Rect visible = this.mVisibleFrame;
            visible.set(vf);
            Rect frame = this.mFrame;
            Gravity.apply(this.mAttrs.gravity, w, h, container, (int) (this.mAttrs.x + (this.mAttrs.horizontalMargin * pw)), (int) (this.mAttrs.y + (this.mAttrs.verticalMargin * ph)), frame);
            Gravity.applyDisplay(this.mAttrs.gravity, df, frame);
            if (content.left < frame.left) {
                content.left = frame.left;
            }
            if (content.top < frame.top) {
                content.top = frame.top;
            }
            if (content.right > frame.right) {
                content.right = frame.right;
            }
            if (content.bottom > frame.bottom) {
                content.bottom = frame.bottom;
            }
            if (visible.left < frame.left) {
                visible.left = frame.left;
            }
            if (visible.top < frame.top) {
                visible.top = frame.top;
            }
            if (visible.right > frame.right) {
                visible.right = frame.right;
            }
            if (visible.bottom > frame.bottom) {
                visible.bottom = frame.bottom;
            }
            Rect contentInsets = this.mContentInsets;
            contentInsets.left = content.left - frame.left;
            contentInsets.top = content.top - frame.top;
            contentInsets.right = frame.right - content.right;
            contentInsets.bottom = frame.bottom - content.bottom;
            Rect visibleInsets = this.mVisibleInsets;
            visibleInsets.left = visible.left - frame.left;
            visibleInsets.top = visible.top - frame.top;
            visibleInsets.right = frame.right - visible.right;
            visibleInsets.bottom = frame.bottom - visible.bottom;
        }

        public Rect getFrameLw() {
            return this.mFrame;
        }

        public Rect getShownFrameLw() {
            return this.mShownFrame;
        }

        public Rect getDisplayFrameLw() {
            return this.mDisplayFrame;
        }

        public Rect getContentFrameLw() {
            return this.mContentFrame;
        }

        public Rect getVisibleFrameLw() {
            return this.mVisibleFrame;
        }

        public boolean getGivenInsetsPendingLw() {
            return this.mGivenInsetsPending;
        }

        public Rect getGivenContentInsetsLw() {
            return this.mGivenContentInsets;
        }

        public Rect getGivenVisibleInsetsLw() {
            return this.mGivenVisibleInsets;
        }

        public WindowManager.LayoutParams getAttrs() {
            return this.mAttrs;
        }

        public int getSurfaceLayer() {
            return this.mLayer;
        }

        public IApplicationToken getAppToken() {
            if (this.mAppToken != null) {
                return this.mAppToken.appToken;
            }
            return null;
        }

        public boolean hasAppShownWindows() {
            if (this.mAppToken != null) {
                return this.mAppToken.firstWindowDrawn;
            }
            return false;
        }

        public boolean hasAppStartingIcon() {
            if (this.mAppToken == null || this.mAppToken.startingData == null) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        public WindowManagerPolicy.WindowState getAppStartingWindow() {
            if (this.mAppToken != null) {
                return this.mAppToken.startingWindow;
            }
            return null;
        }

        public void setAnimation(Animation anim) {
            this.mAnimating = false;
            this.mLocalAnimating = false;
            this.mAnimation = anim;
            this.mAnimation.restrictDuration(10000L);
            this.mAnimation.scaleCurrentDuration(WindowManagerService.this.mWindowAnimationScale);
        }

        public void clearAnimation() {
            if (this.mAnimation != null) {
                this.mAnimating = WindowManagerService.BLUR;
                this.mLocalAnimating = false;
                this.mAnimation = null;
            }
        }

        Surface createSurfaceLocked() {
            if (this.mSurface == null) {
                this.mDrawPending = WindowManagerService.BLUR;
                this.mCommitDrawPending = false;
                this.mReadyToShow = false;
                if (this.mAppToken != null) {
                    this.mAppToken.allDrawn = false;
                }
                int flags = 0;
                if (this.mAttrs.memoryType == 1) {
                    flags = 0 | 16;
                } else if (this.mAttrs.memoryType == 2) {
                    flags = 0 | 40;
                } else if (this.mAttrs.memoryType == 3) {
                    flags = 0 | 512;
                }
                if ((this.mAttrs.flags & 8192) != 0) {
                    flags |= 128;
                }
                int w = this.mFrame.width();
                int h = this.mFrame.height();
                if ((this.mAttrs.flags & 16384) != 0) {
                    w = this.mRequestedWidth;
                    h = this.mRequestedHeight;
                }
                try {
                    this.mSurface = new Surface(this.mSession.mSurfaceSession, this.mSession.mPid, 0, w, h, this.mAttrs.format, flags);
                    Surface.openTransaction();
                    try {
                        try {
                            this.mSurface.setPosition(this.mFrame.left, this.mFrame.top);
                            this.mSurface.setLayer(this.mAnimLayer);
                            this.mSurface.hide();
                            if ((this.mAttrs.flags & 4096) != 0) {
                                this.mSurface.setFlags(4, 4);
                            }
                        } catch (RuntimeException e) {
                            Log.w(WindowManagerService.TAG, "Error creating surface in " + w, e);
                            WindowManagerService.this.reclaimSomeSurfaceMemoryLocked(this, "create-init");
                        }
                        this.mLastHidden = WindowManagerService.BLUR;
                    } finally {
                        Surface.closeTransaction();
                    }
                } catch (Surface.OutOfResourcesException e2) {
                    Log.w(WindowManagerService.TAG, "OutOfResourcesException creating surface");
                    WindowManagerService.this.reclaimSomeSurfaceMemoryLocked(this, "create");
                    return null;
                } catch (Exception e3) {
                    Log.e(WindowManagerService.TAG, "Exception creating surface", e3);
                    return null;
                }
            }
            return this.mSurface;
        }

        void destroySurfaceLocked() {
            WindowManagerService.this.mKeyWaiter.finishedKey(this.mSession, this.mClient, WindowManagerService.BLUR, 0);
            WindowManagerService.this.mKeyWaiter.releasePendingPointerLocked(this.mSession);
            WindowManagerService.this.mKeyWaiter.releasePendingTrackballLocked(this.mSession);
            if (this.mAppToken != null && this == this.mAppToken.startingWindow) {
                this.mAppToken.startingDisplayed = false;
            }
            if (this.mSurface != null) {
                try {
                    this.mSurface.clear();
                } catch (RuntimeException e) {
                    Log.w(WindowManagerService.TAG, "Exception thrown when destroying Window " + this + " surface " + this.mSurface + " session " + this.mSession + ": " + e.toString());
                }
                this.mSurface = null;
                this.mDrawPending = false;
                this.mCommitDrawPending = false;
                this.mReadyToShow = false;
                int i = this.mChildWindows.size();
                while (i > 0) {
                    i--;
                    WindowState c = (WindowState) this.mChildWindows.get(i);
                    c.mAttachedHidden = WindowManagerService.BLUR;
                }
            }
        }

        boolean finishDrawingLocked() {
            if (!this.mDrawPending) {
                return false;
            }
            this.mCommitDrawPending = WindowManagerService.BLUR;
            this.mDrawPending = false;
            return WindowManagerService.BLUR;
        }

        void commitFinishDrawingLocked(long currentTime) {
            if (this.mCommitDrawPending) {
                this.mCommitDrawPending = false;
                this.mReadyToShow = WindowManagerService.BLUR;
                boolean starting = this.mAttrs.type == 3;
                AppWindowToken atoken = this.mAppToken;
                if (atoken == null || atoken.allDrawn || starting) {
                    performShowLocked();
                }
            }
        }

        boolean performShowLocked() {
            if (this.mReadyToShow && isReadyForDisplay()) {
                if (!WindowManagerService.this.showSurfaceRobustlyLocked(this)) {
                    return false;
                }
                this.mLastAlpha = -1.0f;
                this.mHasDrawn = WindowManagerService.BLUR;
                this.mLastHidden = false;
                this.mReadyToShow = false;
                WindowManagerService.this.enableScreenIfNeededLocked();
                WindowManagerService.this.applyEnterAnimationLocked(this);
                int i = this.mChildWindows.size();
                while (i > 0) {
                    i--;
                    WindowState c = (WindowState) this.mChildWindows.get(i);
                    if (c.mSurface != null && c.mAttachedHidden) {
                        c.mAttachedHidden = false;
                        c.performShowLocked();
                    }
                }
                if (this.mAttrs.type != 3 && this.mAppToken != null) {
                    this.mAppToken.firstWindowDrawn = WindowManagerService.BLUR;
                    if (this.mAnimation == null && this.mAppToken.startingData != null) {
                        WindowManagerService.this.mFinishedStarting.add(this.mAppToken);
                        WindowManagerService.this.mH.sendEmptyMessage(7);
                    }
                    this.mAppToken.updateReportedVisibilityLocked();
                }
            }
            return WindowManagerService.BLUR;
        }

        boolean stepAnimationLocked(long currentTime, int dw, int dh) {
            if (!WindowManagerService.this.mDisplayFrozen) {
                if (!this.mDrawPending && !this.mCommitDrawPending && this.mAnimation != null) {
                    this.mHasTransformation = WindowManagerService.BLUR;
                    this.mHasLocalTransformation = WindowManagerService.BLUR;
                    if (!this.mLocalAnimating) {
                        this.mAnimation.initialize(this.mFrame.width(), this.mFrame.height(), dw, dh);
                        this.mAnimation.setStartTime(currentTime);
                        this.mLocalAnimating = WindowManagerService.BLUR;
                        this.mAnimating = WindowManagerService.BLUR;
                    }
                    this.mTransformation.clear();
                    boolean more = this.mAnimation.getTransformation(currentTime, this.mTransformation);
                    if (more) {
                        return WindowManagerService.BLUR;
                    }
                    this.mAnimation = null;
                }
                this.mHasLocalTransformation = false;
                if ((!this.mLocalAnimating || this.mAnimationIsEntrance) && this.mAppToken != null && this.mAppToken.hasTransformation) {
                    this.mAnimating = WindowManagerService.BLUR;
                    this.mHasTransformation = WindowManagerService.BLUR;
                    this.mTransformation.clear();
                    return false;
                }
                if (this.mHasTransformation) {
                    this.mAnimating = WindowManagerService.BLUR;
                } else if (isAnimating()) {
                    this.mAnimating = WindowManagerService.BLUR;
                }
            } else if (this.mAnimation != null) {
                this.mAnimating = WindowManagerService.BLUR;
                this.mLocalAnimating = WindowManagerService.BLUR;
                this.mAnimation = null;
            }
            if (!this.mAnimating && !this.mLocalAnimating) {
                return false;
            }
            this.mAnimating = false;
            this.mLocalAnimating = false;
            this.mAnimation = null;
            this.mAnimLayer = this.mLayer;
            if (this.mIsImWindow) {
                this.mAnimLayer += WindowManagerService.this.mInputMethodAnimLayerAdjustment;
            }
            this.mHasTransformation = false;
            this.mHasLocalTransformation = false;
            this.mPolicyVisibility = this.mPolicyVisibilityAfterAnim;
            this.mTransformation.clear();
            if (this.mHasDrawn && this.mAttrs.type == 3 && this.mAppToken != null && this.mAppToken.firstWindowDrawn && this.mAppToken.startingData != null) {
                WindowManagerService.this.mFinishedStarting.add(this.mAppToken);
                WindowManagerService.this.mH.sendEmptyMessage(7);
            }
            finishExit();
            if (this.mAppToken != null) {
                this.mAppToken.updateReportedVisibilityLocked();
            }
            return false;
        }

        void finishExit() {
            int N = this.mChildWindows.size();
            for (int i = 0; i < N; i++) {
                ((WindowState) this.mChildWindows.get(i)).finishExit();
            }
            if (this.mExiting && !isWindowAnimating()) {
                if (this.mSurface != null) {
                    WindowManagerService.this.mDestroySurface.add(this);
                    this.mDestroying = WindowManagerService.BLUR;
                    try {
                        this.mSurface.hide();
                    } catch (RuntimeException e) {
                        Log.w(WindowManagerService.TAG, "Error hiding surface in " + this, e);
                    }
                    this.mLastHidden = WindowManagerService.BLUR;
                    WindowManagerService.this.mKeyWaiter.releasePendingPointerLocked(this.mSession);
                }
                this.mExiting = false;
                if (this.mRemoveOnExit) {
                    WindowManagerService.this.mPendingRemove.add(this);
                    this.mRemoveOnExit = false;
                }
            }
        }

        boolean isIdentityMatrix(float dsdx, float dtdx, float dsdy, float dtdy) {
            if (dsdx < 0.99999f || dsdx > 1.00001f) {
                return false;
            }
            if (dtdy < 0.99999f || dtdy > 1.00001f) {
                return false;
            }
            if (dtdx < -1.0E-6f || dtdx > 1.0E-6f) {
                return false;
            }
            if (dsdy < -1.0E-6f || dsdy > 1.0E-6f) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        void computeShownFrameLocked() {
            boolean selfTransformation = this.mHasLocalTransformation;
            Transformation attachedTransformation = (this.mAttachedWindow == null || !this.mAttachedWindow.mHasLocalTransformation) ? null : this.mAttachedWindow.mTransformation;
            Transformation appTransformation = (this.mAppToken == null || !this.mAppToken.hasTransformation) ? null : this.mAppToken.transformation;
            if (selfTransformation || attachedTransformation != null || appTransformation != null) {
                Rect frame = this.mFrame;
                float[] tmpFloats = WindowManagerService.this.mTmpFloats;
                Matrix tmpMatrix = this.mTmpMatrix;
                tmpMatrix.setTranslate(frame.left, frame.top);
                if (selfTransformation) {
                    tmpMatrix.preConcat(this.mTransformation.getMatrix());
                }
                if (attachedTransformation != null) {
                    tmpMatrix.preConcat(attachedTransformation.getMatrix());
                }
                if (appTransformation != null) {
                    tmpMatrix.preConcat(appTransformation.getMatrix());
                }
                tmpMatrix.getValues(tmpFloats);
                this.mDsDx = tmpFloats[0];
                this.mDtDx = tmpFloats[1];
                this.mDsDy = tmpFloats[3];
                this.mDtDy = tmpFloats[4];
                int x = (int) tmpFloats[2];
                int y = (int) tmpFloats[5];
                int w = frame.width();
                int h = frame.height();
                this.mShownFrame.set(x, y, x + w, y + h);
                this.mShownAlpha = this.mAlpha;
                if (!WindowManagerService.this.mLimitedAlphaCompositing || !PixelFormat.formatHasAlpha(this.mAttrs.format) || (isIdentityMatrix(this.mDsDx, this.mDtDx, this.mDsDy, this.mDtDy) && x == frame.left && y == frame.top)) {
                    if (selfTransformation) {
                        this.mShownAlpha *= this.mTransformation.getAlpha();
                    }
                    if (attachedTransformation != null) {
                        this.mShownAlpha *= attachedTransformation.getAlpha();
                    }
                    if (appTransformation != null) {
                        this.mShownAlpha *= appTransformation.getAlpha();
                        return;
                    }
                    return;
                }
                return;
            }
            this.mShownFrame.set(this.mFrame);
            this.mShownAlpha = this.mAlpha;
            this.mDsDx = 1.0f;
            this.mDtDx = 0.0f;
            this.mDsDy = 0.0f;
            this.mDtDy = 1.0f;
        }

        public boolean isVisibleLw() {
            AppWindowToken atoken = this.mAppToken;
            if (this.mSurface == null || !this.mPolicyVisibility || this.mAttachedHidden || ((atoken != null && atoken.hiddenRequested) || this.mExiting || this.mDestroying)) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        public boolean isWinVisibleLw() {
            AppWindowToken atoken = this.mAppToken;
            if (this.mSurface == null || !this.mPolicyVisibility || this.mAttachedHidden || (!(atoken == null || !atoken.hiddenRequested || atoken.animating) || this.mExiting || this.mDestroying)) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        boolean isVisibleNow() {
            if (this.mSurface == null || !this.mPolicyVisibility || this.mAttachedHidden || this.mRootToken.hidden || this.mExiting || this.mDestroying) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        boolean isVisibleOrAdding() {
            AppWindowToken atoken = this.mAppToken;
            if ((this.mSurface != null || (!this.mRelayoutCalled && this.mViewVisibility == 0)) && this.mPolicyVisibility && !this.mAttachedHidden && !((atoken != null && atoken.hiddenRequested) || this.mExiting || this.mDestroying)) {
                return WindowManagerService.BLUR;
            }
            return false;
        }

        boolean isOnScreen() {
            AppWindowToken atoken = this.mAppToken;
            if (atoken != null) {
                if (this.mSurface == null || !this.mPolicyVisibility || this.mDestroying || !((!this.mAttachedHidden && !atoken.hiddenRequested) || this.mAnimating || atoken.animating)) {
                    return false;
                }
                return WindowManagerService.BLUR;
            }
            if (this.mSurface == null || !this.mPolicyVisibility || this.mDestroying || (this.mAttachedHidden && !this.mAnimating)) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        boolean isReadyForDisplay() {
            AppWindowToken atoken = this.mAppToken;
            boolean animating = atoken != null ? atoken.animating : false;
            if (this.mSurface == null || !this.mPolicyVisibility || this.mDestroying || !((!this.mAttachedHidden && !this.mRootToken.hidden) || this.mAnimating || animating)) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        boolean isAnimating() {
            WindowState attached = this.mAttachedWindow;
            AppWindowToken atoken = this.mAppToken;
            if (this.mAnimation != null || (!(attached == null || attached.mAnimation == null) || (atoken != null && (atoken.animation != null || atoken.inPendingTransaction)))) {
                return WindowManagerService.BLUR;
            }
            return false;
        }

        boolean isWindowAnimating() {
            if (this.mAnimation != null) {
                return WindowManagerService.BLUR;
            }
            return false;
        }

        public boolean isDisplayedLw() {
            AppWindowToken atoken = this.mAppToken;
            if (this.mSurface == null || !this.mPolicyVisibility || this.mDestroying || this.mDrawPending || this.mCommitDrawPending || ((this.mAttachedHidden || (atoken != null && atoken.hiddenRequested)) && !this.mAnimating)) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        public boolean fillsScreenLw(int screenWidth, int screenHeight, boolean shownFrame, boolean onlyOpaque) {
            if (this.mSurface == null) {
                return false;
            }
            if (this.mAppToken != null && !this.mAppToken.appFullscreen) {
                return false;
            }
            if (onlyOpaque && this.mAttrs.format != -1) {
                return false;
            }
            Rect frame = shownFrame ? this.mShownFrame : this.mFrame;
            if ((this.mAttrs.flags & 1048576) != 0) {
                if (frame.left > WindowManagerService.this.mCompatibleScreenFrame.left || frame.top > WindowManagerService.this.mCompatibleScreenFrame.top || frame.right < WindowManagerService.this.mCompatibleScreenFrame.right || frame.bottom < WindowManagerService.this.mCompatibleScreenFrame.bottom) {
                    return false;
                }
                return WindowManagerService.BLUR;
            }
            if (frame.left > 0 || frame.top > 0 || frame.right < screenWidth || frame.bottom < screenHeight) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        boolean isOpaqueDrawn() {
            if (this.mAttrs.format != -1 || this.mSurface == null || this.mAnimation != null || this.mDrawPending || this.mCommitDrawPending) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        boolean needsBackgroundFiller(int screenWidth, int screenHeight) {
            if ((this.mAttrs.flags & 1048576) != 0 && this.mHasDrawn && this.mViewVisibility == 0 && this.mFrame.left <= WindowManagerService.this.mCompatibleScreenFrame.left && this.mFrame.top <= WindowManagerService.this.mCompatibleScreenFrame.top && this.mFrame.right >= WindowManagerService.this.mCompatibleScreenFrame.right && this.mFrame.bottom >= WindowManagerService.this.mCompatibleScreenFrame.bottom) {
                int i = this.mAttrs.type;
                WindowManager.LayoutParams layoutParams = this.mAttrs;
                if (i != 3) {
                    return WindowManagerService.BLUR;
                }
            }
            return false;
        }

        boolean isFullscreen(int screenWidth, int screenHeight) {
            if (this.mFrame.left > 0 || this.mFrame.top > 0 || this.mFrame.right < screenWidth || this.mFrame.bottom < screenHeight) {
                return false;
            }
            return WindowManagerService.BLUR;
        }

        void removeLocked() {
            if (this.mAttachedWindow != null) {
                this.mAttachedWindow.mChildWindows.remove(this);
            }
            destroySurfaceLocked();
            this.mSession.windowRemovedLocked();
            try {
                this.mClient.asBinder().unlinkToDeath(this.mDeathRecipient, 0);
            } catch (RuntimeException e) {
            }
        }

        private class DeathRecipient implements IBinder.DeathRecipient {
            private DeathRecipient() {
            }

            @Override // android.os.IBinder.DeathRecipient
            public void binderDied() {
                try {
                    synchronized (WindowManagerService.this.mWindowMap) {
                        WindowState win = WindowManagerService.this.windowForClientLocked(WindowState.this.mSession, WindowState.this.mClient);
                        Log.i(WindowManagerService.TAG, "WIN DEATH: " + win);
                        if (win != null) {
                            WindowManagerService.this.removeWindowLocked(WindowState.this.mSession, win);
                        }
                    }
                } catch (IllegalArgumentException e) {
                }
            }
        }

        public final boolean canReceiveKeys() {
            if (isVisibleOrAdding() && this.mViewVisibility == 0 && (this.mAttrs.flags & 8) == 0) {
                return WindowManagerService.BLUR;
            }
            return false;
        }

        public boolean hasDrawnLw() {
            return this.mHasDrawn;
        }

        public boolean showLw(boolean doAnimation) {
            if (this.mPolicyVisibility && this.mPolicyVisibilityAfterAnim) {
                return false;
            }
            this.mPolicyVisibility = WindowManagerService.BLUR;
            this.mPolicyVisibilityAfterAnim = WindowManagerService.BLUR;
            if (doAnimation) {
                WindowManagerService.this.applyAnimationLocked(this, 1, WindowManagerService.BLUR);
            }
            WindowManagerService.this.requestAnimationLocked(0L);
            return WindowManagerService.BLUR;
        }

        public boolean hideLw(boolean doAnimation) {
            boolean current = doAnimation ? this.mPolicyVisibilityAfterAnim : this.mPolicyVisibility;
            if (!current) {
                return false;
            }
            if (doAnimation) {
                WindowManagerService.this.applyAnimationLocked(this, 2, false);
                if (this.mAnimation == null) {
                    doAnimation = false;
                }
            }
            if (doAnimation) {
                this.mPolicyVisibilityAfterAnim = false;
            } else {
                this.mPolicyVisibilityAfterAnim = false;
                this.mPolicyVisibility = false;
            }
            WindowManagerService.this.requestAnimationLocked(0L);
            return WindowManagerService.BLUR;
        }

        void dump(PrintWriter pw, String prefix) {
            int i;
            new StringBuilder(64);
            pw.print(prefix);
            pw.print("mSession=");
            pw.print(this.mSession);
            pw.print(" mClient=");
            pw.println(this.mClient.asBinder());
            pw.print(prefix);
            pw.print("mAttrs=");
            pw.println(this.mAttrs);
            if (this.mAttachedWindow != null || this.mLayoutAttached) {
                pw.print(prefix);
                pw.print("mAttachedWindow=");
                pw.print(this.mAttachedWindow);
                pw.print(" mLayoutAttached=");
                pw.println(this.mLayoutAttached);
            }
            if (this.mIsImWindow) {
                pw.print(prefix);
                pw.print("mIsImWindow=");
                pw.println(this.mIsImWindow);
            }
            pw.print(prefix);
            pw.print("mBaseLayer=");
            pw.print(this.mBaseLayer);
            pw.print(" mSubLayer=");
            pw.print(this.mSubLayer);
            pw.print(" mAnimLayer=");
            pw.print(this.mLayer);
            pw.print("+");
            if (this.mTargetAppToken != null) {
                i = this.mTargetAppToken.animLayerAdjustment;
            } else {
                i = this.mAppToken != null ? this.mAppToken.animLayerAdjustment : 0;
            }
            pw.print(i);
            pw.print("=");
            pw.print(this.mAnimLayer);
            pw.print(" mLastLayer=");
            pw.println(this.mLastLayer);
            if (this.mSurface != null) {
                pw.print(prefix);
                pw.print("mSurface=");
                pw.println(this.mSurface);
            }
            pw.print(prefix);
            pw.print("mToken=");
            pw.println(this.mToken);
            pw.print(prefix);
            pw.print("mRootToken=");
            pw.println(this.mRootToken);
            if (this.mAppToken != null) {
                pw.print(prefix);
                pw.print("mAppToken=");
                pw.println(this.mAppToken);
            }
            if (this.mTargetAppToken != null) {
                pw.print(prefix);
                pw.print("mTargetAppToken=");
                pw.println(this.mTargetAppToken);
            }
            pw.print(prefix);
            pw.print("mViewVisibility=0x");
            pw.print(Integer.toHexString(this.mViewVisibility));
            pw.print(" mLastHidden=");
            pw.print(this.mLastHidden);
            pw.print(" mHaveFrame=");
            pw.println(this.mHaveFrame);
            if (!this.mPolicyVisibility || !this.mPolicyVisibilityAfterAnim || this.mAttachedHidden) {
                pw.print(prefix);
                pw.print("mPolicyVisibility=");
                pw.print(this.mPolicyVisibility);
                pw.print(" mPolicyVisibilityAfterAnim=");
                pw.print(this.mPolicyVisibilityAfterAnim);
                pw.print(" mAttachedHidden=");
                pw.println(this.mAttachedHidden);
            }
            pw.print(prefix);
            pw.print("Requested w=");
            pw.print(this.mRequestedWidth);
            pw.print(" h=");
            pw.print(this.mRequestedHeight);
            pw.print(" x=");
            pw.print(this.mReqXPos);
            pw.print(" y=");
            pw.println(this.mReqYPos);
            pw.print(prefix);
            pw.print("mGivenContentInsets=");
            this.mGivenContentInsets.printShortString(pw);
            pw.print(" mGivenVisibleInsets=");
            this.mGivenVisibleInsets.printShortString(pw);
            pw.println();
            if (this.mTouchableInsets != 0 || this.mGivenInsetsPending) {
                pw.print(prefix);
                pw.print("mTouchableInsets=");
                pw.print(this.mTouchableInsets);
                pw.print(" mGivenInsetsPending=");
                pw.println(this.mGivenInsetsPending);
            }
            pw.print(prefix);
            pw.print("mShownFrame=");
            this.mShownFrame.printShortString(pw);
            pw.print(" last=");
            this.mLastShownFrame.printShortString(pw);
            pw.println();
            pw.print(prefix);
            pw.print("mFrame=");
            this.mFrame.printShortString(pw);
            pw.print(" last=");
            this.mLastFrame.printShortString(pw);
            pw.println();
            pw.print(prefix);
            pw.print("mContainingFrame=");
            this.mContainingFrame.printShortString(pw);
            pw.print(" mDisplayFrame=");
            this.mDisplayFrame.printShortString(pw);
            pw.println();
            pw.print(prefix);
            pw.print("mContentFrame=");
            this.mContentFrame.printShortString(pw);
            pw.print(" mVisibleFrame=");
            this.mVisibleFrame.printShortString(pw);
            pw.println();
            pw.print(prefix);
            pw.print("mContentInsets=");
            this.mContentInsets.printShortString(pw);
            pw.print(" last=");
            this.mLastContentInsets.printShortString(pw);
            pw.print(" mVisibleInsets=");
            this.mVisibleInsets.printShortString(pw);
            pw.print(" last=");
            this.mLastVisibleInsets.printShortString(pw);
            pw.println();
            if (this.mShownAlpha != 1.0f || this.mAlpha != 1.0f || this.mLastAlpha != 1.0f) {
                pw.print(prefix);
                pw.print("mShownAlpha=");
                pw.print(this.mShownAlpha);
                pw.print(" mAlpha=");
                pw.print(this.mAlpha);
                pw.print(" mLastAlpha=");
                pw.println(this.mLastAlpha);
            }
            if (this.mAnimating || this.mLocalAnimating || this.mAnimationIsEntrance || this.mAnimation != null) {
                pw.print(prefix);
                pw.print("mAnimating=");
                pw.print(this.mAnimating);
                pw.print(" mLocalAnimating=");
                pw.print(this.mLocalAnimating);
                pw.print(" mAnimationIsEntrance=");
                pw.print(this.mAnimationIsEntrance);
                pw.print(" mAnimation=");
                pw.println(this.mAnimation);
            }
            if (this.mHasTransformation || this.mHasLocalTransformation) {
                pw.print(prefix);
                pw.print("XForm: has=");
                pw.print(this.mHasTransformation);
                pw.print(" hasLocal=");
                pw.print(this.mHasLocalTransformation);
                pw.print(" ");
                this.mTransformation.printShortString(pw);
                pw.println();
            }
            pw.print(prefix);
            pw.print("mDrawPending=");
            pw.print(this.mDrawPending);
            pw.print(" mCommitDrawPending=");
            pw.print(this.mCommitDrawPending);
            pw.print(" mReadyToShow=");
            pw.print(this.mReadyToShow);
            pw.print(" mHasDrawn=");
            pw.println(this.mHasDrawn);
            if (this.mExiting || this.mRemoveOnExit || this.mDestroying || this.mRemoved) {
                pw.print(prefix);
                pw.print("mExiting=");
                pw.print(this.mExiting);
                pw.print(" mRemoveOnExit=");
                pw.print(this.mRemoveOnExit);
                pw.print(" mDestroying=");
                pw.print(this.mDestroying);
                pw.print(" mRemoved=");
                pw.println(this.mRemoved);
            }
            if (this.mOrientationChanging || this.mAppFreezing) {
                pw.print(prefix);
                pw.print("mOrientationChanging=");
                pw.print(this.mOrientationChanging);
                pw.print(" mAppFreezing=");
                pw.println(this.mAppFreezing);
            }
            if (this.mHScale != 1.0f || this.mVScale != 1.0f) {
                pw.print(prefix);
                pw.print("mHScale=");
                pw.print(this.mHScale);
                pw.print(" mVScale=");
                pw.println(this.mVScale);
            }
        }

        public String toString() {
            return "Window{" + Integer.toHexString(System.identityHashCode(this)) + " " + ((Object) this.mAttrs.getTitle()) + " paused=" + this.mToken.paused + "}";
        }
    }

    class WindowToken {
        AppWindowToken appWindowToken;
        final boolean explicit;
        boolean hasVisible;
        boolean hidden;
        String stringName;
        final IBinder token;
        final int windowType;
        final ArrayList<WindowState> windows = new ArrayList<>();
        boolean paused = false;

        WindowToken(IBinder _token, int type, boolean _explicit) {
            this.token = _token;
            this.windowType = type;
            this.explicit = _explicit;
        }

        void dump(PrintWriter pw, String prefix) {
            pw.print(prefix);
            pw.print("token=");
            pw.println(this.token);
            pw.print(prefix);
            pw.print("windows=");
            pw.println(this.windows);
            pw.print(prefix);
            pw.print("windowType=");
            pw.print(this.windowType);
            pw.print(" hidden=");
            pw.print(this.hidden);
            pw.print(" hasVisible=");
            pw.println(this.hasVisible);
        }

        public String toString() {
            if (this.stringName == null) {
                this.stringName = "WindowToken{" + Integer.toHexString(System.identityHashCode(this)) + " token=" + this.token + '}';
            }
            return this.stringName;
        }
    }

    class AppWindowToken extends WindowToken {
        final ArrayList<WindowState> allAppWindows;
        boolean allDrawn;
        int animLayerAdjustment;
        boolean animating;
        Animation animation;
        boolean appFullscreen;
        final IApplicationToken appToken;
        boolean clientHidden;
        boolean firstWindowDrawn;
        boolean freezingScreen;
        int groupId;
        boolean hasTransformation;
        boolean hiddenRequested;
        boolean inPendingTransaction;
        int lastTransactionSequence;
        int numDrawnWindows;
        int numInterestingWindows;
        boolean removed;
        boolean reportedVisible;
        int requestedOrientation;
        StartingData startingData;
        boolean startingDisplayed;
        boolean startingMoved;
        View startingView;
        WindowState startingWindow;
        final Transformation transformation;
        boolean willBeHidden;

        AppWindowToken(IApplicationToken _token) {
            super(_token.asBinder(), 2, WindowManagerService.BLUR);
            this.allAppWindows = new ArrayList<>();
            this.groupId = -1;
            this.requestedOrientation = -1;
            this.lastTransactionSequence = WindowManagerService.this.mTransactionSequence - 1;
            this.transformation = new Transformation();
            this.appWindowToken = this;
            this.appToken = _token;
        }

        public void setAnimation(Animation anim) {
            this.animation = anim;
            this.animating = false;
            anim.restrictDuration(10000L);
            anim.scaleCurrentDuration(WindowManagerService.this.mTransitionAnimationScale);
            int zorder = anim.getZAdjustment();
            int adj = 0;
            if (zorder == 1) {
                adj = 1000;
            } else if (zorder == -1) {
                adj = -1000;
            }
            if (this.animLayerAdjustment != adj) {
                this.animLayerAdjustment = adj;
                updateLayers();
            }
        }

        public void setDummyAnimation() {
            if (this.animation == null) {
                this.animation = WindowManagerService.sDummyAnimation;
            }
        }

        public void clearAnimation() {
            if (this.animation != null) {
                this.animation = null;
                this.animating = WindowManagerService.BLUR;
            }
        }

        void updateLayers() {
            int N = this.allAppWindows.size();
            int adj = this.animLayerAdjustment;
            for (int i = 0; i < N; i++) {
                WindowState w = this.allAppWindows.get(i);
                w.mAnimLayer = w.mLayer + adj;
                if (w == WindowManagerService.this.mInputMethodTarget) {
                    WindowManagerService.this.setInputMethodAnimLayerAdjustment(adj);
                }
            }
        }

        void sendAppVisibilityToClients() {
            int N = this.allAppWindows.size();
            for (int i = 0; i < N; i++) {
                WindowState win = this.allAppWindows.get(i);
                if (win != this.startingWindow || !this.clientHidden) {
                    try {
                        win.mClient.dispatchAppVisibility(!this.clientHidden ? WindowManagerService.BLUR : false);
                    } catch (RemoteException e) {
                    }
                }
            }
        }

        void showAllWindowsLocked() {
            int NW = this.allAppWindows.size();
            for (int i = 0; i < NW; i++) {
                WindowState w = this.allAppWindows.get(i);
                w.performShowLocked();
            }
        }

        boolean stepAnimationLocked(long currentTime, int dw, int dh) {
            if (!WindowManagerService.this.mDisplayFrozen) {
                if (this.animation == WindowManagerService.sDummyAnimation) {
                    return false;
                }
                if ((this.allDrawn || this.animating || this.startingDisplayed) && this.animation != null) {
                    if (!this.animating) {
                        this.animation.initialize(dw, dh, dw, dh);
                        this.animation.setStartTime(currentTime);
                        this.animating = WindowManagerService.BLUR;
                    }
                    this.transformation.clear();
                    boolean more = this.animation.getTransformation(currentTime, this.transformation);
                    if (more) {
                        this.hasTransformation = WindowManagerService.BLUR;
                        return WindowManagerService.BLUR;
                    }
                    this.animation = null;
                }
            } else if (this.animation != null) {
                this.animating = WindowManagerService.BLUR;
                this.animation = null;
            }
            this.hasTransformation = false;
            if (!this.animating) {
                return false;
            }
            clearAnimation();
            this.animating = false;
            if (WindowManagerService.this.mInputMethodTarget != null && WindowManagerService.this.mInputMethodTarget.mAppToken == this) {
                WindowManagerService.this.moveInputMethodWindowsIfNeededLocked(WindowManagerService.BLUR);
            }
            this.transformation.clear();
            if (this.animLayerAdjustment != 0) {
                this.animLayerAdjustment = 0;
                updateLayers();
            }
            int N = this.windows.size();
            for (int i = 0; i < N; i++) {
                this.windows.get(i).finishExit();
            }
            updateReportedVisibilityLocked();
            return false;
        }

        void updateReportedVisibilityLocked() {
            if (this.appToken != null) {
                int numInteresting = 0;
                int numVisible = 0;
                boolean nowGone = WindowManagerService.BLUR;
                int N = this.allAppWindows.size();
                for (int i = 0; i < N; i++) {
                    WindowState win = this.allAppWindows.get(i);
                    if (win != this.startingWindow && !win.mAppFreezing) {
                        numInteresting++;
                        if (win.isDisplayedLw()) {
                            if (!win.isAnimating()) {
                                numVisible++;
                            }
                            nowGone = false;
                        } else if (win.isAnimating()) {
                            nowGone = false;
                        }
                    }
                }
                boolean nowVisible = numInteresting > 0 && numVisible >= numInteresting;
                if (nowVisible != this.reportedVisible) {
                    this.reportedVisible = nowVisible;
                    Message m = WindowManagerService.this.mH.obtainMessage(8, nowVisible ? 1 : 0, nowGone ? 1 : 0, this);
                    WindowManagerService.this.mH.sendMessage(m);
                }
            }
        }

        @Override // com.android.server.WindowManagerService.WindowToken
        void dump(PrintWriter pw, String prefix) {
            super.dump(pw, prefix);
            if (this.appToken != null) {
                pw.print(prefix);
                pw.println("app=true");
            }
            if (this.allAppWindows.size() > 0) {
                pw.print(prefix);
                pw.print("allAppWindows=");
                pw.println(this.allAppWindows);
            }
            pw.print(prefix);
            pw.print("groupId=");
            pw.print(this.groupId);
            pw.print(" requestedOrientation=");
            pw.println(this.requestedOrientation);
            pw.print(prefix);
            pw.print("hiddenRequested=");
            pw.print(this.hiddenRequested);
            pw.print(" clientHidden=");
            pw.print(this.clientHidden);
            pw.print(" willBeHidden=");
            pw.print(this.willBeHidden);
            pw.print(" reportedVisible=");
            pw.println(this.reportedVisible);
            if (this.paused || this.freezingScreen) {
                pw.print(prefix);
                pw.print("paused=");
                pw.print(this.paused);
                pw.print(" freezingScreen=");
                pw.println(this.freezingScreen);
            }
            if (this.numInterestingWindows != 0 || this.numDrawnWindows != 0 || this.inPendingTransaction || this.allDrawn) {
                pw.print(prefix);
                pw.print("numInterestingWindows=");
                pw.print(this.numInterestingWindows);
                pw.print(" numDrawnWindows=");
                pw.print(this.numDrawnWindows);
                pw.print(" inPendingTransaction=");
                pw.print(this.inPendingTransaction);
                pw.print(" allDrawn=");
                pw.println(this.allDrawn);
            }
            if (this.animating || this.animation != null) {
                pw.print(prefix);
                pw.print("animating=");
                pw.print(this.animating);
                pw.print(" animation=");
                pw.println(this.animation);
            }
            if (this.animLayerAdjustment != 0) {
                pw.print(prefix);
                pw.print("animLayerAdjustment=");
                pw.println(this.animLayerAdjustment);
            }
            if (this.hasTransformation) {
                pw.print(prefix);
                pw.print("hasTransformation=");
                pw.print(this.hasTransformation);
                pw.print(" transformation=");
                this.transformation.printShortString(pw);
                pw.println();
            }
            if (this.startingData != null || this.removed || this.firstWindowDrawn) {
                pw.print(prefix);
                pw.print("startingData=");
                pw.print(this.startingData);
                pw.print(" removed=");
                pw.print(this.removed);
                pw.print(" firstWindowDrawn=");
                pw.println(this.firstWindowDrawn);
            }
            if (this.startingWindow != null || this.startingView != null || this.startingDisplayed || this.startingMoved) {
                pw.print(prefix);
                pw.print("startingWindow=");
                pw.print(this.startingWindow);
                pw.print(" startingView=");
                pw.print(this.startingView);
                pw.print(" startingDisplayed=");
                pw.print(this.startingDisplayed);
                pw.print(" startingMoved");
                pw.println(this.startingMoved);
            }
        }

        @Override // com.android.server.WindowManagerService.WindowToken
        public String toString() {
            if (this.stringName == null) {
                this.stringName = "AppWindowToken{" + Integer.toHexString(System.identityHashCode(this)) + " token=" + this.token + '}';
            }
            return this.stringName;
        }
    }

    public static WindowManager.LayoutParams findAnimations(ArrayList<AppWindowToken> order, ArrayList<AppWindowToken> openingTokenList1, ArrayList<AppWindowToken> closingTokenList2) {
        int animSrc = 0;
        WindowManager.LayoutParams animParams = findCompatibleWindowParams(openingTokenList1);
        if (animParams == null) {
            animParams = findCompatibleWindowParams(closingTokenList2);
        }
        if (animParams != null) {
            return animParams;
        }
        for (int i = order.size() - 1; i >= 0; i--) {
            AppWindowToken wtoken = order.get(i);
            if (openingTokenList1.contains(wtoken) || closingTokenList2.contains(wtoken)) {
                int j = wtoken.windows.size();
                while (j > 0) {
                    j--;
                    WindowState win = wtoken.windows.get(j);
                    if (win.mAttrs.type == 1 || win.mAttrs.type == 3) {
                        if (wtoken.appFullscreen) {
                            return win.mAttrs;
                        }
                        if (animSrc < 2) {
                            animParams = win.mAttrs;
                            animSrc = 2;
                        }
                    } else if (animSrc < 1 && win.mAttrs.type == 2) {
                        animParams = win.mAttrs;
                        animSrc = 1;
                    }
                }
            }
        }
        return animParams;
    }

    private static WindowManager.LayoutParams findCompatibleWindowParams(ArrayList<AppWindowToken> tokenList) {
        for (int appCount = tokenList.size() - 1; appCount >= 0; appCount--) {
            AppWindowToken wtoken = tokenList.get(appCount);
            if (wtoken.windows.size() > 0) {
                WindowManager.LayoutParams params = wtoken.windows.get(0).mAttrs;
                if ((params.flags & 1048576) != 0) {
                    return params;
                }
            }
        }
        return null;
    }

    static final class DummyAnimation extends Animation {
        DummyAnimation() {
        }

        @Override // android.view.animation.Animation
        public boolean getTransformation(long currentTime, Transformation outTransformation) {
            return false;
        }
    }

    static final class StartingData {
        final int icon;
        final int labelRes;
        final CharSequence nonLocalizedLabel;
        final String pkg;
        final int theme;

        StartingData(String _pkg, int _theme, CharSequence _nonLocalizedLabel, int _labelRes, int _icon) {
            this.pkg = _pkg;
            this.theme = _theme;
            this.nonLocalizedLabel = _nonLocalizedLabel;
            this.labelRes = _labelRes;
            this.icon = _icon;
        }
    }

    private final class H extends Handler {
        public static final int ADD_STARTING = 5;
        public static final int ANIMATE = 4;
        public static final int APP_FREEZE_TIMEOUT = 17;
        public static final int APP_TRANSITION_TIMEOUT = 13;
        public static final int COMPUTE_AND_SEND_NEW_CONFIGURATION = 18;
        public static final int ENABLE_SCREEN = 16;
        public static final int FINISHED_STARTING = 7;
        public static final int FORCE_GC = 15;
        public static final int HOLD_SCREEN_CHANGED = 12;
        public static final int PERSIST_ANIMATION_SCALE = 14;
        public static final int REMOVE_STARTING = 6;
        public static final int REPORT_APPLICATION_TOKEN_WINDOWS = 8;
        public static final int REPORT_FOCUS_CHANGE = 2;
        public static final int REPORT_LOSING_FOCUS = 3;
        public static final int WINDOW_FREEZE_TIMEOUT = 11;
        private Session mLastReportedHold;

        public H() {
        }

        /* JADX WARN: Code restructure failed: missing block: B:137:0x0229, code lost:
        
            r28.this$0.mPolicy.removeStartingWindow(r0, r0);
         */
        /* JADX WARN: Code restructure failed: missing block: B:141:0x0239, code lost:
        
            r4 = move-exception;
         */
        /* JADX WARN: Code restructure failed: missing block: B:142:0x023a, code lost:
        
            android.util.Log.w(com.android.server.WindowManagerService.TAG, "Exception when removing starting window", r4);
         */
        @Override // android.os.Handler
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        public void handleMessage(android.os.Message r29) {
            /*
                Method dump skipped, instructions count: 1172
                To view this dump add '--comments-level debug' option
            */
            throw new UnsupportedOperationException("Method not decompiled: com.android.server.WindowManagerService.H.handleMessage(android.os.Message):void");
        }
    }

    public IWindowSession openSession(IInputMethodClient client, IInputContext inputContext) {
        if (client == null) {
            throw new IllegalArgumentException("null client");
        }
        if (inputContext == null) {
            throw new IllegalArgumentException("null inputContext");
        }
        return new Session(client, inputContext);
    }

    public boolean inputMethodClientHasFocus(IInputMethodClient client) {
        WindowState imFocus;
        synchronized (this.mWindowMap) {
            int idx = findDesiredInputMethodWindowIndexLocked(false);
            if (idx <= 0 || (imFocus = (WindowState) this.mWindows.get(idx - 1)) == null || imFocus.mSession.mClient == null || imFocus.mSession.mClient.asBinder() != client.asBinder()) {
                return false;
            }
            return BLUR;
        }
    }

    final WindowState windowForClientLocked(Session session, IWindow client) {
        return windowForClientLocked(session, client.asBinder());
    }

    final WindowState windowForClientLocked(Session session, IBinder client) {
        WindowState win = this.mWindowMap.get(client);
        if (win == null) {
            RuntimeException ex = new RuntimeException();
            Log.w(TAG, "Requested window " + client + " does not exist", ex);
            return null;
        }
        if (session == null || win.mSession == session) {
            return win;
        }
        RuntimeException ex2 = new RuntimeException();
        Log.w(TAG, "Requested window " + client + " is in session " + win.mSession + ", not " + session, ex2);
        return null;
    }

    private final void assignLayersLocked() {
        int N = this.mWindows.size();
        int curBaseLayer = 0;
        int curLayer = 0;
        for (int i = 0; i < N; i++) {
            WindowState w = (WindowState) this.mWindows.get(i);
            if (w.mBaseLayer == curBaseLayer || w.mIsImWindow) {
                curLayer += 5;
                w.mLayer = curLayer;
            } else {
                curLayer = w.mBaseLayer;
                curBaseLayer = curLayer;
                w.mLayer = curLayer;
            }
            if (w.mTargetAppToken != null) {
                w.mAnimLayer = w.mLayer + w.mTargetAppToken.animLayerAdjustment;
            } else if (w.mAppToken != null) {
                w.mAnimLayer = w.mLayer + w.mAppToken.animLayerAdjustment;
            } else {
                w.mAnimLayer = w.mLayer;
            }
            if (w.mIsImWindow) {
                w.mAnimLayer += this.mInputMethodAnimLayerAdjustment;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void performLayoutAndPlaceSurfacesLocked() {
        if (!this.mInLayout) {
            boolean recoveringMemory = false;
            if (this.mForceRemoves != null) {
                recoveringMemory = BLUR;
                for (int i = 0; i < this.mForceRemoves.size(); i++) {
                    WindowState ws = this.mForceRemoves.get(i);
                    Log.i(TAG, "Force removing: " + ws);
                    removeWindowInnerLocked(ws.mSession, ws);
                }
                this.mForceRemoves = null;
                Log.w(TAG, "Due to memory failure, waiting a bit for next layout");
                Object tmp = new Object();
                synchronized (tmp) {
                    try {
                        tmp.wait(250L);
                    } catch (InterruptedException e) {
                    }
                }
            }
            this.mInLayout = BLUR;
            try {
                performLayoutAndPlaceSurfacesLockedInner(recoveringMemory);
                int i2 = this.mPendingRemove.size() - 1;
                if (i2 >= 0) {
                    while (i2 >= 0) {
                        WindowState w = this.mPendingRemove.get(i2);
                        removeWindowInnerLocked(w.mSession, w);
                        i2--;
                    }
                    this.mPendingRemove.clear();
                    this.mInLayout = false;
                    assignLayersLocked();
                    this.mLayoutNeeded = BLUR;
                    performLayoutAndPlaceSurfacesLocked();
                    return;
                }
                this.mInLayout = false;
                if (this.mLayoutNeeded) {
                    requestAnimationLocked(0L);
                    return;
                }
                return;
            } catch (RuntimeException e2) {
                this.mInLayout = false;
                Log.e(TAG, "Unhandled exception while layout out windows", e2);
                return;
            }
        }
        Log.w(TAG, "performLayoutAndPlaceSurfacesLocked called while in layout");
    }

    private final void performLayoutLockedInner() {
        int dw = this.mDisplay.getWidth();
        int dh = this.mDisplay.getHeight();
        int N = this.mWindows.size();
        int repeats = 0;
        while (this.mLayoutNeeded) {
            this.mPolicy.beginLayoutLw(dw, dh);
            int topAttached = -1;
            for (int i = N - 1; i >= 0; i--) {
                WindowState win = (WindowState) this.mWindows.get(i);
                AppWindowToken atoken = win.mAppToken;
                boolean gone = win.mViewVisibility == 8 || !win.mRelayoutCalled || win.mRootToken.hidden || (atoken != null && atoken.hiddenRequested) || !win.mPolicyVisibility || win.mAttachedHidden || win.mExiting || win.mDestroying;
                if (!gone || !win.mHaveFrame) {
                    if (!win.mLayoutAttached) {
                        this.mPolicy.layoutWindowLw(win, win.mAttrs, (WindowManagerPolicy.WindowState) null);
                    } else if (topAttached < 0) {
                        topAttached = i;
                    }
                }
            }
            for (int i2 = topAttached; i2 >= 0; i2--) {
                WindowState win2 = (WindowState) this.mWindows.get(i2);
                if (win2.mLayoutAttached && ((win2.mViewVisibility != 8 && win2.mRelayoutCalled) || !win2.mHaveFrame)) {
                    this.mPolicy.layoutWindowLw(win2, win2.mAttrs, win2.mAttachedWindow);
                }
            }
            if (!this.mPolicy.finishLayoutLw()) {
                this.mLayoutNeeded = false;
            } else if (repeats > 2) {
                Log.w(TAG, "Layout repeat aborted after too many iterations");
                this.mLayoutNeeded = false;
            } else {
                repeats++;
            }
        }
    }

    /* JADX WARN: Removed duplicated region for block: B:245:0x0665  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private final void performLayoutAndPlaceSurfacesLockedInner(boolean r65) {
        /*
            Method dump skipped, instructions count: 3257
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.WindowManagerService.performLayoutAndPlaceSurfacesLockedInner(boolean):void");
    }

    void requestAnimationLocked(long delay) {
        if (!this.mAnimationPending) {
            this.mAnimationPending = BLUR;
            this.mH.sendMessageDelayed(this.mH.obtainMessage(4), delay);
        }
    }

    boolean showSurfaceRobustlyLocked(WindowState win) {
        try {
            if (win.mSurface != null) {
                win.mSurface.show();
            }
            return BLUR;
        } catch (RuntimeException e) {
            Log.w(TAG, "Failure showing surface " + win.mSurface + " in " + win);
            reclaimSomeSurfaceMemoryLocked(win, "show");
            return false;
        }
    }

    void reclaimSomeSurfaceMemoryLocked(WindowState win, String operation) {
        Surface surface = win.mSurface;
        EventLog.writeEvent(LOG_WM_NO_SURFACE_MEMORY, win.toString(), Integer.valueOf(win.mSession.mPid), operation);
        if (this.mForceRemoves == null) {
            this.mForceRemoves = new ArrayList<>();
        }
        long callingIdentity = Binder.clearCallingIdentity();
        try {
            int N = this.mWindows.size();
            boolean leakedSurface = false;
            Log.i(TAG, "Out of memory for surface!  Looking for leaks...");
            int i = 0;
            while (i < N) {
                WindowState ws = (WindowState) this.mWindows.get(i);
                if (ws.mSurface != null) {
                    if (!this.mSessions.contains(ws.mSession)) {
                        Log.w(TAG, "LEAKED SURFACE (session doesn't exist): " + ws + " surface=" + ws.mSurface + " token=" + win.mToken + " pid=" + ws.mSession.mPid + " uid=" + ws.mSession.mUid);
                        ws.mSurface.clear();
                        ws.mSurface = null;
                        this.mForceRemoves.add(ws);
                        i--;
                        N--;
                        leakedSurface = BLUR;
                    } else if (win.mAppToken != null && win.mAppToken.clientHidden) {
                        Log.w(TAG, "LEAKED SURFACE (app token hidden): " + ws + " surface=" + ws.mSurface + " token=" + win.mAppToken);
                        ws.mSurface.clear();
                        ws.mSurface = null;
                        leakedSurface = BLUR;
                    }
                }
                i++;
            }
            boolean killedApps = false;
            if (!leakedSurface) {
                Log.w(TAG, "No leaked surfaces; killing applicatons!");
                SparseIntArray pidCandidates = new SparseIntArray();
                for (int i2 = 0; i2 < N; i2++) {
                    WindowState ws2 = (WindowState) this.mWindows.get(i2);
                    if (ws2.mSurface != null) {
                        pidCandidates.append(ws2.mSession.mPid, ws2.mSession.mPid);
                    }
                }
                if (pidCandidates.size() > 0) {
                    int[] pids = new int[pidCandidates.size()];
                    for (int i3 = 0; i3 < pids.length; i3++) {
                        pids[i3] = pidCandidates.keyAt(i3);
                    }
                    try {
                        if (this.mActivityManager.killPidsForMemory(pids)) {
                            killedApps = BLUR;
                        }
                    } catch (RemoteException e) {
                    }
                }
            }
            if (leakedSurface || killedApps) {
                Log.w(TAG, "Looks like we have reclaimed some memory, clearing surface for retry.");
                if (surface != null) {
                    surface.clear();
                    win.mSurface = null;
                }
                try {
                    win.mClient.dispatchGetNewSurface();
                } catch (RemoteException e2) {
                }
            }
        } finally {
            Binder.restoreCallingIdentity(callingIdentity);
        }
    }

    private boolean updateFocusedWindowLocked(int mode) {
        WindowState newFocus = computeFocusedWindowLocked();
        if (this.mCurrentFocus == newFocus) {
            return false;
        }
        this.mH.removeMessages(2);
        this.mH.sendEmptyMessage(2);
        WindowState oldFocus = this.mCurrentFocus;
        this.mCurrentFocus = newFocus;
        this.mLosingFocus.remove(newFocus);
        WindowState imWindow = this.mInputMethodWindow;
        if (newFocus != imWindow && oldFocus != imWindow) {
            if (moveInputMethodWindowsIfNeededLocked((mode == 1 || mode == 3) ? false : true)) {
                this.mLayoutNeeded = BLUR;
            }
            if (mode == 2) {
                performLayoutLockedInner();
            } else if (mode == 3) {
                assignLayersLocked();
            }
        }
        if (newFocus != null && mode != 1) {
            this.mKeyWaiter.handleNewWindowLocked(newFocus);
        }
        return BLUR;
    }

    private WindowState computeFocusedWindowLocked() {
        WindowState result = null;
        int i = this.mWindows.size() - 1;
        int nextAppIndex = this.mAppTokens.size() - 1;
        WindowToken nextApp = nextAppIndex >= 0 ? (AppWindowToken) this.mAppTokens.get(nextAppIndex) : null;
        while (true) {
            if (i < 0) {
                break;
            }
            WindowState win = (WindowState) this.mWindows.get(i);
            AppWindowToken thisApp = win.mAppToken;
            if (thisApp != null && thisApp.removed) {
                i--;
            } else {
                if (thisApp != null && nextApp != null && thisApp != nextApp && win.mAttrs.type != 3) {
                    int origAppIndex = nextAppIndex;
                    while (nextAppIndex > 0) {
                        if (nextApp == this.mFocusedApp) {
                            return null;
                        }
                        nextAppIndex--;
                        WindowToken nextApp2 = this.mAppTokens.get(nextAppIndex);
                        nextApp = nextApp2;
                        if (nextApp == thisApp) {
                            break;
                        }
                    }
                    if (thisApp != nextApp) {
                        nextAppIndex = origAppIndex;
                        WindowToken nextApp3 = this.mAppTokens.get(nextAppIndex);
                        nextApp = nextApp3;
                    }
                }
                if (win.canReceiveKeys()) {
                    result = win;
                    break;
                }
                i--;
            }
        }
        return result;
    }

    private void startFreezingDisplayLocked() {
        if (this.mDisplayFrozen) {
            synchronized (this.mKeyWaiter) {
                this.mKeyWaiter.mWasFrozen = BLUR;
            }
            return;
        }
        this.mScreenFrozenLock.acquire();
        long now = SystemClock.uptimeMillis();
        if (this.mFreezeGcPending == 0) {
            this.mFreezeGcPending = now;
        } else if (now > this.mFreezeGcPending + 1000) {
            this.mH.removeMessages(15);
            Runtime.getRuntime().gc();
            this.mFreezeGcPending = now;
        }
        this.mDisplayFrozen = BLUR;
        if (this.mNextAppTransition != 0) {
            this.mNextAppTransition = 0;
            this.mAppTransitionReady = BLUR;
        }
        Surface.freezeDisplay(0);
    }

    private void stopFreezingDisplayLocked() {
        if (this.mDisplayFrozen) {
            this.mDisplayFrozen = false;
            this.mH.removeMessages(17);
            Surface.unfreezeDisplay(0);
            synchronized (this.mKeyWaiter) {
                this.mKeyWaiter.mWasFrozen = BLUR;
                this.mKeyWaiter.notifyAll();
            }
            this.mH.removeMessages(15);
            this.mH.sendMessageDelayed(this.mH.obtainMessage(15), 2000L);
            this.mScreenFrozenLock.release();
        }
    }

    public void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump WindowManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        synchronized (this.mWindowMap) {
            pw.println("Current Window Manager state:");
            for (int i = this.mWindows.size() - 1; i >= 0; i--) {
                WindowState w = (WindowState) this.mWindows.get(i);
                pw.print("  Window #");
                pw.print(i);
                pw.print(' ');
                pw.print(w);
                pw.println(":");
                w.dump(pw, "    ");
            }
            if (this.mInputMethodDialogs.size() > 0) {
                pw.println(" ");
                pw.println("  Input method dialogs:");
                for (int i2 = this.mInputMethodDialogs.size() - 1; i2 >= 0; i2--) {
                    WindowState w2 = this.mInputMethodDialogs.get(i2);
                    pw.print("  IM Dialog #");
                    pw.print(i2);
                    pw.print(": ");
                    pw.println(w2);
                }
            }
            if (this.mPendingRemove.size() > 0) {
                pw.println(" ");
                pw.println("  Remove pending for:");
                for (int i3 = this.mPendingRemove.size() - 1; i3 >= 0; i3--) {
                    WindowState w3 = this.mPendingRemove.get(i3);
                    pw.print("  Remove #");
                    pw.print(i3);
                    pw.print(' ');
                    pw.print(w3);
                    pw.println(":");
                    w3.dump(pw, "    ");
                }
            }
            if (this.mForceRemoves != null && this.mForceRemoves.size() > 0) {
                pw.println(" ");
                pw.println("  Windows force removing:");
                for (int i4 = this.mForceRemoves.size() - 1; i4 >= 0; i4--) {
                    WindowState w4 = this.mForceRemoves.get(i4);
                    pw.print("  Removing #");
                    pw.print(i4);
                    pw.print(' ');
                    pw.print(w4);
                    pw.println(":");
                    w4.dump(pw, "    ");
                }
            }
            if (this.mDestroySurface.size() > 0) {
                pw.println(" ");
                pw.println("  Windows waiting to destroy their surface:");
                for (int i5 = this.mDestroySurface.size() - 1; i5 >= 0; i5--) {
                    WindowState w5 = this.mDestroySurface.get(i5);
                    pw.print("  Destroy #");
                    pw.print(i5);
                    pw.print(' ');
                    pw.print(w5);
                    pw.println(":");
                    w5.dump(pw, "    ");
                }
            }
            if (this.mLosingFocus.size() > 0) {
                pw.println(" ");
                pw.println("  Windows losing focus:");
                for (int i6 = this.mLosingFocus.size() - 1; i6 >= 0; i6--) {
                    WindowState w6 = this.mLosingFocus.get(i6);
                    pw.print("  Losing #");
                    pw.print(i6);
                    pw.print(' ');
                    pw.print(w6);
                    pw.println(":");
                    w6.dump(pw, "    ");
                }
            }
            if (this.mSessions.size() > 0) {
                pw.println(" ");
                pw.println("  All active sessions:");
                Iterator<Session> it = this.mSessions.iterator();
                while (it.hasNext()) {
                    Session s = it.next();
                    pw.print("  Session ");
                    pw.print(s);
                    pw.println(':');
                    s.dump(pw, "    ");
                }
            }
            if (this.mTokenMap.size() > 0) {
                pw.println(" ");
                pw.println("  All tokens:");
                for (WindowToken token : this.mTokenMap.values()) {
                    pw.print("  Token ");
                    pw.print(token.token);
                    pw.println(':');
                    token.dump(pw, "    ");
                }
            }
            if (this.mTokenList.size() > 0) {
                pw.println(" ");
                pw.println("  Window token list:");
                for (int i7 = 0; i7 < this.mTokenList.size(); i7++) {
                    pw.print("  #");
                    pw.print(i7);
                    pw.print(": ");
                    pw.println(this.mTokenList.get(i7));
                }
            }
            if (this.mAppTokens.size() > 0) {
                pw.println(" ");
                pw.println("  Application tokens in Z order:");
                for (int i8 = this.mAppTokens.size() - 1; i8 >= 0; i8--) {
                    pw.print("  App #");
                    pw.print(i8);
                    pw.print(": ");
                    pw.println(this.mAppTokens.get(i8));
                }
            }
            if (this.mFinishedStarting.size() > 0) {
                pw.println(" ");
                pw.println("  Finishing start of application tokens:");
                for (int i9 = this.mFinishedStarting.size() - 1; i9 >= 0; i9--) {
                    WindowToken token2 = this.mFinishedStarting.get(i9);
                    pw.print("  Finished Starting #");
                    pw.print(i9);
                    pw.print(' ');
                    pw.print(token2);
                    pw.println(':');
                    token2.dump(pw, "    ");
                }
            }
            if (this.mExitingTokens.size() > 0) {
                pw.println(" ");
                pw.println("  Exiting tokens:");
                for (int i10 = this.mExitingTokens.size() - 1; i10 >= 0; i10--) {
                    WindowToken token3 = this.mExitingTokens.get(i10);
                    pw.print("  Exiting #");
                    pw.print(i10);
                    pw.print(' ');
                    pw.print(token3);
                    pw.println(':');
                    token3.dump(pw, "    ");
                }
            }
            if (this.mExitingAppTokens.size() > 0) {
                pw.println(" ");
                pw.println("  Exiting application tokens:");
                for (int i11 = this.mExitingAppTokens.size() - 1; i11 >= 0; i11--) {
                    WindowToken token4 = this.mExitingAppTokens.get(i11);
                    pw.print("  Exiting App #");
                    pw.print(i11);
                    pw.print(' ');
                    pw.print(token4);
                    pw.println(':');
                    token4.dump(pw, "    ");
                }
            }
            pw.println(" ");
            pw.print("  mCurrentFocus=");
            pw.println(this.mCurrentFocus);
            pw.print("  mLastFocus=");
            pw.println(this.mLastFocus);
            pw.print("  mFocusedApp=");
            pw.println(this.mFocusedApp);
            pw.print("  mInputMethodTarget=");
            pw.println(this.mInputMethodTarget);
            pw.print("  mInputMethodWindow=");
            pw.println(this.mInputMethodWindow);
            pw.print("  mInTouchMode=");
            pw.println(this.mInTouchMode);
            pw.print("  mSystemBooted=");
            pw.print(this.mSystemBooted);
            pw.print(" mDisplayEnabled=");
            pw.println(this.mDisplayEnabled);
            pw.print("  mLayoutNeeded=");
            pw.print(this.mLayoutNeeded);
            pw.print(" mBlurShown=");
            pw.println(this.mBlurShown);
            if (this.mDimAnimator != null) {
                this.mDimAnimator.printTo(pw);
            } else {
                pw.print("  no DimAnimator ");
            }
            pw.print("  mInputMethodAnimLayerAdjustment=");
            pw.println(this.mInputMethodAnimLayerAdjustment);
            pw.print("  mDisplayFrozen=");
            pw.print(this.mDisplayFrozen);
            pw.print(" mWindowsFreezingScreen=");
            pw.print(this.mWindowsFreezingScreen);
            pw.print(" mAppsFreezingScreen=");
            pw.println(this.mAppsFreezingScreen);
            pw.print("  mRotation=");
            pw.print(this.mRotation);
            pw.print(", mForcedAppOrientation=");
            pw.print(this.mForcedAppOrientation);
            pw.print(", mRequestedRotation=");
            pw.println(this.mRequestedRotation);
            pw.print("  mAnimationPending=");
            pw.print(this.mAnimationPending);
            pw.print(" mWindowAnimationScale=");
            pw.print(this.mWindowAnimationScale);
            pw.print(" mTransitionWindowAnimationScale=");
            pw.println(this.mTransitionAnimationScale);
            pw.print("  mNextAppTransition=0x");
            pw.print(Integer.toHexString(this.mNextAppTransition));
            pw.print(", mAppTransitionReady=");
            pw.print(this.mAppTransitionReady);
            pw.print(", mAppTransitionTimeout=");
            pw.println(this.mAppTransitionTimeout);
            pw.print("  mStartingIconInTransition=");
            pw.print(this.mStartingIconInTransition);
            pw.print(", mSkipAppTransitionAnimation=");
            pw.println(this.mSkipAppTransitionAnimation);
            if (this.mOpeningApps.size() > 0) {
                pw.print("  mOpeningApps=");
                pw.println(this.mOpeningApps);
            }
            if (this.mClosingApps.size() > 0) {
                pw.print("  mClosingApps=");
                pw.println(this.mClosingApps);
            }
            pw.print("  DisplayWidth=");
            pw.print(this.mDisplay.getWidth());
            pw.print(" DisplayHeight=");
            pw.println(this.mDisplay.getHeight());
            pw.println("  KeyWaiter state:");
            pw.print("    mLastWin=");
            pw.print(this.mKeyWaiter.mLastWin);
            pw.print(" mLastBinder=");
            pw.println(this.mKeyWaiter.mLastBinder);
            pw.print("    mFinished=");
            pw.print(this.mKeyWaiter.mFinished);
            pw.print(" mGotFirstWindow=");
            pw.print(this.mKeyWaiter.mGotFirstWindow);
            pw.print(" mEventDispatching=");
            pw.print(this.mKeyWaiter.mEventDispatching);
            pw.print(" mTimeToSwitch=");
            pw.println(this.mKeyWaiter.mTimeToSwitch);
        }
    }

    @Override // com.android.server.Watchdog.Monitor
    public void monitor() {
        synchronized (this.mWindowMap) {
        }
        synchronized (this.mKeyguardDisabled) {
        }
        synchronized (this.mKeyWaiter) {
        }
    }

    private static class DimAnimator {
        float mDimCurrentAlpha;
        float mDimDeltaPerMs;
        boolean mDimShown = false;
        Surface mDimSurface;
        float mDimTargetAlpha;
        long mLastDimAnimTime;

        DimAnimator(SurfaceSession session) {
            if (this.mDimSurface == null) {
                try {
                    this.mDimSurface = new Surface(session, 0, -1, 16, 16, -1, 131072);
                } catch (Exception e) {
                    Log.e(WindowManagerService.TAG, "Exception creating Dim surface", e);
                }
            }
        }

        void show(int dw, int dh) {
            this.mDimShown = WindowManagerService.BLUR;
            try {
                this.mDimSurface.setPosition(0, 0);
                this.mDimSurface.setSize(dw, dh);
                this.mDimSurface.show();
            } catch (RuntimeException e) {
                Log.w(WindowManagerService.TAG, "Failure showing dim surface", e);
            }
        }

        void updateParameters(WindowState w, long currentTime) {
            this.mDimSurface.setLayer(w.mAnimLayer - 1);
            float target = w.mExiting ? 0.0f : w.mAttrs.dimAmount;
            if (this.mDimTargetAlpha != target) {
                this.mLastDimAnimTime = currentTime;
                long duration = (!w.mAnimating || w.mAnimation == null) ? 200L : w.mAnimation.computeDurationHint();
                if (target > this.mDimTargetAlpha) {
                    duration *= 6;
                }
                if (duration < 1) {
                    duration = 1;
                }
                this.mDimTargetAlpha = target;
                this.mDimDeltaPerMs = (this.mDimTargetAlpha - this.mDimCurrentAlpha) / duration;
            }
        }

        boolean updateSurface(boolean dimming, long currentTime, boolean displayFrozen) {
            if (!dimming && this.mDimTargetAlpha != 0.0f) {
                this.mLastDimAnimTime = currentTime;
                this.mDimTargetAlpha = 0.0f;
                this.mDimDeltaPerMs = (-this.mDimCurrentAlpha) / 200.0f;
            }
            if (this.mLastDimAnimTime == 0) {
                return false;
            }
            this.mDimCurrentAlpha += this.mDimDeltaPerMs * (currentTime - this.mLastDimAnimTime);
            boolean more = WindowManagerService.BLUR;
            if (displayFrozen) {
                more = false;
            } else if (this.mDimDeltaPerMs > 0.0f) {
                if (this.mDimCurrentAlpha > this.mDimTargetAlpha) {
                    more = false;
                }
            } else if (this.mDimDeltaPerMs >= 0.0f) {
                more = false;
            } else if (this.mDimCurrentAlpha < this.mDimTargetAlpha) {
                more = false;
            }
            if (more) {
                this.mLastDimAnimTime = currentTime;
                this.mDimSurface.setAlpha(this.mDimCurrentAlpha);
                return WindowManagerService.BLUR;
            }
            this.mDimCurrentAlpha = this.mDimTargetAlpha;
            this.mLastDimAnimTime = 0L;
            this.mDimSurface.setAlpha(this.mDimCurrentAlpha);
            if (dimming) {
                return false;
            }
            try {
                this.mDimSurface.hide();
            } catch (RuntimeException e) {
                Log.w(WindowManagerService.TAG, "Illegal argument exception hiding dim surface");
            }
            this.mDimShown = false;
            return false;
        }

        public void printTo(PrintWriter pw) {
            pw.print("  mDimShown=");
            pw.print(this.mDimShown);
            pw.print(" current=");
            pw.print(this.mDimCurrentAlpha);
            pw.print(" target=");
            pw.print(this.mDimTargetAlpha);
            pw.print(" delta=");
            pw.print(this.mDimDeltaPerMs);
            pw.print(" lastAnimTime=");
            pw.println(this.mLastDimAnimTime);
        }
    }

    private static class FadeInOutAnimation extends Animation {
        boolean mFadeIn;
        int mWidth;

        public FadeInOutAnimation(boolean fadeIn) {
            setInterpolator(new AccelerateInterpolator());
            setDuration(400L);
            this.mFadeIn = fadeIn;
        }

        @Override // android.view.animation.Animation
        protected void applyTransformation(float interpolatedTime, Transformation t) {
            float x = interpolatedTime;
            if (!this.mFadeIn) {
                x = 1.0f - x;
            }
            if (x < 0.5d) {
                t.getMatrix().setTranslate(this.mWidth, 0.0f);
            } else {
                t.getMatrix().setTranslate(0.0f, 0.0f);
                t.setAlpha((x - 0.5f) * 2.0f);
            }
        }

        @Override // android.view.animation.Animation
        public void initialize(int width, int height, int parentWidth, int parentHeight) {
            this.mWidth = width;
        }

        @Override // android.view.animation.Animation
        public int getZAdjustment() {
            return 1;
        }
    }
}
