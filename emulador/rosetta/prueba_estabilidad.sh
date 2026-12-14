#!/bin/bash
# prueba_estabilidad.sh: mide cuánto aguanta el emulador del reloj antes de caerse
# con "rosetta error: unexpectedly got a signal in sigtramp".
#
# Uso: prueba_estabilidad.sh NOMBRE SEGUNDOS AVD PUERTO [VAR=valor ...]
#   Arranca el AVD con el sistema del reloj y su SD, carga rosetta/senales.dylib
#   con las variables dadas (EMU_ITIMER_US, EMU_ALRM_HILO, EMU_SENALES_DIR),
#   le pone carga de adb parecida al espejo (lee el framebuffer cada 0,2 s)
#   y espera hasta que se cae o pasan SEGUNDOS. Agrega una línea a
#   rosetta/resultados.tsv: fecha, nombre, AVD, variables, segundos, resultado.
#   Con EMU_SIN_INTERPOSER=1 corre el emulador sin senales.dylib (linea base).
set -u
E=$(cd "$(dirname "$0")/.." && pwd)
NOMBRE=$1; LIMITE=$2; AVD=$3; PUERTO=$4; shift 4
SERIAL="emulator-$PUERTO"
ADB=~/Library/Android/sdk/platform-tools/adb
if pgrep -f "[e]mulator64-arm -avd $AVD " >/dev/null; then echo "ya corre $AVD" >&2; exit 1; fi
export ANDROID_SDK_ROOT="$E/sdk25" ANDROID_AVD_HOME="$E/avd" ANDROID_EMULATOR_HOME="$E/emuhome"
for v in "$@"; do export "$v"; done
ZONA=$(readlink /etc/localtime | sed 's#.*/zoneinfo/##')
mkdir -p "$E/rosetta/registros"
LOG="$E/rosetta/registros/prueba_${NOMBRE}_$(date +%H%M%S).log"
cd "$E/sdk25" || exit 1
INTERPOSER="DYLD_INSERT_LIBRARIES=$E/rosetta/senales.dylib"
[ "${EMU_SIN_INTERPOSER:-0}" = 1 ] && INTERPOSER="EMU_SIN_INTERPOSER=1"
env "$INTERPOSER" ./tools/emulator -avd "$AVD" -port "$PUERTO" \
    -skin 240x239 -partition-size 256 -memory 128 -timezone "$ZONA" -gpu off -no-audio -no-boot-anim \
    -system "$E/system_reloj_emu.img" -sdcard "$E/avd/$AVD.avd/sdcard_imdata.img" >"$LOG" 2>&1 &
PID=$!
INICIO=$(date +%s)
# carga de adb como la del espejo; termina sola cuando el emulador ya no existe
(
    while kill -0 $PID 2>/dev/null; do
        perl -e 'alarm 10; exec @ARGV' "$ADB" -s "$SERIAL" shell cat /dev/graphics/fb0 >/dev/null 2>&1 || sleep 2
        sleep 0.2
    done
) &
CARGA=$!
RES=""
while kill -0 $PID 2>/dev/null; do
    if [ $(( $(date +%s) - INICIO )) -ge "$LIMITE" ]; then
        kill $PID 2>/dev/null
        RES=aguanto
        break
    fi
    sleep 2
done
wait $PID 2>/dev/null
COD=$?
FIN=$(date +%s)
kill $CARGA 2>/dev/null
if [ -z "$RES" ]; then
    if grep -a -q 'rosetta error' "$LOG"; then RES=cayo_rosetta; else RES="salio_$COD"; fi
fi
printf '%s\t%s\t%s\t%s\t%d\t%s\n' "$(date '+%F %T')" "$NOMBRE" "$AVD" "$*" $((FIN - INICIO)) "$RES" >> "$E/rosetta/resultados.tsv"
echo "$NOMBRE: $RES tras $((FIN - INICIO)) s"
