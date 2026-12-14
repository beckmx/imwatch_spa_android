package it.kynetics.imwatch.imagent.otherapps;

/* loaded from: classes.dex */
public class ThreadDescriptor {
    private String mProcessName;
    private ThreadState mState;

    public ThreadDescriptor(String str, ThreadState threadState) {
        this.mProcessName = str;
        this.mState = threadState;
    }

    public String getProcessName() {
        return this.mProcessName;
    }

    public ThreadState returnState() {
        return this.mState;
    }

    public void setProcessName(String str) {
        this.mProcessName = str;
    }

    public void setThreadState(ThreadState threadState) {
        this.mState = threadState;
    }
}
