# i'm Watch: plan de mejoras de memoria

Perfil analizado: `perfil_memoria/20261212_093206/` (12-dic-2026, 09:32; uptime 55.501 s, 15,4 h encendido). Línea base limpia, equivalente al paso 1 salvo el BT, que estaba apagado: `perfil_memoria/20261212_115320_base_reinicio/` (uptime 691 s, 10 min sin tocar el reloj, con USB y la pantalla siempre encendida) y la foto `t0_20261212_114319` (uptime 89,8 s, con el arranque ya terminado). Comparación completa en `perfil_memoria/linea_base.md`. Reloj: i.MX233 (ARM926EJ-S, ~454 MHz), 128 MiB de RAM, Android 1.6 (DRD35), kernel 2.6.35.7, sin swap, adb como root.

## 0. Aviso

> **Nada de esto se ha aplicado todavía al reloj.** El plan sale solo de archivos locales: no se usó adb y no se modificó nada en `perfil_memoria/20261212_093206/`, `particiones/` ni `respaldo_emmc/`. Todos los comandos los ejecutas tú, en el orden indicado.

- **El perfil está sesgado. La línea base limpia y la comparación están en `linea_base.md`.** Este perfil se tomó con 15,4 h de encendido (uptime 55.501 s), mientras el reloj calculaba el md5 de todo su eMMC, justo después de leerlo entero por adb. Por eso Buffers (21.896 kB) está inflado y la caché de archivos, desplazada. La línea base (`20261212_115320_base_reinicio`: 10 min tras reiniciar, sin tocar el reloj y con USB) da:
  - MemFree 27.704 kB, Buffers 3.524, Cached 46.624 y AnonPages 35.948 (perfil viejo: 1.904, 21.896, 12.300 y 72.020);
  - 26 procesos, 11 de ellos apps, con 68,0 MB de PSS (perfil viejo: 38 procesos, 24 apps y 78,8 MB);
  - ningún umbral del LMK cumplido y 0 kills desde el arranque;
  - con los pasos 9 y 10, MemFree + Buffers + Cached sube unos 9,2 MB, no 11,7;
  - las cifras anónimas por proceso de este perfil (Private_Dirty, heaps) son reales, pero de horas de uso: las 11 apps presentes en ambos perfiles suman aquí 27.720 kB de Private_Dirty y 21.196 kB en la línea base (+30,8 %).
- **Verificación.** Los hallazgos de las tres dimensiones (procesos y apps, kernel/LMK/VM, arranque y persistencia) pasaron una verificación adversarial. Ninguno quedó refutado y aquí ya están aplicadas sus correcciones. Estas son las que cambian el plan:
  - Las tablas de páginas cuestan 2 × VmPTE (PageTables 7.072 kB; ΣVmPTE 3.532 kB). Parar un nativo libera más de lo calculado al principio: rild 204 kB, keystore 156, debuggerd 108, console 116, audioserver 344.
  - Subir el umbral EMPTY del LMK a 7.168 páginas no libera RAM: solo pasa memoria de procesos en caché a caché de archivos. Queda fuera hasta tener un perfil en uso normal.
  - Borrar /recovery del rootfs no ahorra nada, porque ya no existe. Lo recuperable es /sbin/busybox (~1,8 MB).
  - `pm disable` mata procesos en el acto. Con un paquete de uid 10002 caen el acore de proveedores y LatinIME (los PID cambian en cada arranque), y el launcher se reinicia.
  - imagent sí vuelve a arrancar solo tras un kill (por alarma y por el broadcast IWS_WAKEUP de iws).
  - Clima: para revertir, primero `pm enable` y después devolver el nombre a su base de datos. En orden inverso, el launcher entra en bucle de cierres.
  - El tope de 4.096 para min_free_kbytes estaba mal justificado; 3.072 sigue siendo el valor propuesto.
  - Cada montaje de /imdata ejecuta fsck_msdos, con un pico transitorio de ~28 MiB.
  - No está demostrado que los eventos de batería causen los GC de system_server: iws también sondea cada 10 s con la pantalla encendida (apagada, cada 30 s y luego hasta cada 240 s). En `p1:/LOGCAT`, en 209 min sin USB y casi siempre con la pantalla apagada, system_server hizo 9,2 GC por hora, frente a ~108 por hora enchufado (línea base).
  - En este Mac, "montar" la ext3 significa extraer, editar y reempacar con `imgkit` sobre una copia. Al reloj se aplica archivo por archivo con adb, nunca la imagen entera con /system montado.
  - Restaurar de fábrica (`factory.upd` de p3) reescribe p5, formatea p6 y escribe en p4 un KERNEL.img distinto del actual.
- **Cifras recalculadas con `python3 -I`** sobre el perfil antes de escribir:
  - el reparto de la tabla de la sección 1, que suma exactamente 131.072 kB;
  - AnonPages 72.020 kB, frente a 71.971 estimados desde smaps (línea base: 35.948 frente a 36.034);
  - PageTables 7.072 kB = 2 × ΣVmPTE (7.064) (línea base: 3.736 frente a 2 × 1.864 = 3.728);
  - 78.811 kB de PSS en los 38 procesos reales (línea base: 67.998 kB en 26, sin el sh de la recolección);
  - la USS y el coste de kernel de cada proceso que se propone quitar;
  - los valores originales de `lmk.txt` y `sysctl_vm.txt`.
- **Convenciones.**
  - kB = KiB.
  - **PSS** reparte la memoria compartida entre los procesos que la usan.
  - **USS** es la memoria privada (Private_Clean + Private_Dirty). Al matar el proceso, el Private_Dirty, que es anónimo, vuelve a MemFree. El Private_Clean son páginas de archivo: siguen en Cached hasta que el kernel las recicla. Por eso MemFree + Buffers + Cached solo sube el «liberado anónimo» = Private_Dirty + el mismo coste de kernel.
  - "Liberado" = USS + tablas de páginas (2 × VmPTE) + pgd de 16 kB + 8 kB por hilo + ~4 kB de slab.
- Actualizado el 12-dic con la línea base limpia de las 11:53 (ver linea_base.md).

## 1. Diagnóstico

- **Kernel y ramdisk.** De los 128 MiB físicos, Linux gestiona 124.744 kB. En la línea base el kernel se queda con unos 17,3 MB: 6,3 MB reservados al arrancar y 10,9 MB dinámicos, la mitad (5,2 MB) en tablas de páginas y pilas de los procesos. Tras 15,4 h de uso eran unos 23 MB, con 16,6 dinámicos. El ramdisk fija otros ~3,9 MB que nunca se liberan: al menos 968 páginas (3.872 kB) según los listados de la línea base (binarios de /sbin 3.108 kB, 159 enlaces simbólicos de una página 636 kB, y /init, los .rc y default.prop 128 kB). meminfo los pasa a Unevictable a medida que vmscan los encuentra: 3.580 kB (895 páginas) en la línea base y 3.960 kB en el perfil viejo, 88 kB más que lo calculado, sin explicar (Mlocked 0).
- **Procesos.** En la línea base (uptime 691 s) hay 26 procesos con 68,0 MB de PSS y 46,7 MB de USS. Domina Dalvik: 11 apps (48,4 MB de PSS, 32,3 de USS y 21,2 de Private_Dirty) y system_server (10,2 MB de PSS y 5,5 de Private_Dirty). Los 14 nativos, zygote y betalogger incluidos, suman 9,5 MB de PSS, pero solo 2,8 MB de Private_Dirty. Tras 15,4 h de uso (perfil viejo) eran 38 procesos y 78,8 MB de PSS, con 24 apps y 56,0 MB de USS.
- **El ahorro grande está en lo que arranca solo en cada boot y hoy aporta poco o nada.** Son CalendarProvider, imagent, bluetooth.api, appointments, weather, android.process.media y LatinIME. En la línea base suman 11,9 MB de USS y 14,0 MB con su coste de kernel; de eso, 12,6 MB son anónima + kernel, lo que sube MemFree + Buffers + Cached. Tras 15,4 h de uso eran 13,9 y 16,1 MB. Se suman ~0,5 MB estimados, sin medir, de ApplicationsProvider y GoogleSearch.
- **LMK.** En el perfil viejo había 12 apps vacías (adj 15, 23,6 MB de USS); en la línea base solo hay una, imagent (USS 1.692 kB). Son caché, y el LMK las recicla cuando Buffers + Cached bajan de 24 MiB.
  - En la foto no actuaba porque el md5sum infló Buffers (vmstat: nr_file_pages 8.544 > 6.144).
  - En uso normal sí funciona: a las 08:08 había 13,4 MiB libres y 19,0 MiB de caché (logcat_events, watchdog_meminfo).
  - Los 2 kills de la ventana visible del dmesg fueron de apps vacías.
