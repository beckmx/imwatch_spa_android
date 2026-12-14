// Correa para el i'm Watch, para imprimir en TPU 95A acostada (cara de la piel abajo).
// Paramétrica: OpenSCAD 2021.01 o posterior. También se ajusta desde el Customizer.
//
// Herrajes originales (medidos por el usuario):
//   - 2 pasadores de resorte de 37 mm de largo y 1,8 mm de diámetro: unen la correa a la caja.
//   - 2 eslabones de aluminio de 33,2 x 5,64 mm (entre la caja y la goma). Esta correa NO los usa:
//     el nudillo del extremo del reloj ocupa su lugar con casi el mismo ancho y alto.
//   - hebilla: marco de 35,5 mm por fuera y 31,2 mm por dentro; lengüeta de 8 mm de ancho y 10 mm.
//   - presilla: rectángulo de 34 x 10 x 10 mm.
//
// Cierres (parámetro "cierre"):
//   "boton"   básica, sin hebilla: dos botones en el tramo corto entran en los agujeros del
//             tramo largo; la cola del tramo largo queda encima del corto y la sujeta una
//             presilla (la impresa, pieza "presilla", o la original si le caben los botones).
//   "hebilla" usa la hebilla y la presilla originales: el tramo corto termina en un nudillo
//             para la barra de la hebilla; el tramo largo lleva ranuras para la lengüeta.
//
// Piezas (parámetro "pieza"): "corta", "larga", "juego" (las dos), "prueba" (tira de ajuste),
// "presilla" (presilla de TPU para la versión con botones) y "muestrario" (un tramo largo de
// cada estilo, para comparar).
//
// Estilos (parámetro "estilo"): cubren toda la correa, del anclaje a la punta. Respetan los
// agujeros, las ranuras y los botones; el nudillo de la hebilla y el anclaje quedan lisos.
//   "liso"    banda plana.
//   "ola"     tipo Ocean: crestas tubulares huecas a lo ancho (se ve a través por los cantos),
//             valles delgados y cantos festoneados. La ola lleva el paso de los agujeros: cada
//             agujero, ranura o botón cae en un valle, con un refuerzo redondo alrededor.
//   "panal"   panal de huecos hexagonales pasantes entre dos rieles macizos.
//   "trenza"  relieve de cordones redondeados en diagonal, en V de carril a carril, de canto a
//             canto, como un hilo grueso trenzado.
//
// Ejes: X a lo largo de la correa; Y a lo ancho; Z = grosor. Z=0 es la cara de la piel,
// que va sobre la cama. El eje del pasador del reloj queda en x=0.

/* [Pieza] */
pieza = "juego"; // [juego, corta, larga, prueba, presilla, muestrario]
cierre = "boton"; // [boton, hebilla]
estilo = "ola"; // [liso, ola, panal, trenza]

/* [Anclaje al reloj (pasadores de resorte originales)] */
// diámetro del cuerpo del pasador de resorte
pasador_d = 1.8;
// holgura del agujero: el TPU deja los agujeros 0,1-0,25 mm más chicos
pasador_holgura = 0.4;
// ancho del nudillo: el eslabón original mide 33,2; se deja 0,3 para la pata de elefante del TPU
ancho_anclaje = 32.9;
// diámetro del nudillo = alto del eslabón original (5,64)
nudillo_d = 5.6;
// largo del ensanche de la banda (ancho) al nudillo (ancho_anclaje)
transicion = 10;
// cuánto perímetro de muñeca "ocupa" el reloj (ver README: muneca + pi*grosor - L medido)
modulo = 40;

/* [Muñeca] */
// perímetro de tu muñeca en mm (cinta métrica donde va el reloj)
muneca = 170;

/* [Banda] */
ancho = 31;
grosor = 2.8;
// radio de los cantos de la cara de afuera
radio_arriba = 1.0;
// radio de los cantos de la cara de la piel (chico: es la que apoya en la cama)
radio_abajo = 0.4;
// radio de las puntas vistas desde arriba
radio_punta = 8;

/* [Cierre con botones (cierre = boton)] */
// largo del tramo corto, del eje del pasador a la punta
largo_corta = 66;
// distancia de la punta al centro de los botones
boton_desde_punta = 11;
// 1 o 2 botones lado a lado (2 aguantan mejor: un botón de TPU solo tiende a salirse)
botones = 2;
separacion_botones = 13;
boton_cuello_d = 4.5;
boton_cabeza_d = 6.0;
// agujeros del tramo largo (mismo diámetro que el cuello: el TPU los deja un poco más chicos)
agujero_d = 4.5;
agujeros_boton = 5;
paso_boton = 7.5;
// cola del tramo largo después del último agujero
cola_boton = 10;

