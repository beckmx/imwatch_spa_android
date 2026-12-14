package com.android.server.status;

import android.R;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageSwitcher;
import android.widget.TextSwitcher;
import android.widget.TextView;
import java.util.ArrayList;

/* loaded from: classes.dex */
abstract class Ticker {
    static final int TICKER_SEGMENT_ACTIVITY_LABEL_TYPE = 1;
    private static final int TICKER_SEGMENT_DELAY = 3000;
    static final int TICKER_SEGMENT_NOTIFICATION_TYPE = 0;
    private Drawable activityLabelBackground;
    private Animation inActivityLabelAnim;
    private Animation inNotificationAnim;
    private ImageSwitcher mIconSwitcher;
    private TextPaint mPaint;
    private TextSwitcher mTextSwitcher;
    private View mTickerView;
    private TextSwitcher mtActivityLabelSwitcher;
    private Animation outActivityLabelAnim;
    private Animation outNotificationAnim;
    private Handler mHandler = new Handler();
    private ArrayList<Segment> mSegments = new ArrayList<>();
    private int lastSegmentType = -1;
    private Runnable mAdvanceTicker = new Runnable() { // from class: com.android.server.status.Ticker.1
        @Override // java.lang.Runnable
        public void run() {
            while (true) {
                if (Ticker.this.mSegments.size() <= 0) {
                    break;
                }
                Segment seg = (Segment) Ticker.this.mSegments.get(0);
                CharSequence text = seg.advance();
                if (text == null) {
                    Ticker.this.mSegments.remove(0);
                } else {
                    switch (seg.segmentType) {
                        case 0:
                            if (Ticker.this.lastSegmentType == 1) {
                                Ticker.this.mtActivityLabelSwitcher.setVisibility(8);
                                Ticker.this.mtActivityLabelSwitcher.startAnimation(Ticker.this.outActivityLabelAnim);
                                Ticker.this.mTextSwitcher.setVisibility(0);
                                Ticker.this.mTextSwitcher.setAnimateFirstView(true);
                                Ticker.this.mTextSwitcher.reset();
                            }
                            Ticker.this.mTextSwitcher.setText(text);
                            break;
                        case 1:
                            if (Ticker.this.lastSegmentType == 0) {
                                Ticker.this.mTextSwitcher.setVisibility(8);
                                Ticker.this.mTextSwitcher.startAnimation(Ticker.this.outNotificationAnim);
                                Ticker.this.mtActivityLabelSwitcher.setVisibility(0);
                                Ticker.this.mtActivityLabelSwitcher.setAnimateFirstView(true);
                                Ticker.this.mtActivityLabelSwitcher.reset();
                            }
                            Ticker.this.mtActivityLabelSwitcher.setText(text);
                            break;
                    }
                    if (seg.segmentType == 0 && (seg.first || !seg.isIconSet)) {
                        seg.isIconSet = true;
                        if (seg.icon != null) {
                            Ticker.this.mIconSwitcher.setImageDrawable(seg.icon);
                        }
                    }
                    Ticker.this.lastSegmentType = seg.segmentType;
                    Ticker.this.scheduleAdvance();
                }
            }
            if (Ticker.this.mSegments.size() == 0) {
                Ticker.this.tickerDone(Ticker.this.lastSegmentType);
                Ticker.this.lastSegmentType = -1;
            }
        }
    };

    abstract void tickerDone(int i);

    abstract void tickerHalting();

    abstract void tickerStarting(int i);

    private final class Segment {
        int current;
        boolean first;
        Drawable icon;
        boolean isIconSet;
        int next;
        NotificationData notificationData;
        int segmentType;
        CharSequence text;

        StaticLayout getLayout(CharSequence substr) {
            int w = (Ticker.this.mTextSwitcher.getWidth() - Ticker.this.mTextSwitcher.getPaddingLeft()) - Ticker.this.mTextSwitcher.getPaddingRight();
            return new StaticLayout(substr, Ticker.this.mPaint, w, Layout.Alignment.ALIGN_NORMAL, 1.0f, 0.0f, true);
        }

        CharSequence rtrim(CharSequence substr, int start, int end) {
            while (end > start && !TextUtils.isGraphic(substr.charAt(end - 1))) {
                end--;
            }
            if (end > start) {
                return substr.subSequence(start, end);
            }
            return null;
        }

        CharSequence getText() {
            if (this.current > this.text.length()) {
                return null;
            }
            CharSequence substr = this.text.subSequence(this.current, this.text.length());
            StaticLayout l = getLayout(substr);
            int lineCount = l.getLineCount();
            if (lineCount > 0) {
                int start = l.getLineStart(0);
                int end = l.getLineEnd(0);
                this.next = this.current + end;
                return rtrim(substr, start, end);
            }
            throw new RuntimeException("lineCount=" + lineCount + " current=" + this.current + " text=" + ((Object) this.text));
        }

        CharSequence advance() {
            this.first = false;
            int index = this.next;
            int len = this.text.length();
            while (index < len && !TextUtils.isGraphic(this.text.charAt(index))) {
                index++;
            }
            if (index >= len) {
                return null;
            }
            CharSequence substr = this.text.subSequence(index, this.text.length());
            StaticLayout l = getLayout(substr);
            int lineCount = l.getLineCount();
            for (int i = 0; i < lineCount; i++) {
                int start = l.getLineStart(i);
                int end = l.getLineEnd(i);
                if (i == lineCount - 1) {
                    this.next = len;
                } else {
                    this.next = l.getLineStart(i + 1) + index;
                }
                CharSequence result = rtrim(substr, start, end);
                if (result != null) {
                    this.current = index + start;
                    return result;
                }
            }
            this.current = len;
            return null;
        }