- **Problemas de kernel reales, pero acotados:**
  - Reserva mínima para asignaciones atómicas: min_free_kbytes 1.442. En dmesg [44918.32] hay fallos de skb del gadget Ethernet USB (g_ether) durante una avalancha de ~17,9 M de tramas. En la línea base el Mac usa la configuración CDC ECM, no RNDIS.
  - ~3,6–4,0 MB de rootfs no expulsable (Unevictable: 3.580 kB en la línea base, 3.960 en el perfil viejo).
  - Un evento de batería cada ~1,2 s de media, con mediana de 1,1 s (5.694 en 116 min, ~49 por minuto). La línea base da lo mismo: 552 en 11,1 min (49,5 por minuto), igual de 94 a 99 % que al 100 %, siempre en estado «cargando». Los dos perfiles se tomaron con USB conectado: no hay ningún dato desenchufado.
- **Orden recomendado:**
  1. Quitar lo que arranca solo (Nivel 1, bloque B).
  2. Probar en caliente los ajustes de kernel (bloque A).
  3. Fijarlos con un gancho en /system (Nivel 2).

  Un kernel nuevo (Nivel 3) solo aporta un ahorro grande si incluye zram.

**Reparto de los 128 MiB.** Para que la tabla sume, cada fila de procesos cuenta solo su memoria anónima: heaps, Dalvik y pilas, su parte de AnonPages (35.948 kB en la línea base `20261212_115320_base_reinicio`; 72.020 kB en el perfil viejo). Su código mapeado (.so, dex, apk) va en la fila de caché.

| Destino | kB | % | Detalle |
|---|---:|---:|---|
| Reservado antes de Linux | 6.328 | 4,8 | código y datos del kernel, mem_map (128 MiB − MemTotal) |
| Kernel dinámico | 10.944 | 8,3 | slab 4.260 · tablas de páginas 3.736 · pilas 1.512 · otros 1.436 |
| rootfs y tmpfs (no expulsables) | 4.504 | 3,4 | ramdisk ≈ 3.960, estimado como en el perfil viejo (busybox ≈ 1.800; el `ls` de extras.txt da ≥ 3.872): 3.580 ya en Unevictable y ~380 aún en la LRU de archivos · shmem 544 |
| Nativos (14, con zygote y betalogger) | 3.297 | 2,5 | PSS 9.483 · USS 6.628 · Private_Dirty 2.784 |
| system_server | 6.027 | 4,6 | PSS 10.155 · USS 7.712 · Private_Dirty 5.508 |
| Apps adj 0–1: launcher, iws, acore de proveedores, LatinIME | 12.819 | 9,8 | PSS 27.816 · USS 20.592, de ellos 7.680 de Private_Clean del acore 1924 (APK mapeados) |
| Apps adj 2–14: bluetooth.api (adj 2) y 5 con providers | 11.934 | 9,1 | PSS 17.606 · USS 10.052; todas arrancan solas en el boot |
| Apps adj 15: 1 vacía en caché (imagent) | 1.889 | 1,4 | PSS 2.938 · USS 1.692; la recicla el LMK y vuelve sola |
| Recolección y ajuste | −18 | 0,0 | sh 2731 del perfil (68) menos el exceso del estimado sobre AnonPages (86) |
| Caché de archivos expulsable | 45.644 | 34,8 | Buffers 3.524 + Cached 46.624 − ramdisk 3.960 − shmem 544; incluye el código mapeado (Mapped 33.132) |
| Libre | 27.704 | 21,1 | MemFree |
| **Total** | **131.072** | | 128 MiB |

Fuentes: `meminfo.txt`, `procs.txt` (smaps sumado por proceso), `iomem.txt`, `lmk.txt`, `vmstat.txt`.

## 2. Nivel 1: pruebas en vivo por adb

Hay dos bloques:

- **Bloque A** (kernel, daemons, rootfs): se pierde al reiniciar.
- **Bloque B** (`pm disable` / `pm uninstall`): también se aplica por adb, pero **persiste en /data/system/packages.xml**. No se deshace reiniciando, sino con los comandos de 2.5.

### 2.1 Preparación (en el Mac)

```sh
export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"
export ANDROID_SERIAL=10.0.0.168:5555          # adb apunta a este reloj sin -s
P=pruebas
mkdir -p "$P"

# medir <etiqueta>: guarda una foto ligera en $P/<fecha>_<etiqueta>/ e imprime un resumen
medir() {
  d="$P/$(date +%Y%m%d_%H%M%S)_$1"; mkdir -p "$d"
  for f in meminfo vmstat zoneinfo buddyinfo; do adb shell cat /proc/$f | tr -d '\r' > "$d/$f.txt"; done
  adb shell 'cat /sys/module/lowmemorykiller/parameters/adj /sys/module/lowmemorykiller/parameters/minfree /proc/sys/vm/min_free_kbytes /proc/sys/vm/oom_dump_tasks /proc/sys/vm/lowmem_reserve_ratio /proc/sys/vm/dirty_background_ratio /proc/sys/vm/dirty_ratio /proc/sys/net/core/netdev_max_backlog' | tr -d '\r' > "$d/ajustes.txt"
  adb shell ps | tr -d '\r' > "$d/ps.txt"
  adb shell 'for p in /proc/[0-9]*; do echo "$p $(cat $p/oom_adj)"; done' | tr -d '\r' > "$d/oom_adj.txt"
  adb shell getprop | tr -d '\r' > "$d/getprop.txt"
  adb shell dumpsys meminfo | tr -d '\r' > "$d/dumpsys_meminfo.txt"
  adb shell /system/bin/dmesg | tr -d '\r' > "$d/dmesg.txt"
  grep -E '^(MemFree|Buffers|Cached|AnonPages|PageTables|KernelStack|Unevictable):' "$d/meminfo.txt"
  grep -E '^(nr_free_pages|nr_file_pages|pgmajfault|allocstall) ' "$d/vmstat.txt"
  echo "procesos: $(( $(wc -l < "$d/ps.txt") - 1 ))   carpeta: $d"
}
```

Reglas durante las pruebas:

- **Mide siempre en el mismo punto:** 10 minutos después de que aparezca la esfera tras reiniciar, sin abrir apps y con el cargador en el mismo estado.
- **Nada de carga extra mientras mides:** ni `dd`, ni md5, ni `adb pull` grandes.
- **Bluetooth encendido y teléfono emparejado.** En el perfil estaba apagado (settings.db de p6: `bluetooth_on=0`), así que ningún cambio se ha probado todavía con el enlace activo.
- **Sin `[` ni `test`.** El `adb shell` del reloj no los tiene, así que los bucles usan `case`.
- **Cada `pm`, `am` o `ime` arranca una VM Dalvik (~3,9 MB)** y puede hacer que el LMK mate apps en caché. Ya pasó a las 07:58:13–14:
  - logcat_main: `AndroidRuntime START` y, un segundo después, `it.kynetics.imwatch.settings ... has died`;
  - dmesg [49905.35]: el kill correspondiente.

### 2.2 Paso 1: línea base

```sh
adb reboot          # espera 10 min desde que aparece la esfera
medir base
```

Anota la última línea de `ajustes.txt`: es `netdev_max_backlog`. La línea base ya lo midió: 1000, el valor de serie de 2.6.35. Compruébalo igual antes de cambiarlo.

### 2.3 Bloque A: se pierde al reiniciar

**Paso 2. Reserva de memoria libre y cola de red.**

```sh
adb shell 'echo 3072 > /proc/sys/vm/min_free_kbytes'
adb shell 'echo 300 > /proc/sys/net/core/netdev_max_backlog'
adb shell 'echo 1 > /proc/sys/vm/oom_dump_tasks'
adb shell cat /proc/zoneinfo | grep -E '^Node|^ +(min|low|high) +[0-9]'
```

- **Resultado esperado** en zoneinfo (min/low/high, en páginas):
  - DMA: 96/120/144 (antes 45/56/67);
  - Normal: 672/840/1008 (antes 315/393/472).
- **Por qué:** con 1.442, la banda reservada a asignaciones atómicas es de solo 196 páginas en la zona Normal.
  - El fallo de dmesg [44918.32] (`page allocation failure. order:0, mode:0x4020` en `rx_submit` del gadget USB) ocurrió con las dos zonas justo en ese límite.
  - Con 3.072, la banda sube a 420 páginas.
  - También protege la recepción de la UART del Bluetooth, que asigna en modo atómico.
- **Coste:** solo bajo presión. Entonces kswapd mantiene entre ~2,0 y ~2,4 MB más libres: la suma de marcas low pasa de 449 a 960 páginas y la de high, de 539 a 1.152 (+613 = 2.452 kB). Es más o menos una app vacía menos en caché. En reposo no cambia nada: la línea base tiene 6.926 páginas libres.
- **netdev_max_backlog 300:** limita a ~600 KiB los skbs encolados en una ráfaga; antes el tope era ~2 MiB, y en el fallo había 814 objetos kmalloc-2048 retenidos.
- **oom_dump_tasks 1:** solo añade diagnóstico si llega a actuar el OOM killer del kernel.

