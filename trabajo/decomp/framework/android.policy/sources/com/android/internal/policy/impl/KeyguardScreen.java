package com.android.internal.policy.impl;

/* loaded from: classes.dex */
public interface KeyguardScreen {
    void cleanUp();

    boolean needsInput();

    void onPause();

    void onResume();
}
