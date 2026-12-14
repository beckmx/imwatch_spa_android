package it.imwatch.common;

import android.content.Context;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.widget.Button;
import it.imwatch.rtlhelper.RTLHelper;

/* loaded from: classes.dex */
public class RTLButton extends Button {
    private static final float LINE_SPACING_LONG = 1.1f;
    private static final float LINE_SPACING_SHORT = 0.85f;
    private float mTextSize;

    public RTLButton(Context context) {
        super(context);
        setShorterLineSpacing(false);
    }

    public RTLButton(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        setShorterLineSpacing(false);
    }

    public RTLButton(Context context, AttributeSet attributeSet, int i) {
        super(context, attributeSet, i);
        setShorterLineSpacing(false);
    }

    public void setRTLText(CharSequence charSequence) {
        setRTLText(charSequence, true);
    }

    public void setRTLText(CharSequence charSequence, boolean z) {
        String convert = RTLHelper.convert(charSequence.toString());
        if (z) {
            if (this.mTextSize == 0.0f) {
                this.mTextSize = getTextSize();
            }
            super.setTextSize(0, this.mTextSize + ((float) Math.random()));
        }
        setText(convert);
    }

    public void setRTLText(String str) {
        setRTLText(str, true);
    }

    public void setRTLText(String str, boolean z) {
        String convert = RTLHelper.convert(str);
        if (z) {
            if (this.mTextSize == 0.0f) {
                this.mTextSize = getTextSize();
            }
            super.setTextSize(0, this.mTextSize + ((float) Math.random()));
        }
        setText(convert);
    }

    public void setShorterLineSpacing(boolean z) {
        setLineSpacing(0.0f, z ? LINE_SPACING_SHORT : LINE_SPACING_LONG);
    }

    @Override // android.widget.TextView
    public void setTextSize(float f) {
        setTextSize(2, f);
    }

    @Override // android.widget.TextView
    public void setTextSize(int i, float f) {
        this.mTextSize = TypedValue.applyDimension(i, f, getResources().getDisplayMetrics());
        super.setTextSize(i, f);
    }
}
