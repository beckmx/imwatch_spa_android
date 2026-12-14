# Línea base de memoria tras reiniciar

- **Perfiles:** 12-dic-2026, 09:32 (viejo), 11:43 (T0) y 11:53 (línea base), en hora del Mac (UTC−6).
- **Análisis:** 12-dic-2026, solo con archivos locales.

> **Aviso.** Nada de lo que proponen este documento y `analisis_memoria.md` se ha aplicado al reloj.
> - Para escribirlo no se usó adb ni se tocó el reloj.
> - No se modificaron las carpetas de perfiles, `particiones` ni `respaldo_emmc`.
> - `analisis_memoria.md` sigue sin cambios. Sus correcciones se entregan aparte.

**Cómo leerlo**

- Las rutas son relativas a `perfil_memoria/`. Abreviaturas:
  - **V** = `20261212_093206` (perfil viejo);
  - **T0** = `t0_20261212_114319`;
  - **N** = `20261212_115320_base_reinicio` (línea base).
- Unidades: kB = KiB; 1 página = 4 kB.
- USS = Private_Clean + Private_Dirty.
- Liberado = USS + 2 × VmPTE + 16 kB de pgd + 8 kB por hilo + 4 kB de slab.
- Liberado anónimo = Private_Dirty + el mismo coste de kernel.
- Tipos de dato:
  - **medido**: sale tal cual de un archivo;
  - **calculado**: aritmética sobre archivos, con sumas de smaps hechas con `python3 -I`;
  - **estimado** o **inferido**: no está medido, y se dice de dónde sale.
- Procesos excluidos de las sumas:
  - en N, el sh 2731 de la recolección;
  - en V, el sh 20878 y el busybox 20879 (md5sum) del volcado, y el sh 21413 de la recolección.
- Los scripts de cálculo están en `(carpeta temporal local, no incluida)`. Es una carpeta temporal.

## 1. Condiciones de cada perfil

| | V | T0 | N |
|---|---|---|---|
| Hora del Mac (nombre de carpeta) | 09:32:06 | 11:43:19 | 11:53:20 |
| Uptime | 55.501,67 s = 15,4 h (`uptime.txt` l.1) | 89,80 s (`meminfo.txt` l.1) | 691,23 s (`uptime.txt` l.1) |
| Contenido | perfil completo | solo meminfo, ps, oom_adj y getprop; sin vmstat ni smaps | perfil completo + `extras.txt` |
| Carga ajena | md5sum de todo el eMMC, justo después de leerlo por adb (Buffers 21.896 kB) | ninguna | ninguna |
| Uso previo | apps abiertas con el uso: demos, email, images y otras | ninguno | ninguno: 10 min sin tocar el reloj |
| /imdata | desmontado (`getprop.txt` l.87: unmounted; l.88: betalogger stopped) | montado (`getprop.txt` l.87–88) | montado (`df_mount.txt` l.8–9 y l.21; `getprop.txt` l.87–88) |
| USB | conectado | conectado | conectado; g_ether negocia CDC ECM (`dmesg.txt` l.176) |
| Batería | 100 % (`logcat_events.txt` l.2 y l.6163); sin estado de carga | sin dato | 'Charging', 100 % (`extras.txt` l.237–238). Subió del 94 % (`logcat_events.txt` l.53, 11:41:56,40) al 100 % (l.460, 11:48:00,62) |
| Pantalla | 0 'Screen OFF' en `logcat_main.txt` (06:50–09:32) | sin dato | encendida toda la ventana: un solo power_screen_state (`logcat_events.txt` l.55) y 0 'Screen OFF'. stay_on_while_plugged_in=3 (settings.db de p6) |
| Bluetooth | apagado (bluetooth_on=0 en settings.db de p6) | sin dato | casi seguro apagado: 'Bluetooth is OFF' (`logcat_main.txt` l.588); SS1BTPM sin ningún tty abierto (`extras.txt` l.198–208) |
| dmesg | de busybox, 16 KiB | — | de toolbox, completo: 198 líneas y 12.102 B desde [0,000000] |

El settings.db de p6 es la captura del eMMC de las 09:32.

**Discrepancias con el contexto de la tarea.** Mandan los archivos.

- V llevaba 15,4 h encendido, no ~13,8 h (`V/uptime.txt` l.1).
- T0 no se tomó al marcarse dev.bootcomplete=1 (~36,9 s), sino a 89,80 s:
  - 53 s después de esa marca;
  - 38,6 s después del montaje de /imdata.

  La espera se debió a la reconexión de adb en el Mac.
- El kernel arrancó hacia las 11:41:49 en hora del Mac:
  - cálculo desde N: 11:53:20 − 691,23 s = 11:41:48,8;
  - cálculo desde T0: 11:43:19 − 89,80 s = 11:41:49,2.

  Es ~9 s antes del eco "REBOOT enviado 11:41:58".
- La batería estaba en 'Charging', no en 'Not charging'.
- El reloj del i'm Watch va ~28 s por detrás del Mac.
  - En su propia hora arrancó a las 11:41:20,96. Fuente: `N/dmesg.txt` l.198, donde 35,64 s = 17:41:56,601 UTC.
  - Resta esa diferencia al cruzar el logcat con horas del Mac.

## 2. Tabla comparativa

Las cifras están en kB, salvo que se indique otra unidad. MemTotal vale 124.744 kB en los tres perfiles y no hay swap.

