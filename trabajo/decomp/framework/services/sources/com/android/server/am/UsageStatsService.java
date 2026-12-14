package com.android.server.am;

import android.content.ComponentName;
import android.content.Context;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Process;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.util.Log;
import com.android.internal.app.IUsageStats;
import com.android.internal.os.PkgUsageStats;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/* loaded from: classes.dex */
public final class UsageStatsService extends IUsageStats.Stub {
    private static final int CHECKIN_VERSION = 4;
    private static final String FILE_PREFIX = "usage-";
    private static final int FILE_WRITE_INTERVAL = 1800000;
    private static final int[] LAUNCH_TIME_BINS = {250, 500, 750, 1000, 1500, 2000, 3000, 4000, 5000};
    private static final int MAX_NUM_FILES = 5;
    private static final int NUM_LAUNCH_TIME_BINS = 10;
    public static final String SERVICE_NAME = "usagestats";
    private static final String TAG = "UsageStats";
    private static final int VERSION = 1005;
    private static final boolean localLOGV = false;
    static IUsageStats sService;
    private Context mContext;
    private File mDir;
    private File mFile;
    private String mFileLeaf;
    private boolean mIsResumed;
    private String mLastResumedComp;
    private String mLastResumedPkg;
    private int mLastWriteDay;
    private long mLastWriteElapsedTime;
    private final Map<String, PkgUsageStatsExtended> mStats = new HashMap();
    final Object mStatsLock = new Object();
    final Object mFileLock = new Object();
    private Calendar mCal = Calendar.getInstance(TimeZone.getTimeZone("GMT+0"));

    static class TimeStats {
        int count;
        int[] times;

        TimeStats() {
            this.times = new int[UsageStatsService.NUM_LAUNCH_TIME_BINS];
        }

        void incCount() {
            this.count++;
        }

        void add(int val) {
            int[] bins = UsageStatsService.LAUNCH_TIME_BINS;
            for (int i = 0; i < 9; i++) {
                if (val < bins[i]) {
                    int[] iArr = this.times;
                    iArr[i] = iArr[i] + 1;
                    return;
                }
            }
            int[] iArr2 = this.times;
            iArr2[9] = iArr2[9] + 1;
        }

        TimeStats(Parcel in) {
            this.times = new int[UsageStatsService.NUM_LAUNCH_TIME_BINS];
            this.count = in.readInt();
            int[] localTimes = this.times;
            for (int i = 0; i < UsageStatsService.NUM_LAUNCH_TIME_BINS; i++) {
                localTimes[i] = in.readInt();
            }
        }

        void writeToParcel(Parcel out) {
            out.writeInt(this.count);
            int[] localTimes = this.times;
            for (int i = 0; i < UsageStatsService.NUM_LAUNCH_TIME_BINS; i++) {
                out.writeInt(localTimes[i]);
            }
        }
    }

    private class PkgUsageStatsExtended {
        int mLaunchCount;
        final HashMap<String, TimeStats> mLaunchTimes;
        long mPausedTime;
        long mResumedTime;
        long mUsageTime;

        PkgUsageStatsExtended() {
            this.mLaunchTimes = new HashMap<>();
            this.mLaunchCount = 0;
            this.mUsageTime = 0L;
        }

        PkgUsageStatsExtended(Parcel in) {
            this.mLaunchTimes = new HashMap<>();
            this.mLaunchCount = in.readInt();
            this.mUsageTime = in.readLong();
            int N = in.readInt();
            for (int i = 0; i < N; i++) {
                String comp = in.readString();
                TimeStats times = new TimeStats(in);
                this.mLaunchTimes.put(comp, times);
            }
        }

        void updateResume(boolean launched) {
            if (launched) {
                this.mLaunchCount++;
            }
            this.mResumedTime = SystemClock.elapsedRealtime();
        }

        void updatePause() {
            this.mPausedTime = SystemClock.elapsedRealtime();
            this.mUsageTime += this.mPausedTime - this.mResumedTime;
        }

        void addLaunchCount(String comp) {
            TimeStats times = this.mLaunchTimes.get(comp);
            if (times == null) {
                times = new TimeStats();
                this.mLaunchTimes.put(comp, times);
            }
            times.incCount();
        }

        void addLaunchTime(String comp, int millis) {
            TimeStats times = this.mLaunchTimes.get(comp);
            if (times == null) {
                times = new TimeStats();
                this.mLaunchTimes.put(comp, times);
            }
            times.add(millis);
        }

