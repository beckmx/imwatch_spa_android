package mx.prueba.hola;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

public class HolaActivity extends Activity {
    private int toques = 0;
    private TextView texto;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        texto = (TextView) findViewById(R.id.texto);
        // Lambda: d8 la desugariza a una clase sintetica (sin invokedynamic)
        Runnable r = () -> texto.setText("API " + android.os.Build.VERSION.SDK_INT);
        r.run();
    }

    // android:onClick existe desde API 4 (Android 1.6)
    public void alTocar(View v) {
        toques++;
        texto.setText("Toques: " + toques);
    }

    // onBackPressed() es API 5: en 1.6 se usa onKeyDown
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) { finish(); return true; }
        return super.onKeyDown(keyCode, event);
    }
}
