package it.kynetics.imwatch.gesture.swipe;

import android.app.Activity;
import android.view.GestureDetector;
import android.view.MotionEvent;
import java.util.List;

/* loaded from: classes.dex */
public abstract class SwipeGestureDetector extends GestureDetector.SimpleOnGestureListener {
    private static final int SWIPE_MAX_OFF_PATH = 50;
    private static final int SWIPE_MIN_DISTANCE = 100;
    private static final int SWIPE_THRESHOLD_VELOCITY = 150;
    private int currentElement = 0;
    private Activity mContext;
    private List<String> mList;

    protected abstract void changeConditions();

    public SwipeGestureDetector(Activity mContext, List<String> mList) {
        this.mContext = mContext;
        this.mList = mList;
    }

    @Override // android.view.GestureDetector.SimpleOnGestureListener, android.view.GestureDetector.OnGestureListener
    public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
        try {
            if (Math.abs(e1.getY() - e2.getY()) <= dp2px(SWIPE_MAX_OFF_PATH)) {
                if (e1.getX() - e2.getX() > dp2px(SWIPE_MIN_DISTANCE) && Math.abs(velocityX) > dp2px(SWIPE_THRESHOLD_VELOCITY)) {
                    if (this.currentElement < this.mList.size() - 1) {
                        this.currentElement++;
                        changeConditions();
                    }
                } else if (e2.getX() - e1.getX() > dp2px(SWIPE_MIN_DISTANCE) && Math.abs(velocityX) > dp2px(SWIPE_THRESHOLD_VELOCITY) && this.currentElement > 0) {
                    this.currentElement--;
                    changeConditions();
                }
            }
        } catch (Exception e) {
        }
        return false;
    }

    private float dp2px(int dip) {
        float scale = this.mContext.getResources().getDisplayMetrics().density;
        return (dip * scale) + 0.5f;
    }

    public int getCurrentElement() {
        return this.currentElement;
    }

    public Activity getContext() {
        return this.mContext;
    }

    public List<String> getList() {
        return this.mList;
    }
}
