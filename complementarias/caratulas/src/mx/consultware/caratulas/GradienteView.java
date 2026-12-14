package mx.consultware.caratulas;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.format.DateFormat;

import java.util.Calendar;

/**
 * Caratula digital: horas en degradado amarillo a naranja, minutos en plateado a gris, trazo fino.
 * El segundero es un punto que recorre el borde de la pantalla (una vuelta por minuto).
 * Avanza una vez por segundo y solo repinta el punto; el redibujo completo es al cambiar el minuto.
 */
public class GradienteView extends CaraView {
    private final Paint pHoras = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pMin = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPunto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pHalo = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final int[] digitos = new int[4];
    private int minutoMostrado = -1;
    private float escala, alto, ancho, sep, top;
    private final float[] x = new float[4];

    private PathMeasure borde;
    private float largoBorde, radioPunto;
    private final float[] pos = new float[2];
    private float puntoX = -100, puntoY = -100;
    private final float[] sucio = new float[4];

    public GradienteView(Context c) {
        super(c);
        for (Paint p : new Paint[]{pHoras, pMin}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        // El degradado va en unidades del digito (0..ALTO): cada digito lo hereda al trasladarse
        pHoras.setShader(new LinearGradient(0, 0, 0, Digitos.ALTO,
                new int[]{0xFFFFE680, 0xFFFFC02E, 0xFFFF7A12}, new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));
        pMin.setShader(new LinearGradient(0, 0, 0, Digitos.ALTO,
                new int[]{0xFFFFFFFF, 0xFFD3D6DB, 0xFF7E838B}, new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));
        pPunto.setColor(0xFFFFA733);
        pHalo.setColor(0x55FF8A1A);
    }

    @Override
    protected void geometria(int w, int h) {
        float s = Math.min(w, h);
        radioPunto = Math.max(2.5f, s * 0.017f);
        // los 4 digitos caben dentro del recorrido del punto (y de su halo) con margen
        float hueco = s * 0.085f;
        sep = s * 0.035f;
        float libre = w - 2 * (radioPunto + 1 + radioPunto * 2.8f + 3);
        alto = Math.min(s * 0.30f, (libre - 2 * sep - hueco) / (4 * Digitos.ANCHO / Digitos.ALTO));
        escala = alto / Digitos.ALTO;
        ancho = Digitos.ANCHO * escala;
        float total = 4 * ancho + 2 * sep + hueco;
        float x0 = (w - total) / 2f;
        x[0] = x0;
        x[1] = x0 + ancho + sep;
        x[2] = x[1] + ancho + hueco;
        x[3] = x[2] + ancho + sep;
        top = (h - alto) / 2f;
        float trazo = Math.max(1.6f, s * 0.0125f) / escala;
        pHoras.setStrokeWidth(trazo);
        pMin.setStrokeWidth(trazo);

        // Recorrido del punto: rectangulo redondeado pegado al borde, empieza arriba al centro
        float m = radioPunto + 1, rc = s * 0.17f;
        float l = m, t = m, r = w - m, b = h - m;
        Path p = new Path();
        p.moveTo(w / 2f, t);
        p.lineTo(r - rc, t);
        p.arcTo(new RectF(r - 2 * rc, t, r, t + 2 * rc), 270, 90, false);
        p.lineTo(r, b - rc);
        p.arcTo(new RectF(r - 2 * rc, b - 2 * rc, r, b), 0, 90, false);
        p.lineTo(l + rc, b);
        p.arcTo(new RectF(l, b - 2 * rc, l + 2 * rc, b), 90, 90, false);
        p.lineTo(l, t + rc);
        p.arcTo(new RectF(l, t, l + 2 * rc, t + 2 * rc), 180, 90, false);
        p.close();
        borde = new PathMeasure(p, false);
        largoBorde = borde.getLength();
        pHalo.setShader(new RadialGradient(0, 0, radioPunto * 2.6f,
                0x88FF8A1A, 0x00FF8A1A, Shader.TileMode.CLAMP));
        minutoMostrado = -1;
    }

    @Override
    protected void alPaso(long ahora, boolean completo) {
        if (borde == null) return;
        int hora = cal.get(Calendar.HOUR_OF_DAY);
        int min = cal.get(Calendar.MINUTE);
        int seg = cal.get(Calendar.SECOND);
        vaciar(sucio);
        float margen = radioPunto * 2.8f;
        unir(sucio, puntoX - margen, puntoY - margen, puntoX + margen, puntoY + margen);
        borde.getPosTan(largoBorde * seg / 60f, pos, null);
        puntoX = pos[0];
        puntoY = pos[1];
        unir(sucio, puntoX - margen, puntoY - margen, puntoX + margen, puntoY + margen);

        int clave = hora * 60 + min;
        if (completo || clave != minutoMostrado) {
            minutoMostrado = clave;
            // is24HourFormat lee Settings (asigna objetos): solo al cambiar el minuto. Cambiar
            // el formato en Ajustes manda ACTION_TIME_CHANGED, que llega como completo=true.
            if (!DateFormat.is24HourFormat(getContext())) {
                hora = hora % 12;
                if (hora == 0) hora = 12;
            }
            digitos[0] = hora / 10;
            digitos[1] = hora % 10;
            digitos[2] = min / 10;
            digitos[3] = min % 10;
            invalidate();
        } else {
            invalidar(sucio);
        }
    }

    @Override
    protected long retardo(long ahora) {
        return 1000 - (ahora % 1000) + 5;
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(Color.BLACK);
        if (borde == null) return;
        for (int i = 0; i < 4; i++) {
            c.save();
            c.translate(x[i], top);
            c.scale(escala, escala);
            c.drawPath(Digitos.de(digitos[i]), i < 2 ? pHoras : pMin);
            c.restore();
        }
        c.save();
        c.translate(puntoX, puntoY);
        c.drawCircle(0, 0, radioPunto * 2.6f, pHalo);
        c.restore();
        c.drawCircle(puntoX, puntoY, radioPunto, pPunto);
    }
}
