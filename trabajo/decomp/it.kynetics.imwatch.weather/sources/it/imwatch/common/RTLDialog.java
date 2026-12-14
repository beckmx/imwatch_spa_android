package it.imwatch.common;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import it.kynetics.imwatch.common.R;

/* loaded from: classes.dex */
public class RTLDialog extends Dialog {
    public RTLDialog(Context context) {
        super(context);
        init();
    }

    public RTLDialog(Context context, int i) {
        super(context, i);
        init();
    }

    public RTLDialog(Context context, boolean z, DialogInterface.OnCancelListener onCancelListener) {
        super(context, z, onCancelListener);
        init();
    }

    private void init() {
        requestWindowFeature(1);
        setContentView(R.layout.rtl_alert_dialog);
    }

    public RTLTextView getTitleView() {
        return (RTLTextView) findViewById(R.id.rtlAlertTitle);
    }

    @Override // android.app.Dialog
    public void setTitle(CharSequence charSequence) {
        ((RTLTextView) findViewById(R.id.rtlAlertTitle)).setText(charSequence);
    }
}
