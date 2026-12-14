# i'm Watch: plan de mejoras de memoria

Perfil analizado: `perfil_memoria/20261212_093206/` (12-dic-2026, 09:32). Reloj: i.MX233 (ARM926EJ-S, ~454 MHz), 128 MiB de RAM, Android 1.6 (DRD35), kernel 2.6.35.7, sin swap, adb como root.

## 0. Aviso

> **Nada de esto se ha aplicado todavía al reloj.** El plan sale solo de archivos locales: no se usó adb y no se modificó nada en `perfil_memoria/20261212_093206/`, `particiones/` ni `respaldo_emmc/`. Todos los comandos los ejecutas tú, en el orden indicado.

- **El perfil está sesgado.** Se tomó mientras el reloj calculaba el md5 de todo su eMMC, justo después de leerlo entero por adb. Por eso Buffers (21.896 kB) está inflado y la caché de archivos, desplazada. Las cifras anónimas por proceso (Private_Dirty, heaps) sí son representativas.
- **Verificación.** Los hallazgos de las tres dimensiones (procesos y apps, kernel/LMK/VM, arranque y persistencia) pasaron una verificación adversarial. Ninguno quedó refutado y aquí ya están aplicadas sus correcciones. Estas son las que cambian el plan:
  - Las tablas de páginas cuestan 2 × VmPTE (PageTables 7.072 kB; ΣVmPTE 3.532 kB). Parar un nativo libera más de lo calculado al principio: rild 204 kB, keystore 156, debuggerd 108, console 116, audioserver 344.
  - Subir el umbral EMPTY del LMK a 7.168 páginas no libera RAM: solo pasa memoria de procesos en caché a caché de archivos. Queda fuera hasta tener un perfil en uso normal.
  - Borrar /recovery del rootfs no ahorra nada, porque ya no existe. Lo recuperable es /sbin/busybox (~1,8 MB).
  - `pm disable` mata procesos en el acto. Con un paquete de uid 10002 caen el acore de proveedores (pid 1908) y LatinIME (1927), y el launcher se reinicia.
  - imagent sí vuelve a arrancar solo tras un kill (por alarma y por el broadcast IWS_WAKEUP de iws).
  - Clima: para revertir, primero `pm enable` y después devolver el nombre a su base de datos. En orden inverso, el launcher entra en bucle de cierres.
  - El tope de 4.096 para min_free_kbytes estaba mal justificado; 3.072 sigue siendo el valor propuesto.
  - Cada montaje de /imdata ejecuta fsck_msdos, con un pico transitorio de ~28 MiB.
  - No está demostrado que los eventos de batería causen los GC de system_server: iws también sondea cada 10 s.
  - En este Mac, "montar" la ext3 significa extraer, editar y reempacar con `imgkit` sobre una copia. Al reloj se aplica archivo por archivo con adb, nunca la imagen entera con /system montado.
  - Restaurar de fábrica (`factory.upd` de p3) reescribe p5, formatea p6 y escribe en p4 un KERNEL.img distinto del actual.
- **Cifras recalculadas con `python3 -I`** sobre el perfil antes de escribir:
  - el reparto de la tabla de la sección 1, que suma exactamente 131.072 kB;
  - AnonPages 72.020 kB, frente a 71.971 estimados desde smaps;
  - PageTables 7.072 kB = 2 × ΣVmPTE (7.064);
  - 78.811 kB de PSS en los 38 procesos reales;
  - la USS y el coste de kernel de cada proceso que se propone quitar;
  - los valores originales de `lmk.txt` y `sysctl_vm.txt`.
- **Convenciones.**
  - kB = KiB.
  - **PSS** reparte la memoria compartida entre los procesos que la usan.
  - **USS** es la memoria privada: lo que se libera al matar el proceso.
  - "Liberado" = USS + tablas de páginas (2 × VmPTE) + pgd de 16 kB + 8 kB por hilo + ~4 kB de slab.

## 1. Diagnóstico