| Métrica | V | T0 | N | Fuente |
|---|---|---|---|---|
| MemFree | 1.904 | 27.752 | 27.704 | meminfo (V l.2, T0 l.3, N l.2) |
| Buffers | 21.896 | 3.524 | 3.524 | meminfo (l.3 / l.4 / l.3) |
| Cached | 12.300 | 46.604 | 46.624 | meminfo (l.4 / l.5 / l.4) |
| MemFree + Buffers + Cached | 36.100 | 77.880 | 77.852 | calculado |
| AnonPages | 72.020 | 35.948 | 35.948 | meminfo (l.18 / l.19 / l.18) |
| Mapped | 8.088 | 33.132 | 33.132 | meminfo (l.19 / l.20 / l.19) |
| Shmem | 628 | 544 | 544 | meminfo (l.20 / l.21 / l.20) |
| Unevictable | 3.960 | 3.580 | 3.580 | meminfo (l.12 / l.13 / l.12) |
| Slab | 4.972 | 4.220 | 4.260 | meminfo (l.21 / l.22 / l.21) |
| PageTables | 7.072 | 3.736 | 3.736 | meminfo (l.25 / l.26 / l.25) |
| KernelStack | 2.456 | 1.520 | 1.512 | meminfo (l.24 / l.25 / l.24) |
| Kernel dinámico (MemTotal − MemFree − Buffers − Cached − AnonPages) | 16.624 | 10.916 | 10.944 | calculado |
| nr_free_pages (páginas) | 500 | ≈ 6.938 (MemFree / 4) | 6.926 | vmstat l.1; T0 derivado |
| nr_file_pages (páginas) | 8.544 | ≈ 12.532 ((Buffers + Cached) / 4) | 12.537 | vmstat l.10; T0 derivado |
| nr_unevictable (páginas) | 990 | — | 895 | vmstat l.6 |
| allocstall desde el arranque | 12.207 | — | 23 | vmstat l.56 |
| pgmajfault desde el arranque | 11.365 | — | 769 | vmstat l.35 |
| Procesos de usuario reales | 38 | 26 | 26 | ps.txt y procs.txt, sin la recolección |
| Tareas del sistema (hilos, kernel incluido) | 307 | — | 189 | uptime.txt l.2 ('2/307' y '1/189') |
| Hilos de los procesos reales | 274 | — | 157 | procs.txt, calculado |
| Apps por adj | 0: 3 · 1: 1 · 7: 1 · 14: 7 · 15: 12 (24) | 0: 3 · 1: 1 · 2: 1 · 14: 5 · 15: 1 (11) | 0: 3 · 1: 1 · 2: 1 · 14: 5 · 15: 1 (11) | V `dumpsys_activity.txt` l.418–445; T0 `oom_adj.txt`; N `dumpsys_activity.txt` l.185–200 |
| USS de las apps por adj | 0: 12.596 · 1: 2.332 · 7: 1.528 · 14: 15.948 · 15: 23.608 (56.012) | — | 0: 19.052 · 1: 1.540 · 2: 1.576 · 14: 8.476 · 15: 1.692 (32.336) | procs.txt, calculado |
| PSS total | 78.811 | — | 67.998 | procs.txt, calculado |
| USS total | 66.676 | — | 46.676 | ídem |
| Private_Dirty total | 65.460 | — | 29.488 | ídem |
| Private_Clean total | 1.216 | — | 17.188 | ídem |
| ΣVmPTE (× 2 ≈ PageTables) | 3.504 | — | 1.852 | ídem |
| Libre + caché expulsable | 31.512 | — | 73.348 (56,0 % de 128 MiB) | calculado: MemFree + Buffers + Cached − ramdisk (3.960, estimado) − Shmem |

**Qué dice la tabla**

- **N no tiene presión de memoria.**
  - Tiene 6.926 páginas libres: 6,0 veces la suma de marcas high que fijaría el paso 2 (1.152).
  - allocstall vale 23, frente a 12.207 en V.
- **T0 ya es la línea base.**
  - De 89,8 s a 691 s, MemFree baja 48 kB y Cached sube 20 kB.
  - AnonPages, PageTables y Unevictable no cambian.
  - Los 26 PID y su oom_adj son los mismos (`T0/ps.txt` y `T0/oom_adj.txt` frente a N).
  - `getprop.txt` es idéntico byte a byte en T0 y N.
  - Esperar 10 min no cambia la medida; solo garantiza medir siempre en el mismo punto.
- **La memoria anónima baja a la mitad**, de 72.020 a 35.948 kB, por dos motivos:
  - En N faltan 13 apps que no arrancan solas:
    - 10 de adj 15: 3 demos, sideloadmanager, torch, tuner, compass, tardis, watcht y volumes;
    - watch, de adj 15, que arranca con el uso o con batería baja;
    - email e images, de adj 14.
  - Los heaps son más pequeños. Las 11 apps presentes en ambos perfiles suman 27.720 kB de Private_Dirty en V y 21.196 kB en N: V tiene un 30,8 % más.
    - system_server: 6.944 en V frente a 5.508 en N.
    - Hilos: iws 28 frente a 14; system_server 45 frente a 34.
    - Que los heaps crezcan con el uso es una inferencia: no hay perfiles intermedios.
- **El kernel dinámico baja 5.680 kB.**
  - PageTables (−3.336) y KernelStack (−944) bajan porque hay 12 procesos y 118 tareas menos.
  - Las bajadas de Slab (−712) y de 'otros' (−688) no se pueden atribuir con estos datos.
  - 'Otros' vale 1.436 kB en N.
