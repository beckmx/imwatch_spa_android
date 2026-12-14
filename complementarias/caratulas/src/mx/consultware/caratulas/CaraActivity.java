package mx.consultware.caratulas;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.KeyEvent;

import java.util.TimeZone;

/** Actividad comun: pantalla completa con una CaraView; la caratula solo corre mientras esta al frente. */
public abstract class CaraActivity extends Activity {
    private CaraView cara;

    private final BroadcastReceiver receptor = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) {
                String tz = i.getStringExtra("time-zone");
                if (tz != null) TimeZone.setDefault(TimeZone.getTimeZone(tz));
            }
            if (cara != null) cara.horaCambiada();
        }
    };

    protected abstract CaraView crearCara();

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        cara = crearCara();
        setContentView(cara);
        // las caratulas pintan todos sus pixeles: el fondo de la ventana solo seria trabajo de mas
        getWindow().setBackgroundDrawable(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_DATE_CHANGED);
        registerReceiver(receptor, f);
        cara.iniciar();
    }

    @Override
    protected void onPause() {
        cara.detener();
        unregisterReceiver(receptor);
        super.onPause();
    }

    // onBackPressed() es API 5: en 1.6 se usa onKeyDown
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) { finish(); return true; }
        return super.onKeyDown(keyCode, event);
    }
}
