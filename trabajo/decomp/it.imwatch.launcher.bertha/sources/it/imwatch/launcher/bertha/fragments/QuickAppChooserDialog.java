package it.imwatch.launcher.bertha.fragments;

import android.R;
import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.os.Handler;
import android.support.v4.app.DialogFragment;
import android.support.v4.app.FragmentActivity;
import android.support.v4.app.LoaderManager;
import android.support.v4.content.Loader;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import it.imwatch.common.RTLTextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.adapters.AppsListAdapter;
import it.imwatch.launcher.bertha.utils.AppInfo;
import it.imwatch.launcher.bertha.utils.AppsListLoader;
import it.imwatch.launcher.bertha.views.AppView;
import java.util.List;

/* loaded from: classes.dex */
public class QuickAppChooserDialog extends DialogFragment implements LoaderManager.LoaderCallbacks<List<AppInfo>> {
    private static final int LOADER_APPS = 0;
    private AppsListAdapter mAdapter;
    private CharSequence mEmptyText;
    private TextView mEmptyView;
    private View mListContainer;
    private boolean mListShown;
    private ListView mListView;
    protected ClockHomeFragment mParentFrag;
    private boolean mPreloadPending;
    private View mProgressContainer;
    private final int mQuickAppPos;
    private FrameLayout mRootLayout;
    private static final String TAG = DrawerFragment.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private final Handler mHandler = new Handler();
    private final Runnable mRequestFocus = new Runnable() { // from class: it.imwatch.launcher.bertha.fragments.QuickAppChooserDialog.1
        @Override // java.lang.Runnable
        public void run() {
            QuickAppChooserDialog.this.mListView.focusableViewAvailable(QuickAppChooserDialog.this.mListView);
        }
    };

    public QuickAppChooserDialog(ClockHomeFragment clockHomeFragment, int i) {
        this.mParentFrag = clockHomeFragment;
        this.mQuickAppPos = i;
    }

    private void ensureList() {
        if (this.mListView != null) {
            if (VERBOSE) {
                Log.v(TAG, "The list has already been found.");
                return;
            }
            return;
        }
        Log.d(TAG, "Finding the list...");
        View findViewById = this.mRootLayout.findViewById(R.id.list);
        if (findViewById == null) {
            throw new IllegalStateException("Content view not yet created");
        }
        if (!(findViewById instanceof ListView)) {
            throw new IllegalStateException("Cannot find the ListView. Make sure its id is 'android.R.id.list'");
        }
        if (this.mEmptyView == null) {
            if (DEBUG) {
                Log.d(TAG, "Finding the \"empty\" text View...");
            }
            this.mEmptyView = (TextView) this.mRootLayout.findViewById(R.id.empty);
            this.mEmptyView.setVisibility(8);
        }
        this.mListView = (ListView) findViewById;
        this.mListView.setScrollingCacheEnabled(false);
        if (this.mEmptyView != null) {
            if (VERBOSE) {
                Log.d(TAG, "Setting up the \"empty\" View...");
            }
            this.mListView.setEmptyView(this.mEmptyView);
            if (this.mEmptyText != null) {
                if (VERBOSE) {
                    Log.d(TAG, "Setting up the \"empty\" text...");
                }
                setEmptyText(this.mEmptyText);
            }
        }
        if (DEBUG) {
            Log.d(TAG, "Finding the progress and list container Views...");
        }
        this.mProgressContainer = this.mRootLayout.findViewById(it.imwatch.launcher.bertha.R.id.progress_container);
        this.mListContainer = this.mRootLayout.findViewById(it.imwatch.launcher.bertha.R.id.grid_container);
        this.mListShown = true;
        this.mListView.setItemsCanFocus(true);
        if (this.mAdapter != null) {
            this.mListView.setAdapter((ListAdapter) this.mAdapter);
        } else if (this.mProgressContainer != null) {
            Log.d(TAG, "We don't have an Adapter ready, showing the ProgressBar");
            setListShown(false, false);
        }
        this.mHandler.post(this.mRequestFocus);
    }

    private void setListShown(boolean z, boolean z2) {
        if (DEBUG) {
            Log.d(TAG, "Setting list as " + (z ? "shown" : "hidden") + " (animate: " + z2 + ")");
        }
        ensureList();
        if (this.mProgressContainer == null) {
            throw new IllegalStateException("Can't be used with a custom content View");
        }
        if (this.mListShown == z) {
            if (DEBUG) {
                Log.d(TAG, "The Grid is already in the desired state");
                return;
            }
            return;
        }
        this.mListShown = z;
        FragmentActivity activity = getActivity();
        if (z) {
            if (z2) {
                this.mProgressContainer.startAnimation(AnimationUtils.loadAnimation(activity, R.anim.fade_out));
                this.mListContainer.startAnimation(AnimationUtils.loadAnimation(activity, R.anim.fade_in));
            } else {
                this.mProgressContainer.clearAnimation();
                this.mListContainer.clearAnimation();
            }
            this.mProgressContainer.setVisibility(8);
            this.mListContainer.setVisibility(0);
            return;
        }
        if (z2) {
            this.mProgressContainer.startAnimation(AnimationUtils.loadAnimation(activity, R.anim.fade_in));
            this.mListContainer.startAnimation(AnimationUtils.loadAnimation(activity, R.anim.fade_out));
        } else {
            this.mProgressContainer.clearAnimation();
            this.mListContainer.clearAnimation();
        }
        this.mProgressContainer.setVisibility(0);
        this.mListContainer.setVisibility(8);
    }

