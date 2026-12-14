#!/bin/sh
# Construye un system.img yaffs2 (2048+64) para el emulador clasico API 4
# a partir del /system extraido del reloj. No toca el arbol de origen.
# Uso: construir_system_img.sh ARBOL_SYSTEM SALIDA.img TRABAJO [PIEZAS_SDK]
#   PIEZAS_SDK (opcional): carpeta con qemud, qemu-props, vold y sensors.goldfish.so
#   sacados del system.img del SDK 1.6 (con unyaffs2.py).
#   SIN_FIRSTBOOT=0 en el entorno conserva el asistente de primer arranque.
#   QUITAR_APPS (opcional): nombres de APK de /system/app a quitar, separados por espacio
#     (p. ej. "it.kynetics.imwatch.facebook.apk it.kynetics.imwatch.twitter.apk").
#   NUBE_IP (por defecto 10.0.2.2): a donde apunta www.imcloud.com en /system/etc/hosts; NUBE_IP=no lo deja como en el reloj.
#   XBIN_SDK (opcional): carpeta xbin del system.img del SDK 1.6 (p. ej. emulador/sdk_api4_system/xbin);
#     copia sqlite3 y nc a /system/xbin para revisar BD y probar conexiones (solo depuracion).
set -eu
ARBOL=$1; SALIDA=$2; W=$3; SDK=${4:-}
AQUI=$(cd "$(dirname "$0")" && pwd)
MKY=${MKYAFFS2IMAGE:-$AQUI/../mkyaffs2_build/mkyaffs2image}
rm -rf "$W"; mkdir -p "$W"
cp -R "$ARBOL" "$W/system"
rm -rf "$W/system/lost+found"
find "$W/system" -name .DS_Store -delete
python3 -I "$AQUI/parche_libui.py" "$W/system/lib/libui.so"
cat > "$W/system/etc/vold.conf" <<'VOLD'
volume_sdcard {
	emu_media_path	/devices/platform/goldfish_mmc.0/mmc_host/mmc0
	media_type	mmc
	mount_point	/sdcard
	ums_path	/devices/platform/usb_mass_storage/lun0
}
VOLD
cat >> "$W/system/etc/init.goldfish.sh" <<'SH'

# emulador: las apps del reloj esperan /imdata; apuntarlo a la sdcard.
# El sh de Donut no tiene 'test' ni '[': sin condicional (el rootfs se crea de cero en cada arranque).
mount -o remount,rw rootfs /
ln -s /sdcard /imdata
mount -o remount,ro rootfs /
SH
# qemu-props del SDK se queda esperando el fin de la lista de boot-properties del emulador 25.1.7
# y bloqueaba init.goldfish.sh (el enlace /imdata nunca se creaba): se lanza en segundo plano.
perl -pi -e 's#^/system/bin/qemu-props$#/system/bin/qemu-props &#' "$W/system/etc/init.goldfish.sh"
grep -q '^/system/bin/qemu-props &$' "$W/system/etc/init.goldfish.sh" || { echo "no pude poner qemu-props en segundo plano" >&2; exit 1; }
# zona horaria por defecto: la de la Mac al construir (ZONA=... para otra); un setprop posterior la reemplaza
ZONA=${ZONA:-$(readlink /etc/localtime 2>/dev/null | sed 's#.*/zoneinfo/##')}
if [ -n "$ZONA" ]; then printf 'persist.sys.timezone=%s\n' "$ZONA" >> "$W/system/build.prop"; fi
if [ "${SIN_FIRSTBOOT:-1}" = "1" ]; then
    rm -f "$W/system/app/it.kynetics.imwatch.firstboot.apk"
fi
for apk in ${QUITAR_APPS:-}; do
    case "$apk" in */*|..*|"") echo "QUITAR_APPS: nombre invalido: $apk" >&2; exit 1;; esac
    [ -f "$W/system/app/$apk" ] || { echo "QUITAR_APPS: no existe /system/app/$apk" >&2; exit 1; }
    rm -f "$W/system/app/$apk"
    echo "quitada /system/app/$apk"
done
# el kernel del emulador pide CheckJNI (android.checkjni=1); el reloj real no lo usa
printf '\n# emulador\ndalvik.vm.checkjni=false\n' >> "$W/system/build.prop"
# i'm Cloud falso. imagent llama a https://www.imcloud.com/imenterprise/updatedevice (puerto 443 fijo).
# Desde el emulador, 10.0.2.2 es el 127.0.0.1 de la Mac. El dominio real es de un tercero desde 2016:
# fijarlo aqui hace que nunca se busque por DNS. bionic lee /system/etc/hosts antes que el DNS.
# Los otros nombres que traen las apps o los datos de 2014 (NTP, Instagram, Google, feeds de news y
# stock) van al loopback del propio emulador: fallan al instante y nunca salen a internet.
NUBE_IP=${NUBE_IP:-10.0.2.2}
if [ "$NUBE_IP" != no ]; then
    [ -z "$(tail -c 1 "$W/system/etc/hosts")" ] || printf '\n' >> "$W/system/etc/hosts"
    {
        printf '%s\t\twww.imcloud.com\n' "$NUBE_IP"
        for h in pool.ntp.org api.instagram.com www.google.com news.google.com www.nasdaq.com; do
            printf '127.0.0.1\t\t%s\n' "$h"
        done
    } >> "$W/system/etc/hosts"
    grep -q "^$NUBE_IP[[:space:]][[:space:]]*www\.imcloud\.com\$" "$W/system/etc/hosts" \
        || { echo "no pude fijar www.imcloud.com en hosts" >&2; exit 1; }
fi
if [ -n "${XBIN_SDK:-}" ]; then
    # binarios del SDK 1.6; enlazan con libsqlite.so 3.5.9, libc, libm y libstdc++ del reloj.
    # fs_config de mkyaffs2image -f les pone 0755 root:shell.
    mkdir -p "$W/system/xbin"
    for f in sqlite3 nc; do
        if [ -f "$XBIN_SDK/$f" ]; then cp "$XBIN_SDK/$f" "$W/system/xbin/"; else echo "aviso: falta $XBIN_SDK/$f"; fi
    done
fi
if [ -n "$SDK" ]; then
    # vold: el del reloj solo acepta su eMMC (ruta fija .../mxs-mmc.1/.../mmcblk0p1) y rechaza la SD de goldfish
    for f in qemud qemu-props vold; do
        if [ -f "$SDK/$f" ]; then cp "$SDK/$f" "$W/system/bin/"; else echo "aviso: falta $SDK/$f"; fi
    done
    if [ -f "$SDK/sensors.goldfish.so" ]; then cp "$SDK/sensors.goldfish.so" "$W/system/lib/hw/"; else echo "aviso: falta sensors.goldfish.so"; fi
fi
"$MKY" -f "$W/system" "$SALIDA"
ls -l "$SALIDA"
