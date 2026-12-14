package mx.consultware.caratulas;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.text.format.DateFormat;

import java.text.SimpleDateFormat;
import java.util.Calendar;

/**
 * Caratula "Anillo": un anillo de progreso radial. Desde las 12, el anillo se llena en el sentido del reloj
 * hasta el minuto actual con un degradado que va de indigo oscuro a rosa; en la cabeza del progreso hay
 * una bolita blanca con el minuto y un brillo. La hora va en grande en el circulo negro del centro.
 * Fecha arriba; AM/PM abajo (o el dia de la semana en 24 h). Un redibujo completo por minuto.
 */
public class AnilloView extends CaraView {
    private final Paint pPista = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pArco = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Matrix mGiro = new Matrix();
    private final RectF ovalo = new RectF();
    private final Paint pPunta = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float barrido;          // grados llenos del anillo (minuto * 6)
    private float radioAnillo, grosor;
    private final Paint pBrillo = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint pSombra = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint pNegro = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pHora = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pMinBola = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint pMin = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTexto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect caja = new Rect();
    private final Matrix mBrillo = new Matrix();
    private RadialGradient brillo;
    private float limiteHora;       // radio máximo de las esquinas de la hora (no toca la bolita)

    private float cx, cy, radio, radioCentro, orbita, radioMin, altoHora, maxAnchoHora;
    private int minutoMostrado = -1;
    private String hora = "", minuto = "", fecha = "", abajo = "";
    private float mx, my;           // centro de la bolita del minuto
    private float horaX, horaY;     // origen del texto de la hora (centrado por su tinta)
    private float fechaY, abajoY;   // lineas base de los textos, puestas por su tinta real
    private SimpleDateFormat fFecha, fDia;

