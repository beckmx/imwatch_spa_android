package it.kynetics.imwatch.imagent.installer;

import android.content.pm.IPackageDeleteObserver;
import android.content.pm.IPackageInstallObserver;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.RemoteException;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.kynetics.imwatch.imagent.ImAgentService;
import java.io.File;
import java.lang.reflect.Method;

/* loaded from: classes.dex */
public class AppInstaller {
    private static final int INSTALL_REPLACE_EXISTING = 2;
    private static final int UNINSTALL_DONT_DELETE_DATA = 1;

    private static class PackageDeleteObserver extends IPackageDeleteObserver.Stub {
        private OnDeletedPackage onDeletePackage;

        public PackageDeleteObserver(OnDeletedPackage onDeletedPackage) {
            this.onDeletePackage = onDeletedPackage;
        }

        @Override // android.content.pm.IPackageDeleteObserver
        public void packageDeleted(boolean z) throws RemoteException {
            this.onDeletePackage.packageDeleted(z);
        }
    }

    private static class PackageInstallObserver extends IPackageInstallObserver.Stub {
        private OnInstalledPackage onInstalledPackaged;

        public PackageInstallObserver(OnInstalledPackage onInstalledPackage) {
            this.onInstalledPackaged = onInstalledPackage;
        }

        @Override // android.content.pm.IPackageInstallObserver
        public void packageInstalled(String str, int i) throws RemoteException {
            if (this.onInstalledPackaged != null) {
                this.onInstalledPackaged.packageInstalled(str, i);
            }
        }
    }

    public static void install(PackageManager packageManager, File file, OnInstalledPackage onInstalledPackage) throws Exception {
        Uri fromFile = Uri.fromFile(file);
        try {
            for (Method method : packageManager.getClass().getMethods()) {
                if (method.getName().equals("installPackage")) {
                    if (Configuration.LOG_ENABLED) {
                        Log.e(ImAgentService.TAG, "Installing [" + file.getAbsolutePath() + "]...");
                    }
                    method.invoke(packageManager, fromFile, new PackageInstallObserver(onInstalledPackage), 2, "it.kynetics.imwatch.imagent");
                    return;
                }
            }
        } catch (Exception e) {
            if (Configuration.LOG_ENABLED) {
                Log.e(ImAgentService.TAG, "Unable to install [" + fromFile + "]", e);
            }
            throw e;
        }
    }

    public static boolean isInstalled(PackageManager packageManager, String str) {
        try {
            return packageManager.getPackageInfo(str, 8192) != null;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public static void uninstall(PackageManager packageManager, String str, OnDeletedPackage onDeletedPackage) throws Exception {
        try {
            for (Method method : packageManager.getClass().getMethods()) {
                if (method.getName().equals("deletePackage")) {
                    if (Configuration.LOG_ENABLED) {
                        Log.e(ImAgentService.TAG, "Uninstalling...");
                    }
                    method.invoke(packageManager, str, new PackageDeleteObserver(onDeletedPackage), 0);
                    return;
                }
            }
        } catch (Exception e) {
            if (Configuration.LOG_ENABLED) {
                Log.e(ImAgentService.TAG, "Unable to uninstall [" + str + "]", e);
            }
            throw e;
        }
    }
}
