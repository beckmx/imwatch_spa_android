# Correa TPU para el i'm Watch

Modelo paramétrico en OpenSCAD: `correa_imwatch.scad`. `./generar.sh` exporta los STL a `stl/`
y las vistas a `vistas/`. Los valores se cambian así: `./generar.sh muneca=180 modulo=42`.
Las cifras que imprime (largos, posiciones de agujeros, rango de muñeca) salen del mismo cálculo.
OpenSCAD 2021 tarda uno o dos minutos por pieza; el script exporta en paralelo. Para exportar
solo algunas: `CIERRES="hebilla" ESTILOS="ola" ./generar.sh`; solo vistas o solo STL:
`SOLO=vistas ./generar.sh`, `SOLO=stl ./generar.sh`.

Los STL se llaman `stl/<cierre>_<estilo>_<tramo>.stl`, p. ej. `stl/hebilla_ola_larga.stl`.

## Herrajes originales (medidos)

| Pieza | Medida | Uso en esta correa |
|---|---|---|
| Pasadores de resorte (2) | 37 mm, Ø1,8 | Unen cada tramo a la caja, igual que antes |
| Eslabones de aluminio (2) | 33,2 x 5,64 mm | No se usan: el nudillo de la correa ocupa su lugar (32,9 x 5,6) |
| Hebilla | marco 35,5 por fuera / 31,2 por dentro; lengüeta 8 mm de ancho, 10 mm | Versión `hebilla` |
| Presilla | 34 x 10 x 10 mm | Versión `hebilla` |

## Dos versiones

- **`boton`** (básica). No usa hebilla.
  - Dos botones en el tramo corto entran en uno de los 5 pares de agujeros del tramo largo.
  - La cola queda encima del tramo corto, sujeta por una presilla. Usa la impresa
    (`stl/presilla.stl`) o la original, si le pasan los botones.
  - Mete la presilla en el tramo corto por la punta, estirándola sobre los botones.
  - STL: `stl/boton_<estilo>_corta.stl`, `stl/boton_<estilo>_larga.stl` y `stl/presilla.stl`.
- **`hebilla`**. Usa la hebilla y la presilla originales.
  - El tramo corto termina en un nudillo para la barra de la hebilla, partido al centro
    para que gire la lengüeta.
  - El nudillo es cerrado: saca la barra de la hebilla, pásala por el nudillo (y por el ojo
    de la lengüeta, en el hueco del centro) y vuelve a ponerla. La opción en C
    (`nudillo_hebilla_abierto=true`) queda solo como referencia: en TPU se abre y la barra
    se sale.
  - El tramo largo lleva 5 ranuras de 9,5 mm para la lengüeta y mide 30,6 mm de ancho, para
    que pase por el marco (31,2 por dentro).
  - Mete la presilla en el tramo corto, por el lado de la hebilla, antes de montar la hebilla.
  - STL: `stl/hebilla_<estilo>_corta.stl` y `stl/hebilla_<estilo>_larga.stl`.

## Estilos (`estilo`)

Cubren toda la correa, del anclaje a la punta. Solo quedan lisos el anclaje del pasador del
reloj y el nudillo de la hebilla. `vistas/<cierre>_<estilo>.png` muestra cada combinación, y
`vistas/muestrario_<cierre>.png` los cuatro tramos largos lado a lado.

| Estilo | Qué es | Parámetros |
|---|---|---|
| `liso` | Banda plana, la que ya probaste | — |
| `ola` | Tipo Ocean: crestas tubulares de 3,6 mm, huecas, que cruzan todo el ancho (se ve a través por los cantos); valles de 1,8 mm y cantos festoneados. La ola lleva el paso de los agujeros: cada agujero, ranura o botón cae en un valle, con un refuerzo redondo de 0,6 mm de ancho y 2,8 de alto alrededor | `ola_alto`, `ola_tubo_d`, `ola_valle`, `ola_feston`, `ola_refuerzo` |
| `panal` | Huecos hexagonales pasantes de 4,4 mm en 5 filas, casi de canto a canto; cerca de agujeros, botones y punta se achican | `panal_hueco`, `panal_pared`, `panal_riel` |
| `trenza` | Relieve de cordones redondeados a 45° en 6 carriles, en espiga (cada carril en espejo y desfasado medio cordón), de canto a canto, como hilo grueso trenzado. Bajo los botones y alrededor de agujeros y ranuras queda una base plana | `trenza_carriles`, `trenza_paso`, `trenza_prof`, `trenza_surco` |