- **La USS ya no equivale a lo que se libera.**
  - En N, el Private_Clean de los procesos suma 17.188 kB (en V, 1.216).
  - En las 11 apps, USS − Private_Dirty = 11.140 kB. De ellos, 7.680 son del acore 1924.
  - Al morir un proceso, esas páginas de archivo se quedan en Cached. Solo la parte anónima + kernel vuelve a MemFree.
- **Unevictable no mide todo el ramdisk.**
  - Los listados del rootfs suman al menos 968 páginas (3.872 kB): `extras.txt` l.9–186 e `imdata.txt`.
  - vmscan solo ha clasificado 895 (nr_unevictable = unevictable_pgs_culled). Las otras 73 páginas (292 kB) siguen en Active/Inactive(file), dentro de Cached.
  - V tiene 22 páginas (88 kB) más de lo calculado, y ningún dato las explica.
  - Que el ramdisk ocupe 3.960 kB en ambos arranques es una estimación.
- **El MemFree de N depende del fsck del arranque** (estimado).
  - A 39,46 s (`logcat_events.txt` l.84, watchdog_meminfo en bytes): Cached 67.940 kB, AnonPages 18.396 kB y MemFree 26.152 kB.
  - A 89,8 s (T0): Cached 46.604 kB.
  - Entre ambos momentos, MemTotal − (MemFree + Buffers + Cached) sube 20.156 kB; 17.552 kB de esa subida son AnonPages.
  - pgsteal suma 7.355 páginas (29.420 kB) desde el arranque.
  - Lo más probable es que el pico de fsck forzara la reclamación, pero no hay ninguna muestra de memoria durante fsck.
  - Por eso compara siempre la suma MemFree + Buffers + Cached, no MemFree sola.
- **Reservado antes de Linux: 6.328 kB**, confirmado por dmesg: 122.236 + 2.320 (initrd) + 188 (init) = 124.744 kB (`N/dmesg.txt` l.20, l.87 y l.181).
- **Identidad del LMK, comprobada en N:** Active(file) 16.280 + Inactive(file) 29.744 + Unevictable 3.580 + Shmem 544 = 50.148 kB = 12.537 páginas = nr_file_pages.

### Línea de tiempo del arranque de N

Los tiempos son uptime del reloj. El ancla es `dmesg.txt` l.198.

| s | Hito | Fuente |
|---|---|---|
| 7,45 y 8,10 | ext3 reproduce el journal de p5 y de p6 al montarlas | dmesg l.188 y l.195 |
| 9,86 | arranca zygote (boot_progress_start) | events l.1 |
| 25,65 | zygote termina de precargar 1.341 clases (13.956 ms) | main l.195 |
| 27,21 | nace system_server | main l.207 |
| ~36,7–37,0 | dev.bootcomplete=1 (inferido del código; no hay log propio) | — |
| 37,17 | arranca el launcher (HOME) | main l.388 |
| 37,86 | notificación de ADB con sonido (id 17040043) | events l.73 |
| 37,96 | arranca android.process.media por MediaProvider | main l.393; events l.74 |
| 43,87 | se ve el launcher | main l.516 |
| 43,94 | boot_progress_enable_screen; sale BOOT_COMPLETED | events l.102 |
| 44,29 | MountService pide montar /imdata | main l.523 |
| 44,35–51,17 | fsck_msdos de p1 (6,82 s) | main l.527–596 |
| 45,12–50,73 | arrancan alarmclock, calendar, appointments, imagent y bt.api | main l.547–586 |
| 51,18 | /imdata montado; init arranca betalogger | main l.598; rcfiles l.415–420 |
| 89,80 | foto T0 | T0 meminfo l.1 |
| 691,23 | perfil N | uptime l.1 |

## 3. Procesos que arrancan solos (N)

Los 26 procesos de N arrancan sin que nadie toque el reloj. Ya están en T0 (89,8 s) con el mismo PID y el mismo oom_adj.

La columna «Quién lo arranca» cita `logcat_main.txt` (main) y `rcfiles.txt`. Las cifras de memoria salen de `procs.txt` y están en kB.

