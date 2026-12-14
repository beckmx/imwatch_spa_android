package it.imwatch.sport.training;

/* loaded from: classes.dex */
public class Chronometer {
    private long startTime = 0;
    private long pauseTime = 0;
    private boolean running = false;

    public void start() {
        this.startTime += System.currentTimeMillis() - this.pauseTime;
        this.startTime -= this.startTime % 1000;
        this.running = true;
    }

    public void reset() {
        this.pauseTime = 0L;
        this.startTime = 0L;
        this.running = false;
    }

    public void pause() {
        if (this.running) {
            this.pauseTime = System.currentTimeMillis();
            this.pauseTime -= this.pauseTime % 1000;
            this.running = false;
        }
    }

    public long getTime() {
        if (this.startTime == 0) {
            return 0L;
        }
        if (this.running) {
            long elapsed = System.currentTimeMillis() - this.startTime;
            return elapsed;
        }
        long elapsed2 = this.pauseTime - this.startTime;
        return elapsed2;
    }

    public boolean isRunning() {
        return this.running;
    }
}