**Paso 3 (opcional, efecto marginal). Hueco del LMK para procesos ocultos.**

```sh
adb shell 'echo 0,1,2,9,14,15 > /sys/module/lowmemorykiller/parameters/adj'
```

Con esto, los procesos con adj 7–8 (un servicio en segundo plano o la app oculta más reciente) solo mueren con menos de 16 MiB de caché, en vez de 20. No toques `minfree`.

**Paso 4. Daemons nativos sin uso.**

```sh
adb shell stop ril-daemon     # 204 kB: no hay módem (getprop sin rild.libpath)
adb shell stop keystore       # 156 kB: solo sirve a VPN y Wi-Fi, que este kernel no tiene
adb shell stop debuggerd      # 108 kB: sin tombstones de fallos nativos
# opcionales:
# adb shell stop console      # 116 kB: pierdes la shell root por la UART (ttyAM0)
# adb shell stop audioserver  # 344 kB: pierdes el audio de llamadas por BT HFP
adb shell getprop | grep -E 'init.svc.(ril-daemon|keystore|debuggerd|console|audioserver)'
```

Resultado esperado: `stopped` en los que pares. Evidencia: `procs.txt` (pids 1784, 1789, 1783, 1780 y 1792), kconfig sin WLAN, PPP ni IPsec, y `/data/misc/keystore` vacío en p6.

**Paso 5. busybox fuera de la RAM.**

```sh
adb shell /sbin/busybox ls -li /sbin
```

La 3.ª columna es el número de enlaces. Si busybox tiene más de 1, son enlaces duros: para aquí, porque borrarlo no liberaría nada. En la línea base tiene 1 (inodo 66) y los 157 applets son enlaces simbólicos: el paso libera 451 páginas y el enlace nuevo ocupa 1.

```sh
adb shell 'cat /sbin/busybox > /data/local/tmp/busybox'
adb shell chmod 0755 /data/local/tmp/busybox
adb shell /data/local/tmp/busybox md5sum /sbin/busybox /data/local/tmp/busybox   # deben coincidir
adb shell /system/bin/rm /sbin/busybox
adb shell /system/bin/ln -s /data/local/tmp/busybox /sbin/busybox
adb shell cat /proc/meminfo | grep Unevictable    # esperado entre 1.776 y 2.072 kB (línea base 3.580; rootfs sin busybox = 518 páginas)
adb shell /sbin/busybox ls /sbin                  # los applets siguen respondiendo
```

Evidencia: en `procs.txt`, el md5sum (pid 20879) mapea `/sbin/busybox` (rootfs, inodo 66) con un segmento r-xp de 1.800 kB. El rootfs es RAM no expulsable (Unevictable 3.960 kB en el perfil viejo; 3.580 kB en la línea base).

**Paso 6. Liberar la caché de procesos.** Es momentáneo y prepara el bloque B.

```sh
# ensayo: solo lista los PID con oom_adj 15
adb shell 'for p in /proc/[0-9]*; do case "$(cat $p/oom_adj)" in 15) echo "${p#/proc/}";; esac; done'
# real
adb shell 'for p in /proc/[0-9]*; do case "$(cat $p/oom_adj)" in 15) kill -9 "${p#/proc/}";; esac; done'
```

- Hace lo mismo que el LMK. Tras reiniciar solo hay un proceso con adj 15, imagent (USS 1.692 kB): libera ~2,0 MB, 1,7 de ellos de anónima + kernel. Los ~23,6 MB del perfil viejo eran 12 apps vacías acumuladas en 15,4 h de encendido, imagent incluido.
- Esas apps no vuelven solas, salvo imagent.
- Si el ensayo da error de sintaxis, es que el sh del reloj no acepta `${p#/proc/}`. En ese caso usa `read pid x < $p/stat; kill -9 $pid`.

**Paso 7. Medir el bloque A.**

```sh
medir bloqueA
adb shell /system/bin/dmesg | grep -E 'allocation failure|sigkill'
```

Resultado esperado frente a `base`:

- Unevictable baja ~1,8 MB.
- Hay 3 procesos nativos menos.
- MemFree sube por lo que liberan los pasos 4 a 6; la reserva del paso 2 no se nota en reposo. busybox pasa 1.800 kB de Cached a MemFree, así que MemFree + Buffers + Cached no lo refleja: míralo en Unevictable.

Después deja el reloj varias horas en uso normal y repite el `grep` de dmesg. No debe aparecer `page allocation failure`.

**Experimentos opcionales.** Prueba uno a la vez, fuera del orden principal:

| Experimento | Comando | Revertir (valor original) | Nota |
|---|---|---|---|
| lowmem_reserve_ratio | `adb shell "echo '1024 32' > /proc/sys/vm/lowmem_reserve_ratio"` | `adb shell "echo '256 32' > /proc/sys/vm/lowmem_reserve_ratio"` | +336 kB usables de la zona DMA; riesgo desconocido si algún driver pide GFP_DMA en caliente |
| dirty | `adb shell 'echo 5 > /proc/sys/vm/dirty_background_ratio; echo 10 > /proc/sys/vm/dirty_ratio'` | `adb shell 'echo 10 > /proc/sys/vm/dirty_background_ratio; echo 20 > /proc/sys/vm/dirty_ratio'` | impacto ~0 |
| slab kmalloc-2048 a orden 0 | `adb shell 'cat /sys/kernel/slab/kmalloc-2048/order; echo 0 > /sys/kernel/slab/kmalloc-2048/order'` | `adb shell 'echo 2 > /sys/kernel/slab/kmalloc-2048/order'` | hacerlo con usb0 en reposo; no habría evitado el fallo observado |
| Límite de procesos del AMS | `adb shell service call activity 51 i32 4` | `adb shell service call activity 51 i32 0` (lee antes el valor con `... activity 52`) | **riesgo alto, no recomendado**: el primero en caer sería el acore de proveedores (uid 10002) y, con él, HOME |

### 2.4 Bloque B: por adb, pero persiste en /data

El orden importa:

1. Haz antes el paso 6 (liberar la caché).
2. Lanza los `pm` seguidos.
3. Reinicia una sola vez, al final.

**Paso 8. La trampa del clima: renombra su base de datos antes que nada.**

```sh
adb shell mv /data/data/it.kynetics.imwatch.weather/databases/imwatch_weather.db /data/data/it.kynetics.imwatch.weather/databases/imwatch_weather.db.off
```

- **El fallo:** el launcher (`WeatherView.setWeather`) comprueba si existe ese archivo y, si existe, hace `query()` y `moveToFirst()` sin comprobar null. Si weather está desactivado y la base sigue presente, salta un NullPointerException en HOME y el launcher entra en bucle de cierres.
- **La consecuencia:** mientras HOME no esté, iws pierde su adj 0, que le da el bind desde LauncherActivity (`dumpsys_activity.txt`, línea 436). El enlace con el teléfono queda entonces expuesto al LMK.

**Paso 9. Paquetes de uid propio o system.** No tumban HOME.

```sh
adb shell pm disable com.android.providers.calendar          # 2,1 MB (1,9 anónima)
adb shell pm disable it.kynetics.imwatch.imagent             # 2,0 MB (1,7 anónima)
adb shell pm disable it.imwatch.bluetooth.api                # 1,9 MB (1,7 anónima)
adb shell pm disable it.kynetics.imwatch.appointments        # 2,0 MB (1,8 anónima; 2,7 tras horas de uso)
adb shell pm disable it.kynetics.imwatch.weather             # 1,8 MB (1,7 anónima; 2,9 tras horas de uso); riesgo medio: solo después del paso 8
adb shell pm disable com.android.settings/.widget.SettingsAppWidgetProvider   # 0 hoy; evita arrancar Settings (~2 MB)
```

**Paso 10. Paquetes de uid 10002 (shared).** Con el primero caen el acore de proveedores (uid 10002) y LatinIME, y HOME se reinicia una vez. Lánzalos seguidos.

```sh
adb shell pm disable com.android.providers.applications
adb shell pm disable com.android.googlesearch                # los dos: ~0,5 MB estimados
# adb shell pm disable com.android.inputmethod.latin         # 1,8 MB (1,7 anónima; 2,7 tras horas de uso); riesgo medio: sin teclado en pantalla
```

**Paso 11. Riesgo medio.** Aplica solo los que encajen con tu uso.

