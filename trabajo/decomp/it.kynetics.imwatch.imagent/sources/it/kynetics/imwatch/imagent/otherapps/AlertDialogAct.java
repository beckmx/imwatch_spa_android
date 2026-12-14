package it.kynetics.imwatch.imagent.otherapps;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.Html;
import android.util.Log;
import android.widget.TextView;
import it.kynetics.imwatch.imagent.R;

/* loaded from: classes.dex */
public class AlertDialogAct extends Activity {
    private static final String TAG = AlertDialogAct.class.getSimpleName();
    private ApplicationInfo ai;
    private PackageManager pm;
    private String process_name = "";
    private String key = "process_name";

    private String getAppName(String str) {
        try {
            this.ai = this.pm.getApplicationInfo(str, 0);
        } catch (PackageManager.NameNotFoundException e) {
            this.ai = null;
        }
        return (String) (this.ai != null ? this.pm.getApplicationLabel(this.ai) : str);
    }

    @Override // android.app.Activity
    public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.activity_alert_dialog);
        this.process_name = getIntent().getExtras().getString(this.key);
        this.pm = getApplicationContext().getPackageManager();
        TextView textView = new TextView(this);
        textView.setText(Html.fromHtml(String.format(getString(R.string.alert_foregorund_text), getAppName(this.process_name))));
        textView.setTextSize(20.0f);
        AlertDialog create = new AlertDialog.Builder(this).setView(textView).create();
        create.setTitle(getString(R.string.alert_foreground_title));
        create.setButton(-1, getString(android.R.string.ok), new DialogInterface.OnClickListener() { // from class: it.kynetics.imwatch.imagent.otherapps.AlertDialogAct.1
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                ((ActivityManager) AlertDialogAct.this.getSystemService("activity")).restartPackage(AlertDialogAct.this.process_name);
                Log.e(AlertDialogAct.TAG, "Killed [" + AlertDialogAct.this.process_name + "]");
                AlertDialogAct.this.finish();
            }
        });
        try {
            create.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
