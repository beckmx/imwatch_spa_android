package com.android.server.status;

import android.content.Context;
import android.os.Handler;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

/* loaded from: classes.dex */
public class IconMerger extends LinearLayout {
    private Handler mBugWorkaroundHandler;
    private int mBugWorkaroundNumber;
    private Runnable mBugWorkaroundRunnable;
    StatusBarIcon moreIcon;
    StatusBarService service;

    public IconMerger(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.mBugWorkaroundHandler = new Handler();
        this.mBugWorkaroundRunnable = new Runnable() { // from class: com.android.server.status.IconMerger.1
            @Override // java.lang.Runnable
            public void run() {
                IconMerger.this.moreIcon.update(IconMerger.this.mBugWorkaroundNumber);
                IconMerger.this.moreIcon.view.invalidate();
            }
        };
    }

    @Override // android.widget.LinearLayout, android.view.ViewGroup, android.view.View
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int maxWidth = r - l;
        int N = getChildCount();
        int fitRight = -1;
        int i = N - 1;
        while (true) {
            if (i < 0) {
                break;
            }
            View child = getChildAt(i);
            if (child.getVisibility() != 8) {
                fitRight = child.getRight();
                break;
            }
            i--;
        }
        View moreView = null;
        int fitLeft = -1;
        int startIndex = -1;
        int i2 = 0;
        while (true) {
            if (i2 >= N) {
                break;
            }
            View child2 = getChildAt(i2);
            if (17301625 == child2.getId()) {
                moreView = child2;
                startIndex = i2 + 1;
            } else if (child2.getVisibility() != 8) {
                fitLeft = child2.getLeft();
                break;
            }
            i2++;
        }
        if (moreView == null || startIndex < 0) {
            throw new RuntimeException("Status Bar / IconMerger moreView == null");
        }
        int adjust = 0;
        if (fitRight - fitLeft <= maxWidth) {
            adjust = fitLeft - moreView.getLeft();
            fitLeft -= adjust;
            fitRight -= adjust;
            moreView.layout(0, moreView.getTop(), 0, moreView.getBottom());
        }
        int extra = fitRight - r;
        int shift = -1;
        int breakingPoint = fitLeft + extra + adjust;
        int number = 0;
        for (int i3 = startIndex; i3 < N; i3++) {
            View child3 = getChildAt(i3);
            if (child3.getVisibility() != 8) {
                int childLeft = child3.getLeft();
                int childRight = child3.getRight();
                if (childLeft < breakingPoint) {
                    child3.layout(0, child3.getTop(), 0, child3.getBottom());
                    int n = this.service.getIconNumberForView(child3);
                    if (n == 0) {
                        number++;
                    } else if (n > 0) {
                        number += n;
                    }
                } else {
                    if (shift < 0) {
                        shift = childLeft - fitLeft;
                    }
                    child3.layout(childLeft - shift, child3.getTop(), childRight - shift, child3.getBottom());
                }
            }
        }
        this.mBugWorkaroundNumber = number;
        this.mBugWorkaroundHandler.post(this.mBugWorkaroundRunnable);
    }
}