- **Kernel y ramdisk.** De los 128 MiB físicos, Linux gestiona 124.744 kB. El kernel se queda con unos 23 MB: 6,3 MB reservados al arrancar y 16,6 MB dinámicos, la mitad en tablas de páginas y pilas de los procesos. El ramdisk fija otros 3,96 MB que nunca se liberan (meminfo: Unevictable 3.960 kB, Mlocked 0).
- **Procesos.** Los 38 procesos suman 78,8 MB de PSS. Domina Dalvik: 24 apps (66,8 MB de PSS, 56,0 de USS) y system_server (8,3 MB). Los 13 nativos, zygote incluido, suman 3,7 MB.
- **El ahorro grande está en lo que arranca solo en cada boot y hoy aporta poco o nada.** Son CalendarProvider, imagent, bluetooth.api, appointments, weather, android.process.media y LatinIME: 13,9 MB de USS (16,1 MB con su coste de kernel), más ~0,5 MB estimados de ApplicationsProvider y GoogleSearch.
- **LMK.** Las 12 apps vacías (adj 15, 23,6 MB de USS) son caché, y el LMK las recicla cuando Buffers + Cached bajan de 24 MiB.
  - En la foto no actuaba porque el md5sum infló Buffers (vmstat: nr_file_pages 8.544 > 6.144).
  - En uso normal sí funciona: a las 08:08 había 13,4 MiB libres y 19,0 MiB de caché (logcat_events, watchdog_meminfo).
  - Los 2 kills de la ventana visible del dmesg fueron de apps vacías.
- **Problemas de kernel reales, pero acotados:**
  - Reserva mínima para asignaciones atómicas: min_free_kbytes 1.442. En dmesg [44918.32] hay fallos de skb del RNDIS durante una avalancha de ~17,9 M de tramas.
  - 3,96 MB de rootfs no expulsable.
  - Un evento de batería cada ~1,1 s (5.694 en 116 min).
- **Orden recomendado:**
  1. Quitar lo que arranca solo (Nivel 1, bloque B).
  2. Probar en caliente los ajustes de kernel (bloque A).
  3. Fijarlos con un gancho en /system (Nivel 2).

  Un kernel nuevo (Nivel 3) solo aporta un ahorro grande si incluye zram.

**Reparto de los 128 MiB.** Para que la tabla sume, cada fila de procesos cuenta solo su memoria anónima: heaps, Dalvik y pilas, su parte de AnonPages (72.020 kB). Su código mapeado (.so, dex, apk) va en la fila de caché.

| Destino | kB | % | Detalle |
|---|---:|---:|---|
| Reservado antes de Linux | 6.328 | 4,8 | código y datos del kernel, mem_map (128 MiB − MemTotal) |
| Kernel dinámico | 16.624 | 12,7 | slab 4.972 · tablas de páginas 7.072 · pilas 2.456 · otros 2.124 |
| rootfs y tmpfs (no expulsables) | 4.588 | 3,5 | ramdisk 3.960 (busybox ≈ 1.800) · shmem 628 |
| Nativos (13, con zygote) | 3.087 | 2,4 | PSS 3.702 |
| system_server | 7.244 | 5,5 | PSS 8.297 · USS 7.584 |
| Apps adj 0–1: launcher, iws, acore de proveedores, LatinIME | 15.685 | 12,0 | PSS 16.941 · USS 14.928 |
| Apps adj 7–14: bluetooth.api y 7 con providers | 19.358 | 14,8 | PSS 20.914 · USS 17.476; casi todas arrancan solas |
| Apps adj 15: 12 vacías en caché | 26.436 | 20,2 | PSS 28.957 · USS 23.608; las recicla el LMK |
| Recolección y redondeo | 210 | 0,2 | los 3 procesos del propio perfil |
| Caché de archivos expulsable | 29.608 | 22,6 | Buffers 21.896 (inflado) + Cached sin rootfs ni shmem |
| Libre | 1.904 | 1,5 | MemFree |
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

Anota la última línea de `ajustes.txt`: es `netdev_max_backlog`. No estaba en el perfil y la necesitas para revertir; el valor de serie en 2.6.35 es 1000.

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
- **Coste:** kswapd mantiene ~2,4 MB más libres, más o menos una app vacía menos en caché. No es un ahorro: MemFree subirá y Cached bajará.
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

La 3.ª columna es el número de enlaces. Si busybox tiene más de 1, son enlaces duros: para aquí, porque borrarlo no liberaría nada.

```sh
adb shell 'cat /sbin/busybox > /data/local/tmp/busybox'
adb shell chmod 0755 /data/local/tmp/busybox
adb shell /data/local/tmp/busybox md5sum /sbin/busybox /data/local/tmp/busybox   # deben coincidir
adb shell /system/bin/rm /sbin/busybox
adb shell /system/bin/ln -s /data/local/tmp/busybox /sbin/busybox
adb shell cat /proc/meminfo | grep Unevictable    # esperado ≈ 2.160 kB (antes 3.960)
adb shell /sbin/busybox ls /sbin                  # los applets siguen respondiendo
```

