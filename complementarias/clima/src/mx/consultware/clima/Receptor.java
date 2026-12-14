package mx.consultware.clima;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Se despierta cuando el reloj tiene red por el iPhone y, si toca, arranca ServicioClima:
 * - android.intent.action.SYNC_STATE_CHANGED con active=true: arranca imagent (iws ya conectó el PAN y lo
 *   mantiene mientras imagent corre, unos 9 s o más). También lo manda el SyncManager de Android: da igual.
 * - it.imwatch.tethering.status_change con connected=true: iws acaba de conectar el PAN (pantalla encendida).
 */
public class Receptor extends BroadcastReceiver {

    static final String TAG = "ClimaDirecto";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String a = intent.getAction();
        boolean red, deImagent;
        if ("android.intent.action.SYNC_STATE_CHANGED".equals(a)) {
            red = intent.getBooleanExtra("active", false);
            deImagent = true;
        } else if ("it.imwatch.tethering.status_change".equals(a)) {
            // Llega en cuanto conecta el PAN, antes del DHCP: ServicioClima reintenta durante unos 20 s.
            red = intent.getBooleanExtra("connected", false);
            deImagent = false;
        } else {
            return;
        }
        if (!red) return;
        long ahora = System.currentTimeMillis();
        if (!Estado.toca(ctx, ahora, deImagent)) return;
        Log.i(TAG, "red arriba (" + a + "): actualizo el clima");
        ServicioClima.iniciar(ctx, false);
    }
}
