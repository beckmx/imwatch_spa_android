package mx.consultware.clima;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * La alarma del siguiente aviso, y los momentos en que hay que volver a programarla: al encender el reloj
 * (las alarmas no sobreviven a un reinicio), al cambiar la hora o la zona, y al actualizar la app.
 */
public class AvisoReceptor extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String a = intent.getAction();
        if (Intent.ACTION_PACKAGE_REPLACED.equals(a)) {
            // llega por cualquier app que se actualice: solo interesa la propia
            if (intent.getData() == null || !ctx.getPackageName().equals(intent.getData().getSchemeSpecificPart())) return;
        }
        try {
            if (Avisos.ACCION.equals(a)) Avisos.sonar(ctx);
            else Avisos.programar(ctx);
        } catch (RuntimeException e) {
            Log.e(Receptor.TAG, "avisos (" + a + ")", e);
        }
    }
}