        void writeToParcel(Parcel out) {
            out.writeInt(this.mLaunchCount);
            out.writeLong(this.mUsageTime);
            int N = this.mLaunchTimes.size();
            out.writeInt(N);
            if (N > 0) {
                for (Map.Entry<String, TimeStats> ent : this.mLaunchTimes.entrySet()) {
                    out.writeString(ent.getKey());
                    TimeStats times = ent.getValue();
                    times.writeToParcel(out);
                }
            }
        }

        void clear() {
            this.mLaunchTimes.clear();
            this.mLaunchCount = 0;
            this.mUsageTime = 0L;
        }
    }

    UsageStatsService(String dir) {
        this.mDir = new File(dir);
        this.mDir.mkdir();
        File parentDir = this.mDir.getParentFile();
        String[] fList = parentDir.list();
        if (fList != null) {
            String prefix = this.mDir.getName() + ".";
            int i = fList.length;
            while (i > 0) {
                i--;
                if (fList[i].startsWith(prefix)) {
                    Log.i(TAG, "Deleting old usage file: " + fList[i]);
                    new File(parentDir, fList[i]).delete();
                }
            }
        }
        this.mFileLeaf = getCurrentDateStr(FILE_PREFIX);
        this.mFile = new File(this.mDir, this.mFileLeaf);
        readStatsFromFile();
        this.mLastWriteElapsedTime = SystemClock.elapsedRealtime();
        this.mLastWriteDay = this.mCal.get(6);
    }

    private String getCurrentDateStr(String prefix) {
        this.mCal.setTimeInMillis(System.currentTimeMillis());
        StringBuilder sb = new StringBuilder();
        if (prefix != null) {
            sb.append(prefix);
        }
        sb.append(this.mCal.get(1));
        int mm = (this.mCal.get(2) - 0) + 1;
        if (mm < NUM_LAUNCH_TIME_BINS) {
            sb.append("0");
        }
        sb.append(mm);
        int dd = this.mCal.get(5);
        if (dd < NUM_LAUNCH_TIME_BINS) {
            sb.append("0");
        }
        sb.append(dd);
        return sb.toString();
    }

    private Parcel getParcelForFile(File file) throws IOException {
        FileInputStream stream = new FileInputStream(file);
        byte[] raw = readFully(stream);
        Parcel in = Parcel.obtain();
        in.unmarshall(raw, 0, raw.length);
        in.setDataPosition(0);
        stream.close();
        return in;
    }

    private void readStatsFromFile() {
        File newFile = this.mFile;
        synchronized (this.mFileLock) {
            try {
                if (newFile.exists()) {
                    readStatsFLOCK(newFile);
                } else {
                    checkFileLimitFLOCK();
                    newFile.createNewFile();
                }
            } catch (IOException e) {
                Log.w(TAG, "Error : " + e + " reading data from file:" + newFile);
            }
        }
    }

    private void readStatsFLOCK(File file) throws IOException {
        Parcel in = getParcelForFile(file);
        int vers = in.readInt();
        if (vers != VERSION) {
            Log.w(TAG, "Usage stats version changed; dropping");
            return;
        }
        int N = in.readInt();
        while (N > 0) {
            N--;
            String pkgName = in.readString();
            if (pkgName != null) {
                PkgUsageStatsExtended pus = new PkgUsageStatsExtended(in);
                synchronized (this.mStatsLock) {
                    this.mStats.put(pkgName, pus);
                }
            } else {
                return;
            }
        }
    }

    private ArrayList<String> getUsageStatsFileListFLOCK() {
        String[] fList = this.mDir.list();
        if (fList == null) {
            return null;
        }
        ArrayList<String> fileList = new ArrayList<>();
        for (String file : fList) {
            if (file.startsWith(FILE_PREFIX)) {
                if (file.endsWith(".bak")) {
                    new File(this.mDir, file).delete();
                } else {
                    fileList.add(file);
                }
            }
        }
        return fileList;
    }

    private void checkFileLimitFLOCK() {
        int count;
        ArrayList<String> fileList = getUsageStatsFileListFLOCK();
        if (fileList != null && (count = fileList.size()) > 5) {
            Collections.sort(fileList);
            int count2 = count - 5;
            for (int i = 0; i < count2; i++) {
                String fileName = fileList.get(i);
                File file = new File(this.mDir, fileName);
                Log.i(TAG, "Deleting usage file : " + fileName);
                file.delete();
            }
        }
    }

