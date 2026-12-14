package com.android.server.status;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;

/* loaded from: classes.dex */
public class ExpandedView extends LinearLayout {
    final Display mDisplay;
    int mMaxHeight;
    int mPrevHeight;
    StatusBarService mService;
    int mStartX;
    int mStartY;
    boolean mTracking;

    public ExpandedView(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.mMaxHeight = 0;
        this.mPrevHeight = -1;
        this.mDisplay = ((WindowManager) context.getSystemService("window")).getDefaultDisplay();
    }

    @Override // android.view.View
    protected void onFinishInflate() {
        super.onFinishInflate();
    }

    @Override // android.view.View
    public int getSuggestedMinimumHeight() {
        return 0;
    }

    @Override // android.widget.LinearLayout, android.view.View
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, View.MeasureSpec.makeMeasureSpec(this.mMaxHeight, Integer.MIN_VALUE));
    }

    @Override // android.widget.LinearLayout, android.view.ViewGroup, android.view.View
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int height = bottom - top;
        if (height != this.mPrevHeight) {
            this.mPrevHeight = height;
            this.mService.updateExpandedViewPos(-10000);
        }
    }

    void setMaxHeight(int h) {
        if (h != this.mMaxHeight) {
            this.mMaxHeight = h;
            requestLayout();
        }
    }
}