/* [Hebilla original (cierre = hebilla)] */
// ancho interior del marco de la hebilla
hebilla_interior = 31.2;
// ancho exterior del marco (referencia)
hebilla_exterior = 35.5;
// diámetro de la barra de la hebilla donde gira la lengüeta (MÍDELO)
hebilla_barra_d = 2.9;
hebilla_holgura = 0.4;
// cerrado (recomendado) = agujero completo: se saca la barra, se pasa por el nudillo y se vuelve
// a poner; abierto = nudillo en C a presión (el TPU se abre y la barra se sale: no sirve)
nudillo_hebilla_abierto = false;
// ancho de la lengüeta
lengueta_ancho = 8;
// grosor de la lengüeta, medido de arriba abajo (MÍDELO)
lengueta_grosor = 2.0;
// del eje del pasador del reloj al eje de la barra de la hebilla
largo_corta_hebilla = 62;
// de la barra de la hebilla a la ranura que usa la lengüeta (la lengüeta mide ~10 mm)
hebilla_desfase = 8;
agujeros_hebilla = 5;
paso_hebilla = 6;
// cola del tramo largo después de la última ranura (pasa por la hebilla y la presilla)
cola_hebilla = 28;
// alto exterior de la presilla original (referencia: deben caber dos capas de banda)
presilla_alto = 10;

/* [Presilla impresa (pieza = presilla)] */
presilla_pared = 1.6;
presilla_largo = 8;

/* [Estilos] */
// distancia entre el ensanche del anclaje y el inicio de la decoración
deco_margen = 1;
// ola: alto de la cresta tubular, diámetro del tubo hueco, grosor del valle, festón de cada
// canto (la banda se angosta en los valles) y refuerzo alrededor de agujeros y botones.
// La distancia entre crestas es la de los agujeros (paso_boton o paso_hebilla).
// Con ola_alto = 3,6 dos capas miden 7,2 mm y caben en la presilla original (10 mm por fuera).
ola_alto = 3.6;
ola_tubo_d = 1.6;
ola_valle = 1.8;
ola_feston = 0.8;
ola_refuerzo = 0.6;
// panal: hueco hexagonal (de cara a cara), pared entre huecos y borde mínimo de cada canto
panal_hueco = 4.4;
panal_pared = 1.6;
panal_riel = 2.0;
// trenza: carriles a lo ancho, paso entre cordones, alto del relieve y surco entre carriles
trenza_carriles = 6;
trenza_paso = 3.2;
trenza_prof = 1.2;
trenza_surco = 0.4;

/* [Calidad] */
$fn = 48;

// ---------------------------------------------------------------- cálculos

con_hebilla = (cierre == "hebilla");
agujeros = con_hebilla ? agujeros_hebilla : agujeros_boton;
paso = con_hebilla ? paso_hebilla : paso_boton;
cola = con_hebilla ? cola_hebilla : cola_boton;
// el eje de la banda va grosor/2 por fuera de la piel: suma pi*grosor a la vuelta
// con "ola" la banda dobla en los valles (ola_valle), más cerca de la piel: la vuelta es más corta
vuelta = muneca + PI * grosor - (estilo == "ola" ? 0.75 * PI * (grosor - ola_valle) : 0);
// tramo corto: del pasador del reloj al punto que engancha (botones o lengüeta)
s_cierre = con_hebilla ? largo_corta_hebilla + hebilla_desfase : largo_corta - boton_desde_punta;
// distancia del pasador del tramo largo al agujero del centro
h_centro = vuelta - modulo - s_cierre;
h = [for (i = [0 : agujeros - 1]) h_centro + (i - (agujeros - 1) / 2) * paso];
largo_larga = h[agujeros - 1] + cola;
largo_corto = con_hebilla ? largo_corta_hebilla : largo_corta;
// la cola más larga (agujero más chico) queda encima del tramo corto: no debe llegar al anclaje
cola_max = cola + (agujeros - 1) * paso;
// el tramo largo pasa por el marco de la hebilla: un poco más angosto que su interior
ancho_larga = con_hebilla ? min(ancho, hebilla_interior - 0.6) : ancho;
// nudillo de la hebilla
nudillo_h_d = hebilla_barra_d + hebilla_holgura + 2 * 1.6;
nudillo_h_ancho = hebilla_interior - 0.6;
hueco_lengueta = lengueta_ancho + 1.5;
// ranura para la lengüeta: hueco_lengueta a lo ancho, grosor + holgura a lo largo
ranura_x = lengueta_grosor + 0.8;
ys_boton = botones == 2 ? [-separacion_botones / 2, separacion_botones / 2] : [0];
fin_anclaje = nudillo_d / 2 + transicion;
// zona decorada: del anclaje (su ensanche termina en fin_anclaje + 0,5) a la punta; en la
// versión con hebilla, el tramo corto termina antes del hueco de la lengüeta
deco_ini = fin_anclaje + 0.5 + deco_margen;
deco_fin_corto = con_hebilla ? largo_corto - nudillo_h_d / 2 - 3.5 - 1 : largo_corto;
deco_fin_largo = largo_larga;
// zonas que la decoración debe respetar: [x1, y1, x2, y2, radio] (segmento con radio)
r_agujero = agujero_d / 2 + 0.4;
keep_largo = con_hebilla
    ? [for (x = h) [x, -(hueco_lengueta - ranura_x) / 2, x, (hueco_lengueta - ranura_x) / 2, ranura_x / 2]]
    : [for (x = h, y = ys_boton) [x, y, x, y, r_agujero]];
