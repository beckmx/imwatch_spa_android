package com.android.internal.policy.impl;

import android.R;
import android.app.AlertDialog;
import android.app.StatusBarManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Message;
import android.provider.Settings;
import android.telephony.PhoneStateListener;
import android.telephony.ServiceState;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import com.android.internal.app.ShutdownThread;
import com.google.android.collect.Lists;
import java.util.ArrayList;

/* loaded from: classes.dex */
class GlobalActions implements DialogInterface.OnDismissListener, DialogInterface.OnClickListener {
    private static final int MESSAGE_DISMISS = 0;
    private static final String TAG = "GlobalActions";
    private MyAdapter mAdapter;
    private ToggleAction mAirplaneModeOn;
    private final AudioManager mAudioManager;
    private final Context mContext;
    private AlertDialog mDialog;
    private ArrayList<Action> mItems;
    private ToggleAction mSilentModeToggle;
    private StatusBarManager mStatusBar;
    private boolean mKeyguardShowing = false;
    private boolean mDeviceProvisioned = false;
    private ToggleAction.State mAirplaneState = ToggleAction.State.Off;
    private BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() { // from class: com.android.internal.policy.impl.GlobalActions.4
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if ("android.intent.action.CLOSE_SYSTEM_DIALOGS".equals(action) || "android.intent.action.SCREEN_OFF".equals(action)) {
                String reason = intent.getStringExtra(PhoneWindowManager.SYSTEM_DIALOG_REASON_KEY);
                if (!PhoneWindowManager.SYSTEM_DIALOG_REASON_GLOBAL_ACTIONS.equals(reason)) {
                    GlobalActions.this.mHandler.sendEmptyMessage(GlobalActions.MESSAGE_DISMISS);
                }
            }
        }
    };
    PhoneStateListener mPhoneStateListener = new PhoneStateListener() { // from class: com.android.internal.policy.impl.GlobalActions.5
        @Override // android.telephony.PhoneStateListener
        public void onServiceStateChanged(ServiceState serviceState) {
            boolean inAirplaneMode = serviceState.getState() == 3 ? true : GlobalActions.MESSAGE_DISMISS;
            GlobalActions.this.mAirplaneState = inAirplaneMode ? ToggleAction.State.On : ToggleAction.State.Off;
            GlobalActions.this.mAirplaneModeOn.updateState(GlobalActions.this.mAirplaneState);
            GlobalActions.this.mAdapter.notifyDataSetChanged();
        }
    };
    private Handler mHandler = new Handler() { // from class: com.android.internal.policy.impl.GlobalActions.6
        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            if (msg.what == 0 && GlobalActions.this.mDialog != null) {
                GlobalActions.this.mDialog.dismiss();
            }
        }
    };

    private interface Action {
        View create(Context context, View view, ViewGroup viewGroup, LayoutInflater layoutInflater);

        boolean isEnabled();

        void onPress();

        boolean showBeforeProvisioning();

        boolean showDuringKeyguard();
    }

    public GlobalActions(Context context) {
        this.mContext = context;
        this.mAudioManager = (AudioManager) this.mContext.getSystemService("audio");
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.CLOSE_SYSTEM_DIALOGS");
        filter.addAction("android.intent.action.SCREEN_OFF");
        context.registerReceiver(this.mBroadcastReceiver, filter);
        TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService("phone");
        telephonyManager.listen(this.mPhoneStateListener, 1);
    }

    public void showDialog(boolean keyguardShowing, boolean isDeviceProvisioned) {
        this.mKeyguardShowing = keyguardShowing;
        this.mDeviceProvisioned = isDeviceProvisioned;
        if (this.mDialog == null) {
            this.mStatusBar = (StatusBarManager) this.mContext.getSystemService("statusbar");
            this.mDialog = createDialog();
        }
        prepareDialog();
        this.mStatusBar.disable(1);
        this.mDialog.show();
    }

    private AlertDialog createDialog() {
        this.mSilentModeToggle = new ToggleAction(R.drawable.ic_lock_silent_mode, R.drawable.ic_lock_silent_mode_off, R.string.accessibility_system_action_hardware_a11y_shortcut_label, R.string.accessibility_system_action_headset_hook_label, R.string.accessibility_system_action_home_label) { // from class: com.android.internal.policy.impl.GlobalActions.1
            @Override // com.android.internal.policy.impl.GlobalActions.ToggleAction
            void onToggle(boolean on) {
                GlobalActions.this.mAudioManager.setRingerMode(on ? GlobalActions.MESSAGE_DISMISS : 2);
            }

            @Override // com.android.internal.policy.impl.GlobalActions.Action
            public boolean showDuringKeyguard() {
                return true;
            }

            @Override // com.android.internal.policy.impl.GlobalActions.Action
            public boolean showBeforeProvisioning() {
                return false;
            }
        };
        this.mAirplaneModeOn = new ToggleAction(R.drawable.btn_default_disabled_holo, R.drawable.btn_default_disabled_holo_dark, R.string.accessibility_system_action_lock_screen_label, R.string.accessibility_system_action_notifications_label, R.string.accessibility_system_action_on_screen_a11y_shortcut_chooser_label) { // from class: com.android.internal.policy.impl.GlobalActions.2
            @Override // com.android.internal.policy.impl.GlobalActions.ToggleAction
            void onToggle(boolean on) {
                Settings.System.putInt(GlobalActions.this.mContext.getContentResolver(), "airplane_mode_on", on ? 1 : GlobalActions.MESSAGE_DISMISS);
                Intent intent = new Intent("android.intent.action.AIRPLANE_MODE");
                intent.putExtra("state", on);
                GlobalActions.this.mContext.sendBroadcast(intent);
            }

            @Override // com.android.internal.policy.impl.GlobalActions.ToggleAction
            protected void changeStateFromPress(boolean buttonOn) {
                this.mState = buttonOn ? ToggleAction.State.TurningOn : ToggleAction.State.TurningOff;
                GlobalActions.this.mAirplaneState = this.mState;
            }

            @Override // com.android.internal.policy.impl.GlobalActions.Action
            public boolean showDuringKeyguard() {
                return true;
            }

            @Override // com.android.internal.policy.impl.GlobalActions.Action
            public boolean showBeforeProvisioning() {
                return false;
            }
        };
        this.mItems = Lists.newArrayList(new Action[]{this.mSilentModeToggle, this.mAirplaneModeOn, new SinglePressAction(R.drawable.ic_lock_power_off, R.string.accessibility_system_action_dpad_up_label) { // from class: com.android.internal.policy.impl.GlobalActions.3
            @Override // com.android.internal.policy.impl.GlobalActions.SinglePressAction, com.android.internal.policy.impl.GlobalActions.Action
            public void onPress() {
                ShutdownThread.shutdown(GlobalActions.this.mContext, false);
            }

            @Override // com.android.internal.policy.impl.GlobalActions.Action
            public boolean showDuringKeyguard() {
                return true;
            }

            @Override // com.android.internal.policy.impl.GlobalActions.Action
            public boolean showBeforeProvisioning() {
                return true;
            }
        }});
        this.mAdapter = new MyAdapter();
        AlertDialog.Builder ab = new AlertDialog.Builder(this.mContext);
        ab.setAdapter(this.mAdapter, this).setInverseBackgroundForced(true).setTitle(R.string.accessibility_system_action_dpad_left_label);
        AlertDialog dialog = ab.create();
        dialog.getWindow().setType(2008);
        dialog.getWindow().setFlags(2, 2);
        WindowManager.LayoutParams params = dialog.getWindow().getAttributes();
        params.dimAmount = 0.625f;
        dialog.getWindow().setAttributes(params);
        dialog.setOnDismissListener(this);
        return dialog;
    }

    private void prepareDialog() {
        boolean silentModeOn = this.mAudioManager.getRingerMode() != 2 ? true : MESSAGE_DISMISS;
        this.mSilentModeToggle.updateState(silentModeOn ? ToggleAction.State.On : ToggleAction.State.Off);
        this.mAirplaneModeOn.updateState(this.mAirplaneState);
        this.mAdapter.notifyDataSetChanged();
        if (this.mKeyguardShowing) {
            this.mDialog.getWindow().setType(2009);
        } else {
            this.mDialog.getWindow().setType(2008);
        }
    }

    @Override // android.content.DialogInterface.OnDismissListener
    public void onDismiss(DialogInterface dialog) {
        this.mStatusBar.disable(MESSAGE_DISMISS);
    }

    @Override // android.content.DialogInterface.OnClickListener
    public void onClick(DialogInterface dialog, int which) {
        dialog.dismiss();
        this.mAdapter.getItem(which).onPress();
    }

    private class MyAdapter extends BaseAdapter {
        private MyAdapter() {
        }

        @Override // android.widget.Adapter
        public int getCount() {
            int count = GlobalActions.MESSAGE_DISMISS;
            for (int i = GlobalActions.MESSAGE_DISMISS; i < GlobalActions.this.mItems.size(); i++) {
                Action action = (Action) GlobalActions.this.mItems.get(i);
                if ((!GlobalActions.this.mKeyguardShowing || action.showDuringKeyguard()) && (GlobalActions.this.mDeviceProvisioned || action.showBeforeProvisioning())) {
                    count++;
                }
            }
            return count;
        }

        @Override // android.widget.BaseAdapter, android.widget.ListAdapter
        public boolean isEnabled(int position) {
            return getItem(position).isEnabled();
        }

        @Override // android.widget.BaseAdapter, android.widget.ListAdapter
        public boolean areAllItemsEnabled() {
            return false;
        }

        @Override // android.widget.Adapter
        public Action getItem(int position) {
            int filteredPos = GlobalActions.MESSAGE_DISMISS;
            for (int i = GlobalActions.MESSAGE_DISMISS; i < GlobalActions.this.mItems.size(); i++) {
                Action action = (Action) GlobalActions.this.mItems.get(i);
                if ((!GlobalActions.this.mKeyguardShowing || action.showDuringKeyguard()) && (GlobalActions.this.mDeviceProvisioned || action.showBeforeProvisioning())) {
                    if (filteredPos == position) {
                        return action;
                    }
                    filteredPos++;
                }
            }
            throw new IllegalArgumentException("position " + position + " out of range of showable actions, filtered count = = " + getCount() + ", keyguardshowing=" + GlobalActions.this.mKeyguardShowing + ", provisioned=" + GlobalActions.this.mDeviceProvisioned);
        }

        @Override // android.widget.Adapter
        public long getItemId(int position) {
            return position;
        }

        @Override // android.widget.Adapter
        public View getView(int position, View convertView, ViewGroup parent) {
            Action action = getItem(position);
            return action.create(GlobalActions.this.mContext, convertView, parent, LayoutInflater.from(GlobalActions.this.mContext));
        }
    }

    private static abstract class SinglePressAction implements Action {
        private final int mIconResId;
        private final int mMessageResId;

        @Override // com.android.internal.policy.impl.GlobalActions.Action
        public abstract void onPress();

        protected SinglePressAction(int iconResId, int messageResId) {
            this.mIconResId = iconResId;
            this.mMessageResId = messageResId;
        }

        @Override // com.android.internal.policy.impl.GlobalActions.Action
        public boolean isEnabled() {
            return true;
        }

        @Override // com.android.internal.policy.impl.GlobalActions.Action
        public View create(Context context, View convertView, ViewGroup parent, LayoutInflater inflater) {
            View v = convertView != null ? convertView : inflater.inflate(R.layout.activity_chooser_view, parent, false);
            ImageView icon = (ImageView) v.findViewById(R.id.icon);
            TextView messageView = (TextView) v.findViewById(R.id.message);
            v.findViewById(R.id.KEYCODE_TV_NETWORK).setVisibility(8);
            icon.setImageDrawable(context.getResources().getDrawable(this.mIconResId));
            messageView.setText(this.mMessageResId);
            return v;
        }
    }

    private static abstract class ToggleAction implements Action {
        private final int mDisabledIconResid;
        private final int mDisabledStatusMessageResId;
        private final int mEnabledIconResId;
        private final int mEnabledStatusMessageResId;
        private final int mMessageResId;
        protected State mState = State.Off;

        abstract void onToggle(boolean z);

        enum State {
            Off(false),
            TurningOn(true),
            TurningOff(true),
            On(false);

            private final boolean inTransition;

            State(boolean intermediate) {
                this.inTransition = intermediate;
            }

            public boolean inTransition() {
                return this.inTransition;
            }
        }

        public ToggleAction(int enabledIconResId, int disabledIconResid, int essage, int enabledStatusMessageResId, int disabledStatusMessageResId) {
            this.mEnabledIconResId = enabledIconResId;
            this.mDisabledIconResid = disabledIconResid;
            this.mMessageResId = essage;
            this.mEnabledStatusMessageResId = enabledStatusMessageResId;
            this.mDisabledStatusMessageResId = disabledStatusMessageResId;
        }

        @Override // com.android.internal.policy.impl.GlobalActions.Action
        public View create(Context context, View convertView, ViewGroup parent, LayoutInflater inflater) {
            View v = convertView != null ? convertView : inflater.inflate(R.layout.activity_chooser_view, parent, false);
            ImageView icon = (ImageView) v.findViewById(R.id.icon);
            TextView messageView = (TextView) v.findViewById(R.id.message);
            TextView statusView = (TextView) v.findViewById(R.id.KEYCODE_TV_NETWORK);
            messageView.setText(this.mMessageResId);
            boolean on = (this.mState == State.On || this.mState == State.TurningOn) ? true : GlobalActions.MESSAGE_DISMISS;
            icon.setImageDrawable(context.getResources().getDrawable(on ? this.mEnabledIconResId : this.mDisabledIconResid));
            statusView.setText(on ? this.mEnabledStatusMessageResId : this.mDisabledStatusMessageResId);
            statusView.setVisibility(GlobalActions.MESSAGE_DISMISS);
            boolean enabled = isEnabled();
            messageView.setEnabled(enabled);
            statusView.setEnabled(enabled);
            icon.setEnabled(enabled);
            v.setEnabled(enabled);
            return v;
        }

        @Override // com.android.internal.policy.impl.GlobalActions.Action
        public final void onPress() {
            if (this.mState.inTransition()) {
                Log.w(GlobalActions.TAG, "shouldn't be able to toggle when in transition");
                return;
            }
            boolean nowOn = this.mState != State.On ? true : GlobalActions.MESSAGE_DISMISS;
            onToggle(nowOn);
            changeStateFromPress(nowOn);
        }

        @Override // com.android.internal.policy.impl.GlobalActions.Action
        public boolean isEnabled() {
            return !this.mState.inTransition();
        }

        protected void changeStateFromPress(boolean buttonOn) {
            this.mState = buttonOn ? State.On : State.Off;
        }

        public void updateState(State state) {
            this.mState = state;
        }
    }
}
