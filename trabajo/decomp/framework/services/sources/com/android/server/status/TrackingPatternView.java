package com.android.server.status;

import android.R;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;

/* loaded from: classes.dex */
public class TrackingPatternView extends View {
    private Paint mPaint;
    private Bitmap mTexture;
    private int mTextureHeight;
    private int mTextureWidth;

    public TrackingPatternView(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.mTexture = BitmapFactory.decodeResource(getResources(), R.drawable.control_background_40dp_material);
        this.mTextureWidth = this.mTexture.getWidth();
        this.mTextureHeight = this.mTexture.getHeight();
        this.mPaint = new Paint();
        this.mPaint.setDither(false);
    }

    @Override // android.view.View
    public void onDraw(Canvas canvas) {
        Bitmap texture = this.mTexture;
        Paint paint = this.mPaint;
        int width = getWidth();
        int height = getHeight();
        int textureWidth = this.mTextureWidth;
        int textureHeight = this.mTextureHeight;
        Log.d("TrackingPatternView", "width=" + width + " textureWidth=" + textureWidth);
        for (int x = 0; x < width; x += textureWidth) {
            for (int y = 0; y < height; y += textureHeight) {
                canvas.drawBitmap(texture, x, y, paint);
            }
        }
    }
}
