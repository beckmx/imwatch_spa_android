package com.android.server;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.view.View;
import android.view.WindowManager;
import android.view.WindowManagerImpl;
import com.android.server.ProcessStats;

/* loaded from: classes.dex */
public class LoadAverageService extends Service {
    private View mView;

    private static final class Stats extends ProcessStats {
        String mLoadText;
        int mLoadWidth;
        private final Paint mPaint;

        Stats(Paint paint) {
            super(false);
            this.mPaint = paint;
        }

        @Override // com.android.server.ProcessStats
        public void onLoadChanged(float load1, float load5, float load15) {
            this.mLoadText = load1 + " / " + load5 + " / " + load15;
            this.mLoadWidth = (int) this.mPaint.measureText(this.mLoadText);
        }

        @Override // com.android.server.ProcessStats
        public int onMeasureProcessName(String name) {
            return (int) this.mPaint.measureText(name);
        }
    }

    private class LoadView extends View {
        private Paint mAddedPaint;
        private float mAscent;
        private int mFH;
        private Handler mHandler;
        private Paint mIrqPaint;
        private Paint mLoadPaint;
        private int mNeededHeight;
        private int mNeededWidth;
        private Paint mRemovedPaint;
        private Paint mShadow2Paint;
        private Paint mShadowPaint;
        private final Stats mStats;
        private Paint mSystemPaint;
        private Paint mUserPaint;

        LoadView(Context c) {
            super(c);
            this.mHandler = new Handler() { // from class: com.android.server.LoadAverageService.LoadView.1
                @Override // android.os.Handler
                public void handleMessage(Message msg) {
                    if (msg.what == 1) {
                        LoadView.this.mStats.update();
                        LoadView.this.updateDisplay();
                        Message m = obtainMessage(1);
                        sendMessageDelayed(m, 2000L);
                    }
                }
            };
            setPadding(4, 4, 4, 4);
            this.mLoadPaint = new Paint();
            this.mLoadPaint.setAntiAlias(true);
            this.mLoadPaint.setTextSize(10.0f);
            this.mLoadPaint.setARGB(255, 255, 255, 255);
            this.mAddedPaint = new Paint();
            this.mAddedPaint.setAntiAlias(true);
            this.mAddedPaint.setTextSize(10.0f);
            this.mAddedPaint.setARGB(255, 128, 255, 128);
            this.mRemovedPaint = new Paint();
            this.mRemovedPaint.setAntiAlias(true);
            this.mRemovedPaint.setStrikeThruText(true);
            this.mRemovedPaint.setTextSize(10.0f);
            this.mRemovedPaint.setARGB(255, 255, 128, 128);
            this.mShadowPaint = new Paint();
            this.mShadowPaint.setAntiAlias(true);
            this.mShadowPaint.setTextSize(10.0f);
            this.mShadowPaint.setARGB(192, 0, 0, 0);
            this.mLoadPaint.setShadowLayer(4.0f, 0.0f, 0.0f, -16777216);
            this.mShadow2Paint = new Paint();
            this.mShadow2Paint.setAntiAlias(true);
            this.mShadow2Paint.setTextSize(10.0f);
            this.mShadow2Paint.setARGB(192, 0, 0, 0);
            this.mLoadPaint.setShadowLayer(2.0f, 0.0f, 0.0f, -16777216);
            this.mIrqPaint = new Paint();
            this.mIrqPaint.setARGB(128, 0, 0, 255);
            this.mIrqPaint.setShadowLayer(2.0f, 0.0f, 0.0f, -16777216);
            this.mSystemPaint = new Paint();
            this.mSystemPaint.setARGB(128, 255, 0, 0);
            this.mSystemPaint.setShadowLayer(2.0f, 0.0f, 0.0f, -16777216);
            this.mUserPaint = new Paint();
            this.mUserPaint.setARGB(128, 0, 255, 0);
            this.mSystemPaint.setShadowLayer(2.0f, 0.0f, 0.0f, -16777216);
            this.mAscent = this.mLoadPaint.ascent();
            float descent = this.mLoadPaint.descent();
            this.mFH = (int) ((descent - this.mAscent) + 0.5f);
            this.mStats = new Stats(this.mLoadPaint);
            this.mStats.init();
            updateDisplay();
        }

        @Override // android.view.View
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            this.mHandler.sendEmptyMessage(1);
        }

