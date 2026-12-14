#!/bin/bash
# Perfil de memoria del i'm Watch. Solo lectura: solo hace lecturas por adb shell y no escribe nada en el reloj.
# Uso: herramientas/perfil_mem.sh [etiqueta]
#   Escribe en imwatch/perfil_memoria/<fecha>[_<etiqueta>]/ e imprime la carpeta al final.
# No lo corras mientras haya un dd, md5sum o adb pull grande en curso: sesga Buffers/Cached.
set -u
ETQ=${1:-}
OUT="$(cd "$(dirname "$0")/.." && pwd)"/perfil_memoria/$(date +%Y%m%d_%H%M%S)${ETQ:+_$ETQ}
ADB="$HOME/Library/Android/sdk/platform-tools/adb"
SER=${IMWATCH_SERIAL:-10.0.0.168:5555}
mkdir -p "$OUT"
r(){
  perl -e 'alarm 240; exec @ARGV' "$ADB" -s "$SER" shell "$2" 2>&1 | tr -d '\r' > "$OUT/$1"
  printf '%-24s %8s lineas\n' "$1" "$(wc -l < "$OUT/$1" | tr -d ' ')"
}
# Primero lo barato de /proc, antes de que el propio perfil mueva la memoria.
r uptime.txt           'cat /proc/uptime; cat /proc/loadavg; date; cat /proc/cmdline'
r meminfo.txt          'cat /proc/meminfo'
r vmstat.txt           'cat /proc/vmstat'
r buddyinfo.txt        'cat /proc/buddyinfo; echo; cat /proc/pagetypeinfo'
r zoneinfo.txt         'cat /proc/zoneinfo'
r slabinfo.txt         'cat /proc/slabinfo'
r iomem.txt            'cat /proc/iomem'
r swap_fs.txt          'cat /proc/swaps; echo; ls /sys/block; echo; cat /proc/filesystems; echo; cat /proc/modules'
r kconfig.txt          '/sbin/busybox zcat /proc/config.gz'
r lmk.txt              'for f in /sys/module/lowmemorykiller/parameters/*; do echo "$f: $(cat $f)"; done'
r sysctl_vm.txt        'for f in /proc/sys/vm/*; do echo "$f: $(cat $f)"; done'
r ps.txt               '/system/bin/ps; echo; /system/bin/ps -p'
r ps_threads.txt       '/system/bin/ps -t'
r procs.txt            'for p in /proc/[0-9]*; do echo "@@@ $p"; cat $p/cmdline; echo; echo "@@ oom_adj $(cat $p/oom_adj)"; cat $p/status; echo "@@ smaps"; cat $p/smaps; done'
r dumpsys_meminfo.txt  'dumpsys meminfo'
r dumpsys_activity.txt 'dumpsys activity'
r getprop.txt          'getprop'
r df_mount.txt         'df; echo; mount'
r rcfiles.txt          'for f in /*.rc /default.prop /system/build.prop /system/etc/*.rc /system/etc/*.sh /system/etc/*.conf; do echo "@@@ $f"; cat $f; done'
r system_ls.txt        'ls -l /system/app /system/framework /system/lib /system/xbin /system/bin /data/app /data/data'
r packages_xml.txt     'cat /data/system/packages.xml'
# toolbox dmesg lee el buffer completo (128 KiB); el de busybox solo 16 KiB.
r dmesg.txt            '/system/bin/dmesg'
r logcat_main.txt      'logcat -d -v time'
r logcat_events.txt    'logcat -d -b events -v time'
r cpu.txt              'cat /proc/cpuinfo; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_available_frequencies; cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor'
r imdata.txt           'ls -la / /imdata /sdcard; ls -l /dev/block /dev/block/vold'
# Datos de las dudas abiertas de analisis_memoria.md (seccion 6).
r extras.txt           'echo "== netdev_max_backlog"; cat /proc/sys/net/core/netdev_max_backlog; echo "== softnet_stat"; cat /proc/net/softnet_stat; echo "== scheduler"; cat /sys/block/mmcblk0/queue/scheduler; echo "== slab"; ls /sys/kernel/slab 2>&1 | head -3; cat /sys/kernel/slab/kmalloc-2048/order 2>&1; echo "== rootfs"; /sbin/busybox ls -lia /sbin /root /temp 2>&1; echo "== fb"; cat /sys/class/graphics/fb0/virtual_size /sys/class/graphics/fb0/bits_per_pixel 2>&1; echo "== logs"; ls -l /dev/log 2>&1; logcat -g 2>&1; logcat -b radio -g 2>&1; echo "== ss1btpm fd"; for p in /proc/[0-9]*; do case "$(cat $p/cmdline 2>/dev/null)" in *SS1BTPM*) echo $p; ls -l $p/fd;; esac; done; echo "== net"; cat /proc/net/dev; echo "== bt"; getprop | grep -i -E "bluetooth|bt\."; echo "== power"; cat /sys/class/power_supply/*/status /sys/class/power_supply/*/capacity 2>&1'
echo "$OUT"
