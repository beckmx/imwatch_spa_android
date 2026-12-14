package it.imwatch.launcher.bertha.adapters;

import android.content.Context;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.R;
import it.imwatch.launcher.bertha.utils.AppInfo;
import it.imwatch.launcher.bertha.views.IconView;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;

/* loaded from: classes.dex */
public class AppsGridAdapter extends BaseAdapter {
    private static final int ITEM_TYPE_APP_ICON = 1;
    private static final int ITEM_TYPE_HEADER = 0;
    private final Context mContext;
    private Thread mPreloader;
    private static final String TAG = AppsGridAdapter.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private final ArrayList<AppInfo> mAppsList = new ArrayList<>();
    private boolean mItemsClickable = true;

    public AppsGridAdapter(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("The Context must be non-null");
        }
        this.mContext = context;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onPreloadComplete() {
        this.mPreloader = null;
    }

    public void clear() {
        this.mAppsList.clear();
    }

    @Override // android.widget.Adapter
    public int getCount() {
        return this.mAppsList.size() + 2;
    }

    @Override // android.widget.Adapter
    public Object getItem(int i) {
        if (i < 2) {
            return null;
        }
        return this.mAppsList.get(i + 2);
    }

    @Override // android.widget.Adapter
    public long getItemId(int i) {
        if (i < 2) {
            return -1L;
        }
        return i;
    }

    @Override // android.widget.BaseAdapter, android.widget.Adapter
    public int getItemViewType(int i) {
        return i < 2 ? 0 : 1;
    }

    @Override // android.widget.Adapter
    public View getView(int i, View view, ViewGroup viewGroup) {
        IconView iconView;
        if (getItemViewType(i) == 0) {
            if (view != null && !(view instanceof IconView)) {
                return view;
            }
            if (DEBUG) {
                Log.d(TAG, "Inflating a new header View for position " + i);
            }
            View view2 = new View(this.mContext);
            view2.setLayoutParams(new AbsListView.LayoutParams(-1, 0));
            view2.setBackgroundColor(0);
            return view2;
        }
        if (view == null) {
            if (DEBUG) {
                Log.d(TAG, "Inflating a new IconView for position " + i);
            }
            iconView = new IconView(this.mContext, null);
            iconView.setIconSize(this.mContext.getResources().getDimensionPixelSize(R.dimen.icon_size));
            iconView.setClickable(true);
            iconView.setEnabled(this.mItemsClickable);
        } else {
            iconView = (IconView) view;
        }
        AppInfo appInfo = this.mAppsList.get(i - 2);
        if (VERBOSE) {
            Log.v(TAG, "Assigning the app info to position " + i + "\n\t> App package: " + appInfo.getPackageName());
        }
        iconView.setAppInfo(appInfo);
        return iconView;
    }

    @Override // android.widget.BaseAdapter, android.widget.Adapter
    public int getViewTypeCount() {
        return 2;
    }

    public void loadAllData() {
        this.mPreloader = new Thread(new Runnable() { // from class: it.imwatch.launcher.bertha.adapters.AppsGridAdapter.1
            @Override // java.lang.Runnable
            public void run() {
                if (AppsGridAdapter.DEBUG) {
                    Log.d(AppsGridAdapter.TAG, "Apps data pre-loading started");
                }
                Iterator it2 = AppsGridAdapter.this.mAppsList.iterator();
                while (it2.hasNext()) {
                    AppInfo appInfo = (AppInfo) it2.next();
                    appInfo.getIcon();
                    appInfo.getLabel();
                    try {
                        Thread.sleep(50L);
                    } catch (InterruptedException e) {
                        if (AppsGridAdapter.DEBUG) {
                            Log.d(AppsGridAdapter.TAG, "Apps data pre-loading INTERRUPTED");
                            return;
                        }
                        return;
                    }
                }
                if (AppsGridAdapter.DEBUG) {
                    Log.d(AppsGridAdapter.TAG, "Apps data pre-loading completed");
                }
                AppsGridAdapter.this.onPreloadComplete();
            }
        });
        this.mPreloader.setName("Apps data preloader");
        this.mPreloader.setPriority(1);
        this.mPreloader.setDaemon(true);
        this.mPreloader.run();
    }

    public void setData(Collection<AppInfo> collection) {
        if (collection == null) {
            return;
        }
        boolean z = false;
        if (this.mPreloader != null) {
            this.mPreloader.interrupt();
            this.mPreloader = null;
            z = true;
        }
        clear();
        this.mAppsList.addAll(collection);
        if (z) {
            loadAllData();
        }
    }

    public void setItemsClickable(boolean z) {
        this.mItemsClickable = z;
    }
}