```sh
adb shell pm disable com.android.providers.downloads                    # 2,4 MB (2,2 anónima) junto con la línea siguiente, solo si nadie abre MediaProvider: con USB y adb lo abre al arrancar la notificación de ADB, que suena (línea base)
adb shell pm disable com.android.providers.media/.MediaScannerReceiver  # /sdcard deja de indexarse para música y galería
# adb shell pm disable it.imwatch.alarmclock/.AlarmInitReceiver         # 1,7 MB (1,6 anónima); solo si no usas alarmas
# adb shell pm disable it.kynetics.imwatch.email                        # 0 en la línea base (no residente); 3,4 MB cuando se abre; solo si no usas el teléfono acompañante
# adb shell pm disable it.kynetics.imwatch.images                       # 0 en la línea base (no residente); 3,1 MB cuando se abre; ídem
```

**Paso 12. Desinstalar las demos de /data/app.** Guarda antes los APK.

```sh
mkdir -p "$P/apk_respaldo"
for a in com.example.android.gestures.demo com.example.android.gestures.demo.list in.wptrafficanalyzer.viewpagerdemo it.imwatch.sample.numpad; do
  adb pull /data/app/$a.apk "$P/apk_respaldo/" && adb shell pm uninstall $a
done
```

Liberan 6,4 MB solo cuando se abren, porque no arrancan solas.

Opcional, solo libera flash (0 de RAM): imoticon (14,2 MB más 0,9 MB de odex) e imwatchd, que no tiene ningún componente y no se puede lanzar.

```sh
for a in it.imwatch.imoticon com.example.imwatchd; do
  adb pull /data/app/$a.apk "$P/apk_respaldo/" && adb shell pm uninstall $a
done
```

Las apps de nube de /system/app (facebook, twitter, news, stockmarket, instagram, imarket) solo las arranca imagent: tras el paso 9 ya no ocupan RAM.

Evidencia por paquete:

| Paquete | Proceso en `procs.txt` | Por qué sobra |
|---|---|---|
| com.android.providers.calendar | línea base: pid 1968, adj 14, USS 1.804 (Private_Dirty 1.616); viejo: 1961, USS 1.784 | Lo arrancan BOOT_COMPLETED y su propia alarma. calendar.db no tiene eventos y `appwidgets.xml` es `<gs />`. |
| it.kynetics.imwatch.imagent | línea base: 1989, adj 15 (empty), USS 1.692 (Private_Dirty 1.384); viejo: 1997, USS 1.396 | Es el agente de i'm Cloud y solo guarda KEY_DEVICE_ID. Es el único NTP automático, pero `auto_time=0`. |
| it.imwatch.bluetooth.api | línea base: 1996, adj 2 (started-services), USS 1.576 (Private_Dirty 1.368); viejo: 2005, adj 7 (bg-services), USS 1.528 | Ninguna otra APK lo usa. No es la pila BT: esa es SS1BTPM. |
| it.kynetics.imwatch.appointments | línea base: 1979, adj 14, USS 1.756 (Private_Dirty 1.472); viejo: 1987, USS 2.372 | Tiene 2 citas de 2014. |
| it.kynetics.imwatch.weather | línea base: 1907, adj 14, USS 1.472 (Private_Dirty 1.336); viejo: 1890, USS 2.544 | Lo arranca el launcher. Su base tiene 12 filas de 2014. |
| ApplicationsProvider + GoogleSearch | dentro del acore de proveedores (1924 en la línea base, 1908 en el viejo): 46 AssetManagers y 42 APK ajenos mapeados, con 7.484 kB de Private_Clean | Solo sirven a la búsqueda global, que el reloj no tiene. |
| Widget de Settings | no residente | `appwidgets.xml` es `<gs />`. CLOSE_SYSTEM_DIALOGS, que se emite con cada HOME, puede arrancar Settings. |
| DownloadProvider + MediaScannerReceiver | línea base: android.process.media 1887, adj 14, USS 2.052 (Private_Dirty 1.852), arrancado por MediaProvider; viejo: 1941, USS 1.944 | Downloads no tiene usuarios. El escáner solo indexa /sdcard. |
| LatinIME | línea base: 1943, adj 1, USS 1.540 (Private_Dirty 1.396); viejo: 1927, USS 2.332 | Solo 6 apps tienen campos de texto. |
| AlarmInitReceiver | línea base: alarmclock 1955, adj 14, USS 1.392 (Private_Dirty 1.308); viejo: 1950, USS 1.440 | Hay 3 alarmas y todas tienen `enabled=0`. |
| email / images | no residentes en la línea base; viejo: 6216 / 2400, adj 14 | Se abrieron a mano. email además rearranca con cada cambio de estado de llamada. |
| Demos | no residentes en la línea base; viejo: 9127, 9028, 9046, adj 15 | Se abrieron a mano a las 05:51 y son debuggable. |

**Paso 13. Un solo reinicio.**

```sh
adb reboot
```

**Paso 14. Medir y validar** 10 minutos después de que aparezca la esfera.

```sh
medir bloqueB
grep -E 'calendar|imagent|bluetooth.api|appointments|weather|process.media|inputmethod' "$P"/*_bloqueB/ps.txt   # nada, o solo lo que no desactivaste
pid=$(adb shell ps | tr -d '\r' | awk '/imwatch.iws/{print $2}'); adb shell cat /proc/$pid/oom_adj        # debe ser 0
adb logcat -d | grep -E 'FATAL EXCEPTION|NullPointerException|has died'
```

Resultado esperado frente a `base` (`20261212_115320_base_reinicio`): MemFree + Buffers + Cached sube unos 9,2 MB con los pasos 9 y 10 (0,5 de ellos estimados). La USS + kernel de esos procesos es 10,3 MB, pero su Private_Clean son páginas de archivo: tras el reinicio no llegan a leerse, esa memoria queda en MemFree en vez de en Cached y la suma no cambia. Si además desactivas LatinIME y media, sube unos 13,1 MB. Pero el paso 14 se mide por USB con adb: al arrancar suena la notificación de ADB, que abre MediaProvider, y android.process.media vuelve, como en la línea base. Espera entonces unos 10,9 MB y que el `grep` siga mostrando `process.media`.

Comprobaciones con el Bluetooth encendido:

- La esfera y las quick apps se ven, y no hay cierres en bucle.
- Con el teléfono emparejado, llegan las notificaciones de llamadas y mensajes (iws).
- Si quitaste LatinIME, puedes entrar en watcht y emparejar por BT con PIN; si no, reactívalo.
- Si quitaste email, el launcher habrá guardado una app al azar en el slot 2 de quick apps.

### 2.5 Revertir el Nivel 1

**Bloque A.** Reiniciar lo deshace todo. Sin reiniciar, estos son los valores originales exactos (`lmk.txt`, `sysctl_vm.txt`):

```sh
adb shell 'echo 1442 > /proc/sys/vm/min_free_kbytes'
adb shell 'echo 1000 > /proc/sys/net/core/netdev_max_backlog'   # o el valor anotado en el paso 1
adb shell 'echo 0 > /proc/sys/vm/oom_dump_tasks'
adb shell 'echo 0,1,2,7,14,15 > /sys/module/lowmemorykiller/parameters/adj'
adb shell 'echo 1536,2048,4096,5120,5632,6144 > /sys/module/lowmemorykiller/parameters/minfree'
adb shell "echo '256 32' > /proc/sys/vm/lowmem_reserve_ratio"
adb shell 'echo 10 > /proc/sys/vm/dirty_background_ratio; echo 20 > /proc/sys/vm/dirty_ratio'
adb shell 'echo 2 > /sys/kernel/slab/kmalloc-2048/order'
adb shell service call activity 51 i32 0
for s in ril-daemon keystore debuggerd console audioserver; do adb shell start $s; done
```

El enlace de busybox y los procesos matados solo se recuperan reiniciando. Después del reinicio, borra la copia: `adb shell rm /data/local/tmp/busybox`.

**Bloque B.** Reactiva solo lo que desactivaste:

```sh
for x in com.android.providers.calendar it.kynetics.imwatch.imagent it.imwatch.bluetooth.api \
         it.kynetics.imwatch.appointments com.android.settings/.widget.SettingsAppWidgetProvider \
         com.android.providers.applications com.android.googlesearch com.android.providers.downloads \
         com.android.providers.media/.MediaScannerReceiver it.imwatch.alarmclock/.AlarmInitReceiver \
         it.kynetics.imwatch.email it.kynetics.imwatch.images com.android.inputmethod.latin; do
  adb shell pm enable $x
done
adb shell ime enable com.android.inputmethod.latin/.LatinIME
adb shell ime set com.android.inputmethod.latin/.LatinIME
# clima: primero enable y DESPUÉS el nombre de la base (al revés, HOME entra en bucle)
adb shell pm enable it.kynetics.imwatch.weather
adb shell mv /data/data/it.kynetics.imwatch.weather/databases/imwatch_weather.db.off /data/data/it.kynetics.imwatch.weather/databases/imwatch_weather.db
for a in "$P"/apk_respaldo/*.apk; do adb install "$a"; done
adb reboot
```

