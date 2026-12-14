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

    public SwipeGestureDetector(Activity activity, List<String> list) {
        this.mContext = activity;
        this.mList = list;
    }

    private float dp2px(int i) {
        return (i * this.mContext.getResources().getDisplayMetrics().density) + 0.5f;
    }

    protected abstract void changeConditions();

    public Activity getContext() {
        return this.mContext;
    }

    public int getCurrentElement() {
        return this.currentElement;
    }

    public List<String> getList() {
        return this.mList;
    }

    @Override // android.view.GestureDetector.SimpleOnGestureListener, android.view.GestureDetector.OnGestureListener
    public boolean onFling(MotionEvent motionEvent, MotionEvent motionEvent2, float f, float f2) {
        try {
            if (Math.abs(motionEvent.getY() - motionEvent2.getY()) <= dp2px(SWIPE_MAX_OFF_PATH)) {
                if (motionEvent.getX() - motionEvent2.getX() <= dp2px(SWIPE_MIN_DISTANCE) || Math.abs(f) <= dp2px(SWIPE_THRESHOLD_VELOCITY)) {
                    if (motionEvent2.getX() - motionEvent.getX() > dp2px(SWIPE_MIN_DISTANCE) && Math.abs(f) > dp2px(SWIPE_THRESHOLD_VELOCITY) && this.currentElement > 0) {
                        this.currentElement--;
                        changeConditions();
                    }
                } else if (this.currentElement < this.mList.size() - 1) {
                    this.currentElement++;
                    changeConditions();
                }
            }
        } catch (Exception e) {
        }
        return false;
    }
}
