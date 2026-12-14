package it.imwatch.launcher.bertha.fragments;

import android.os.Bundle;
import android.support.v4.content.Loader;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.utils.AppInfo;
import it.imwatch.launcher.bertha.utils.WatchesListLoader;
import java.util.List;

/* loaded from: classes.dex */
public class WatchChooserDialog extends QuickAppChooserDialog {
    private static final String TAG = DrawerFragment.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    public WatchChooserDialog(ClockHomeFragment clockHomeFragment, int i) {
        super(clockHomeFragment, i);
    }

    @Override // it.imwatch.launcher.bertha.fragments.QuickAppChooserDialog, android.support.v4.app.LoaderManager.LoaderCallbacks
    public Loader<List<AppInfo>> onCreateLoader(int i, Bundle bundle) {
        if (DEBUG) {
            Log.d(TAG, "onCreateLoader for Loader ID " + i);
        }
        return new WatchesListLoader(this.mParentFrag.getActivity());
    }
}
