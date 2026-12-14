package com.android.internal.policy.impl;

import android.R;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import android.util.AndroidRuntimeException;
import android.util.EventLog;
import android.util.Log;
import android.util.SparseArray;
import android.view.GestureDetector;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewManager;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import com.android.internal.view.menu.ContextMenuBuilder;
import com.android.internal.view.menu.MenuBuilder;
import com.android.internal.view.menu.MenuDialogHelper;
import com.android.internal.view.menu.SubMenuBuilder;

/* loaded from: classes.dex */
public class PhoneWindow extends Window implements MenuBuilder.Callback {
    private static final String FOCUSED_ID_TAG = "android:focusedViewId";
    static final int MSG_CALL_LONG_PRESS = 3;
    static final int MSG_CALL_LONG_PRESS_COMPLETE = 4;
    static final int MSG_CAMERA_LONG_PRESS = 5;
    static final int MSG_CAMERA_LONG_PRESS_COMPLETE = 6;
    static final int MSG_MENU_LONG_PRESS = 1;
    static final int MSG_MENU_LONG_PRESS_COMPLETE = 2;
    static final int MSG_SEARCH_LONG_PRESS = 7;
    static final int MSG_SEARCH_LONG_PRESS_COMPLETE = 8;
    private static final String PANELS_TAG = "android:Panels";
    private static final boolean SWEEP_OPEN_MENU = false;
    private static final String TAG = "PhoneWindow";
    private static final String VIEWS_TAG = "android:views";
    private Drawable mBackgroundDrawable;
    private int mBackgroundResource;
    private ProgressBar mCircularProgressBar;
    private ViewGroup mContentParent;
    private ContextMenuBuilder mContextMenu;
    ContextMenuCallback mContextMenuCallback;
    private MenuDialogHelper mContextMenuHelper;
    private DecorView mDecor;
    private DrawableFeatureState[] mDrawables;
    private int mFrameResource;
    private GestureDetector mGestureDetector;
    private ProgressBar mHorizontalProgressBar;
    private boolean mIsFloating;
    private boolean mKeycodeCallTimeoutActive;
    private boolean mKeycodeCameraTimeoutActive;
    private final Handler mKeycodeMenuTimeoutHandler;
    private KeyguardManager mKeyguardManager;
    private LayoutInflater mLayoutInflater;
    private ImageView mLeftIconView;
    private int mPanelChordingKey;
    private PanelFeatureState[] mPanels;
    private PanelFeatureState mPreparedPanel;
    private ImageView mRightIconView;
    private boolean mSearchKeyDownReceived;
    private TelephonyManager mTelephonyManager;
    private int mTextColor;
    private CharSequence mTitle;
    private int mTitleColor;
    private TextView mTitleView;
    private int mVolumeControlStreamType;
    private long mVolumeKeyUpTime;

    public PhoneWindow(Context context) {
        super(context);
        this.mContextMenuCallback = new ContextMenuCallback(MSG_CAMERA_LONG_PRESS_COMPLETE);
        this.mBackgroundResource = 0;
        this.mFrameResource = 0;
        this.mTextColor = 0;
        this.mTitle = null;
        this.mTitleColor = 0;
        this.mVolumeControlStreamType = Integer.MIN_VALUE;
        this.mKeyguardManager = null;
        this.mTelephonyManager = null;
        this.mKeycodeCallTimeoutActive = SWEEP_OPEN_MENU;
        this.mKeycodeCameraTimeoutActive = SWEEP_OPEN_MENU;
        this.mKeycodeMenuTimeoutHandler = new Handler() { // from class: com.android.internal.policy.impl.PhoneWindow.1
            @Override // android.os.Handler
            public void handleMessage(Message msg) {
                switch (msg.what) {
                    case PhoneWindow.MSG_MENU_LONG_PRESS /* 1 */:
                        if (PhoneWindow.this.mPanelChordingKey != 0) {
                            PhoneWindow.this.mKeycodeMenuTimeoutHandler.sendEmptyMessage(PhoneWindow.MSG_MENU_LONG_PRESS_COMPLETE);
                            break;
                        }
                        break;
                    case PhoneWindow.MSG_MENU_LONG_PRESS_COMPLETE /* 2 */:
                        if (PhoneWindow.this.mPanelChordingKey != 0) {
                            PhoneWindow.this.mPanelChordingKey = 0;
                            PhoneWindow.this.mDecor.performHapticFeedback(0);
                            InputMethodManager imm = (InputMethodManager) PhoneWindow.this.getContext().getSystemService("input_method");
                            if (imm != null) {
                                imm.toggleSoftInput(PhoneWindow.MSG_MENU_LONG_PRESS_COMPLETE, 0);
                                break;
                            }
                        }
                        break;
                    case PhoneWindow.MSG_CALL_LONG_PRESS /* 3 */:
                        if (PhoneWindow.this.mKeycodeCallTimeoutActive) {
                            PhoneWindow.this.mKeycodeMenuTimeoutHandler.sendEmptyMessage(PhoneWindow.MSG_CALL_LONG_PRESS_COMPLETE);
                            break;
                        }
                        break;
                    case PhoneWindow.MSG_CALL_LONG_PRESS_COMPLETE /* 4 */:
                        if (PhoneWindow.this.mKeycodeCallTimeoutActive) {
                            PhoneWindow.this.mKeycodeCallTimeoutActive = PhoneWindow.SWEEP_OPEN_MENU;
                            PhoneWindow.this.mDecor.performHapticFeedback(0);
                            Intent intent = new Intent("android.intent.action.VOICE_COMMAND");
                            intent.setFlags(268435456);
                            try {
                                PhoneWindow.this.sendCloseSystemWindows();
                                PhoneWindow.this.getContext().startActivity(intent);
                                break;
                            } catch (ActivityNotFoundException e) {
                                PhoneWindow.this.startCallActivity();
                                return;
                            }
                        }
                        break;
                    case PhoneWindow.MSG_CAMERA_LONG_PRESS /* 5 */:
                        if (PhoneWindow.this.mKeycodeCameraTimeoutActive) {
                            Message newMessage = Message.obtain(msg);
                            newMessage.what = PhoneWindow.MSG_CAMERA_LONG_PRESS_COMPLETE;
                            PhoneWindow.this.mKeycodeMenuTimeoutHandler.sendMessage(newMessage);
                            break;
                        }
                        break;
                    case PhoneWindow.MSG_CAMERA_LONG_PRESS_COMPLETE /* 6 */:
                        if (PhoneWindow.this.mKeycodeCameraTimeoutActive) {
                            PhoneWindow.this.mKeycodeCameraTimeoutActive = PhoneWindow.SWEEP_OPEN_MENU;
                            PhoneWindow.this.mDecor.performHapticFeedback(0);
                            PhoneWindow.this.sendCloseSystemWindows();
                            Intent intent2 = new Intent("android.intent.action.CAMERA_BUTTON", (Uri) null);
                            intent2.putExtra("android.intent.extra.KEY_EVENT", (KeyEvent) msg.obj);
                            PhoneWindow.this.getContext().sendOrderedBroadcast(intent2, null);
                            break;
                        }
                        break;
                    case PhoneWindow.MSG_SEARCH_LONG_PRESS /* 7 */:
                        if (PhoneWindow.this.mSearchKeyDownReceived) {
                            Message newMessage2 = Message.obtain(msg);
                            newMessage2.what = PhoneWindow.MSG_SEARCH_LONG_PRESS_COMPLETE;
                            PhoneWindow.this.mKeycodeMenuTimeoutHandler.sendMessage(newMessage2);
                            break;
                        }
                        break;
                    case PhoneWindow.MSG_SEARCH_LONG_PRESS_COMPLETE /* 8 */:
                        if (PhoneWindow.this.getKeyguardManager().inKeyguardRestrictedInputMode() || !PhoneWindow.this.mSearchKeyDownReceived) {
                            PhoneWindow.this.mSearchKeyDownReceived = PhoneWindow.SWEEP_OPEN_MENU;
                            break;
                        } else {
                            PhoneWindow.this.mDecor.performHapticFeedback(0);
                            Intent intent3 = new Intent("android.intent.action.SEARCH_LONG_PRESS");
                            intent3.setFlags(268435456);
                            try {
                                PhoneWindow.this.sendCloseSystemWindows();
                                PhoneWindow.this.getContext().startActivity(intent3);
                                PhoneWindow.this.mSearchKeyDownReceived = PhoneWindow.SWEEP_OPEN_MENU;
                                break;
                            } catch (ActivityNotFoundException e2) {
                                return;
                            }
                        }
                        break;
                }
            }
        };
        this.mLayoutInflater = LayoutInflater.from(context);
        this.mGestureDetector = new GestureDetector(context, new SystemGestureListener(context));
    }

    @Override // android.view.Window
    public final void setContainer(Window container) {
        super.setContainer(container);
    }

    @Override // android.view.Window
    public boolean requestFeature(int featureId) {
        if (this.mContentParent != null) {
            throw new AndroidRuntimeException("requestFeature() must be called before adding content");
        }
        int features = getFeatures();
        if (features != 65 && featureId == MSG_SEARCH_LONG_PRESS) {
            throw new AndroidRuntimeException("You cannot combine custom titles with other title features");
        }
        if ((features & 128) != 0 && featureId != MSG_SEARCH_LONG_PRESS) {
            throw new AndroidRuntimeException("You cannot combine custom titles with other title features");
        }
        return super.requestFeature(featureId);
    }