| PID | Proceso | adj | Quién lo arranca | PSS | USS | Private_Dirty | Liberado | Liberado anónimo |
|---|---|---|---|---|---|---|---|---|
| 1 | init | −16 | kernel | 198 | 196 | 112 | 236 | 152 |
| 1784 | sh (console) | −16 | init | 98 | 64 | 64 | 116 | 116 |
| 1785 | servicemanager | −16 | init | 81 | 76 | 64 | 132 | 120 |
| 1786 | vold | −16 | init | 148 | 140 | 100 | 196 | 156 |
| 1787 | debuggerd | −16 | init | 78 | 72 | 56 | 124 | 108 |
| 1788 | rild | −16 | init (ril-daemon) | 159 | 140 | 128 | 216 | 204 |
| 1789 | zygote | −16 | init; 9,86 s | 6.157 | 3.728 | 940 | 3.964 | 1.176 |
| 1790 | mediaserver | −16 | init | 1.389 | 1.120 | 720 | 1.344 | 944 |
| 1792 | installd | −16 | init | 82 | 76 | 64 | 132 | 120 |
| 1793 | keystore | −16 | init | 120 | 104 | 92 | 168 | 156 |
| 1794 | SS1BTPM | −16 | init | 320 | 312 | 112 | 396 | 196 |
| 1795 | adbd | −16 | init | 160 | 160 | 56 | 232 | 128 |
| 1796 | audioserver | −16 | init | 370 | 324 | 180 | 488 | 344 |
| 1832 | system_server | −16 | zygote; 27,21 s (main l.207) | 10.155 | 7.712 | 5.508 | 8.348 | 6.144 |
| 2003 | logcat (betalogger) | −16 | init, al montarse /imdata (rcfiles l.415–420) | 123 | 116 | 96 | 172 | 152 |
| 1878 | launcher (android.process.acore, uid 10028) | 0 | actividad HOME; 37,17 s (main l.388) | 8.254 | 5.896 | 4.696 | 6.252 | 5.052 |
| 1898 | it.kynetics.imwatch.iws | 0 | servicio ImWatchService; 39,21 s (main l.408) | 4.569 | 3.016 | 2.308 | 3.392 | 2.684 |
| 1924 | acore de proveedores (android.process.acore, uid 10002) | 0 | ContactsProvider; 41,76 s (main l.440) | 12.165 | 10.140 | 2.460 | 10.532 | 2.852 |
| 1943 | com.android.inputmethod.latin | 1 | servicio LatinIME; 43,72 s (main l.515) | 2.828 | 1.540 | 1.396 | 1.844 | 1.700 |
| 1996 | it.imwatch.bluetooth.api | 2 | BootBroadcastReceiver; 50,73 s (main l.586) | 3.012 | 1.576 | 1.368 | 1.908 | 1.700 |
| 1887 | android.process.media | 14 | MediaProvider, tras la notificación de ADB; 37,96 s (main l.393) | 3.241 | 2.052 | 1.852 | 2.352 | 2.152 |
| 1907 | it.kynetics.imwatch.weather | 14 | WeatherContentProvider; 40,13 s (main l.412) | 2.691 | 1.472 | 1.336 | 1.788 | 1.652 |
| 1955 | it.imwatch.alarmclock | 14 | AlarmInitReceiver; 45,12 s (main l.547) | 2.591 | 1.392 | 1.308 | 1.684 | 1.600 |
| 1968 | com.android.calendar | 14 | CalendarReceiver; 47,59 s (main l.555) | 3.072 | 1.804 | 1.616 | 2.108 | 1.920 |
| 1979 | it.kynetics.imwatch.appointments | 14 | AppointmentAlarmBootBroadcastReceiver; 48,53 s (main l.560) | 2.999 | 1.756 | 1.472 | 2.048 | 1.764 |
| 1989 | it.kynetics.imwatch.imagent | 15 | WakeUpBroadcastReceiver; 50,05 s (main l.576) | 2.938 | 1.692 | 1.384 | 1.984 | 1.676 |
| | **Total (26)** | | | **67.998** | **46.676** | **29.488** | | |

Subtotales:

| Grupo | Procesos | USS | Private_Dirty |
|---|---|---|---|
| Nativos, system_server y betalogger | 15 | 14.340 | 8.292 |
| Apps | 11 | 32.336 | 21.196 |

Notas:

- **Coste de kernel.** «Liberado» incluye el coste de kernel. En zygote, system_server y los servicios críticos es solo indicativo: no se pueden parar.
- **Las 11 apps arrancan entre 37,2 y 50,7 s.** Ninguna espera a que alguien use el reloj.
- **Historial de 26 arranques** (logs de betalogger en p1, más N):
  - Las 11 apps arrancan solas en todos.
  - calendar, LatinIME, alarmclock, bt.api e imagent arrancan siempre por la misma vía.
  - weather arranca 2 veces, y appointments 1 vez, por servicios ImCloud además de su vía normal.
  - android.process.media arranca por MediaProvider en 10 de los 26. Su otra vía es MediaScannerReceiver.
  - En 7 de los 26, el launcher tarda 31–69 min y weather 16–69 min, por el modo batería baja de iws (ver riesgos).
- **No arrancan en N** (sin 'Start proc' ni proceso en `ps.txt`): com.android.settings ni it.kynetics.imwatch.watch. Arrancan con el uso.
  - Settings: 124 arranques en el historial, 121 de ellos por su widget.
  - watch: 22 arranques, sobre todo por el modo batería baja de iws. En 8 de los 26 arranques lo hace en el boot.
  - Settings no está en ninguno de los dos `procs.txt`: su coste (~2 MB) sigue estimado.
  - watch sí estaba en V (pid 2314, adj 15): USS 1.880 kB.
- **El acore 1924 aloja cuatro proveedores:** SuggestionProvider, ApplicationsProvider, ContactsProvider y UserDictionaryProvider (`dumpsys_activity.txt` l.81).
  - Mapea 47 APK. 42 son ajenos y suman 7.484 kB de Private_Clean (`procs.txt`).
  - Tiene 46 AssetManagers (`dumpsys_meminfo.txt` l.218).
- **Nativos frente a V.**
  - Private_Dirty de los 13 nativos comunes: 2.796 kB en V y 2.688 en N; 2.784 si se suma betalogger.
  - El liberado anónimo de rild, keystore, debuggerd, el sh de consola y audioserver es el mismo en V y en N.

## 4. Ahorro recalculado de los pasos 9–11

Cifras en kB, calculadas sobre `N/procs.txt`. La columna «Plan» es la cifra de `analisis_memoria.md`, que sale de V.