keep_corto = con_hebilla ? [] : [for (y = ys_boton) [s_cierre, y, s_cierre, y, boton_cuello_d / 2 + 0.4]];
// panal: centros extra en la línea central, entre los pares de agujeros/botones
extra_largo = con_hebilla ? [] : [for (i = [-1 : agujeros - 1]) [h[0] + (i + 0.5) * paso, 0]];
extra_corto = con_hebilla ? [] : [for (k = [-1, 1]) [s_cierre + k * paso / 2, 0]];
// ola: posición de un valle (donde cae un agujero o botón) para fijar la fase de las crestas
ola_ancla_largo = h[0];
ola_ancla_corto = con_hebilla ? deco_ini : s_cierre;
// grosor máximo de la banda (la ola sobresale)
grosor_max = estilo == "ola" ? max(grosor, ola_alto) : grosor;
presilla_int = [ancho + 0.6, 2 * grosor_max + 0.6];

echo(str("cierre ", cierre, ": tramo corto ", largo_corto, " mm; tramo largo ", largo_larga, " mm (ancho ", ancho_larga, ")"));
echo(str("agujeros a ", h, " mm del pasador; muñecas de ",
         muneca - (agujeros - 1) / 2 * paso, " a ", muneca + (agujeros - 1) / 2 * paso, " mm"));
echo(str("cola sobre el tramo corto: de ", cola, " a ", cola_max, " mm; la más larga termina a ",
         s_cierre - cola_max, " mm del pasador (el anclaje llega a ", fin_anclaje, ")"));
assert(h[0] - max(agujero_d, ranura_x) / 2 > fin_anclaje + 3,
       "el primer agujero queda pegado al anclaje: sube muneca o baja modulo/largo del tramo corto");
assert(s_cierre - cola_max >= fin_anclaje + 1,
       "con el agujero más chico la cola llega al anclaje del reloj: baja cola, agujeros o paso");
assert(ancho_anclaje >= ancho, "el anclaje no puede ser más angosto que la banda");
assert(botones == 1 || separacion_botones + agujero_d + 6 <= ancho, "botones demasiado separados");
assert(hueco_lengueta + 8 < nudillo_h_ancho, "la lengüeta no deja nudillo a los lados");
assert(paso >= ola_alto + 1.6, "paso de agujeros muy corto para la ola: las crestas se juntan");
assert(ola_alto / 2 - ola_tubo_d / 2 >= 0.9, "pared del tubo de la ola demasiado delgada");
assert(ola_valle >= 1.4 && ola_valle <= grosor, "ola_valle fuera de rango");
// en el surco entre carriles queda grosor - trenza_prof - 0,1
assert(trenza_prof + 0.1 <= grosor - 1.4 + 1e-6, "trenza_prof deja la banda demasiado delgada");
echo(str("estilo ", estilo, ": zona decorada ", deco_ini, "-", deco_fin_corto, " (corto) y ",
         deco_ini, "-", deco_fin_largo, " (largo); grosor máximo ", grosor_max));

// ---------------------------------------------------------------- piezas base

