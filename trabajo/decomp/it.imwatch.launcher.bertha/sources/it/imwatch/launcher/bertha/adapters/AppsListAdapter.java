package it.imwatch.launcher.bertha.adapters;

import android.content.Context;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.R;
import it.imwatch.launcher.bertha.utils.AppInfo;
import it.imwatch.launcher.bertha.views.AppView;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;

/* loaded from: classes.dex */
public class AppsListAdapter extends BaseAdapter {
    private final ArrayList<AppInfo> mAppsList = new ArrayList<>();
    private final Context mContext;
    private AdapterView.OnItemClickListener mOnItemClickListener;
    private Thread mPreloader;
    private static final String TAG = AppsListAdapter.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    public AppsListAdapter(Context context) {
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
        return this.mAppsList.size();
    }

    @Override // android.widget.Adapter
    public Object getItem(int i) {
        return this.mAppsList.get(i);
    }

    @Override // android.widget.Adapter
    public long getItemId(int i) {
        return i;
    }

    @Override // android.widget.Adapter
    public View getView(final int i, View view, ViewGroup viewGroup) {
        AppView appView;
        if (view == null) {
            if (DEBUG) {
                Log.d(TAG, "Inflating a new AppView for position " + i);
            }
            appView = new AppView(this.mContext, null);
            appView.setIconSize(this.mContext.getResources().getDimensionPixelSize(R.dimen.appslist_icon_size));
            appView.setClickable(true);
        } else {
            appView = (AppView) view;
        }
        AppInfo appInfo = this.mAppsList.get(i);
        if (VERBOSE) {
            Log.v(TAG, "Assigning the app info to position " + i + "\n\t> App package: " + appInfo.getPackageName());
        }
        appView.setAppInfo(appInfo);
        appView.setOnClickListener(new View.OnClickListener() { // from class: it.imwatch.launcher.bertha.adapters.AppsListAdapter.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view2) {
                if (AppsListAdapter.this.mOnItemClickListener != null) {
                    AppsListAdapter.this.mOnItemClickListener.onItemClick(null, view2, i, i);
                }
            }
        });
        return appView;
    }

    public void loadAllData() {
        this.mPreloader = new Thread(new Runnable() { // from class: it.imwatch.launcher.bertha.adapters.AppsListAdapter.2
            @Override // java.lang.Runnable
            public void run() {
                if (AppsListAdapter.DEBUG) {
                    Log.d(AppsListAdapter.TAG, "Apps data pre-loading started");
                }
                Iterator it2 = AppsListAdapter.this.mAppsList.iterator();
                while (it2.hasNext()) {
                    AppInfo appInfo = (AppInfo) it2.next();
                    appInfo.getIcon();
                    appInfo.getLabel();
                    try {
                        Thread.sleep(50L);
                    } catch (InterruptedException e) {
                        if (AppsListAdapter.DEBUG) {
                            Log.d(AppsListAdapter.TAG, "Apps data pre-loading INTERRUPTED");
                            return;
                        }
                        return;
                    }
                }
                if (AppsListAdapter.DEBUG) {
                    Log.d(AppsListAdapter.TAG, "Apps data pre-loading completed");
                }
                AppsListAdapter.this.onPreloadComplete();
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

    public void setOnItemClickListener(AdapterView.OnItemClickListener onItemClickListener) {
        Log.d(TAG, "Setting up the OnClick Listener for the apps list: " + onItemClickListener);
        this.mOnItemClickListener = onItemClickListener;
    }
}
