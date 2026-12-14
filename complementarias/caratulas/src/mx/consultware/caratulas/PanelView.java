package mx.consultware.caratulas;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.os.Handler;
import android.text.format.DateFormat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Caratula "Panel": hora en cifras grandes inclinadas (horas blancas, minutos naranjas), arriba en curva la
 * ciudad, temperatura y condicion; a la izquierda una pastilla con el icono del clima y la temperatura; a la
 * derecha la fecha en vertical; abajo una pastilla con la bateria; y un arco a la derecha que hace de segundero.
 *
 * Clima: del provider de la app de clima original (lo llena la app Clima). La ciudad es la ultima que se vio
 * en la app Clima (vista.xml legible, de mx.consultware.clima); si no hay, la casa.
 * Todo menos el arco vive en una capa RGB_565 que se recompone al cambiar el minuto, la bateria o el clima;
 * cada segundo solo se repinta la franja del arco (blit de la capa + 2 drawArc).
 */
public class PanelView extends CaraView {
    private static final int NARANJA = 0xFFF0913A, GRIS = 0xFF262628, TEXTO2 = 0xFFB8B8BC;

    private final Paint pHora = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTexto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPastilla = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLinea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pArco = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPista = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pIcono = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF(), ovalo = new RectF();
    private final Path curva = new Path(), p = new Path();
    private final Matrix giro = new Matrix();
    private final Handler handler = new Handler();
    private final IconoClima icono = new IconoClima(NARANJA);
    private final ClimaVisto clima = new ClimaVisto();

    private float cx, cy, s, radioArco, altoCifra, xCifras, largoCurva;
    private float arcoIni = -62, arcoTotal = 124;       // grados del arco de la derecha (0 = las 3)
    private int segundo, minutoMostrado = -1;
    private String hh = "", mm = "", fecha = "";
    private SimpleDateFormat fFecha;
    private Locale fLocale;

    // capa con todo lo que no es el arco
    private Bitmap capa;
    private Canvas lienzo;
    private boolean sucia = true;
    private String linea = "", textoBateria = "--";
    private float tamLinea;

    // datos externos
    private int bateria = -1;
    private boolean cargando;
    private String ciudad = "", temp = "", condicion = "";
    private int idClima = -1;
    private boolean registrado;