// sección de la banda (cantos redondeados) extruida a lo largo de X
module perfil(w, L, g = grosor) {
    ra = min(radio_arriba, g / 2 - 0.01);
    rb = min(radio_abajo, g / 2 - 0.01);
    hull() {
        for (y = [-w / 2 + ra, w / 2 - ra])
            translate([0, y, g - ra]) rotate([0, 90, 0]) cylinder(r = ra, h = L, $fn = 24);
        for (y = [-w / 2 + rb, w / 2 - rb])
            translate([0, y, rb]) rotate([0, 90, 0]) cylinder(r = rb, h = L, $fn = 16);
    }
}

// banda de x=0 a x=L, punta redondeada vista desde arriba
module banda(L, w = ancho, punta = true) {
    intersection() {
        perfil(w, L);
        translate([0, 0, -1]) linear_extrude(grosor + 2) planta(L, w, punta);
    }
}
// contorno de la banda visto desde arriba
module planta(L, w = ancho, punta = true) {
    rp = min(radio_punta, w / 2);
    hull() {
        translate([0, -w / 2]) square([1, w]);
        if (punta)
            for (y = [-w / 2 + rp, w / 2 - rp]) translate([L - rp, y]) circle(r = rp);
        else
            translate([L - 1, -w / 2]) square([1, w]);
    }
}

// agujero horizontal (eje Y) en forma de gota, techo a 45° y punta cortada a d/2+0,35
// (deja un puente de ~0,2 mm, que se imprime sin soporte, y más pared arriba)
module gota2d(d) {
    intersection() {
        hull() {
            circle(d = d, $fn = 32);
            rotate(45) square(d / 2);
        }
        translate([-d, -d]) square([2 * d, 1.5 * d + 0.35]);
    }
}
module gota(d, largo) {
    rotate([90, 0, 0]) linear_extrude(largo, center = true) gota2d(d);
}

// nudillo del reloj: ocupa el lugar del eslabón original y se angosta hasta la banda;
// base plana un poco detrás del eje para no dejar un labio colgando en la primera capa
module anclaje_solido(w = ancho) {
    hull() {
        translate([0, 0, nudillo_d / 2]) rotate([90, 0, 0])
            cylinder(d = nudillo_d, h = ancho_anclaje, center = true);
        translate([-nudillo_d * 0.3, -ancho_anclaje / 2, 0])
            cube([nudillo_d * 0.8 + 0.5, ancho_anclaje, 0.01]);
        translate([0, -ancho_anclaje / 2, 0]) cube([nudillo_d / 2 + 0.5, ancho_anclaje, grosor]);
        // un poco más angosto que la banda: caras coincidentes dejan aristas dobles en la malla
        translate([fin_anclaje, 0, 0]) perfil(w - 0.02, 0.5);
    }
}
// agujero del pasador de resorte; desde/hasta permiten probar varias holguras en una pieza
module anclaje_agujero(d = pasador_d + pasador_holgura,
                       desde = -ancho_anclaje / 2 - 1, hasta = ancho_anclaje / 2 + 1) {
    translate([0, (desde + hasta) / 2, nudillo_d / 2]) gota(d, hasta - desde);
}

// nudillo para la barra de la hebilla, eje en x; partido al centro para la lengüeta
module nudillo_hebilla_solido(x) {
    hull() {
        translate([x, 0, nudillo_h_d / 2]) rotate([90, 0, 0])
            cylinder(d = nudillo_h_d, h = nudillo_h_ancho, center = true);
        translate([x - nudillo_h_d * 0.3, -nudillo_h_ancho / 2, 0])
            cube([nudillo_h_d * 0.6, nudillo_h_ancho, 0.01]);
        translate([x - nudillo_h_d / 2 - 3, -nudillo_h_ancho / 2, 0])
            cube([nudillo_h_d / 2 + 3, nudillo_h_ancho, grosor]);
    }
}
// abierto: lista de lados (-1 = y<0, 1 = y>0) con la abertura en C hacia la cara de la piel
module nudillo_hebilla_huecos(x, abierto = nudillo_hebilla_abierto ? [-1, 1] : []) {
    dh = hebilla_barra_d + hebilla_holgura;
    translate([x, 0, nudillo_h_d / 2]) gota(dh, nudillo_h_ancho + 2);
    for (s = abierto)
        translate([x - 0.35 * hebilla_barra_d, s > 0 ? 0 : -nudillo_h_ancho / 2 - 1, -1])
            cube([0.7 * hebilla_barra_d, nudillo_h_ancho / 2 + 1, nudillo_h_d / 2 + 1]);
    // hueco central para el ojo de la lengüeta, con esquinas redondeadas (el TPU se rasga en esquinas vivas)
    translate([x - nudillo_h_d / 2 - 3.5, -hueco_lengueta / 2, -1]) linear_extrude(nudillo_h_d + 2)
        offset(r = 1.5) offset(delta = -1.5) square([nudillo_h_d + 10, hueco_lengueta]);
}

