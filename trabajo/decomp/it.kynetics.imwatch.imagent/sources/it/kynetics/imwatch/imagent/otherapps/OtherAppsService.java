package it.kynetics.imwatch.imagent.otherapps;

import android.app.ActivityManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.imagent.ImAgentConstants;
import it.kynetics.imwatch.imagent.ImAgentService;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.LineNumberReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/* loaded from: classes.dex */
public class OtherAppsService extends Service {
    public static final String BUNDLE_FILTER = "bundle_filter";
    public static final String BUNDLE_PROCESS = "package_name";
    public static final String KILLED_LOG = "killed_apps.log";
    private static final String LOG_FILE = "killedApps.log";
    private static final String LOG_PATH = "/data/data/it.kynetics.imwatch.imagent/files/";
    private static final int WAIT_UPDATE_EXTENDED = 10000;
    private static final int WAIT_UPDATING = 10000;
    public static Context context;
    private static TimeoutThread currentThread;
    private static ImAgentService mImAgentService;
    private ArrayList<String> broadcastReceivers;
    private ThreadDescriptor mThreadDescriptor;
    private HashMap<String, Bundle> map_bundle;
    private HashMap<String, ThreadState> map_threads;
    private Map<String, String> thirdPartsApps;
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final String TAG = OtherAppsService.class.getSimpleName();
    private static State actual_state = State.UPDATING_CONF;
    private static int NUMBER_PROCESS_LOG = 30;
    private IBinder mBinder = new LocalBinder();
    private int map_index = 0;

    public class LocalBinder extends Binder {
        public LocalBinder() {
        }

        public OtherAppsService getService() {
            return OtherAppsService.this;
        }
    }

    private void changeThreadState(String str, ThreadState threadState) {
        switch (threadState) {
            case ENDED:
                this.map_threads.put(str, ThreadState.ENDED);
                endedProcess(str);
                break;
            case TIME_EXPIRED:
                this.map_threads.put(str, ThreadState.TIME_EXPIRED);
                timeExpiredProcess(str);
                break;
            case DONE_EXTEND:
                this.map_threads.put(str, ThreadState.DONE_EXTEND);
                doneExtendProcess(str);
                break;
        }
        startThreading(this.map_index);
    }

