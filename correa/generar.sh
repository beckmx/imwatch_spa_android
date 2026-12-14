#!/bin/sh
# Exporta los STL y las vistas de correa_imwatch.scad: 2 cierres x 4 estilos x 2 tramos,
# más la tira de prueba y la presilla.
# Uso: imwatch/correa/generar.sh [VAR=valor ...]   (p. ej. muneca=180 modulo=52 hebilla_barra_d=2.5)
# Los valores extra pasan a OpenSCAD con -D (se aplican a todo).
# OpenSCAD 2021 (CGAL) tarda unos minutos por pieza: los STL se exportan en paralelo.
# Para exportar solo algunos: CIERRES="hebilla" ESTILOS="ola panal" ./generar.sh
# Solo vistas o solo STL: SOLO=vistas ./generar.sh  /  SOLO=stl ./generar.sh
set -eu
cd "$(dirname "$0")"
mkdir -p stl vistas
EXTRA=""
for v in "$@"; do EXTRA="$EXTRA -D $v"; done
CIERRES=${CIERRES:-"boton hebilla"}
ESTILOS=${ESTILOS:-"liso ola panal trenza"}
JOBS=${JOBS:-$(sysctl -n hw.ncpu 2>/dev/null || echo 4)}

SOLO=${SOLO:-}
# vistas (render real, en paralelo)
[ "$SOLO" = stl ] || {
    for c in $CIERRES; do
        for e in $ESTILOS; do echo "$c $e juego vistas/${c}_$e.png 1800,1100 0,0,0,55,0,25,0"; done
        echo "$c ola muestrario vistas/muestrario_$c.png 1800,1500 0,0,0,40,0,20,0"
    done
    echo "boton liso prueba vistas/prueba.png 1400,1000 0,0,0,50,0,30,0"
} | EXTRA="$EXTRA" xargs -P "$JOBS" -L 1 sh -c '
    # shellcheck disable=SC2086
    openscad -q -o "$4" --render --imgsize="$5" --viewall --autocenter --camera="$6" --colorscheme=Tomorrow \
        -D "cierre=\"$1\"" -D "estilo=\"$2\"" -D "pieza=\"$3\"" $EXTRA correa_imwatch.scad' _
[ "$SOLO" = stl ] || echo "vistas listas"
[ "$SOLO" = vistas ] && exit 0

# trabajos: "cierre estilo pieza [salida]" (sin comillas: xargs las procesaría)
{
    for c in $CIERRES; do for e in $ESTILOS; do for p in corta larga; do
        echo "$c $e $p"
    done; done; done
    echo "- liso prueba stl/prueba.stl"
    echo "- liso presilla stl/presilla.stl"
    # la presilla impresa para "ola" es más alta (abraza dos capas de crestas)
    echo "- ola presilla stl/presilla_ola.stl"
} | EXTRA="$EXTRA" xargs -P "$JOBS" -L 1 sh -c '
    if [ -n "${4:-}" ]; then out="$4"; else out="stl/$1_$2_$3.stl"; fi
    # shellcheck disable=SC2086
    log=$(openscad -o "$out" -D "cierre=\"$1\"" -D "estilo=\"$2\"" -D "pieza=\"$3\"" $EXTRA \
          correa_imwatch.scad 2>&1 | grep -E "WARNING|ERROR|assert" || true)
    echo "  -> $out $log"' _
echo "listo"
