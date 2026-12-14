package mx.consultware.caratulas;

import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.provider.CallLog;
import android.provider.Settings;
import android.text.format.DateFormat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Caratula "Franjas": la hora en cifras gruesas rellenas de franjas diagonales con contorno, los minutos
 * solidos arriba a la derecha y alrededor datos del reloj:
 *  - arriba: bateria (con rayo si carga);
 *  - renglon superior: el dia en un cuadrito y la proxima alarma de la app de alarma del reloj
 *    (Settings.System.NEXT_ALARM_FORMATTED); sin alarma, la ciudad y condicion de la ultima ciudad vista en Clima;
 *  - a la derecha de la hora: mes | año, dia de la semana y dia, AM/PM y una campana con las llamadas perdidas;
 *  - izquierda, en vertical: la proxima salida o puesta del sol de la ciudad vista en Clima;
 *  - derecha, en vertical: la hora de Londres;
 *  - abajo: la temperatura con su icono y, en curva, la semana y el dia del año.
 * Todo cambia a lo mas una vez por minuto (o al llegar datos): un solo redibujo por minuto.
 */
public class FranjasView extends CaraView {
    private static final int NARANJA = 0xFFF5821F, GRIS = 0xFF9A9AA0, TICK = 0xFF3A3A3E;
    private static final TimeZone LONDRES = TimeZone.getTimeZone("Europe/London");

    private final Paint pFranja = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pContorno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pMin = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTexto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pIc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pIcL = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Rect caja = new Rect();
    private final Path p = new Path(), curva = new Path();
    private final Handler handler = new Handler();
    private final IconoClima icono = new IconoClima(NARANJA);
    private final ClimaVisto clima = new ClimaVisto();
    private final Calendar calLondres = Calendar.getInstance(LONDRES);
    private final Calendar calSemana = Calendar.getInstance();   // semana ISO, no la del idioma del reloj

    private float cx, cy, s, xHora, baseHora, xMin, baseMin, largoCurva;

    // textos del minuto
    private int minutoMostrado = -1;
    private String hh = "", mm = "", ampm = "", mesAnio = "", diaSem = "", dia = "", londres = "", sol = "", abajo = "";
    private boolean solSale;
    private SimpleDateFormat fMes, fSem;
    private Locale fLocale;

    // datos externos
    private int bateria = -1, perdidas = -1;
    private boolean cargando, registrado;
    private String alarma = "";
    // textos ya armados fuera de onDraw
    private String textoBateria = "--%", textoPerdidas = "", renglon = "";
    private float xRenglon;