    private void deleteFirstLine() {
        String str = "";
        try {
            File file = new File("/data/data/it.kynetics.imwatch.imagent/files/killedApps.log");
            if (file != null) {
                BufferedReader bufferedReader = new BufferedReader(new FileReader(file), 8192);
                bufferedReader.readLine();
                while (true) {
                    String readLine = bufferedReader.readLine();
                    if (readLine == null) {
                        break;
                    }
                    str = (str + readLine) + "\n";
                }
                bufferedReader.close();
            }
            file.delete();
            if (!file.exists()) {
                try {
                    file.createNewFile();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            FileOutputStream fileOutputStream = null;
            try {
                fileOutputStream = new FileOutputStream(file);
            } catch (FileNotFoundException e2) {
                e2.printStackTrace();
            }
            try {
                fileOutputStream.write(str.getBytes());
                fileOutputStream.flush();
                fileOutputStream.close();
            } catch (Exception e3) {
                e3.printStackTrace();
            }
        } catch (Exception e4) {
            e4.printStackTrace();
        }
    }

    private void doAction(Intent intent, int i) {
        Bundle extras = intent.getExtras();
        if (extras != null) {
            String str = "" + ((Object) extras.getCharSequence(BUNDLE_PROCESS));
            switch (extras.getInt(BUNDLE_FILTER, 0)) {
                case 1:
                    if (!this.mThreadDescriptor.getProcessName().equals(str)) {
                        Log.w(TAG, "Process [" + str + "] has tried to make a fake request");
                        if (!isInForeground(str)) {
                            killProcess(str, false);
                            break;
                        } else {
                            killProcess(str, true);
                            break;
                        }
                    } else {
                        if (DEBUG) {
                            Log.i(TAG, "Process [" + str + "] has ended update");
                        }
                        changeThreadState(str, ThreadState.ENDED);
                        break;
                    }
                case 2:
                    if (DEBUG) {
                        Log.i(TAG, "Timeout expired for [" + str + "]");
                    }
                    changeThreadState(str, ThreadState.TIME_EXPIRED);
                    break;
                case 3:
                    if (!this.mThreadDescriptor.getProcessName().equals(str)) {
                        Log.w(TAG, "Process [" + str + "] has tried to make a fake request");
                        if (!isInForeground(str)) {
                            killProcess(str, false);
                            break;
                        } else {
                            killProcess(str, true);
                            break;
                        }
                    } else {
                        if (DEBUG) {
                            Log.i(TAG, "Requested update from [" + str + "]");
                        }
                        this.map_bundle.put(str, extras.getBundle(ImAgentConstants.BUNDLE_DONE_EXTEND_KEY));
                        changeThreadState(str, ThreadState.DONE_EXTEND);
                        break;
                    }
            }
        }
    }

    private void doneExtendProcess(String str) {
        currentThread.interrupt();
        if (isStillUsingNetwork(str)) {
            if (!isInForeground(str)) {
                Log.i(TAG, "Process [" + str + "] is still using network. I'll force kill it!");
                killProcess(str, false);
            } else {
                if (DEBUG) {
                    Log.i(TAG, "Process [" + str + "] is in foreground, using network. Check it later");
                }
                this.map_threads.put(str, ThreadState.FOREGROUND);
            }
        }
    }

    private void endedProcess(String str) {
        currentThread.interrupt();
        if (isStillUsingNetwork(str)) {
            if (!isInForeground(str)) {
                Log.i(TAG, "Process [" + str + "] is still using network. I'll force kill it!");
                killProcess(str, false);
            } else {
                if (DEBUG) {
                    Log.i(TAG, "Process [" + str + "] is in foreground, using network. Check it later");
                }
                this.map_threads.put(str, ThreadState.FOREGROUND);
            }
        }
    }

    private boolean isInForeground(ActivityManager.RunningAppProcessInfo runningAppProcessInfo) {
        return runningAppProcessInfo.importance == 100;
    }

    private boolean isInForeground(String str) {
        for (ActivityManager.RunningAppProcessInfo runningAppProcessInfo : ((ActivityManager) getSystemService("activity")).getRunningAppProcesses()) {
            if (runningAppProcessInfo.processName.equals(str)) {
                return isInForeground(runningAppProcessInfo);
            }
        }
        return false;
    }

    private boolean isStillUsingNetwork(String str) {
        return new NetworkStats(str, this).valuesIncreased();
    }

    private void killProcess(String str, boolean z) {
        ActivityManager activityManager = (ActivityManager) getSystemService("activity");
        for (ActivityManager.RunningAppProcessInfo runningAppProcessInfo : activityManager.getRunningAppProcesses()) {
            if (runningAppProcessInfo.processName.equals(str)) {
                if (!z) {
                    if (!runningAppProcessInfo.pkgList[0].equals(runningAppProcessInfo.processName) && Configuration.LOG_ENABLED) {
                        Log.w(TAG, "[" + runningAppProcessInfo.processName + "] belongs to [" + runningAppProcessInfo.pkgList[0] + "]");
                    }
                    activityManager.restartPackage(runningAppProcessInfo.pkgList[0]);
                    Log.e(TAG, "Killed process [" + runningAppProcessInfo.pkgList[0] + "]");
                    appendLog(str);
                }
                this.map_threads.put(str, ThreadState.KILLED);
            }
        }
    }

    private int lineNumbersFile() {
        int i = 0;
        try {
            LineNumberReader lineNumberReader = new LineNumberReader(new FileReader(new File("/data/data/it.kynetics.imwatch.imagent/files/killedApps.log")), 8192);
            try {
                lineNumberReader.skip(Long.MAX_VALUE);
                i = lineNumberReader.getLineNumber();
                lineNumberReader.close();
            } catch (FileNotFoundException e) {
                e = e;
                e.printStackTrace();
                return i;
            } catch (IOException e2) {
                e = e2;
                e.printStackTrace();
                return i;
            }
        } catch (FileNotFoundException e3) {
            e = e3;
        } catch (IOException e4) {
            e = e4;
        }
        return i;
    }

    private boolean otherProcessToManage() {
        return this.map_index < this.broadcastReceivers.size();
    }

    private void recheckForegroundProcesses(String str) {
        if (isInForeground(str)) {
            if (DEBUG) {
                Log.e(TAG, "Process [" + str + "] is again in foreground");
            }
            killProcess(str, true);
        } else {
            if (DEBUG) {
                Log.d(TAG, "Process [" + str + "] is no more in foreground");
            }
            killProcess(str, true);
        }
        this.map_index++;
        startThreading(this.map_index);
    }

    private ArrayList<String> returnBroadcastReceivers() {
        List<ResolveInfo> queryBroadcastReceivers = getPackageManager().queryBroadcastReceivers(new Intent("it.imwatch.imcloud.UPDATE"), 0);
        ArrayList<String> arrayList = new ArrayList<>();
        for (ResolveInfo resolveInfo : queryBroadcastReceivers) {
            String str = resolveInfo.activityInfo.processName;
            if (str.startsWith("it.imwatch") || str.startsWith("it.kynetics.imwatch")) {
                Intent intent = new Intent();
                intent.setPackage(str);
                intent.setAction("it.imwatch.imcloud.UPDATE");
                sendBroadcast(intent);
            } else {
                arrayList.add("" + resolveInfo.activityInfo.processName);
                this.map_threads.put(str, ThreadState.UPDATING);
            }
        }
        return arrayList;
    }

    private void serviceEnded() {
        Intent intent = new Intent("android.intent.action.SYNC_STATE_CHANGED");
        intent.putExtra("active", false);
        if (DEBUG) {
            Log.d(TAG, "imAgent has ended. Notifying IWS..");
        }
        sendBroadcast(intent);
        mImAgentService.releaseWakeLock();
        onDestroy();
    }

    private void startThreading(int i) {
        if (!otherProcessToManage()) {
            if (actual_state == State.FOREGROUND_CHECK) {
                if (Configuration.LOG_ENABLED) {
                    Log.i(TAG, "Manage " + actual_state.toString() + " processes done!");
                }
                serviceEnded();
            } else {
                if (Configuration.LOG_ENABLED) {
                    Log.i(TAG, "Manage " + actual_state.toString() + " cycle done");
                }
                actual_state = actual_state.next();
                this.map_index = 0;
                startThreading(this.map_index);
                return;
            }
        }
        String str = this.broadcastReceivers.get(i);
        Intent intent = new Intent();
        switch (actual_state) {
            case UPDATING_CONF:
                TimeoutThread timeoutThread = new TimeoutThread(str, 10000);
                this.mThreadDescriptor = new ThreadDescriptor(str, ThreadState.UPDATING);
                intent.setPackage(str);
                intent.setAction("it.imwatch.imcloud.UPDATE");
                intent.putExtra(ImAgentConstants.JSON_DATA_KEY, this.thirdPartsApps.get(str));
                if (DEBUG) {
                    Log.d(TAG, "ACTION: Updating [" + str + "]");
                }
                sendBroadcast(intent);
                timeoutThread.start();
                currentThread = timeoutThread;
                this.map_index++;
                break;
            case UPDATING_EXTENDED:
                TimeoutThread timeoutThread2 = new TimeoutThread(str, 10000);
                if (this.map_threads.get(str) != ThreadState.DONE_EXTEND) {
                    this.map_index++;
                    if (!otherProcessToManage()) {
                        if (DEBUG) {
                            Log.i(TAG, "Manage " + actual_state.toString() + " processes done!");
                        }
                        actual_state = actual_state.next();
                        this.map_index = 0;
                        startThreading(this.map_index);
                        break;
                    } else {
                        startThreading(this.map_index);
                        break;
                    }
                } else {
                    this.mThreadDescriptor = new ThreadDescriptor(str, ThreadState.DONE_EXTEND);
                    intent.setPackage(str);
                    intent.setAction(ImAgentConstants.ACTION_UPDATE_EXTEND);
                    intent.putExtra(ImAgentConstants.BUNDLE_DONE_EXTEND_KEY, this.map_bundle.get(str));
                    sendBroadcast(intent);
                    timeoutThread2.start();
                    currentThread = timeoutThread2;
                    this.map_index++;
                    break;
                }
            case FOREGROUND_CHECK:
                if (this.map_threads.get(str) != ThreadState.FOREGROUND) {
                    this.map_index++;
                    if (!otherProcessToManage()) {
                        if (DEBUG) {
                            Log.i(TAG, "Manage processes done!");
                        }
                        serviceEnded();
                        break;
                    } else {
                        startThreading(this.map_index);
                        break;
                    }
                } else {
                    recheckForegroundProcesses(str);
                    break;
                }
        }
    }

    private void timeExpiredProcess(String str) {
        if (!isInForeground(str)) {
            killProcess(str, false);
            return;
        }
        if (DEBUG) {
            Log.i(TAG, "TIMEOUT_EXPIRED: Process [" + str + "] is in foreground. Check it later");
        }
        this.map_threads.put(str, ThreadState.FOREGROUND);
    }

    public void alert_user(String str) {
        Intent intent = new Intent(this, (Class<?>) AlertDialogAct.class);
        intent.putExtra("process_name", str);
        intent.addFlags(268435456);
        startActivity(intent);
    }

    public void appendLog(String str) {
        File file = new File("/data/data/it.kynetics.imwatch.imagent/files/killedApps.log");
        if (!file.exists()) {
            try {
                new File(LOG_PATH).mkdirs();
                file.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        if (lineNumbersFile() >= NUMBER_PROCESS_LOG) {
            deleteFirstLine();
        }
        String format = new SimpleDateFormat("dd/MM/yyyy HH.mm.ss").format(Long.valueOf(new Date().getTime()));
        FileOutputStream fileOutputStream = null;
        try {
            fileOutputStream = new FileOutputStream(file, true);
        } catch (FileNotFoundException e2) {
        }
        try {
            fileOutputStream.write((str + "_" + format).getBytes());
            fileOutputStream.write("\n".getBytes());
            fileOutputStream.flush();
            fileOutputStream.close();
        } catch (Exception e3) {
            e3.printStackTrace();
        }
    }

    public void init(ImAgentService imAgentService, Map<String, String> map) {
        mImAgentService = imAgentService;
        this.thirdPartsApps = map;
        context = getApplicationContext();
        this.map_threads = new HashMap<>();
        this.map_bundle = new HashMap<>();
        this.map_index = 0;
        this.broadcastReceivers = new ArrayList<>();
        actual_state = State.UPDATING_CONF;
        this.broadcastReceivers = returnBroadcastReceivers();
        if (this.broadcastReceivers.size() != 0) {
            startThreading(this.map_index);
            return;
        }
        if (DEBUG) {
            Log.d(TAG, "No apps need to update. Finishing...");
        }
        serviceEnded();
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return this.mBinder;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
    }

    @Override // android.app.Service
    public void onDestroy() {
        super.onDestroy();
        if (Configuration.LOG_ENABLED) {
            Log.i(TAG, "Service destroying");
        }
    }

    @Override // android.app.Service
    public void onStart(Intent intent, int i) {
        super.onCreate();
        doAction(intent, i);
    }
}
