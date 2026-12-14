package it.imwatch.iws.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.util.AttributeSet;
import it.imwatch.common.RTLTextView;
import it.imwatch.iws.util.FontHelper;
import it.kynetics.imwatch.iws.R;

/* loaded from: classes.dex */
public class FontTextView extends RTLTextView {
    public FontTextView(Context context) {
        super(context);
    }

    public FontTextView(Context context, AttributeSet attributeSet) {
        this(context, attributeSet, 0);
    }

    public FontTextView(Context context, AttributeSet attributeSet, int i) {
        super(context, attributeSet, i);
        TypedArray obtainStyledAttributes = context.obtainStyledAttributes(attributeSet, R.styleable.FontTextView);
        int indexCount = obtainStyledAttributes.getIndexCount();
        for (int i2 = 0; i2 < indexCount; i2++) {
            int index = obtainStyledAttributes.getIndex(i2);
            if (index == 0 && !isInEditMode()) {
                setTypeface(obtainStyledAttributes.getString(index));
            }
        }
        obtainStyledAttributes.recycle();
    }

    public void setTypeface(String str) {
        Typeface font = FontHelper.getFont(getContext(), str);
        if (font != null) {
            setTypeface(font);
        }
    }
}
