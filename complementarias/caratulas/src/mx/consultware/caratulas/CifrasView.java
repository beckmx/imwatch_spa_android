package mx.consultware.caratulas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Calendar;

/**
 * Caratula "Cifras": las cifras 12, 9, 3 y 6 en un estilo extendido y geometrico (mas anchas que altas,
 * esquinas redondeadas), llenando la pantalla con un degradado de azul a rosa, y encima manecillas
 * blancas con un filete azul y un segundero azul fino.
 *
 * Las cifras se dibujan con Path (Android 1.6 no trae fuentes asi) en un Bitmap RGB_565 que se arma una
 * sola vez; cada segundo solo se compone ese Bitmap con las manecillas.
 */
public class CifrasView extends CaraView {
    // Caja de una cifra: ANCHO x ALTO unidades, trazo de GROSOR, radio de las esquinas (linea media) RADIO
    private static final float ALTO = 60f, ANCHO = 96f, ANCHO_1 = 42f, GROSOR = 14f, RADIO = 15f;
    private static final int AZUL = 0xFF3F7BFF;

    private final Paint pCifra = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint pMano = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSombra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFilete = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSeg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPunto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSegFondo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBmp = new Paint();

    private Bitmap fondo;
    private float cx, cy, s;
    private float angH, angM, angS;      // grados, 0 = 12 en punto
    private int minutoMostrado = -1;

    public CifrasView(Context c) {
        super(c);
        pCifra.setStyle(Paint.Style.STROKE);
        pCifra.setStrokeJoin(Paint.Join.ROUND);
        pCifra.setStrokeCap(Paint.Cap.BUTT);
        for (Paint p : new Paint[]{pMano, pSombra, pFilete, pSeg, pSegFondo}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
        }
        pMano.setColor(Color.WHITE);
        pSombra.setColor(0x66000000);
        pFilete.setColor(AZUL);
        pSeg.setColor(AZUL);
        pSegFondo.setColor(0xB0101024);
    }

