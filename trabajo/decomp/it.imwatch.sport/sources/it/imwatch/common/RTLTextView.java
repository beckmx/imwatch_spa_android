package it.imwatch.common;

import android.content.Context;
import android.text.Html;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.widget.TextView;
import it.imwatch.rtlhelper.RTLHelper;

/* loaded from: classes.dex */
public class RTLTextView extends TextView {
    private static final float LINE_SPACING_LONG = 1.1f;
    private static final float LINE_SPACING_SHORT = 0.85f;
    private float mTextSize;

    public RTLTextView(Context context) {
        super(context);
        setShorterLineSpacing(false);
    }

    public RTLTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setShorterLineSpacing(false);
    }

    public RTLTextView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setShorterLineSpacing(false);
    }

    public void setRTLText(String string) {
        setRTLText(string, true);
    }

    public void setRTLHtml(String string) {
        String converted = RTLHelper.convert(string);
        if (this.mTextSize == 0.0f) {
            this.mTextSize = getTextSize();
        }
        super.setTextSize(0, this.mTextSize);
        setText(Html.fromHtml(converted));
    }

    public void setRTLText(String string, boolean rndFontSize) {
        String converted = RTLHelper.convert(string);
        if (rndFontSize) {
            if (this.mTextSize == 0.0f) {
                this.mTextSize = getTextSize();
            }
            super.setTextSize(0, this.mTextSize + ((float) Math.random()));
        }
        setText(converted);
    }

    public void setRTLText(CharSequence string) {
        setRTLText(string, true);
    }

    public void setRTLText(CharSequence string, boolean rndFontSize) {
        String converted = RTLHelper.convert(string.toString());
        if (rndFontSize) {
            if (this.mTextSize == 0.0f) {
                this.mTextSize = getTextSize();
            }
            super.setTextSize(0, this.mTextSize + ((float) Math.random()));
        }
        setText(converted);
    }

    public void setShorterLineSpacing(boolean active) {
        setLineSpacing(0.0f, active ? LINE_SPACING_SHORT : LINE_SPACING_LONG);
    }

    @Override // android.widget.TextView
    public void setTextSize(float size) {
        setTextSize(2, size);
    }

    @Override // android.widget.TextView
    public void setTextSize(int unit, float size) {
        this.mTextSize = TypedValue.applyDimension(unit, size, getResources().getDisplayMetrics());
        super.setTextSize(unit, size);
    }
}
