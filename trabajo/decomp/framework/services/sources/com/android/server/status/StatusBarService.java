package com.android.server.status;

import android.R;
import android.app.ActivityManagerNative;
import android.app.Dialog;
import android.app.IStatusBar;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Binder;
import android.os.Debug;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.RemoteException;
import android.os.SystemClock;
import android.os.Vibrator;
import android.util.Log;
import android.view.Display;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.WindowManagerImpl;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.Toast;
import com.android.internal.util.CharSequences;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Set;

/* loaded from: classes.dex */
public class StatusBarService extends IStatusBar.Stub {
    private static final String ACTION_CLOUD_SYNC_STATUS_CHANGE = "android.intent.action.SYNC_STATE_CHANGED";
    private static final String ACTION_DISPLAY_ACTIVITY_TITLE = "it.imwatch.activities.show_title";
    private static final String ACTION_PAN_STATUS_CHANGE = "it.imwatch.tethering.status_change";
    static final int ANIM_FRAME_DURATION = 16;
    static final boolean DBG = false;
    static final boolean DEBUG = false;
    static final int EXPANDED_FULL_OPEN = -10001;
    static final int EXPANDED_LEAVE_ALONE = -10000;
    private static final String EXTRA_AGENT_ACTIVE = "active";
    private static final String EXTRA_CONNECTED = "connected";
    private static final String EXTRA_TITLE = "title";
    private static final int MSG_ANIMATE = 1000;
    private static final int MSG_ANIMATE_REVEAL = 1001;
    private static final int OP_ADD_ICON = 1;
    private static final int OP_DISABLE = 7;
    private static final int OP_EXPAND = 5;
    private static final int OP_REMOVE_ICON = 3;
    private static final int OP_SET_VISIBLE = 4;
    private static final int OP_TOGGLE = 6;
    private static final int OP_UPDATE_ICON = 2;
    static final boolean SPEW = false;
    static final String TAG = "StatusBar";
    float mAnimAccel;
    long mAnimLastTime;
    float mAnimVel;
    float mAnimY;
    boolean mAnimating;
    private AudioManager mAudioManager;
    Button mClearButton;
    CloseDragHandle mCloseView;
    final Context mContext;
    long mCurAnimationTime;
    DateView mDateView;
    final Display mDisplay;
    float mDisplayHeight;
    boolean mExpanded;
    Dialog mExpandedDialog;
    WindowManager.LayoutParams mExpandedParams;
    ExpandedView mExpandedView;
    boolean mExpandedVisible;
    LinearLayout mIcons;
    LinearLayout mLatestItems;
    StatusBarIcon mMoreIcon;
    NotificationCallbacks mNotificationCallbacks;
    IconMerger mNotificationIcons;
    View mNotificationLinearLayout;
    LinearLayout mOngoingItems;
    private boolean mPanelSlightlyVisible;
    int mPixelFormat;
    String[] mRightIconSlots;
    StatusBarIcon[] mRightIcons;
    ScrollView mScrollView;
    Button mSettings;
    StatusBarView mStatusBarView;
    LinearLayout mStatusIcons;
    private Ticker mTicker;
    private View mTickerView;
    private boolean mTicking;
    boolean mTracking;
    WindowManager.LayoutParams mTrackingParams;
    int mTrackingPosition;
    TrackingView mTrackingView;
    private UninstallReceiver mUninstallReceiver;
    Button mUpdateNow;
    VelocityTracker mVelocityTracker;
    int mViewDelta;
    Button mVolumes;
    H mHandler = new H();
    ArrayList<PendingOp> mQueue = new ArrayList<>();
    HashMap<IBinder, StatusBarIcon> mIconMap = new HashMap<>();
    ArrayList<StatusBarIcon> mIconList = new ArrayList<>();
    NotificationViewList mNotificationData = new NotificationViewList();
    int[] mCloseLocation = new int[2];
    boolean mAnimatingReveal = false;
    int[] mAbsPos = new int[2];
    ArrayList<DisableRecord> mDisableRecords = new ArrayList<>();
    int mDisabled = 0;
    private boolean mIsTetheringConnected = false;
    View.OnFocusChangeListener mFocusChangeListener = new View.OnFocusChangeListener() { // from class: com.android.server.status.StatusBarService.1
        @Override // android.view.View.OnFocusChangeListener
        public void onFocusChange(View v, boolean hasFocus) {
            v.setSelected(hasFocus);
        }
    };
    Animation.AnimationListener mTickingDoneListener = new Animation.AnimationListener() { // from class: com.android.server.status.StatusBarService.2
        @Override // android.view.animation.Animation.AnimationListener
        public void onAnimationEnd(Animation animation) {
            StatusBarService.this.mTicking = false;
        }

        @Override // android.view.animation.Animation.AnimationListener
        public void onAnimationRepeat(Animation animation) {
        }

        @Override // android.view.animation.Animation.AnimationListener
        public void onAnimationStart(Animation animation) {
        }
    };
    private View.OnClickListener mClearButtonListener = new View.OnClickListener() { // from class: com.android.server.status.StatusBarService.4
        @Override // android.view.View.OnClickListener
        public void onClick(View v) {
            StatusBarService.this.mNotificationCallbacks.onClearAll();
            StatusBarService.this.performCollapse();
        }
    };
    private View.OnClickListener mVolumesListener = new View.OnClickListener() { // from class: com.android.server.status.StatusBarService.5
        @Override // android.view.View.OnClickListener
        public void onClick(View v) {
            StatusBarService.this.toggleSilentMode();
        }
    };
    private View.OnLongClickListener mVolumesLongClickListener = new View.OnLongClickListener() { // from class: com.android.server.status.StatusBarService.6
        @Override // android.view.View.OnLongClickListener
        public boolean onLongClick(View v) {
            StatusBarService.this.performCollapse();
            ComponentName componentName = new ComponentName("it.kynetics.imwatch.volumes", "it.kynetics.imwatch.volumes.activities.AllVolumesActivity");
            Intent intent = new Intent("android.intent.action.MAIN");
            intent.setComponent(componentName);
            intent.addCategory("android.intent.category.LAUNCHER");
            intent.setFlags(268435456);
            StatusBarService.this.mContext.startActivity(intent);
            return true;
        }
    };
    private View.OnClickListener mUpdateNowListener = new View.OnClickListener() { // from class: com.android.server.status.StatusBarService.7
        @Override // android.view.View.OnClickListener
        public void onClick(View v) {
            StatusBarService.this.performCollapse();
            Intent intent = new Intent();
            intent.setAction("it.kynetics.imwatch.ACTION_WAKE_UP_SETTINGS");
            intent.setPackage("it.kynetics.imwatch.imagent");
            StatusBarService.this.mContext.sendBroadcast(intent);
            Toast.makeText(StatusBarService.this.mContext, R.string.config_defaultDisplayCompatHostActivity, 0).show();
        }
    };
    private View.OnClickListener mSettingsListener = new View.OnClickListener() { // from class: com.android.server.status.StatusBarService.8
        @Override // android.view.View.OnClickListener
        public void onClick(View v) {
            StatusBarService.this.performCollapse();
            ComponentName componentName = new ComponentName("it.kynetics.imwatch.settings", "it.kynetics.imwatch.settings.SettingsActivity");
            Intent intent = new Intent("android.intent.action.MAIN");
            intent.addCategory("android.intent.category.LAUNCHER");
            intent.setComponent(componentName);
            intent.setFlags(268435456);
            StatusBarService.this.mContext.startActivity(intent);
        }
    };
    private View.OnLongClickListener mSettingsLongClickListener = new View.OnLongClickListener() { // from class: com.android.server.status.StatusBarService.9
        @Override // android.view.View.OnLongClickListener
        public boolean onLongClick(View v) {
            StatusBarService.this.performCollapse();
            ComponentName componentName = new ComponentName("it.kynetics.imwatch.iws", "it.kynetics.imwatch.iws.activities.BluetoothActivity");
            Intent intent = new Intent("android.intent.action.MAIN");
            intent.setComponent(componentName);
            intent.addCategory("android.intent.category.LAUNCHER");
            intent.setFlags(268435456);
            StatusBarService.this.mContext.startActivity(intent);
            return true;
        }
    };
    private BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() { // from class: com.android.server.status.StatusBarService.10
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if ("android.intent.action.CLOSE_SYSTEM_DIALOGS".equals(action)) {
                StatusBarService.this.deactivate();
                return;
            }
            if (StatusBarService.ACTION_PAN_STATUS_CHANGE.equals(action)) {
                boolean tetheringConnected = intent.getBooleanExtra(StatusBarService.EXTRA_CONNECTED, false);
                StatusBarService.this.mIsTetheringConnected = tetheringConnected;
                StatusBarService.this.mUpdateNow.setEnabled(StatusBarService.this.mIsTetheringConnected);
                return;
            }
            if ("android.media.RINGER_MODE_CHANGED".equals(action)) {
                StatusBarService.this.updateVolumeButton();
                return;
            }
            if (StatusBarService.ACTION_CLOUD_SYNC_STATUS_CHANGE.equals(action)) {
                boolean imAgentActive = intent.getBooleanExtra(StatusBarService.EXTRA_AGENT_ACTIVE, false);
                StatusBarService.this.mUpdateNow.setEnabled(!imAgentActive && StatusBarService.this.mIsTetheringConnected);
                return;
            }
            if (StatusBarService.ACTION_DISPLAY_ACTIVITY_TITLE.equals(action)) {
                String activityTitle = intent.getStringExtra(StatusBarService.EXTRA_TITLE);
                if (activityTitle != null && StatusBarService.this.mStatusBarView.getWindowToken() != null) {
                    StatusBarService.this.mTicker.addActivityLabel(activityTitle);
                    return;
                }
                return;
            }
            if (!"android.provider.Telephony.SPN_STRINGS_UPDATED".equals(action) && "android.intent.action.CONFIGURATION_CHANGED".equals(action)) {
                StatusBarService.this.updateResources();
            }
        }
    };
    Runnable mStartTracing = new Runnable() { // from class: com.android.server.status.StatusBarService.11
        @Override // java.lang.Runnable
        public void run() {
            StatusBarService.this.vibrate();
            SystemClock.sleep(250L);
            Log.d(StatusBarService.TAG, "startTracing");
            Debug.startMethodTracing("/data/statusbar-traces/trace");
            StatusBarService.this.mHandler.postDelayed(StatusBarService.this.mStopTracing, 10000L);
        }
    };
    Runnable mStopTracing = new Runnable() { // from class: com.android.server.status.StatusBarService.12
        @Override // java.lang.Runnable
        public void run() {
            Debug.stopMethodTracing();
            Log.d(StatusBarService.TAG, "stopTracing");
            StatusBarService.this.vibrate();
        }
    };

    public interface NotificationCallbacks {
        void onClearAll();

        void onNotificationClick(String str, int i);

        void onPanelRevealed();

        void onSetDisabled(int i);
    }

    private class PendingOp {
        int code;
        IconData iconData;
        int integer;
        IBinder key;
        NotificationData notificationData;
        boolean visible;

        private PendingOp() {
        }
    }

    private class DisableRecord implements IBinder.DeathRecipient {
        String pkg;
        IBinder token;
        int what;

        private DisableRecord() {
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            Log.i(StatusBarService.TAG, "binder died for pkg=" + this.pkg);
            StatusBarService.this.disable(0, this.token, this.pkg);
            this.token.unlinkToDeath(this, 0);
        }
    }

    private class ExpandedDialog extends Dialog {
        ExpandedDialog(Context context) {
            super(context, R.style.Theme.Light.NoTitleBar);
        }

        @Override // android.app.Dialog, android.view.Window.Callback
        public boolean dispatchKeyEvent(KeyEvent event) {
            boolean down = event.getAction() == 0;
            switch (event.getKeyCode()) {
                case 4:
                    if (down) {
                        StatusBarService.this.deactivate();
                    }
                    return true;
                default:
                    return super.dispatchKeyEvent(event);
            }
        }
    }

    public StatusBarService(Context context) {
        this.mContext = context;
        this.mDisplay = ((WindowManager) context.getSystemService("window")).getDefaultDisplay();
        makeStatusBarView(context);
        this.mUninstallReceiver = new UninstallReceiver();
    }

    public void setNotificationCallbacks(NotificationCallbacks listener) {
        this.mNotificationCallbacks = listener;
    }

    private void makeStatusBarView(Context context) {
        Resources res = context.getResources();
        this.mRightIconSlots = res.getStringArray(R.array.common_nicknames);
        this.mRightIcons = new StatusBarIcon[this.mRightIconSlots.length];
        ExpandedView expanded = (ExpandedView) View.inflate(context, R.layout.chooser_action_button, null);
        expanded.mService = this;
        StatusBarView sb = (StatusBarView) View.inflate(context, R.layout.choose_type_and_account, null);
        sb.mService = this;
        this.mPixelFormat = -3;
        Drawable bg = sb.getBackground();
        if (bg != null) {
            this.mPixelFormat = bg.getOpacity();
        }
        this.mStatusBarView = sb;
        this.mStatusIcons = (LinearLayout) sb.findViewById(R.id.addToDictionaryButton);
        this.mNotificationIcons = (IconMerger) sb.findViewById(R.id.add);
        this.mNotificationIcons.service = this;
        this.mIcons = (LinearLayout) sb.findViewById(R.id.activity_chooser_view_content);
        this.mTickerView = sb.findViewById(R.id.adjustNothing);
        this.mDateView = (DateView) sb.findViewById(R.id.accessibilityActionShowTextSuggestions);
        this.mExpandedDialog = new ExpandedDialog(context);
        this.mExpandedView = expanded;
        this.mOngoingItems = (LinearLayout) expanded.findViewById(R.id.afterDescendants);
        this.mLatestItems = (LinearLayout) expanded.findViewById(R.id.alarm);
        this.mClearButton = (Button) expanded.findViewById(R.id.aerr_report);
        this.mClearButton.setOnClickListener(this.mClearButtonListener);
        this.mVolumes = (Button) expanded.findViewById(R.id.aerr_app_info);
        this.mVolumes.setOnClickListener(this.mVolumesListener);
        this.mVolumes.setOnLongClickListener(this.mVolumesLongClickListener);
        this.mSettings = (Button) expanded.findViewById(R.id.aerr_close);
        this.mSettings.setOnClickListener(this.mSettingsListener);
        this.mSettings.setOnLongClickListener(this.mSettingsLongClickListener);
        this.mUpdateNow = (Button) expanded.findViewById(R.id.aerr_mute);
        this.mUpdateNow.setOnClickListener(this.mUpdateNowListener);
        this.mUpdateNow.setEnabled(false);
        this.mScrollView = (ScrollView) expanded.findViewById(R.id.aerr_restart);
        this.mNotificationLinearLayout = expanded.findViewById(R.id.aerr_wait);
        this.mTicker = new MyTicker(context, sb);
        TickerView tickerView = (TickerView) sb.findViewById(R.id.adjustResize);
        tickerView.mTicker = this.mTicker;
        this.mTrackingView = (TrackingView) View.inflate(context, R.layout.chooser_grid, null);
        this.mTrackingView.mService = this;
        this.mCloseView = (CloseDragHandle) this.mTrackingView.findViewById(R.id.alertTitle);
        this.mCloseView.mService = this;
        IconData moreData = IconData.makeIcon(null, context.getPackageName(), R.drawable.stat_notify_more, 0, 42);
        this.mMoreIcon = new StatusBarIcon(context, moreData, this.mNotificationIcons);
        this.mMoreIcon.view.setId(R.drawable.stat_notify_more);
        this.mNotificationIcons.moreIcon = this.mMoreIcon;
        this.mNotificationIcons.addView(this.mMoreIcon.view);
        setAreThereNotifications();
        this.mDateView.setVisibility(4);
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.CONFIGURATION_CHANGED");
        filter.addAction("android.intent.action.CLOSE_SYSTEM_DIALOGS");
        filter.addAction("android.provider.Telephony.SPN_STRINGS_UPDATED");
        filter.addAction(ACTION_PAN_STATUS_CHANGE);
        filter.addAction("android.media.RINGER_MODE_CHANGED");
        filter.addAction(ACTION_CLOUD_SYNC_STATUS_CHANGE);
        filter.addAction(ACTION_DISPLAY_ACTIVITY_TITLE);
        context.registerReceiver(this.mBroadcastReceiver, filter);
    }

    public void systemReady() {
        StatusBarView view = this.mStatusBarView;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, view.getContext().getResources().getDimensionPixelSize(R.dimen.dialog_min_width_minor), 2000, 72, this.mPixelFormat);
        lp.gravity = 55;
        lp.setTitle(TAG);
        lp.windowAnimations = R.style.Theme.Light.WallpaperSettings;
        WindowManagerImpl.getDefault().addView(view, lp);
    }

    public void activate() {
        enforceExpandStatusBar();
        addPendingOp(5, null, true);
    }

    public void deactivate() {
        enforceExpandStatusBar();
        addPendingOp(5, null, false);
    }

    public void toggle() {
        enforceExpandStatusBar();
        addPendingOp(6, null, false);
    }

    public void disable(int what, IBinder token, String pkg) {
        int net;
        enforceStatusBar();
        synchronized (this.mNotificationCallbacks) {
            synchronized (this.mDisableRecords) {
                manageDisableListLocked(what, token, pkg);
                net = gatherDisableActionsLocked();
                this.mNotificationCallbacks.onSetDisabled(net);
            }
            addPendingOp(7, net);
        }
    }

    public IBinder addIcon(String slot, String iconPackage, int iconId, int iconLevel) {
        enforceStatusBar();
        return addIcon(IconData.makeIcon(slot, iconPackage, iconId, iconLevel, 0), null);
    }

    public void updateIcon(IBinder key, String slot, String iconPackage, int iconId, int iconLevel) {
        enforceStatusBar();
        updateIcon(key, IconData.makeIcon(slot, iconPackage, iconId, iconLevel, 0), null);
    }

    public void removeIcon(IBinder key) {
        enforceStatusBar();
        addPendingOp(3, key, null, null, -1);
    }

    private void enforceStatusBar() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.STATUS_BAR", "StatusBarService");
    }

    private void enforceExpandStatusBar() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.EXPAND_STATUS_BAR", "StatusBarService");
    }

    public IBinder addIcon(IconData data, NotificationData n) {
        if (data != null && n == null) {
            int slot = getRightIconIndex(data.slot);
            if (slot < 0) {
                throw new SecurityException("invalid status bar icon slot: " + (data.slot != null ? "'" + data.slot + "'" : "null"));
            }
        }
        IBinder key = new Binder();
        addPendingOp(1, key, data, n, -1);
        return key;
    }

    public void updateIcon(IBinder key, IconData data, NotificationData n) {
        addPendingOp(2, key, data, n, -1);
    }

    public void setIconVisibility(IBinder key, boolean visible) {
        addPendingOp(4, key, visible);
    }

    private void addPendingOp(int code, IBinder key, IconData data, NotificationData n, int i) {
        synchronized (this.mQueue) {
            PendingOp op = new PendingOp();
            op.key = key;
            op.code = code;
            op.iconData = data == null ? null : data.m0clone();
            op.notificationData = n;
            op.integer = i;
            this.mQueue.add(op);
            if (this.mQueue.size() == 1) {
                this.mHandler.sendEmptyMessage(2);
            }
        }
    }

    private void addPendingOp(int code, IBinder key, boolean visible) {
        synchronized (this.mQueue) {
            PendingOp op = new PendingOp();
            op.key = key;
            op.code = code;
            op.visible = visible;
            this.mQueue.add(op);
            if (this.mQueue.size() == 1) {
                this.mHandler.sendEmptyMessage(1);
            }
        }
    }

    private void addPendingOp(int code, int integer) {
        synchronized (this.mQueue) {
            PendingOp op = new PendingOp();
            op.code = code;
            op.integer = integer;
            this.mQueue.add(op);
            if (this.mQueue.size() == 1) {
                this.mHandler.sendEmptyMessage(1);
            }
        }
    }

    void manageDisableListLocked(int what, IBinder token, String pkg) {
        synchronized (this.mDisableRecords) {
            int N = this.mDisableRecords.size();
            DisableRecord tok = null;
            int i = 0;
            while (true) {
                if (i >= N) {
                    break;
                }
                DisableRecord t = this.mDisableRecords.get(i);
                if (t.token != token) {
                    i++;
                } else {
                    tok = t;
                    break;
                }
            }
            if (what == 0 || !token.isBinderAlive()) {
                if (tok != null) {
                    this.mDisableRecords.remove(i);
                    tok.token.unlinkToDeath(tok, 0);
                }
            } else {
                if (tok == null) {
                    tok = new DisableRecord();
                    try {
                        token.linkToDeath(tok, 0);
                        this.mDisableRecords.add(tok);
                    } catch (RemoteException e) {
                        return;
                    }
                }
                tok.what = what;
                tok.token = token;
                tok.pkg = pkg;
            }
        }
    }

    int gatherDisableActionsLocked() {
        int N = this.mDisableRecords.size();
        int net = 0;
        for (int i = 0; i < N; i++) {
            net |= this.mDisableRecords.get(i).what;
        }
        return net;
    }

    private int getRightIconIndex(String slot) {
        int N = this.mRightIconSlots.length;
        for (int i = 0; i < N; i++) {
            if (this.mRightIconSlots[i].equals(slot)) {
                return i;
            }
        }
        return -1;
    }

    private class H extends Handler {
        private H() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message m) {
            if (m.what == StatusBarService.MSG_ANIMATE) {
                StatusBarService.this.doAnimation();
                return;
            }
            if (m.what == StatusBarService.MSG_ANIMATE_REVEAL) {
                StatusBarService.this.doRevealAnimation();
                return;
            }
            synchronized (StatusBarService.this.mQueue) {
                boolean wasExpanded = StatusBarService.this.mExpanded;
                boolean expand = wasExpanded;
                boolean doExpand = false;
                boolean doDisable = false;
                int disableWhat = 0;
                int N = StatusBarService.this.mQueue.size();
                while (N > 0) {
                    PendingOp op = StatusBarService.this.mQueue.get(0);
                    boolean doOp = false;
                    boolean visible = false;
                    boolean doVisibility = false;
                    if (op.code == 4) {
                        doVisibility = true;
                        visible = op.visible;
                    } else if (op.code == 5) {
                        doExpand = true;
                        expand = op.visible;
                    } else if (op.code == 6) {
                        doExpand = true;
                        expand = !expand;
                    } else {
                        doOp = true;
                    }
                    if (StatusBarService.this.alwaysHandle(op.code)) {
                        int i = 1;
                        while (i < N) {
                            PendingOp o = StatusBarService.this.mQueue.get(i);
                            if (!StatusBarService.this.alwaysHandle(o.code) && o.key == op.key) {
                                if (o.code == 4) {
                                    visible = o.visible;
                                    doVisibility = true;
                                } else if (o.code == 5) {
                                    expand = o.visible;
                                    doExpand = true;
                                } else {
                                    op.code = o.code;
                                    op.iconData = o.iconData;
                                    op.notificationData = o.notificationData;
                                }
                                StatusBarService.this.mQueue.remove(i);
                                i--;
                                N--;
                            }
                            i++;
                        }
                    }
                    StatusBarService.this.mQueue.remove(0);
                    N--;
                    if (doOp) {
                        switch (op.code) {
                            case 1:
                            case 2:
                                StatusBarService.this.performAddUpdateIcon(op.key, op.iconData, op.notificationData);
                                break;
                            case 3:
                                StatusBarService.this.performRemoveIcon(op.key);
                                break;
                            case 7:
                                doDisable = true;
                                disableWhat = op.integer;
                                break;
                        }
                    }
                    if (doVisibility && op.code != 3) {
                        StatusBarService.this.performSetIconVisibility(op.key, visible);
                    }
                }
                if (StatusBarService.this.mQueue.size() != 0) {
                    throw new RuntimeException("Assertion failed: mQueue.size=" + StatusBarService.this.mQueue.size());
                }
                if (doExpand) {
                    if (expand) {
                        StatusBarService.this.animateExpand();
                    } else {
                        StatusBarService.this.animateCollapse();
                    }
                }
                if (doDisable) {
                    StatusBarService.this.performDisableActions(disableWhat);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean alwaysHandle(int code) {
        return code == 7;
    }

    void performAddUpdateIcon(IBinder key, IconData data, NotificationData n) throws StatusBarException {
        if (n != null) {
            StatusBarNotification notification = getNotification(key);
            NotificationData oldData = null;
            if (notification == null) {
                StatusBarNotification notification2 = new StatusBarNotification();
                notification2.key = key;
                notification2.data = n;
                synchronized (this.mNotificationData) {
                    this.mNotificationData.add(notification2);
                }
                addNotificationView(notification2);
                setAreThereNotifications();
            } else {
                oldData = notification.data;
                notification.data = n;
                updateNotificationView(notification, oldData);
            }
            if (n.tickerText != null && this.mStatusBarView.getWindowToken() != null && ((oldData == null || oldData.tickerText == null || !CharSequences.equals(oldData.tickerText, n.tickerText)) && (this.mDisabled & 2) == 0)) {
                this.mTicker.addEntry(n, StatusBarIcon.getIcon(this.mContext, data), n.tickerText);
            }
        }
        synchronized (this.mIconMap) {
            StatusBarIcon icon = this.mIconMap.get(key);
            if (icon == null) {
                LinearLayout v = n == null ? this.mStatusIcons : this.mNotificationIcons;
                StatusBarIcon icon2 = new StatusBarIcon(this.mContext, data, v);
                this.mIconMap.put(key, icon2);
                this.mIconList.add(icon2);
                if (n == null) {
                    int slotIndex = getRightIconIndex(data.slot);
                    StatusBarIcon[] rightIcons = this.mRightIcons;
                    if (rightIcons[slotIndex] == null) {
                        int pos = 0;
                        for (int i = this.mRightIcons.length - 1; i > slotIndex; i--) {
                            StatusBarIcon ic = rightIcons[i];
                            if (ic != null) {
                                pos++;
                            }
                        }
                        rightIcons[slotIndex] = icon2;
                        this.mStatusIcons.addView(icon2.view, pos);
                    } else {
                        Log.e(TAG, "duplicate icon in slot " + slotIndex + "/" + data.slot);
                        this.mIconMap.remove(key);
                        this.mIconList.remove(icon2);
                    }
                } else {
                    int iconIndex = this.mNotificationData.getIconIndex(n);
                    this.mNotificationIcons.addView(icon2.view, iconIndex);
                }
            } else if (n == null) {
                icon.update(this.mContext, data);
            } else {
                ViewGroup parent = (ViewGroup) icon.view.getParent();
                parent.removeView(icon.view);
                icon.update(this.mContext, data);
                int iconIndex2 = this.mNotificationData.getIconIndex(n);
                this.mNotificationIcons.addView(icon.view, iconIndex2);
            }
        }
    }

    void performSetIconVisibility(IBinder key, boolean visible) {
        synchronized (this.mIconMap) {
            StatusBarIcon icon = this.mIconMap.get(key);
            icon.view.setVisibility(visible ? 0 : 8);
        }
    }

    void performRemoveIcon(IBinder key) {
        synchronized (this) {
            StatusBarIcon icon = this.mIconMap.remove(key);
            this.mIconList.remove(icon);
            if (icon != null) {
                ViewGroup parent = (ViewGroup) icon.view.getParent();
                parent.removeView(icon.view);
                int slotIndex = getRightIconIndex(icon.mData.slot);
                if (slotIndex >= 0) {
                    this.mRightIcons[slotIndex] = null;
                }
            }
            StatusBarNotification notification = getNotification(key);
            if (notification != null) {
                removeNotificationView(notification);
                synchronized (this.mNotificationData) {
                    this.mNotificationData.remove(notification);
                }
                setAreThereNotifications();
            }
        }
    }

    int getIconNumberForView(View v) {
        synchronized (this.mIconMap) {
            StatusBarIcon icon = null;
            int N = this.mIconList.size();
            int i = 0;
            while (true) {
                if (i >= N) {
                    break;
                }
                StatusBarIcon ic = this.mIconList.get(i);
                if (ic.view != v) {
                    i++;
                } else {
                    icon = ic;
                    break;
                }
            }
            if (icon != null) {
                return icon.getNumber();
            }
            return -1;
        }
    }

    StatusBarNotification getNotification(IBinder key) {
        StatusBarNotification statusBarNotification;
        synchronized (this.mNotificationData) {
            statusBarNotification = this.mNotificationData.get(key);
        }
        return statusBarNotification;
    }

    View makeNotificationView(StatusBarNotification notification, ViewGroup parent) {
        View row;
        NotificationData n = notification.data;
        RemoteViews remoteViews = n.contentView;
        if (remoteViews == null) {
            return null;
        }
        LayoutInflater inflater = (LayoutInflater) this.mContext.getSystemService("layout_inflater");
        if (notification.data.ongoingEvent) {
            row = inflater.inflate(R.layout.chooser_dialog_item, parent, false);
        } else {
            row = inflater.inflate(R.layout.chooser_az_label_row, parent, false);
        }
        ViewGroup content = (ViewGroup) row.findViewById(R.id.content);
        content.setDescendantFocusability(393216);
        content.setOnFocusChangeListener(this.mFocusChangeListener);
        PendingIntent contentIntent = n.contentIntent;
        if (contentIntent != null) {
            content.setOnClickListener(new Launcher(contentIntent, n.pkg, n.id));
        }
        View child = null;
        Exception exception = null;
        try {
            child = remoteViews.apply(this.mContext, content);
        } catch (RuntimeException e) {
            exception = e;
        }
        if (child == null) {
            Log.e(TAG, "couldn't inflate view for package " + n.pkg, exception);
            return null;
        }
        content.addView(child);
        row.setDrawingCacheEnabled(true);
        notification.view = row;
        notification.contentView = child;
        return row;
    }

    void addNotificationView(StatusBarNotification notification) {
        if (notification.view != null) {
            throw new RuntimeException("Assertion failed: notification.view=" + notification.view);
        }
        LinearLayout parent = notification.data.ongoingEvent ? this.mOngoingItems : this.mLatestItems;
        View child = makeNotificationView(notification, parent);
        if (child != null) {
            int index = this.mNotificationData.getExpandedIndex(notification);
            parent.addView(child, index);
        }
    }

    void updateNotificationView(StatusBarNotification notification, NotificationData oldData) {
        NotificationData n = notification.data;
        if (oldData != null && n != null && n.contentView != null && oldData.contentView != null && n.contentView.getPackage() != null && oldData.contentView.getPackage() != null && oldData.contentView.getPackage().equals(n.contentView.getPackage()) && oldData.contentView.getLayoutId() == n.contentView.getLayoutId()) {
            this.mNotificationData.update(notification);
            try {
                n.contentView.reapply(this.mContext, notification.contentView);
                ViewGroup content = (ViewGroup) notification.view.findViewById(R.id.content);
                PendingIntent contentIntent = n.contentIntent;
                if (contentIntent != null) {
                    content.setOnClickListener(new Launcher(contentIntent, n.pkg, n.id));
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "couldn't reapply views for package " + n.contentView.getPackage(), e);
                removeNotificationView(notification);
            }
        } else {
            this.mNotificationData.update(notification);
            removeNotificationView(notification);
            addNotificationView(notification);
        }
        setAreThereNotifications();
    }

    void removeNotificationView(StatusBarNotification notification) {
        View v = notification.view;
        if (v != null) {
            ViewGroup parent = (ViewGroup) v.getParent();
            parent.removeView(v);
            notification.view = null;
        }
    }

    private void setAreThereNotifications() {
        this.mClearButton.setEnabled(this.mNotificationData.hasClearableItems());
    }

    private void makeExpandedVisible() {
        if (!this.mExpandedVisible) {
            this.mExpandedVisible = true;
            panelSlightlyVisible(true);
            updateExpandedViewPos(EXPANDED_LEAVE_ALONE);
            this.mExpandedDialog.show();
            this.mExpandedView.requestFocus(2);
            this.mTrackingView.setVisibility(0);
            if (!this.mTicking) {
                setDateViewVisibility(true, R.anim.fade_in);
            }
        }
    }

    void animateExpand() {
        if ((this.mDisabled & 1) == 0 && !this.mExpanded) {
            prepareTracking(0);
            performFling(0, 2000.0f, true);
        }
    }

    void animateCollapse() {
        if (this.mExpandedVisible) {
            prepareTracking(this.mDisplay.getHeight() - 1);
            performFling(this.mDisplay.getHeight() - 1, -2000.0f, true);
        }
    }

    void performExpand() {
        if ((this.mDisabled & 1) == 0 && !this.mExpanded) {
            this.mExpanded = true;
            makeExpandedVisible();
            updateExpandedViewPos(EXPANDED_FULL_OPEN);
        }
    }

    void performCollapse() {
        if (this.mExpandedVisible) {
            this.mExpandedVisible = false;
            panelSlightlyVisible(false);
            this.mExpandedDialog.hide();
            this.mTrackingView.setVisibility(8);
            if ((this.mDisabled & 2) == 0) {
                setNotificationIconVisibility(true, R.anim.fade_in);
            }
            setDateViewVisibility(false, R.anim.fade_out);
            if (this.mExpanded) {
                this.mExpanded = false;
            }
        }
    }

    void doAnimation() {
        if (this.mAnimating) {
            incrementAnim();
            if (this.mAnimY >= this.mDisplay.getHeight() - 1) {
                this.mAnimating = false;
                updateExpandedViewPos(EXPANDED_FULL_OPEN);
                performExpand();
            } else if (this.mAnimY < this.mStatusBarView.getHeight()) {
                this.mAnimating = false;
                performCollapse();
            } else {
                updateExpandedViewPos((int) this.mAnimY);
                this.mCurAnimationTime += 16;
                this.mHandler.sendMessageAtTime(this.mHandler.obtainMessage(MSG_ANIMATE), this.mCurAnimationTime);
            }
        }
    }

    void stopTracking() {
        this.mTracking = false;
        this.mVelocityTracker.recycle();
        this.mVelocityTracker = null;
    }

    void incrementAnim() {
        long now = SystemClock.uptimeMillis();
        float t = (now - this.mAnimLastTime) / 1000.0f;
        float y = this.mAnimY;
        float v = this.mAnimVel;
        float a = this.mAnimAccel;
        this.mAnimY = (v * t) + y + (0.5f * a * t * t);
        this.mAnimVel = (a * t) + v;
        this.mAnimLastTime = now;
    }

    void doRevealAnimation() {
        int h = this.mCloseView.getHeight() + this.mStatusBarView.getHeight();
        if (this.mAnimatingReveal && this.mAnimating && this.mAnimY < h) {
            incrementAnim();
            if (this.mAnimY >= h) {
                this.mAnimY = h;
                updateExpandedViewPos((int) this.mAnimY);
            } else {
                updateExpandedViewPos((int) this.mAnimY);
                this.mCurAnimationTime += 16;
                this.mHandler.sendMessageAtTime(this.mHandler.obtainMessage(MSG_ANIMATE_REVEAL), this.mCurAnimationTime);
            }
        }
    }

    void prepareTracking(int y) {
        this.mTracking = true;
        this.mVelocityTracker = VelocityTracker.obtain();
        boolean opening = !this.mExpanded;
        if (!this.mExpanded) {
            this.mAnimAccel = 2000.0f;
            this.mAnimVel = 200.0f;
            this.mAnimY = this.mStatusBarView.getHeight();
            updateExpandedViewPos((int) this.mAnimY);
            this.mAnimating = true;
            this.mAnimatingReveal = true;
            this.mHandler.removeMessages(MSG_ANIMATE);
            this.mHandler.removeMessages(MSG_ANIMATE_REVEAL);
            long now = SystemClock.uptimeMillis();
            this.mAnimLastTime = now;
            this.mCurAnimationTime = 16 + now;
            this.mAnimating = true;
            this.mHandler.sendMessageAtTime(this.mHandler.obtainMessage(MSG_ANIMATE_REVEAL), this.mCurAnimationTime);
        } else if (this.mAnimating) {
            this.mAnimating = false;
            this.mHandler.removeMessages(MSG_ANIMATE);
        }
        if (opening) {
            makeExpandedVisible();
        } else {
            updateExpandedViewPos(this.mViewDelta + y);
        }
    }

    void performFling(int y, float vel, boolean always) {
        this.mAnimatingReveal = false;
        this.mDisplayHeight = this.mDisplay.getHeight();
        this.mAnimY = y;
        this.mAnimVel = vel;
        if (this.mExpanded) {
            if (!always && (vel > 200.0f || (y > this.mDisplayHeight - 25.0f && vel > -200.0f))) {
                this.mAnimAccel = 2000.0f;
                if (vel < 0.0f) {
                    this.mAnimVel = 0.0f;
                }
            } else {
                this.mAnimAccel = -2000.0f;
                if (vel > 0.0f) {
                    this.mAnimVel = 0.0f;
                }
            }
        } else if (always || vel > 200.0f || (y > this.mDisplayHeight / 2.0f && vel > -200.0f)) {
            this.mAnimAccel = 2000.0f;
            if (vel < 0.0f) {
                this.mAnimVel = 0.0f;
            }
        } else {
            this.mAnimAccel = -2000.0f;
            if (vel > 0.0f) {
                this.mAnimVel = 0.0f;
            }
        }
        long now = SystemClock.uptimeMillis();
        this.mAnimLastTime = now;
        this.mCurAnimationTime = 16 + now;
        this.mAnimating = true;
        this.mHandler.removeMessages(MSG_ANIMATE);
        this.mHandler.removeMessages(MSG_ANIMATE_REVEAL);
        this.mHandler.sendMessageAtTime(this.mHandler.obtainMessage(MSG_ANIMATE), this.mCurAnimationTime);
        stopTracking();
    }

    boolean interceptTouchEvent(MotionEvent event) {
        if ((this.mDisabled & 1) != 0) {
            return true;
        }
        int statusBarSize = this.mStatusBarView.getHeight();
        int hitSize = statusBarSize * 2;
        if (event.getAction() == 0) {
            int y = (int) event.getRawY();
            if (!this.mExpanded) {
                this.mViewDelta = statusBarSize - y;
            } else {
                this.mTrackingView.getLocationOnScreen(this.mAbsPos);
                this.mViewDelta = (this.mAbsPos[1] + this.mTrackingView.getHeight()) - y;
            }
            if ((!this.mExpanded && y < hitSize) || (this.mExpanded && y > this.mDisplay.getHeight() - hitSize)) {
                prepareTracking(y);
                this.mVelocityTracker.addMovement(event);
            }
        } else if (this.mTracking) {
            this.mVelocityTracker.addMovement(event);
            int minY = statusBarSize + this.mCloseView.getHeight();
            if (event.getAction() == 2) {
                int y2 = (int) event.getRawY();
                if (!this.mAnimatingReveal || y2 >= minY) {
                    this.mAnimatingReveal = false;
                    updateExpandedViewPos(this.mViewDelta + y2);
                }
            } else if (event.getAction() == 1) {
                this.mVelocityTracker.computeCurrentVelocity(MSG_ANIMATE);
                float yVel = this.mVelocityTracker.getYVelocity();
                boolean negative = yVel < 0.0f;
                float xVel = this.mVelocityTracker.getXVelocity();
                if (xVel < 0.0f) {
                    xVel = -xVel;
                }
                if (xVel > 150.0f) {
                    xVel = 150.0f;
                }
                float vel = (float) Math.hypot(yVel, xVel);
                if (negative) {
                    vel = -vel;
                }
                performFling((int) event.getRawY(), vel, false);
            }
        }
        return false;
    }

    private class Launcher implements View.OnClickListener {
        private int mId;
        private PendingIntent mIntent;
        private String mPkg;

        Launcher(PendingIntent intent, String pkg, int id) {
            this.mIntent = intent;
            this.mPkg = pkg;
            this.mId = id;
        }

        @Override // android.view.View.OnClickListener
        public void onClick(View v) {
            try {
                ActivityManagerNative.getDefault().resumeAppSwitches();
            } catch (RemoteException e) {
            }
            try {
                this.mIntent.send();
                StatusBarService.this.mNotificationCallbacks.onNotificationClick(this.mPkg, this.mId);
            } catch (PendingIntent.CanceledException e2) {
                Log.w(StatusBarService.TAG, "Sending contentIntent failed: " + e2);
            }
            StatusBarService.this.deactivate();
        }
    }

    private class MyTicker extends Ticker {
        MyTicker(Context context, StatusBarView sb) {
            super(context, sb);
        }

        @Override // com.android.server.status.Ticker
        void tickerStarting(int segmentType) {
            StatusBarService.this.mTicking = true;
            StatusBarService.this.mIcons.setVisibility(8);
            StatusBarService.this.mTickerView.setVisibility(0);
            if (segmentType == 0) {
                StatusBarService.this.mTickerView.startAnimation(StatusBarService.this.loadAnim(R.anim.btn_radio_to_on_mtrl_dot_group_animation, null));
                StatusBarService.this.mIcons.startAnimation(StatusBarService.this.loadAnim(R.anim.btn_radio_to_on_mtrl_ring_outer_animation, null));
            } else {
                StatusBarService.this.mTickerView.startAnimation(StatusBarService.this.loadAnim(R.anim.dialog_exit, null));
                StatusBarService.this.mIcons.startAnimation(StatusBarService.this.loadAnim(R.anim.fast_fade_out, null));
            }
            if (StatusBarService.this.mExpandedVisible) {
                StatusBarService.this.setDateViewVisibility(false, R.anim.btn_radio_to_on_mtrl_ring_outer_animation);
            }
        }

        @Override // com.android.server.status.Ticker
        void tickerDone(int segmentType) {
            StatusBarService.this.mIcons.setVisibility(0);
            StatusBarService.this.mTickerView.setVisibility(8);
            if (segmentType == 0) {
                StatusBarService.this.mIcons.startAnimation(StatusBarService.this.loadAnim(R.anim.btn_radio_to_off_mtrl_ring_outer_animation, null));
                StatusBarService.this.mTickerView.startAnimation(StatusBarService.this.loadAnim(R.anim.btn_radio_to_off_mtrl_ring_outer_path_animation, StatusBarService.this.mTickingDoneListener));
            } else {
                StatusBarService.this.mIcons.startAnimation(StatusBarService.this.loadAnim(R.anim.dialog_exit, null));
                StatusBarService.this.mTickerView.startAnimation(StatusBarService.this.loadAnim(R.anim.fast_fade_out, StatusBarService.this.mTickingDoneListener));
            }
            if (StatusBarService.this.mExpandedVisible) {
                StatusBarService.this.setDateViewVisibility(true, R.anim.btn_radio_to_off_mtrl_ring_outer_animation);
            }
        }

        @Override // com.android.server.status.Ticker
        void tickerHalting() {
            StatusBarService.this.mIcons.setVisibility(0);
            StatusBarService.this.mTickerView.setVisibility(8);
            StatusBarService.this.mIcons.startAnimation(StatusBarService.this.loadAnim(R.anim.fade_in, null));
            StatusBarService.this.mTickerView.startAnimation(StatusBarService.this.loadAnim(R.anim.fade_out, StatusBarService.this.mTickingDoneListener));
            if (StatusBarService.this.mExpandedVisible) {
                StatusBarService.this.setDateViewVisibility(true, R.anim.fade_in);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public Animation loadAnim(int id, Animation.AnimationListener listener) {
        Animation anim = AnimationUtils.loadAnimation(this.mContext, id);
        if (listener != null) {
            anim.setAnimationListener(listener);
        }
        return anim;
    }

    public String viewInfo(View v) {
        return "(" + v.getLeft() + "," + v.getTop() + ")(" + v.getRight() + "," + v.getBottom() + " " + v.getWidth() + "x" + v.getHeight() + ")";
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump StatusBar from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        synchronized (this.mQueue) {
            pw.println("Current Status Bar state:");
            pw.println("  mExpanded=" + this.mExpanded + ", mExpandedVisible=" + this.mExpandedVisible);
            pw.println("  mTicking=" + this.mTicking);
            pw.println("  mTracking=" + this.mTracking);
            pw.println("  mAnimating=" + this.mAnimating + ", mAnimY=" + this.mAnimY + ", mAnimVel=" + this.mAnimVel + ", mAnimAccel=" + this.mAnimAccel);
            pw.println("  mCurAnimationTime=" + this.mCurAnimationTime + " mAnimLastTime=" + this.mAnimLastTime);
            pw.println("  mDisplayHeight=" + this.mDisplayHeight + " mAnimatingReveal=" + this.mAnimatingReveal + " mViewDelta=" + this.mViewDelta);
            pw.println("  mDisplayHeight=" + this.mDisplayHeight);
            int N = this.mQueue.size();
            pw.println("  mQueue.size=" + N);
            for (int i = 0; i < N; i++) {
                PendingOp op = this.mQueue.get(i);
                pw.println("    [" + i + "] key=" + op.key + " code=" + op.code + " visible=" + op.visible);
                pw.println("           iconData=" + op.iconData);
                pw.println("           notificationData=" + op.notificationData);
            }
            pw.println("  mExpandedParams: " + this.mExpandedParams);
            pw.println("  mExpandedView: " + viewInfo(this.mExpandedView));
            pw.println("  mExpandedDialog: " + this.mExpandedDialog);
            pw.println("  mTrackingParams: " + this.mTrackingParams);
            pw.println("  mTrackingView: " + viewInfo(this.mTrackingView));
            pw.println("  mOngoingItems: " + viewInfo(this.mOngoingItems));
            pw.println("  mLatestItems: " + viewInfo(this.mLatestItems));
            pw.println("  mCloseView: " + viewInfo(this.mCloseView));
            pw.println("  mTickerView: " + viewInfo(this.mTickerView));
            pw.println("  mScrollView: " + viewInfo(this.mScrollView) + " scroll " + this.mScrollView.getScrollX() + "," + this.mScrollView.getScrollY());
            pw.println("mNotificationLinearLayout: " + viewInfo(this.mNotificationLinearLayout));
        }
        synchronized (this.mIconMap) {
            pw.println("  mIconMap.size=" + this.mIconMap.size());
            Set<IBinder> keys = this.mIconMap.keySet();
            int i2 = 0;
            for (IBinder key : keys) {
                StatusBarIcon icon = this.mIconMap.get(key);
                pw.println("    [" + i2 + "] key=" + key);
                pw.println("           data=" + icon.mData);
                i2++;
            }
        }
        synchronized (this.mNotificationData) {
            int N2 = this.mNotificationData.ongoingCount();
            pw.println("  ongoingCount.size=" + N2);
            for (int i3 = 0; i3 < N2; i3++) {
                StatusBarNotification n = this.mNotificationData.getOngoing(i3);
                pw.println("    [" + i3 + "] key=" + n.key + " view=" + n.view);
                pw.println("           data=" + n.data);
            }
            int N3 = this.mNotificationData.latestCount();
            pw.println("  ongoingCount.size=" + N3);
            for (int i4 = 0; i4 < N3; i4++) {
                StatusBarNotification n2 = this.mNotificationData.getLatest(i4);
                pw.println("    [" + i4 + "] key=" + n2.key + " view=" + n2.view);
                pw.println("           data=" + n2.data);
            }
        }
        synchronized (this.mDisableRecords) {
            int N4 = this.mDisableRecords.size();
            pw.println("  mDisableRecords.size=" + N4 + " mDisabled=0x" + Integer.toHexString(this.mDisabled));
            for (int i5 = 0; i5 < N4; i5++) {
                DisableRecord tok = this.mDisableRecords.get(i5);
                pw.println("    [" + i5 + "] what=0x" + Integer.toHexString(tok.what) + " pkg=" + tok.pkg + " token=" + tok.token);
            }
        }
    }

    void onBarViewAttached() {
        int pixelFormat = -3;
        Drawable bg = this.mTrackingView.getBackground();
        if (bg != null) {
            pixelFormat = bg.getOpacity();
        }
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, 2008, 131840, pixelFormat);
        lp.gravity = 55;
        lp.setTitle("TrackingView");
        this.mTrackingParams = lp;
        WindowManagerImpl.getDefault().addView(this.mTrackingView, lp);
    }

    void onTrackingViewAttached() {
        WindowManager.LayoutParams lp = this.mExpandedDialog.getWindow().getAttributes();
        lp.width = -1;
        lp.height = -2;
        lp.x = 0;
        lp.y = 0;
        lp.type = 2008;
        lp.flags = 135968;
        lp.format = -3;
        lp.gravity = 55;
        lp.setTitle("StatusBarExpanded");
        this.mExpandedDialog.getWindow().setAttributes(lp);
        this.mExpandedDialog.getWindow().setFormat(-3);
        this.mExpandedParams = lp;
        this.mExpandedDialog.getWindow().requestFeature(1);
        this.mExpandedDialog.setContentView(this.mExpandedView, new ViewGroup.LayoutParams(-1, -2));
        this.mExpandedDialog.show();
        this.mExpandedDialog.hide();
        FrameLayout hack = (FrameLayout) this.mExpandedView.getParent();
        hack.setForeground(null);
    }

    void setDateViewVisibility(boolean visible, int anim) {
        this.mDateView.setUpdates(visible);
        this.mDateView.setVisibility(visible ? 0 : 4);
        this.mDateView.startAnimation(loadAnim(anim, null));
    }

    void setNotificationIconVisibility(boolean visible, int anim) {
        int old = this.mNotificationIcons.getVisibility();
        int v = visible ? 0 : 4;
        if (old != v) {
            this.mNotificationIcons.setVisibility(v);
            this.mNotificationIcons.startAnimation(loadAnim(anim, null));
        }
    }

    void updateExpandedViewPos(int expandedPosition) {
        int pos;
        int pos2;
        if (this.mExpandedVisible) {
            int disph = this.mDisplay.getHeight();
            if (expandedPosition == EXPANDED_FULL_OPEN) {
                pos2 = 0;
            } else if (expandedPosition == EXPANDED_LEAVE_ALONE) {
                pos2 = this.mTrackingPosition;
            } else {
                if (expandedPosition <= disph) {
                    pos = expandedPosition;
                } else {
                    pos = disph;
                }
                pos2 = pos - (disph - 0);
            }
            this.mTrackingParams.y = pos2;
            this.mTrackingPosition = pos2;
            this.mTrackingParams.height = disph - 0;
            WindowManagerImpl.getDefault().updateViewLayout(this.mTrackingView, this.mTrackingParams);
            this.mCloseView.getLocationInWindow(this.mCloseLocation);
            if (this.mExpandedParams != null) {
                this.mExpandedParams.y = ((this.mTrackingView.getHeight() + pos2) - (this.mTrackingParams.height - this.mCloseLocation[1])) - this.mExpandedView.getHeight();
                if (this.mExpandedParams.y > 0) {
                    this.mExpandedParams.y = 0;
                }
                int min = this.mTrackingPosition;
                if (this.mExpandedParams.y < min) {
                    this.mExpandedParams.y = min;
                }
                panelSlightlyVisible(this.mTrackingPosition + this.mTrackingView.getHeight() > 0);
                this.mExpandedDialog.getWindow().setAttributes(this.mExpandedParams);
            }
        }
    }

    void updateAvailableHeight() {
        if (this.mExpandedView != null) {
            int disph = this.mDisplay.getHeight();
            int max = disph - this.mCloseView.getHeight();
            this.mExpandedView.setMaxHeight(max);
        }
    }

    void panelSlightlyVisible(boolean visible) {
        if (this.mPanelSlightlyVisible != visible) {
            this.mPanelSlightlyVisible = visible;
            if (visible) {
                this.mNotificationCallbacks.onPanelRevealed();
            }
        }
    }

    void performDisableActions(int net) {
        int old = this.mDisabled;
        int diff = net ^ old;
        this.mDisabled = net;
        if ((diff & 1) != 0 && (net & 1) != 0) {
            performCollapse();
        }
        if ((diff & 2) != 0) {
            if ((net & 2) != 0) {
                Log.d(TAG, "DISABLE_NOTIFICATION_ICONS: yes");
                if (this.mTicking) {
                    this.mNotificationIcons.setVisibility(4);
                    this.mTicker.halt();
                    return;
                } else {
                    setNotificationIconVisibility(false, R.anim.fade_out);
                    return;
                }
            }
            Log.d(TAG, "DISABLE_NOTIFICATION_ICONS: no");
            if (!this.mExpandedVisible) {
                setNotificationIconVisibility(true, R.anim.fade_in);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toggleSilentMode() {
        if (this.mAudioManager == null) {
            this.mAudioManager = (AudioManager) this.mContext.getSystemService("audio");
        }
        try {
            int ringerMode = this.mAudioManager.getRingerMode() - 1;
            if (ringerMode < 0) {
                ringerMode = 2;
            }
            this.mAudioManager.setRingerMode(ringerMode);
        } catch (Exception e) {
            Log.e(TAG, "Exception in toggleSilentMode", e);
        }
        updateVolumeButton();
    }

    public void updateVolumeButton() {
        if (this.mAudioManager == null) {
            this.mAudioManager = (AudioManager) this.mContext.getSystemService("audio");
        }
        try {
            int ringerMode = this.mAudioManager.getRingerMode();
            int drawableId = R.drawable.clock_dial;
            switch (ringerMode) {
                case 0:
                    drawableId = R.drawable.clock_dial;
                    break;
                case 1:
                    drawableId = R.drawable.chooser_group_background;
                    break;
                case 2:
                    drawableId = R.drawable.cling_bg;
                    break;
            }
            Resources resources = this.mContext.getResources();
            Drawable drawable = resources.getDrawable(drawableId);
            drawable.setBounds(0, 0, drawable.getIntrinsicWidth(), drawable.getIntrinsicHeight());
            this.mVolumes.setCompoundDrawables(null, drawable, null, null);
        } catch (Exception e) {
            Log.e(TAG, "Exception in updateVolumeButton", e);
        }
    }

    void updateResources() {
        Log.d(TAG, "updateResources");
    }

    void postStartTracing() {
        this.mHandler.postDelayed(this.mStartTracing, 3000L);
    }

    void vibrate() {
        Vibrator vib = (Vibrator) this.mContext.getSystemService("vibrator");
        vib.vibrate(250L);
    }

    class UninstallReceiver extends BroadcastReceiver {
        public UninstallReceiver() {
            IntentFilter filter = new IntentFilter();
            filter.addAction("android.intent.action.PACKAGE_REMOVED");
            filter.addAction("android.intent.action.PACKAGE_RESTARTED");
            filter.addDataScheme("package");
            StatusBarService.this.mContext.registerReceiver(this, filter);
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            ArrayList<StatusBarNotification> list = null;
            synchronized (StatusBarService.this) {
                Uri data = intent.getData();
                if (data != null) {
                    String pkg = data.getSchemeSpecificPart();
                    list = StatusBarService.this.mNotificationData.notificationsForPackage(pkg);
                }
            }
            if (list != null) {
                int N = list.size();
                for (int i = 0; i < N; i++) {
                    StatusBarService.this.removeIcon(list.get(i).key);
                }
            }
        }
    }
}
