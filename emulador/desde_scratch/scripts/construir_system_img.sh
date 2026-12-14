#!/bin/sh
# Construye un system.img yaffs2 (2048+64) para el emulador clasico API 4
# a partir del /system extraido del reloj. No toca el arbol de origen.
# Uso: construir_system_img.sh ARBOL_SYSTEM SALIDA.img TRABAJO [PIEZAS_SDK]
#   PIEZAS_SDK (opcional): carpeta con qemud, qemu-props y sensors.goldfish.so
#   sacados del system.img del SDK 1.6 (con unyaffs2.py).
#   SIN_FIRSTBOOT=0 en el entorno conserva el asistente de primer arranque.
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

# emulador: las apps del reloj esperan /imdata; apuntarlo a la sdcard
if test ! -e /imdata; then
    mount -o remount,rw rootfs /
    ln -s /sdcard /imdata
fi
SH
if [ "${SIN_FIRSTBOOT:-1}" = "1" ]; then
    rm -f "$W/system/app/it.kynetics.imwatch.firstboot.apk"
fi
# el kernel del emulador pide CheckJNI (android.checkjni=1); el reloj real no lo usa
printf '\n# emulador\ndalvik.vm.checkjni=false\n' >> "$W/system/build.prop"
if [ -n "$SDK" ]; then
    for f in qemud qemu-props; do
        if [ -f "$SDK/$f" ]; then cp "$SDK/$f" "$W/system/bin/"; else echo "aviso: falta $SDK/$f"; fi
    done
    if [ -f "$SDK/sensors.goldfish.so" ]; then cp "$SDK/sensors.goldfish.so" "$W/system/lib/hw/"; else echo "aviso: falta sensors.goldfish.so"; fi
fi
"$MKY" -f "$W/system" "$SALIDA"
ls -l "$SALIDA"
