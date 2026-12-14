package com.android.server.status;

import android.R;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/* loaded from: classes.dex */
public class StatusBarView extends FrameLayout {
    private static final String TAG = "StatusBarView";
    FixedSizeDrawable mBackground;
    View mDate;
    ViewGroup mNotificationIcons;
    StatusBarService mService;
    int mStartX;
    int mStartY;
    ViewGroup mStatusIcons;
    boolean mTracking;

    public StatusBarView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override // android.view.View
    protected void onFinishInflate() {
        super.onFinishInflate();
        this.mNotificationIcons = (ViewGroup) findViewById(R.id.add);
        this.mStatusIcons = (ViewGroup) findViewById(R.id.addToDictionaryButton);
        this.mDate = findViewById(R.id.accessibilityActionShowTextSuggestions);
        this.mBackground = new FixedSizeDrawable(this.mDate.getBackground());
        this.mBackground.setFixedBounds(0, 0, 0, 0);
        this.mDate.setBackgroundDrawable(this.mBackground);
    }

    @Override // android.view.ViewGroup, android.view.View
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        this.mService.onBarViewAttached();
    }

    @Override // android.view.View
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        this.mService.updateExpandedViewPos(-10000);
    }

    @Override // android.widget.FrameLayout, android.view.ViewGroup, android.view.View
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int oldDateRight = this.mDate.getRight();
        int newDateRight = getDateSize(this.mNotificationIcons, oldDateRight, getViewOffset(this.mNotificationIcons));
        if (newDateRight < 0) {
            int offset = getViewOffset(this.mStatusIcons);
            if (oldDateRight < offset) {
                newDateRight = oldDateRight;
            } else {
                newDateRight = getDateSize(this.mStatusIcons, oldDateRight, offset);
                if (newDateRight < 0) {
                    newDateRight = r;
                }
            }
        }
        int max = r - getPaddingRight();
        if (newDateRight > max) {
            newDateRight = max;
        }
        this.mDate.layout(this.mDate.getLeft(), this.mDate.getTop(), newDateRight, this.mDate.getBottom());
        this.mBackground.setFixedBounds(-this.mDate.getLeft(), -this.mDate.getTop(), r - l, b - t);
    }

    private int getViewOffset(View v) {
        int offset = 0;
        while (v != this) {
            offset += v.getLeft();
            Object parent = v.getParent();
            if (v instanceof View) {
                v = (View) parent;
            } else {
                throw new RuntimeException(v + " is not a child of " + this);
            }
        }
        return offset;
    }

    private int getDateSize(ViewGroup g, int w, int offset) {
        int N = g.getChildCount();
        for (int i = 0; i < N; i++) {
            View v = g.getChildAt(i);
            int l = v.getLeft() + offset;
            int r = v.getRight() + offset;
            if (w >= l && w <= r) {
                return r;
            }
        }
        return -1;
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != 0) {
            this.mService.interceptTouchEvent(event);
            return true;
        }
        return true;
    }

    @Override // android.view.ViewGroup
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (this.mService.interceptTouchEvent(event)) {
            return true;
        }
        return super.onInterceptTouchEvent(event);
    }
}