Notas:

- `pm enable` deja el estado `enabled` explícito en packages.xml, mientras que el original era `default`. Para estos paquetes el efecto es el mismo, y el `pm` de 1.6 no tiene comando para volver a `default`.
- Si reactivas email, reasigna a mano el slot 2 de quick apps.

## 3. Nivel 2: cambios permanentes en /system (p5) con imgkit

macOS no monta ext3 sin FUSE. `herramientas/imgkit` hace el equivalente:

1. `extraer` copia todo el sistema de archivos a `<dir>/arbol` y guarda dueño, modo y md5 de cada ruta en `manifest.json`. Trabaja sobre una copia con el journal aplicado, porque p5 tiene `needs_recovery`.
2. Editas los archivos en `<dir>/arbol`.
3. `empacar` copia la imagen original y le aplica solo los cambios con `debugfs -w`. Después verifica la salida con `e2fsck -fn`.

Las imágenes de `particiones/` nunca se escriben.

La imagen empacada es la referencia verificada y el respaldo. **Al reloj se aplica archivo por archivo con adb**: /system está montado en lectura-escritura (`df_mount.txt`: `/dev/block/mmcblk0p5 on /system type ext3 (rw,...)`) y escribir la partición entera con el sistema montado corrompería el ext3. Flashear la imagen completa queda fuera de este plan.

### 3.1 Qué se cambia en la imagen

| Ruta en p5 (en el reloj: `/system/...`) | Acción | ¿Depende de un gancho de arranque? |
|---|---|---|
| `/bin/rild` → `/bin/rild.orig` | renombrar; conserva 1000:1000, 0755 (inodo 4182, 5.604 B) | no: queda de respaldo y no se ejecuta |
| `/bin/rild` (nuevo) | script del gancho (3.3), 0:0, 0755 | **es el gancho**: `service ril-daemon` de init.rc, `user root` |
| `/xbin/` y `/xbin/busybox` (nuevos) | copia exacta de `/sbin/busybox` del reloj, 0:0, 0755 | **sí**: el gancho cambia en cada arranque `/sbin/busybox` por un enlace a `/system/xbin/busybox` |
| `/etc/vold.conf` (+ `/etc/vold.conf.orig`) | quitar la línea `ums_path` | no: vold lo lee al arrancar |
| `/bin/fsck_msdos` (opcional) | modo 0644 | no: vold lo comprueba en cada montaje |
| `/build.prop` (opcional) | añadir `ro.CONTENT_PROVIDER_ADJ=15` | no: init lo carga antes de `on boot` |
| `/framework/framework.jar` (opcional, al final) | recortar la entrada `preloaded-classes` | no: lo lee zygote |
| `/app/X.apk` → `/app.off/X.apk` (opcional) | mover APKs ya desactivados con `pm` | no: PackageManager al arrancar |

**Ajustes que solo aplica el gancho** (`/system/bin/rild`, lanzado por `service ril-daemon`):

- min_free_kbytes 3.072;
- netdev_max_backlog 300;
- oom_dump_tasks 1;
- el hueco adj 9 del LMK (opcional);
- `stop keystore` y `stop debuggerd`, y `console`/`audioserver` si lo eliges;
- el enlace de busybox.

El estado de `pm disable` (bloque B) no está en p5 sino en p6 (`/data/system/packages.xml`), y ya es persistente.

### 3.2 Flujo con el kit

```sh
cd .
K=herramientas/imgkit
$K info particiones/mmcblk0p5_system_ext3.img
$K extraer particiones/mmcblk0p5_system_ext3.img trabajo/p5_memoria    # trabajo/p5 ya existe: usa otra carpeta
A=trabajo/p5_memoria/arbol

# 1) busybox: se copia del reloj en marcha (el ramdisk vive en p4 y no se toca)
mkdir $A/xbin
adb pull /sbin/busybox $A/xbin/busybox
chmod 0755 $A/xbin/busybox

# 2) gancho
mv $A/bin/rild $A/bin/rild.orig
#    crea $A/bin/rild con el contenido de 3.3
chmod 0755 $A/bin/rild

# 3) vold.conf sin ums_path
cp -p $A/etc/vold.conf $A/etc/vold.conf.orig
sed -i '' '/ums_path/d' $A/etc/vold.conf

# 4) dueños y modos
cat > trabajo/p5_memoria/metadatos.json <<'EOF'
{
  "/bin/rild":      {"uid": 0,    "gid": 0,    "modo": "0755"},
  "/bin/rild.orig": {"uid": 1000, "gid": 1000, "modo": "0755"}
}
EOF

# 5) revisar y empacar
$K diff trabajo/p5_memoria
$K empacar trabajo/p5_memoria trabajo/p5_memoria.img
$K stat trabajo/p5_memoria.img /bin/rild
$K cat  trabajo/p5_memoria.img /bin/rild
$K ls   trabajo/p5_memoria.img /xbin
$K cat  trabajo/p5_memoria.img /etc/vold.conf
```

- `diff` debe mostrar solo estos cambios:
  - `/bin/rild` modificado;
  - nuevos `/bin/rild.orig`, `/xbin`, `/xbin/busybox` y `/etc/vold.conf.orig`;
  - `/etc/vold.conf` modificado.
- p5 tiene 15.295 KiB libres, así que busybox (~1,8 MB) cabe de sobra.
- Si ya hiciste el paso 5 de 2.3 y no has reiniciado, `/sbin/busybox` es un enlace. Reinicia antes, o copia `/data/local/tmp/busybox`, que es idéntico (md5 comprobado en ese paso).

### 3.3 Contenido de `/bin/rild` (gancho de arranque)

**Por qué rild:**

- init.rc (ramdisk) lo define como `service ril-daemon /system/bin/rild` con `user root`, sin `disabled` ni `oneshot` (`rcfiles.txt` 343–347).
- Lo lanza en `class_start` después de escribir los valores de fábrica del LMK y de la VM (`rcfiles.txt` 236–240).
- Sin módem, rild solo duerme.
- Ningún dex del sistema reescribe el LMK ni /proc/sys/vm, así que lo que escriba el gancho es el valor final.

```sh
#!/system/bin/sh
# Gancho de arranque de memoria del i'm Watch. Sustituye a /system/bin/rild.
# init lo lanza como root (service ril-daemon en init.rc, user root) despues
# de que 'on boot' escribe los valores de fabrica del LMK y de la VM.
# El rild original (sin modem, no hace nada) queda en /system/bin/rild.orig.
# Prueba manual sin parar el servicio:  sh /system/bin/rild prueba
# Revertir:  mv /system/bin/rild.orig /system/bin/rild ; sync ; reboot

# 1) VM y red. Originales: min_free_kbytes 1442, netdev_max_backlog 1000 (serie), oom_dump_tasks 0
echo 3072 > /proc/sys/vm/min_free_kbytes
echo 300 > /proc/sys/net/core/netdev_max_backlog
echo 1 > /proc/sys/vm/oom_dump_tasks
# Opcional, efecto marginal. Original: 0,1,2,7,14,15
# echo 0,1,2,9,14,15 > /sys/module/lowmemorykiller/parameters/adj

# 2) Daemons sin uso en este reloj
/system/bin/stop keystore
/system/bin/stop debuggerd
# /system/bin/stop console        # shell root por la UART

# 3) busybox fuera de la RAM: el del ramdisk se cambia por un enlace a /system
if /system/xbin/busybox ls /system/xbin/busybox > /dev/null 2>&1; then
    /system/bin/rm /sbin/busybox
    /system/bin/ln -s /system/xbin/busybox /sbin/busybox
fi

# 4) Esperar dev.bootcomplete=1. Lo pone PhoneWindowManager.systemReady a ~37 s,
#    antes de HOME, de BOOT_COMPLETED y de montar /imdata: no es el fin del arranque.
#    audioserver ya corre desde ~9 s (lo arranca un trigger de SS1BTPM)
while :; do
    case "$(/system/bin/getprop dev.bootcomplete)" in 1) break;; esac
    /system/bin/sleep 5
done
# /system/bin/stop audioserver    # sin audio de llamadas por BT HFP
/system/bin/log -t boothook "ajustes de memoria aplicados"

# 5) Terminar: init marca ril-daemon como parado y no lo relanza.
#    El sleep evita que el script salga antes de que init procese el stop.
case "$1" in prueba) exit 0;; esac
/system/bin/stop ril-daemon
/system/bin/sleep 60
```

Notas:

