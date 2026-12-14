package it.kynetics.imwatch.iws.activities;

import android.app.Activity;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;
import it.kynetics.imwatch.iws.R;

/* loaded from: classes.dex */
public class RegisterInstructionsActivity extends Activity {
    static final /* synthetic */ boolean $assertionsDisabled;

    static {
        $assertionsDisabled = !RegisterInstructionsActivity.class.desiredAssertionStatus();
    }

    @Override // android.app.Activity
    public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.register_instructions_activity);
        String string = Settings.Secure.getString(getContentResolver(), "android_id");
        if (!$assertionsDisabled && string == null) {
            throw new AssertionError();
        }
        int indexOf = string.indexOf("-");
        TextView textView = (TextView) findViewById(R.id.textProductCode);
        TextView textView2 = (TextView) findViewById(R.id.textSerialNumber);
        textView.setText(string.substring(0, indexOf));
        textView2.setText(string.substring(indexOf + 1));
    }
}