    @Override
    protected void geometria(int w, int h) {
        s = Math.min(w, h);
        cx = w / 2f;
        cy = h / 2f;
        if (fondo != null) fondo.recycle();
        fondo = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(fondo);
        c.drawColor(Color.BLACK);

        // Tres renglones que casi llenan la pantalla: 12 arriba, 9 y 3 al medio (tocando las orillas), 6 abajo.
        float alto = s * 0.295f, esc = alto / ALTO;
        float hueco = (h - 3 * alto) / 4f;
        float y1 = hueco, y2 = y1 + alto + hueco, y3 = y2 + alto + hueco;
        float anchoPx = ANCHO * esc, ancho1Px = ANCHO_1 * esc, sep = s * 0.03f;
        // degradado casi horizontal: azul a la izquierda, rosa a la derecha (un poco mas rosa abajo)
        pCifra.setShader(new LinearGradient(0, 0, w, h * 0.45f,
                new int[]{0xFF3E78D6, 0xFF8A78D2, 0xFFC981C9, 0xFFDA8FC0},
                new float[]{0f, 0.40f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        pCifra.setStrokeWidth(GROSOR * esc);

        float x12 = (w - (ancho1Px + sep + anchoPx)) / 2f;
        cifra(c, '1', x12, y1, esc);
        cifra(c, '2', x12 + ancho1Px + sep, y1, esc);
        float margen = (w - 2 * anchoPx - sep) / 2f;
        cifra(c, '9', margen, y2, esc);
        cifra(c, '3', w - margen - anchoPx, y2, esc);
        cifra(c, '6', (w - anchoPx) / 2f, y3, esc);

        // manecillas
        pMano.setStrokeWidth(Math.max(4f, s * 0.034f));
        pSombra.setStrokeWidth(Math.max(5f, s * 0.042f));
        pFilete.setStrokeWidth(Math.max(1.5f, s * 0.009f));
        pSeg.setStrokeWidth(Math.max(1f, s * 0.006f));
        pSegFondo.setStrokeWidth(pSeg.getStrokeWidth() + Math.max(2f, s * 0.008f));
        minutoMostrado = -1;
    }

    /** Dibuja una cifra con su esquina superior izquierda en (x, y); trazos en la linea media de la caja. */
    private void cifra(Canvas c, char d, float x, float y, float esc) {
        float g = GROSOR / 2f, r = RADIO;
        float x0 = g, x1 = ANCHO - g, y0 = g, y1 = ALTO - g, ym = ALTO / 2f;
        float rb = Math.min(r, (ym - y0) / 2f); // radio que cabe en media altura (ojos del 9/6, arriba del 2)
        Path p = new Path();
        RectF o = new RectF();
        switch (d) {
            case '1': {
                float xb = ANCHO_1 - g;
                p.moveTo(x0, y0 + 6);           // banderita arriba a la izquierda
                p.lineTo(xb - r, y0);
                p.lineTo(xb, y0);
                p.lineTo(xb, y1 + g);           // el palo baja hasta la orilla
                break;
            }
            case '2':
                p.moveTo(x0 - g, y0);
                p.lineTo(x1 - rb, y0);
                o.set(x1 - 2 * rb, y0, x1, y0 + 2 * rb); p.arcTo(o, 270, 90);
                p.lineTo(x1, ym - rb);
                o.set(x1 - 2 * rb, ym - 2 * rb, x1, ym); p.arcTo(o, 0, 90);
                p.lineTo(x0 + r, ym);
                o.set(x0, ym, x0 + 2 * r, ym + 2 * r); p.arcTo(o, 270, -90);
                p.lineTo(x0, y1);
                p.lineTo(x1 + g, y1);
                break;
            case '3':
                p.moveTo(x0 - g, y0);
                p.lineTo(x1 - r, y0);
                o.set(x1 - 2 * r, y0, x1, y0 + 2 * r); p.arcTo(o, 270, 90);
                p.lineTo(x1, y1 - r);
                o.set(x1 - 2 * r, y1 - 2 * r, x1, y1); p.arcTo(o, 0, 90);
                p.lineTo(x0 - g, y1);
                p.moveTo(ANCHO * 0.30f, ym);
                p.lineTo(x1, ym);
                break;
            case '9':
                // ojo de arriba (rectangulo redondeado) y la cola baja por la derecha hasta la base
                o.set(x0, y0, x1, ym);
                p.addRoundRect(o, rb, rb, Path.Direction.CW);
                p.moveTo(x1, ym - rb);
                p.lineTo(x1, y1 - r);
                o.set(x1 - 2 * r, y1 - 2 * r, x1, y1); p.arcTo(o, 0, 90);
                p.lineTo(x0 - g, y1);
                break;
            case '6':
                o.set(x0, ym, x1, y1);
                p.addRoundRect(o, rb, rb, Path.Direction.CW);
                p.moveTo(x0, ym + rb);
                p.lineTo(x0, y0 + r);
                o.set(x0, y0, x0 + 2 * r, y0 + 2 * r); p.arcTo(o, 180, 90);
                p.lineTo(x1 + g, y0);
                break;
            default:
                return;
        }
        c.save();
        c.translate(x, y);
        c.scale(esc, esc);
        // el degradado esta en coordenadas de pantalla: se compensa la traslacion y escala del canvas
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setTranslate(-x, -y);
        m.postScale(1 / esc, 1 / esc);
        pCifra.getShader().setLocalMatrix(m);
        c.drawPath(p, pCifra);
        c.restore();
    }

    @Override
    protected void alPaso(long ahora, boolean completo) {
        if (fondo == null) return;
        int h = cal.get(Calendar.HOUR_OF_DAY) % 12, m = cal.get(Calendar.MINUTE), sg = cal.get(Calendar.SECOND);
        angS = sg * 6f;
        int clave = cal.get(Calendar.DAY_OF_YEAR) * 1440 + cal.get(Calendar.HOUR_OF_DAY) * 60 + m;
        if (completo || clave != minutoMostrado) {
            minutoMostrado = clave;
            angM = m * 6f + sg * 0.1f;
            angH = h * 30f + m * 0.5f;
        } else {
            angM = m * 6f + sg * 0.1f;   // el minutero avanza un poco cada segundo (como uno mecanico)
        }
        invalidate();
    }

    @Override
    protected long retardo(long ahora) {
        return 1000 - (ahora % 1000) + 5;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (fondo == null) { c.drawColor(Color.BLACK); return; }
        c.drawBitmap(fondo, 0, 0, pBmp);
        float d = Math.max(1.5f, s * 0.008f);   // desplazamiento de la sombra
        mano(c, angH, s * 0.26f, d);
        mano(c, angM, s * 0.40f, d);
        // segundero: fino, con cola
        // segundero con un contorno oscuro: el azul se parece al lado azul del degradado
        c.save();
        c.rotate(angS, cx, cy);
        c.drawLine(cx, cy + s * 0.08f, cx, cy - s * 0.44f, pSegFondo);
        c.drawLine(cx, cy + s * 0.08f, cx, cy - s * 0.44f, pSeg);
        c.restore();
        pPunto.setColor(Color.WHITE);
        c.drawCircle(cx, cy, s * 0.028f, pPunto);
        pPunto.setColor(AZUL);
        c.drawCircle(cx, cy, s * 0.014f, pPunto);
    }

    /** Manecilla: un tallo fino desde el centro y luego una barra redondeada con un filete azul. */
    private void mano(Canvas c, float ang, float largo, float d) {
        float tallo = largo * 0.22f;
        // sombra (ayuda a leerla encima de las cifras); se desplaza en pantalla ANTES de girar, asi siempre
        // cae hacia abajo a la derecha
        c.save();
        c.translate(d, d);
        c.rotate(ang, cx, cy);
        c.drawLine(cx, cy - tallo, cx, cy - largo, pSombra);
        c.restore();
        c.save();
        c.rotate(ang, cx, cy);
        float g = pMano.getStrokeWidth();
        pMano.setStrokeWidth(g * 0.45f);
        c.drawLine(cx, cy, cx, cy - tallo, pMano);
        pMano.setStrokeWidth(g);
        c.drawLine(cx, cy - tallo, cx, cy - largo, pMano);
        c.drawLine(cx, cy - tallo - largo * 0.12f, cx, cy - largo * 0.90f, pFilete);
        c.restore();
    }
}