- **Sin `[` ni `test`:** el script usa solo `case`, `if <comando>` y rutas absolutas de toolbox (`stop`, `getprop`, `sleep`, `log`, `rm` y `ln` están en `/bin` de p5).
- **Por qué termina con `stop ril-daemon`:** si el script saliera por sí solo, init lo relanzaría cada 5 s.
- **Por qué el `sleep 60`:** `stop` mata todo el grupo de procesos del servicio, `sleep` incluido.

### 3.4 /etc/vold.conf y /imdata

**Estado actual.** El reinicio del 12-dic a las 11:41 volvió a montar /imdata (p1, una FAT32 sana): `20261212_115320_base_reinicio/df_mount.txt` l.8–9 y l.21, y `getprop.txt` l.87–88 (`EXTERNAL_STORAGE_STATE=mounted`, betalogger en marcha con pid 2003). Antes estuvo desmontado desde que se aceptó "Almacenamiento USB", y volverá a estarlo si se acepta otra vez:

- `p1:/LOGCAT` registra en la l.75670 `UsbStorageActivity` y en la l.75675 `enable_ums`.
- vold expulsó el volumen y mató a betalogger (l.75701).
- El kernel solo trae el gadget Ethernet g_ether (`CONFIG_USB_ETH` con RNDIS; con el Mac negocia CDC ECM) y ningún gadget de almacenamiento (kconfig sin USB_FILE_STORAGE ni USB_MASS_STORAGE). Por eso la exportación falla y el volumen queda desmontado hasta reiniciar (getprop del perfil viejo: `EXTERNAL_STORAGE_STATE=unmounted`). El reinicio lo remonta: comprobado el 12-dic a las 11:42.

Si vuelve a quedar desmontado:

- las apps reciben EACCES en /sdcard, que además es su `java.io.tmpdir`;
- lo que root escriba ahí ocupa RAM no expulsable.

**Ya mismo:** no aceptes "Almacenamiento USB" en el reloj.

**Cambio en p5:** sin la línea `ums_path`, aceptar el almacenamiento USB deja de desmontar /imdata. vold.conf queda así (con tabuladores):

```
volume_sdcard {
	media_path	/devices/platform/mxs-mmc.1/mmc_host/mmc0
	media_type	mmc
	mount_point	/imdata
}
```

**Remontar sin reiniciar** (en vivo, después de instalar vold.conf; no probado):

```sh
adb shell stop vold
adb shell start vold
adb shell getprop EXTERNAL_STORAGE_STATE      # unos 10 s después: mounted
```

- Cada montaje ejecuta fsck_msdos. Por cada FAT que lee reserva un buffer de 3.181 KB (el log: dos veces "Attempting to allocate 3181 KB for FAT") y una tabla de 12,4 MiB (`calloc(clústeres, 16)` en el binario: 814.282 × 16 B).
- Eso da un pico estimado de ~28 MiB (2 tablas + 1 buffer) durante menos de 3 s, al leer la 2.ª FAT; fsck entero dura ~7 s (6,82 s en la línea base). Tras el arranque limpio no hubo kills: el dmesg completo no tiene `send sigkill`, y la caché de archivos no pudo bajar de ~37 MiB (cota: Cached a los 39,5 s menos todo el pgsteal). El kernel sí recuperó caché (pgsteal 7.355 páginas) y hubo 23 paradas por reclamación directa (allocstall) desde el arranque. En un remontaje en vivo con poca caché, como a las 08:08 del perfil viejo, el LMK sí puede matar apps en caché.
- Si no monta, reinicia.

**Quitar betalogger** (persiste en p1). Al montar /imdata, init lo arranca como root y vuelca el buffer main de logcat a `/imdata/logcat`: hasta ~110 MB en disco (11 archivos de 10.240.000 B; hoy ocupa 36,9 MB y, enchufado, crece ~2,9 MB por día más ~62.000 B por arranque) y 172 kB de RAM medidos en la línea base (pid 2003: USS 116 kB + 56 kB de kernel; 152 kB de anónima + kernel).

```sh
adb shell stop betalogger
adb shell mv /imdata/logcat /imdata/logcat.old
adb shell mkdir /imdata/logcat
```

Con un directorio en esa ruta, logcat no puede abrir su archivo de salida y sale en cada montaje. Así tampoco deja cadenas perdidas en la FAT. En los 28 montajes registrados (27 en `logcat`, `logcat.1`, `logcat.2` y `logcat.3` de p1, más la línea base), fsck reparó la FAT de verdad en 4: dos veces `/logcat has too many clusters allocated` y dos cadenas perdidas (`Lost cluster chain at cluster 5676`, 18 clústeres; `Lost cluster chain at cluster 9354`, 1 clúster). En los 28 corrige además la pista «next free» del FSInfo, que es solo una pista. Para revertir: `adb shell rmdir /imdata/logcat`.

### 3.5 Opcionales en p5

- **`/bin/fsck_msdos` → 0644** (confirmado en el binario de vold; sin probar en vivo).
  - **Qué hace:** vold salta la comprobación si no puede ejecutar fsck_msdos (cadena `vfat_check(%d:%d): %s not found (skipping checks)`). Así se evita el pico de ~28 MiB en cada montaje.
  - **Coste:** la FAT deja de repararse.
  - **Con el kit:** añade `"/bin/fsck_msdos": {"modo": "0644"}` a `metadatos.json`.
  - **En vivo:** `adb shell chmod 0644 /system/bin/fsck_msdos`. Para revertir, vuelve a 0755.
  - **Comprobación:** en logcat debe aparecer `skipping checks` y /imdata debe montar.
- **`/build.prop` + `ro.CONTENT_PROVIDER_ADJ=15`** (efecto marginal).
  - **Qué hace:** los procesos que solo publican providers mueren junto con los vacíos, y las apps ocultas pasan a adj 7–14.
  - **Por qué funciona:** build.prop gana a los `setprop ro.*` de init.rc. Lo demuestra `getprop.txt`:41: `ro.HOME_APP_ADJ` vale 1 pese al `setprop ... 2` de init.rc.
  - **Cuándo:** solo si, tras el bloque B, siguen quedando providers ociosos en adj 14.
  - **Cómo:** `echo 'ro.CONTENT_PROVIDER_ADJ=15' >> $A/build.prop`.
  - **Cuidado:** no toques la línea 32, `ro.HOME_APP_ADJ=1`, que protege al launcher y a iws.
- **`/framework/framework.jar`** (riesgo medio; hazlo al final).
  - **Qué hace:** recortar la entrada `preloaded-classes` (1.341 clases; zygote tarda 14 s en precargarlas, `p1:/LOGCAT` l.72925) ahorra ~0,3–0,5 MB una sola vez.
  - **Cómo:** reescribe solo esa entrada del zip y deja `classes.dex` intacto, con el mismo CRC y la misma fecha. Si no, se invalida el dalvik-cache.
  - **Riesgo:** un jar mal hecho deja el reloj en bucle de arranque. El adbd del ramdisk sigue disponible para devolver el original.
- **`/app/X.apk` → `/app.off/X.apk`** (normalmente no hace falta, porque `pm disable` ya persiste).
  - **Para qué sirve:** solo para que el cambio sobreviva a un borrado de /data.
  - **Reversión:** este build no purga los datos de un paquete de sistema cuyo APK desaparece, así que basta con devolver el APK.
  - **Cuidado:** nunca muevas `it.kynetics.imwatch.weather.apk` mientras exista `imwatch_weather.db` (trampa del paso 8).

### 3.6 Aplicar al reloj

```sh
# 1) prueba el gancho sin instalarlo
adb push $A/bin/rild /data/local/tmp/rild_gancho
adb shell sh -n /data/local/tmp/rild_gancho                  # solo sintaxis: sin salida = bien
adb shell sh /data/local/tmp/rild_gancho prueba              # aplica todo salvo parar ril-daemon
adb shell cat /proc/sys/vm/min_free_kbytes                   # 3072
adb shell getprop | grep -E 'init.svc.(keystore|debuggerd)'  # stopped

# 2) instala (adb es root y /system está montado rw)
adb shell mkdir /system/xbin
adb shell chmod 0755 /system/xbin
adb push $A/xbin/busybox /system/xbin/busybox
adb shell chmod 0755 /system/xbin/busybox
adb shell mv /system/bin/rild /system/bin/rild.orig
adb push $A/bin/rild /system/bin/rild
adb shell chmod 0755 /system/bin/rild
adb shell mv /system/etc/vold.conf /system/etc/vold.conf.orig
adb push $A/etc/vold.conf /system/etc/vold.conf
adb shell chmod 0644 /system/etc/vold.conf
adb shell sync

# 3) compara con el árbol
md5 -r $A/bin/rild $A/xbin/busybox $A/etc/vold.conf
adb shell /sbin/busybox md5sum /system/bin/rild /system/xbin/busybox /system/etc/vold.conf

# 4) reinicia y comprueba
adb reboot
adb shell getprop | grep -E 'init.svc.(ril-daemon|keystore|debuggerd)'   # stopped; ril-daemon nunca en "restarting"
adb shell cat /proc/sys/vm/min_free_kbytes /proc/sys/net/core/netdev_max_backlog /proc/sys/vm/oom_dump_tasks   # 3072 300 1
adb shell ls -l /sbin/busybox                                            # -> /system/xbin/busybox
adb shell cat /proc/meminfo | grep Unevictable                           # ≤ 2.072 kB (518 páginas de rootfs sin busybox; menos si vmscan aún no las clasificó)
adb logcat -d -s boothook                                                # "ajustes de memoria aplicados"
medir gancho
```

