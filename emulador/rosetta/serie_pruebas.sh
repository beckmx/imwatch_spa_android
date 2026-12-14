#!/bin/bash
# serie_pruebas.sh: repite prueba_estabilidad.sh durante SEGUNDOS en total
# (rearranca tras cada caida) para contar caidas por condicion.
# Uso: serie_pruebas.sh PREFIJO SEGUNDOS AVD PUERTO [VAR=valor ...]
set -u
AQUI=$(cd "$(dirname "$0")" && pwd)
PREFIJO=$1; TOTAL=$2; AVD=$3; PUERTO=$4; shift 4
FIN=$(( $(date +%s) + TOTAL )); i=0
while :; do
    RESTA=$(( FIN - $(date +%s) ))
    [ "$RESTA" -lt 30 ] && break
    i=$((i + 1))
    "$AQUI/prueba_estabilidad.sh" "${PREFIJO}_$i" "$RESTA" "$AVD" "$PUERTO" "$@"
    sleep 3
done
