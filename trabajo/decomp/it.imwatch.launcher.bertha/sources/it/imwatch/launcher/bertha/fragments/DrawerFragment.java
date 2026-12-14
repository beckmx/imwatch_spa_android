package it.imwatch.launcher.bertha.fragments;

import android.R;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.support.v4.app.Fragment;
import android.support.v4.app.FragmentActivity;
import android.support.v4.app.LoaderManager;
import android.support.v4.content.Loader;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ListAdapter;
import android.widget.TextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.adapters.AppsGridAdapter;
import it.imwatch.launcher.bertha.utils.AppInfo;
import it.imwatch.launcher.bertha.utils.AppsListLoader;
import java.util.List;

/* loaded from: classes.dex */
public class DrawerFragment extends Fragment implements LoaderManager.LoaderCallbacks<List<AppInfo>> {
    private FragmentActivity mActivity;
    AppsGridAdapter mAdapter;
    private CharSequence mEmptyText;
    private TextView mEmptyView;
    private GridView mGridApps;
    private View mGridContainer;
    private boolean mGridShown;
    private boolean mPreloadPending;
    private View mProgressContainer;
    boolean mResumed;
    private FrameLayout mRootLayout;
    private boolean mScrolling;
    private static final String TAG = DrawerFragment.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private final Handler mHandler = new Handler();
    private final Runnable mRequestFocus = new Runnable() { // from class: it.imwatch.launcher.bertha.fragments.DrawerFragment.1
        @Override // java.lang.Runnable
        public void run() {
            DrawerFragment.this.mGridApps.focusableViewAvailable(DrawerFragment.this.mGridApps);
        }
    };

    private void ensureGrid() {
        if (this.mGridApps != null) {
            if (VERBOSE) {
                Log.v(TAG, "The Grid has already been found.");
                return;
            }
            return;
        }
        Log.d(TAG, "Finding the Grid...");
        View findViewById = this.mRootLayout.findViewById(R.id.list);
        if (findViewById == null) {
            throw new IllegalStateException("Content view not yet created");
        }
        if (!(findViewById instanceof GridView)) {
            throw new IllegalStateException("Cannot find the GridView. Make sure its id is 'android.R.id.list'");
        }
        if (this.mEmptyView == null) {
            if (DEBUG) {
                Log.d(TAG, "Finding the \"empty\" text View...");
            }
            this.mEmptyView = (TextView) this.mRootLayout.findViewById(R.id.empty);
            this.mEmptyView.setVisibility(8);
        }
        this.mGridApps = (GridView) findViewById;
        if (this.mEmptyView != null) {
            if (VERBOSE) {
                Log.d(TAG, "Setting up the \"empty\" View...");
            }
            this.mGridApps.setEmptyView(this.mEmptyView);
            if (this.mEmptyText != null) {
                if (VERBOSE) {
                    Log.d(TAG, "Setting up the \"empty\" text...");
                }
                setEmptyText(this.mEmptyText);
            }
        }
        this.mGridApps.setOnScrollListener(new AbsListView.OnScrollListener() { // from class: it.imwatch.launcher.bertha.fragments.DrawerFragment.2
            @Override // android.widget.AbsListView.OnScrollListener
            public void onScroll(AbsListView absListView, int i, int i2, int i3) {
            }

            @Override // android.widget.AbsListView.OnScrollListener
            public void onScrollStateChanged(AbsListView absListView, int i) {
                boolean z = i != 0;
                if (DrawerFragment.this.mScrolling == z) {
                    if (DrawerFragment.VERBOSE) {
                        Log.v(DrawerFragment.TAG, "Ignoring scroll state change to " + i);
                        return;
                    }
                    return;
                }
                DrawerFragment.this.mScrolling = z;
                if (DrawerFragment.VERBOSE) {
                    Log.v(DrawerFragment.TAG, "Setting grid clickable=" + (!DrawerFragment.this.mScrolling) + "; scroll state: " + i);
                }
                DrawerFragment.this.mAdapter.setItemsClickable(!DrawerFragment.this.mScrolling);
                int firstVisiblePosition = DrawerFragment.this.mGridApps.getFirstVisiblePosition();
                int lastVisiblePosition = DrawerFragment.this.mGridApps.getLastVisiblePosition();
                for (int i2 = firstVisiblePosition; i2 <= lastVisiblePosition; i2++) {
                    DrawerFragment.this.mGridApps.getChildAt(i2 - firstVisiblePosition).setEnabled(!DrawerFragment.this.mScrolling);
                }
            }
        });
        if (DEBUG) {
            Log.d(TAG, "Finding the progress and Grid container Views...");
        }
        this.mProgressContainer = this.mRootLayout.findViewById(it.imwatch.launcher.bertha.R.id.progress_container);
        this.mGridContainer = this.mRootLayout.findViewById(it.imwatch.launcher.bertha.R.id.grid_container);
        this.mGridShown = true;
        this.mGridApps.setClickable(true);
        if (this.mAdapter != null) {
            Log.d(TAG, "The Adapter has not been attached to the Grid yet, I'm doing it now");
            this.mGridApps.setAdapter((ListAdapter) this.mAdapter);
        } else if (this.mProgressContainer != null) {
            Log.d(TAG, "We don't have an Adapter ready, showing the ProgressBar");
            setGridShown(false, false);
        }
        this.mHandler.post(this.mRequestFocus);
    }

