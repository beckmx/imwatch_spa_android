# Carga muneca.ko (encender la pantalla al girar la muñeca) una vez por arranque.
# Lo lanza el envoltorio /system/bin/rild. Se corre con /sbin/busybox sh.
#
# Para no cargarlo:      touch /data/local/muneca.no      (borrarlo para volver a cargarlo)
# Si el arranque anterior se cayó en el minuto siguiente a la carga, se desactiva solo
# (crea /data/local/muneca.no) para no quedar en un ciclo de reinicios.
B=/sbin/busybox
M=/system/lib/modules/muneca.ko
NO=/data/local/muneca.no
CARGANDO=/data/local/muneca.cargando

aviso() { echo "muneca-arranque: $*" > /dev/kmsg; }

$B mkdir /dev/muneca.lock 2>/dev/null || exit 0	# una sola vez por arranque (/dev es tmpfs)
$B sleep 45					# margen para entrar por adb si algo saliera mal
[ -e $NO ] && { aviso "desactivado ($NO)"; exit 0; }
$B grep -q '^muneca ' /proc/modules && exit 0
if [ -e $CARGANDO ]; then
	aviso "el arranque anterior se cayó al cargar: no cargo y creo $NO"
	$B touch $NO
	$B rm -f $CARGANDO
	exit 0
fi
$B touch $CARGANDO
$B sync
if $B insmod $M; then
	aviso "cargado"
else
	aviso "insmod falló"
fi
$B sleep 60
$B rm -f $CARGANDO
