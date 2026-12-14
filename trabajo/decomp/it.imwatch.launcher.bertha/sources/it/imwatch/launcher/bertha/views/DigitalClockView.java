package it.imwatch.launcher.bertha.views;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.database.ContentObserver;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Handler;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;
import android.widget.Toast;
import it.imwatch.common.RTLTextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.R;
import it.imwatch.launcher.bertha.utils.AppInfo;
import java.util.Calendar;
import java.util.TimeZone;

/* loaded from: classes.dex */
public class DigitalClockView extends RTLTextView implements View.OnClickListener {
    private static final String DATE = "EEEE, dd MMMM";
    private static final String DATE_EN = "EEEE, MMMM dd";
    private static final String M12 = "hh:mm";
    private static final String M24 = "kk:mm";
    public static final int QUICK_APP_ID = 3;
    private AppInfo mAppInfo;
    private Calendar mCalendar;
    private final Context mContext;
    private String mFormat;
    private final BroadcastReceiver mIntentReceiver;
    private static final String TAG = DigitalClockView.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    private class FormatChangeObserver extends ContentObserver {
        public FormatChangeObserver() {
            super(new Handler());
        }

        @Override // android.database.ContentObserver
        public void onChange(boolean z) {
            DigitalClockView.this.mCalendar = Calendar.getInstance();
            DigitalClockView.this.setFormat();
        }
    }

    public DigitalClockView(Context context) {
        this(context, null);
    }

    public DigitalClockView(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        this.mIntentReceiver = new BroadcastReceiver() { // from class: it.imwatch.launcher.bertha.views.DigitalClockView.1
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context2, Intent intent) {
                if (intent.getAction().equals("android.intent.action.TIMEZONE_CHANGED")) {
                    String stringExtra = intent.getStringExtra("time-zone");
                    DigitalClockView.this.mCalendar = Calendar.getInstance(TimeZone.getTimeZone(stringExtra));
                }
                DigitalClockView.this.updateClock();
            }
        };
        this.mContext = context;
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction("android.intent.action.TIME_TICK");
        intentFilter.addAction("android.intent.action.TIME_SET");
        intentFilter.addAction("android.intent.action.CONFIGURATION_CHANGED");
        intentFilter.addAction("android.intent.action.TIMEZONE_CHANGED");
        intentFilter.addAction("android.intent.action.DATE_CHANGED");
        this.mContext.registerReceiver(this.mIntentReceiver, intentFilter, null, new Handler());
        initClock();
        setClickable(true);
        setOnClickListener(this);
    }

    private void initClock() {
        if (this.mCalendar == null) {
            this.mCalendar = Calendar.getInstance();
        }
        getContext().getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, new FormatChangeObserver());
        setFormat();
        if (getInputType() == 20) {
            setTypeface(Typeface.createFromAsset(this.mContext.getAssets(), "Roboto-Regular.ttf"));
        } else {
            setTypeface(Typeface.createFromAsset(this.mContext.getAssets(), "Roboto-Light.ttf"));
        }
        updateClock();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setFormat() {
        if (getInputType() == 36) {
            this.mFormat = DateFormat.is24HourFormat(this.mContext) ? M24 : M12;
        } else if (getInputType() == 20) {
            this.mFormat = new String(DateFormat.getDateFormatOrder(this.mContext)).startsWith("M") ? DATE_EN : DATE;
        }
        updateClock();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateClock() {
        this.mCalendar.setTimeInMillis(System.currentTimeMillis());
        if (getInputType() == 20) {
            setRTLText((String) DateFormat.format(this.mFormat, this.mCalendar), false);
        } else {
            setRTLText(DateFormat.format(this.mFormat, this.mCalendar), false);
        }
    }

    @Override // android.view.View.OnClickListener
    public void onClick(View view) {
        if (getInputType() == 20) {
            return;
        }
        try {
            ActivityInfo activityInfo = this.mAppInfo.getResolveInfo().activityInfo;
            ComponentName componentName = new ComponentName(activityInfo.packageName, activityInfo.name);
            Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
            intent.addCategory("android.intent.category.LAUNCHER");
            intent.setComponent(componentName);
            intent.setFlags(335544320);
            if (VERBOSE) {
                Log.d(TAG, "Starting the required app. Intent:\n\t> " + intent.toString());
            }
            getContext().startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(getContext(), R.string.activity_not_found, 0).show();
        }
    }

    @Override // android.view.View
    protected void onDetachedFromWindow() {
        this.mContext.unregisterReceiver(this.mIntentReceiver);
        super.onDetachedFromWindow();
    }

    public void setAppInfo(AppInfo appInfo) {
        if (VERBOSE) {
            Log.v(TAG, "Setting new AppInfo.");
        }
        if (appInfo == null) {
            throw new NullPointerException("The AppInfo must not be null");
        }
        this.mAppInfo = appInfo;
    }
}