    public AnilloView(Context c) {
        super(c);
        Typeface negrita = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
        pNegro.setColor(0xFF07050C);
        pHora.setColor(Color.WHITE);
        pHora.setTypeface(negrita);
        pHora.setTextAlign(Paint.Align.LEFT);
        pMin.setColor(0xFF111111);
        pMin.setTypeface(negrita);
        pMin.setTextAlign(Paint.Align.CENTER);
        pTexto.setColor(Color.WHITE);
        pTexto.setTypeface(negrita);
        pTexto.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void geometria(int w, int h) {
        float s = Math.min(w, h);
        cx = w / 2f;
        cy = h / 2f;
        radio = s * 0.49f;
        radioCentro = radio * 0.44f;
        // La bolita gira entre la hora y los textos: llega hasta 0.83 del radio; la fecha y el AM/PM se
        // colocan por su tinta fuera de ese camino (alPaso).
        // En las diagonales, la hora se limita a un circulo que la bolita no alcanza.
        // anillo: de la orilla del circulo negro (0.44) a la orilla (1.0); la bolita va en su linea media
        grosor = radio - radioCentro;
        radioAnillo = (radio + radioCentro) / 2f;
        radioMin = radio * 0.11f;
        orbita = radioAnillo;
        limiteHora = orbita - radioMin - Math.max(2f, s * 0.008f);
        ovalo.set(cx - radioAnillo, cy - radioAnillo, cx + radioAnillo, cy + radioAnillo);
        pArco.setStyle(Paint.Style.STROKE);
        pArco.setStrokeWidth(grosor);
        pArco.setStrokeCap(Paint.Cap.BUTT); // las puntas redondas se pintan aparte (ver onDraw)
        // pista (la parte del anillo que falta por llenar)
        pPista.setColor(0xFF120B26);
        // la orilla exterior se oscurece un poco: da volumen al anillo
        pSombra.setShader(new RadialGradient(cx, cy, radio,
                new int[]{0x00000000, 0x00000000, 0x73000000}, new float[]{0f, 0.62f, 1f},
                Shader.TileMode.CLAMP));
        // SweepGradient empieza a las 3: se gira -90 grados para que empiece a las 12
        mGiro.setRotate(-90, cx, cy);
        pMinBola.setShader(new RadialGradient(-radioMin * 0.35f, -radioMin * 0.40f, radioMin * 1.5f,
                new int[]{0xFFFFFFFF, 0xFFF1EEF6, 0xFFB9B2C6}, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        pMin.setTextSize(radioMin * 1.05f);
        pTexto.setTextSize(s * 0.07f);
        brillo = new RadialGradient(0, 0, radio * 0.70f,
                new int[]{0xCCF6B3EA, 0x66C77DE0, 0x00A05AD8}, new float[]{0f, 0.40f, 1f},
                Shader.TileMode.CLAMP);
        pBrillo.setShader(brillo);
        // La hora asoma por arriba y abajo del circulo negro
        altoHora = radioCentro * 2.2f;
        maxAnchoHora = radioCentro * 2.1f;
        minutoMostrado = -1;
    }

    @Override
    protected void alPaso(long ahora, boolean completo) {
        if (radio <= 0) return;
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int m = cal.get(Calendar.MINUTE);
        int clave = cal.get(Calendar.DAY_OF_YEAR) * 1440 + h * 60 + m;
        if (!completo && clave == minutoMostrado) return;
        minutoMostrado = clave;
        boolean veinticuatro = DateFormat.is24HourFormat(getContext());
        if (fFecha == null || completo) {
            // en el idioma del reloj ("Dec 14" / "14 dic"); se rehace si cambia la zona u hora
            fFecha = new SimpleDateFormat("MMM d");
            fDia = new SimpleDateFormat("EEE");
        }
        fFecha.setTimeZone(cal.getTimeZone());
        fDia.setTimeZone(cal.getTimeZone());
        fecha = fFecha.format(cal.getTime());
        if (veinticuatro) {
            hora = Integer.toString(h);
            abajo = fDia.format(cal.getTime()).toUpperCase();
        } else {
            int h12 = h % 12;
            hora = Integer.toString(h12 == 0 ? 12 : h12);
            abajo = h < 12 ? "AM" : "PM";
        }
        minuto = (m < 10 ? "0" : "") + m;
        double a = Math.toRadians(m * 6);
        mx = cx + (float) Math.sin(a) * orbita;
        my = cy - (float) Math.cos(a) * orbita;
        // degradado del progreso: siempre de oscuro (a las 12) a rosa (en la cabeza), sea cual sea el minuto
        barrido = m * 6f;
        float f = Math.max(0.001f, m / 60f);
        SweepGradient sg = new SweepGradient(cx, cy,
                new int[]{0xFF1C1150, 0xFF3A1A9E, 0xFF7B2FD8, 0xFFD25FE6, 0xFFD25FE6},
                new float[]{0f, f * 0.35f, f * 0.72f, f, 1f});
        sg.setLocalMatrix(mGiro);
        pArco.setShader(sg);
        // brillo rosado sobre la bolita del minuto (el mismo degradado, solo se mueve)
        mBrillo.setTranslate(mx, my);
        brillo.setLocalMatrix(mBrillo);
        // tamaño de la hora: por alto, y si no cabe a lo ancho ("12", "23") se encoge
        pHora.setTextSize(100);
        pHora.getTextBounds("8", 0, 1, caja);
        float tam = 100f * altoHora / Math.max(1, caja.height());
        pHora.setTextSize(tam);
        float ancho = pHora.measureText(hora);
        if (ancho > maxAnchoHora) { tam = tam * maxAnchoHora / ancho; pHora.setTextSize(tam); }
        // la hora se centra por su tinta: sus esquinas quedan a media diagonal del centro
        pHora.getTextBounds(hora, 0, hora.length(), caja);
        float diag = (float) Math.sqrt(caja.width() * caja.width() + caja.height() * caja.height()) / 2f;
        if (diag > limiteHora) pHora.setTextSize(tam * limiteHora / diag);
        pHora.getTextBounds(hora, 0, hora.length(), caja);
        horaX = cx - caja.exactCenterX();
        horaY = cy - caja.exactCenterY();
        // Fecha y AM/PM por su tinta real (descendentes de "Aug", acentos de "SÁB"): siempre a 2 px o mas
        // fuera del camino de la bolita, sin salirse de la pantalla.
        float libre = orbita + radioMin + Math.max(2f, Math.min(getWidth(), getHeight()) * 0.008f);
        pTexto.getTextBounds(fecha, 0, fecha.length(), caja);
        fechaY = Math.max(1 - caja.top, cy - libre - caja.bottom);
        pTexto.getTextBounds(abajo, 0, abajo.length(), caja);
        abajoY = Math.min(getHeight() - 1 - caja.bottom, cy + libre - caja.top);
        invalidate();
    }

    @Override
    protected long retardo(long ahora) {
        return 60000 - (ahora % 60000) + 20;
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(Color.BLACK);
        if (radio <= 0) return;
        c.drawCircle(cx, cy, radio, pPista);
        // Puntas redondas como en los anillos de actividad. No se usa Cap.ROUND: con SweepGradient la punta
        // del inicio tomaria el color del final. El inicio es un circulo oscuro a las 12 (el arco tapa su
        // mitad derecha) y la cabeza un circulo rosa encima de todo, que cerca de :59 pasa sobre el inicio.
        float rp = grosor / 2f;
        pPunta.setColor(0xFF1C1150);
        c.drawCircle(cx, cy - radioAnillo, rp, pPunta);
        if (barrido > 0) c.drawArc(ovalo, -90, barrido, false, pArco);
        pPunta.setColor(0xFFD25FE6);
        c.drawCircle(mx, my, rp, pPunta);
        c.drawCircle(cx, cy, radio, pSombra);
        c.drawCircle(cx, cy, radio, pBrillo);
        c.drawCircle(cx, cy, radioCentro, pNegro);

        c.drawText(hora, horaX, horaY, pHora);

        // bolita del minuto
        c.save();
        c.translate(mx, my);
        c.drawCircle(0, 0, radioMin, pMinBola);
        pMin.getTextBounds(minuto, 0, minuto.length(), caja);
        c.drawText(minuto, 0, -caja.exactCenterY(), pMin);
        c.restore();

        c.drawText(fecha, cx, fechaY, pTexto);
        c.drawText(abajo, cx, abajoY, pTexto);
    }
}
