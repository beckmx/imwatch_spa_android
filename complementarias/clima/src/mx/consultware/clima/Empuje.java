package mx.consultware.clima;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.database.Cursor;
import android.net.Uri;
import android.os.IBinder;
import android.os.Parcel;
import android.os.SystemClock;

/**
 * Entrega el appData a la app de clima original igual que lo hacía imagent:
 * bind a it.kynetics.imwatch.weather/.ImCloudWeatherService (exportado, sin permiso) y transacción 1 del AIDL
 * it.kynetics.imwatch.imcloud.ImCloudService: updateFromCloud(boolean ignorado, String appData).
 * Se hace a mano (sin aidl): token de interfaz, int, string. Debe llamarse desde un hilo de fondo.
 */
final class Empuje {

    private static final String PAQUETE = "it.kynetics.imwatch.weather";
    private static final String SERVICIO = "it.kynetics.imwatch.weather.ImCloudWeatherService";
    private static final String DESCRIPTOR = "it.kynetics.imwatch.imcloud.ImCloudService";
    private static final int TRANSACCION_UPDATE_FROM_CLOUD = 1;
    static final Uri TABLA = Uri.parse("content://it.kynetics.imwatch.weather.contentprovider.WeatherContentProvider/weather");

    private Empuje() {}

    private static Intent intent() {
        Intent i = new Intent("it.kynetics.imwatch.action.UPDATE");
        i.addCategory("it.kynetics.imwatch.category.IMCLOUD");
        i.addCategory(Intent.CATEGORY_DEFAULT);
        i.setClassName(PAQUETE, SERVICIO);
        return i;
    }

    /** ¿Está instalada (y habilitada) la app de clima original? Se pregunta antes de gastar red. */
    static boolean disponible(Context ctx) {
        try {
            return ctx.getPackageManager().resolveService(intent(), 0) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Entrega el JSON. Lanza excepción si no pudo hacer bind o la transacción falló. */
    static void empujar(Context ctx, String json, long esperaMs) throws Exception {
        final Object lock = new Object();
        final IBinder[] binder = new IBinder[1];
        ServiceConnection sc = new ServiceConnection() {
            public void onServiceConnected(ComponentName n, IBinder s) {
                synchronized (lock) { binder[0] = s; lock.notifyAll(); }
            }
            public void onServiceDisconnected(ComponentName n) {}
        };
        boolean enlazado = false;
        try {
            enlazado = ctx.bindService(intent(), sc, Context.BIND_AUTO_CREATE);
            if (!enlazado) throw new IllegalStateException("no se pudo enlazar con la app de clima original");
            IBinder b;
            synchronized (lock) {
                long fin = SystemClock.elapsedRealtime() + esperaMs; // monótono: NTP no lo mueve
                while (binder[0] == null) {
                    long falta = fin - SystemClock.elapsedRealtime();
                    if (falta <= 0) break;
                    lock.wait(falta);
                }
                b = binder[0];
            }
            if (b == null) throw new IllegalStateException("la app de clima original no respondió al bind");
            Parcel data = Parcel.obtain(), reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(DESCRIPTOR);
                data.writeInt(0);
                data.writeString(json);
                if (!b.transact(TRANSACCION_UPDATE_FROM_CLOUD, data, reply, 0)) {
                    throw new IllegalStateException("transact rechazado");
                }
                reply.readException();
            } finally {
                data.recycle();
                reply.recycle();
            }
        } finally {
            // En 1.6 cada ServiceConnection deja un dispatcher registrado aunque bindService devuelva false.
            try { ctx.unbindService(sc); } catch (RuntimeException e) { /* no estaba enlazado */ }
        }
    }

    /**
     * El servicio original se traga sus errores: se comprueba en su provider que quedaron 4 filas por ciudad
     * (actual + 3 días), 4 de la casa y una sola actual por ciudad. Si otro escritor se intercaló, no cuadra.
     */
    static String revisar(Context ctx, int ciudades) {
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(TABLA, new String[]{"is_home_location", "temp_cur"}, null, null, null);
            if (c == null) return "el provider del clima no respondió";
            int filas = c.getCount(), casa = 0, actuales = 0;
            while (c.moveToNext()) {
                if ("1".equals(c.getString(0))) casa++;
                if (!c.isNull(1)) actuales++;
            }
            if (filas != 4 * ciudades || casa != 4 || actuales != ciudades)
                return "la base del clima quedó con " + filas + " filas, " + casa + " de la casa y " + actuales + " actuales";
            return null;
        } catch (RuntimeException e) {
            return "no se pudo leer el provider: " + e;
        } finally {
            if (c != null) c.close();
        }
    }
}