    private void setGridShown(boolean z, boolean z2) {
        if (DEBUG) {
            Log.d(TAG, "Setting Grid as " + (z ? "shown" : "hidden") + " (animate: " + z2 + ")");
        }
        ensureGrid();
        if (this.mProgressContainer == null) {
            throw new IllegalStateException("Can't be used with a custom content View");
        }
        if (this.mGridShown == z) {
            if (DEBUG) {
                Log.d(TAG, "The Grid is already in the desired state");
                return;
            }
            return;
        }
        this.mGridShown = z;
        if (z) {
            if (z2) {
                this.mProgressContainer.startAnimation(AnimationUtils.loadAnimation(this.mActivity, R.anim.fade_out));
                this.mGridContainer.startAnimation(AnimationUtils.loadAnimation(this.mActivity, R.anim.fade_in));
            } else {
                this.mProgressContainer.clearAnimation();
                this.mGridContainer.clearAnimation();
            }
            this.mProgressContainer.setVisibility(8);
            this.mGridContainer.setVisibility(0);
            return;
        }
        if (z2) {
            this.mProgressContainer.startAnimation(AnimationUtils.loadAnimation(this.mActivity, R.anim.fade_in));
            this.mGridContainer.startAnimation(AnimationUtils.loadAnimation(this.mActivity, R.anim.fade_out));
        } else {
            this.mProgressContainer.clearAnimation();
            this.mGridContainer.clearAnimation();
        }
        this.mProgressContainer.setVisibility(0);
        this.mGridContainer.setVisibility(8);
    }

    public void loadAllData() {
        if (this.mAdapter == null) {
            this.mPreloadPending = true;
        } else {
            this.mAdapter.loadAllData();
            this.mPreloadPending = false;
        }
    }

    @Override // android.support.v4.app.Fragment
    public void onAttach(Activity activity) {
        super.onAttach(activity);
        this.mActivity = (FragmentActivity) activity;
    }

    @Override // android.support.v4.app.LoaderManager.LoaderCallbacks
    public Loader<List<AppInfo>> onCreateLoader(int i, Bundle bundle) {
        if (DEBUG) {
            Log.d(TAG, "onCreateLoader for Loader ID " + i);
        }
        return new AppsListLoader(this.mActivity);
    }

    @Override // android.support.v4.app.Fragment
    public View onCreateView(LayoutInflater layoutInflater, ViewGroup viewGroup, Bundle bundle) {
        this.mRootLayout = (FrameLayout) layoutInflater.inflate(it.imwatch.launcher.bertha.R.layout.frag_drawer, (ViewGroup) null, false);
        if (DEBUG) {
            Log.d(TAG, "Initializing layout elements");
        }
        ensureGrid();
        setEmptyText(getString(it.imwatch.launcher.bertha.R.string.empty_apps_message));
        setGridShown(false);
        if (DEBUG) {
            Log.d(TAG, "Initializing the adapter and loader");
        }
        this.mAdapter = new AppsGridAdapter(this.mActivity);
        this.mActivity.getSupportLoaderManager().initLoader(0, null, this);
        return this.mRootLayout;
    }

    @Override // android.support.v4.app.LoaderManager.LoaderCallbacks
    public void onLoadFinished(Loader<List<AppInfo>> loader, List<AppInfo> list) {
        if (DEBUG) {
            Log.d(TAG, "onLoadFinished: data has " + list.size() + " element(s)");
        }
        ensureGrid();
        this.mAdapter.setData(list);
        this.mGridApps.setAdapter((ListAdapter) this.mAdapter);
        setGridShown(true, this.mResumed);
        loadAllData();
    }

    @Override // android.support.v4.app.LoaderManager.LoaderCallbacks
    public void onLoaderReset(Loader<List<AppInfo>> loader) {
        if (DEBUG) {
            Log.d(TAG, "Resetting the Loader...");
        }
        if (this.mAdapter != null) {
            this.mAdapter.clear();
        }
    }

    @Override // android.support.v4.app.Fragment
    public void onPause() {
        super.onPause();
        if (VERBOSE) {
            Log.v(TAG, "onPause: now resumed is false.");
        }
        this.mResumed = false;
    }

    @Override // android.support.v4.app.Fragment
    public void onResume() {
        super.onResume();
        if (VERBOSE) {
            Log.v(TAG, "onResume: now resumed is true.");
        }
        this.mResumed = true;
    }

    public void setEmptyText(CharSequence charSequence) {
        if (DEBUG) {
            Log.d(TAG, "Setting the \"empty\" text: " + ((Object) charSequence));
        }
        ensureGrid();
        if (this.mEmptyView == null) {
            throw new IllegalStateException("Can't be used with a custom content view");
        }
        this.mEmptyView.setText(charSequence);
        this.mGridApps.setEmptyView(this.mEmptyView);
        this.mEmptyText = charSequence;
    }

    public void setGridShown(boolean z) {
        setGridShown(z, true);
    }

    public void setGridShownNoAnimation(boolean z) {
        setGridShown(z, false);
    }
}
