package com.android.server.status;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/* loaded from: classes.dex */
class FixedSizeDrawable extends Drawable {
    int mBottom;
    Drawable mDrawable;
    int mLeft;
    int mRight;
    int mTop;

    FixedSizeDrawable(Drawable that) {
        this.mDrawable = that;
    }

    public void setFixedBounds(int l, int t, int r, int b) {
        this.mLeft = l;
        this.mTop = t;
        this.mRight = r;
        this.mBottom = b;
    }

    @Override // android.graphics.drawable.Drawable
    public void setBounds(Rect bounds) {
        this.mDrawable.setBounds(this.mLeft, this.mTop, this.mRight, this.mBottom);
    }

    @Override // android.graphics.drawable.Drawable
    public void setBounds(int l, int t, int r, int b) {
        this.mDrawable.setBounds(this.mLeft, this.mTop, this.mRight, this.mBottom);
    }

    @Override // android.graphics.drawable.Drawable
    public void draw(Canvas canvas) {
        this.mDrawable.draw(canvas);
    }

    @Override // android.graphics.drawable.Drawable
    public int getOpacity() {
        return this.mDrawable.getOpacity();
    }

    @Override // android.graphics.drawable.Drawable
    public void setAlpha(int alpha) {
        this.mDrawable.setAlpha(alpha);
    }

    @Override // android.graphics.drawable.Drawable
    public void setColorFilter(ColorFilter cf) {
        this.mDrawable.setColorFilter(cf);
    }
}