Evidencia: en `procs.txt`, el md5sum (pid 20879) mapea `/sbin/busybox` (rootfs, inodo 66) con un segmento r-xp de 1.800 kB. El rootfs es RAM no expulsable (Unevictable 3.960 kB).

**Paso 6. Liberar la caché de procesos.** Es momentáneo y prepara el bloque B.

```sh
# ensayo: solo lista los PID con oom_adj 15
adb shell 'for p in /proc/[0-9]*; do case "$(cat $p/oom_adj)" in 15) echo "${p#/proc/}";; esac; done'
# real
adb shell 'for p in /proc/[0-9]*; do case "$(cat $p/oom_adj)" in 15) kill -9 "${p#/proc/}";; esac; done'
```

- Hace lo mismo que el LMK: libera al momento hasta ~23,6 MB de USS.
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
- MemFree sube, pero es la reserva del paso 2, no un ahorro.

Después deja el reloj varias horas en uso normal y repite el `grep` de dmesg. No debe aparecer `page allocation failure`.

**Experimentos opcionales.** Prueba uno a la vez, fuera del orden principal:

| Experimento | Comando | Revertir (valor original) | Nota |
|---|---|---|---|
| lowmem_reserve_ratio | `adb shell "echo '1024 32' > /proc/sys/vm/lowmem_reserve_ratio"` | `adb shell "echo '256 32' > /proc/sys/vm/lowmem_reserve_ratio"` | +336 kB usables de la zona DMA; riesgo desconocido si algún driver pide GFP_DMA en caliente |
| dirty | `adb shell 'echo 5 > /proc/sys/vm/dirty_background_ratio; echo 10 > /proc/sys/vm/dirty_ratio'` | `adb shell 'echo 10 > /proc/sys/vm/dirty_background_ratio; echo 20 > /proc/sys/vm/dirty_ratio'` | impacto ~0 |
| slab kmalloc-2048 a orden 0 | `adb shell 'cat /sys/kernel/slab/kmalloc-2048/order; echo 0 > /sys/kernel/slab/kmalloc-2048/order'` | `adb shell 'echo 2 > /sys/kernel/slab/kmalloc-2048/order'` | hacerlo con usb0 en reposo; no habría evitado el fallo observado |
| Límite de procesos del AMS | `adb shell service call activity 51 i32 4` | `adb shell service call activity 51 i32 0` (lee antes el valor con `... activity 52`) | **riesgo alto, no recomendado**: el primero en caer sería el acore 1908 y, con él, HOME |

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
adb shell pm disable com.android.providers.calendar          # 2,1 MB
adb shell pm disable it.kynetics.imwatch.imagent             # 1,7 MB
adb shell pm disable it.imwatch.bluetooth.api                # 1,9 MB
adb shell pm disable it.kynetics.imwatch.appointments        # 2,7 MB
adb shell pm disable it.kynetics.imwatch.weather             # 2,9 MB; riesgo medio: solo después del paso 8
adb shell pm disable com.android.settings/.widget.SettingsAppWidgetProvider   # 0 hoy; evita arrancar Settings (~2 MB)
```

**Paso 10. Paquetes de uid 10002 (shared).** Con el primero caen el acore de proveedores (1908) y LatinIME, y HOME se reinicia una vez. Lánzalos seguidos.

```sh
adb shell pm disable com.android.providers.applications
adb shell pm disable com.android.googlesearch                # los dos: ~0,5 MB estimados
# adb shell pm disable com.android.inputmethod.latin         # 2,7 MB; riesgo medio: sin teclado en pantalla
```

**Paso 11. Riesgo medio.** Aplica solo los que encajen con tu uso.

```sh
adb shell pm disable com.android.providers.downloads                    # 2,3 MB junto con la línea siguiente
adb shell pm disable com.android.providers.media/.MediaScannerReceiver  # /sdcard deja de indexarse para música y galería
# adb shell pm disable it.imwatch.alarmclock/.AlarmInitReceiver         # 1,7 MB; solo si no usas alarmas
# adb shell pm disable it.kynetics.imwatch.email                        # 3,4 MB; solo si no usas el teléfono acompañante
# adb shell pm disable it.kynetics.imwatch.images                       # 3,1 MB; ídem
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
| com.android.providers.calendar | pid 1961, adj 14, USS 1.784 | Lo arrancan BOOT_COMPLETED y su propia alarma. calendar.db no tiene eventos y `appwidgets.xml` es `<gs />`. |
| it.kynetics.imwatch.imagent | 1997, adj 15, USS 1.396 | Es el agente de i'm Cloud y solo guarda KEY_DEVICE_ID. Es el único NTP automático, pero `auto_time=0`. |
| it.imwatch.bluetooth.api | 2005, adj 7 (bg-services), USS 1.528 | Ninguna otra APK lo usa. No es la pila BT: esa es SS1BTPM. |
| it.kynetics.imwatch.appointments | 1987, adj 14, USS 2.372 | Tiene 2 citas de 2014. |
| it.kynetics.imwatch.weather | 1890, adj 14, USS 2.544 | Lo arranca el launcher. Su base tiene 12 filas de 2014. |
| ApplicationsProvider + GoogleSearch | dentro de 1908 (46 AssetManagers) | Solo sirven a la búsqueda global, que el reloj no tiene. |
| Widget de Settings | no residente | `appwidgets.xml` es `<gs />`. CLOSE_SYSTEM_DIALOGS, que se emite con cada HOME, puede arrancar Settings. |
| DownloadProvider + MediaScannerReceiver | 1941, adj 14, USS 1.944 | Downloads no tiene usuarios. El escáner solo indexa /sdcard. |
| LatinIME | 1927, adj 1, USS 2.332 | Solo 6 apps tienen campos de texto. |
| AlarmInitReceiver | 1950, adj 14, USS 1.440 | Hay 3 alarmas y todas tienen `enabled=0`. |
| email / images | 6216 / 2400, adj 14 | Se abrieron a mano. email además rearranca con cada cambio de estado de llamada. |
| Demos | 9127, 9028, 9046, adj 15 | Se abrieron a mano a las 05:51 y son debuggable. |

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

