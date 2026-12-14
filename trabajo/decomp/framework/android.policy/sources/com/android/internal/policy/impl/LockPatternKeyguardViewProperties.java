package com.android.internal.policy.impl;

import android.content.Context;
import com.android.internal.telephony.IccCard;
import com.android.internal.widget.LockPatternUtils;

/* loaded from: classes.dex */
public class LockPatternKeyguardViewProperties implements KeyguardViewProperties {
    private final LockPatternUtils mLockPatternUtils;
    private final KeyguardUpdateMonitor mUpdateMonitor;

    public LockPatternKeyguardViewProperties(LockPatternUtils lockPatternUtils, KeyguardUpdateMonitor updateMonitor) {
        this.mLockPatternUtils = lockPatternUtils;
        this.mUpdateMonitor = updateMonitor;
    }

    @Override // com.android.internal.policy.impl.KeyguardViewProperties
    public KeyguardViewBase createKeyguardView(Context context, KeyguardUpdateMonitor updateMonitor, KeyguardWindowController controller) {
        return new LockPatternKeyguardView(context, updateMonitor, this.mLockPatternUtils, controller);
    }

    @Override // com.android.internal.policy.impl.KeyguardViewProperties
    public boolean isSecure() {
        return isLockPatternSecure() || isSimPinSecure();
    }

    private boolean isLockPatternSecure() {
        return this.mLockPatternUtils.isLockPatternEnabled() && this.mLockPatternUtils.savedPatternExists();
    }

    private boolean isSimPinSecure() {
        IccCard.State simState = this.mUpdateMonitor.getSimState();
        return simState == IccCard.State.PIN_REQUIRED || simState == IccCard.State.PUK_REQUIRED || simState == IccCard.State.ABSENT;
    }
}