| Paquete | PID en N | USS | Liberado | Liberado anónimo | Plan |
|---|---|---|---|---|---|
| CalendarProvider | 1968 | 1.804 | 2.108 | 1.920 | 2.092 |
| imagent | 1989 | 1.692 | 1.984 | 1.676 | 1.688 |
| bluetooth.api | 1996 | 1.576 | 1.908 | 1.700 | 1.864 |
| appointments | 1979 | 1.756 | 2.048 | 1.764 | 2.688 |
| weather | 1907 | 1.472 | 1.788 | 1.652 | 2.876 |
| **Paso 9 (5 paquetes)** | | **8.300** | **9.836** | **8.712** | **11.208** |
| Paso 10 (ApplicationsProvider + GoogleSearch) | dentro de 1924 | sin medir | ~500 (estimado) | ~500 (estimado) | ~500 |
| **Pasos 9 + 10** | | | **10.336** | **9.212** | **11.708** |
| LatinIME | 1943 | 1.540 | 1.844 | 1.700 | 2.652 |
| android.process.media | 1887 | 2.052 | 2.352 | 2.152 | 2.256 |
| **7 paquetes (paso 9 + LatinIME + media)** | | **11.892** | **14.032** | **12.564** | **16.116** |
| **7 paquetes + paso 10** | | | **14.532** | **13.064** | **16.616** |
| alarmclock (paso 11, opcional) | 1955 | 1.392 | 1.684 | 1.600 | 1.736 |
| email, images y las 4 demos | no residentes | 0 | 0 | 0 | solo si se abren: 6,5 MB (email + images) y 6,4 MB (demos) |

**Qué significa**

- **Cifra que hay que esperar en el paso 14: la del liberado anónimo.**
  - El paso 13 reinicia el reloj. Tras el reinicio, el Private_Clean de los procesos desactivados ni se lee.
  - Esa memoria queda en MemFree en vez de en Cached, y la suma MemFree + Buffers + Cached no cambia.
- **Pasos 9 y 10.** MemFree + Buffers + Cached sube ~9,2 MB: 8.712 kB medidos y 500 estimados. El plan decía 11,7 MB.
- **Con LatinIME y media**, la suma sube ~13,1 MB (13.064 kB).
  - Pero el paso 14 se mide por USB con adb. Al arrancar suena la notificación de ADB, que abre MediaProvider, y android.process.media vuelve.
  - Por eso hay que esperar ~10,9 MB (13.064 − 2.152).
- **Diferencias con el plan.** Las cifras del plan para weather, appointments y LatinIME son de V, tras 15,4 h de uso:
  - weather: Private_Dirty 1.336 kB en N y 2.540 en V;
  - appointments: 1.472 y 2.368;
  - LatinIME: 1.396 y 2.328.
- **ApplicationsProvider + GoogleSearch: ~0,5 MB, sin medir.**
  - El priv dirty del acore 1924 (2.476 kB) supera en ~1,06 MB la mediana de las otras 9 apps pequeñas (1.416 kB).
  - Ese exceso no es solo suyo: en el mismo proceso viven ContactsProvider y UserDictionaryProvider. Los ~0,5 MB caben en él.
  - Al quitar ApplicationsProvider, Mapped debería bajar ~7,5 MB (estimado), porque el acore 1924 dejaría de mapear los 42 APK ajenos. La suma de caché no subiría.
- **Widget de Settings:** 0 en N. Solo evita arranques de Settings con el uso (~2 MB, estimado).
- **Validación adicional del paso 14**, calculada para los 5 procesos del paso 9:
  - ΔAnonPages −7.176 kB (suma de Private_Dirty);
  - ΔPageTables −1.140 kB (2 × 570);
  - ΔKernelStack −296 kB (8 × 37 hilos).

  Estas tres cifras dependen menos de la caché que MemFree.
- **Otros pasos medidos en N:**
  - Paso 6 (matar adj 15): solo hay un proceso, imagent. Libera 1.984 kB, de ellos 1.676 de anónima + kernel. En V había 12 procesos de adj 15 con 23.608 kB de USS.
  - Nativos: parar rild, keystore y debuggerd libera 468 kB de anónima + kernel (0,47 MB). Con console (116) y audioserver (344) son 928 kB (0,93 MB).
  - betalogger: 172 kB medidos (USS 116 + 56 de kernel); 152 kB de anónima + kernel. El plan estimaba ~120 kB.
  - busybox (paso 5): libera 451 páginas (1.804 kB), y el enlace nuevo ocupa 1, así que el neto es 1.800 kB.
    - En reposo pasan de Cached a MemFree, y la suma no cambia.
    - Bajo presión no mueven el punto de kill (ver la sección 5).

## 5. Distancia a los umbrales del LMK

**Parámetros:** `lmk.txt` l.1 y l.4, idénticos en V y N.

- adj: 0, 1, 2, 7, 14, 15.
- minfree: 1.536, 2.048, 4.096, 5.120, 5.632 y 6.144 páginas (6, 8, 16, 20, 22 y 24 MiB).

**Margen de N.** Se calcula restando el minfree a los valores de `vmstat.txt` l.1 (nr_free_pages 6.926) y l.10 (nr_file_pages 12.537).

| adj | minfree (páginas) | Margen de libre | Margen de caché | Procesos de N en ese adj |
|---|---|---|---|---|
| 15 | 6.144 | 782 páginas (3.128 kB) | 6.393 páginas (25.572 kB) | imagent |
| 14 | 5.632 | 1.294 (5.176 kB) | 6.905 (27.620 kB) | media, weather, alarmclock, calendar y appointments |
| 7 | 5.120 | 1.806 (7.224 kB) | 7.417 (29.668 kB) | ninguno; bt.api bajará aquí (ver riesgos) |
| 2 | 4.096 | 2.830 (11.320 kB) | 8.441 (33.764 kB) | bt.api |
| 1 | 2.048 | 4.878 (19.512 kB) | 10.489 (41.956 kB) | LatinIME |
| 0 | 1.536 | 5.390 (21.560 kB) | 11.001 (44.004 kB) | launcher, iws y acore 1924 |