// ranura para la lengüeta, con los extremos redondos
module ranura_lengueta(rx = ranura_x, ry = hueco_lengueta) {
    translate([0, 0, -1]) linear_extrude(grosor + 2)
        hull() for (s = [-1, 1]) translate([0, s * (ry - rx) / 2]) circle(d = rx, $fn = 24);
}

// botón tipo "pin and tuck": base con filete, cuello del alto del tramo largo, cabeza con chaflán
// (un solo perfil girado: piezas apiladas con caras coincidentes rompen la malla)
module boton() {
    c = boton_cuello_d / 2;
    k = boton_cabeza_d / 2;
    // alto del cuello: con "ola" el tramo largo se apoya en las crestas del corto (ola_alto)
    ch = grosor_max + 0.3;
    z1 = ch + (k - c);     // cono de 45° bajo la cabeza: se imprime sin soporte
    rotate_extrude($fn = 48) polygon([
        [0, -0.3], [c + 0.4, -0.3], [c + 0.4, 0], [c, 0.4], [c, ch],
        [k, z1], [k, z1 + 0.5], [k - 0.8, z1 + 1.3], [0, z1 + 1.3]]);
}

// agujero para el botón: chaflán abajo (asienta sobre el filete del botón) y arriba
module agujero_boton() {
    translate([0, 0, -1]) cylinder(d = agujero_d, h = grosor + 2);
    translate([0, 0, -0.01]) cylinder(d1 = agujero_d + 0.8, d2 = agujero_d, h = 0.41);
    translate([0, 0, grosor - 0.4]) cylinder(d1 = agujero_d, d2 = agujero_d + 0.8, h = 0.41);
    // por encima de la banda (crestas de la ola) sigue ancho: sin repisa sobre el chaflán
    translate([0, 0, grosor]) cylinder(d = agujero_d + 0.8, h = grosor_max + 1);
}

// marca hundida de n puntos en la cara de arriba, en fila a lo largo de X
module puntos(n) {
    for (k = [0 : n - 1])
        translate([(k - (n - 1) / 2) * 1.6, 0, grosor - 0.4]) cylinder(d = 1.0, h = 1, $fn = 12);
}

// ---------------------------------------------------------------- estilos
// Cada estilo trabaja sobre la banda de x0 a x1 (ancho w; L y punta describen el tramo entero)
// y respeta las zonas "keep" ([x1, y1, x2, y2, radio]).

// distancia del punto p al segmento a-b
function dseg(p, a, b) = let (d = b - a, t = max(0, min(1, ((p - a) * d) / max(1e-9, d * d))))
    norm(p - a - t * d);
function lejos(p, keep, margen) = len([for (k = keep)
    if (dseg(p, [k[0], k[1]], [k[2], k[3]]) < k[4] + margen) 1]) == 0;
// ¿el círculo de radio r con centro p cabe dentro de la banda, a "borde" del canto?
function dentro(p, r, L, w, punta, borde) = let (rp = min(radio_punta, w / 2))
    (abs(p[1]) + r <= w / 2 - borde) &&
    (punta ? (p[0] <= L - rp || norm([p[0] - (L - rp), max(0, abs(p[1]) - (w / 2 - rp))]) + r <= rp - borde)
           : p[0] + r <= L - borde);

