package mx.consultware.caratulas;

import android.graphics.Path;
import android.graphics.RectF;

/**
 * Digitos 0-9 de trazo fino, dibujados con lineas y arcos (Android 1.6 no trae fuentes delgadas).
 * Cada digito vive en una caja de ANCHO x ALTO unidades; se dibuja con trazo (stroke), no relleno.
 * Los angulos de Path.arcTo van en grados, en sentido horario, con 0 = derecha y 270 = arriba.
 */
public final class Digitos {
    public static final float ANCHO = 60f;
    public static final float ALTO = 100f;

    private static final Path[] CACHE = new Path[10];

    private Digitos() {}

    public static Path de(int d) {
        if (CACHE[d] == null) CACHE[d] = crear(d);
        return CACHE[d];
    }

    private static Path crear(int d) {
        Path p = new Path();
        switch (d) {
            case 0:
                // estadio: arco superior, lados rectos, arco inferior
                p.moveTo(0, 30);
                p.arcTo(new RectF(0, 0, 60, 60), 180, 180, false);
                p.lineTo(60, 70);
                p.arcTo(new RectF(0, 40, 60, 100), 0, 180, false);
                p.close();
                break;
            case 1:
                p.moveTo(14, 20);
                p.lineTo(38, 0);
                p.lineTo(38, 100);
                break;
            case 2:
                p.arcTo(new RectF(2, 0, 58, 56), 185, 220, true);
                p.lineTo(1, 100);
                p.lineTo(60, 100);
                break;
            case 3:
                p.arcTo(new RectF(5, 0, 55, 48), 200, 250, true);
                p.arcTo(new RectF(1, 48, 59, 100), 270, 250, false);
                break;
            case 4:
                p.moveTo(46, 100);
                p.lineTo(46, 0);
                p.lineTo(0, 68);
                p.lineTo(60, 68);
                break;
            case 5:
                p.moveTo(55, 0);
                p.lineTo(9, 0);
                p.lineTo(5, 47);
                p.arcTo(new RectF(0, 38, 60, 100), 215, 305, false);
                break;
            case 6:
                p.moveTo(47, 0);
                p.quadTo(2, 26, 0, 70);
                p.addOval(new RectF(0, 40, 60, 100), Path.Direction.CW);
                break;
            case 7:
                p.moveTo(0, 0);
                p.lineTo(60, 0);
                p.lineTo(18, 100);
                break;
            case 8:
                p.addOval(new RectF(5, 0, 55, 46), Path.Direction.CW);
                p.addOval(new RectF(0, 46, 60, 100), Path.Direction.CW);
                break;
            default: // 9: el 6 girado
                p.addOval(new RectF(0, 0, 60, 60), Path.Direction.CW);
                p.moveTo(60, 30);
                p.quadTo(58, 74, 13, 100);
                break;
        }
        return p;
    }
}
