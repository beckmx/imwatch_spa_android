package com.android.server;

import android.app.BackupAgent;
import android.backup.BackupDataInput;
import android.backup.BackupDataOutput;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
public class PackageManagerBackupAgent extends BackupAgent {
    private static final boolean DEBUG = true;
    private static final String GLOBAL_METADATA_KEY = "@meta@";
    private static final String TAG = "PMBA";
    private List<PackageInfo> mAllPackages;
    private PackageManager mPackageManager;
    private String mStoredIncrementalVersion;
    private int mStoredSdkVersion;
    private HashMap<String, Metadata> mStateVersions = new HashMap<>();
    private final HashSet<String> mExisting = new HashSet<>();
    private HashMap<String, Metadata> mRestoredSignatures = null;
    private boolean mHasMetadata = false;

    public class Metadata {
        public Signature[] signatures;
        public int versionCode;

        Metadata(int version, Signature[] sigs) {
            this.versionCode = version;
            this.signatures = sigs;
        }
    }

    PackageManagerBackupAgent(PackageManager packageMgr, List<PackageInfo> packages) {
        this.mPackageManager = packageMgr;
        this.mAllPackages = packages;
    }

    public boolean hasMetadata() {
        return this.mHasMetadata;
    }

    public Metadata getRestoredMetadata(String packageName) {
        if (this.mRestoredSignatures != null) {
            return this.mRestoredSignatures.get(packageName);
        }
        Log.w(TAG, "getRestoredMetadata() before metadata read!");
        return null;
    }