// ola tipo Ocean: se quita la banda entre x0 y x1 y se pone este sólido. Visto de costado: un
// valle de ola_valle y crestas redondas de ola_alto, cada una con un tubo hueco que cruza todo
// el ancho. Visto de arriba: ancho completo en las crestas y festón de ola_feston en los
// valles. Las crestas van cada P, con un valle en x = ancla; las zonas "keep" (agujeros,
// ranuras, botones) caen en valles y llevan un refuerzo redondo del grosor de la banda.
module ola_solido(x0, x1, w, L, punta, P, ancla, keep = []) {
    ro = ola_alto / 2;
    k0 = ceil((x0 - ancla) / P - 0.5);
    // en una punta redondeada, solo crestas que terminan antes del redondeo
    x_fin = (punta && x1 >= L) ? min(x1 + ro - 0.5, L - min(radio_punta, w / 2) / 2 - ro)
                               : x1 + ro - 0.5;
    k1 = floor((x_fin - ancla) / P - 0.5);
    xk = [for (k = [k0 : k1]) ancla + (k + 0.5) * P];
    m = max(16, ceil((x1 - x0) / P) * 16);
    xs = [for (i = [0 : m]) x0 + i * (x1 - x0) / m];
    e = 0.05;   // el festón queda 0,05 por fuera en las crestas: tocar tangente rompe la malla
    // el festón entra gradual en el primer medio paso: sin escalón en el canto
    hw = [for (x = xs) w / 2 + e - (ola_feston + e) * (1 + cos(360 * (x - ancla) / P)) / 2
                                 * min(1, max(0, (x - x0) / (P / 2)))];
    union() {
        intersection() {
            rotate([90, 0, 0]) linear_extrude(w + 2, center = true) difference() {
                union() {
                    translate([x0 - 0.5, 0]) square([x1 - x0 + 1, ola_valle]);
                    for (x = xk) hull() {
                        translate([x, ro]) circle(r = ro, $fn = 40);
                        translate([x - ro, 0]) square([2 * ro, ro]);
                    }
                }
                for (x = xk) translate([x, ro])
                    if (ola_tubo_d > 1.8) gota2d(ola_tubo_d); else circle(d = ola_tubo_d, $fn = 24);
            }
            translate([0, 0, -1]) linear_extrude(ola_alto + 2) intersection() {
                polygon(concat(
                    [[x0 - ro - 0.5, w / 2 + e]],
                    [for (i = [0 : m]) [xs[i], hw[i]]],
                    [[x1 + 0.5, hw[m]], [x1 + 0.5, -hw[m]]],
                    [for (i = [m : -1 : 0]) [xs[i], -hw[i]]],
                    [[x0 - ro - 0.5, -w / 2 - e]]));
                planta(L, w, punta);
            }
            // cantos redondeados como el resto de la banda; 0,02 más angosta: caras laterales
            // coincidentes con la banda lisa rompen la malla
            translate([x0 - ro - 1, 0, 0]) perfil(w - 0.02, x1 - x0 + ro + 2, ola_alto);
        }
        // refuerzos alrededor de agujeros, ranuras y botones
        for (k = keep) intersection() {
            hull() for (q = [[k[0], k[1]], [k[2], k[3]]])
                translate([q[0], q[1], 0]) cylinder(r = k[4] + ola_refuerzo, h = grosor, $fn = 40);
            banda(L, w, punta);
        }
    }
}

// panal de hexágonos pasantes. Cada hexágono se achica (radio a las puntas, hasta R) para
// dejar panal_pared con los cantos, la punta, las zonas "keep" y los ya puestos; si queda más
// chico que panal_min no se pone. "extra": centros adicionales (p. ej. entre pares de agujeros).
panal_min = 1.3;
function hex_r(c, R, x0, x1, L, w, punta, keep, puestos) = let (
    rp = min(radio_punta, w / 2),
    big = 99,
    r_punta = (punta && c[0] > L - rp)
        ? rp - panal_riel - norm([c[0] - (L - rp), max(0, abs(c[1]) - (w / 2 - rp))]) : big,
    r_keep = min(concat([big], [for (k = keep)
        dseg(c, [k[0], k[1]], [k[2], k[3]]) - k[4] - panal_pared])),
    r_puestos = min(concat([big], [for (q = puestos) norm(c - [q[0], q[1]]) - q[2] - panal_pared])))
    min(R, (c[0] - x0) / 0.866, (x1 - c[0]) / 0.866, w / 2 - panal_riel - abs(c[1]),
        r_punta, r_keep, r_puestos);

