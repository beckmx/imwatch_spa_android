package com.android.internal.policy.impl;

import android.R;
import android.app.ActivityManager;
import android.app.Dialog;
import android.app.StatusBarManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.TextView;
import java.util.List;

/* loaded from: classes.dex */
public class RecentApplicationsDialog extends Dialog implements View.OnClickListener {
    private static final boolean DBG_FORCE_EMPTY_LIST = false;
    private static final int MAX_RECENT_TASKS = 12;
    private static final int NUM_BUTTONS = 6;
    private static StatusBarManager sStatusBar;
    IntentFilter mBroadcastIntentFilter;
    private BroadcastReceiver mBroadcastReceiver;
    final View[] mButtons;
    private int mIconSize;
    View mNoAppsText;

    public RecentApplicationsDialog(Context context) {
        super(context);
        this.mButtons = new View[NUM_BUTTONS];
        this.mBroadcastIntentFilter = new IntentFilter("android.intent.action.CLOSE_SYSTEM_DIALOGS");
        this.mBroadcastReceiver = new BroadcastReceiver() { // from class: com.android.internal.policy.impl.RecentApplicationsDialog.1
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context2, Intent intent) {
                String action = intent.getAction();
                if ("android.intent.action.CLOSE_SYSTEM_DIALOGS".equals(action)) {
                    String reason = intent.getStringExtra(PhoneWindowManager.SYSTEM_DIALOG_REASON_KEY);
                    if (!PhoneWindowManager.SYSTEM_DIALOG_REASON_RECENT_APPS.equals(reason)) {
                        RecentApplicationsDialog.this.dismiss();
                    }
                }
            }
        };
        Resources resources = context.getResources();
        this.mIconSize = (int) resources.getDimension(R.dimen.app_icon_size);
    }

    @Override // android.app.Dialog
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Context context = getContext();
        if (sStatusBar == null) {
            sStatusBar = (StatusBarManager) context.getSystemService("statusbar");
        }
        Window theWindow = getWindow();
        theWindow.requestFeature(1);
        theWindow.setType(2008);
        theWindow.setFlags(4, 4);
        theWindow.setFlags(131072, 131072);
        theWindow.setTitle("Recents");
        setContentView(R.layout.breadcrumbs_in_fragment);
        this.mButtons[0] = findViewById(R.id.button1);
        this.mButtons[1] = findViewById(R.id.button2);
        this.mButtons[2] = findViewById(R.id.button3);
        this.mButtons[3] = findViewById(R.id.actionUnspecified);
        this.mButtons[4] = findViewById(R.id.action_bar);
        this.mButtons[5] = findViewById(R.id.action_bar_container);
        this.mNoAppsText = findViewById(R.id.actionSend);
        View[] arr$ = this.mButtons;
        for (View b : arr$) {
            b.setOnClickListener(this);
        }
    }

    @Override // android.view.View.OnClickListener
    public void onClick(View v) {
        View[] arr$ = this.mButtons;
        for (View b : arr$) {
            if (b == v) {
                Intent intent = (Intent) b.getTag();
                intent.addFlags(1048576);
                getContext().startActivity(intent);
            }
        }
        dismiss();
    }

    @Override // android.app.Dialog
    public void onStart() {
        super.onStart();
        reloadButtons();
        if (sStatusBar != null) {
            sStatusBar.disable(1);
        }
        getContext().registerReceiver(this.mBroadcastReceiver, this.mBroadcastIntentFilter);
    }

    @Override // android.app.Dialog
    public void onStop() {
        super.onStop();
        View[] arr$ = this.mButtons;
        for (View b : arr$) {
            setButtonAppearance(b, null, null);
            b.setTag(null);
        }
        if (sStatusBar != null) {
            sStatusBar.disable(0);
        }
        getContext().unregisterReceiver(this.mBroadcastReceiver);
    }

    private void reloadButtons() {
        Context context = getContext();
        PackageManager pm = context.getPackageManager();
        ActivityManager am = (ActivityManager) context.getSystemService("activity");
        List<ActivityManager.RecentTaskInfo> recentTasks = am.getRecentTasks(MAX_RECENT_TASKS, 0);
        ResolveInfo homeInfo = pm.resolveActivity(new Intent("android.intent.action.MAIN").addCategory("android.intent.category.HOME"), 0);
        int button = 0;
        int numTasks = recentTasks.size();
        for (int i = 0; i < numTasks && button < NUM_BUTTONS; i++) {
            ActivityManager.RecentTaskInfo info = recentTasks.get(i);
            Intent intent = new Intent(info.baseIntent);
            if (info.origActivity != null) {
                intent.setComponent(info.origActivity);
            }
            if (homeInfo == null || !homeInfo.activityInfo.packageName.equals(intent.getComponent().getPackageName()) || !homeInfo.activityInfo.name.equals(intent.getComponent().getClassName())) {
                intent.setFlags((intent.getFlags() & (-2097153)) | 268435456);
                ResolveInfo resolveInfo = pm.resolveActivity(intent, 0);
                if (resolveInfo != null) {
                    ActivityInfo activityInfo = resolveInfo.activityInfo;
                    String title = activityInfo.loadLabel(pm).toString();
                    Drawable icon = activityInfo.loadIcon(pm);
                    if (title != null && title.length() > 0 && icon != null) {
                        View b = this.mButtons[button];
                        setButtonAppearance(b, title, icon);
                        b.setTag(intent);
                        b.setVisibility(0);
                        b.setPressed(DBG_FORCE_EMPTY_LIST);
                        b.clearFocus();
                        button++;
                    }
                }
            }
        }
        this.mNoAppsText.setVisibility(button == 0 ? 0 : 8);
        while (button < NUM_BUTTONS) {
            this.mButtons[button].setVisibility(8);
            button++;
        }
    }

    private void setButtonAppearance(View theButton, String theTitle, Drawable icon) {
        TextView tv = (TextView) theButton;
        tv.setText(theTitle);
        if (icon != null) {
            icon.setBounds(0, 0, this.mIconSize, this.mIconSize);
        }
        tv.setCompoundDrawables(null, icon, null, null);
    }
}