    private void writeStatsToFile(boolean force) {
        synchronized (this.mFileLock) {
            this.mCal.setTimeInMillis(System.currentTimeMillis());
            int curDay = this.mCal.get(6);
            boolean dayChanged = curDay != this.mLastWriteDay;
            long currElapsedTime = SystemClock.elapsedRealtime();
            if (force || currElapsedTime - this.mLastWriteElapsedTime >= 1800000 || dayChanged) {
                this.mFileLeaf = getCurrentDateStr(FILE_PREFIX);
                File backupFile = new File(this.mFile.getPath() + ".bak");
                this.mFile.renameTo(backupFile);
                try {
                    writeStatsFLOCK();
                    this.mLastWriteElapsedTime = currElapsedTime;
                    if (dayChanged) {
                        this.mLastWriteDay = curDay;
                        synchronized (this.mStats) {
                            this.mStats.clear();
                        }
                        this.mFile = new File(this.mDir, this.mFileLeaf);
                        checkFileLimitFLOCK();
                    }
                    if (backupFile != null) {
                        backupFile.delete();
                    }
                } catch (IOException e) {
                    Log.w(TAG, "Failed writing stats to file:" + this.mFile);
                    if (backupFile != null) {
                        this.mFile.delete();
                        backupFile.renameTo(this.mFile);
                    }
                }
            }
        }
    }

    private void writeStatsFLOCK() throws IOException {
        FileOutputStream stream = new FileOutputStream(this.mFile);
        try {
            Parcel out = Parcel.obtain();
            writeStatsToParcelFLOCK(out);
            stream.write(out.marshall());
            out.recycle();
            stream.flush();
        } finally {
            stream.close();
        }
    }

    private void writeStatsToParcelFLOCK(Parcel out) {
        synchronized (this.mStatsLock) {
            out.writeInt(VERSION);
            Set<String> keys = this.mStats.keySet();
            out.writeInt(keys.size());
            for (String key : keys) {
                PkgUsageStatsExtended pus = this.mStats.get(key);
                out.writeString(key);
                pus.writeToParcel(out);
            }
        }
    }

    public void publish(Context context) {
        this.mContext = context;
        ServiceManager.addService(SERVICE_NAME, asBinder());
    }

    public void shutdown() {
        Log.w(TAG, "Writing usage stats before shutdown...");
        writeStatsToFile(true);
    }

    public static IUsageStats getService() {
        if (sService != null) {
            return sService;
        }
        IBinder b = ServiceManager.getService(SERVICE_NAME);
        sService = asInterface(b);
        return sService;
    }

    public void noteResumeComponent(ComponentName componentName) {
        enforceCallingPermission();
        synchronized (this.mStatsLock) {
            if (componentName != null) {
                String pkgName = componentName.getPackageName();
                if (pkgName != null) {
                    boolean samePackage = pkgName.equals(this.mLastResumedPkg);
                    if (this.mIsResumed) {
                        if (samePackage) {
                            Log.w(TAG, "Something wrong here, didn't expect " + pkgName + " to be resumed");
                            return;
                        } else if (this.mLastResumedPkg != null) {
                            Log.w(TAG, "Unexpected resume of " + pkgName + " while already resumed in " + this.mLastResumedPkg);
                            PkgUsageStatsExtended pus = this.mStats.get(this.mLastResumedPkg);
                            if (pus != null) {
                                pus.updatePause();
                            }
                        }
                    }
                    boolean sameComp = samePackage && componentName.getClassName().equals(this.mLastResumedComp);
                    this.mIsResumed = true;
                    this.mLastResumedPkg = pkgName;
                    this.mLastResumedComp = componentName.getClassName();
                    PkgUsageStatsExtended pus2 = this.mStats.get(pkgName);
                    if (pus2 == null) {
                        pus2 = new PkgUsageStatsExtended();
                        this.mStats.put(pkgName, pus2);
                    }
                    pus2.updateResume(!samePackage);
                    if (!sameComp) {
                        pus2.addLaunchCount(this.mLastResumedComp);
                    }
                }
            }
        }
    }