module panal(x0, x1, w, L, punta, keep = [], extra = []) {
    f = panal_hueco;
    a = f + panal_pared;            // distancia entre centros vecinos
    R = f / sqrt(3);                // radio a las puntas
    dy = a * sqrt(3) / 2;
    util = w - 2 * panal_riel;
    filas = floor((util - 2 * R) / dy) + 1;
    Lz = x1 - x0;
    ne = floor((Lz - f) / a) + 1;
    xc0 = x0 + (Lz - (ne - 1) * a) / 2;
    red = [for (j = [0 : filas - 1], i = [0 : (j % 2 == 1 ? ne - 2 : ne - 1)])
        let (c = [xc0 + i * a + (j % 2 == 1 ? a / 2 : 0), (j - (filas - 1) / 2) * dy],
             r = hex_r(c, R, x0, x1, L, w, punta, keep, []))
        if (r >= panal_min) [c[0], c[1], r]];
    mas = [for (c = extra) let (r = hex_r(c, R, x0, x1, L, w, punta, keep, red))
        if (r >= panal_min) [c[0], c[1], r]];
    for (q = concat(red, mas))
        translate([q[0], q[1], -1]) linear_extrude(grosor + 2)
            offset(r = 0.5) offset(delta = -0.5) rotate(30) circle(r = q[2], $fn = 6);
}

// trenza: en cada carril, cordones redondeados a 45° (perfil de media elipse); los carriles
// vecinos van en espejo, así los cordones se encuentran en V como en una trenza. Cubre todo el
// ancho, de canto a canto. Solo relieve: el valle deja grosor - trenza_prof de banda. Bajo los
// botones ("pads") queda una base lisa.
module trenza(x0, x1, w, pads = []) {
    n = trenza_carriles;
    Lc = w / n;
    p = trenza_paso;
    hp = trenza_prof;
    L = x1 - x0;
    span = L + w + 2 * p;
    nper = ceil(span / p);
    u0 = -nper * p / 2;
    m = 12;
    e = 0.05;   // la cresta queda 0,05 por fuera: tocar tangente rompe la malla
    corte = concat(
        [for (k = [0 : nper - 1], i = [0 : m - 1])
            let (t = -1 + 2 * i / m) [u0 + (k + i / m) * p, grosor - hp + (hp + e) * sqrt(1 - t * t)]],
        [[u0 + nper * p, grosor - hp], [u0 + nper * p, grosor + 1], [u0, grosor + 1]]);
    difference() {
        union() {
            for (j = [0 : n - 1]) {
                yc = (j - (n - 1) / 2) * Lc;
                // los carriles de los cantos se alargan hacia afuera para cortar hasta el borde
                ya = (j == 0) ? -w / 2 - 2 : yc - Lc / 2;
                yb = (j == n - 1) ? w / 2 + 2 : yc + Lc / 2;
                intersection() {
                    translate([x0, ya, -1]) cube([L, yb - ya, grosor + 2]);
                    // carriles impares desfasados medio paso: los cordones se encuentran en
                    // cremallera, como una trenza de espiga
                    translate([(x0 + x1) / 2 + (j % 2) * p / sqrt(2), yc, 0]) mirror([0, j % 2, 0]) rotate(45)
                        rotate([90, 0, 0]) linear_extrude(span, center = true) polygon(corte);
                }
            }
            // surcos entre carriles: la línea donde se juntan las V
            for (j = [1 : n - 1])
                translate([x0, (j - n / 2) * Lc - trenza_surco / 2, grosor - hp - 0.1])
                    cube([L, trenza_surco, hp + 1.1]);
        }
        for (k = pads) hull() for (q = [[k[0], k[1]], [k[2], k[3]]])
            translate([q[0], q[1], -2]) cylinder(r = k[4] + 1.2, h = grosor + 4, $fn = 32);
    }
}

// material que se quita (todos los estilos) y que se agrega (ola)
module deco_corte(x0, x1, w, L, punta, keep, pads, e = estilo, extra = []) {
    if (x1 - x0 > 8) {
        // en la punta el corte sigue de largo; antes de un nudillo para en x1 (la ola entra 0,5)
        if (e == "ola") translate([x0, -w / 2 - 1, -1]) cube([x1 - x0 + (x1 >= L ? 1 : 0), w + 2, grosor + 2]);
        else if (e == "panal") panal(x0, x1, w, L, punta, keep, extra);
        else if (e == "trenza") trenza(x0, x1, w, pads);
    }
}
module deco_suma(x0, x1, w, L, punta, P, ancla, keep, e = estilo) {
    if (x1 - x0 > 8 && e == "ola") ola_solido(x0, x1, w, L, punta, P, ancla, keep);
}

// ---------------------------------------------------------------- tramos

