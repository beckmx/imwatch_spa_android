package com.android.server;

import android.os.Process;
import android.os.SystemClock;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

/* loaded from: classes.dex */
public class ProcessStats {
    private static final boolean DEBUG = false;
    static final int PROCESS_STAT_MAJOR_FAULTS = 1;
    static final int PROCESS_STAT_MINOR_FAULTS = 0;
    static final int PROCESS_STAT_STIME = 3;
    static final int PROCESS_STAT_UTIME = 2;
    private static final String TAG = "ProcessStats";
    private static final boolean localLOGV = false;
    private long mBaseIdleTime;
    private long mBaseIoWaitTime;
    private long mBaseIrqTime;
    private long mBaseSoftIrqTime;
    private long mBaseSystemTime;
    private long mBaseUserTime;
    private int[] mCurPids;
    private int[] mCurThreadPids;
    private long mCurrentSampleTime;
    private final boolean mIncludeThreads;
    private long mLastSampleTime;
    private int mRelIdleTime;
    private int mRelIoWaitTime;
    private int mRelIrqTime;
    private int mRelSoftIrqTime;
    private int mRelSystemTime;
    private int mRelUserTime;
    private boolean mWorkingProcsSorted;
    private static final int[] PROCESS_STATS_FORMAT = {32, 32, 32, 32, 32, 32, 32, 32, 32, 8224, 32, 8224, 32, 8224, 8224};
    private static final int[] PROCESS_FULL_STATS_FORMAT = {32, 4640, 32, 32, 32, 32, 32, 32, 32, 32, 32, 32, 32, 8224, 8224};
    private static final int[] SYSTEM_CPU_FORMAT = {288, 8224, 8224, 8224, 8224, 8224, 8224, 8224};
    private static final int[] LOAD_AVERAGE_FORMAT = {16416, 16416, 16416};
    private static final Comparator<Stats> sLoadComparator = new Comparator<Stats>() { // from class: com.android.server.ProcessStats.1
        @Override // java.util.Comparator
        public final int compare(Stats sta, Stats stb) {
            int ta = sta.rel_utime + sta.rel_stime;
            int tb = stb.rel_utime + stb.rel_stime;
            if (ta != tb) {
                return ta > tb ? -1 : 1;
            }
            if (sta.added != stb.added) {
                return sta.added ? -1 : 1;
            }
            if (sta.removed != stb.removed) {
                return sta.added ? -1 : 1;
            }
            return 0;
        }
    };
    private final long[] mProcessStatsData = new long[4];
    private final long[] mSinglePidStatsData = new long[4];
    private final String[] mProcessFullStatsStringData = new String[3];
    private final long[] mProcessFullStatsData = new long[3];
    private final long[] mSystemCpuData = new long[7];
    private final float[] mLoadAverageData = new float[3];
    private float mLoad1 = 0.0f;
    private float mLoad5 = 0.0f;
    private float mLoad15 = 0.0f;
    private final ArrayList<Stats> mProcStats = new ArrayList<>();
    private final ArrayList<Stats> mWorkingProcs = new ArrayList<>();
    private boolean mFirst = true;
    private byte[] mBuffer = new byte[256];

    public static class Stats {
        public boolean active;
        public boolean added;
        public String baseName;
        public long base_majfaults;
        public long base_minfaults;
        public long base_stime;
        public long base_utime;
        final String cmdlineFile;
        public String name;
        int nameWidth;
        public final int pid;
        public int rel_majfaults;
        public int rel_minfaults;
        public int rel_stime;
        public int rel_utime;
        public boolean removed;
        final String statFile;
        final ArrayList<Stats> threadStats;
        final String threadsDir;
        final ArrayList<Stats> workingThreads;

        Stats(int _pid, int parentPid, boolean includeThreads) {
            this.pid = _pid;
            if (parentPid < 0) {
                File procDir = new File("/proc", Integer.toString(this.pid));
                this.statFile = new File(procDir, "stat").toString();
                this.cmdlineFile = new File(procDir, "cmdline").toString();
                this.threadsDir = new File(procDir, "task").toString();
                if (includeThreads) {
                    this.threadStats = new ArrayList<>();
                    this.workingThreads = new ArrayList<>();
                    return;
                } else {
                    this.threadStats = null;
                    this.workingThreads = null;
                    return;
                }
            }
            File taskDir = new File(new File(new File("/proc", Integer.toString(parentPid)), "task"), Integer.toString(this.pid));
            this.statFile = new File(taskDir, "stat").toString();
            this.cmdlineFile = null;
            this.threadsDir = null;
            this.threadStats = null;
            this.workingThreads = null;
        }
    }