    @Override // android.view.Window
    public void setContentView(int layoutResID) {
        if (this.mContentParent == null) {
            installDecor();
        } else {
            this.mContentParent.removeAllViews();
        }
        this.mLayoutInflater.inflate(layoutResID, this.mContentParent);
        Window.Callback cb = getCallback();
        if (cb != null) {
            cb.onContentChanged();
        }
    }

    @Override // android.view.Window
    public void setContentView(View view) {
        setContentView(view, new ViewGroup.LayoutParams(-1, -1));
    }

    @Override // android.view.Window
    public void setContentView(View view, ViewGroup.LayoutParams params) {
        if (this.mContentParent == null) {
            installDecor();
        } else {
            this.mContentParent.removeAllViews();
        }
        this.mContentParent.addView(view, params);
        Window.Callback cb = getCallback();
        if (cb != null) {
            cb.onContentChanged();
        }
    }

    @Override // android.view.Window
    public void addContentView(View view, ViewGroup.LayoutParams params) {
        if (this.mContentParent == null) {
            installDecor();
        }
        this.mContentParent.addView(view, params);
        Window.Callback cb = getCallback();
        if (cb != null) {
            cb.onContentChanged();
        }
    }

    @Override // android.view.Window
    public View getCurrentFocus() {
        if (this.mDecor != null) {
            return this.mDecor.findFocus();
        }
        return null;
    }

    @Override // android.view.Window
    public boolean isFloating() {
        return this.mIsFloating;
    }

    @Override // android.view.Window
    public LayoutInflater getLayoutInflater() {
        return this.mLayoutInflater;
    }

    @Override // android.view.Window
    public void setTitle(CharSequence title) {
        if (this.mTitleView != null) {
            this.mTitleView.setText(title);
        }
        this.mTitle = title;
    }

    @Override // android.view.Window
    public void setTitleColor(int textColor) {
        if (this.mTitleView != null) {
            this.mTitleView.setTextColor(textColor);
        }
        this.mTitleColor = textColor;
    }

    public final boolean preparePanel(PanelFeatureState st, KeyEvent event) {
        if (st.isPrepared) {
            return true;
        }
        if (this.mPreparedPanel != null && this.mPreparedPanel != st) {
            closePanel(this.mPreparedPanel, SWEEP_OPEN_MENU);
        }
        Window.Callback cb = getCallback();
        if (cb != null) {
            st.createdPanelView = cb.onCreatePanelView(st.featureId);
        }
        if (st.createdPanelView == null) {
            if (st.menu == null) {
                if (!initializePanelMenu(st) || st.menu == null) {
                    return SWEEP_OPEN_MENU;
                }
                if (cb == null || !cb.onCreatePanelMenu(st.featureId, st.menu)) {
                    st.menu = null;
                    return SWEEP_OPEN_MENU;
                }
            }
            if (!cb.onPreparePanel(st.featureId, st.createdPanelView, st.menu)) {
                return SWEEP_OPEN_MENU;
            }
            KeyCharacterMap kmap = KeyCharacterMap.load(event != null ? event.getDeviceId() : 0);
            st.qwertyMode = kmap.getKeyboardType() != MSG_MENU_LONG_PRESS ? MSG_MENU_LONG_PRESS : false;
            st.menu.setQwertyMode(st.qwertyMode);
        }
        st.isPrepared = true;
        st.isHandled = SWEEP_OPEN_MENU;
        this.mPreparedPanel = st;
        return true;
    }

    @Override // android.view.Window
    public void onConfigurationChanged(Configuration newConfig) {
        PanelFeatureState st = getPanelState(0, SWEEP_OPEN_MENU);
        if (st != null && st.menu != null) {
            MenuBuilder menuBuilder = st.menu;
            if (st.isOpen) {
                Bundle state = new Bundle();
                menuBuilder.saveHierarchyState(state);
                clearMenuViews(st);
                reopenMenu(SWEEP_OPEN_MENU);
                menuBuilder.restoreHierarchyState(state);
                return;
            }
            clearMenuViews(st);
        }
    }

    private static void clearMenuViews(PanelFeatureState st) {
        st.createdPanelView = null;
        st.refreshDecorView = true;
        st.menu.clearMenuViews();
    }

    @Override // android.view.Window
    public final void openPanel(int featureId, KeyEvent event) {
        openPanel(getPanelState(featureId, true), event);
    }

    private void openPanel(PanelFeatureState st, KeyEvent event) {
        int backgroundResId;
        if (!st.isOpen) {
            Window.Callback cb = getCallback();
            if (cb != null && !cb.onMenuOpened(st.featureId, st.menu)) {
                closePanel(st, true);
                return;
            }
            WindowManager wm = getWindowManager();
            if (wm != null && preparePanel(st, event)) {
                if (st.decorView == null || st.refreshDecorView) {
                    if (st.decorView == null) {
                        if (!initializePanelDecor(st) || st.decorView == null) {
                            return;
                        }
                    } else if (st.refreshDecorView && st.decorView.getChildCount() > 0) {
                        st.decorView.removeAllViews();
                    }
                    if (initializePanelContent(st) && st.shownPanelView != null) {
                        ViewGroup.LayoutParams lp = st.shownPanelView.getLayoutParams();
                        if (lp == null) {
                            lp = new ViewGroup.LayoutParams(-2, -2);
                        }
                        if (lp.width == -1) {
                            backgroundResId = st.fullBackground;
                        } else {
                            backgroundResId = st.background;
                        }
                        st.decorView.setWindowBackground(getContext().getResources().getDrawable(backgroundResId));
                        st.decorView.addView(st.shownPanelView, lp);
                        if (!st.shownPanelView.hasFocus()) {
                            st.shownPanelView.requestFocus();
                        }
                    } else {
                        return;
                    }
                }
                st.isOpen = true;
                st.isHandled = SWEEP_OPEN_MENU;
                WindowManager.LayoutParams lp2 = new WindowManager.LayoutParams(-2, -2, st.x, st.y, 1000, 135168, st.decorView.mDefaultOpacity);
                lp2.gravity = st.gravity;
                lp2.windowAnimations = st.windowAnimations;
                wm.addView(st.decorView, lp2);
            }
        }
    }

    @Override // android.view.Window
    public final void closePanel(int featureId) {
        if (featureId == MSG_CAMERA_LONG_PRESS_COMPLETE) {
            closeContextMenu();
        } else {
            closePanel(getPanelState(featureId, true), true);
        }
    }

    public final void closePanel(PanelFeatureState st, boolean doCallback) {
        ViewManager wm = getWindowManager();
        if (wm != null && st.isOpen) {
            if (st.decorView != null) {
                wm.removeView(st.decorView);
            }
            if (doCallback) {
                callOnPanelClosed(st.featureId, st, null);
            }
        }
        st.isPrepared = SWEEP_OPEN_MENU;
        st.isHandled = SWEEP_OPEN_MENU;
        st.isOpen = SWEEP_OPEN_MENU;
        st.shownPanelView = null;
        if (st.isInExpandedMode) {
            st.refreshDecorView = true;
            st.isInExpandedMode = SWEEP_OPEN_MENU;
        }
        if (this.mPreparedPanel == st) {
            this.mPreparedPanel = null;
            this.mPanelChordingKey = 0;
        }
    }

    @Override // android.view.Window
    public final void togglePanel(int featureId, KeyEvent event) {
        PanelFeatureState st = getPanelState(featureId, true);
        if (st.isOpen) {
            closePanel(st, true);
        } else {
            openPanel(st, event);
        }
    }

    public final boolean onKeyDownPanel(int featureId, KeyEvent event) {
        this.mPanelChordingKey = event.getKeyCode();
        PanelFeatureState st = getPanelState(featureId, true);
        if (st.isOpen) {
            return SWEEP_OPEN_MENU;
        }
        if (getContext().getResources().getConfiguration().keyboard == MSG_MENU_LONG_PRESS) {
            this.mKeycodeMenuTimeoutHandler.removeMessages(MSG_MENU_LONG_PRESS);
            this.mKeycodeMenuTimeoutHandler.sendMessageDelayed(this.mKeycodeMenuTimeoutHandler.obtainMessage(MSG_MENU_LONG_PRESS), ViewConfiguration.getLongPressTimeout());
        }
        return preparePanel(st, event);
    }

    public final void onKeyUpPanel(int featureId, KeyEvent event) {
        if (this.mPanelChordingKey != 0) {
            this.mPanelChordingKey = 0;
            this.mKeycodeMenuTimeoutHandler.removeMessages(MSG_MENU_LONG_PRESS);
            boolean playSoundEffect = SWEEP_OPEN_MENU;
            PanelFeatureState st = getPanelState(featureId, true);
            if (st.isOpen || st.isHandled) {
                playSoundEffect = st.isOpen;
                closePanel(st, true);
            } else if (st.isPrepared) {
                EventLog.writeEvent(50001, 0);
                openPanel(st, event);
                playSoundEffect = true;
            }
            if (playSoundEffect) {
                AudioManager audioManager = (AudioManager) getContext().getSystemService("audio");
                if (audioManager != null) {
                    audioManager.playSoundEffect(0);
                } else {
                    Log.w(TAG, "Couldn't get audio manager");
                }
            }
        }
    }