**Qué significa**

- **Regla de kill (inferida).** El LMK de 2.6.35 solo mata si nr_free_pages y nr_file_pages bajan a la vez del minfree.
  - nr_file_pages incluye el rootfs y el shmem.
  - La regla sale del driver de 2.6.35. `lmk.txt` solo da los parámetros, y la regla no está verificada en este kernel.
  - Se puede confirmar en una prueba con debug_level 3, que imprime 'ofree … ofile' en cada llamada.
- **En reposo no se cumple ningún umbral.** En los seis niveles fallan las dos condiciones.
- **Bajo presión, decide la caché.** kswapd deja el libre en ~449–650 páginas, siempre por debajo de cualquier minfree.
- **Hacen falta unos 50 MiB de demanda nueva antes del primer kill** (estimado).
  - Primera cuenta: 51.048 kB ≈ 49,9 MiB.
  - Por otra vía, 50,7–51,5 MB de demanda anónima: anón + kernel suma hoy 46.892 kB.
- **Antes del primer kill habrá fallos de página mayores y lentitud** (estimado). La cuenta, en páginas:
  - Para bajar nr_file_pages de 12.537 a menos de 6.144 hay que expulsar 6.394.
  - Solo 4.254 están sin mapear (12.537 − nr_mapped 8.283).
  - De esas, al menos 919 son del rootfs, que nunca se reclama, y hasta 136 son shmem.
  - Quedan como mucho 3.335 páginas reclamables sin mapear (3.199 si todo el shmem está sin mapear).
  - Así que kswapd tiene que expulsar al menos ≈ 3.060 páginas mapeadas (≈ 12.240 kB), y hasta ≈ 3.195 en el segundo caso.
- **Orden de los kills** (estimado).
  - Primero cae imagent, el único proceso de adj 15.
  - Con la caché por debajo de 5.632 páginas caen los 5 de adj 14. El primero sería android.process.media, que tiene el RSS más alto (16.724 kB en `ps.txt`).
  - Por debajo de 5.120 caerían los de adj 7–13. Hoy no hay ninguno.
- **En reposo, un `pm` o un `am` no dispara el LMK** (estimado con la regla inferida).
  - Cada uno arranca una VM de ~3,9 MB, que puede bajar el libre por debajo de 6.144 páginas.
  - Pero la caché queda lejos del umbral.
- **Paso 2 (min_free_kbytes 3.072).**
  - En reposo no cambia nada.
  - Bajo presión cuesta de +511 a +613 páginas (2,0–2,4 MB) de reserva libre.
- **Quitar busybox no deja más apps vivas** (inferido). El rootfs cuenta dentro de nr_file_pages.
  - Solo dejan sitio a más apps la parte anónima + kernel de lo que se para.
  - El Private_Clean de un proceso parado sigue siendo caché.
- **Comparación con V** (cálculo con `V/vmstat.txt` l.1 y l.10).
  - El libre (500 páginas) ya estaba por debajo de todos los minfree.
  - A la caché (8.544) le faltaban 2.400 páginas (9.600 kB) para el umbral de adj 15.

## 6. Dudas de la sección 6 del plan