    public ProcessStats(boolean includeThreads) {
        this.mIncludeThreads = includeThreads;
    }

    public void onLoadChanged(float load1, float load5, float load15) {
    }

    public int onMeasureProcessName(String name) {
        return 0;
    }

    public void init() {
        this.mFirst = true;
        update();
    }

    public void update() {
        this.mLastSampleTime = this.mCurrentSampleTime;
        this.mCurrentSampleTime = SystemClock.uptimeMillis();
        float[] loadAverages = this.mLoadAverageData;
        if (Process.readProcFile("/proc/loadavg", LOAD_AVERAGE_FORMAT, null, null, loadAverages)) {
            float load1 = loadAverages[0];
            float load5 = loadAverages[1];
            float load15 = loadAverages[2];
            if (load1 != this.mLoad1 || load5 != this.mLoad5 || load15 != this.mLoad15) {
                this.mLoad1 = load1;
                this.mLoad5 = load5;
                this.mLoad15 = load15;
                onLoadChanged(load1, load5, load15);
            }
        }
        this.mCurPids = collectStats("/proc", -1, this.mFirst, this.mCurPids, this.mProcStats, this.mWorkingProcs);
        this.mFirst = DEBUG;
        long[] sysCpu = this.mSystemCpuData;
        if (Process.readProcFile("/proc/stat", SYSTEM_CPU_FORMAT, null, sysCpu, null)) {
            long usertime = sysCpu[0] + sysCpu[1];
            long systemtime = sysCpu[2];
            long idletime = sysCpu[3];
            long iowaittime = sysCpu[4];
            long irqtime = sysCpu[5];
            long softirqtime = sysCpu[6];
            this.mRelUserTime = (int) (usertime - this.mBaseUserTime);
            this.mRelSystemTime = (int) (systemtime - this.mBaseSystemTime);
            this.mRelIoWaitTime = (int) (iowaittime - this.mBaseIoWaitTime);
            this.mRelIrqTime = (int) (irqtime - this.mBaseIrqTime);
            this.mRelSoftIrqTime = (int) (softirqtime - this.mBaseSoftIrqTime);
            this.mRelIdleTime = (int) (idletime - this.mBaseIdleTime);
            this.mBaseUserTime = usertime;
            this.mBaseSystemTime = systemtime;
            this.mBaseIoWaitTime = iowaittime;
            this.mBaseIrqTime = irqtime;
            this.mBaseSoftIrqTime = softirqtime;
            this.mBaseIdleTime = idletime;
        }
        this.mWorkingProcsSorted = DEBUG;
        this.mFirst = DEBUG;
    }

