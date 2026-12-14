package com.android.internal.policy.impl;

import android.R;
import android.accounts.AccountsServiceConstants;
import android.accounts.IAccountsService;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.SystemProperties;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import com.android.internal.telephony.IccCard;
import com.android.internal.widget.LockPatternUtils;

/* loaded from: classes.dex */
public class LockPatternKeyguardView extends KeyguardViewBase {
    static final String ACTION_EMERGENCY_DIAL = "com.android.phone.EmergencyDialer.DIAL";
    private static final boolean DEBUG = false;
    private static final String TAG = "LockPatternKeyguardView";
    private boolean mHasAccount;
    private boolean mIsVerifyUnlockOnly;
    KeyguardScreenCallback mKeyguardScreenCallback;
    private final LockPatternUtils mLockPatternUtils;
    private View mLockScreen;
    private Mode mMode;
    private boolean mRequiresSim;
    private boolean mScreenOn;
    private ServiceConnection mServiceConnection;
    private View mUnlockScreen;
    private UnlockMode mUnlockScreenMode;
    private final KeyguardUpdateMonitor mUpdateMonitor;
    private final KeyguardWindowController mWindowController;

    enum Mode {
        LockScreen,
        UnlockScreen
    }

    enum UnlockMode {
        Pattern,
        SimPin,
        Account
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean stuckOnLockScreenBecauseSimMissing() {
        if (this.mRequiresSim && !this.mUpdateMonitor.isDeviceProvisioned() && this.mUpdateMonitor.getSimState() == IccCard.State.ABSENT) {
            return true;
        }
        return DEBUG;
    }

    public LockPatternKeyguardView(Context context, KeyguardUpdateMonitor updateMonitor, LockPatternUtils lockPatternUtils, KeyguardWindowController controller) {
        super(context);
        this.mScreenOn = DEBUG;
        this.mHasAccount = DEBUG;
        this.mMode = Mode.LockScreen;
        this.mIsVerifyUnlockOnly = DEBUG;
        asyncCheckForAccount();
        this.mRequiresSim = TextUtils.isEmpty(SystemProperties.get("keyguard.no_require_sim"));
        this.mUpdateMonitor = updateMonitor;
        this.mLockPatternUtils = lockPatternUtils;
        this.mWindowController = controller;
        this.mMode = getInitialMode();
        this.mKeyguardScreenCallback = new KeyguardScreenCallback() { // from class: com.android.internal.policy.impl.LockPatternKeyguardView.1
            @Override // com.android.internal.policy.impl.KeyguardScreenCallback
            public void goToLockScreen() {
                if (LockPatternKeyguardView.this.mIsVerifyUnlockOnly) {
                    LockPatternKeyguardView.this.mIsVerifyUnlockOnly = LockPatternKeyguardView.DEBUG;
                    LockPatternKeyguardView.this.getCallback().keyguardDone(LockPatternKeyguardView.DEBUG);
                } else {
                    LockPatternKeyguardView.this.updateScreen(Mode.LockScreen);
                }
            }

            @Override // com.android.internal.policy.impl.KeyguardScreenCallback
            public void goToUnlockScreen() {
                IccCard.State simState = LockPatternKeyguardView.this.mUpdateMonitor.getSimState();
                if (!LockPatternKeyguardView.this.stuckOnLockScreenBecauseSimMissing() && simState != IccCard.State.PUK_REQUIRED) {
                    if (isSecure()) {
                        LockPatternKeyguardView.this.updateScreen(Mode.UnlockScreen);
                    } else {
                        LockPatternKeyguardView.this.getCallback().keyguardDone(true);
                    }
                }
            }

            @Override // com.android.internal.policy.impl.KeyguardScreenCallback
            public boolean isSecure() {
                return LockPatternKeyguardView.this.isSecure();
            }

            @Override // com.android.internal.policy.impl.KeyguardScreenCallback
            public boolean isVerifyUnlockOnly() {
                return LockPatternKeyguardView.this.mIsVerifyUnlockOnly;
            }

            @Override // com.android.internal.policy.impl.KeyguardScreenCallback
            public void recreateMe() {
                LockPatternKeyguardView.this.recreateScreens();
            }

            @Override // com.android.internal.policy.impl.KeyguardScreenCallback
            public void takeEmergencyCallAction() {
                Intent intent = new Intent(LockPatternKeyguardView.ACTION_EMERGENCY_DIAL);
                intent.setFlags(276824064);
                LockPatternKeyguardView.this.getContext().startActivity(intent);
            }

            @Override // com.android.internal.policy.impl.KeyguardViewCallback
            public void pokeWakelock() {
                LockPatternKeyguardView.this.getCallback().pokeWakelock();
            }

            @Override // com.android.internal.policy.impl.KeyguardViewCallback
            public void pokeWakelock(int millis) {
                LockPatternKeyguardView.this.getCallback().pokeWakelock(millis);
            }

            @Override // com.android.internal.policy.impl.KeyguardViewCallback
            public void keyguardDone(boolean authenticated) {
                LockPatternKeyguardView.this.getCallback().keyguardDone(authenticated);
            }

            @Override // com.android.internal.policy.impl.KeyguardViewCallback
            public void keyguardDoneDrawing() {
            }

            @Override // com.android.internal.policy.impl.KeyguardScreenCallback
            public void reportFailedPatternAttempt() {
                LockPatternKeyguardView.this.mUpdateMonitor.reportFailedAttempt();
                int failedAttempts = LockPatternKeyguardView.this.mUpdateMonitor.getFailedAttempts();
                if (!LockPatternKeyguardView.this.mHasAccount || failedAttempts != 15) {
                    if (LockPatternKeyguardView.this.mHasAccount && failedAttempts >= 20) {
                        LockPatternKeyguardView.this.mLockPatternUtils.setPermanentlyLocked(true);
                        LockPatternKeyguardView.this.updateScreen(LockPatternKeyguardView.this.mMode);
                        return;
                    } else {
                        if (failedAttempts % 5 == 0) {
                            LockPatternKeyguardView.this.showTimeoutDialog();
                            return;
                        }
                        return;
                    }
                }
                LockPatternKeyguardView.this.showAlmostAtAccountLoginDialog();
            }

            @Override // com.android.internal.policy.impl.KeyguardScreenCallback
            public boolean doesFallbackUnlockScreenExist() {
                return LockPatternKeyguardView.this.mHasAccount;
            }
        };
        setFocusableInTouchMode(true);
        setDescendantFocusability(262144);
        BitmapDrawable drawable = (BitmapDrawable) context.getWallpaper();
        setBackgroundDrawable(new FastBitmapDrawable(drawable.getBitmap()));
        this.mLockScreen = createLockScreen();
        addView(this.mLockScreen);
        UnlockMode unlockMode = getUnlockMode();
        this.mUnlockScreen = createUnlockScreenFor(unlockMode);
        this.mUnlockScreenMode = unlockMode;
        addView(this.mUnlockScreen);
        updateScreen(this.mMode);
    }