Resultado esperado frente a `base`: MemFree + Buffers + Cached sube unos 11,7 MB con los pasos 9 y 10. Si además desactivas LatinIME y media, sube unos 16,6 MB.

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

# 4) Esperar el fin del arranque (a audioserver lo arranca un trigger de SS1BTPM)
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

**Estado actual.** /imdata (p1, una FAT32 sana) está desmontado desde que se aceptó "Almacenamiento USB":

- `p1:/LOGCAT` registra en la l.75670 `UsbStorageActivity` y en la l.75675 `enable_ums`.
- vold expulsó el volumen y mató a betalogger (l.75701).
- El kernel solo trae el gadget RNDIS (kconfig sin USB_MASS_STORAGE), así que la exportación falla y el volumen queda desmontado hasta reiniciar (getprop: `EXTERNAL_STORAGE_STATE=unmounted`).

Mientras siga así:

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

- Cada montaje ejecuta fsck_msdos, que reserva ~12,4 MiB por cada FAT que lee (`p1:/LOGCAT`: dos veces "Attempting to allocate 3181 KB for FAT").
- Eso da un pico de ~28 MiB durante unos segundos, y el LMK matará apps en caché.
- Si no monta, reinicia.

**Quitar betalogger** (persiste en p1). Al montar /imdata, init lo arranca como root y vuelca todo logcat a `/imdata/logcat`: hasta ~110 MB en disco y unos 120 kB de RAM estimados.

```sh
adb shell stop betalogger
adb shell mv /imdata/logcat /imdata/logcat.old
adb shell mkdir /imdata/logcat
```

Con un directorio en esa ruta, logcat no puede abrir su archivo de salida y sale en cada montaje. Así tampoco deja cadenas perdidas en la FAT, que hoy fsck repara en cada arranque. Para revertir: `adb shell rmdir /imdata/logcat`.

### 3.5 Opcionales en p5