module tramo_corto(e = estilo) {
    // la versión con hebilla termina en el nudillo: la banda va hasta poco antes, sin punta
    Lb = con_hebilla ? largo_corto - nudillo_h_d / 2 - 2.5 : largo_corto;
    punta = !con_hebilla;
    difference() {
        union() {
            difference() {
                union() {
                    banda(Lb, ancho, punta);
                    if (con_hebilla) nudillo_hebilla_solido(largo_corto);
                    anclaje_solido();
                }
                deco_corte(deco_ini, deco_fin_corto, ancho, Lb, punta, keep_corto, keep_corto, e, extra_corto);
            }
            deco_suma(deco_ini, deco_fin_corto, ancho, Lb, punta, paso, ola_ancla_corto, keep_corto, e);
            if (!con_hebilla) for (y = ys_boton) translate([s_cierre, y, grosor - 0.01]) boton();
        }
        anclaje_agujero();
        if (con_hebilla) nudillo_hebilla_huecos(largo_corto);
    }
}

module tramo_largo(e = estilo) {
    difference() {
        union() {
            difference() {
                union() {
                    banda(largo_larga, ancho_larga);
                    anclaje_solido(ancho_larga);
                }
                deco_corte(deco_ini, deco_fin_largo, ancho_larga, largo_larga, true, keep_largo, keep_largo, e, extra_largo);
            }
            deco_suma(deco_ini, deco_fin_largo, ancho_larga, largo_larga, true, paso, ola_ancla_largo, keep_largo, e);
        }
        anclaje_agujero();
        for (x = h)
            if (con_hebilla) translate([x, 0, 0]) ranura_lengueta();
            else for (y = ys_boton) translate([x, y, 0]) agujero_boton();
    }
}

// presilla de TPU: anillo que abraza las dos capas; se imprime de pie (sin soportes)
module presilla() {
    r = 1.2;
    linear_extrude(presilla_largo) difference() {
        offset(r = r) offset(delta = -r)
            square([presilla_int[0] + 2 * presilla_pared, presilla_int[1] + 2 * presilla_pared], center = true);
        offset(r = 0.8) offset(delta = -0.8) square(presilla_int, center = true);
    }
}

// Tira de prueba (imprime dos):
// - anclaje del reloj con el agujero del pasador en tres tramos: 2,0 / 2,2 / 2,4 mm
//   (1, 2 y 3 puntos); mete el pasador y mira en cuál entra justo sin bailar;
//   comprueba también que el nudillo entra entre las asas y que la tira dobla sin tocar la caja;
// - tres ranuras para la lengüeta de la hebilla, cada vez más largas (1, 2 y 3 puntos);
// - un agujero y un botón: el botón de una tira entra en el agujero de la otra;
// - en la punta, el nudillo de la hebilla (cerrado): saca la barra, pásala por el nudillo y mira
//   que gire sin bailar.
module prueba() {
    L = 64;
    t = ancho_anclaje / 3;
    xr = [22, 28, 34];
    difference() {
        union() {
            banda(L - nudillo_h_d / 2 - 2.5, ancho, punta = false);
            anclaje_solido();
            nudillo_hebilla_solido(L);
            translate([51, 0, grosor - 0.01]) boton();
        }
        for (i = [0 : 2]) {
            anclaje_agujero(d = pasador_d + 0.2 + i * 0.2,
                            desde = (i == 0) ? -ancho_anclaje / 2 - 1 : -ancho_anclaje / 2 + i * t - 0.01,
                            hasta = (i == 2) ? ancho_anclaje / 2 + 1 : -ancho_anclaje / 2 + (i + 1) * t + 0.01);
            translate([fin_anclaje + 2.5, -ancho_anclaje / 2 + (i + 0.5) * t, 0]) puntos(i + 1);
            translate([xr[i], 0, 0]) ranura_lengueta(rx = lengueta_grosor + 0.4 + i * 0.4);
            translate([xr[i], ancho / 2 - 3, 0]) rotate(90) puntos(i + 1);
        }
        translate([43, 0, 0]) agujero_boton();
        nudillo_hebilla_huecos(L);
    }
}

// ---------------------------------------------------------------- salida

if (pieza == "corta") tramo_corto();
else if (pieza == "larga") tramo_largo();
else if (pieza == "prueba") prueba();
else if (pieza == "presilla") presilla();
else if (pieza == "muestrario") {
    est = ["liso", "ola", "panal", "trenza"];
    for (i = [0 : 3]) translate([0, i * (ancho_anclaje + 6), 0]) tramo_largo(est[i]);
}
else {
    tramo_corto();
    translate([0, ancho_anclaje + 6, 0]) tramo_largo();
}
