package com.android.server.status;

import android.R;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/* loaded from: classes.dex */
class StatusBarIcon {
    private static final int ICON_GAP = 8;
    private static final int ICON_HEIGHT = 25;
    private static final int ICON_WIDTH = 25;
    private static final int INTERVALS_NUMBER = 10;
    IconData mData;
    private AnimatedImageView mImageView;
    private TextView mNumberView;
    private TextView mTextView;
    public View view;
    private int mIntervalsNumberIndex = 0;
    private int[] mBatteryLevelValues = new int[INTERVALS_NUMBER];

    public StatusBarIcon(Context context, IconData data, ViewGroup parent) {
        this.mData = data.m0clone();
        switch (data.type) {
            case 1:
                TextView t = new TextView(context);
                this.mTextView = t;
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -1);
                t.setTextSize(16.0f);
                t.setTextColor(-16777216);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setGravity(19);
                t.setPadding(6, 0, 0, 0);
                t.setLayoutParams(layoutParams);
                t.setText(data.text);
                this.view = t;
                break;
            case 2:
                LayoutInflater inflater = (LayoutInflater) context.getSystemService("layout_inflater");
                View v = inflater.inflate(R.layout.chooser_action_row, parent, false);
                this.view = v;
                AnimatedImageView im = (AnimatedImageView) v.findViewById(R.id.KEYCODE_TV_INPUT_HDMI_2);
                im.setImageDrawable(getIcon(context, data));
                im.setImageLevel(data.iconLevel);
                this.mImageView = im;
                TextView nv = (TextView) v.findViewById(R.id.accessibilitySystemActionTakeScreenshot);
                this.mNumberView = nv;
                if (data.number > 0) {
                    nv.setText("" + data.number);
                    nv.setVisibility(0);
                    break;
                } else {
                    nv.setVisibility(8);
                    break;
                }
        }
    }

    private int calculateAverage(int newLevel) {
        if (this.mIntervalsNumberIndex == INTERVALS_NUMBER) {
            this.mIntervalsNumberIndex = 0;
        }
        this.mBatteryLevelValues[this.mIntervalsNumberIndex] = newLevel;
        int sum = 0;
        for (int i = 0; i < INTERVALS_NUMBER; i++) {
            if (this.mBatteryLevelValues[i] == 0 && i != 0) {
                this.mIntervalsNumberIndex++;
                return sum / i;
            }
            sum += this.mBatteryLevelValues[i];
        }
        this.mIntervalsNumberIndex++;
        return sum / INTERVALS_NUMBER;
    }

    public void update(Context context, IconData data) throws StatusBarException {
        if (this.mData.type != data.type) {
            throw new StatusBarException("status bar entry type can't change");
        }
        switch (data.type) {
            case 1:
                if (!TextUtils.equals(this.mData.text, data.text)) {
                    TextView tv = this.mTextView;
                    tv.setText(data.text);
                    break;
                }
                break;
            case 2:
                if ((this.mData.iconPackage != null && data.iconPackage != null && !this.mData.iconPackage.equals(data.iconPackage)) || this.mData.iconId != data.iconId || this.mData.iconLevel != data.iconLevel) {
                    int value = calculateAverage(data.iconLevel);
                    ImageView im = this.mImageView;
                    im.setImageDrawable(getIcon(context, data));
                    im.setImageLevel(value);
                }
                if (this.mData.number != data.number) {
                    TextView nv = this.mNumberView;
                    if (data.number <= 0) {
                        nv.setText("");
                        break;
                    } else {
                        nv.setText("" + data.number);
                        break;
                    }
                }
                break;
        }
        this.mData.copyFrom(data);
    }

    public void update(int number) {
        if (this.mData.number != number) {
            TextView nv = this.mNumberView;
            if (number > 0) {
                nv.setText("" + number);
            } else {
                nv.setText("");
            }
        }
        this.mData.number = number;
    }

    static Drawable getIcon(Context context, IconData data) {
        Resources r;
        if (data.iconPackage != null) {
            try {
                r = context.getPackageManager().getResourcesForApplication(data.iconPackage);
            } catch (PackageManager.NameNotFoundException ex) {
                Log.e("StatusBar", "Icon package not found: " + data.iconPackage, ex);
                return null;
            }
        } else {
            r = context.getResources();
        }
        try {
            return r.getDrawable(data.iconId);
        } catch (RuntimeException e) {
            Log.w("StatusBar", "Icon not found in " + (data.iconPackage != null ? Integer.valueOf(data.iconId) : "<system>") + ": " + Integer.toHexString(data.iconId));
            return null;
        }
    }

    int getNumber() {
        return this.mData.number;
    }
}