- **`/bin/fsck_msdos` → 0644** (sin confirmar en este binario).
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
adb shell cat /proc/meminfo | grep Unevictable                           # ≈ 2.160 kB
adb logcat -d -s boothook                                                # "ajustes de memoria aplicados"
medir gancho
```

Después sigue con el remontaje de /imdata y betalogger (3.4).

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
| Buffers del logger: main y events de 256 a 64 KiB; `radio` al mínimo (sin módem) | kernel nuevo | 384 KiB, más lo que ocupe `radio` (desconocido). logcat cubriría ~40 min en vez de ~2,7 h |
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
| Desactivar CalendarProvider | 2,1 MB | bajo | sí: `pm enable` | 1-B |
| Desactivar imagent | 1,7 MB | bajo | sí | 1-B |
| Desactivar bluetooth.api | 1,9 MB | bajo | sí | 1-B |
| Desactivar appointments | 2,7 MB | bajo | sí | 1-B |
| Desactivar ApplicationsProvider + GoogleSearch | ~0,5 MB (estimado, sin medir) | bajo; reinicia HOME una vez | sí | 1-B |
| Desactivar el widget de Settings | 0 hoy; evita arranques de ~2 MB | bajo | sí | 1-B |
| weather: renombrar su base y desactivar | 2,9 MB | medio (orden obligatorio) | sí, en orden inverso | 1-B |
| DownloadProvider + escáner de medios | 2,3 MB | medio | sí | 1-B |
| LatinIME | 2,7 MB | medio: sin teclado | sí (+ `ime set`) | 1-B |
| AlarmInitReceiver | 1,7 MB | medio: una alarma futura no se reprograma | sí | 1-B |
| email + images | 6,5 MB cuando se abren | medio | sí; reasignar el slot 2 | 1-B |
| Desinstalar las 4 demos | 6,4 MB si se abren | bajo | sí: `adb install` | 1-B |
| Desinstalar imoticon e imwatchd | 0 de RAM; ~16,5 MB de flash en /data | bajo | sí: `adb install` | 1-B (opcional) |
| Parar rild, keystore y debuggerd | 0,47 MB | bajo | sí | 1-A → 2 (gancho) |
| Parar console / audioserver | 0,12 / 0,34 MB | bajo / medio | sí | 1-A → 2 (opcional) |
| busybox fuera del rootfs | ~1,8 MB | bajo-medio | sí | 1-A → 2 (xbin + gancho) |
| min_free_kbytes de 1.442 a 3.072 | −2,4 MB (coste: reserva libre) | bajo | sí | 1-A → 2 (gancho) |
| netdev_max_backlog 300 + oom_dump_tasks 1 | 0 estable (hasta 1,4 MB en ráfagas) | bajo | sí | 1-A → 2 (gancho) |
| LMK: adj 7 → 9 | 0 (protección marginal) | bajo | sí | 1-A (opcional) |
| Matar la caché adj 15 | hasta 23,6 MB, momentáneo | bajo | sí | 1-A (solo para configurar) |
| lowmem_reserve_ratio a "1024 32" | 0,34 MB | medio / desconocido | sí | 1-A (experimento) |
| dirty 5/10; kmalloc-2048 a orden 0 | ~0 | bajo / medio | sí | 1-A (experimento) |
| Límite de procesos del AMS | variable | alto | sí (reinicio) | no recomendado |
| Gancho `/system/bin/rild` | vehículo de las filas "→ 2" | medio | sí: `mv rild.orig rild` | 2 |
| vold.conf sin `ums_path` + betalogger fuera + remontar /imdata | ~0,12 MB; evita perder /imdata | bajo (remontaje: pico de ~28 MiB) | sí | 2 (+ p1 por adb) |
| fsck_msdos a 0644 | evita el pico de ~28 MiB por montaje | medio (sin reparar la FAT; sin confirmar) | sí | 2 (opcional) |
| `ro.CONTENT_PROVIDER_ADJ=15` en build.prop | 0 (reordena los kills) | bajo | sí | 2 (opcional) |
| Recortar preloaded-classes | 0,3–0,5 MB | medio | sí | 2 (al final) |
| Mover APKs a /app.off | 0 adicional | medio | sí | 2 (opcional) |
| zram | ~15 MB netos (especulativo) | alto | con el p4 actual de respaldo | 3 |
| Logger, printk y .config | ~1 MB | alto | ídem | 3 |
| Driver de batería | 0 de RAM; menos CPU y GC (sin demostrar) | alto | ídem | 3 |
| cgroups / compaction / KSM | 0 | alto | ídem | 3 |

**Total realista sin kernel nuevo:**

- Pasos 9 y 10 del bloque B: ~11,7 MB residentes menos desde el arranque.
- Con LatinIME y media: ~16,6 MB.
- Nativos y busybox: +2,3 MB, o 2,7 MB si también paras console y audioserver.
- Reserva de min_free_kbytes: −2,4 MB.

## 6. Dudas abiertas y qué dato las resuelve

| Duda | Dato o prueba que la resuelve |
|---|---|
| El perfil está sesgado (Buffers 21,9 MB por el md5sum): no se conoce el tamaño real de la caché, ni si conviene subir EMPTY, ni la frecuencia real de kills | **Repetir el perfil tras reiniciar**: a los 10 min sin usar el reloj y tras ~1 h de uso normal, sin dump ni md5 en curso. El script está en el scratchpad temporal (`(carpeta temporal local, no incluida)`). Cópialo a `herramientas/` y cambia `dmesg` por `/system/bin/dmesg`: el de busybox solo lee 16 KiB de un buffer de 128 KiB |
| Enlace BT con el teléfono: en el perfil estaba apagado (`bluetooth_on=0`; prefs de iws `bluetooth_enabled=false`) | Validar cada cambio con BT encendido y el teléfono emparejado: notificaciones de llamadas y mensajes, y una llamada real si mantienes audioserver |
| ¿Usas alarmas, email, images, appointments, weather o el teclado (Wi-Fi, PIN de BT, login de watcht)? | Tu respuesta decide el paso 11 y LatinIME |
| ¿Donut deja muertos esos procesos tras `pm disable` y el reinicio, o el AMS reinicia algún servicio? | `ps` tras el reinicio (paso 14) |
| Ahorro real de ApplicationsProvider/GoogleSearch (~0,5 MB) | `dumpsys meminfo` del acore de proveedores antes y después |
| ¿El sh del reloj acepta todo lo que usa el gancho, y `${p#/proc/}`? | `sh -n` y la ejecución con `prueba` (3.6); el ensayo del paso 6 |
| ~1,9 MB de Unevictable sin explicar; ¿busybox tiene enlaces duros? | `adb shell /sbin/busybox ls -lia /sbin /root /temp`. /temp es 0777 y vive en RAM: cualquier app podría llenarlo |
| ¿vold salta fsck si fsck_msdos no es ejecutable? | Probar el 0644 y buscar `skipping checks` en logcat |
| ¿El init de Kynetics lee `/data/local.prop`? ¿Deshabilita un servicio cuyo binario falta, como el init de AOSP 1.6? | `adb shell 'echo debug.prueba.localprop=1 > /data/local.prop'`, reiniciar y `getprop debug.prueba.localprop`; buscar `cannot find` en dmesg. Si ambas cosas funcionan, hay alternativas al gancho para las `ro.*` y para keystore/debuggerd. Revertir: `rm /data/local.prop` |
| netdev_max_backlog original, softnet_stat, /sys/kernel/slab y planificador del eMMC | En la línea base: `ajustes.txt`, `cat /proc/net/softnet_stat`, `ls /sys/kernel/slab`, `cat /sys/block/mmcblk0/queue/scheduler` |
| Eventos de batería: ¿solo cuando carga? ¿Causan los GC de system_server, o es el sondeo de iws cada 10 s (973 ciclos, 91 % del log main)? | `adb logcat -b events -d \| grep battery_level` tras 30 min desenchufado y con la pantalla apagada; contar los GC de system_server en el mismo intervalo |
| ¿Por qué arrancan pronto com.android.settings (2388) e it.kynetics.imwatch.watch (2314)? | Pulsar HOME y mirar `adb logcat \| grep 'Start proc'`. Hipótesis: CLOSE_SYSTEM_DIALOGS despierta el widget de Settings |
| ¿SS1BTPM usa la pila BT del kernel? ¿Algún driver pide GFP_DMA? ¿Cuánto ocupan el framebuffer y el log `radio`? | `ls -l /proc/<pid de SS1BTPM>/fd`; `ls /dev/log; logcat -b radio -g`; `cat /sys/class/graphics/fb0/virtual_size /sys/class/graphics/fb0/bits_per_pixel`. Condiciona el Nivel 3 y lowmem_reserve_ratio |
| Origen de los ~17,9 M de tramas que recibió usb0 | Sin verificar; lo más probable es un barrido ARP desde el Mac. Evita barridos o inundaciones sobre usb0 y usa la IP fija 10.0.0.168 |
| Efecto real de `service call activity 51` en este build | Sin probar; no recomendado |
| ¿Hace falta imagent para la hora? | Solo sincroniza por NTP si `auto_time=1`. Hoy `auto_time=0`, así que desactivarlo no cambia nada; si activas la hora automática, nadie la sincronizará |