    public void notePauseComponent(ComponentName componentName) {
        enforceCallingPermission();
        synchronized (this.mStatsLock) {
            if (componentName != null) {
                String pkgName = componentName.getPackageName();
                if (pkgName != null) {
                    if (!this.mIsResumed) {
                        Log.w(TAG, "Something wrong here, didn't expect " + pkgName + " to be paused");
                    } else {
                        this.mIsResumed = false;
                        PkgUsageStatsExtended pus = this.mStats.get(pkgName);
                        if (pus == null) {
                            Log.w(TAG, "No package stats for pkg:" + pkgName);
                        } else {
                            pus.updatePause();
                            writeStatsToFile(false);
                        }
                    }
                }
            }
        }
    }

    public void noteLaunchTime(ComponentName componentName, int millis) {
        String pkgName;
        enforceCallingPermission();
        if (componentName != null && (pkgName = componentName.getPackageName()) != null) {
            writeStatsToFile(false);
            synchronized (this.mStatsLock) {
                PkgUsageStatsExtended pus = this.mStats.get(pkgName);
                if (pus != null) {
                    pus.addLaunchTime(componentName.getClassName(), millis);
                }
            }
        }
    }

    public void enforceCallingPermission() {
        if (Binder.getCallingPid() != Process.myPid()) {
            this.mContext.enforcePermission("android.permission.UPDATE_DEVICE_STATS", Binder.getCallingPid(), Binder.getCallingUid(), null);
        }
    }

    public PkgUsageStats getPkgUsageStats(ComponentName componentName) {
        String pkgName;
        PkgUsageStats pkgUsageStats;
        this.mContext.enforceCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS", null);
        if (componentName == null || (pkgName = componentName.getPackageName()) == null) {
            return null;
        }
        synchronized (this.mStatsLock) {
            PkgUsageStatsExtended pus = this.mStats.get(pkgName);
            pkgUsageStats = pus == null ? null : new PkgUsageStats(pkgName, pus.mLaunchCount, pus.mUsageTime);
        }
        return pkgUsageStats;
    }