Después sigue con betalogger (3.4). El reinicio del paso 4 ya monta /imdata (en la línea base, a los 51 s del arranque); remonta en vivo solo si vuelve a quedar desmontado.

`adb push` deja los archivos como root:root. En la imagen, `vold.conf` conserva 1000:1000. Para vold, que corre como root, la diferencia no importa.

### 3.7 Revertir el Nivel 2 (en el reloj)

```sh
adb shell mv /system/bin/rild.orig /system/bin/rild
adb shell mv /system/etc/vold.conf.orig /system/etc/vold.conf
adb shell chmod 0755 /system/bin/fsck_msdos        # solo si lo cambiaste
adb shell sync
adb reboot
# ya con el /sbin/busybox original del ramdisk:
adb shell rm /system/xbin/busybox
adb shell rmdir /system/xbin
adb shell sync
```

- **build.prop:** recupera el original con `$K cat particiones/mmcblk0p5_system_ext3.img /build.prop > build.prop.orig`, súbelo con `adb push` a `/system/build.prop`, ejecuta `chmod 0644` y reinicia.
- **La imagen:** no hay nada que revertir; el original sigue intacto en `particiones/`.

### 3.8 Avisos del Nivel 2

- **Nunca escribas una imagen p5 completa en mmcblk0p5 con /system montado.**
- **Restaurar de fábrica lo borra todo.** `factory.upd` (p3) reescribe p5, formatea p6 y escribe en p4 un KERNEL.img distinto del actual. Guarda `trabajo/p5_memoria/` (árbol y `metadatos.json`), la imagen empacada y `particiones/mmcblk0p4_boot_sb.img`.
- **Cualquier app de sistema puede tocar el gancho.** /system/bin es de 1000:1000 sobre un /system rw, así que las 10 apps con uid system (`packages_xml.txt`) pueden renombrarlo o sustituirlo. No es un riesgo nuevo: hoy ya pueden hacerlo con cualquier binario que init ejecuta como root.
- **Señal de que el gancho falla:** si sale antes de `stop ril-daemon`, por ejemplo por un error de sintaxis, init lo relanza cada 5 s. Lo verás porque `getprop init.svc.ril-daemon` sigue en `restarting` o `running` mucho después del arranque. En ese caso revierte con el primer `mv` de 3.7.
- **p6 con el kit:** también se puede extraer (`$K extraer particiones/mmcblk0p6_data_ext3.img trabajo/p6`) para revisar packages.xml o la base del clima. Pero no escribas una copia de p6 en el reloj: pisarías todo lo ocurrido desde la captura del 12-dic a las 09:32.

## 4. Nivel 3: requiere imagen de arranque o kernel nuevo

Solo se listan. El kernel y el ramdisk viven en el bootstream SB de p4 (imagen-arranque), que queda fuera de este análisis.

| Cambio | Requiere | Ahorro estimado |
|---|---|---|
| zram como swap comprimido (`CONFIG_SWAP` + `CONFIG_ZRAM`, 24–32 MiB; LZO ya está compilado) | kernel nuevo | ~15 MB netos, especulativo. Más CPU y batería; hay que reajustar el LMK; zram es staging inmaduro en 2.6.35 |
| Buffers del logger: main y events de 256 a 64 KiB; `radio` y `system` (64 KiB cada uno) al mínimo | kernel nuevo | 384 KiB, más hasta 128 KiB de `radio` y `system`. logcat cubriría ~40 min en vez de ~2,7 h |
| printk de 128 a 16 KiB (`LOG_BUF_SHIFT` 17 → 14) | kernel nuevo | 112 KiB |
| Quitar del .config NFS/SUNRPC, AUDIT, OPROFILE, KALLSYMS, USB host/SCSI, RAM disks y las pruebas de crypto | kernel nuevo | ~0,5 MB estimados. Antes hay que confirmar que SS1BTPM no usa la pila BT del kernel |
| Driver de batería (`BATTERY_MXS_IMWATCH_ENHANCED`) que notifique solo cambios de nivel o estado | kernel nuevo | 0 kB directos. Quita ~49 broadcasts por minuto a system_server e iws; su efecto en el GC no está demostrado. La alternativa sin kernel, parchear BatteryService en services.jar, es de riesgo alto (BOOTCLASSPATH, invalida el dalvik-cache) |
| cgroups de CPU (`CGROUP_SCHED`, `FAIR_GROUP_SCHED`) | kernel nuevo | 0 kB. Limita el fondo al 5 % de la CPU; init.rc ya intenta montarlos |
| Compaction | kernel 2.6.38 o posterior + port del BSP | 0 kB. Menos fallos de orden 2; no compensa el esfuerzo |
| KSM | kernel nuevo + parche de Dalvik | ~0 |
| init.rc del ramdisk: quitar rild, keystore, debuggerd y console; fijar el LMK y la VM; sacar busybox | imagen-arranque | Igual que el gancho del Nivel 2 (~0,6 MB de nativos + ~1,8 MB de busybox); no aporta nada extra. Solo se menciona |

## 5. Tabla final

| Cambio | Ahorro estimado | Riesgo | Reversible | Nivel |
|---|---|---|---|---|
| Desactivar CalendarProvider | 2,1 MB (1,9 anónima) | bajo | sí: `pm enable` | 1-B |
| Desactivar imagent | 2,0 MB (1,7 anónima) | bajo | sí | 1-B |
| Desactivar bluetooth.api | 1,9 MB (1,7 anónima) | bajo | sí | 1-B |
| Desactivar appointments | 2,0 MB (1,8 anónima; 2,7 tras horas de uso) | bajo | sí | 1-B |
| Desactivar ApplicationsProvider + GoogleSearch | ~0,5 MB (estimado, sin medir) | bajo; reinicia HOME una vez | sí | 1-B |
| Desactivar el widget de Settings | 0 hoy; evita arranques de ~2 MB | bajo | sí | 1-B |
| weather: renombrar su base y desactivar | 1,8 MB (1,7 anónima; 2,9 tras horas de uso) | medio (orden obligatorio) | sí, en orden inverso | 1-B |
| DownloadProvider + escáner de medios | 2,4 MB (2,2 anónima); no garantizado: android.process.media también arranca por MediaProvider (con USB y adb, por la notificación de ADB) | medio | sí | 1-B |
| LatinIME | 1,8 MB (1,7 anónima; 2,7 tras horas de uso) | medio: sin teclado | sí (+ `ime set`) | 1-B |
| AlarmInitReceiver | 1,7 MB (1,6 anónima) | medio: una alarma futura no se reprograma | sí | 1-B |
| email + images | 6,5 MB cuando se abren | medio | sí; reasignar el slot 2 | 1-B |
| Desinstalar las 4 demos | 6,4 MB si se abren | bajo | sí: `adb install` | 1-B |
| Desinstalar imoticon e imwatchd | 0 de RAM; ~16,5 MB de flash en /data | bajo | sí: `adb install` | 1-B (opcional) |
| Parar rild, keystore y debuggerd | 0,47 MB | bajo | sí | 1-A → 2 (gancho) |
| Parar console / audioserver | 0,12 / 0,34 MB | bajo / medio | sí | 1-A → 2 (opcional) |
| busybox fuera del rootfs | ~1,8 MB, que pasan a caché de archivos; no deja más apps vivas: el LMK de 2.6.35 cuenta el rootfs dentro de nr_file_pages (sin verificar en este kernel) | bajo-medio | sí | 1-A → 2 (xbin + gancho) |
| min_free_kbytes de 1.442 a 3.072 | −2,0 a −2,4 MB, solo bajo presión (coste: reserva libre) | bajo | sí | 1-A → 2 (gancho) |
| netdev_max_backlog 300 + oom_dump_tasks 1 | 0 estable (hasta 1,4 MB en ráfagas) | bajo | sí | 1-A → 2 (gancho) |
| LMK: adj 7 → 9 | 0 (protección marginal) | bajo | sí | 1-A (opcional) |
| Matar la caché adj 15 | ~2,0 MB en la línea base (solo imagent, que vuelve; 1,7 anónima); hasta 23,6 MB tras horas de uso; momentáneo | bajo | sí | 1-A (solo para configurar) |
| lowmem_reserve_ratio a "1024 32" | 0,34 MB | medio / desconocido | sí | 1-A (experimento) |
| dirty 5/10; kmalloc-2048 a orden 0 | ~0 | bajo / medio | sí | 1-A (experimento) |
| Límite de procesos del AMS | variable | alto | sí (reinicio) | no recomendado |
| Gancho `/system/bin/rild` | vehículo de las filas "→ 2" | medio | sí: `mv rild.orig rild` | 2 |
| vold.conf sin `ums_path` + betalogger fuera + remontar /imdata | ~0,17 MB (betalogger medido; 0,15 de anónima + kernel); evita perder /imdata | bajo (remontaje: pico de ~28 MiB) | sí | 2 (+ p1 por adb) |
| fsck_msdos a 0644 | evita el pico de ~28 MiB por montaje | medio (sin reparar la FAT; confirmado en el binario de vold, sin probar) | sí | 2 (opcional) |
| `ro.CONTENT_PROVIDER_ADJ=15` en build.prop | 0 (reordena los kills) | bajo | sí | 2 (opcional) |
| Recortar preloaded-classes | 0,3–0,5 MB | medio | sí | 2 (al final) |
| Mover APKs a /app.off | 0 adicional | medio | sí | 2 (opcional) |
| zram | ~15 MB netos (especulativo) | alto | con el p4 actual de respaldo | 3 |
| Logger, printk y .config | ~1 MB | alto | ídem | 3 |
| Driver de batería | 0 de RAM; menos CPU y GC (sin demostrar) | alto | ídem | 3 |
| cgroups / compaction / KSM | 0 | alto | ídem | 3 |