        Segment(Ticker ticker, NotificationData n, Drawable icon, CharSequence text) {
            this(n, icon, text, 0);
        }

        Segment(NotificationData n, Drawable icon, CharSequence text, int type) {
            this.notificationData = n;
            this.icon = icon;
            this.text = text;
            this.segmentType = type;
            int index = 0;
            int len = text.length();
            while (index < len && !TextUtils.isGraphic(text.charAt(index))) {
                index++;
            }
            this.current = index;
            this.next = index;
            this.first = true;
            this.isIconSet = false;
        }
    }

    Ticker(Context context, StatusBarView sb) {
        this.mTickerView = sb.findViewById(R.id.adjustNothing);
        this.inNotificationAnim = AnimationUtils.loadAnimation(context, R.anim.btn_radio_to_on_mtrl_dot_group_animation);
        this.outNotificationAnim = AnimationUtils.loadAnimation(context, R.anim.btn_radio_to_on_mtrl_ring_outer_animation);
        this.inActivityLabelAnim = AnimationUtils.loadAnimation(context, R.anim.dialog_exit);
        this.outActivityLabelAnim = AnimationUtils.loadAnimation(context, R.anim.fast_fade_out);
        this.activityLabelBackground = context.getResources().getDrawable(R.drawable.control_background_32dp_material);
        this.mIconSwitcher = (ImageSwitcher) sb.findViewById(R.id.adjustPan);
        this.mTextSwitcher = (TextSwitcher) sb.findViewById(R.id.adjustResize);
        this.mtActivityLabelSwitcher = (TextSwitcher) sb.findViewById(R.id.adjustUnspecified);
        this.mIconSwitcher.setInAnimation(this.inNotificationAnim);
        this.mIconSwitcher.setOutAnimation(this.outNotificationAnim);
        this.mTextSwitcher.setInAnimation(this.inNotificationAnim);
        this.mTextSwitcher.setOutAnimation(this.outNotificationAnim);
        this.mtActivityLabelSwitcher.setInAnimation(this.inActivityLabelAnim);
        this.mtActivityLabelSwitcher.setOutAnimation(this.outActivityLabelAnim);
        TextView text = (TextView) this.mTextSwitcher.getChildAt(0);
        this.mPaint = text.getPaint();
    }

    void addActivityLabel(CharSequence text) {
        addEntry(null, null, text, 1);
    }

    void addEntry(NotificationData n, Drawable icon, CharSequence text) {
        addEntry(n, icon, text, 0);
    }

    void addEntry(NotificationData n, Drawable icon, CharSequence text, int segmentType) {
        int initialCount = this.mSegments.size();
        Segment newSegment = new Segment(n, icon, text, segmentType);
        if (segmentType == 0) {
            for (int i = 1; i < initialCount; i++) {
                Segment seg = this.mSegments.get(i);
                if (n != null && seg.notificationData != null && n.id == seg.notificationData.id && n.pkg.equals(seg.notificationData.pkg)) {
                    this.mSegments.set(i, newSegment);
                    return;
                }
            }
            this.mSegments.add(newSegment);
        } else if (this.mSegments.size() > 0) {
            if (this.mSegments.get(0).segmentType == 1) {
                this.mSegments.remove(0);
            }
            this.mSegments.add(0, newSegment);
            advanceNow();
        } else {
            this.mSegments.add(newSegment);
        }
        if (initialCount == 0 && this.mSegments.size() > 0) {
            Segment seg2 = this.mSegments.get(0);
            seg2.first = false;
            this.mIconSwitcher.setAnimateFirstView(false);
            this.mIconSwitcher.reset();
            seg2.isIconSet = true;
            if (seg2.icon != null) {
                this.mIconSwitcher.setImageDrawable(seg2.icon);
            }
            this.mTextSwitcher.setAnimateFirstView(false);
            this.mTextSwitcher.reset();
            this.mtActivityLabelSwitcher.setAnimateFirstView(false);
            this.mtActivityLabelSwitcher.reset();
            switch (seg2.segmentType) {
                case 0:
                    this.mTextSwitcher.setVisibility(0);
                    this.mTextSwitcher.setText(seg2.getText());
                    break;
                case 1:
                    this.mtActivityLabelSwitcher.setVisibility(0);
                    this.mtActivityLabelSwitcher.setText(seg2.getText());
                    break;
            }
            this.lastSegmentType = seg2.segmentType;
            tickerStarting(seg2.segmentType);
            scheduleAdvance();
        }
    }

    void halt() {
        this.mHandler.removeCallbacks(this.mAdvanceTicker);
        this.mSegments.clear();
        tickerHalting();
    }

    void reflowText() {
        if (this.mSegments.size() > 0) {
            Segment seg = this.mSegments.get(0);
            CharSequence text = seg.getText();
            this.mTextSwitcher.setCurrentText(text);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void scheduleAdvance() {
        this.mHandler.postDelayed(this.mAdvanceTicker, 3000L);
    }

    private void advanceNow() {
        this.mHandler.removeCallbacks(this.mAdvanceTicker);
        this.mHandler.post(this.mAdvanceTicker);
    }
}