    private int[] collectStats(String statsFile, int parentPid, boolean first, int[] curPids, ArrayList<Stats> allProcs, ArrayList<Stats> workingProcs) {
        workingProcs.clear();
        int[] pids = Process.getPids(statsFile, curPids);
        int NP = pids == null ? 0 : pids.length;
        int NS = allProcs.size();
        int curStatsIndex = 0;
        int i = 0;
        while (i < NP) {
            int pid = pids[i];
            if (pid < 0) {
                break;
            }
            Stats st = curStatsIndex < NS ? allProcs.get(curStatsIndex) : null;
            if (st != null && st.pid == pid) {
                st.added = DEBUG;
                curStatsIndex++;
                long[] procStats = this.mProcessStatsData;
                if (Process.readProcFile(st.statFile.toString(), PROCESS_STATS_FORMAT, null, procStats, null)) {
                    long minfaults = procStats[0];
                    long majfaults = procStats[1];
                    long utime = procStats[2];
                    long stime = procStats[3];
                    if (utime == st.base_utime && stime == st.base_stime) {
                        st.rel_utime = 0;
                        st.rel_stime = 0;
                        st.rel_minfaults = 0;
                        st.rel_majfaults = 0;
                        if (st.active) {
                            st.active = DEBUG;
                        }
                    } else {
                        if (!st.active) {
                            st.active = true;
                        }
                        if (parentPid < 0) {
                            getName(st, st.cmdlineFile);
                            if (st.threadStats != null) {
                                this.mCurThreadPids = collectStats(st.threadsDir, pid, DEBUG, this.mCurThreadPids, st.threadStats, st.workingThreads);
                            }
                        }
                        st.rel_utime = (int) (utime - st.base_utime);
                        st.rel_stime = (int) (stime - st.base_stime);
                        st.base_utime = utime;
                        st.base_stime = stime;
                        st.rel_minfaults = (int) (minfaults - st.base_minfaults);
                        st.rel_majfaults = (int) (majfaults - st.base_majfaults);
                        st.base_minfaults = minfaults;
                        st.base_majfaults = majfaults;
                        workingProcs.add(st);
                    }
                }
            } else if (st == null || st.pid > pid) {
                Stats st2 = new Stats(pid, parentPid, this.mIncludeThreads);
                allProcs.add(curStatsIndex, st2);
                curStatsIndex++;
                NS++;
                String[] procStatsString = this.mProcessFullStatsStringData;
                if (Process.readProcFile(st2.statFile.toString(), PROCESS_FULL_STATS_FORMAT, procStatsString, this.mProcessFullStatsData, null)) {
                    st2.baseName = parentPid < 0 ? procStatsString[0] : Integer.toString(pid);
                    st2.base_utime = 0L;
                    st2.base_stime = 0L;
                    st2.base_majfaults = 0L;
                    st2.base_minfaults = 0L;
                } else {
                    st2.baseName = "<unknown>";
                    st2.base_stime = 0L;
                    st2.base_utime = 0L;
                    st2.base_majfaults = 0L;
                    st2.base_minfaults = 0L;
                }
                if (parentPid < 0) {
                    getName(st2, st2.cmdlineFile);
                } else {
                    st2.name = st2.baseName;
                    st2.nameWidth = onMeasureProcessName(st2.name);
                    if (st2.threadStats != null) {
                        this.mCurThreadPids = collectStats(st2.threadsDir, pid, true, this.mCurThreadPids, st2.threadStats, st2.workingThreads);
                    }
                }
                st2.rel_utime = 0;
                st2.rel_stime = 0;
                st2.rel_minfaults = 0;
                st2.rel_majfaults = 0;
                st2.added = true;
                if (!first) {
                    workingProcs.add(st2);
                }
            } else {
                st.rel_utime = 0;
                st.rel_stime = 0;
                st.rel_minfaults = 0;
                st.rel_majfaults = 0;
                st.removed = true;
                workingProcs.add(st);
                allProcs.remove(curStatsIndex);
                NS--;
                i--;
            }
            i++;
        }
        while (curStatsIndex < NS) {
            Stats st3 = allProcs.get(curStatsIndex);
            st3.rel_utime = 0;
            st3.rel_stime = 0;
            st3.rel_minfaults = 0;
            st3.rel_majfaults = 0;
            st3.removed = true;
            workingProcs.add(st3);
            allProcs.remove(curStatsIndex);
            NS--;
        }
        return pids;
    }

    public long getCpuTimeForPid(int pid) {
        String statFile = "/proc/" + pid + "/stat";
        long[] statsData = this.mSinglePidStatsData;
        if (!Process.readProcFile(statFile, PROCESS_STATS_FORMAT, null, statsData, null)) {
            return 0L;
        }
        long time = statsData[2] + statsData[3];
        return time;
    }

    public final int getLastUserTime() {
        return this.mRelUserTime;
    }

    public final int getLastSystemTime() {
        return this.mRelSystemTime;
    }

    public final int getLastIoWaitTime() {
        return this.mRelIoWaitTime;
    }

    public final int getLastIrqTime() {
        return this.mRelIrqTime;
    }

    public final int getLastSoftIrqTime() {
        return this.mRelSoftIrqTime;
    }

    public final int getLastIdleTime() {
        return this.mRelIdleTime;
    }

    public final float getTotalCpuPercent() {
        return (((this.mRelUserTime + this.mRelSystemTime) + this.mRelIrqTime) * 100.0f) / (((this.mRelUserTime + this.mRelSystemTime) + this.mRelIrqTime) + this.mRelIdleTime);
    }

    public final int countWorkingStats() {
        if (!this.mWorkingProcsSorted) {
            Collections.sort(this.mWorkingProcs, sLoadComparator);
            this.mWorkingProcsSorted = true;
        }
        return this.mWorkingProcs.size();
    }

    public final Stats getWorkingStats(int index) {
        return this.mWorkingProcs.get(index);
    }

