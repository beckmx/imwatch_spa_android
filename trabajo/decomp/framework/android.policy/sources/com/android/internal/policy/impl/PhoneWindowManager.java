package com.android.internal.policy.impl;

import android.R;
import android.app.ActivityManagerNative;
import android.app.IApplicationThread;
import android.app.IStatusBar;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.graphics.Rect;
import android.media.IAudioService;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.LocalPowerManager;
import android.os.Power;
import android.os.PowerManager;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.EventLog;
import android.util.Log;
import android.view.Display;
import android.view.IWindowManager;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.RawInputEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowManagerImpl;
import android.view.WindowManagerPolicy;
import android.view.WindowOrientationListener;
import com.android.internal.policy.PolicyManager;
import com.android.internal.telephony.ITelephony;

/* loaded from: classes.dex */
public class PhoneWindowManager implements WindowManagerPolicy {
    static final int APPLICATION_LAYER = 1;
    static final int APPLICATION_MEDIA_OVERLAY_SUBLAYER = -1;
    static final int APPLICATION_MEDIA_SUBLAYER = -2;
    static final int APPLICATION_PANEL_SUBLAYER = 1;
    static final int APPLICATION_SUB_PANEL_SUBLAYER = 2;
    static final boolean DEBUG = false;
    static final boolean DEBUG_LAYOUT = false;
    static final int DEFAULT_ACCELEROMETER_ROTATION = 0;
    static final int DEFAULT_ENDCALL_BEHAVIOR = 2;
    static final int ENDCALL_HOME = 1;
    static final int ENDCALL_SLEEPS = 2;
    static final int INPUT_METHOD_DIALOG_LAYER = 11;
    static final int INPUT_METHOD_LAYER = 10;
    static final boolean KEYBOARD_ALWAYS_HIDDEN = false;
    static final int KEYGUARD_DIALOG_LAYER = 13;
    static final int KEYGUARD_LAYER = 12;
    static final int PHONE_LAYER = 2;
    static final boolean PRINT_ANIM = false;
    static final int PRIORITY_PHONE_LAYER = 7;
    static final int SEARCH_BAR_LAYER = 3;
    static final boolean SHOW_PROCESSES_ON_ALT_MENU = false;
    static final boolean SHOW_STARTING_ANIMATIONS = true;
    static final float SLIDE_TOUCH_EVENT_SIZE_LIMIT = 0.6f;
    static final int STATUS_BAR_LAYER = 4;
    static final int STATUS_BAR_PANEL_LAYER = 6;
    static final int SYSTEM_ALERT_LAYER = 8;
    public static final String SYSTEM_DIALOG_REASON_GLOBAL_ACTIONS = "globalactions";
    public static final String SYSTEM_DIALOG_REASON_KEY = "reason";
    public static final String SYSTEM_DIALOG_REASON_RECENT_APPS = "recentapps";
    static final int SYSTEM_ERROR_LAYER = 9;
    static final int SYSTEM_OVERLAY_LAYER = 14;
    static final String TAG = "WindowManager";
    static final int TOAST_LAYER = 5;
    static final boolean localLOGV = false;
    PowerManager.WakeLock mBroadcastWakeLock;
    boolean mConsumeSearchKeyUp;
    int mContentBottom;
    int mContentLeft;
    int mContentRight;
    int mContentTop;
    Context mContext;
    int mCurBottom;
    int mCurLeft;
    int mCurRight;
    int mCurTop;
    int mDockBottom;
    int mDockLayer;
    int mDockLeft;
    int mDockRight;
    int mDockTop;
    int mEndcallBehavior;
    int mFancyRotationAnimation;
    boolean mForceStatusBar;
    GlobalActions mGlobalActions;
    int mH;
    Handler mHandler;
    boolean mHideKeyguard;
    Intent mHomeIntent;
    boolean mHomePressed;
    KeyguardViewMediator mKeyguardMediator;
    boolean mLidOpen;
    MyOrientationListener mOrientationListener;
    LocalPowerManager mPowerManager;
    RecentApplicationsDialog mRecentAppsDialog;
    boolean mSafeMode;
    boolean mSearchKeyPressed;
    ShortcutManager mShortcutManager;
    boolean mShouldTurnOffOnKeyUp;
    WindowManagerPolicy.WindowState mTopFullscreenOpaqueWindowState;
    Vibrator mVibrator;
    int mW;
    IWindowManager mWindowManager;
    private static final long[] LONG_PRESS_VIBE_PATTERN = {0, 1, 20, 21};
    static final Rect mTmpParentFrame = new Rect();
    static final Rect mTmpDisplayFrame = new Rect();
    static final Rect mTmpContentFrame = new Rect();
    static final Rect mTmpVisibleFrame = new Rect();
    private static final int[] WINDOW_TYPES_WHERE_HOME_DOESNT_WORK = {2003, 2010};
    final Object mLock = new Object();
    boolean mEnableShiftMenuBugReports = false;
    WindowManagerPolicy.WindowState mStatusBar = null;
    WindowManagerPolicy.WindowState mKeyguard = null;
    boolean mScreenOn = false;
    boolean mOrientationSensorEnabled = false;
    int mCurrentAppOrientation = APPLICATION_MEDIA_OVERLAY_SUBLAYER;
    int mAccelerometerDefault = DEFAULT_ACCELEROMETER_ROTATION;
    boolean mHasSoftInput = false;
    int mLandscapeRotation = APPLICATION_MEDIA_OVERLAY_SUBLAYER;
    int mPortraitRotation = APPLICATION_MEDIA_OVERLAY_SUBLAYER;
    Runnable mEndCallLongPress = new Runnable() { // from class: com.android.internal.policy.impl.PhoneWindowManager.1
        @Override // java.lang.Runnable
        public void run() {
            PhoneWindowManager.this.mShouldTurnOffOnKeyUp = false;
            PhoneWindowManager.this.performHapticFeedbackLw(null, PhoneWindowManager.DEFAULT_ACCELEROMETER_ROTATION, false);
            PhoneWindowManager.this.sendCloseSystemWindows(PhoneWindowManager.SYSTEM_DIALOG_REASON_GLOBAL_ACTIONS);
            PhoneWindowManager.this.showGlobalActionsDialog();
        }
    };
    Runnable mHomeLongPress = new Runnable() { // from class: com.android.internal.policy.impl.PhoneWindowManager.2
        @Override // java.lang.Runnable
        public void run() {
            PhoneWindowManager.this.mHomePressed = false;
            PhoneWindowManager.this.performHapticFeedbackLw(null, PhoneWindowManager.DEFAULT_ACCELEROMETER_ROTATION, false);
            PhoneWindowManager.this.sendCloseSystemWindows(PhoneWindowManager.SYSTEM_DIALOG_REASON_RECENT_APPS);
            PhoneWindowManager.this.showRecentAppsDialog();
        }
    };
    BroadcastReceiver mBroadcastDone = new BroadcastReceiver() { // from class: com.android.internal.policy.impl.PhoneWindowManager.4
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            PhoneWindowManager.this.mBroadcastWakeLock.release();
        }
    };

    class SettingsObserver extends ContentObserver {
        SettingsObserver(Handler handler) {
            super(handler);
        }

        void observe() {
            ContentResolver resolver = PhoneWindowManager.this.mContext.getContentResolver();
            resolver.registerContentObserver(Settings.System.getUriFor("end_button_behavior"), false, this);
            resolver.registerContentObserver(Settings.System.getUriFor("accelerometer_rotation"), false, this);
            resolver.registerContentObserver(Settings.Secure.getUriFor("default_input_method"), false, this);
            resolver.registerContentObserver(Settings.System.getUriFor("fancy_rotation_anim"), false, this);
            update();
        }

        @Override // android.database.ContentObserver
        public void onChange(boolean selfChange) {
            update();
            try {
                PhoneWindowManager.this.mWindowManager.setRotation(-1000, false, PhoneWindowManager.this.mFancyRotationAnimation);
            } catch (RemoteException e) {
            }
        }

        public void update() {
            ContentResolver resolver = PhoneWindowManager.this.mContext.getContentResolver();
            boolean updateRotation = false;
            synchronized (PhoneWindowManager.this.mLock) {
                PhoneWindowManager.this.mEndcallBehavior = Settings.System.getInt(resolver, "end_button_behavior", 2);
                PhoneWindowManager.this.mFancyRotationAnimation = Settings.System.getInt(resolver, "fancy_rotation_anim", PhoneWindowManager.DEFAULT_ACCELEROMETER_ROTATION) != 0 ? 128 : PhoneWindowManager.DEFAULT_ACCELEROMETER_ROTATION;
                int accelerometerDefault = Settings.System.getInt(resolver, "accelerometer_rotation", PhoneWindowManager.DEFAULT_ACCELEROMETER_ROTATION);
                if (PhoneWindowManager.this.mAccelerometerDefault != accelerometerDefault) {
                    PhoneWindowManager.this.mAccelerometerDefault = accelerometerDefault;
                    PhoneWindowManager.this.updateOrientationListenerLp();
                }
                String imId = Settings.Secure.getString(resolver, "default_input_method");
                boolean hasSoftInput = (imId == null || imId.length() <= 0) ? PhoneWindowManager.DEFAULT_ACCELEROMETER_ROTATION : true;
                if (PhoneWindowManager.this.mHasSoftInput != hasSoftInput) {
                    PhoneWindowManager.this.mHasSoftInput = hasSoftInput;
                    updateRotation = PhoneWindowManager.SHOW_STARTING_ANIMATIONS;
                }
            }
            if (updateRotation) {
                PhoneWindowManager.this.updateRotation(PhoneWindowManager.DEFAULT_ACCELEROMETER_ROTATION);
            }
        }
    }

    class MyOrientationListener extends WindowOrientationListener {
        MyOrientationListener(Context context) {
            super(context);
        }

        public void onOrientationChanged(int rotation) {
            Log.i(PhoneWindowManager.TAG, "onOrientationChanged, rotation changed to " + rotation);
            try {
                PhoneWindowManager.this.mWindowManager.setRotation(rotation, false, PhoneWindowManager.this.mFancyRotationAnimation);
            } catch (RemoteException e) {
            }
        }
    }

    boolean useSensorForOrientationLp(int appOrientation) {
        if (appOrientation == STATUS_BAR_LAYER) {
            return SHOW_STARTING_ANIMATIONS;
        }
        if (this.mAccelerometerDefault == 0 || !(appOrientation == 2 || appOrientation == APPLICATION_MEDIA_OVERLAY_SUBLAYER)) {
            return false;
        }
        return SHOW_STARTING_ANIMATIONS;
    }

    boolean needSensorRunningLp() {
        if (this.mCurrentAppOrientation != STATUS_BAR_LAYER && this.mAccelerometerDefault == 0) {
            return false;
        }
        return SHOW_STARTING_ANIMATIONS;
    }

    void updateOrientationListenerLp() {
        if (this.mOrientationListener.canDetectOrientation()) {
            boolean disable = SHOW_STARTING_ANIMATIONS;
            if (this.mScreenOn && needSensorRunningLp()) {
                disable = false;
                if (!this.mOrientationSensorEnabled) {
                    this.mOrientationListener.enable();
                    this.mOrientationSensorEnabled = SHOW_STARTING_ANIMATIONS;
                }
            }
            if (disable && this.mOrientationSensorEnabled) {
                this.mOrientationListener.disable();
                this.mOrientationSensorEnabled = false;
            }
        }
    }

    void showGlobalActionsDialog() {
        if (this.mGlobalActions == null) {
            this.mGlobalActions = new GlobalActions(this.mContext);
        }
        boolean keyguardShowing = this.mKeyguardMediator.isShowing();
        this.mGlobalActions.showDialog(keyguardShowing, isDeviceProvisioned());
        Log.d(TAG, "Syncing filesystems...");
        Power.sync();
        if (keyguardShowing) {
            this.mKeyguardMediator.pokeWakelock();
        }
    }

    boolean isDeviceProvisioned() {
        if (Settings.Secure.getInt(this.mContext.getContentResolver(), "device_provisioned", DEFAULT_ACCELEROMETER_ROTATION) != 0) {
            return SHOW_STARTING_ANIMATIONS;
        }
        return false;
    }

    void showRecentAppsDialog() {
        if (this.mRecentAppsDialog == null) {
            this.mRecentAppsDialog = new RecentApplicationsDialog(this.mContext);
        }
        this.mRecentAppsDialog.show();
    }

    public void init(Context context, IWindowManager windowManager, LocalPowerManager powerManager) {
        this.mContext = context;
        this.mWindowManager = windowManager;
        this.mPowerManager = powerManager;
        this.mKeyguardMediator = new KeyguardViewMediator(context, this, powerManager);
        this.mHandler = new Handler();
        this.mOrientationListener = new MyOrientationListener(this.mContext);
        SettingsObserver settingsObserver = new SettingsObserver(this.mHandler);
        settingsObserver.observe();
        this.mShortcutManager = new ShortcutManager(context, this.mHandler);
        this.mShortcutManager.observe();
        this.mHomeIntent = new Intent("android.intent.action.MAIN", (Uri) null);
        this.mHomeIntent.addCategory("android.intent.category.HOME");
        this.mHomeIntent.addFlags(270532608);
        PowerManager pm = (PowerManager) context.getSystemService("power");
        this.mBroadcastWakeLock = pm.newWakeLock(1, "PhoneWindowManager.mBroadcastWakeLock");
        this.mEnableShiftMenuBugReports = "1".equals(SystemProperties.get("ro.debuggable"));
    }

    public int checkAddPermission(WindowManager.LayoutParams attrs) {
        int type = attrs.type;
        if (type < 2000 || type > 2999) {
            return DEFAULT_ACCELEROMETER_ROTATION;
        }
        String permission = null;
        switch (type) {
            case 2002:
            case 2003:
            case 2006:
            case 2007:
            case 2010:
                permission = "android.permission.SYSTEM_ALERT_WINDOW";
                break;
            case 2004:
            case 2008:
            case 2009:
            default:
                permission = "android.permission.INTERNAL_SYSTEM_WINDOW";
                break;
            case 2005:
            case 2011:
                break;
        }
        if (permission == null || this.mContext.checkCallingOrSelfPermission(permission) == 0) {
            return DEFAULT_ACCELEROMETER_ROTATION;
        }
        return -8;
    }

    public void adjustWindowParamsLw(WindowManager.LayoutParams attrs) {
        switch (attrs.type) {
            case 2005:
            case 2006:
                attrs.flags |= 24;
                break;
        }
    }

    void readLidState() {
        try {
            int sw = this.mWindowManager.getSwitchState(DEFAULT_ACCELEROMETER_ROTATION);
            if (sw >= 0) {
                this.mLidOpen = sw == 0 ? SHOW_STARTING_ANIMATIONS : DEFAULT_ACCELEROMETER_ROTATION;
            }
        } catch (RemoteException e) {
        }
    }

    public void adjustConfigurationLw(Configuration config) {
        readLidState();
        boolean lidOpen = this.mLidOpen;
        this.mPowerManager.setKeyboardVisibility(lidOpen);
        config.keyboardHidden = (lidOpen || this.mHasSoftInput) ? 1 : 2;
        config.hardKeyboardHidden = lidOpen ? 1 : 2;
    }

    public boolean isCheekPressedAgainstScreen(MotionEvent ev) {
        if (ev.getSize() > SLIDE_TOUCH_EVENT_SIZE_LIMIT) {
            return SHOW_STARTING_ANIMATIONS;
        }
        int size = ev.getHistorySize();
        for (int i = DEFAULT_ACCELEROMETER_ROTATION; i < size; i++) {
            if (ev.getHistoricalSize(i) > SLIDE_TOUCH_EVENT_SIZE_LIMIT) {
                return SHOW_STARTING_ANIMATIONS;
            }
        }
        return false;
    }

    public int windowTypeToLayerLw(int type) {
        if (type >= 1 && type <= 99) {
            return 1;
        }
        switch (type) {
            case 2000:
                break;
            case 2001:
                break;
            case 2002:
                break;
            case 2003:
                break;
            case 2004:
                break;
            case 2005:
                break;
            case 2006:
                break;
            case 2007:
                break;
            case 2008:
                break;
            case 2009:
                break;
            case 2010:
                break;
            case 2011:
                break;
            case 2012:
                break;
            default:
                Log.e(TAG, "Unknown window type: " + type);
                break;
        }
        return 1;
    }

    public int subWindowTypeToLayerLw(int type) {
        switch (type) {
            case 1000:
            case 1003:
                return 1;
            case 1001:
                return APPLICATION_MEDIA_SUBLAYER;
            case 1002:
                return 2;
            case 1004:
                return APPLICATION_MEDIA_OVERLAY_SUBLAYER;
            default:
                Log.e(TAG, "Unknown sub-window type: " + type);
                return DEFAULT_ACCELEROMETER_ROTATION;
        }
    }

    public View addStartingWindow(IBinder appToken, String packageName, int theme, CharSequence nonLocalizedLabel, int labelRes, int icon) {
        if (packageName == null) {
            return null;
        }
        Context context = this.mContext;
        boolean setTheme = false;
        if (theme != 0 || labelRes != 0) {
            try {
                context = context.createPackageContext(packageName, DEFAULT_ACCELEROMETER_ROTATION);
                if (theme != 0) {
                    context.setTheme(theme);
                    setTheme = SHOW_STARTING_ANIMATIONS;
                }
            } catch (PackageManager.NameNotFoundException e) {
            }
        }
        if (!setTheme) {
            context.setTheme(R.style.Theme);
        }
        Window win = PolicyManager.makeNewWindow(context);
        if (win.getWindowStyle().getBoolean(KEYGUARD_LAYER, false)) {
            return null;
        }
        Resources r = context.getResources();
        win.setTitle(r.getText(labelRes, nonLocalizedLabel));
        win.setType(SEARCH_BAR_LAYER);
        win.setFlags(131096, 131096);
        win.setLayout(APPLICATION_MEDIA_OVERLAY_SUBLAYER, APPLICATION_MEDIA_OVERLAY_SUBLAYER);
        WindowManager.LayoutParams params = win.getAttributes();
        params.token = appToken;
        params.packageName = packageName;
        params.windowAnimations = win.getWindowStyle().getResourceId(SYSTEM_ALERT_LAYER, DEFAULT_ACCELEROMETER_ROTATION);
        params.setTitle("Starting " + packageName);
        try {
            WindowManagerImpl wm = (WindowManagerImpl) context.getSystemService("window");
            View view = win.getDecorView();
            if (win.isFloating()) {
                return null;
            }
            wm.addView(view, params);
            if (view.getParent() != null) {
                return view;
            }
            return null;
        } catch (WindowManager.BadTokenException e2) {
            Log.w(TAG, appToken + " already running, starting window not displayed");
            return null;
        }
    }

    public void removeStartingWindow(IBinder appToken, View window) {
        if (window != null) {
            WindowManagerImpl wm = (WindowManagerImpl) this.mContext.getSystemService("window");
            wm.removeView(window);
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    public int prepareAddWindowLw(WindowManagerPolicy.WindowState win, WindowManager.LayoutParams attrs) {
        switch (attrs.type) {
            case 2000:
                if (this.mStatusBar != null) {
                    return -7;
                }
                this.mStatusBar = win;
                return DEFAULT_ACCELEROMETER_ROTATION;
            case 2004:
                if (this.mKeyguard != null) {
                    return -7;
                }
                this.mKeyguard = win;
                return DEFAULT_ACCELEROMETER_ROTATION;
            default:
                return DEFAULT_ACCELEROMETER_ROTATION;
        }
    }

    public void removeWindowLw(WindowManagerPolicy.WindowState win) {
        if (this.mStatusBar == win) {
            this.mStatusBar = null;
        } else if (this.mKeyguard == win) {
            this.mKeyguard = null;
        }
    }

    public int selectAnimationLw(WindowManagerPolicy.WindowState win, int transit) {
        return (transit == TOAST_LAYER && win.hasAppShownWindows()) ? R.anim.cycle_interpolator : DEFAULT_ACCELEROMETER_ROTATION;
    }

    static ITelephony getPhoneInterface() {
        return ITelephony.Stub.asInterface(ServiceManager.checkService("phone"));
    }

    static IAudioService getAudioInterface() {
        return IAudioService.Stub.asInterface(ServiceManager.checkService("audio"));
    }

    boolean keyguardOn() {
        if (keyguardIsShowingTq() || inKeyguardRestrictedKeyInputMode()) {
            return SHOW_STARTING_ANIMATIONS;
        }
        return false;
    }

    public boolean interceptKeyTi(WindowManagerPolicy.WindowState win, int code, int metaKeys, boolean down, int repeatCount) {
        IStatusBar sbs;
        Intent shortcutIntent;
        boolean keyguardOn = keyguardOn();
        if (code == SEARCH_BAR_LAYER && !down) {
            this.mHandler.removeCallbacks(this.mHomeLongPress);
        }
        if (this.mHomePressed) {
            if (code == SEARCH_BAR_LAYER && !down) {
                this.mHomePressed = false;
                boolean incomingRinging = false;
                try {
                    ITelephony phoneServ = getPhoneInterface();
                    if (phoneServ != null) {
                        incomingRinging = phoneServ.isRinging();
                    } else {
                        Log.w(TAG, "Unable to find ITelephony interface");
                    }
                } catch (RemoteException ex) {
                    Log.w(TAG, "RemoteException from getPhoneInterface()", ex);
                }
                if (incomingRinging) {
                    Log.i(TAG, "Ignoring HOME; there's a ringing incoming call.");
                } else {
                    launchHomeFromHotKey();
                }
            }
            return SHOW_STARTING_ANIMATIONS;
        }
        if (code == SEARCH_BAR_LAYER) {
            WindowManager.LayoutParams attrs = win != null ? win.getAttrs() : null;
            if (attrs != null) {
                int type = attrs.type;
                if (type == 2004 || type == 2009) {
                    return false;
                }
                int typeCount = WINDOW_TYPES_WHERE_HOME_DOESNT_WORK.length;
                for (int i = DEFAULT_ACCELEROMETER_ROTATION; i < typeCount; i++) {
                    if (type == WINDOW_TYPES_WHERE_HOME_DOESNT_WORK[i]) {
                        return SHOW_STARTING_ANIMATIONS;
                    }
                }
            }
            if (down && repeatCount == 0) {
                if (!keyguardOn) {
                    this.mHandler.postDelayed(this.mHomeLongPress, ViewConfiguration.getGlobalActionKeyTimeout());
                }
                this.mHomePressed = SHOW_STARTING_ANIMATIONS;
            }
            return SHOW_STARTING_ANIMATIONS;
        }
        if (code == 82) {
            if (down && repeatCount == 0 && this.mEnableShiftMenuBugReports && (metaKeys & 1) == 1) {
                Intent intent = new Intent("android.intent.action.BUG_REPORT");
                this.mContext.sendOrderedBroadcast(intent, null);
                return SHOW_STARTING_ANIMATIONS;
            }
        } else {
            if (code == 83) {
                if (down && (sbs = IStatusBar.Stub.asInterface(ServiceManager.getService("statusbar"))) != null) {
                    try {
                        sbs.toggle();
                    } catch (RemoteException e) {
                        throw new RuntimeException(e);
                    }
                }
                return SHOW_STARTING_ANIMATIONS;
            }
            if (code == 84) {
                if (down) {
                    if (repeatCount == 0) {
                        this.mSearchKeyPressed = SHOW_STARTING_ANIMATIONS;
                    }
                } else {
                    this.mSearchKeyPressed = false;
                    if (this.mConsumeSearchKeyUp) {
                        this.mConsumeSearchKeyUp = false;
                        return SHOW_STARTING_ANIMATIONS;
                    }
                }
            }
        }
        if (this.mSearchKeyPressed && down && repeatCount == 0 && !keyguardOn && (shortcutIntent = this.mShortcutManager.getIntent(code, metaKeys)) != null) {
            shortcutIntent.addFlags(268435456);
            this.mContext.startActivity(shortcutIntent);
            this.mConsumeSearchKeyUp = SHOW_STARTING_ANIMATIONS;
            return SHOW_STARTING_ANIMATIONS;
        }
        return false;
    }

    void launchHomeFromHotKey() {
        if (!NoHomeActivityDetector.checkIfToActivityNoHome() && !this.mKeyguardMediator.isShowing()) {
            if (this.mKeyguardMediator.isInputRestricted()) {
                this.mKeyguardMediator.verifyUnlock(new WindowManagerPolicy.OnKeyguardExitResult() { // from class: com.android.internal.policy.impl.PhoneWindowManager.3
                    public void onKeyguardExitResult(boolean success) {
                        if (success) {
                            try {
                                ActivityManagerNative.getDefault().stopAppSwitches();
                            } catch (RemoteException e) {
                            }
                            PhoneWindowManager.this.sendCloseSystemWindows();
                            PhoneWindowManager.this.mContext.startActivity(PhoneWindowManager.this.mHomeIntent);
                        }
                    }
                });
                return;
            }
            try {
                ActivityManagerNative.getDefault().stopAppSwitches();
            } catch (RemoteException e) {
            }
            sendCloseSystemWindows();
            this.mContext.startActivity(this.mHomeIntent);
        }
    }

    public void getContentInsetHintLw(WindowManager.LayoutParams attrs, Rect contentInset) {
        int fl = attrs.flags;
        if ((66816 & fl) == 65792) {
            contentInset.set(this.mCurLeft, this.mCurTop, this.mW - this.mCurRight, this.mH - this.mCurBottom);
        } else {
            contentInset.setEmpty();
        }
    }

    public void beginLayoutLw(int displayWidth, int displayHeight) {
        this.mW = displayWidth;
        this.mH = displayHeight;
        this.mCurLeft = DEFAULT_ACCELEROMETER_ROTATION;
        this.mContentLeft = DEFAULT_ACCELEROMETER_ROTATION;
        this.mDockLeft = DEFAULT_ACCELEROMETER_ROTATION;
        this.mCurTop = DEFAULT_ACCELEROMETER_ROTATION;
        this.mContentTop = DEFAULT_ACCELEROMETER_ROTATION;
        this.mDockTop = DEFAULT_ACCELEROMETER_ROTATION;
        this.mCurRight = displayWidth;
        this.mContentRight = displayWidth;
        this.mDockRight = displayWidth;
        this.mCurBottom = displayHeight;
        this.mContentBottom = displayHeight;
        this.mDockBottom = displayHeight;
        this.mDockLayer = 268435456;
        this.mTopFullscreenOpaqueWindowState = null;
        this.mForceStatusBar = false;
        this.mHideKeyguard = false;
        if (this.mStatusBar != null) {
            Rect pf = mTmpParentFrame;
            Rect df = mTmpDisplayFrame;
            Rect vf = mTmpVisibleFrame;
            vf.left = DEFAULT_ACCELEROMETER_ROTATION;
            df.left = DEFAULT_ACCELEROMETER_ROTATION;
            pf.left = DEFAULT_ACCELEROMETER_ROTATION;
            vf.top = DEFAULT_ACCELEROMETER_ROTATION;
            df.top = DEFAULT_ACCELEROMETER_ROTATION;
            pf.top = DEFAULT_ACCELEROMETER_ROTATION;
            vf.right = displayWidth;
            df.right = displayWidth;
            pf.right = displayWidth;
            vf.bottom = displayHeight;
            df.bottom = displayHeight;
            pf.bottom = displayHeight;
            this.mStatusBar.computeFrameLw(pf, df, vf, vf);
            if (this.mStatusBar.isVisibleLw()) {
                int i = this.mStatusBar.getFrameLw().bottom;
                this.mCurTop = i;
                this.mContentTop = i;
                this.mDockTop = i;
            }
        }
    }

    void setAttachedWindowFrames(WindowManagerPolicy.WindowState win, int fl, int sim, WindowManagerPolicy.WindowState attached, boolean insetDecors, Rect pf, Rect df, Rect cf, Rect vf) {
        if (win.getSurfaceLayer() > this.mDockLayer && attached.getSurfaceLayer() < this.mDockLayer) {
            int i = this.mDockLeft;
            vf.left = i;
            cf.left = i;
            df.left = i;
            int i2 = this.mDockTop;
            vf.top = i2;
            cf.top = i2;
            df.top = i2;
            int i3 = this.mDockRight;
            vf.right = i3;
            cf.right = i3;
            df.right = i3;
            int i4 = this.mDockBottom;
            vf.bottom = i4;
            cf.bottom = i4;
            df.bottom = i4;
        } else {
            if ((sim & 240) != 16) {
                cf.set(attached.getDisplayFrameLw());
            } else {
                cf.set(attached.getContentFrameLw());
                if (attached.getSurfaceLayer() < this.mDockLayer) {
                    if (cf.left < this.mContentLeft) {
                        cf.left = this.mContentLeft;
                    }
                    if (cf.top < this.mContentTop) {
                        cf.top = this.mContentTop;
                    }
                    if (cf.right > this.mContentRight) {
                        cf.right = this.mContentRight;
                    }
                    if (cf.bottom > this.mContentBottom) {
                        cf.bottom = this.mContentBottom;
                    }
                }
            }
            df.set(insetDecors ? attached.getDisplayFrameLw() : cf);
            vf.set(attached.getVisibleFrameLw());
        }
        pf.set((fl & 256) == 0 ? attached.getFrameLw() : df);
    }

    public void layoutWindowLw(WindowManagerPolicy.WindowState win, WindowManager.LayoutParams attrs, WindowManagerPolicy.WindowState attached) {
        if (win != this.mStatusBar) {
            int fl = attrs.flags;
            int sim = attrs.softInputMode;
            Rect pf = mTmpParentFrame;
            Rect df = mTmpDisplayFrame;
            Rect cf = mTmpContentFrame;
            Rect vf = mTmpVisibleFrame;
            if (attrs.type == 2011) {
                int i = this.mDockLeft;
                vf.left = i;
                cf.left = i;
                df.left = i;
                pf.left = i;
                int i2 = this.mDockTop;
                vf.top = i2;
                cf.top = i2;
                df.top = i2;
                pf.top = i2;
                int i3 = this.mDockRight;
                vf.right = i3;
                cf.right = i3;
                df.right = i3;
                pf.right = i3;
                int i4 = this.mDockBottom;
                vf.bottom = i4;
                cf.bottom = i4;
                df.bottom = i4;
                pf.bottom = i4;
                attrs.gravity = 80;
                this.mDockLayer = win.getSurfaceLayer();
            } else if ((66816 & fl) == 65792) {
                if (attached != null) {
                    setAttachedWindowFrames(win, fl, sim, attached, SHOW_STARTING_ANIMATIONS, pf, df, cf, vf);
                } else {
                    df.left = DEFAULT_ACCELEROMETER_ROTATION;
                    pf.left = DEFAULT_ACCELEROMETER_ROTATION;
                    df.top = DEFAULT_ACCELEROMETER_ROTATION;
                    pf.top = DEFAULT_ACCELEROMETER_ROTATION;
                    int i5 = this.mW;
                    df.right = i5;
                    pf.right = i5;
                    int i6 = this.mH;
                    df.bottom = i6;
                    pf.bottom = i6;
                    if ((sim & 240) != 16) {
                        cf.left = this.mDockLeft;
                        cf.top = this.mDockTop;
                        cf.right = this.mDockRight;
                        cf.bottom = this.mDockBottom;
                    } else {
                        cf.left = this.mContentLeft;
                        cf.top = this.mContentTop;
                        cf.right = this.mContentRight;
                        cf.bottom = this.mContentBottom;
                    }
                    vf.left = this.mCurLeft;
                    vf.top = this.mCurTop;
                    vf.right = this.mCurRight;
                    vf.bottom = this.mCurBottom;
                }
            } else if ((fl & 256) != 0) {
                cf.left = DEFAULT_ACCELEROMETER_ROTATION;
                df.left = DEFAULT_ACCELEROMETER_ROTATION;
                pf.left = DEFAULT_ACCELEROMETER_ROTATION;
                cf.top = DEFAULT_ACCELEROMETER_ROTATION;
                df.top = DEFAULT_ACCELEROMETER_ROTATION;
                pf.top = DEFAULT_ACCELEROMETER_ROTATION;
                int i7 = this.mW;
                cf.right = i7;
                df.right = i7;
                pf.right = i7;
                int i8 = this.mH;
                cf.bottom = i8;
                df.bottom = i8;
                pf.bottom = i8;
                vf.left = this.mCurLeft;
                vf.top = this.mCurTop;
                vf.right = this.mCurRight;
                vf.bottom = this.mCurBottom;
            } else if (attached != null) {
                setAttachedWindowFrames(win, fl, sim, attached, false, pf, df, cf, vf);
            } else {
                pf.left = this.mContentLeft;
                pf.top = this.mContentTop;
                pf.right = this.mContentRight;
                pf.bottom = this.mContentBottom;
                if ((sim & 240) != 16) {
                    int i9 = this.mDockLeft;
                    cf.left = i9;
                    df.left = i9;
                    int i10 = this.mDockTop;
                    cf.top = i10;
                    df.top = i10;
                    int i11 = this.mDockRight;
                    cf.right = i11;
                    df.right = i11;
                    int i12 = this.mDockBottom;
                    cf.bottom = i12;
                    df.bottom = i12;
                } else {
                    int i13 = this.mContentLeft;
                    cf.left = i13;
                    df.left = i13;
                    int i14 = this.mContentTop;
                    cf.top = i14;
                    df.top = i14;
                    int i15 = this.mContentRight;
                    cf.right = i15;
                    df.right = i15;
                    int i16 = this.mContentBottom;
                    cf.bottom = i16;
                    df.bottom = i16;
                }
                vf.left = this.mCurLeft;
                vf.top = this.mCurTop;
                vf.right = this.mCurRight;
                vf.bottom = this.mCurBottom;
            }
            if ((fl & 512) != 0) {
                vf.top = -10000;
                vf.left = -10000;
                cf.top = -10000;
                cf.left = -10000;
                df.top = -10000;
                df.left = -10000;
                vf.bottom = 10000;
                vf.right = 10000;
                cf.bottom = 10000;
                cf.right = 10000;
                df.bottom = 10000;
                df.right = 10000;
            }
            win.computeFrameLw(pf, df, cf, vf);
            if (win.isVisibleLw()) {
                if ((attrs.flags & 2048) != 0) {
                    this.mForceStatusBar = SHOW_STARTING_ANIMATIONS;
                } else if (this.mTopFullscreenOpaqueWindowState == null && attrs.type >= 1 && attrs.type <= 99 && win.fillsScreenLw(this.mW, this.mH, false, false)) {
                    this.mTopFullscreenOpaqueWindowState = win;
                }
                if ((attrs.flags & 524288) != 0) {
                    this.mHideKeyguard = SHOW_STARTING_ANIMATIONS;
                }
            }
            if (attrs.type == 2011 && !win.getGivenInsetsPendingLw()) {
                int top = win.getContentFrameLw().top + win.getGivenContentInsetsLw().top;
                if (this.mContentBottom > top) {
                    this.mContentBottom = top;
                }
                int top2 = win.getVisibleFrameLw().top + win.getGivenVisibleInsetsLw().top;
                if (this.mCurBottom > top2) {
                    this.mCurBottom = top2;
                }
            }
        }
    }

    public boolean finishLayoutLw() {
        IStatusBar sbs;
        boolean changed = false;
        boolean hiding = false;
        if (this.mStatusBar != null) {
            if (this.mForceStatusBar) {
                changed = DEFAULT_ACCELEROMETER_ROTATION | this.mStatusBar.showLw(SHOW_STARTING_ANIMATIONS);
            } else if (this.mTopFullscreenOpaqueWindowState != null) {
                WindowManager.LayoutParams lp = this.mTopFullscreenOpaqueWindowState.getAttrs();
                boolean hideStatusBar = (lp.flags & 1024) != 0 ? true : DEFAULT_ACCELEROMETER_ROTATION;
                if (hideStatusBar) {
                    changed = DEFAULT_ACCELEROMETER_ROTATION | this.mStatusBar.hideLw(SHOW_STARTING_ANIMATIONS);
                    hiding = SHOW_STARTING_ANIMATIONS;
                } else {
                    changed = DEFAULT_ACCELEROMETER_ROTATION | this.mStatusBar.showLw(SHOW_STARTING_ANIMATIONS);
                }
            }
        }
        if (this.mKeyguard != null) {
            if (this.mHideKeyguard) {
                changed |= this.mKeyguard.hideLw(SHOW_STARTING_ANIMATIONS);
            } else {
                changed |= this.mKeyguard.showLw(SHOW_STARTING_ANIMATIONS);
            }
        }
        if (changed && hiding && (sbs = IStatusBar.Stub.asInterface(ServiceManager.getService("statusbar"))) != null) {
            try {
                sbs.deactivate();
            } catch (RemoteException e) {
            }
        }
        return changed;
    }

    public void beginAnimationLw(int displayWidth, int displayHeight) {
    }

    public void animatingWindowLw(WindowManagerPolicy.WindowState win, WindowManager.LayoutParams attrs) {
    }

    public boolean finishAnimationLw() {
        return false;
    }

    public boolean preprocessInputEventTq(RawInputEvent event) {
        switch (event.type) {
            case TOAST_LAYER /* 5 */:
                if (event.keycode == 0) {
                    this.mLidOpen = event.value == 0 ? true : DEFAULT_ACCELEROMETER_ROTATION;
                    updateRotation(1);
                    if (keyguardIsShowingTq()) {
                        if (this.mLidOpen) {
                            this.mKeyguardMediator.pokeWakelock();
                        }
                    } else if (this.mLidOpen) {
                        this.mPowerManager.userActivity(SystemClock.uptimeMillis(), false, TOAST_LAYER);
                    } else {
                        this.mPowerManager.userActivity(SystemClock.uptimeMillis(), false, DEFAULT_ACCELEROMETER_ROTATION);
                    }
                }
            default:
                return false;
        }
    }

    public boolean isAppSwitchKeyTqTiLwLi(int keycode) {
        if (keycode == SEARCH_BAR_LAYER || keycode == STATUS_BAR_PANEL_LAYER) {
            return SHOW_STARTING_ANIMATIONS;
        }
        return false;
    }

    public boolean isMovementKeyTi(int keycode) {
        switch (keycode) {
            case 19:
            case 20:
            case 21:
            case 22:
                return SHOW_STARTING_ANIMATIONS;
            default:
                return false;
        }
    }

    boolean isInCall() {
        ITelephony phone = getPhoneInterface();
        if (phone == null) {
            Log.w(TAG, "couldn't get ITelephony reference");
            return false;
        }
        try {
            return phone.isOffhook();
        } catch (RemoteException e) {
            Log.w(TAG, "ITelephony.isOffhhook threw RemoteException " + e);
            return false;
        }
    }

    boolean isMusicActive() {
        IAudioService audio = getAudioInterface();
        if (audio == null) {
            Log.w(TAG, "isMusicActive: couldn't get IAudioService reference");
            return false;
        }
        try {
            return audio.isMusicActive();
        } catch (RemoteException e) {
            Log.w(TAG, "IAudioService.isMusicActive() threw RemoteException " + e);
            return false;
        }
    }

    void sendVolToMusic(int keycode) {
        IAudioService audio = getAudioInterface();
        try {
        } catch (RemoteException e) {
            Log.w(TAG, "IAudioService.adjustStreamVolume() threw RemoteException " + e);
        } finally {
            this.mBroadcastWakeLock.release();
        }
        if (audio != null) {
            this.mBroadcastWakeLock.acquire();
            audio.adjustStreamVolume(SEARCH_BAR_LAYER, keycode == 24 ? 1 : APPLICATION_MEDIA_OVERLAY_SUBLAYER, DEFAULT_ACCELEROMETER_ROTATION);
        } else {
            Log.w(TAG, "sendVolToMusic: couldn't get IAudioService reference");
        }
    }

    static boolean isMediaKey(int code) {
        if (code == 79 || code == 85 || code == 86 || code == 87 || code == 88 || code == 88 || code == 90) {
            return SHOW_STARTING_ANIMATIONS;
        }
        return false;
    }

    public int interceptKeyTq(RawInputEvent event, boolean screenIsOn) {
        int result = 1;
        boolean isWakeKey = isWakeKeyTq(event);
        boolean keyguardShowing = keyguardIsShowingTq();
        if (keyguardShowing) {
            if (screenIsOn) {
                result = 1 | 1;
            } else {
                result = 1 & APPLICATION_MEDIA_SUBLAYER;
                boolean isKeyDown = (event.type != 1 || event.value == 0) ? DEFAULT_ACCELEROMETER_ROTATION : true;
                if (isWakeKey && isKeyDown && !this.mKeyguardMediator.onWakeKeyWhenKeyguardShowingTq(event.keycode) && (event.keycode == 25 || event.keycode == 24)) {
                    if (isInCall()) {
                        this.mKeyguardMediator.pokeWakelock();
                    } else if (isMusicActive()) {
                        sendVolToMusic(event.keycode);
                    }
                }
            }
        } else if (!screenIsOn && isWakeKey) {
            result = (1 | 2) & APPLICATION_MEDIA_SUBLAYER;
        }
        int type = event.type;
        int code = event.keycode;
        boolean down = event.value != 0 ? true : DEFAULT_ACCELEROMETER_ROTATION;
        if (type == 1) {
            if (code == STATUS_BAR_PANEL_LAYER) {
                if (down) {
                    boolean hungUp = false;
                    try {
                        ITelephony phoneServ = getPhoneInterface();
                        if (phoneServ != null) {
                            hungUp = phoneServ.endCall();
                        } else {
                            Log.w(TAG, "!!! Unable to find ITelephony interface !!!");
                        }
                    } catch (RemoteException ex) {
                        Log.w(TAG, "ITelephony.endCall() threw RemoteException" + ex);
                    }
                    if (hungUp || !screenIsOn) {
                        this.mShouldTurnOffOnKeyUp = false;
                        return result;
                    }
                    this.mShouldTurnOffOnKeyUp = SHOW_STARTING_ANIMATIONS;
                    this.mHandler.postDelayed(this.mEndCallLongPress, ViewConfiguration.getGlobalActionKeyTimeout());
                    return result & APPLICATION_MEDIA_SUBLAYER;
                }
                this.mHandler.removeCallbacks(this.mEndCallLongPress);
                if (this.mShouldTurnOffOnKeyUp) {
                    this.mShouldTurnOffOnKeyUp = false;
                    boolean gohome = (this.mEndcallBehavior & 1) != 0 ? true : DEFAULT_ACCELEROMETER_ROTATION;
                    boolean sleeps = (this.mEndcallBehavior & 2) != 0 ? true : DEFAULT_ACCELEROMETER_ROTATION;
                    if (keyguardShowing || ((sleeps && !gohome) || (gohome && !goHome() && sleeps))) {
                        Log.d(TAG, "I'm tired mEndcallBehavior=0x" + Integer.toHexString(this.mEndcallBehavior));
                        result = (result & (-3)) | STATUS_BAR_LAYER;
                    }
                    return result & APPLICATION_MEDIA_SUBLAYER;
                }
                return result;
            }
            if (isMediaKey(code)) {
                if ((result & 1) == 0) {
                    KeyEvent keyEvent = new KeyEvent(event.when, event.when, down ? DEFAULT_ACCELEROMETER_ROTATION : 1, code, DEFAULT_ACCELEROMETER_ROTATION);
                    this.mBroadcastWakeLock.acquire();
                    this.mHandler.post(new PassHeadsetKey(keyEvent));
                    return result;
                }
                return result;
            }
            if (code == TOAST_LAYER) {
                if (down) {
                    try {
                        ITelephony phoneServ2 = getPhoneInterface();
                        if (phoneServ2 != null) {
                            if (phoneServ2.isRinging()) {
                                Log.i(TAG, "interceptKeyTq: CALL key-down while ringing: Answer the call!");
                                phoneServ2.answerRingingCall();
                                result &= APPLICATION_MEDIA_SUBLAYER;
                            }
                        } else {
                            Log.w(TAG, "CALL button: Unable to find ITelephony interface");
                        }
                        return result;
                    } catch (RemoteException ex2) {
                        Log.w(TAG, "CALL button: RemoteException from getPhoneInterface()", ex2);
                        return result;
                    }
                }
                return result;
            }
            if ((code == 24 || code == 25) && down) {
                try {
                    ITelephony phoneServ3 = getPhoneInterface();
                    if (phoneServ3 != null) {
                        if (phoneServ3.isRinging()) {
                            Log.i(TAG, "interceptKeyTq: VOLUME key-down while ringing: Silence ringer!");
                            phoneServ3.silenceRinger();
                            result &= APPLICATION_MEDIA_SUBLAYER;
                        }
                    } else {
                        Log.w(TAG, "VOLUME button: Unable to find ITelephony interface");
                    }
                    return result;
                } catch (RemoteException ex3) {
                    Log.w(TAG, "VOLUME button: RemoteException from getPhoneInterface()", ex3);
                    return result;
                }
            }
            return result;
        }
        return result;
    }

    class PassHeadsetKey implements Runnable {
        KeyEvent mKeyEvent;

        PassHeadsetKey(KeyEvent keyEvent) {
            this.mKeyEvent = keyEvent;
        }

        @Override // java.lang.Runnable
        public void run() {
            if (ActivityManagerNative.isSystemReady()) {
                Intent intent = new Intent("android.intent.action.MEDIA_BUTTON", (Uri) null);
                intent.putExtra("android.intent.extra.KEY_EVENT", this.mKeyEvent);
                PhoneWindowManager.this.mContext.sendOrderedBroadcast(intent, null, PhoneWindowManager.this.mBroadcastDone, PhoneWindowManager.this.mHandler, PhoneWindowManager.APPLICATION_MEDIA_OVERLAY_SUBLAYER, null, null);
            }
        }
    }

    public boolean isWakeRelMovementTq(int device, int classes, RawInputEvent event) {
        if ((event.flags & SEARCH_BAR_LAYER) != 0) {
            return SHOW_STARTING_ANIMATIONS;
        }
        return false;
    }

    public boolean isWakeAbsMovementTq(int device, int classes, RawInputEvent event) {
        if ((event.flags & SEARCH_BAR_LAYER) != 0) {
            return SHOW_STARTING_ANIMATIONS;
        }
        return false;
    }

    protected boolean isWakeKeyTq(RawInputEvent event) {
        int keycode = event.keycode;
        int flags = event.flags;
        if (keycode == 272) {
            flags |= 1;
        }
        if ((flags & SEARCH_BAR_LAYER) != 0) {
            return SHOW_STARTING_ANIMATIONS;
        }
        return false;
    }

    public void screenTurnedOff(int why) {
        EventLog.writeEvent(70000, DEFAULT_ACCELEROMETER_ROTATION);
        this.mKeyguardMediator.onScreenTurnedOff(why);
        synchronized (this.mLock) {
            this.mScreenOn = false;
            updateOrientationListenerLp();
        }
    }

    public void screenTurnedOn() {
        EventLog.writeEvent(70000, 1);
        this.mKeyguardMediator.onScreenTurnedOn();
        synchronized (this.mLock) {
            this.mScreenOn = SHOW_STARTING_ANIMATIONS;
            updateOrientationListenerLp();
        }
    }

    public void enableKeyguard(boolean enabled) {
        this.mKeyguardMediator.setKeyguardEnabled(enabled);
    }

    public void exitKeyguardSecurely(WindowManagerPolicy.OnKeyguardExitResult callback) {
        this.mKeyguardMediator.verifyUnlock(callback);
    }

    public boolean keyguardIsShowingTq() {
        return this.mKeyguardMediator.isShowing();
    }

    public boolean inKeyguardRestrictedKeyInputMode() {
        return this.mKeyguardMediator.isInputRestricted();
    }

    void sendCloseSystemWindows() {
        sendCloseSystemWindows(this.mContext, null);
    }

    void sendCloseSystemWindows(String reason) {
        sendCloseSystemWindows(this.mContext, reason);
    }

    static void sendCloseSystemWindows(Context context, String reason) {
        if (ActivityManagerNative.isSystemReady()) {
            try {
                ActivityManagerNative.getDefault().closeSystemDialogs(reason);
            } catch (RemoteException e) {
            }
        }
    }

    public int rotationForOrientationLw(int orientation, int lastRotation, boolean displayEnabled) {
        int i;
        if (this.mPortraitRotation < 0) {
            Display d = ((WindowManager) this.mContext.getSystemService("window")).getDefaultDisplay();
            if (d.getWidth() > d.getHeight()) {
                this.mPortraitRotation = 1;
                this.mLandscapeRotation = DEFAULT_ACCELEROMETER_ROTATION;
            } else {
                this.mPortraitRotation = DEFAULT_ACCELEROMETER_ROTATION;
                this.mLandscapeRotation = 1;
            }
        }
        synchronized (this.mLock) {
            switch (orientation) {
                case DEFAULT_ACCELEROMETER_ROTATION /* 0 */:
                    i = this.mLandscapeRotation;
                    break;
                case 1:
                    i = this.mPortraitRotation;
                    break;
                default:
                    if (!this.mLidOpen) {
                        if (!useSensorForOrientationLp(orientation)) {
                            i = DEFAULT_ACCELEROMETER_ROTATION;
                            break;
                        } else {
                            int curRotation = this.mOrientationListener.getCurrentRotation();
                            i = curRotation >= 0 ? curRotation : lastRotation;
                            break;
                        }
                    } else {
                        i = 1;
                        break;
                    }
            }
        }
        return i;
    }

    public boolean detectSafeMode() {
        try {
            int menuState = this.mWindowManager.getKeycodeState(82);
            this.mSafeMode = menuState > 0 ? SHOW_STARTING_ANIMATIONS : false;
            Log.i(TAG, "Menu key state: " + menuState + " safeMode=" + this.mSafeMode);
            return this.mSafeMode;
        } catch (RemoteException e) {
            throw new RuntimeException("window manager dead");
        }
    }

    public void systemReady() {
        try {
            if (this.mSafeMode) {
                ActivityManagerNative.getDefault().enterSafeMode();
            }
            this.mKeyguardMediator.onSystemReady();
            SystemProperties.set("dev.bootcomplete", "1");
            synchronized (this.mLock) {
                updateOrientationListenerLp();
                this.mVibrator = new Vibrator();
            }
        } catch (RemoteException e) {
        }
    }

    public void enableScreenAfterBoot() {
        readLidState();
        updateRotation(1);
    }

    void updateRotation(int animFlags) {
        this.mPowerManager.setKeyboardVisibility(this.mLidOpen);
        int rotation = DEFAULT_ACCELEROMETER_ROTATION;
        if (this.mLidOpen) {
            rotation = 1;
        }
        try {
            this.mWindowManager.setRotation(rotation, SHOW_STARTING_ANIMATIONS, this.mFancyRotationAnimation | animFlags);
        } catch (RemoteException e) {
        }
    }

    boolean goHome() {
        try {
            ActivityManagerNative.getDefault().stopAppSwitches();
            sendCloseSystemWindows();
            int result = ActivityManagerNative.getDefault().startActivity((IApplicationThread) null, this.mHomeIntent, this.mHomeIntent.resolveTypeIfNeeded(this.mContext.getContentResolver()), (Uri[]) null, DEFAULT_ACCELEROMETER_ROTATION, (IBinder) null, (String) null, DEFAULT_ACCELEROMETER_ROTATION, SHOW_STARTING_ANIMATIONS, false);
            if (result == 1) {
                return false;
            }
        } catch (RemoteException e) {
        }
        return SHOW_STARTING_ANIMATIONS;
    }

    public void setCurrentOrientationLw(int newOrientation) {
        synchronized (this.mLock) {
            if (newOrientation != this.mCurrentAppOrientation) {
                this.mCurrentAppOrientation = newOrientation;
                updateOrientationListenerLp();
            }
        }
    }

    public boolean performHapticFeedbackLw(WindowManagerPolicy.WindowState win, int effectId, boolean always) {
        if (!always && Settings.System.getInt(this.mContext.getContentResolver(), "haptic_feedback_enabled", DEFAULT_ACCELEROMETER_ROTATION) == 0) {
            return false;
        }
        switch (effectId) {
            case DEFAULT_ACCELEROMETER_ROTATION /* 0 */:
                this.mVibrator.vibrate(LONG_PRESS_VIBE_PATTERN, APPLICATION_MEDIA_OVERLAY_SUBLAYER);
                break;
        }
        return false;
    }

    public void screenOnStoppedLw() {
        if (!this.mKeyguardMediator.isShowing()) {
            long curTime = SystemClock.uptimeMillis();
            this.mPowerManager.userActivity(curTime, false, DEFAULT_ACCELEROMETER_ROTATION);
        }
    }
}