    private final BroadcastReceiver receptorBateria = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            int nivel = i.getIntExtra("level", -1), escala = i.getIntExtra("scale", 100); // EXTRA_* es API 5
            int b = (nivel < 0 || escala <= 0) ? -1 : Math.round(nivel * 100f / escala);
            boolean carga = i.getIntExtra("plugged", 0) != 0;
            if (b != bateria || carga != cargando) {
                bateria = b; cargando = carga;
                textoBateria = b >= 0 ? Integer.toString(b) : "--";
                ensuciar();
            }
        }
    };

    private final ContentObserver observador = new ContentObserver(handler) {
        @Override
        public void onChange(boolean propio) {
            if (!registrado) return;   // aviso que ya estaba en la cola al pausar
            // la app original borra la tabla y la llena fila por fila, con un aviso por fila: se espera a
            // que termine y se lee una sola vez
            handler.removeCallbacks(releer);
            handler.postDelayed(releer, 1500);
        }
    };

    private final Runnable releer = new Runnable() {
        public void run() {
            if (registrado) leerClima();
        }
    };

    private void ensuciar() {
        sucia = true;
        invalidate();
    }

    public PanelView(Context c) {
        super(c);
        pHora.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
        pHora.setTextSkewX(-0.22f);                       // cifras inclinadas
        pHora.setTextAlign(Paint.Align.LEFT);
        pTexto.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        pPastilla.setColor(GRIS);
        pLinea.setStyle(Paint.Style.STROKE);
        pLinea.setStrokeCap(Paint.Cap.ROUND);
        pLinea.setStrokeJoin(Paint.Join.ROUND);
        pArco.setStyle(Paint.Style.STROKE);
        pArco.setStrokeCap(Paint.Cap.ROUND);
        pPista.setStyle(Paint.Style.STROKE);
        pPista.setStrokeCap(Paint.Cap.ROUND);
        pPista.setColor(0xFF2C2C2E);
    }

    // ---------------------------------------------------------------- ciclo de vida

    @Override
    public void iniciar() {
        if (!registrado) {
            Context c = getContext();
            Intent b = c.registerReceiver(receptorBateria, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b != null) receptorBateria.onReceive(c, b);   // el ultimo estado llega pegado (sticky)
            try {
                c.getContentResolver().registerContentObserver(ClimaVisto.CLIMA, true, observador);
            } catch (RuntimeException e) { /* sin app de clima */ }
            registrado = true;
        }
        super.iniciar();   // alPaso(completo) lee el clima
    }

    @Override
    public void detener() {
        super.detener();
        handler.removeCallbacks(releer);
        if (registrado) {
            Context c = getContext();
            try { c.unregisterReceiver(receptorBateria); } catch (RuntimeException e) { /* ya estaba */ }
            c.getContentResolver().unregisterContentObserver(observador);
            registrado = false;
        }
    }

    /** Lee la ciudad vista en la app Clima y su condicion actual (ver ClimaVisto). */
    private void leerClima() {
        if (!clima.leer(getContext())) return;   // sin datos: se quedan los ultimos buenos
        ciudad = clima.ciudad;
        temp = clima.temp;
        condicion = clima.condicion;
        idClima = clima.id;
        prepararLinea();
        ensuciar();
    }

    /**
     * Texto de la curva y su tamaño. Termina antes de la segunda cifra de la hora (296 grados). Si no cabe sin
     * achicarse demasiado se quita la condicion (ya la dice el icono de la pastilla) y solo queda ciudad y grados.
     */
    private void prepararLinea() {
        if (s <= 0) return;
        float base = s * 0.062f, cabe = largoCurva - s * 0.03f;
        pTexto.setTextSize(base);
        String l;
        if (ciudad.length() == 0) l = "Sin datos del clima";
        else {
            l = ciudad + "  " + temp;
            if (condicion.length() > 0) {
                String completa = l + " · " + condicion;
                if (pTexto.measureText(completa) * 0.85f <= cabe) l = completa;
            }
        }
        float ancho = pTexto.measureText(l);
        linea = l;
        tamLinea = ancho > cabe ? base * cabe / ancho : base;
    }

    // ---------------------------------------------------------------- geometria y tiempo

    @Override
    protected void geometria(int w, int h) {
        s = Math.min(w, h);
        cx = w / 2f;
        cy = h / 2f;
        radioArco = s * 0.47f;
        ovalo.set(cx - radioArco, cy - radioArco, cx + radioArco, cy + radioArco);
        float grueso = Math.max(3f, s * 0.018f);
        pArco.setStrokeWidth(grueso);
        pPista.setStrokeWidth(grueso);
        // degradado del arco (en grados de pantalla, 0 = las 3): cafe arriba, naranja, blanco, azul abajo
        SweepGradient sg = new SweepGradient(cx, cy,
                new int[]{0xFF8A5A2E, 0xFFF0913A, 0xFFF4EEE6, 0xFF8EC5FF, 0xFF8EC5FF, 0xFF8A5A2E},
                new float[]{0f, 0.09f, 0.19f, 0.30f, 0.345f, 1f}); // el arco ocupa 124/360 = 0.344
        giro.setRotate(arcoIni, cx, cy);
        sg.setLocalMatrix(giro);
        pArco.setShader(sg);
        float rt = s * 0.40f;
        curva.reset();
        // de 204 a 296 grados: empieza arriba de la pastilla izquierda y termina antes de la segunda cifra
        // de la hora (su esquina superior derecha queda entre 303 y 311 grados)
        curva.addArc(new RectF(cx - rt, cy - rt, cx + rt, cy + rt), 204, 92);
        largoCurva = (float) (rt * Math.toRadians(92));
        // cifras: dos renglones de alto ~0.30 s
        altoCifra = s * 0.30f;
        pHora.setTextSize(100);
        android.graphics.Rect b = new android.graphics.Rect();
        pHora.getTextBounds("08", 0, 2, b);
        pHora.setTextSize(100f * altoCifra / Math.max(1, b.height()));
        xCifras = cx - pHora.measureText("00") / 2f - s * 0.005f;
        if (capa != null) capa.recycle();
        capa = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        lienzo = new Canvas(capa);
        prepararLinea();
        sucia = true;
        minutoMostrado = -1;
    }

    @Override
    protected void alPaso(long ahora, boolean completo) {
        if (s <= 0) return;
        int h = cal.get(Calendar.HOUR_OF_DAY), m = cal.get(Calendar.MINUTE);
        int segAnterior = segundo;
        segundo = cal.get(Calendar.SECOND);
        int clave = cal.get(Calendar.DAY_OF_YEAR) * 1440 + h * 60 + m;
        if (completo || clave != minutoMostrado) {
            minutoMostrado = clave;
            if (!DateFormat.is24HourFormat(getContext())) { h = h % 12; if (h == 0) h = 12; }
            hh = (h < 10 ? "0" : "") + h;
            mm = (m < 10 ? "0" : "") + m;
            Locale loc = Locale.getDefault();
            if (fFecha == null || !loc.equals(fLocale)) { fFecha = new SimpleDateFormat("MMM d"); fLocale = loc; }
            fFecha.setTimeZone(cal.getTimeZone());
            fecha = fFecha.format(cal.getTime());
            sucia = true;
            if (completo || m % 5 == 0) leerClima();  // red de seguridad si el observador no avisa
            invalidate();
        } else if (segundo != segAnterior) {
            // solo la franja derecha del arco
            invalidate((int) (cx + radioArco * 0.42f) - 4, (int) (cy - radioArco) - 4,
                    (int) (cx + radioArco) + 6, (int) (cy + radioArco) + 4);
        }
    }

    @Override
    protected long retardo(long ahora) {
        return 1000 - (ahora % 1000) + 5;
    }

    // ---------------------------------------------------------------- dibujo

    @Override
    protected void onDraw(Canvas c) {
        if (s <= 0 || capa == null) { c.drawColor(Color.BLACK); return; }
        if (sucia) { componer(lienzo); sucia = false; }
        c.drawBitmap(capa, 0, 0, null);
        arco(c);
    }

    /** Todo lo que no es el arco; solo cambia por minuto, bateria o clima. */
    private void componer(Canvas c) {
        c.drawColor(Color.BLACK);
        textoArriba(c);
        // hora; los minutos dejan ~3 px sobre la pastilla de la bateria
        float base1 = cy - s * 0.035f, base2 = base1 + altoCifra + s * 0.06f;
        pHora.setColor(0xFFF2F2F4);
        c.drawText(hh, xCifras, base1, pHora);
        pHora.setColor(NARANJA);
        c.drawText(mm, xCifras, base2, pHora);
        pastillaClima(c);
        fechaDerecha(c);
        pastillaBateria(c);
    }

    private void arco(Canvas c) {
        c.drawArc(ovalo, arcoIni, arcoTotal, false, pPista);
        float lleno = arcoTotal * (segundo + 1) / 60f;
        c.drawArc(ovalo, arcoIni, lleno, false, pArco);
    }

    private void textoArriba(Canvas c) {
        pTexto.setTextSize(tamLinea);
        pTexto.setColor(0xFFE6E6EA);
        pTexto.setTextAlign(Paint.Align.LEFT);
        c.drawTextOnPath(linea, curva, s * 0.02f, s * 0.022f, pTexto);
    }

    private void pastillaClima(Canvas c) {
        // un poco abajo del centro: deja lugar arriba para que la curva de la ciudad empiece antes
        float x0 = s * 0.075f, x1 = s * 0.215f, y0 = cy - s * 0.13f, y1 = cy + s * 0.25f;
        r.set(x0, y0, x1, y1);
        c.drawRoundRect(r, (x1 - x0) / 2, (x1 - x0) / 2, pPastilla);
        float xm = (x0 + x1) / 2;
        miniClima(c, idClima, xm, y0 + (x1 - x0) * 0.62f, s * 0.045f, 0xFFF2F2F4);
        // temperatura en vertical, leyendo de arriba hacia abajo
        c.save();
        float yt = y0 + s * 0.235f;
        c.rotate(90, xm, yt);
        pTexto.setTextAlign(Paint.Align.CENTER);
        pTexto.setTextSize(s * 0.085f);
        pTexto.setColor(Color.WHITE);
        c.drawText(temp.length() > 0 ? temp : "--", xm, yt + s * 0.03f, pTexto);
        c.restore();
    }

    private void fechaDerecha(Canvas c) {
        float x = s * 0.83f, y = cy - s * 0.05f;
        c.save();
        c.rotate(90, x, y);
        pTexto.setTextAlign(Paint.Align.CENTER);
        pTexto.setTextSize(s * 0.075f);
        pTexto.setColor(0xFFF2F2F4);
        float ancho = pTexto.measureText(fecha), ic = s * 0.05f, sep = s * 0.025f;
        float x0 = x - (ancho + ic + sep) / 2;
        // icono de calendario (girado con el texto)
        pLinea.setColor(0xFFF2F2F4);
        pLinea.setStrokeWidth(Math.max(1.2f, s * 0.007f));
        r.set(x0, y - ic * 0.85f, x0 + ic, y + ic * 0.1f);
        c.drawRoundRect(r, ic * 0.15f, ic * 0.15f, pLinea);
        c.drawLine(x0, y - ic * 0.6f, x0 + ic, y - ic * 0.6f, pLinea);
        c.drawText(fecha, x0 + ic + sep + ancho / 2, y, pTexto);
        c.restore();
    }

    private void pastillaBateria(Canvas c) {
        float y0 = s * 0.845f, y1 = s * 0.955f, x0 = cx - s * 0.20f, x1 = cx + s * 0.20f;
        r.set(x0, y0, x1, y1);
        c.drawRoundRect(r, (y1 - y0) / 2, (y1 - y0) / 2, pPastilla);
        float ym = (y0 + y1) / 2;
        pTexto.setTextAlign(Paint.Align.RIGHT);
        pTexto.setTextSize(s * 0.075f);
        pTexto.setColor(Color.WHITE);
        c.drawText(textoBateria, cx + s * 0.005f, ym + s * 0.027f, pTexto);
        // pila vertical con el nivel
        float bw = s * 0.032f, bh = s * 0.058f, bx = cx + s * 0.04f, by = ym - bh / 2;
        int col = cargando ? 0xFF7CD67A : (bateria >= 0 && bateria <= 15 ? 0xFFFF5A4E : Color.WHITE);
        pLinea.setColor(col);
        pLinea.setStrokeWidth(Math.max(1.2f, s * 0.006f));
        r.set(bx, by, bx + bw, by + bh);
        c.drawRoundRect(r, bw * 0.2f, bw * 0.2f, pLinea);
        pIcono.setColor(col);
        c.drawRect(bx + bw * 0.3f, by - bh * 0.1f, bx + bw * 0.7f, by, pIcono);
        if (bateria > 0) {
            float lleno = (bh - 4) * Math.min(100, bateria) / 100f;
            c.drawRect(bx + 2, by + bh - 2 - lleno, bx + bw - 2, by + bh - 2, pIcono);
        }
        // chevron ">"
        pLinea.setColor(0xFF7A7A80);
        float vx = cx + s * 0.13f, va = s * 0.022f;
        c.drawLine(vx, ym - va, vx + va * 0.8f, ym, pLinea);
        c.drawLine(vx + va * 0.8f, ym, vx, ym + va, pLinea);
    }

    /** Icono pequeño segun el weatherId de la app original (0..12). */
    private void miniClima(Canvas c, int id, float x, float y, float rr, int color) {
        icono.dibujar(c, id, x, y, rr, color);
    }
}