    public void loadAllData() {
        if (this.mAdapter == null) {
            this.mPreloadPending = true;
        } else {
            this.mAdapter.loadAllData();
            this.mPreloadPending = false;
        }
    }

    @Override // android.support.v4.app.DialogFragment
    public Dialog onCreateDialog(Bundle bundle) {
        this.mRootLayout = (FrameLayout) LayoutInflater.from(getActivity()).inflate(it.imwatch.launcher.bertha.R.layout.frag_appslist, (ViewGroup) null);
        ensureList();
        setListShown(false, false);
        this.mAdapter = new AppsListAdapter(getActivity());
        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
        builder.setView(this.mRootLayout);
        View inflate = View.inflate(getActivity(), it.imwatch.launcher.bertha.R.layout.appchooser_header, null);
        builder.setCustomTitle(inflate);
        ((RTLTextView) inflate.findViewById(R.id.title)).setRTLText(getString(it.imwatch.launcher.bertha.R.string.choose_application_dialog), false);
        builder.setCancelable(true);
        AlertDialog create = builder.create();
        create.getWindow().setFlags(2, 2);
        create.setCanceledOnTouchOutside(true);
        return create;
    }

    @Override // android.support.v4.app.LoaderManager.LoaderCallbacks
    public Loader<List<AppInfo>> onCreateLoader(int i, Bundle bundle) {
        if (DEBUG) {
            Log.d(TAG, "onCreateLoader for Loader ID " + i);
        }
        return new AppsListLoader(this.mParentFrag.getActivity());
    }

    @Override // android.support.v4.app.LoaderManager.LoaderCallbacks
    public void onLoadFinished(Loader<List<AppInfo>> loader, List<AppInfo> list) {
        if (DEBUG) {
            Log.d(TAG, "onLoadFinished: data has " + list.size() + " element(s)");
        }
        if (this.mParentFrag == null) {
            Log.w(TAG, "The parent Fragment is null, because something has happened in an implausible way. FRAK!");
            Log.i(TAG, "Starting the infinite improbability drive to avoid the TOD effect");
            dismissAllowingStateLoss();
            return;
        }
        if (this.mAdapter == null) {
            this.mAdapter = new AppsListAdapter(getActivity());
        }
        this.mAdapter.setData(list);
        if (this.mListView != null) {
            this.mListView.setAdapter((ListAdapter) this.mAdapter);
            Log.d(TAG, "The Adapter has not been attached to the list yet, I'm doing it now");
            this.mAdapter.setOnItemClickListener(new AdapterView.OnItemClickListener() { // from class: it.imwatch.launcher.bertha.fragments.QuickAppChooserDialog.2
                @Override // android.widget.AdapterView.OnItemClickListener
                public void onItemClick(AdapterView<?> adapterView, View view, int i, long j) {
                    if (QuickAppChooserDialog.DEBUG) {
                        Log.d(QuickAppChooserDialog.TAG, "The user has selected a new quickapp from the list: " + i);
                    }
                    QuickAppChooserDialog.this.mParentFrag.setQuickApp(QuickAppChooserDialog.this.mQuickAppPos, ((AppView) view).getAppInfo());
                    QuickAppChooserDialog.this.dismiss();
                }
            });
            setListShown(true, true);
            if (this.mPreloadPending) {
                loadAllData();
            }
        }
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
    public void onResume() {
        super.onResume();
        loadAllData();
    }

    @Override // android.support.v4.app.DialogFragment, android.support.v4.app.Fragment
    public void onStart() {
        super.onStart();
        getLoaderManager().initLoader(0, null, this);
    }

    @Override // android.support.v4.app.DialogFragment, android.support.v4.app.Fragment
    public void onStop() {
        super.onStop();
        this.mListView = null;
        this.mParentFrag = null;
        this.mAdapter = null;
    }

    public void setEmptyText(CharSequence charSequence) {
        if (DEBUG) {
            Log.d(TAG, "Setting the \"empty\" text: " + ((Object) charSequence));
        }
        ensureList();
        if (this.mEmptyView == null) {
            throw new IllegalStateException("Can't be used with a custom content view");
        }
        this.mEmptyView.setText(charSequence);
        this.mListView.setEmptyView(this.mEmptyView);
        this.mEmptyText = charSequence;
    }
}