        @Override // android.view.View
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            this.mHandler.removeMessages(1);
        }

        @Override // android.view.View
        protected void onMeasure(int widthMeasureSpect, int heightMeasureSpec) {
            setMeasuredDimension(this.mNeededWidth, this.mNeededHeight);
        }

        @Override // android.view.View
        public void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int W = getWidth();
            Stats stats = this.mStats;
            int userTime = stats.getLastUserTime();
            int systemTime = stats.getLastSystemTime();
            int iowaitTime = stats.getLastIoWaitTime();
            int irqTime = stats.getLastIrqTime();
            int softIrqTime = stats.getLastSoftIrqTime();
            int idleTime = stats.getLastIdleTime();
            int totalTime = userTime + systemTime + iowaitTime + irqTime + softIrqTime + idleTime;
            if (totalTime != 0) {
                int userW = (userTime * W) / totalTime;
                int systemW = (systemTime * W) / totalTime;
                int irqW = (((iowaitTime + irqTime) + softIrqTime) * W) / totalTime;
                int x = W - this.mPaddingRight;
                int top = this.mPaddingTop + 2;
                int bottom = (this.mPaddingTop + this.mFH) - 2;
                if (irqW > 0) {
                    canvas.drawRect(x - irqW, top, x, bottom, this.mIrqPaint);
                    x -= irqW;
                }
                if (systemW > 0) {
                    canvas.drawRect(x - systemW, top, x, bottom, this.mSystemPaint);
                    x -= systemW;
                }
                if (userW > 0) {
                    canvas.drawRect(x - userW, top, x, bottom, this.mUserPaint);
                    int i = x - userW;
                }
                int y = this.mPaddingTop - ((int) this.mAscent);
                canvas.drawText(stats.mLoadText, ((W - this.mPaddingRight) - stats.mLoadWidth) - 1, y - 1, this.mShadowPaint);
                canvas.drawText(stats.mLoadText, ((W - this.mPaddingRight) - stats.mLoadWidth) - 1, y + 1, this.mShadowPaint);
                canvas.drawText(stats.mLoadText, ((W - this.mPaddingRight) - stats.mLoadWidth) + 1, y - 1, this.mShadow2Paint);
                canvas.drawText(stats.mLoadText, ((W - this.mPaddingRight) - stats.mLoadWidth) + 1, y + 1, this.mShadow2Paint);
                canvas.drawText(stats.mLoadText, (W - this.mPaddingRight) - stats.mLoadWidth, y, this.mLoadPaint);
                int N = stats.countWorkingStats();
                for (int i2 = 0; i2 < N; i2++) {
                    ProcessStats.Stats st = stats.getWorkingStats(i2);
                    y += this.mFH;
                    top += this.mFH;
                    bottom += this.mFH;
                    int userW2 = (st.rel_utime * W) / totalTime;
                    int systemW2 = (st.rel_stime * W) / totalTime;
                    int x2 = W - this.mPaddingRight;
                    if (systemW2 > 0) {
                        canvas.drawRect(x2 - systemW2, top, x2, bottom, this.mSystemPaint);
                        x2 -= systemW2;
                    }
                    if (userW2 > 0) {
                        canvas.drawRect(x2 - userW2, top, x2, bottom, this.mUserPaint);
                        int i3 = x2 - userW2;
                    }
                    canvas.drawText(st.name, ((W - this.mPaddingRight) - st.nameWidth) - 1, y - 1, this.mShadowPaint);
                    canvas.drawText(st.name, ((W - this.mPaddingRight) - st.nameWidth) - 1, y + 1, this.mShadowPaint);
                    canvas.drawText(st.name, ((W - this.mPaddingRight) - st.nameWidth) + 1, y - 1, this.mShadow2Paint);
                    canvas.drawText(st.name, ((W - this.mPaddingRight) - st.nameWidth) + 1, y + 1, this.mShadow2Paint);
                    Paint p = this.mLoadPaint;
                    if (st.added) {
                        p = this.mAddedPaint;
                    }
                    if (st.removed) {
                        p = this.mRemovedPaint;
                    }
                    canvas.drawText(st.name, (W - this.mPaddingRight) - st.nameWidth, y, p);
                }
            }
        }

        void updateDisplay() {
            Stats stats = this.mStats;
            int NW = stats.countWorkingStats();
            int maxWidth = stats.mLoadWidth;
            for (int i = 0; i < NW; i++) {
                ProcessStats.Stats st = stats.getWorkingStats(i);
                if (st.nameWidth > maxWidth) {
                    maxWidth = st.nameWidth;
                }
            }
            int neededWidth = this.mPaddingLeft + this.mPaddingRight + maxWidth;
            int neededHeight = this.mPaddingTop + this.mPaddingBottom + (this.mFH * (NW + 1));
            if (neededWidth != this.mNeededWidth || neededHeight != this.mNeededHeight) {
                this.mNeededWidth = neededWidth;
                this.mNeededHeight = neededHeight;
                requestLayout();
                return;
            }
            invalidate();
        }
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        this.mView = new LoadView(this);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(-2, -2, 2006, 24, -3);
        params.gravity = 53;
        params.setTitle("Load Average");
        WindowManagerImpl wm = (WindowManagerImpl) getSystemService("window");
        wm.addView(this.mView, params);
    }

    @Override // android.app.Service
    public void onDestroy() {
        super.onDestroy();
        ((WindowManagerImpl) getSystemService("window")).removeView(this.mView);
        this.mView = null;
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }
}
