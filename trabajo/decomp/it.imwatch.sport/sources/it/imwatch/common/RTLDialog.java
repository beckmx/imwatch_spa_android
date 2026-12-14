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

    public RTLDialog(Context context, int theme) {
        super(context, theme);
        init();
    }

    public RTLDialog(Context context, boolean cancelable, DialogInterface.OnCancelListener cancelListener) {
        super(context, cancelable, cancelListener);
        init();
    }

    private void init() {
        requestWindowFeature(1);
        setContentView(R.layout.rtl_alert_dialog);
    }

    public RTLTextView getTitleView() {
        RTLTextView title = (RTLTextView) findViewById(R.id.rtlAlertTitle);
        return title;
    }

    @Override // android.app.Dialog
    public void setTitle(CharSequence cs) {
        RTLTextView title = (RTLTextView) findViewById(R.id.rtlAlertTitle);
        title.setText(cs);
    }
}