| Duda del plan | Estado | Qué aportan los datos nuevos |
|---|---|---|
| Perfil sesgado: caché real, EMPTY y frecuencia de kills | Resuelta en parte | El perfil a los 10 min ya existe (N). En reposo, la caché es Buffers 3.524 + Cached 46.624 kB, y no hay ningún kill desde el arranque (dmesg completo, 0 'sigkill'). Falta el perfil tras ~1 h de uso normal, desenchufado y con el BT encendido. Sin él no se decide EMPTY ni se conoce la frecuencia real de kills |
| Enlace BT con el teléfono | Abierta | En N el BT también estaba apagado. Ninguna medida tiene el enlace activo |
| ¿Usas alarmas, email, images, appointments, weather o el teclado? | Abierta | Depende del uso; los archivos no la resuelven |
| ¿Donut deja muertos los procesos tras `pm disable` y el reinicio? | Resuelta en parte | En 26 arranques, calendar, LatinIME, alarmclock, bt.api e imagent arrancan siempre por la vía que desactiva el plan. weather (2 veces) y appointments (1) arrancan también por servicios ImCloud. android.process.media arranca por MediaProvider en 10 de 26. Falta el `ps` del paso 14 |
| Ahorro de ApplicationsProvider/GoogleSearch | Resuelta en parte | Sigue sin medir. Hay una cota: el exceso de priv dirty del acore 1924 es de ~1,06 MB, compartido con ContactsProvider y UserDictionaryProvider, que viven en el mismo proceso. Falta `dumpsys meminfo` antes y después |
| ¿El sh acepta el gancho y `${p#/proc/}`? | Abierta, con un dato nuevo | PATH empieza por /sbin (`rcfiles.txt` l.62), y sh, test, `[`, cat y dmesg de /sbin son applets de busybox. `adb shell sh -n` prueba el ash de busybox, no /system/bin/sh. Usa `/system/bin/sh -n` |
| ~1,9 MB de Unevictable sin explicar; ¿enlaces duros de busybox? | Resuelta | busybox tiene 1 enlace (inodo 66), ocupa 451 páginas y es 0744 de 1000:1000. El rootfs suma ≥ 968 páginas (3.872 kB): busybox 1.804 kB, otros 8 binarios de /sbin 1.304, 159 enlaces simbólicos 636, y /init, los .rc y default.prop 128. /temp y /root están vacíos. Quedan sin explicar 22 páginas de V |
| ¿vold salta fsck si fsck_msdos no es ejecutable? | Resuelta en el binario | vold llama a `access('/system/bin/fsck_msdos', X_OK)`. Si falla, registra 'skipping checks' y monta igual. Con 0644 falla también para root. Falta la prueba en vivo |
| ¿El init de Kynetics lee `/data/local.prop`? | Abierta | El dmesg completo no tiene ninguna línea de init. Hace falta la prueba del plan |
| netdev_max_backlog, softnet_stat, /sys/kernel/slab y planificador | Resuelta | netdev_max_backlog 1000. softnet_stat: 3.521 tramas, 0 descartes y 0 time_squeeze. kmalloc-2048 tiene orden 2. El planificador es cfq (`extras.txt` l.1–8) |
| Eventos de batería y GC de system_server | Abierta | N también cargaba por USB. Hubo 552 battery_level en 667,82 s: uno cada 1,21 s (49,5/min). El ritmo casi no cambia con el nivel: 49,9/min al 94–99 % y 49,0/min al 100 %. system_server hace un GC cada 33,18 s. El dato desenchufado del historial (9,2 GC/h) es casi todo con la pantalla apagada y no aísla el efecto del USB. Con la pantalla apagada, iws espacia el sondeo de 30 a 240 s ('Reached the max value of 240 seconds' sale 180 veces en `p1:/LOGCAT`) |
| ¿Por qué arrancan pronto Settings y watch? | Resuelta en parte | En N no arrancan: lo hacen con el uso. 121 de los 124 arranques de Settings son por su widget. En los dos casos analizados arrancó 40 y 50 ms después de pulsar HOME (`p1:/LOGCAT` l.73825–73826 y l.70739–70740). watch arranca sobre todo por el modo batería baja de iws. Falta saber qué broadcast despierta el widget; CLOSE_SYSTEM_DIALOGS sigue siendo una hipótesis |
| SS1BTPM, GFP_DMA, framebuffer y log `radio` | Resuelta en parte | Framebuffer: 240 × 480 a 24 bpp. Ocupa 337,5 KiB si guarda 3 B por píxel y 450 KiB si usa 4; smem_len no está medido. Logs: main 256 KiB, events 256, radio 64 y system 64 (`dmesg.txt` l.142–145). GFP_DMA: sin dato. SS1BTPM: 4 sockets, una tubería y ashmem, sin ningún tty; con el BT apagado no es concluyente. El kernel trae BlueZ y el VNET de Stonestreet One: si se recorta el .config, el VNET tiene que quedarse |
| Origen de los ~17,9 M de tramas de usb0 | Abierta | En N, usb0 recibió 3.635 paquetes sin errores (`extras.txt` l.233). Esto no explica el origen |
| `service call activity 51` | Abierta | Sin datos nuevos |
| ¿Hace falta imagent para la hora? | Sin cambios | Sin datos nuevos; auto_time=0 en settings.db de p6 |

**Dudas nuevas**

- ¿Cuánto crecen los heaps tras ~1 h y tras ~15 h de uso? V solo da el extremo: +30,8 % de Private_Dirty.
- ¿Evita `setprop persist.adb.notify 0` que la notificación de ADB arranque media? Está sin probar.
- ¿De dónde salen las 22 páginas de más de Unevictable en V?
- ¿A qué se deben las bajadas de Slab (−712 kB) y de 'otros' (−688 kB) entre V y N?

## 7. Riesgos nuevos

1. **UsbStorageActivity puede volver a salir.**
   - En N no salió. Solo hay send_ums_status (main l.522) y ums_disabled/ums_disconnected (main l.530–531).
   - La dispara reconectar el cable con vold en marcha. MountService publica la notificación de USB y, al tocarla, abre UsbStorageActivity.
   - Con el cable puesto desde el arranque no salta.
   - Historial de p1: 7 'ums_connected', que son 6 episodios porque dos son un rebote de 0,33 s. Hubo 2 aceptaciones.
   - Aceptar desmonta /imdata y mata betalogger hasta reiniciar, porque el kernel no tiene gadget de almacenamiento.
   - umsauto=[true] no activa nada: el código solo acepta '1'.
   - Qué hacer: no toques esa notificación. El plan (3.4) propone quitar `ums_path` de vold.conf.
2. **La notificación de ADB arranca android.process.media.**
   - Suena al arrancar con adb activo y cada vez que se enchufa el USB (id 17040043, sonido por defecto).
   - Abre MediaProvider (events l.73–74).
   - Todas las medidas del plan son por usb0, así que media vuelve aunque se aplique el paso 11.
   - Mitigaciones sin probar: `setprop persist.adb.notify 0` o cambiar notification_sound.
3. **Modo batería baja de iws.**
   - Con la batería al 15 % o menos durante 30 s, iws pone HOME en WatchActivity, apaga el BT y para la música. Por encima del 15 % vuelve al launcher y restaura el BT.
   - En 8 de 26 arranques, watch arrancó en el boot.
   - En 7 de 26, el launcher llegó 31–69 min tarde y weather 16–69 min.
   - Un perfil tomado con batería baja verá watch en vez del launcher. Anota el nivel en cada perfil; `extras.txt` ya lo guarda.