    private final BroadcastReceiver receptorBateria = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            int nivel = i.getIntExtra("level", -1), escala = i.getIntExtra("scale", 100); // EXTRA_* es API 5
            int b = (nivel < 0 || escala <= 0) ? -1 : Math.round(nivel * 100f / escala);
            boolean carga = i.getIntExtra("plugged", 0) != 0;
            if (b != bateria || carga != cargando) {
                bateria = b; cargando = carga;
                textoBateria = b >= 0 ? b + "%" : "--%";
                invalidate();
            }
        }
    };

    // el clima y el registro de llamadas avisan por fila: se espera a que terminen y se lee una vez
    private final Runnable releerClima = new Runnable() {
        public void run() {
            if (!registrado || !clima.leer(getContext())) return;
            solProximo(System.currentTimeMillis(), DateFormat.is24HourFormat(getContext()));
            prepararRenglon();
            invalidate();
        }
    };
    private final Runnable releerLlamadas = new Runnable() {
        public void run() { if (registrado) leerLlamadas(); }
    };
    private final ContentObserver obsClima = new ContentObserver(handler) {
        @Override
        public void onChange(boolean propio) {
            if (!registrado) return;   // aviso que ya estaba en la cola al pausar
            handler.removeCallbacks(releerClima);
            handler.postDelayed(releerClima, 1500);
        }
    };
    private final ContentObserver obsLlamadas = new ContentObserver(handler) {
        @Override
        public void onChange(boolean propio) {
            if (!registrado) return;
            handler.removeCallbacks(releerLlamadas);
            handler.postDelayed(releerLlamadas, 1000);
        }
    };
    private final ContentObserver obsAlarma = new ContentObserver(handler) {
        @Override
        public void onChange(boolean propio) { if (registrado) leerAlarma(); }
    };

    public FranjasView(Context c) {
        super(c);
        pFranja.setTypeface(Typeface.DEFAULT_BOLD);
        pFranja.setColor(Color.WHITE);                     // opaco: el alfa del Paint modula el shader
        pContorno.setTypeface(Typeface.DEFAULT_BOLD);
        pContorno.setStyle(Paint.Style.STROKE);
        pContorno.setStrokeJoin(Paint.Join.ROUND);
        pContorno.setColor(Color.WHITE);
        pMin.setTypeface(Typeface.DEFAULT_BOLD);
        pMin.setColor(Color.WHITE);
        pTexto.setTypeface(Typeface.SANS_SERIF);
        pTick.setStyle(Paint.Style.STROKE);
        pTick.setStrokeCap(Paint.Cap.ROUND);
        pIcL.setStyle(Paint.Style.STROKE);
        pIcL.setStrokeCap(Paint.Cap.ROUND);
        pIcL.setStrokeJoin(Paint.Join.ROUND);
    }

    // ---------------------------------------------------------------- ciclo de vida

    @Override
    public void iniciar() {
        if (!registrado) {
            Context c = getContext();
            ContentResolver cr = c.getContentResolver();
            Intent b = c.registerReceiver(receptorBateria, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b != null) receptorBateria.onReceive(c, b);   // el ultimo estado llega pegado (sticky)
            try { cr.registerContentObserver(ClimaVisto.CLIMA, true, obsClima); } catch (RuntimeException e) { /* sin clima */ }
            try { cr.registerContentObserver(CallLog.Calls.CONTENT_URI, true, obsLlamadas); } catch (RuntimeException e) { /* sin registro */ }
            try {
                cr.registerContentObserver(Settings.System.getUriFor(Settings.System.NEXT_ALARM_FORMATTED), false, obsAlarma);
            } catch (RuntimeException e) { /* sin ajustes */ }
            registrado = true;
            leerLlamadas();
            leerAlarma();
        }
        super.iniciar();   // alPaso(completo) lee el clima
    }

    @Override
    public void detener() {
        super.detener();
        handler.removeCallbacks(releerClima);
        handler.removeCallbacks(releerLlamadas);
        if (registrado) {
            Context c = getContext();
            ContentResolver cr = c.getContentResolver();
            try { c.unregisterReceiver(receptorBateria); } catch (RuntimeException e) { /* ya estaba */ }
            cr.unregisterContentObserver(obsClima);
            cr.unregisterContentObserver(obsLlamadas);
            cr.unregisterContentObserver(obsAlarma);
            registrado = false;
        }
    }

    /** Llamadas perdidas sin ver (solo se cuentan). -1 si no se pudo leer: la campana va sin numero. */
    private void leerLlamadas() {
        int n = -1;
        Cursor q = null;
        try {
            q = getContext().getContentResolver().query(CallLog.Calls.CONTENT_URI, new String[]{CallLog.Calls._ID},
                    CallLog.Calls.TYPE + "=" + CallLog.Calls.MISSED_TYPE + " AND " + CallLog.Calls.NEW + "=1", null, null);
            if (q != null) n = q.getCount();
        } catch (RuntimeException e) {
            n = -1;
        } finally {
            if (q != null) q.close();
        }
        if (n != perdidas) {
            perdidas = n;
            textoPerdidas = n > 99 ? "99+" : n > 0 ? Integer.toString(n) : "";
            invalidate();
        }
    }

    /** Texto de la proxima alarma tal como lo publica la app de alarma del reloj ("" si no hay). */
    private void leerAlarma() {
        String a = null;
        try {
            a = Settings.System.getString(getContext().getContentResolver(), Settings.System.NEXT_ALARM_FORMATTED);
        } catch (RuntimeException e) { /* sin ajustes */ }
        a = a == null ? "" : a.trim();
        if (!a.equals(alarma)) { alarma = a; prepararRenglon(); invalidate(); }
    }

    // ---------------------------------------------------------------- geometria y tiempo

    @Override
    protected void geometria(int w, int h) {
        s = Math.min(w, h);
        cx = w / 2f;
        cy = h / 2f;
        float ox = cx - s / 2f, oy = cy - s / 2f;     // esquina del cuadrado util

        // hora: cifras de alto 0.28 s, de x 0.17 s a lo mas 0.635 s
        ajustarCifras(pFranja, s * 0.28f, s * 0.465f);
        pContorno.setTextSize(pFranja.getTextSize());
        pContorno.setTextScaleX(pFranja.getTextScaleX());
        pContorno.setStrokeWidth(Math.max(1.2f, s * 0.0055f));
        xHora = ox + s * 0.17f;
        baseHora = oy + s * 0.665f;
        // franjas diagonales "/" de periodo ~0.032 s, con bordes suaves
        float d = s * 0.032f / 1.4142f;
        pFranja.setShader(new LinearGradient(0, 0, d, d,
                new int[]{Color.WHITE, Color.WHITE, 0x00FFFFFF, 0x00FFFFFF, Color.WHITE},
                new float[]{0f, 0.40f, 0.55f, 0.90f, 1f}, Shader.TileMode.REPEAT));

        // minutos: alto 0.15 s, de x 0.655 s a lo mas 0.885 s (no tocar "LON")
        ajustarCifras(pMin, s * 0.15f, s * 0.23f);
        xMin = ox + s * 0.655f;
        baseMin = oy + s * 0.545f;

        pTick.setStrokeWidth(Math.max(1.5f, s * 0.008f));

        // curva de abajo: de 150 a 30 grados pasando por abajo, para que el texto quede derecho
        float rc = s * 0.43f;
        curva.reset();
        curva.addArc(new RectF(cx - rc, cy - rc, cx + rc, cy + rc), 150, -120);
        largoCurva = (float) (rc * Math.toRadians(120));
        minutoMostrado = -1;
    }

    /** Tamaño para que "08" mida 'alto' de tinta; si queda mas ancho que 'anchoMax', se angosta. */
    private void ajustarCifras(Paint pt, float alto, float anchoMax) {
        pt.setTextScaleX(1f);
        pt.setTextSize(100f);
        pt.getTextBounds("08", 0, 2, caja);
        pt.setTextSize(100f * alto / Math.max(1, caja.height()));
        float ancho = pt.measureText("00");
        if (ancho > anchoMax) pt.setTextScaleX(anchoMax / ancho);
    }

    @Override
    protected void alPaso(long ahora, boolean completo) {
        if (s <= 0) return;
        int h = cal.get(Calendar.HOUR_OF_DAY), m = cal.get(Calendar.MINUTE);
        int clave = cal.get(Calendar.DAY_OF_YEAR) * 1440 + h * 60 + m;
        if (!completo && clave == minutoMostrado) return;
        minutoMostrado = clave;
        boolean h24 = DateFormat.is24HourFormat(getContext());

        int hv = h;
        if (!h24) { hv = h % 12; if (hv == 0) hv = 12; }
        hh = (hv < 10 ? "0" : "") + hv;
        mm = (m < 10 ? "0" : "") + m;
        ampm = h24 ? "" : (h < 12 ? "AM" : "PM");

        Locale loc = Locale.getDefault();
        if (fMes == null || !loc.equals(fLocale)) {
            fMes = new SimpleDateFormat("MMM");
            fSem = new SimpleDateFormat("EEE");
            fLocale = loc;
        }
        fMes.setTimeZone(cal.getTimeZone());
        fSem.setTimeZone(cal.getTimeZone());
        int anio = cal.get(Calendar.YEAR) % 100;
        mesAnio = sinPunto(fMes.format(cal.getTime())) + "  |  " + (anio < 10 ? "0" : "") + anio;
        dia = Integer.toString(cal.get(Calendar.DAY_OF_MONTH));
        diaSem = sinPunto(fSem.format(cal.getTime())) + " " + dia;
        calSemana.setTimeZone(cal.getTimeZone());
        calSemana.setFirstDayOfWeek(Calendar.MONDAY);
        calSemana.setMinimalDaysInFirstWeek(4);
        calSemana.setTimeInMillis(ahora);
        abajo = "SEM " + calSemana.get(Calendar.WEEK_OF_YEAR) + "  ·  DÍA " + cal.get(Calendar.DAY_OF_YEAR);

        calLondres.setTimeInMillis(ahora);
        londres = hora(calLondres.get(Calendar.HOUR_OF_DAY), calLondres.get(Calendar.MINUTE), h24);

        if (completo || m % 5 == 0) clima.leer(getContext());   // red de seguridad si el observador no avisa
        solProximo(ahora, h24);
        if (completo) leerAlarma();
        prepararRenglon();
        invalidate();
    }

    @Override
    protected long retardo(long ahora) {
        return 60000 - (ahora % 60000) + 20;
    }

    private static String sinPunto(String t) {
        return t.replace(".", "").toUpperCase();
    }

    private static String hora(int h, int m, boolean h24) {
        if (!h24) { h = h % 12; if (h == 0) h = 12; }
        return (h24 && h < 10 ? "0" : "") + h + ":" + (m < 10 ? "0" : "") + m;
    }

    // ---------------------------------------------------------------- sol

    /** Proxima salida o puesta del sol en la ciudad vista en Clima; sol = "" si no hay coordenadas. */
    private void solProximo(long ahora, boolean h24) {
        sol = "";
        if (Double.isNaN(clima.lat) || Double.isNaN(clima.lon)) return;
        TimeZone tz = cal.getTimeZone();
        Calendar d = (Calendar) cal.clone();
        long mejor = Long.MAX_VALUE;
        // de ayer a mañana se toma el evento futuro mas cercano: con una ciudad en otro huso la puesta puede
        // caer antes que la salida dentro del dia local
        for (int k = -1; k <= 1; k++) {
            d.setTimeInMillis(ahora);
            d.add(Calendar.DAY_OF_YEAR, k);
            d.set(Calendar.HOUR_OF_DAY, 0);
            d.set(Calendar.MINUTE, 0);
            d.set(Calendar.SECOND, 0);
            d.set(Calendar.MILLISECOND, 0);
            long medianoche = d.getTimeInMillis();
            // evento() da horas de reloj con el desfase del mediodia; se pasan a UT y se suman a la medianoche
            // en UTC de esa fecha, asi el dia del cambio de horario no queda una hora corrido
            double zona = tz.getOffset(medianoche + 12 * 3600000L) / 3600000.0;
            long medianocheUtc = medianoche + tz.getOffset(medianoche);
            int n = d.get(Calendar.DAY_OF_YEAR);
            for (int e = 0; e < 2; e++) {
                double hLocal = evento(n, clima.lat, clima.lon, zona, e == 0);
                if (Double.isNaN(hLocal)) continue;                 // dia o noche polar
                long t = medianocheUtc + (long) ((hLocal - zona) * 3600000);
                if (t > ahora && t < mejor) { mejor = t; solSale = e == 0; }
            }
        }
        if (mejor == Long.MAX_VALUE) return;
        d.setTimeInMillis(mejor);
        sol = hora(d.get(Calendar.HOUR_OF_DAY), d.get(Calendar.MINUTE), h24);
    }

    /**
     * Hora local (0..24) de la salida o puesta del sol el dia n del año. Algoritmo del Almanac for Computers
     * (1990), cenit oficial 90.833°. NaN si ese dia el sol no sale o no se pone.
     */
    private static double evento(int n, double lat, double lon, double zona, boolean salida) {
        double lngHora = lon / 15.0;
        double t = n + ((salida ? 6.0 : 18.0) - lngHora) / 24.0;
        double mAnom = 0.9856 * t - 3.289;
        double l = norm(mAnom + 1.916 * sen(mAnom) + 0.020 * sen(2 * mAnom) + 282.634, 360);
        double ra = norm(Math.toDegrees(Math.atan(0.91764 * Math.tan(Math.toRadians(l)))), 360);
        ra += Math.floor(l / 90) * 90 - Math.floor(ra / 90) * 90;
        ra /= 15.0;
        double senDec = 0.39782 * sen(l);
        double cosDec = Math.cos(Math.asin(senDec));
        double cosH = (Math.cos(Math.toRadians(90.833)) - senDec * sen(lat)) / (cosDec * Math.cos(Math.toRadians(lat)));
        if (cosH > 1 || cosH < -1) return Double.NaN;
        double hAng = Math.toDegrees(Math.acos(cosH));
        if (salida) hAng = 360 - hAng;
        double tLocal = hAng / 15.0 + ra - 0.06571 * t - 6.622;
        return norm(tLocal - lngHora + zona, 24);
    }

    private static double sen(double grados) { return Math.sin(Math.toRadians(grados)); }

    private static double norm(double v, double m) {
        v %= m;
        return v < 0 ? v + m : v;
    }

    // ---------------------------------------------------------------- dibujo

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(Color.BLACK);
        if (s <= 0) return;
        float ox = cx - s / 2f, oy = cy - s / 2f;
        bisel(c);
        bateriaArriba(c, oy);
        renglonSuperior(c, ox, oy);

        // hora con franjas y contorno
        c.drawText(hh, xHora, baseHora, pFranja);
        c.drawText(hh, xHora, baseHora, pContorno);

        // fecha, minutos, AM/PM y llamadas
        pTexto.setTextAlign(Paint.Align.LEFT);
        pTexto.setTypeface(Typeface.SANS_SERIF);
        pTexto.setTextSize(s * 0.048f);
        pTexto.setColor(GRIS);
        c.drawText(mesAnio, xMin, oy + s * 0.275f, pTexto);
        // dia de la semana: no debe pasar de x 0.885 s, donde empieza "LON"
        pTexto.setTypeface(Typeface.DEFAULT_BOLD);
        pTexto.setTextSize(s * 0.062f);
        float anchoSem = pTexto.measureText(diaSem), maxSem = s * 0.225f;
        if (anchoSem > maxSem) { pTexto.setTextSize(s * 0.062f * maxSem / anchoSem); }
        pTexto.setColor(0xFFE8E8EC);
        c.drawText(diaSem, xMin, oy + s * 0.352f, pTexto);
        pIcL.setColor(0xFF5A5A60);
        pIcL.setStrokeWidth(1f);
        float subY = oy + s * 0.372f;
        c.drawLine(xMin, subY, xMin + pTexto.measureText(diaSem), subY, pIcL);
        c.drawText(mm, xMin, baseMin, pMin);
        if (ampm.length() > 0) {
            pTexto.setTextSize(s * 0.058f);
            pTexto.setColor(Color.WHITE);
            c.drawText(ampm, xMin, oy + s * 0.64f, pTexto);
        }
        campana(c, ox + s * 0.79f, oy + s * 0.62f);

        lados(c, ox, oy);
        abajo(c, oy);
    }

    private void bisel(Canvas c) {
        float r0 = s * 0.468f, r1 = s * 0.495f, rm = s * 0.482f;
        for (int i = 0; i < 60; i++) {
            if (i % 15 == 0) continue;               // ahi van la bateria, Londres, el sol y la curva
            double a = Math.toRadians(i * 6 - 90);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            boolean hora = i % 5 == 0;
            pTick.setColor(hora ? NARANJA : TICK);
            float ri = hora ? r0 : rm;
            c.drawLine(cx + ca * ri, cy + sa * ri, cx + ca * r1, cy + sa * r1, pTick);
        }
    }

    private void bateriaArriba(Canvas c, float oy) {
        pTexto.setTypeface(Typeface.SANS_SERIF);
        pTexto.setTextSize(s * 0.048f);
        pTexto.setTextAlign(Paint.Align.LEFT);
        String t = textoBateria;
        int col = bateria >= 0 && bateria <= 15 && !cargando ? 0xFFFF5A4E : GRIS;
        float ancho = pTexto.measureText(t), rayo = cargando ? s * 0.035f : 0;
        float x = cx - (ancho + rayo) / 2, base = oy + s * 0.088f;
        if (cargando) {
            float h = s * 0.045f, w = s * 0.024f, y0 = base - h * 0.9f;
            p.reset();
            p.moveTo(x + w * 0.65f, y0); p.lineTo(x, y0 + h * 0.55f); p.lineTo(x + w * 0.45f, y0 + h * 0.55f);
            p.lineTo(x + w * 0.3f, y0 + h); p.lineTo(x + w, y0 + h * 0.4f); p.lineTo(x + w * 0.55f, y0 + h * 0.4f); p.close();
            pIc.setColor(0xFF7CD67A);
            c.drawPath(p, pIc);
        }
        pTexto.setColor(col);
        c.drawText(t, x + rayo, base, pTexto);
    }

    private void renglonSuperior(Canvas c, float ox, float oy) {
        // cuadrito con el dia
        float lado = s * 0.07f, x0 = ox + s * 0.155f, y0 = oy + s * 0.222f;
        r.set(x0, y0, x0 + lado, y0 + lado);
        pIc.setColor(Color.WHITE);
        c.drawRoundRect(r, s * 0.012f, s * 0.012f, pIc);
        pTexto.setTypeface(Typeface.DEFAULT_BOLD);
        pTexto.setTextSize(s * 0.045f);
        pTexto.setTextAlign(Paint.Align.CENTER);
        pTexto.setColor(Color.BLACK);
        pTexto.getTextBounds(dia, 0, dia.length(), caja);
        c.drawText(dia, x0 + lado / 2, y0 + lado / 2 - caja.exactCenterY(), pTexto);

        // proxima alarma, o la ciudad vista y su condicion (texto armado en prepararRenglon)
        if (alarma.length() > 0) relojito(c, x0 + lado + s * 0.047f, oy + s * 0.258f, s * 0.02f);
        pTexto.setTypeface(Typeface.SANS_SERIF);
        pTexto.setTextSize(s * 0.05f);
        pTexto.setTextAlign(Paint.Align.LEFT);
        pTexto.setColor(Color.WHITE);
        c.drawText(renglon, xRenglon, oy + s * 0.275f, pTexto);
    }

    /** Arma el texto del renglon superior, ya recortado, cuando cambian la alarma, el clima o el minuto. */
    private void prepararRenglon() {
        if (s <= 0) return;
        float ox = cx - s / 2f;
        float x = ox + s * 0.155f + s * 0.07f + s * 0.025f, fin = ox + s * 0.635f;
        String t;
        if (alarma.length() > 0) {
            x += s * 0.055f;
            t = alarma;
        } else if (clima.ciudad.length() > 0) {
            t = clima.ciudad + (clima.condicion.length() > 0 ? " · " + clima.condicion : "");
        } else {
            t = "Sin alarma";
        }
        pTexto.setTypeface(Typeface.SANS_SERIF);
        pTexto.setTextSize(s * 0.05f);
        xRenglon = x;
        renglon = recortar(t, fin - x);
    }

    /** Corta el texto con "…" para que quepa en 'ancho' con el tamaño actual de pTexto. */
    private String recortar(String t, float ancho) {
        if (pTexto.measureText(t) <= ancho) return t;
        int n = pTexto.breakText(t, true, Math.max(0, ancho - pTexto.measureText("…")), null);
        return t.substring(0, Math.max(0, n)).trim() + "…";
    }

    /** Despertador pequeño: caratula redonda con dos manecillas y dos campanitas. */
    private void relojito(Canvas c, float x, float y, float rr) {
        pIcL.setColor(Color.WHITE);
        pIcL.setStrokeWidth(Math.max(1.2f, rr * 0.2f));
        c.drawCircle(x, y, rr, pIcL);
        c.drawLine(x, y, x, y - rr * 0.6f, pIcL);
        c.drawLine(x, y, x + rr * 0.45f, y + rr * 0.2f, pIcL);
        c.drawLine(x - rr * 0.95f, y - rr * 1.05f, x - rr * 0.5f, y - rr * 1.35f, pIcL);
        c.drawLine(x + rr * 0.95f, y - rr * 1.05f, x + rr * 0.5f, y - rr * 1.35f, pIcL);
    }

    /** Campana; con llamadas perdidas lleva un circulo naranja con el numero. */
    private void campana(Canvas c, float x, float y) {
        float rr = s * 0.024f;
        boolean hay = perdidas > 0;
        pIcL.setColor(hay ? Color.WHITE : 0xFF6A6A70);
        pIcL.setStrokeWidth(Math.max(1.2f, s * 0.0055f));
        p.reset();
        p.moveTo(x - rr, y + rr * 0.55f);
        p.quadTo(x - rr * 0.75f, y + rr * 0.2f, x - rr * 0.75f, y - rr * 0.3f);
        p.quadTo(x - rr * 0.7f, y - rr, x, y - rr);
        p.quadTo(x + rr * 0.7f, y - rr, x + rr * 0.75f, y - rr * 0.3f);
        p.quadTo(x + rr * 0.75f, y + rr * 0.2f, x + rr, y + rr * 0.55f);
        p.close();
        c.drawPath(p, pIcL);
        c.drawLine(x - rr * 0.25f, y + rr * 0.9f, x + rr * 0.25f, y + rr * 0.9f, pIcL);
        if (!hay) return;
        String n = textoPerdidas;
        float bx = x + s * 0.062f, by = y - s * 0.012f, br = s * 0.029f;
        pIc.setColor(NARANJA);
        c.drawCircle(bx, by, br, pIc);
        pTexto.setTypeface(Typeface.DEFAULT_BOLD);
        pTexto.setTextSize(perdidas > 9 ? s * 0.032f : s * 0.038f);
        pTexto.setTextAlign(Paint.Align.CENTER);
        pTexto.setColor(Color.WHITE);
        pTexto.getTextBounds(n, 0, n.length(), caja);
        c.drawText(n, bx, by - caja.exactCenterY(), pTexto);
    }

    /** Izquierda: proximo evento del sol (vertical, de abajo hacia arriba). Derecha: Londres (de arriba abajo). */
    private void lados(Canvas c, float ox, float oy) {
        pTexto.setTypeface(Typeface.SANS_SERIF);
        pTexto.setTextSize(s * 0.05f);
        pTexto.setTextAlign(Paint.Align.CENTER);
        float ajuste = s * 0.018f;   // baja la linea base para centrar la tinta en el eje

        if (sol.length() > 0) {
            iconoSol(c, ox + s * 0.075f, oy + s * 0.445f, s * 0.026f, solSale);
            float x = ox + s * 0.075f, y = oy + s * 0.615f;
            c.save();
            c.rotate(-90, x, y);
            pTexto.setColor(0xFFE8E8EC);
            c.drawText(sol, x, y + ajuste, pTexto);
            c.restore();
        }

        float x = ox + s * 0.928f;
        c.save();
        c.rotate(90, x, oy + s * 0.40f);
        pTexto.setColor(GRIS);
        c.drawText("LON", x, oy + s * 0.40f + ajuste, pTexto);
        c.restore();
        c.save();
        c.rotate(90, x, oy + s * 0.60f);
        pTexto.setColor(0xFFE8E8EC);
        c.drawText(londres, x, oy + s * 0.60f + ajuste, pTexto);
        c.restore();
    }

    /** Medio sol sobre el horizonte con una flecha arriba (sale) o abajo (se pone). */
    private void iconoSol(Canvas c, float x, float y, float rr, boolean sale) {
        pIcL.setColor(NARANJA);
        pIcL.setStrokeWidth(Math.max(1.2f, rr * 0.2f));
        r.set(x - rr * 0.7f, y - rr * 0.7f, x + rr * 0.7f, y + rr * 0.7f);
        c.drawArc(r, 180, 180, false, pIcL);
        c.drawLine(x - rr * 1.2f, y, x + rr * 1.2f, y, pIcL);
        float fy0 = y - rr * 1.0f, fy1 = y - rr * 1.75f;     // flecha encima del sol
        c.drawLine(x, fy0, x, fy1, pIcL);
        float punta = sale ? fy1 : fy0, dir = sale ? 1 : -1;
        c.drawLine(x, punta, x - rr * 0.35f, punta + dir * rr * 0.35f, pIcL);
        c.drawLine(x, punta, x + rr * 0.35f, punta + dir * rr * 0.35f, pIcL);
    }

    /** Abajo: temperatura con icono y, en curva, la semana y el dia del año. */
    private void abajo(Canvas c, float oy) {
        pTexto.setTypeface(Typeface.DEFAULT_BOLD);
        pTexto.setTextSize(s * 0.06f);
        pTexto.setTextAlign(Paint.Align.CENTER);
        pTexto.setColor(Color.WHITE);
        c.drawText(clima.temp.length() > 0 ? clima.temp : "--", cx, oy + s * 0.785f, pTexto);
        icono.dibujar(c, clima.id, cx, oy + s * 0.835f, s * 0.028f, 0xFFE8E8EC);

        pTexto.setTypeface(Typeface.SANS_SERIF);
        pTexto.setTextSize(s * 0.045f);
        pTexto.setTextAlign(Paint.Align.LEFT);
        pTexto.setColor(GRIS);
        float ancho = pTexto.measureText(abajo);
        c.drawTextOnPath(abajo, curva, Math.max(0, (largoCurva - ancho) / 2), 0, pTexto);
    }
}