    public final String printCurrentState() {
        String str;
        String str2;
        if (!this.mWorkingProcsSorted) {
            Collections.sort(this.mWorkingProcs, sLoadComparator);
            this.mWorkingProcsSorted = true;
        }
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.print("Load: ");
        pw.print(this.mLoad1);
        pw.print(" / ");
        pw.print(this.mLoad5);
        pw.print(" / ");
        pw.println(this.mLoad15);
        long now = SystemClock.uptimeMillis();
        pw.print("CPU usage from ");
        pw.print(now - this.mLastSampleTime);
        pw.print("ms to ");
        pw.print(now - this.mCurrentSampleTime);
        pw.println("ms ago:");
        int totalTime = this.mRelUserTime + this.mRelSystemTime + this.mRelIoWaitTime + this.mRelIrqTime + this.mRelSoftIrqTime + this.mRelIdleTime;
        int N = this.mWorkingProcs.size();
        for (int i = 0; i < N; i++) {
            Stats st = this.mWorkingProcs.get(i);
            if (st.added) {
                str = " +";
            } else {
                str = st.removed ? " -" : "  ";
            }
            printProcessCPU(pw, str, st.name, totalTime, st.rel_utime, st.rel_stime, 0, 0, 0, st.rel_minfaults, st.rel_majfaults);
            if (!st.removed && st.workingThreads != null) {
                int M = st.workingThreads.size();
                for (int j = 0; j < M; j++) {
                    Stats tst = st.workingThreads.get(j);
                    if (tst.added) {
                        str2 = "   +";
                    } else {
                        str2 = tst.removed ? "   -" : "    ";
                    }
                    printProcessCPU(pw, str2, tst.name, totalTime, tst.rel_utime, tst.rel_stime, 0, 0, 0, 0, 0);
                }
            }
        }
        printProcessCPU(pw, "", "TOTAL", totalTime, this.mRelUserTime, this.mRelSystemTime, this.mRelIoWaitTime, this.mRelIrqTime, this.mRelSoftIrqTime, 0, 0);
        return sw.toString();
    }

    private void printProcessCPU(PrintWriter pw, String prefix, String label, int totalTime, int user, int system, int iowait, int irq, int softIrq, int minFaults, int majFaults) {
        pw.print(prefix);
        pw.print(label);
        pw.print(": ");
        if (totalTime == 0) {
            totalTime = 1;
        }
        pw.print((((((user + system) + iowait) + irq) + softIrq) * 100) / totalTime);
        pw.print("% = ");
        pw.print((user * 100) / totalTime);
        pw.print("% user + ");
        pw.print((system * 100) / totalTime);
        pw.print("% kernel");
        if (iowait > 0) {
            pw.print(" + ");
            pw.print((iowait * 100) / totalTime);
            pw.print("% iowait");
        }
        if (irq > 0) {
            pw.print(" + ");
            pw.print((irq * 100) / totalTime);
            pw.print("% irq");
        }
        if (softIrq > 0) {
            pw.print(" + ");
            pw.print((softIrq * 100) / totalTime);
            pw.print("% softirq");
        }
        if (minFaults > 0 || majFaults > 0) {
            pw.print(" / faults:");
            if (minFaults > 0) {
                pw.print(" ");
                pw.print(minFaults);
                pw.print(" minor");
            }
            if (majFaults > 0) {
                pw.print(" ");
                pw.print(majFaults);
                pw.print(" major");
            }
        }
        pw.println();
    }

    private String readFile(String file, char endChar) {
        try {
            FileInputStream is = new FileInputStream(file);
            int len = is.read(this.mBuffer);
            is.close();
            if (len > 0) {
                int i = 0;
                while (i < len && this.mBuffer[i] != endChar) {
                    i++;
                }
                return new String(this.mBuffer, 0, 0, i);
            }
        } catch (FileNotFoundException e) {
        } catch (IOException e2) {
        }
        return null;
    }

    private void getName(Stats st, String cmdlineFile) {
        String cmdName;
        int i;
        String newName = st.baseName;
        if ((st.baseName == null || st.baseName.equals("app_process")) && (cmdName = readFile(cmdlineFile, (char) 0)) != null && cmdName.length() > 1 && (i = (newName = cmdName).lastIndexOf("/")) > 0 && i < newName.length() - 1) {
            newName = newName.substring(i + 1);
        }
        if (st.name == null || !newName.equals(st.name)) {
            st.name = newName;
            st.nameWidth = onMeasureProcessName(st.name);
        }
    }
}