    @Override // android.view.Window
    public final void closeAllPanels() {
        ViewManager wm = getWindowManager();
        if (wm != null) {
            PanelFeatureState[] panels = this.mPanels;
            int N = panels != null ? panels.length : 0;
            for (int i = 0; i < N; i += MSG_MENU_LONG_PRESS) {
                PanelFeatureState panel = panels[i];
                if (panel != null) {
                    closePanel(panel, true);
                }
            }
            closeContextMenu();
        }
    }

    private synchronized void closeContextMenu() {
        if (this.mContextMenu != null) {
            this.mContextMenu.close();
            dismissContextMenu();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public synchronized void dismissContextMenu() {
        this.mContextMenu = null;
        if (this.mContextMenuHelper != null) {
            this.mContextMenuHelper.dismiss();
            this.mContextMenuHelper = null;
        }
    }

    @Override // android.view.Window
    public boolean performPanelShortcut(int featureId, int keyCode, KeyEvent event, int flags) {
        return performPanelShortcut(getPanelState(featureId, true), keyCode, event, flags);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean performPanelShortcut(PanelFeatureState st, int keyCode, KeyEvent event, int flags) {
        if (event.isSystem() || st == null) {
            return SWEEP_OPEN_MENU;
        }
        boolean handled = SWEEP_OPEN_MENU;
        if ((st.isPrepared || preparePanel(st, event)) && st.menu != null) {
            handled = st.menu.performShortcut(keyCode, event, flags);
        }
        if (handled) {
            st.isHandled = true;
            if ((flags & MSG_MENU_LONG_PRESS) == 0) {
                closePanel(st, true);
            }
        }
        return handled;
    }

    @Override // android.view.Window
    public boolean performPanelIdentifierAction(int featureId, int id, int flags) {
        PanelFeatureState st = getPanelState(featureId, true);
        if (preparePanel(st, new KeyEvent(0, 82)) && st.menu != null) {
            boolean res = st.menu.performIdentifierAction(id, flags);
            closePanel(st, true);
            return res;
        }
        return SWEEP_OPEN_MENU;
    }

    public PanelFeatureState findMenuPanel(Menu menu) {
        PanelFeatureState[] panels = this.mPanels;
        int N = panels != null ? panels.length : 0;
        for (int i = 0; i < N; i += MSG_MENU_LONG_PRESS) {
            PanelFeatureState panel = panels[i];
            if (panel != null && panel.menu == menu) {
                return panel;
            }
        }
        return null;
    }

    public boolean onMenuItemSelected(MenuBuilder menu, MenuItem item) {
        PanelFeatureState panel;
        Window.Callback cb = getCallback();
        return (cb == null || (panel = findMenuPanel(menu.getRootMenu())) == null) ? SWEEP_OPEN_MENU : cb.onMenuItemSelected(panel.featureId, item);
    }

    public void onCloseMenu(MenuBuilder menu, boolean allMenusAreClosing) {
        PanelFeatureState panel = findMenuPanel(menu);
        if (panel != null) {
            closePanel(panel, allMenusAreClosing);
        }
    }

    public void onCloseSubMenu(SubMenuBuilder subMenu) {
        MenuBuilder rootMenu = subMenu.getRootMenu();
        PanelFeatureState panel = findMenuPanel(rootMenu);
        if (panel != null) {
            callOnPanelClosed(panel.featureId, panel, rootMenu);
            closePanel(panel, true);
        }
    }

    public boolean onSubMenuSelected(SubMenuBuilder subMenu) {
        if (!subMenu.hasVisibleItems()) {
            return true;
        }
        new MenuDialogHelper(subMenu).show((IBinder) null);
        return true;
    }

    public void onMenuModeChange(MenuBuilder menu) {
        reopenMenu(true);
    }

    private void reopenMenu(boolean toggleMenuMode) {
        PanelFeatureState st = getPanelState(0, true);
        boolean newExpandedMode = toggleMenuMode ? !st.isInExpandedMode ? MSG_MENU_LONG_PRESS : false : st.isInExpandedMode;
        st.refreshDecorView = true;
        closePanel(st, SWEEP_OPEN_MENU);
        st.isInExpandedMode = newExpandedMode;
        openPanel(st, (KeyEvent) null);
    }

    protected boolean initializePanelMenu(PanelFeatureState st) {
        MenuBuilder menu = new MenuBuilder(getContext());
        menu.setCallback(this);
        st.setMenu(menu);
        return true;
    }

    protected boolean initializePanelDecor(PanelFeatureState st) {
        st.decorView = new DecorView(getContext(), st.featureId);
        st.gravity = 81;
        st.setStyle(getContext());
        return true;
    }

    protected boolean initializePanelContent(PanelFeatureState st) {
        if (st.createdPanelView != null) {
            st.shownPanelView = st.createdPanelView;
            return true;
        }
        MenuBuilder menu = st.menu;
        if (menu == null) {
            return SWEEP_OPEN_MENU;
        }
        st.shownPanelView = menu.getMenuView(st.isInExpandedMode ? MSG_MENU_LONG_PRESS : 0, st.decorView);
        if (st.shownPanelView == null) {
            return SWEEP_OPEN_MENU;
        }
        int defaultAnimations = st.shownPanelView.getWindowAnimations();
        if (defaultAnimations != 0) {
            st.windowAnimations = defaultAnimations;
        }
        return true;
    }

    @Override // android.view.Window
    public boolean performContextMenuIdentifierAction(int id, int flags) {
        return this.mContextMenu != null ? this.mContextMenu.performIdentifierAction(id, flags) : SWEEP_OPEN_MENU;
    }

    @Override // android.view.Window
    public final void setBackgroundDrawable(Drawable drawable) {
        if (drawable != this.mBackgroundDrawable || this.mBackgroundResource != 0) {
            this.mBackgroundResource = 0;
            this.mBackgroundDrawable = drawable;
            if (this.mDecor != null) {
                this.mDecor.setWindowBackground(drawable);
            }
        }
    }

    @Override // android.view.Window
    public final void setFeatureDrawableResource(int featureId, int resId) {
        if (resId != 0) {
            DrawableFeatureState st = getDrawableState(featureId, true);
            if (st.resid != resId) {
                st.resid = resId;
                st.uri = null;
                st.local = getContext().getResources().getDrawable(resId);
                updateDrawable(featureId, st, SWEEP_OPEN_MENU);
                return;
            }
            return;
        }
        setFeatureDrawable(featureId, null);
    }

    @Override // android.view.Window
    public final void setFeatureDrawableUri(int featureId, Uri uri) {
        if (uri != null) {
            DrawableFeatureState st = getDrawableState(featureId, true);
            if (st.uri == null || !st.uri.equals(uri)) {
                st.resid = 0;
                st.uri = uri;
                st.local = loadImageURI(uri);
                updateDrawable(featureId, st, SWEEP_OPEN_MENU);
                return;
            }
            return;
        }
        setFeatureDrawable(featureId, null);
    }

    @Override // android.view.Window
    public final void setFeatureDrawable(int featureId, Drawable drawable) {
        DrawableFeatureState st = getDrawableState(featureId, true);
        st.resid = 0;
        st.uri = null;
        if (st.local != drawable) {
            st.local = drawable;
            updateDrawable(featureId, st, SWEEP_OPEN_MENU);
        }
    }

    @Override // android.view.Window
    public void setFeatureDrawableAlpha(int featureId, int alpha) {
        DrawableFeatureState st = getDrawableState(featureId, true);
        if (st.alpha != alpha) {
            st.alpha = alpha;
            updateDrawable(featureId, st, SWEEP_OPEN_MENU);
        }
    }

    protected final void setFeatureDefaultDrawable(int featureId, Drawable drawable) {
        DrawableFeatureState st = getDrawableState(featureId, true);
        if (st.def != drawable) {
            st.def = drawable;
            updateDrawable(featureId, st, SWEEP_OPEN_MENU);
        }
    }

    @Override // android.view.Window
    public final void setFeatureInt(int featureId, int value) {
        updateInt(featureId, value, SWEEP_OPEN_MENU);
    }

    protected final void updateDrawable(int featureId, boolean fromActive) {
        DrawableFeatureState st = getDrawableState(featureId, SWEEP_OPEN_MENU);
        if (st != null) {
            updateDrawable(featureId, st, fromActive);
        }
    }

    protected void onDrawableChanged(int featureId, Drawable drawable, int alpha) {
        ImageView view;
        if (featureId == MSG_CALL_LONG_PRESS) {
            view = getLeftIconView();
        } else if (featureId == MSG_CALL_LONG_PRESS_COMPLETE) {
            view = getRightIconView();
        } else {
            return;
        }
        if (drawable != null) {
            drawable.setAlpha(alpha);
            view.setImageDrawable(drawable);
            view.setVisibility(0);
            return;
        }
        view.setVisibility(MSG_SEARCH_LONG_PRESS_COMPLETE);
    }

    protected void onIntChanged(int featureId, int value) {
        FrameLayout titleContainer;
        if (featureId == MSG_MENU_LONG_PRESS_COMPLETE || featureId == MSG_CAMERA_LONG_PRESS) {
            updateProgressBars(value);
        } else if (featureId == MSG_SEARCH_LONG_PRESS && (titleContainer = (FrameLayout) findViewById(R.id.KEYCODE_STB_INPUT)) != null) {
            this.mLayoutInflater.inflate(value, titleContainer);
        }
    }

    private void updateProgressBars(int value) {
        ProgressBar circularProgressBar = getCircularProgressBar(true);
        ProgressBar horizontalProgressBar = getHorizontalProgressBar(true);
        int features = getLocalFeatures();
        if (value == -1) {
            if ((features & MSG_CALL_LONG_PRESS_COMPLETE) != 0) {
                int level = horizontalProgressBar.getProgress();
                int visibility = (horizontalProgressBar.isIndeterminate() || level < 10000) ? 0 : MSG_CALL_LONG_PRESS_COMPLETE;
                horizontalProgressBar.setVisibility(visibility);
            }
            if ((features & 32) != 0) {
                circularProgressBar.setVisibility(0);
                return;
            }
            return;
        }
        if (value == -2) {
            if ((features & MSG_CALL_LONG_PRESS_COMPLETE) != 0) {
                horizontalProgressBar.setVisibility(MSG_SEARCH_LONG_PRESS_COMPLETE);
            }
            if ((features & 32) != 0) {
                circularProgressBar.setVisibility(MSG_SEARCH_LONG_PRESS_COMPLETE);
                return;
            }
            return;
        }
        if (value == -3) {
            horizontalProgressBar.setIndeterminate(true);
            return;
        }
        if (value == -4) {
            horizontalProgressBar.setIndeterminate(SWEEP_OPEN_MENU);
            return;
        }
        if (value >= 0 && value <= 10000) {
            horizontalProgressBar.setProgress(value - 0);
            if (value < 10000) {
                showProgressBars(horizontalProgressBar, circularProgressBar);
                return;
            } else {
                hideProgressBars(horizontalProgressBar, circularProgressBar);
                return;
            }
        }
        if (20000 <= value && value <= 30000) {
            horizontalProgressBar.setSecondaryProgress(value - 20000);
            showProgressBars(horizontalProgressBar, circularProgressBar);
        }
    }

    private void showProgressBars(ProgressBar horizontalProgressBar, ProgressBar spinnyProgressBar) {
        int features = getLocalFeatures();
        if ((features & 32) != 0 && spinnyProgressBar.getVisibility() == MSG_CALL_LONG_PRESS_COMPLETE) {
            spinnyProgressBar.setVisibility(0);
        }
        if ((features & MSG_CALL_LONG_PRESS_COMPLETE) != 0 && horizontalProgressBar.getProgress() < 10000) {
            horizontalProgressBar.setVisibility(0);
        }
    }

    private void hideProgressBars(ProgressBar horizontalProgressBar, ProgressBar spinnyProgressBar) {
        int features = getLocalFeatures();
        Animation anim = AnimationUtils.loadAnimation(getContext(), R.anim.fade_out);
        anim.setDuration(1000L);
        if ((features & 32) != 0 && spinnyProgressBar.getVisibility() == 0) {
            spinnyProgressBar.startAnimation(anim);
            spinnyProgressBar.setVisibility(MSG_CALL_LONG_PRESS_COMPLETE);
        }
        if ((features & MSG_CALL_LONG_PRESS_COMPLETE) != 0 && horizontalProgressBar.getVisibility() == 0) {
            horizontalProgressBar.startAnimation(anim);
            horizontalProgressBar.setVisibility(MSG_CALL_LONG_PRESS_COMPLETE);
        }
    }

    @Override // android.view.Window
    public void takeKeyEvents(boolean get) {
        this.mDecor.setFocusable(get);
    }

    @Override // android.view.Window
    public boolean superDispatchKeyEvent(KeyEvent event) {
        return this.mDecor.superDispatchKeyEvent(event);
    }

    @Override // android.view.Window
    public boolean superDispatchTouchEvent(MotionEvent event) {
        return this.mDecor.superDispatchTouchEvent(event);
    }

    @Override // android.view.Window
    public boolean superDispatchTrackballEvent(MotionEvent event) {
        return this.mDecor.superDispatchTrackballEvent(event);
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    protected boolean onKeyDown(int featureId, int keyCode, KeyEvent event) {
        PanelFeatureState st;
        switch (keyCode) {
            case MSG_CALL_LONG_PRESS_COMPLETE /* 4 */:
                if (event.getRepeatCount() <= 0 && featureId >= 0) {
                    if (featureId == 0 && (st = getPanelState(featureId, SWEEP_OPEN_MENU)) != null && st.isInExpandedMode) {
                        reopenMenu(true);
                        return true;
                    }
                    closePanel(featureId);
                    return true;
                }
                return SWEEP_OPEN_MENU;
            case MSG_CAMERA_LONG_PRESS /* 5 */:
                if (!getKeyguardManager().inKeyguardRestrictedInputMode() && event.getRepeatCount() <= 0) {
                    this.mKeycodeCallTimeoutActive = true;
                    this.mKeycodeMenuTimeoutHandler.removeMessages(MSG_CALL_LONG_PRESS);
                    this.mKeycodeMenuTimeoutHandler.sendMessageDelayed(this.mKeycodeMenuTimeoutHandler.obtainMessage(MSG_CALL_LONG_PRESS), ViewConfiguration.getLongPressTimeout());
                    return true;
                }
                return SWEEP_OPEN_MENU;
            case 24:
            case 25:
                AudioManager audioManager = (AudioManager) getContext().getSystemService("audio");
                if (audioManager != null) {
                    audioManager.adjustSuggestedStreamVolume(keyCode == 24 ? MSG_MENU_LONG_PRESS : -1, this.mVolumeControlStreamType, 17);
                }
                return true;
            case 27:
                if (!getKeyguardManager().inKeyguardRestrictedInputMode() && event.getRepeatCount() <= 0) {
                    this.mKeycodeCameraTimeoutActive = true;
                    this.mKeycodeMenuTimeoutHandler.removeMessages(MSG_CAMERA_LONG_PRESS);
                    Message message = this.mKeycodeMenuTimeoutHandler.obtainMessage(MSG_CAMERA_LONG_PRESS);
                    message.obj = event;
                    this.mKeycodeMenuTimeoutHandler.sendMessageDelayed(message, ViewConfiguration.getLongPressTimeout());
                    return true;
                }
                return SWEEP_OPEN_MENU;
            case 79:
            case 86:
            case 87:
            case 88:
            case 89:
            case 90:
            case 91:
                break;
            case 82:
                if (event.getRepeatCount() <= 0) {
                    onKeyDownPanel(featureId < 0 ? 0 : featureId, event);
                    return true;
                }
                return SWEEP_OPEN_MENU;
            case 84:
                if (event.getRepeatCount() == 0) {
                    this.mSearchKeyDownReceived = true;
                    Configuration config = getContext().getResources().getConfiguration();
                    if (config.keyboard == MSG_MENU_LONG_PRESS || config.hardKeyboardHidden == MSG_MENU_LONG_PRESS_COMPLETE) {
                        this.mKeycodeMenuTimeoutHandler.removeMessages(MSG_SEARCH_LONG_PRESS);
                        this.mKeycodeMenuTimeoutHandler.sendMessageDelayed(this.mKeycodeMenuTimeoutHandler.obtainMessage(MSG_SEARCH_LONG_PRESS), ViewConfiguration.getLongPressTimeout());
                    }
                    return true;
                }
                return SWEEP_OPEN_MENU;
            case 85:
                if (this.mTelephonyManager == null) {
                    this.mTelephonyManager = (TelephonyManager) getContext().getSystemService("phone");
                }
                if (this.mTelephonyManager != null && this.mTelephonyManager.getCallState() != 0) {
                    return true;
                }
                break;
            default:
                return SWEEP_OPEN_MENU;
        }
        Intent intent = new Intent("android.intent.action.MEDIA_BUTTON", (Uri) null);
        intent.putExtra("android.intent.extra.KEY_EVENT", event);
        getContext().sendOrderedBroadcast(intent, null);
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public KeyguardManager getKeyguardManager() {
        if (this.mKeyguardManager == null) {
            this.mKeyguardManager = (KeyguardManager) getContext().getSystemService("keyguard");
        }
        return this.mKeyguardManager;
    }

    protected boolean onKeyUp(int featureId, int keyCode, KeyEvent event) {
        switch (keyCode) {
            case MSG_CAMERA_LONG_PRESS /* 5 */:
                if (!getKeyguardManager().inKeyguardRestrictedInputMode() && event.getRepeatCount() <= 0) {
                    this.mKeycodeMenuTimeoutHandler.removeMessages(MSG_CALL_LONG_PRESS);
                    if (this.mKeycodeCallTimeoutActive) {
                        this.mKeycodeCallTimeoutActive = SWEEP_OPEN_MENU;
                        startCallActivity();
                        return true;
                    }
                }
                break;
            case 24:
            case 25:
                AudioManager audioManager = (AudioManager) getContext().getSystemService("audio");
                if (audioManager != null) {
                    audioManager.adjustSuggestedStreamVolume(0, this.mVolumeControlStreamType, MSG_CALL_LONG_PRESS_COMPLETE);
                    this.mVolumeKeyUpTime = SystemClock.uptimeMillis();
                }
                return true;
            case 27:
                if (!getKeyguardManager().inKeyguardRestrictedInputMode() && event.getRepeatCount() <= 0) {
                    this.mKeycodeMenuTimeoutHandler.removeMessages(MSG_CAMERA_LONG_PRESS);
                    if (this.mKeycodeCameraTimeoutActive) {
                        this.mKeycodeCameraTimeoutActive = SWEEP_OPEN_MENU;
                        return true;
                    }
                }
                break;
            case 79:
            case 85:
            case 86:
            case 87:
            case 88:
            case 89:
            case 90:
                Intent intent = new Intent("android.intent.action.MEDIA_BUTTON", (Uri) null);
                intent.putExtra("android.intent.extra.KEY_EVENT", event);
                getContext().sendOrderedBroadcast(intent, null);
                return true;
            case 82:
                onKeyUpPanel(featureId < 0 ? 0 : featureId, event);
                return true;
            case 84:
                if (getKeyguardManager().inKeyguardRestrictedInputMode() || !this.mSearchKeyDownReceived) {
                    this.mSearchKeyDownReceived = SWEEP_OPEN_MENU;
                    break;
                } else {
                    this.mSearchKeyDownReceived = SWEEP_OPEN_MENU;
                    launchDefaultSearch();
                    return true;
                }
        }
        return SWEEP_OPEN_MENU;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void startCallActivity() {
        sendCloseSystemWindows();
        Intent intent = new Intent("android.intent.action.CALL_BUTTON");
        intent.setFlags(268435456);
        getContext().startActivity(intent);
    }

    @Override // android.view.Window
    protected void onActive() {
    }

    @Override // android.view.Window
    public final View getDecorView() {
        if (this.mDecor == null) {
            installDecor();
        }
        return this.mDecor;
    }

    @Override // android.view.Window
    public final View peekDecorView() {
        return this.mDecor;
    }

    @Override // android.view.Window
    public Bundle saveHierarchyState() {
        Bundle outState = new Bundle();
        if (this.mContentParent != null) {
            SparseArray<Parcelable> states = new SparseArray<>();
            this.mContentParent.saveHierarchyState(states);
            outState.putSparseParcelableArray(VIEWS_TAG, states);
            View focusedView = this.mContentParent.findFocus();
            if (focusedView != null) {
                if (focusedView.getId() != -1) {
                    outState.putInt(FOCUSED_ID_TAG, focusedView.getId());
                } else {
                    Log.d(TAG, "couldn't save which view has focus because the focused view " + focusedView + " has no id.");
                }
            }
            SparseArray<Parcelable> panelStates = new SparseArray<>();
            savePanelState(panelStates);
            if (panelStates.size() > 0) {
                outState.putSparseParcelableArray(PANELS_TAG, panelStates);
            }
        }
        return outState;
    }

    @Override // android.view.Window
    public void restoreHierarchyState(Bundle savedInstanceState) {
        if (this.mContentParent != null) {
            SparseArray<Parcelable> savedStates = savedInstanceState.getSparseParcelableArray(VIEWS_TAG);
            if (savedStates != null) {
                this.mContentParent.restoreHierarchyState(savedStates);
            }
            int focusedViewId = savedInstanceState.getInt(FOCUSED_ID_TAG, -1);
            if (focusedViewId != -1) {
                View needsFocus = this.mContentParent.findViewById(focusedViewId);
                if (needsFocus != null) {
                    needsFocus.requestFocus();
                } else {
                    Log.w(TAG, "Previously focused view reported id " + focusedViewId + " during save, but can't be found during restore.");
                }
            }
            SparseArray<Parcelable> panelStates = savedInstanceState.getSparseParcelableArray(PANELS_TAG);
            if (panelStates != null) {
                restorePanelState(panelStates);
            }
        }
    }

    private void savePanelState(SparseArray<Parcelable> icicles) {
        PanelFeatureState[] panels = this.mPanels;
        if (panels != null) {
            for (int curFeatureId = panels.length - MSG_MENU_LONG_PRESS; curFeatureId >= 0; curFeatureId--) {
                if (panels[curFeatureId] != null) {
                    icicles.put(curFeatureId, panels[curFeatureId].onSaveInstanceState());
                }
            }
        }
    }

    private void restorePanelState(SparseArray<Parcelable> icicles) {
        for (int curFeatureId = icicles.size() - MSG_MENU_LONG_PRESS; curFeatureId >= 0; curFeatureId--) {
            PanelFeatureState st = getPanelState(curFeatureId, SWEEP_OPEN_MENU);
            if (st != null) {
                st.onRestoreInstanceState(icicles.get(curFeatureId));
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openPanelsAfterRestore() {
        PanelFeatureState[] panels = this.mPanels;
        if (panels != null) {
            for (int i = panels.length - MSG_MENU_LONG_PRESS; i >= 0; i--) {
                PanelFeatureState st = panels[i];
                if (st != null && st.isOpen) {
                    st.isOpen = SWEEP_OPEN_MENU;
                    openPanel(st, (KeyEvent) null);
                }
            }
        }
    }

    private final class DecorView extends FrameLayout {
        private final Rect mBackgroundPadding;
        private final Paint mBlackPaint;
        private boolean mChanging;
        int mDefaultOpacity;
        private int mDownY;
        private final Rect mDrawingBounds;
        private final int mFeatureId;
        private final Rect mFrameOffsets;
        private final Rect mFramePadding;
        private Drawable mMenuBackground;
        private boolean mWatchingForMenu;

        public DecorView(Context context, int featureId) {
            super(context);
            this.mDefaultOpacity = -1;
            this.mDrawingBounds = new Rect();
            this.mBackgroundPadding = new Rect();
            this.mFramePadding = new Rect();
            this.mFrameOffsets = new Rect();
            this.mBlackPaint = new Paint();
            this.mFeatureId = featureId;
            this.mBlackPaint.setColor(-16777216);
        }

        @Override // android.view.ViewGroup, android.view.View
        public boolean dispatchKeyEvent(KeyEvent event) {
            AudioManager audioManager;
            int keyCode = event.getKeyCode();
            boolean isDown = event.getAction() == 0 ? PhoneWindow.MSG_MENU_LONG_PRESS : false;
            if (keyCode != 25 && keyCode != 24 && PhoneWindow.this.mVolumeKeyUpTime + 300 > SystemClock.uptimeMillis() && (audioManager = (AudioManager) getContext().getSystemService("audio")) != null) {
                audioManager.adjustSuggestedStreamVolume(0, PhoneWindow.this.mVolumeControlStreamType, PhoneWindow.MSG_SEARCH_LONG_PRESS_COMPLETE);
            }
            if (isDown && event.getRepeatCount() == 0) {
                if (PhoneWindow.this.mPanelChordingKey > 0 && PhoneWindow.this.mPanelChordingKey != keyCode) {
                    boolean handled = PhoneWindow.this.performPanelShortcut(PhoneWindow.this.mPreparedPanel, keyCode, event, PhoneWindow.MSG_MENU_LONG_PRESS);
                    if (!handled && (handled = dispatchKeyShortcutEvent(event)) && PhoneWindow.this.mPreparedPanel != null) {
                        PhoneWindow.this.mPreparedPanel.isHandled = true;
                    }
                    if (handled) {
                        return true;
                    }
                }
                if (PhoneWindow.this.mPreparedPanel != null && PhoneWindow.this.mPreparedPanel.isOpen && PhoneWindow.this.performPanelShortcut(PhoneWindow.this.mPreparedPanel, keyCode, event, 0)) {
                    return true;
                }
            }
            Window.Callback cb = PhoneWindow.this.getCallback();
            if ((cb == null || this.mFeatureId >= 0) ? super.dispatchKeyEvent(event) : cb.dispatchKeyEvent(event)) {
                return true;
            }
            return isDown ? PhoneWindow.this.onKeyDown(this.mFeatureId, event.getKeyCode(), event) : PhoneWindow.this.onKeyUp(this.mFeatureId, event.getKeyCode(), event);
        }

        @Override // android.view.ViewGroup, android.view.View
        public boolean dispatchTouchEvent(MotionEvent ev) {
            PhoneWindow.this.mGestureDetector.onTouchEvent(ev);
            Window.Callback cb = PhoneWindow.this.getCallback();
            return (cb == null || this.mFeatureId >= 0) ? super.dispatchTouchEvent(ev) : cb.dispatchTouchEvent(ev);
        }

        @Override // android.view.ViewGroup, android.view.View
        public boolean dispatchTrackballEvent(MotionEvent ev) {
            Window.Callback cb = PhoneWindow.this.getCallback();
            return (cb == null || this.mFeatureId >= 0) ? super.dispatchTrackballEvent(ev) : cb.dispatchTrackballEvent(ev);
        }

        public boolean superDispatchKeyEvent(KeyEvent event) {
            return super.dispatchKeyEvent(event);
        }

        public boolean superDispatchTouchEvent(MotionEvent event) {
            return super.dispatchTouchEvent(event);
        }

        public boolean superDispatchTrackballEvent(MotionEvent event) {
            return super.dispatchTrackballEvent(event);
        }

        @Override // android.view.View
        public boolean onTouchEvent(MotionEvent event) {
            return onInterceptTouchEvent(event);
        }

        private boolean isOutOfBounds(int x, int y) {
            if (x < -5 || y < -5 || x > getWidth() + PhoneWindow.MSG_CAMERA_LONG_PRESS || y > getHeight() + PhoneWindow.MSG_CAMERA_LONG_PRESS) {
                return true;
            }
            return PhoneWindow.SWEEP_OPEN_MENU;
        }

        @Override // android.view.ViewGroup
        public boolean onInterceptTouchEvent(MotionEvent event) {
            int action = event.getAction();
            if (this.mFeatureId >= 0 && action == 0) {
                int x = (int) event.getX();
                int y = (int) event.getY();
                if (isOutOfBounds(x, y)) {
                    PhoneWindow.this.closePanel(this.mFeatureId);
                    return true;
                }
            }
            return PhoneWindow.SWEEP_OPEN_MENU;
        }

        @Override // android.view.View, android.view.accessibility.AccessibilityEventSource
        public void sendAccessibilityEvent(int eventType) {
            if (AccessibilityManager.getInstance(this.mContext).isEnabled()) {
                if ((this.mFeatureId == 0 || this.mFeatureId == PhoneWindow.MSG_CAMERA_LONG_PRESS_COMPLETE || this.mFeatureId == PhoneWindow.MSG_MENU_LONG_PRESS_COMPLETE || this.mFeatureId == PhoneWindow.MSG_CAMERA_LONG_PRESS) && getChildCount() == PhoneWindow.MSG_MENU_LONG_PRESS) {
                    getChildAt(0).sendAccessibilityEvent(eventType);
                } else {
                    super.sendAccessibilityEvent(eventType);
                }
            }
        }

        @Override // android.view.View
        public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
            Window.Callback cb = PhoneWindow.this.getCallback();
            if (cb == null || !cb.dispatchPopulateAccessibilityEvent(event)) {
                return super.dispatchPopulateAccessibilityEvent(event);
            }
            return true;
        }

        protected boolean setFrame(int l, int t, int r, int b) {
            boolean changed = super.setFrame(l, t, r, b);
            if (changed) {
                Rect drawingBounds = this.mDrawingBounds;
                getDrawingRect(drawingBounds);
                Drawable fg = getForeground();
                if (fg != null) {
                    Rect frameOffsets = this.mFrameOffsets;
                    drawingBounds.left += frameOffsets.left;
                    drawingBounds.top += frameOffsets.top;
                    drawingBounds.right -= frameOffsets.right;
                    drawingBounds.bottom -= frameOffsets.bottom;
                    fg.setBounds(drawingBounds);
                    Rect framePadding = this.mFramePadding;
                    drawingBounds.left += framePadding.left - frameOffsets.left;
                    drawingBounds.top += framePadding.top - frameOffsets.top;
                    drawingBounds.right -= framePadding.right - frameOffsets.right;
                    drawingBounds.bottom -= framePadding.bottom - frameOffsets.bottom;
                }
                Drawable bg = getBackground();
                if (bg != null) {
                    bg.setBounds(drawingBounds);
                }
            }
            return changed;
        }

        @Override // android.view.View
        public void draw(Canvas canvas) {
            super.draw(canvas);
            if (this.mMenuBackground != null) {
                this.mMenuBackground.draw(canvas);
            }
        }

        @Override // android.view.ViewGroup, android.view.ViewParent
        public boolean showContextMenuForChild(View originalView) {
            if (PhoneWindow.this.mContextMenu != null) {
                PhoneWindow.this.mContextMenu.clearAll();
            } else {
                PhoneWindow.this.mContextMenu = new ContextMenuBuilder(getContext());
                PhoneWindow.this.mContextMenu.setCallback(PhoneWindow.this.mContextMenuCallback);
            }
            PhoneWindow.this.mContextMenuHelper = PhoneWindow.this.mContextMenu.show(originalView, originalView.getWindowToken());
            if (PhoneWindow.this.mContextMenuHelper != null) {
                return true;
            }
            return PhoneWindow.SWEEP_OPEN_MENU;
        }

        public void startChanging() {
            this.mChanging = true;
        }

        public void finishChanging() {
            this.mChanging = PhoneWindow.SWEEP_OPEN_MENU;
            drawableChanged();
        }

        public void setWindowBackground(Drawable drawable) {
            if (getBackground() != drawable) {
                setBackgroundDrawable(drawable);
                if (drawable != null) {
                    drawable.getPadding(this.mBackgroundPadding);
                } else {
                    this.mBackgroundPadding.setEmpty();
                }
                drawableChanged();
            }
        }

        public void setWindowFrame(Drawable drawable) {
            if (getForeground() != drawable) {
                setForeground(drawable);
                if (drawable != null) {
                    drawable.getPadding(this.mFramePadding);
                } else {
                    this.mFramePadding.setEmpty();
                }
                drawableChanged();
            }
        }

        @Override // android.view.View
        protected boolean fitSystemWindows(Rect insets) {
            this.mFrameOffsets.set(insets);
            if (getForeground() != null) {
                drawableChanged();
            }
            return super.fitSystemWindows(insets);
        }

        private void drawableChanged() {
            if (!this.mChanging) {
                setPadding(this.mFramePadding.left + this.mBackgroundPadding.left, this.mFramePadding.top + this.mBackgroundPadding.top, this.mFramePadding.right + this.mBackgroundPadding.right, this.mFramePadding.bottom + this.mBackgroundPadding.bottom);
                requestLayout();
                invalidate();
                int opacity = -1;
                Drawable bg = getBackground();
                Drawable fg = getForeground();
                if (bg != null) {
                    if (fg == null) {
                        opacity = bg.getOpacity();
                    } else if (this.mFramePadding.left <= 0 && this.mFramePadding.top <= 0 && this.mFramePadding.right <= 0 && this.mFramePadding.bottom <= 0) {
                        int fop = fg.getOpacity();
                        int bop = bg.getOpacity();
                        if (fop == -1 || bop == -1) {
                            opacity = -1;
                        } else if (fop == 0) {
                            opacity = bop;
                        } else if (bop == 0) {
                            opacity = fop;
                        } else {
                            opacity = Drawable.resolveOpacity(fop, bop);
                        }
                    } else {
                        opacity = -3;
                    }
                }
                this.mDefaultOpacity = opacity;
                if (this.mFeatureId < 0) {
                    PhoneWindow.this.setDefaultWindowFormat(opacity);
                }
            }
        }

        @Override // android.view.View
        public void onWindowFocusChanged(boolean hasWindowFocus) {
            super.onWindowFocusChanged(hasWindowFocus);
            PhoneWindow.this.mKeycodeMenuTimeoutHandler.removeMessages(PhoneWindow.MSG_MENU_LONG_PRESS);
            PhoneWindow.this.mKeycodeMenuTimeoutHandler.removeMessages(PhoneWindow.MSG_CALL_LONG_PRESS);
            PhoneWindow.this.mKeycodeMenuTimeoutHandler.removeMessages(PhoneWindow.MSG_CAMERA_LONG_PRESS);
            PhoneWindow.this.mKeycodeCallTimeoutActive = PhoneWindow.SWEEP_OPEN_MENU;
            PhoneWindow.this.mKeycodeCameraTimeoutActive = PhoneWindow.SWEEP_OPEN_MENU;
            if (!hasWindowFocus && PhoneWindow.this.mPanelChordingKey > 0) {
                PhoneWindow.this.closePanel(0);
            }
            Window.Callback cb = PhoneWindow.this.getCallback();
            if (cb != null && this.mFeatureId < 0) {
                cb.onWindowFocusChanged(hasWindowFocus);
            }
        }

        @Override // android.view.ViewGroup, android.view.View
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (this.mFeatureId == -1) {
                PhoneWindow.this.openPanelsAfterRestore();
            }
        }
    }

    protected DecorView generateDecor() {
        return new DecorView(getContext(), -1);
    }

    protected void setFeatureFromAttrs(int featureId, TypedArray attrs, int drawableAttr, int alphaAttr) {
        int alpha;
        Drawable d = attrs.getDrawable(drawableAttr);
        if (d != null) {
            requestFeature(featureId);
            setFeatureDefaultDrawable(featureId, d);
        }
        if ((getFeatures() & (MSG_MENU_LONG_PRESS << featureId)) != 0 && (alpha = attrs.getInt(alphaAttr, -1)) >= 0) {
            setFeatureDrawableAlpha(featureId, alpha);
        }
    }

    protected ViewGroup generateLayout(DecorView decor) {
        int layoutResource;
        ProgressBar progress;
        TypedArray a = getWindowStyle();
        this.mIsFloating = a.getBoolean(MSG_CALL_LONG_PRESS_COMPLETE, SWEEP_OPEN_MENU);
        int flagsToUpdate = 65792 & (getForcedWindowFlags() ^ (-1));
        if (this.mIsFloating) {
            setLayout(-2, -2);
            setFlags(0, flagsToUpdate);
        } else {
            setFlags(65792, flagsToUpdate);
        }
        if (a.getBoolean(MSG_CALL_LONG_PRESS, SWEEP_OPEN_MENU)) {
            requestFeature(MSG_MENU_LONG_PRESS);
        }
        if (a.getBoolean(9, SWEEP_OPEN_MENU)) {
            setFlags(1024, (getForcedWindowFlags() ^ (-1)) & 1024);
        }
        WindowManager.LayoutParams params = getAttributes();
        if (!hasSoftInputMode()) {
            params.softInputMode = a.getInt(13, params.softInputMode);
        }
        if (a.getBoolean(11, this.mIsFloating)) {
            if ((getForcedWindowFlags() & MSG_MENU_LONG_PRESS_COMPLETE) == 0) {
                params.flags |= MSG_MENU_LONG_PRESS_COMPLETE;
            }
            params.dimAmount = a.getFloat(0, 0.5f);
        }
        if (params.windowAnimations == 0) {
            params.windowAnimations = a.getResourceId(MSG_SEARCH_LONG_PRESS_COMPLETE, 0);
        }
        if (getContainer() == null) {
            if (this.mBackgroundDrawable == null) {
                if (this.mBackgroundResource == 0) {
                    this.mBackgroundResource = a.getResourceId(MSG_MENU_LONG_PRESS, 0);
                }
                if (this.mFrameResource == 0) {
                    this.mFrameResource = a.getResourceId(MSG_MENU_LONG_PRESS_COMPLETE, 0);
                }
            }
            this.mTextColor = a.getColor(MSG_SEARCH_LONG_PRESS, -16777216);
        }
        int features = getLocalFeatures();
        if ((features & 24) != 0) {
            if (this.mIsFloating) {
                layoutResource = R.layout.action_mode_close_item;
            } else {
                layoutResource = R.layout.car_resolver_list_with_default;
            }
        } else if ((features & 36) != 0) {
            layoutResource = R.layout.car_preference;
        } else if ((features & 128) != 0) {
            if (this.mIsFloating) {
                layoutResource = R.layout.action_menu_layout;
            } else {
                layoutResource = R.layout.car_alert_dialog_title;
            }
        } else if ((features & MSG_MENU_LONG_PRESS_COMPLETE) == 0) {
            if (this.mIsFloating) {
                layoutResource = R.layout.action_mode_bar;
            } else {
                layoutResource = R.layout.car_resolver_list;
            }
        } else {
            layoutResource = R.layout.car_preference_category;
        }
        this.mDecor.startChanging();
        View in = this.mLayoutInflater.inflate(layoutResource, (ViewGroup) null);
        decor.addView(in, new ViewGroup.LayoutParams(-1, -1));
        ViewGroup contentParent = (ViewGroup) findViewById(R.id.content);
        if (contentParent == null) {
            throw new RuntimeException("Window couldn't find content container view");
        }
        if ((features & 32) != 0 && (progress = getCircularProgressBar(SWEEP_OPEN_MENU)) != null) {
            progress.setIndeterminate(true);
        }
        if (getContainer() == null) {
            Drawable drawable = this.mBackgroundDrawable;
            if (this.mBackgroundResource != 0) {
                drawable = getContext().getResources().getDrawable(this.mBackgroundResource);
            }
            this.mDecor.setWindowBackground(drawable);
            Drawable drawable2 = null;
            if (this.mFrameResource != 0) {
                drawable2 = getContext().getResources().getDrawable(this.mFrameResource);
            }
            this.mDecor.setWindowFrame(drawable2);
            if (this.mTitleColor == 0) {
                this.mTitleColor = this.mTextColor;
            }
            if (this.mTitle != null) {
                setTitle(this.mTitle);
            }
            setTitleColor(this.mTitleColor);
        }
        this.mDecor.finishChanging();
        return contentParent;
    }

    private void installDecor() {
        if (this.mDecor == null) {
            this.mDecor = generateDecor();
            this.mDecor.setIsRootNamespace(true);
        }
        if (this.mContentParent == null) {
            this.mContentParent = generateLayout(this.mDecor);
            this.mTitleView = (TextView) findViewById(R.id.title);
            if (this.mTitleView != null) {
                if ((getLocalFeatures() & MSG_MENU_LONG_PRESS_COMPLETE) != 0) {
                    View titleContainer = findViewById(R.id.KEYCODE_STB_INPUT);
                    if (titleContainer != null) {
                        titleContainer.setVisibility(MSG_SEARCH_LONG_PRESS_COMPLETE);
                    } else {
                        this.mTitleView.setVisibility(MSG_SEARCH_LONG_PRESS_COMPLETE);
                    }
                    if (this.mContentParent instanceof FrameLayout) {
                        ((FrameLayout) this.mContentParent).setForeground(null);
                        return;
                    }
                    return;
                }
                this.mTitleView.setText(this.mTitle);
            }
        }
    }

    private Drawable loadImageURI(Uri uri) {
        try {
            return Drawable.createFromStream(getContext().getContentResolver().openInputStream(uri), null);
        } catch (Exception e) {
            Log.w(TAG, "Unable to open content: " + uri);
            return null;
        }
    }

    private DrawableFeatureState getDrawableState(int featureId, boolean required) {
        if ((getFeatures() & (MSG_MENU_LONG_PRESS << featureId)) == 0) {
            if (!required) {
                return null;
            }
            throw new RuntimeException("The feature has not been requested");
        }
        DrawableFeatureState[] ar = this.mDrawables;
        if (ar == null || ar.length <= featureId) {
            DrawableFeatureState[] nar = new DrawableFeatureState[featureId + MSG_MENU_LONG_PRESS];
            if (ar != null) {
                System.arraycopy(ar, 0, nar, 0, ar.length);
            }
            ar = nar;
            this.mDrawables = nar;
        }
        DrawableFeatureState st = ar[featureId];
        if (st == null) {
            st = new DrawableFeatureState(featureId);
            ar[featureId] = st;
        }
        return st;
    }

    private PanelFeatureState getPanelState(int featureId, boolean required) {
        return getPanelState(featureId, required, null);
    }

    private PanelFeatureState getPanelState(int featureId, boolean required, PanelFeatureState convertPanelState) {
        if ((getFeatures() & (MSG_MENU_LONG_PRESS << featureId)) == 0) {
            if (!required) {
                return null;
            }
            throw new RuntimeException("The feature has not been requested");
        }
        PanelFeatureState[] ar = this.mPanels;
        if (ar == null || ar.length <= featureId) {
            PanelFeatureState[] nar = new PanelFeatureState[featureId + MSG_MENU_LONG_PRESS];
            if (ar != null) {
                System.arraycopy(ar, 0, nar, 0, ar.length);
            }
            ar = nar;
            this.mPanels = nar;
        }
        PanelFeatureState st = ar[featureId];
        if (st == null) {
            st = convertPanelState != null ? convertPanelState : new PanelFeatureState(featureId);
            ar[featureId] = st;
        }
        return st;
    }

    @Override // android.view.Window
    public final void setChildDrawable(int featureId, Drawable drawable) {
        DrawableFeatureState st = getDrawableState(featureId, true);
        st.child = drawable;
        updateDrawable(featureId, st, SWEEP_OPEN_MENU);
    }

    @Override // android.view.Window
    public final void setChildInt(int featureId, int value) {
        updateInt(featureId, value, SWEEP_OPEN_MENU);
    }

    @Override // android.view.Window
    public boolean isShortcutKey(int keyCode, KeyEvent event) {
        PanelFeatureState st = getPanelState(0, true);
        if (st.menu == null || !st.menu.isShortcutKey(keyCode, event)) {
            return SWEEP_OPEN_MENU;
        }
        return true;
    }

    private void updateDrawable(int featureId, DrawableFeatureState st, boolean fromResume) {
        if (this.mContentParent != null) {
            int featureMask = MSG_MENU_LONG_PRESS << featureId;
            if ((getFeatures() & featureMask) != 0 || fromResume) {
                Drawable drawable = null;
                if (st != null) {
                    drawable = st.child;
                    if (drawable == null) {
                        drawable = st.local;
                    }
                    if (drawable == null) {
                        drawable = st.def;
                    }
                }
                if ((getLocalFeatures() & featureMask) == 0) {
                    if (getContainer() != null) {
                        if (isActive() || fromResume) {
                            getContainer().setChildDrawable(featureId, drawable);
                            return;
                        }
                        return;
                    }
                    return;
                }
                if (st != null) {
                    if (st.cur != drawable || st.curAlpha != st.alpha) {
                        st.cur = drawable;
                        st.curAlpha = st.alpha;
                        onDrawableChanged(featureId, drawable, st.alpha);
                    }
                }
            }
        }
    }

    private void updateInt(int featureId, int value, boolean fromResume) {
        if (this.mContentParent != null) {
            int featureMask = MSG_MENU_LONG_PRESS << featureId;
            if ((getFeatures() & featureMask) != 0 || fromResume) {
                if ((getLocalFeatures() & featureMask) == 0) {
                    if (getContainer() != null) {
                        getContainer().setChildInt(featureId, value);
                        return;
                    }
                    return;
                }
                onIntChanged(featureId, value);
            }
        }
    }

    private ImageView getLeftIconView() {
        if (this.mLeftIconView != null) {
            return this.mLeftIconView;
        }
        if (this.mContentParent == null) {
            installDecor();
        }
        ImageView imageView = (ImageView) findViewById(R.id.KEYCODE_SOFT_SLEEP);
        this.mLeftIconView = imageView;
        return imageView;
    }

    private ProgressBar getCircularProgressBar(boolean shouldInstallDecor) {
        if (this.mCircularProgressBar != null) {
            return this.mCircularProgressBar;
        }
        if (this.mContentParent == null && shouldInstallDecor) {
            installDecor();
        }
        this.mCircularProgressBar = (ProgressBar) findViewById(R.id.action_bar_subtitle);
        this.mCircularProgressBar.setVisibility(MSG_CALL_LONG_PRESS_COMPLETE);
        return this.mCircularProgressBar;
    }

    private ProgressBar getHorizontalProgressBar(boolean shouldInstallDecor) {
        if (this.mHorizontalProgressBar != null) {
            return this.mHorizontalProgressBar;
        }
        if (this.mContentParent == null && shouldInstallDecor) {
            installDecor();
        }
        this.mHorizontalProgressBar = (ProgressBar) findViewById(R.id.action_bar_title);
        this.mHorizontalProgressBar.setVisibility(MSG_CALL_LONG_PRESS_COMPLETE);
        return this.mHorizontalProgressBar;
    }

    private ImageView getRightIconView() {
        if (this.mRightIconView != null) {
            return this.mRightIconView;
        }
        if (this.mContentParent == null) {
            installDecor();
        }
        ImageView imageView = (ImageView) findViewById(R.id.KEYCODE_STAR);
        this.mRightIconView = imageView;
        return imageView;
    }

    private void callOnPanelClosed(int featureId, PanelFeatureState panel, Menu menu) {
        Window.Callback cb = getCallback();
        if (cb != null) {
            if (menu == null) {
                if (panel == null && featureId >= 0 && featureId < this.mPanels.length) {
                    panel = this.mPanels[featureId];
                }
                if (panel != null) {
                    menu = panel.menu;
                }
            }
            if (panel == null || panel.isOpen) {
                cb.onPanelClosed(featureId, menu);
            }
        }
    }

    private boolean launchDefaultSearch() {
        Window.Callback cb = getCallback();
        if (cb == null) {
            return SWEEP_OPEN_MENU;
        }
        sendCloseSystemWindows("search");
        return cb.onSearchRequested();
    }

    @Override // android.view.Window
    public void setVolumeControlStream(int streamType) {
        this.mVolumeControlStreamType = streamType;
    }

    @Override // android.view.Window
    public int getVolumeControlStream() {
        return this.mVolumeControlStreamType;
    }

    private static final class DrawableFeatureState {
        Drawable child;
        Drawable cur;
        Drawable def;
        final int featureId;
        Drawable local;
        int resid;
        Uri uri;
        int alpha = 255;
        int curAlpha = 255;

        DrawableFeatureState(int _featureId) {
            this.featureId = _featureId;
        }
    }

    private static final class PanelFeatureState {
        int background;
        View createdPanelView;
        DecorView decorView;
        int featureId;
        Bundle frozenMenuState;
        int fullBackground;
        int gravity;
        boolean isHandled;
        boolean isInExpandedMode;
        boolean isOpen;
        boolean isPrepared;
        Menu menu;
        public boolean qwertyMode;
        boolean refreshDecorView = PhoneWindow.SWEEP_OPEN_MENU;
        View shownPanelView;
        int windowAnimations;
        int x;
        int y;

        PanelFeatureState(int featureId) {
            this.featureId = featureId;
        }

        void setStyle(Context context) {
            TypedArray a = context.obtainStyledAttributes(com.android.internal.R.styleable.Theme);
            this.background = a.getResourceId(46, 0);
            this.fullBackground = a.getResourceId(47, 0);
            this.windowAnimations = a.getResourceId(93, 0);
            a.recycle();
        }

        void setMenu(Menu menu) {
            this.menu = menu;
            if (this.frozenMenuState != null) {
                ((MenuBuilder) menu).restoreHierarchyState(this.frozenMenuState);
                this.frozenMenuState = null;
            }
        }

        Parcelable onSaveInstanceState() {
            SavedState savedState = new SavedState();
            savedState.featureId = this.featureId;
            savedState.isOpen = this.isOpen;
            savedState.isInExpandedMode = this.isInExpandedMode;
            if (this.menu != null) {
                savedState.menuState = new Bundle();
                this.menu.saveHierarchyState(savedState.menuState);
            }
            return savedState;
        }

        void onRestoreInstanceState(Parcelable state) {
            SavedState savedState = (SavedState) state;
            this.featureId = savedState.featureId;
            this.isOpen = savedState.isOpen;
            this.isInExpandedMode = savedState.isInExpandedMode;
            this.frozenMenuState = savedState.menuState;
            this.menu = null;
            this.createdPanelView = null;
            this.shownPanelView = null;
            this.decorView = null;
        }

        private static class SavedState implements Parcelable {
            public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() { // from class: com.android.internal.policy.impl.PhoneWindow.PanelFeatureState.SavedState.1
                /* JADX WARN: Can't rename method to resolve collision */
                @Override // android.os.Parcelable.Creator
                public SavedState createFromParcel(Parcel in) {
                    return SavedState.readFromParcel(in);
                }

                /* JADX WARN: Can't rename method to resolve collision */
                @Override // android.os.Parcelable.Creator
                public SavedState[] newArray(int size) {
                    return new SavedState[size];
                }
            };
            int featureId;
            boolean isInExpandedMode;
            boolean isOpen;
            Bundle menuState;

            private SavedState() {
            }

            @Override // android.os.Parcelable
            public int describeContents() {
                return 0;
            }

            @Override // android.os.Parcelable
            public void writeToParcel(Parcel dest, int flags) {
                dest.writeInt(this.featureId);
                dest.writeInt(this.isOpen ? PhoneWindow.MSG_MENU_LONG_PRESS : 0);
                dest.writeInt(this.isInExpandedMode ? PhoneWindow.MSG_MENU_LONG_PRESS : 0);
                if (this.isOpen) {
                    dest.writeBundle(this.menuState);
                }
            }

            /* JADX INFO: Access modifiers changed from: private */
            public static SavedState readFromParcel(Parcel source) {
                SavedState savedState = new SavedState();
                savedState.featureId = source.readInt();
                savedState.isOpen = source.readInt() == PhoneWindow.MSG_MENU_LONG_PRESS ? PhoneWindow.MSG_MENU_LONG_PRESS : false;
                savedState.isInExpandedMode = source.readInt() == PhoneWindow.MSG_MENU_LONG_PRESS ? PhoneWindow.MSG_MENU_LONG_PRESS : false;
                if (savedState.isOpen) {
                    savedState.menuState = source.readBundle();
                }
                return savedState;
            }
        }
    }

    private final class ContextMenuCallback implements MenuBuilder.Callback {
        private int mFeatureId;
        private MenuDialogHelper mSubMenuHelper;

        public ContextMenuCallback(int featureId) {
            this.mFeatureId = featureId;
        }

        public void onCloseMenu(MenuBuilder menu, boolean allMenusAreClosing) {
            if (allMenusAreClosing) {
                Window.Callback callback = PhoneWindow.this.getCallback();
                if (callback != null) {
                    callback.onPanelClosed(this.mFeatureId, menu);
                }
                if (menu == PhoneWindow.this.mContextMenu) {
                    PhoneWindow.this.dismissContextMenu();
                }
                if (this.mSubMenuHelper != null) {
                    this.mSubMenuHelper.dismiss();
                    this.mSubMenuHelper = null;
                }
            }
        }

        public void onCloseSubMenu(SubMenuBuilder menu) {
            Window.Callback callback = PhoneWindow.this.getCallback();
            if (callback != null) {
                callback.onPanelClosed(this.mFeatureId, menu.getRootMenu());
            }
        }

        public boolean onMenuItemSelected(MenuBuilder menu, MenuItem item) {
            Window.Callback callback = PhoneWindow.this.getCallback();
            if (callback == null || !callback.onMenuItemSelected(this.mFeatureId, item)) {
                return PhoneWindow.SWEEP_OPEN_MENU;
            }
            return true;
        }

        public void onMenuModeChange(MenuBuilder menu) {
        }

        public boolean onSubMenuSelected(SubMenuBuilder subMenu) {
            subMenu.setCallback(this);
            this.mSubMenuHelper = new MenuDialogHelper(subMenu);
            this.mSubMenuHelper.show((IBinder) null);
            return true;
        }
    }

    void sendCloseSystemWindows() {
        PhoneWindowManager.sendCloseSystemWindows(getContext(), null);
    }

    void sendCloseSystemWindows(String reason) {
        PhoneWindowManager.sendCloseSystemWindows(getContext(), reason);
    }
}
