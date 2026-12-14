package it.imwatch.launcher.bertha.views;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.support.v4.view.accessibility.AccessibilityEventCompat;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import it.imwatch.common.RTLButton;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.R;
import it.imwatch.launcher.bertha.utils.AppInfo;

/* loaded from: classes.dex */
public class AppView extends FrameLayout {
    private AppInfo mAppInfo;
    private final RTLButton mButton;
    private final DisplayMetrics mDisplayMetrics;
    private Drawable mIcon;
    private int mIconSize;
    private View.OnClickListener mOnClickListener;
    private View.OnLongClickListener mOnLongClickListener;
    private static final String TAG = AppView.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    public AppView(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        this.mDisplayMetrics = context.getResources().getDisplayMetrics();
        this.mIconSize = getResources().getDimensionPixelSize(R.dimen.appslist_icon_size);
        LayoutInflater.from(context).inflate(R.layout.app_row_layout, this);
        this.mButton = (RTLButton) findViewById(R.id.txt_label);
        this.mButton.setOnClickListener(new View.OnClickListener() { // from class: it.imwatch.launcher.bertha.views.AppView.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (AppView.this.mOnClickListener != null) {
                    AppView.this.mOnClickListener.onClick(AppView.this);
                } else {
                    Log.w(AppView.TAG, "App clicked, but I don't have a listener!");
                }
            }
        });
        this.mButton.setOnLongClickListener(new View.OnLongClickListener() { // from class: it.imwatch.launcher.bertha.views.AppView.2
            @Override // android.view.View.OnLongClickListener
            public boolean onLongClick(View view) {
                return AppView.this.mOnLongClickListener == null || AppView.this.mOnLongClickListener.onLongClick(view);
            }
        });
        setFocusable(true);
        setClickable(true);
        setDescendantFocusability(AccessibilityEventCompat.TYPE_GESTURE_DETECTION_START);
        if (attributeSet != null) {
            TypedArray obtainStyledAttributes = context.obtainStyledAttributes(attributeSet, R.styleable.IconView);
            int indexCount = obtainStyledAttributes.getIndexCount();
            for (int i = 0; i < indexCount; i++) {
                int index = obtainStyledAttributes.getIndex(i);
                if (index == 1) {
                    Drawable drawable = obtainStyledAttributes.getDrawable(index);
                    if (!(drawable instanceof BitmapDrawable)) {
                        throw new IllegalArgumentException("Only BitmapDrawables are supported for the app icons!");
                    }
                    setIcon((BitmapDrawable) drawable);
                } else if (index == 0) {
                    setLabel(obtainStyledAttributes.getString(index));
                } else if (index == 2) {
                    setIconSizeInternal(obtainStyledAttributes.getDimensionPixelSize(index, getResources().getDimensionPixelSize(R.dimen.icon_size)));
                } else if (index == 16842981) {
                    setClickable(obtainStyledAttributes.getBoolean(index, false));
                } else if (index == 16842982) {
                    setLongClickable(obtainStyledAttributes.getBoolean(index, false));
                }
            }
            obtainStyledAttributes.recycle();
        }
    }

    private void checkIconSize() {
        if (VERBOSE) {
            Log.v(TAG, "Checking the icon size.");
        }
        if (!(this.mIcon instanceof BitmapDrawable)) {
            if (DEBUG) {
                Log.d(TAG, "checkIconSize(): icon is null or not a BitmapDrawable.");
                return;
            }
            return;
        }
        Bitmap bitmap = ((BitmapDrawable) this.mIcon).getBitmap();
        if (bitmap == null || this.mDisplayMetrics == null) {
            if (DEBUG) {
                Log.d(TAG, "checkIconSize(): icon's bitmap is null or DisplayMetrics is null.");
                return;
            }
            return;
        }
        int intrinsicWidth = this.mIcon.getIntrinsicWidth();
        int intrinsicHeight = this.mIcon.getIntrinsicHeight();
        if (intrinsicWidth == this.mIconSize && intrinsicHeight == this.mIconSize) {
            if (VERBOSE) {
                Log.v(TAG, "The icon is already of the right size.");
                return;
            }
            return;
        }
        int max = Math.max(intrinsicWidth, intrinsicHeight);
        float f = max / this.mIconSize;
        int round = Math.round(bitmap.getDensity() / f);
        if (VERBOSE) {
            Log.d(TAG, "Scaling icon. Original max size: " + max + ", target max size: " + this.mIconSize + ", scaling factor: " + f + "\nOriginal density: " + bitmap.getDensity() + ", new density: " + round);
        }
        ((BitmapDrawable) this.mIcon).setTargetDensity(round);
        this.mButton.setCompoundDrawablesWithIntrinsicBounds(this.mIcon, (Drawable) null, (Drawable) null, (Drawable) null);
    }

    private void setIconSizeInternal(int i) {
        if (i == this.mIconSize) {
            if (VERBOSE) {
                Log.v(TAG, "Tried setting the same icon size we already had.");
            }
        } else {
            if (DEBUG) {
                Log.d(TAG, "Setting new icon size [px]: " + i);
            }
            this.mIconSize = i;
            checkIconSize();
        }
    }

    private void setLabelVisible(boolean z) {
        String label = this.mAppInfo != null ? this.mAppInfo.getLabel() : "";
        if (!z) {
            label = null;
        }
        setLabel(label);
    }

    public AppInfo getAppInfo() {
        return this.mAppInfo;
    }

    @Override // android.view.View
    protected void onFinishInflate() {
        super.onFinishInflate();
        if (VERBOSE) {
            Log.v(TAG, "Finished inflating the icon.");
        }
    }

    public void setAppInfo(AppInfo appInfo) {
        if (VERBOSE) {
            Log.v(TAG, "Setting new AppInfo.");
        }
        if (appInfo == null) {
            throw new NullPointerException("The AppInfo must not be null");
        }
        this.mAppInfo = appInfo;
        setIcon((BitmapDrawable) appInfo.getIcon());
        setLabel(appInfo.getLabel());
    }

    @Override // android.view.View
    public void setClickable(boolean z) {
        super.setClickable(z);
        this.mButton.setClickable(z);
    }

    public void setIcon(BitmapDrawable bitmapDrawable) {
        if (bitmapDrawable == null) {
            throw new NullPointerException("The icon must not be null");
        }
        if (VERBOSE) {
            Log.v(TAG, "Setting a new icon. Intrinsic size: " + bitmapDrawable.getIntrinsicWidth() + "x" + bitmapDrawable.getIntrinsicHeight());
        }
        Bitmap.Config config = bitmapDrawable.getBitmap().getConfig();
        if (config == null) {
            config = Bitmap.Config.ARGB_8888;
        }
        this.mIcon = new BitmapDrawable(getResources(), bitmapDrawable.getBitmap().copy(config, bitmapDrawable.getBitmap().isMutable()));
        this.mButton.setCompoundDrawablesWithIntrinsicBounds(this.mIcon, (Drawable) null, (Drawable) null, (Drawable) null);
        this.mButton.setBackgroundColor(0);
        checkIconSize();
    }

    public void setIconSize(int i) {
        if (i <= 0) {
            throw new IndexOutOfBoundsException("The icon size must greater than zero");
        }
        setIconSizeInternal(i);
    }

    public void setLabel(CharSequence charSequence) {
        if (VERBOSE) {
            Log.v(TAG, "Setting a new label: " + ((Object) charSequence));
        }
        this.mButton.setRTLText(charSequence, false);
    }

    @Override // android.view.View
    public void setLongClickable(boolean z) {
        super.setLongClickable(z);
        this.mButton.setLongClickable(z);
    }

    @Override // android.view.View
    public void setOnClickListener(View.OnClickListener onClickListener) {
        if (VERBOSE) {
            Log.v(TAG, "Setting the new OnClickListener. Is it null? " + (onClickListener == null));
        }
        this.mOnClickListener = onClickListener;
    }

    @Override // android.view.View
    public void setOnLongClickListener(View.OnLongClickListener onLongClickListener) {
        if (VERBOSE) {
            Log.v(TAG, "Setting the new OnLongClickListener. Is it null? " + (onLongClickListener == null));
        }
        this.mOnLongClickListener = onLongClickListener;
    }
}