    public void onBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState) {
        Log.v(TAG, "onBackup()");
        ByteArrayOutputStream bufStream = new ByteArrayOutputStream();
        DataOutputStream outWriter = new DataOutputStream(bufStream);
        parseStateFile(oldState);
        if (this.mStoredIncrementalVersion == null || !this.mStoredIncrementalVersion.equals(Build.VERSION.INCREMENTAL)) {
            Log.i(TAG, "Previous metadata " + this.mStoredIncrementalVersion + " mismatch vs " + Build.VERSION.INCREMENTAL + " - rewriting");
            this.mExisting.clear();
        }
        try {
            if (!this.mExisting.contains(GLOBAL_METADATA_KEY)) {
                Log.v(TAG, "Storing global metadata key");
                outWriter.writeInt(Build.VERSION.SDK_INT);
                outWriter.writeUTF(Build.VERSION.INCREMENTAL);
                byte[] metadata = bufStream.toByteArray();
                data.writeEntityHeader(GLOBAL_METADATA_KEY, metadata.length);
                data.writeEntityData(metadata, metadata.length);
            } else {
                Log.v(TAG, "Global metadata key already stored");
                this.mExisting.remove(GLOBAL_METADATA_KEY);
            }
            for (PackageInfo pkg : this.mAllPackages) {
                String packName = pkg.packageName;
                if (!packName.equals(GLOBAL_METADATA_KEY)) {
                    try {
                        PackageInfo info = this.mPackageManager.getPackageInfo(packName, 64);
                        boolean doBackup = false;
                        if (!this.mExisting.contains(packName)) {
                            doBackup = DEBUG;
                        } else {
                            if (info.versionCode != this.mStateVersions.get(packName).versionCode) {
                                doBackup = DEBUG;
                            }
                            this.mExisting.remove(packName);
                        }
                        if (doBackup) {
                            bufStream.reset();
                            outWriter.writeInt(info.versionCode);
                            byte[] versionBuf = bufStream.toByteArray();
                            byte[] sigs = flattenSignatureArray(info.signatures);
                            Log.v(TAG, "+ metadata for " + packName + " version=" + info.versionCode + " versionLen=" + versionBuf.length + " sigsLen=" + sigs.length);
                            data.writeEntityHeader(packName, versionBuf.length + sigs.length);
                            data.writeEntityData(versionBuf, versionBuf.length);
                            data.writeEntityData(sigs, sigs.length);
                        }
                    } catch (PackageManager.NameNotFoundException e) {
                        this.mExisting.add(packName);
                    }
                }
            }
            Iterator i$ = this.mExisting.iterator();
            while (i$.hasNext()) {
                String app = i$.next();
                Log.v(TAG, "- removing metadata for deleted pkg " + app);
                try {
                    data.writeEntityHeader(app, -1);
                } catch (IOException e2) {
                    Log.e(TAG, "Unable to write package deletions!");
                    return;
                }
            }
            writeStateFile(this.mAllPackages, newState);
        } catch (IOException e3) {
            Log.e(TAG, "Unable to write package backup data file!");
        }
    }

    public void onRestore(BackupDataInput data, int appVersionCode, ParcelFileDescriptor newState) throws IOException {
        List<ApplicationInfo> restoredApps = new ArrayList<>();
        HashMap<String, Metadata> sigMap = new HashMap<>();
        Log.v(TAG, "onRestore()");
        while (data.readNextHeader()) {
            String key = data.getKey();
            int dataSize = data.getDataSize();
            Log.v(TAG, "   got key=" + key + " dataSize=" + dataSize);
            byte[] dataBuf = new byte[dataSize];
            data.readEntityData(dataBuf, 0, dataSize);
            ByteArrayInputStream baStream = new ByteArrayInputStream(dataBuf);
            DataInputStream in = new DataInputStream(baStream);
            if (key.equals(GLOBAL_METADATA_KEY)) {
                int storedSdkVersion = in.readInt();
                Log.v(TAG, "   storedSystemVersion = -1");
                if (-1 > Build.VERSION.SDK_INT) {
                    Log.w(TAG, "Restore set was from a later version of Android; not restoring");
                    return;
                }
                this.mStoredSdkVersion = storedSdkVersion;
                this.mStoredIncrementalVersion = in.readUTF();
                this.mHasMetadata = DEBUG;
                Log.i(TAG, "Restore set version -1 is compatible with OS version " + Build.VERSION.SDK_INT + " (" + this.mStoredIncrementalVersion + " vs " + Build.VERSION.INCREMENTAL + ")");
            } else {
                int versionCode = in.readInt();
                Signature[] sigs = unflattenSignatureArray(in);
                Log.i(TAG, "   restored metadata for " + key + " dataSize=" + dataSize + " versionCode=" + versionCode + " sigs=" + sigs);
                ApplicationInfo app = new ApplicationInfo();
                app.packageName = key;
                restoredApps.add(app);
                sigMap.put(key, new Metadata(versionCode, sigs));
            }
        }
        this.mRestoredSignatures = sigMap;
    }

    private byte[] flattenSignatureArray(Signature[] allSigs) {
        ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(outBuf);
        try {
            out.writeInt(allSigs.length);
            for (Signature sig : allSigs) {
                byte[] flat = sig.toByteArray();
                out.writeInt(flat.length);
                out.write(flat);
            }
            return outBuf.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private Signature[] unflattenSignatureArray(DataInputStream in) {
        Signature[] sigs = null;
        try {
            int num = in.readInt();
            Log.v(TAG, " ... unflatten read " + num);
            sigs = new Signature[num];
            for (int i = 0; i < num; i++) {
                int len = in.readInt();
                byte[] flatSig = new byte[len];
                in.read(flatSig);
                sigs[i] = new Signature(flatSig);
            }
        } catch (EOFException e) {
            if (sigs == null) {
                Log.w(TAG, "Empty signature block found");
            }
        } catch (IOException e2) {
            Log.d(TAG, "Unable to unflatten sigs");
            return null;
        }
        return sigs;
    }

    private void parseStateFile(ParcelFileDescriptor stateFile) {
        this.mExisting.clear();
        this.mStateVersions.clear();
        this.mStoredSdkVersion = 0;
        this.mStoredIncrementalVersion = null;
        FileInputStream instream = new FileInputStream(stateFile.getFileDescriptor());
        DataInputStream in = new DataInputStream(instream);
        byte[] bArr = new byte[256];
        try {
            if (in.readUTF().equals(GLOBAL_METADATA_KEY)) {
                this.mStoredSdkVersion = in.readInt();
                this.mStoredIncrementalVersion = in.readUTF();
                this.mExisting.add(GLOBAL_METADATA_KEY);
                while (true) {
                    String pkg = in.readUTF();
                    int versionCode = in.readInt();
                    this.mExisting.add(pkg);
                    this.mStateVersions.put(pkg, new Metadata(versionCode, null));
                }
            } else {
                Log.e(TAG, "No global metadata in state file!");
            }
        } catch (EOFException e) {
        } catch (IOException e2) {
            Log.e(TAG, "Unable to read Package Manager state file: " + e2);
        }
    }

    private void writeStateFile(List<PackageInfo> pkgs, ParcelFileDescriptor stateFile) {
        FileOutputStream outstream = new FileOutputStream(stateFile.getFileDescriptor());
        DataOutputStream out = new DataOutputStream(outstream);
        try {
            out.writeUTF(GLOBAL_METADATA_KEY);
            out.writeInt(Build.VERSION.SDK_INT);
            out.writeUTF(Build.VERSION.INCREMENTAL);
            for (PackageInfo pkg : pkgs) {
                out.writeUTF(pkg.packageName);
                out.writeInt(pkg.versionCode);
            }
        } catch (IOException e) {
            Log.e(TAG, "Unable to write package manager state file!");
        }
    }
}