- `ola` mide 3,6 mm en las crestas. Dos capas suman 7,2 mm: deberían caber en la presilla
  original (10 mm por fuera); mide su alto interior antes de imprimir. Para la versión con
  botones usa `stl/presilla_ola.stl`, que es más alta.
- Con `ola` la banda dobla por los valles, más cerca de la piel: el modelo acorta la vuelta
  unos 2,4 mm para que cierre igual que la lisa. Los botones de la versión `ola` tienen el
  cuello más largo (3,9 mm), porque el tramo largo se apoya en las crestas.
- `panal` estira algo más que `liso`. Si queda floja, usa un agujero más apretado o sube
  `panal_pared` a 2,2.
- Los huecos y el festón tienen cantos rectos en la cara de la piel. Activa la compensación
  de pata de elefante del slicer (0,15 mm) para que no quede rebaba.

La cola nunca llega al anclaje del reloj, ni con el agujero más chico. El modelo lo comprueba
y se detiene con un error si cambias valores y deja de cumplirse.

## Medidas que faltan (todas son parámetros)

- `muneca` (170): perímetro de tu muñeca donde va el reloj.
- `modulo` (40): cuánto perímetro de muñeca cubre el reloj. Para medirlo:
  1. Ponte el reloj.
  2. Pasa una tira de papel por debajo de la muñeca, de un pasador al otro.
  3. Mide la tira: es L.
  4. Calcula `modulo = muneca + 8,8 - L`. El 8,8 es π por el grosor de la banda (2,8).
- `hebilla_barra_d` (2,9): diámetro de la barra de la hebilla donde gira la lengüeta. La
  versión `hebilla` necesita que la barra se pueda sacar (el nudillo es cerrado).
- `lengueta_grosor` (2,0): grosor de la lengüeta, medido de arriba abajo.

Con 5 agujeros, la versión `boton` cubre ±15 mm de muñeca y la `hebilla` ±12 mm,
alrededor de `muneca`.

## Imprime primero la tira de prueba (`stl/prueba.stl`, dos copias)

- **Anclaje del reloj.** El agujero del pasador viene en tres tramos, de 2,0, 2,2 y 2,4 mm
  (marcados con 1, 2 y 3 puntos).
  - Mira en cuál entra el pasador justo, sin bailar. Ponlo en `pasador_holgura`
    (agujero = 1,8 + holgura).
  - Monta la tira en el reloj: el nudillo debe entrar entre las asas, y la tira debe
    doblarse hacia la muñeca sin tocar la caja.
- **Ranuras para la lengüeta.** Son tres, cada una más larga a lo largo de la correa:
  2,4, 2,8 y 3,2 mm (1, 2 y 3 puntos). Elige la que agarre bien y ajusta `lengueta_grosor`
  (ranura = grosor + 0,8).
- **Botón y agujero.** El botón de una tira entra en el agujero de la otra.
- **Nudillo de la hebilla**, en la punta, cerrado. Saca la barra, pásala y mira que gire sin
  bailar. Si queda floja o dura, ajusta `hebilla_barra_d` o `hebilla_holgura`.

## Impresión (Bambu P1S, boquilla 0,4)

- TPU 95A desde el **carrete externo**, no desde el AMS. Desmarca "Enable AMS" al enviar.
- Seca el filamento antes: 70 °C durante 8 h.
- Perfil "Bambu TPU 95A": 230 °C, velocidad volumétrica 3,6 mm³/s, ventilador 100 %,
  cama a 35 °C con pegamento. Desactiva la calibración de flow dynamics.
- Correas: acostadas como vienen (cara de la piel abajo), **relleno 100 %**, sin soportes. Los
  agujeros de los pasadores tienen forma de gota para imprimirse sin soporte.
- Presilla: de pie, como viene.
- Estilos con huecos (`ola`, `panal`, `trenza`): igual, relleno 100 %. Si el TPU deja hilos
  dentro de los huecos, sube la retracción o baja la temperatura 5 °C.
- Despega las piezas cuando la cama esté fría.

## Supuestos

- La correa original se unía a la caja con los eslabones de aluminio. Esta va directo al
  pasador de resorte, con el ancho y el alto del eslabón, así que entra en el mismo lugar.
  Sin el eslabón se pierde la segunda bisagra: compruébalo con la tira de prueba.
- La lengüeta de la hebilla engancha unos 8 mm después de la barra (`hebilla_desfase`).
- Grosor de la banda: 2,8 mm. Las reseñas de 2012 se quejaban de que la original era gruesa.