4. **bt.api cambia de adj con el tiempo.**
   - En N está en adj 2 (started-services, `dumpsys_activity.txt` l.189) porque su servicio es reciente.
   - Tras 30 min sin actividad baja al adj oculto: bg-services, adj 7 en V (l.441). El plazo es MAX_SERVICE_INACTIVITY = 1.800.000 ms, en services.jar.
   - El reparto por adj de N es transitorio, y el cambio de LMK 'adj 7 → 9' le afecta.
5. **El arranque es la ventana más justa de memoria.**
   - fsck_msdos (44,35–51,17 s) coincide con la ola de BOOT_COMPLETED (45,12–50,73 s).
   - Contadores desde el arranque:
     - allocstall 23;
     - pgscan_direct 32 + 2.112;
     - ~1.016 páginas (~4 MiB) de reclamación directa (pgsteal 7.355 − kswapd_steal 6.339).
   - No hubo kills.
   - Que todo eso pasara en esa ventana es una inferencia: vmstat solo se leyó a 691 s.
   - Pico estimado de fsck: 27,96 MiB, con 2 tablas de 12,42 MiB y un buffer de 3,11 MiB durante menos de 3,17 s.
6. **fsck repara de verdad algunas veces.**
   - De 28 montajes (historial de p1 más N), 4 tuvieron reparación real (exit 4):
     - 2 por '/logcat has too many clusters allocated';
     - 2 por cadenas perdidas.
   - Los 28 corrigen además la pista next free del FSInfo, que es inocua.
   - Dos de las reparaciones tocan /logcat, el archivo de betalogger.
   - Con fsck_msdos a 0644 (3.5), la FAT deja de repararse.
7. **Para medir, espera a EXTERNAL_STORAGE_STATE=mounted, no a dev.bootcomplete.**
   - dev.bootcomplete=1 se marca a ~37 s: 7 s antes de BOOT_COMPLETED y 14 s antes de montar /imdata.
   - Si quitas betalogger con el truco del directorio, init.svc.betalogger deja de valer como señal.
8. **ext3 reproduce el journal al reiniciar.**
   - En N, p5 y p6 hicieron recovery (`dmesg.txt` l.188 y l.195) y avisan de checktime (l.184 y l.191).
   - `adb reboot` no las dejó limpias.
   - Sugerencia sin probar: `adb shell sync` antes de cada reinicio, sobre todo después de tocar p5.
9. **El reloj va ~28 s por detrás del Mac.** Resta esa diferencia al cruzar logs del reloj con horas del Mac.
10. **`sh -n` prueba busybox, no el sh de Android.**
    - Con /sbin primero en PATH, `adb shell` de root ejecuta applets de busybox.
    - La regla 'sin `[` ni `test`' de 2.1 no vale para root.
    - Valida el gancho con `/system/bin/sh -n`.
11. **La copia de busybox del paso 5 amplía permisos.**
    - El original es 0744 de 1000:1000. El plan lo copia como 0755 de root, así que cualquier uid podría ejecutarlo.
    - Hoy, las apps con otro uid caen a toolbox (inferido).
    - Sugerencia: deja la copia en 0744.
12. **Hay una sola medida por arranque.**
    - base y bloqueB son arranques distintos, y MemFree varía con el fsck.
    - Compara la suma MemFree + Buffers + Cached, y además ΔAnonPages, ΔPageTables y ΔKernelStack (sección 4).
13. **Las medidas con USB tienen su propio sesgo.**
    - Con USB la pantalla no se apaga (stay_on_while_plugged_in=3) e iws sondea cada 10 s.
    - Llegan ~49,5 eventos de batería por minuto.
    - watch y Settings no aparecen.
    - El ritmo de eventos y de GC se midió cargando y con la pantalla encendida.

## 8. Próximas medidas

1. **Perfil tras ~1 h de uso normal.** Hazlo desenchufado, con el BT encendido y el teléfono emparejado. Mídelo nada más enchufar y anota el nivel de batería.
2. **Paso 14.**
   - Espera a EXTERNAL_STORAGE_STATE=mounted.
   - Compara con N la suma MemFree + Buffers + Cached, AnonPages, PageTables, KernelStack y Mapped.
   - Cuenta con que android.process.media vuelva.
3. **`dumpsys meminfo` del acore de proveedores** antes y después del paso 10.
4. **Si quieres confirmar la regla del LMK**, haz una prueba controlada con debug_level 3.

## 9. Erratas del plan que no llevan corrección

El verificador las señaló, pero no forman parte de la lista de correcciones. Los números de línea son los del `analisis_memoria.md` actual, antes de aplicar ninguna corrección.

- **l.14, l.223 y l.253:** citan el acore de proveedores como 1908 y LatinIME como 1927. Son los PID de V; en N son 1924 y 1943. Los PID cambian en cada arranque.
- **l.18:** «pico transitorio de ~28 MiB». Es una estimación: no hay ninguna muestra de memoria durante fsck.
- **l.46:** «3,96 MB de rootfs». Los listados dan al menos 3.872 kB; 3.960 es el Unevictable de V.
- **l.110:** «Sin `[` ni `test`». No vale para root: /sbin trae esos applets de busybox y va primero en PATH.
- **l.319:** el comentario del `grep` del paso 14 dice «nada, o solo lo que no desactivaste». Con USB y adb, process.media seguirá apareciendo, porque lo arranca la notificación de ADB.