**Total realista sin kernel nuevo:**

- Pasos 9 y 10 del bloque B: ~10,3 MB menos de USS + kernel desde el arranque; MemFree + Buffers + Cached sube ~9,2 MB (0,5 de ellos estimados, del paso 10).
- Con LatinIME y media: ~14,5 MB de USS + kernel; ~13,1 MB en MemFree + Buffers + Cached (~10,9 si android.process.media vuelve por MediaProvider, como pasa al arrancar con USB y adb).
- Nativos: +0,47 MB, o 0,93 MB si también paras console y audioserver. busybox: +1,8 MB de caché de archivos, que no cambia cuántas apps deja vivas el LMK (inferido del LMK de 2.6.35).
- Reserva de min_free_kbytes: −2,0 a −2,4 MB, solo bajo presión.

## 6. Dudas abiertas y qué dato las resuelve

| Duda | Dato o prueba que la resuelve |
|---|---|
| El perfil está sesgado (Buffers 21,9 MB por el md5sum): no se conoce el tamaño real de la caché, ni si conviene subir EMPTY, ni la frecuencia real de kills | Perfil a los 10 min sin usar el reloj: **hecho** (`20261212_115320_base_reinicio`, con `herramientas/perfil_mem.sh` y `/system/bin/dmesg`; ver `linea_base.md`). En reposo: MemFree 27.704 kB, Buffers 3.524 y Cached 46.624; dmesg completo desde el arranque y 0 kills en 691 s. Se tomó con USB, cargando, con la pantalla siempre encendida y el BT casi seguro apagado. **Falta el perfil tras ~1 h de uso normal**, desenchufado, con el BT encendido y sin dump ni md5 en curso; mídelo nada más enchufar (al enchufar suena la notificación de ADB y puede arrancar android.process.media). Sin él no se sabe si conviene subir EMPTY ni la frecuencia real de kills |
| Enlace BT con el teléfono: en el perfil estaba apagado (`bluetooth_on=0`; prefs de iws `bluetooth_enabled=false`) | Validar cada cambio con BT encendido y el teléfono emparejado: notificaciones de llamadas y mensajes, y una llamada real si mantienes audioserver |
| ¿Usas alarmas, email, images, appointments, weather o el teclado (Wi-Fi, PIN de BT, login de watcht)? | Tu respuesta decide el paso 11 y LatinIME |
| ¿Donut deja muertos esos procesos tras `pm disable` y el reinicio, o el AMS reinicia algún servicio? | `ps` tras el reinicio (paso 14) |
| Ahorro real de ApplicationsProvider/GoogleSearch (~0,5 MB) | `dumpsys meminfo` del acore de proveedores antes y después |
| ¿El sh del reloj acepta todo lo que usa el gancho, y `${p#/proc/}`? | `sh -n` y la ejecución con `prueba` (3.6); el ensayo del paso 6 |
| Resuelto en la línea base: busybox tiene 1 enlace (inodo 66). Los listados del rootfs suman 968 páginas (3.872 kB): busybox 1.804 kB, otros 8 binarios de /sbin 1.304 kB, 159 enlaces simbólicos 636 kB y /init, los .rc y default.prop 128 kB. Unevictable solo cuenta las páginas que vmscan ya clasificó (895 en la base); el viejo tenía 22 de más (88 kB) sin explicar. /temp y /root están vacíos | `adb shell /sbin/busybox ls -lia /sbin /root /temp`. /temp es 0777 y vive en RAM: cualquier app podría llenarlo |
| ¿vold salta fsck si fsck_msdos no es ejecutable? | Respondida en el binario: vold llama a `access(fsck_msdos, X_OK)` y, si falla, registra `skipping checks` y monta igual. Falta la prueba en vivo: 0644 y buscar `skipping checks` en logcat |
| ¿El init de Kynetics lee `/data/local.prop`? ¿Deshabilita un servicio cuyo binario falta, como el init de AOSP 1.6? | `adb shell 'echo debug.prueba.localprop=1 > /data/local.prop'`, reiniciar y `getprop debug.prueba.localprop`; buscar `cannot find` en dmesg. Si ambas cosas funcionan, hay alternativas al gancho para las `ro.*` y para keystore/debuggerd. Revertir: `rm /data/local.prop` |
| Resuelto en la línea base: netdev_max_backlog 1000; softnet_stat con 3.521 tramas, 0 descartes y 0 time_squeeze desde el arranque; /sys/kernel/slab existe y kmalloc-2048 tiene orden 2; mmcblk0 usa cfq | En la línea base: `ajustes.txt`, `cat /proc/net/softnet_stat`, `ls /sys/kernel/slab`, `cat /sys/block/mmcblk0/queue/scheduler` |
| Eventos de batería: ¿solo cuando carga? ¿Causan los GC de system_server, o es el sondeo de iws cada 10 s (973 ciclos, 91 % del log main)? | `adb logcat -b events -d \| grep battery_level` tras 30 min desenchufado y con la pantalla apagada; contar los GC de system_server en el mismo intervalo |
| ¿Qué broadcast despierta el widget de Settings? Settings y watch no están en la línea base: arrancan con el uso. Settings arranca 40 ms después de pulsar HOME (`p1:/LOGCAT` l.73825-73826; también l.70739-70740, 50 ms). A WatchActivity la lanza sobre todo iws: si la batería pasa 30 s en el 15 % o menos, cambia HOME a WatchActivity y apaga el BT (13 de los 23 lanzamientos de `logcat` y `logcat.1`). Si el reloj reinicia con HOME en WatchActivity, watch arranca en el boot (8 de 26 arranques del historial) y el launcher espera a que suba la batería (31-69 min en 7 de ellos). En la sesión del perfil viejo, watch arrancó al encenderse la pantalla, con un intent LAUNCHER (l.73694 y l.73717). | Pulsar HOME y mirar `adb logcat \| grep 'Start proc'`. Hipótesis: CLOSE_SYSTEM_DIALOGS despierta el widget de Settings |
| ¿SS1BTPM usa la pila BT del kernel? ¿Algún driver pide GFP_DMA? Medido en la línea base: el framebuffer es de 240 × 480 a 24 bpp (337,5 KiB si guarda 3 bytes por píxel, 450 KiB si usa 4; smem_len sin medir); el log `radio` ocupa 64 KiB y existe además `system`, de 64 KiB. | `ls -l /proc/<pid de SS1BTPM>/fd`; `ls /dev/log; logcat -b radio -g`; `cat /sys/class/graphics/fb0/virtual_size /sys/class/graphics/fb0/bits_per_pixel`. Condiciona el Nivel 3 y lowmem_reserve_ratio |
| Origen de los ~17,9 M de tramas que recibió usb0 | Sin verificar; lo más probable es un barrido ARP desde el Mac. Evita barridos o inundaciones sobre usb0 y usa la IP fija 10.0.0.168 |
| Efecto real de `service call activity 51` en este build | Sin probar; no recomendado |
| ¿Hace falta imagent para la hora? | Solo sincroniza por NTP si `auto_time=1`. Hoy `auto_time=0`, así que desactivarlo no cambia nada; si activas la hora automática, nadie la sincronizará |
