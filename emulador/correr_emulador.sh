#!/bin/sh
# Arranca el emulador clasico de Android (motor QEMU1 x86_64 de las SDK Tools 25.1.7, bajo Rosetta 2)
# con el /system del i'm Watch (modo "reloj") o con Android 1.6 de serie (modo "serie").
#
# Uso:  imwatch/emulador/correr_emulador.sh [reloj|serie] [--limpio] [--sin-ventana] [--sin-parche]
#   --limpio       borra los datos del AVD (primer arranque: dexopt de todas las apps, ~70 s)
#   --sin-ventana  sin ventana nativa; se ve con el espejo (espejo-emulador, http://127.0.0.1:8766)
#   --sin-parche   sin rosetta/senales.dylib: el emulador vuelve a caerse cada pocos minutos
#
# Parche de Rosetta (rosetta/senales.dylib, ver rosetta/README.md): el motor arma setitimer cada
# 999 us y macOS entrega esa SIGALRM a cualquier hilo, casi siempre a los de Qt/Cocoa. Rosetta aborta
# con "unexpectedly got a signal in sigtramp" cuando le cae a un hilo metido en una llamada al sistema.
# El parche no arma ese timer: un hilo propio manda la SIGALRM con pthread_kill solo a MainLoopThread.
#
# Todo vive en esta carpeta: sdk25/ (copiado de la MacBook Air), avd/, emuhome/ y logs/.
# No toca ~/.android ni el SDK de Android Studio. El emulador aparece en adb como emulator-5554.
# Usa siempre "adb -s emulator-5554": el reloj real es 10.0.0.168:5555.
set -eu
E=$(cd "$(dirname "$0")" && pwd)
MODO=${1:-reloj}
[ $# -gt 0 ] && shift
LIMPIO=""
VENTANA=""
PARCHE=1
for a in "$@"; do
    case "$a" in
        --limpio) LIMPIO="-wipe-data" ;;
        --sin-ventana) VENTANA="-no-window" ;;
        --sin-parche) PARCHE=0 ;;
        *) echo "opcion desconocida: $a" >&2; exit 2 ;;
    esac
done
case "$MODO" in
    reloj) AVD=imwatch_reloj ;;
    serie) AVD=imwatch_stock ;;
    *) echo "modo: reloj | serie" >&2; exit 2 ;;
esac
if pgrep -f '[e]mulator64-arm' >/dev/null; then
    echo "ya hay un emulador clasico corriendo (pgrep -lf emulator64-arm)" >&2
    exit 1
fi
export ANDROID_SDK_ROOT="$E/sdk25" ANDROID_AVD_HOME="$E/avd" ANDROID_EMULATOR_HOME="$E/emuhome"
# El .ini del AVD necesita la ruta absoluta de esta copia: se regenera en cada arranque (no va en git).
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-4\n' "$E/avd/$AVD.avd" > "$E/avd/$AVD.ini"
# El emulador no reconoce /etc/localtime de macOS (apunta a /var/db/timezone): se le pasa la zona.
ZONA=$(readlink /etc/localtime | sed 's#.*/zoneinfo/##')
mkdir -p "$E/logs"
set -- -avd "$AVD" -skin 240x239 -partition-size 256 -memory 128 -timezone "$ZONA" \
    -gpu off -no-audio -no-boot-anim
if [ "$MODO" = reloj ]; then
    set -- "$@" -system "$E/system_reloj_emu.img" -sdcard "$E/avd/imwatch_reloj.avd/sdcard_imdata.img"
fi
[ -n "$LIMPIO" ] && set -- "$@" "$LIMPIO"
[ -n "$VENTANA" ] && set -- "$@" "$VENTANA"
TXT_PARCHE="sin parche de Rosetta"
if [ "$PARCHE" = 1 ]; then
    if [ -f "$E/rosetta/senales.dylib" ]; then
        # /bin/sh no hereda variables DYLD_* (SIP), pero las que exporta aqui si llegan al emulador
        # EMU_SIN_APPNAP: sin App Nap el emulador no se frena con la ventana oculta (espejo)
        export DYLD_INSERT_LIBRARIES="$E/rosetta/senales.dylib" EMU_ALRM_HILO=1 EMU_SIN_APPNAP=1
        TXT_PARCHE="con parche de Rosetta"
    else
        echo "aviso: falta rosetta/senales.dylib (ver rosetta/README.md); arranco sin parche" >&2
    fi
fi
cd "$E/sdk25"
echo "emulador $MODO ($AVD), zona $ZONA, $TXT_PARCHE; registro en $E/logs/$AVD.log"
exec ./tools/emulator "$@" >"$E/logs/$AVD.log" 2>&1