    public PkgUsageStats[] getAllPkgUsageStats() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS", null);
        synchronized (this.mStatsLock) {
            Set<String> keys = this.mStats.keySet();
            int size = keys.size();
            if (size <= 0) {
                return null;
            }
            PkgUsageStats[] retArr = new PkgUsageStats[size];
            int i = 0;
            for (String key : keys) {
                PkgUsageStatsExtended pus = this.mStats.get(key);
                retArr[i] = new PkgUsageStats(key, pus.mLaunchCount, pus.mUsageTime);
                i++;
            }
            return retArr;
        }
    }

    static byte[] readFully(FileInputStream stream) throws IOException {
        int pos = 0;
        byte[] data = new byte[stream.available()];
        while (true) {
            int amt = stream.read(data, pos, data.length - pos);
            if (amt <= 0) {
                return data;
            }
            pos += amt;
            int avail = stream.available();
            if (avail > data.length - pos) {
                byte[] newData = new byte[pos + avail];
                System.arraycopy(data, 0, newData, 0, pos);
                data = newData;
            }
        }
    }

    private void collectDumpInfoFLOCK(PrintWriter pw, boolean isCompactOutput, boolean deleteAfterPrint, HashSet<String> packages) {
        List<String> fileList = getUsageStatsFileListFLOCK();
        if (fileList != null) {
            Collections.sort(fileList);
            for (String file : fileList) {
                if (!deleteAfterPrint || !file.equalsIgnoreCase(this.mFileLeaf)) {
                    File dFile = new File(this.mDir, file);
                    String dateStr = file.substring(FILE_PREFIX.length());
                    try {
                        Parcel in = getParcelForFile(dFile);
                        collectDumpInfoFromParcelFLOCK(in, pw, dateStr, isCompactOutput, packages);
                        if (deleteAfterPrint) {
                            dFile.delete();
                        }
                    } catch (FileNotFoundException e) {
                        Log.w(TAG, "Failed with " + e + " when collecting dump info from file : " + file);
                        return;
                    } catch (IOException e2) {
                        Log.w(TAG, "Failed with " + e2 + " when collecting dump info from file : " + file);
                    }
                }
            }
        }
    }

    private void collectDumpInfoFromParcelFLOCK(Parcel in, PrintWriter pw, String date, boolean isCompactOutput, HashSet<String> packages) {
        StringBuilder sb = new StringBuilder(512);
        if (isCompactOutput) {
            sb.append("D:");
            sb.append(4);
            sb.append(',');
        } else {
            sb.append("Date: ");
        }
        sb.append(date);
        int vers = in.readInt();
        if (vers != VERSION) {
            sb.append(" (old data version)");
            pw.println(sb.toString());
            return;
        }
        pw.println(sb.toString());
        int N = in.readInt();
        while (N > 0) {
            N--;
            String pkgName = in.readString();
            if (pkgName != null) {
                sb.setLength(0);
                PkgUsageStatsExtended pus = new PkgUsageStatsExtended(in);
                if (packages == null || packages.contains(pkgName)) {
                    if (isCompactOutput) {
                        sb.append("P:");
                        sb.append(pkgName);
                        sb.append(',');
                        sb.append(pus.mLaunchCount);
                        sb.append(',');
                        sb.append(pus.mUsageTime);
                        sb.append('\n');
                        int NC = pus.mLaunchTimes.size();
                        if (NC > 0) {
                            for (Map.Entry<String, TimeStats> ent : pus.mLaunchTimes.entrySet()) {
                                sb.append("A:");
                                sb.append(ent.getKey());
                                TimeStats times = ent.getValue();
                                sb.append(',');
                                sb.append(times.count);
                                for (int i = 0; i < NUM_LAUNCH_TIME_BINS; i++) {
                                    sb.append(",");
                                    sb.append(times.times[i]);
                                }
                                sb.append('\n');
                            }
                        }
                    } else {
                        sb.append("  ");
                        sb.append(pkgName);
                        sb.append(": ");
                        sb.append(pus.mLaunchCount);
                        sb.append(" times, ");
                        sb.append(pus.mUsageTime);
                        sb.append(" ms");
                        sb.append('\n');
                        int NC2 = pus.mLaunchTimes.size();
                        if (NC2 > 0) {
                            for (Map.Entry<String, TimeStats> ent2 : pus.mLaunchTimes.entrySet()) {
                                sb.append("    ");
                                sb.append(ent2.getKey());
                                TimeStats times2 = ent2.getValue();
                                sb.append(": ");
                                sb.append(times2.count);
                                sb.append(" starts");
                                int lastBin = 0;
                                for (int i2 = 0; i2 < 9; i2++) {
                                    if (times2.times[i2] != 0) {
                                        sb.append(", ");
                                        sb.append(lastBin);
                                        sb.append('-');
                                        sb.append(LAUNCH_TIME_BINS[i2]);
                                        sb.append("ms=");
                                        sb.append(times2.times[i2]);
                                    }
                                    lastBin = LAUNCH_TIME_BINS[i2];
                                }
                                if (times2.times[9] != 0) {
                                    sb.append(", ");
                                    sb.append(">=");
                                    sb.append(lastBin);
                                    sb.append("ms=");
                                    sb.append(times2.times[9]);
                                }
                                sb.append('\n');
                            }
                        }
                    }
                }
                pw.write(sb.toString());
            } else {
                return;
            }
        }
    }

    private static boolean scanArgs(String[] args, String value) {
        if (args != null) {
            for (String arg : args) {
                if (value.equals(arg)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String scanArgsData(String[] args, String value) {
        if (args != null) {
            int N = args.length;
            for (int i = 0; i < N; i++) {
                if (value.equals(args[i])) {
                    int i2 = i + 1;
                    if (i2 < N) {
                        return args[i2];
                    }
                    return null;
                }
            }
        }
        return null;
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        boolean isCheckinRequest = scanArgs(args, "--checkin");
        boolean isCompactOutput = isCheckinRequest || scanArgs(args, "-c");
        boolean deleteAfterPrint = isCheckinRequest || scanArgs(args, "-d");
        String rawPackages = scanArgsData(args, "--packages");
        if (!deleteAfterPrint) {
            writeStatsToFile(true);
        }
        HashSet<String> packages = null;
        if (rawPackages != null) {
            if (!"*".equals(rawPackages)) {
                String[] names = rawPackages.split(",");
                for (String n : names) {
                    if (packages == null) {
                        packages = new HashSet<>();
                    }
                    packages.add(n);
                }
            }
        } else if (isCheckinRequest) {
            Log.w(TAG, "Checkin without packages");
            return;
        }
        synchronized (this.mFileLock) {
            collectDumpInfoFLOCK(pw, isCompactOutput, deleteAfterPrint, packages);
        }
    }
}