    private void asyncCheckForAccount() {
        this.mServiceConnection = new ServiceConnection() { // from class: com.android.internal.policy.impl.LockPatternKeyguardView.2
            @Override // android.content.ServiceConnection
            public void onServiceConnected(ComponentName className, IBinder service) {
                try {
                    IAccountsService accountsService = IAccountsService.Stub.asInterface(service);
                    String[] accounts = accountsService.getAccounts();
                    LockPatternKeyguardView.this.mHasAccount = accounts.length > 0 ? true : LockPatternKeyguardView.DEBUG;
                } catch (RemoteException e) {
                    Log.e(LockPatternKeyguardView.TAG, "Gls died while attempting to get accounts: " + e);
                } finally {
                    LockPatternKeyguardView.this.getContext().unbindService(LockPatternKeyguardView.this.mServiceConnection);
                    LockPatternKeyguardView.this.mServiceConnection = null;
                }
            }

            @Override // android.content.ServiceConnection
            public void onServiceDisconnected(ComponentName className) {
            }
        };
        boolean status = getContext().bindService(AccountsServiceConstants.SERVICE_INTENT, this.mServiceConnection, 1);
        if (!status) {
            Log.e(TAG, "Failed to bind to GLS while checking for account");
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardViewBase
    public void reset() {
        this.mIsVerifyUnlockOnly = DEBUG;
        updateScreen(getInitialMode());
    }

    @Override // com.android.internal.policy.impl.KeyguardViewBase
    public void onScreenTurnedOff() {
        this.mScreenOn = DEBUG;
        if (this.mMode == Mode.LockScreen) {
            ((KeyguardScreen) this.mLockScreen).onPause();
        } else {
            ((KeyguardScreen) this.mUnlockScreen).onPause();
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardViewBase
    public void onScreenTurnedOn() {
        this.mScreenOn = true;
        if (this.mMode == Mode.LockScreen) {
            ((KeyguardScreen) this.mLockScreen).onResume();
        } else {
            ((KeyguardScreen) this.mUnlockScreen).onResume();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void recreateScreens() {
        if (this.mLockScreen.getVisibility() == 0) {
            ((KeyguardScreen) this.mLockScreen).onPause();
        }
        ((KeyguardScreen) this.mLockScreen).cleanUp();
        removeViewInLayout(this.mLockScreen);
        this.mLockScreen = createLockScreen();
        this.mLockScreen.setVisibility(4);
        addView(this.mLockScreen);
        if (this.mUnlockScreen.getVisibility() == 0) {
            ((KeyguardScreen) this.mUnlockScreen).onPause();
        }
        ((KeyguardScreen) this.mUnlockScreen).cleanUp();
        removeViewInLayout(this.mUnlockScreen);
        UnlockMode unlockMode = getUnlockMode();
        this.mUnlockScreen = createUnlockScreenFor(unlockMode);
        this.mUnlockScreen.setVisibility(4);
        this.mUnlockScreenMode = unlockMode;
        addView(this.mUnlockScreen);
        updateScreen(this.mMode);
    }

    @Override // com.android.internal.policy.impl.KeyguardViewBase
    public void wakeWhenReadyTq(int keyCode) {
        if (keyCode == 82 && isSecure() && this.mMode == Mode.LockScreen && this.mUpdateMonitor.getSimState() != IccCard.State.PUK_REQUIRED) {
            updateScreen(Mode.UnlockScreen);
            getCallback().pokeWakelock();
        } else {
            getCallback().pokeWakelock();
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardViewBase
    public void verifyUnlock() {
        if (!isSecure()) {
            getCallback().keyguardDone(true);
        } else if (this.mUnlockScreenMode != UnlockMode.Pattern) {
            getCallback().keyguardDone(DEBUG);
        } else {
            this.mIsVerifyUnlockOnly = true;
            updateScreen(Mode.UnlockScreen);
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardViewBase
    public void cleanUp() {
        ((KeyguardScreen) this.mLockScreen).onPause();
        ((KeyguardScreen) this.mLockScreen).cleanUp();
        ((KeyguardScreen) this.mUnlockScreen).onPause();
        ((KeyguardScreen) this.mUnlockScreen).cleanUp();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isSecure() {
        UnlockMode unlockMode = getUnlockMode();
        if (unlockMode == UnlockMode.Pattern) {
            return this.mLockPatternUtils.isLockPatternEnabled();
        }
        if (unlockMode == UnlockMode.SimPin) {
            if (this.mUpdateMonitor.getSimState() == IccCard.State.PIN_REQUIRED || this.mUpdateMonitor.getSimState() == IccCard.State.PUK_REQUIRED) {
                return true;
            }
            return DEBUG;
        }
        if (unlockMode == UnlockMode.Account) {
            return true;
        }
        throw new IllegalStateException("unknown unlock mode " + unlockMode);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateScreen(Mode mode) {
        this.mMode = mode;
        View goneScreen = mode == Mode.LockScreen ? this.mUnlockScreen : this.mLockScreen;
        View visibleScreen = mode == Mode.LockScreen ? this.mLockScreen : getUnlockScreenForCurrentUnlockMode();
        this.mWindowController.setNeedsInput(((KeyguardScreen) visibleScreen).needsInput());
        if (this.mScreenOn) {
            if (goneScreen.getVisibility() == 0) {
                ((KeyguardScreen) goneScreen).onPause();
            }
            if (visibleScreen.getVisibility() != 0) {
                ((KeyguardScreen) visibleScreen).onResume();
            }
        }
        goneScreen.setVisibility(8);
        visibleScreen.setVisibility(0);
        if (!visibleScreen.requestFocus()) {
            throw new IllegalStateException("keyguard screen must be able to take focus when shown " + visibleScreen.getClass().getCanonicalName());
        }
    }

    View createLockScreen() {
        return new LockScreen(this.mContext, this.mLockPatternUtils, this.mUpdateMonitor, this.mKeyguardScreenCallback);
    }

    View createUnlockScreenFor(UnlockMode unlockMode) {
        if (unlockMode == UnlockMode.Pattern) {
            return new UnlockScreen(this.mContext, this.mLockPatternUtils, this.mUpdateMonitor, this.mKeyguardScreenCallback, this.mUpdateMonitor.getFailedAttempts());
        }
        if (unlockMode == UnlockMode.SimPin) {
            return new SimUnlockScreen(this.mContext, this.mUpdateMonitor, this.mKeyguardScreenCallback);
        }
        if (unlockMode == UnlockMode.Account) {
            try {
                return new AccountUnlockScreen(this.mContext, this.mKeyguardScreenCallback, this.mLockPatternUtils);
            } catch (IllegalStateException e) {
                Log.i(TAG, "Couldn't instantiate AccountUnlockScreen (IAccountsService isn't available)");
                return createUnlockScreenFor(UnlockMode.Pattern);
            }
        }
        throw new IllegalArgumentException("unknown unlock mode " + unlockMode);
    }

    private View getUnlockScreenForCurrentUnlockMode() {
        UnlockMode unlockMode = getUnlockMode();
        if (unlockMode == this.mUnlockScreenMode) {
            return this.mUnlockScreen;
        }
        this.mUnlockScreenMode = unlockMode;
        if (this.mScreenOn && this.mUnlockScreen.getVisibility() == 0) {
            ((KeyguardScreen) this.mUnlockScreen).onPause();
        }
        ((KeyguardScreen) this.mUnlockScreen).cleanUp();
        removeViewInLayout(this.mUnlockScreen);
        this.mUnlockScreen = createUnlockScreenFor(unlockMode);
        this.mUnlockScreen.setVisibility(4);
        addView(this.mUnlockScreen);
        return this.mUnlockScreen;
    }

    private Mode getInitialMode() {
        IccCard.State simState = this.mUpdateMonitor.getSimState();
        if (stuckOnLockScreenBecauseSimMissing() || simState == IccCard.State.PUK_REQUIRED) {
            return Mode.LockScreen;
        }
        if (this.mUpdateMonitor.isKeyboardOpen() && isSecure()) {
            return Mode.UnlockScreen;
        }
        return Mode.LockScreen;
    }

    private UnlockMode getUnlockMode() {
        IccCard.State simState = this.mUpdateMonitor.getSimState();
        if (simState == IccCard.State.PIN_REQUIRED || simState == IccCard.State.PUK_REQUIRED) {
            return UnlockMode.SimPin;
        }
        return this.mLockPatternUtils.isPermanentlyLocked() ? UnlockMode.Account : UnlockMode.Pattern;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showTimeoutDialog() {
        String message = this.mContext.getString(R.string.config_defaultAssistantAccessComponent, Integer.valueOf(this.mUpdateMonitor.getFailedAttempts()), 30);
        AlertDialog dialog = new AlertDialog.Builder(this.mContext).setTitle((CharSequence) null).setMessage(message).setNeutralButton(R.string.ok, (DialogInterface.OnClickListener) null).create();
        dialog.getWindow().setType(2009);
        dialog.getWindow().setFlags(4, 4);
        dialog.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showAlmostAtAccountLoginDialog() {
        String message = this.mContext.getString(R.string.config_defaultAttentionService, 15, 5, 30);
        AlertDialog dialog = new AlertDialog.Builder(this.mContext).setTitle((CharSequence) null).setMessage(message).setNeutralButton(R.string.ok, (DialogInterface.OnClickListener) null).create();
        dialog.getWindow().setType(2009);
        dialog.getWindow().setFlags(4, 4);
        dialog.show();
    }

    private static class FastBitmapDrawable extends Drawable {
        private Bitmap mBitmap;
        private int mOpacity;

        private FastBitmapDrawable(Bitmap bitmap) {
            this.mBitmap = bitmap;
            this.mOpacity = this.mBitmap.hasAlpha() ? -3 : -1;
        }

        @Override // android.graphics.drawable.Drawable
        public void draw(Canvas canvas) {
            canvas.drawBitmap(this.mBitmap, (getBounds().width() - this.mBitmap.getWidth()) / 2, (getBounds().height() - this.mBitmap.getHeight()) / 2, (Paint) null);
        }

        @Override // android.graphics.drawable.Drawable
        public int getOpacity() {
            return this.mOpacity;
        }

        @Override // android.graphics.drawable.Drawable
        public void setAlpha(int alpha) {
        }

        @Override // android.graphics.drawable.Drawable
        public void setColorFilter(ColorFilter cf) {
        }

        @Override // android.graphics.drawable.Drawable
        public int getIntrinsicWidth() {
            return this.mBitmap.getWidth();
        }

        @Override // android.graphics.drawable.Drawable
        public int getIntrinsicHeight() {
            return this.mBitmap.getHeight();
        }

        @Override // android.graphics.drawable.Drawable
        public int getMinimumWidth() {
            return this.mBitmap.getWidth();
        }

        @Override // android.graphics.drawable.Drawable
        public int getMinimumHeight() {
            return this.mBitmap.getHeight();
        }
    }
}
