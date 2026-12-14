package com.android.internal.policy.impl;

/* loaded from: classes.dex */
public interface KeyguardScreenCallback extends KeyguardViewCallback {
    boolean doesFallbackUnlockScreenExist();

    void goToLockScreen();

    void goToUnlockScreen();

    boolean isSecure();

    boolean isVerifyUnlockOnly();

    void recreateMe();

    void reportFailedPatternAttempt();

    void takeEmergencyCallAction();
}
