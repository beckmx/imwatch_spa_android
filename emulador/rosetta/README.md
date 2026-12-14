# Caídas del emulador bajo Rosetta ("unexpectedly got a signal in sigtramp")

## Síntoma

El emulador clásico (`sdk25/tools/emulator64-arm`, SDK Tools 25.1.7, x86_64) se cierra solo con:

```
rosetta error: unexpectedly got a signal in sigtramp
```

El informe de macOS dice `SIGABRT`, namespace `ROSETTA`. Sin parche, el emulador cayó a los 105, 117 y 295 s. Una vez aguantó 780 s.

## Causa

- El motor es QEMU1 de la rama `emu-2.0-release` de AOSP (`platform/external/qemu`). En macOS solo compila el timer de alarma `unix`.
  - Es un `setitimer(ITIMER_REAL)` periódico: primero a los 10 ms y luego cada 999 µs (~1 kHz).
  - Dura toda la vida del proceso. No hay opción ni variable que lo cambie: `-clock` solo acepta `unix`; `-icount` y `-cpu-delay` no lo tocan.
- Esa `SIGALRM` es de proceso. XNU la entrega al primer hilo, en orden de creación, que no la bloquea.
  - En Linux, QEMU bloquea todas las señales en el hilo principal. En macOS no: desde el commit `3087301` ("Fix hang on OS X") ese bloqueo es solo para Linux.
  - Resultado: casi toda la `SIGALRM` le cae al hilo principal de Qt/Cocoa. Si está dentro del manejador, la siguiente va a `NSEventThread`.
- Rosetta aborta cuando una señal llega a un hilo en un estado que no sabe manejar (dentro de `mach_msg`, `nanosleep`, o de su propio trampolín de señales). Los informes `.ips` muestran justo esos hilos: el principal (HIToolbox), `NSEventThread` (`mach_msg`, `rax=0x10004005` = `MACH_RCV_INTERRUPTED`) y, en las pruebas, un hilo de registro dormido en `nanosleep`.
- El mensaje sale del runtime de Rosetta (`/usr/libexec/rosetta/runtime`, `signal_handler` de `ThreadContextSignals.cpp`). Lo lanza cuando llega una señal mientras el hilo todavía está en el trampolín de señales de Rosetta (`__TEXT,runtime_sigtramp`): una segunda entrega antes de terminar la primera. Rosetta intenta impedirlo con `sa_mask` llena, así que es un bug interno de Rosetta o del kernel. Apple no lo ha reconocido. La tasa de ~1000 señales/s lo vuelve frecuente. En los informes de la Mac, los 23 abortos fueron en hilos receptores dormidos en una llamada al sistema (principal, `NSEventThread`, `vigia-senales`), nunca en MainLoopThread.
- Bloquear la señal en esos hilos no sirve: algo fuera del interposer la vuelve a desbloquear en el hilo principal, y bajo Rosetta el hilo de registro cayó aun con todas las señales bloqueadas.

## Parche: `senales.dylib`

Interposer x86_64 cargado con `DYLD_INSERT_LIBRARIES`. El binario no está firmado, así que dyld lo acepta.

- `EMU_ALRM_HILO=1`: no arma el timer del kernel. Un hilo propio (`ritmo-SIGALRM`, con todas las señales bloqueadas) manda `pthread_kill(MainLoopThread, SIGALRM)` con el mismo periodo. Ya no existe `SIGALRM` de proceso: solo la recibe el hilo de QEMU que armó el timer.
- `EMU_SIN_APPNAP=1`: pide a macOS que no aplique App Nap (`NSProcessInfo beginActivityWithOptions:`, como hace el emulador moderno de Google). Con la ventana oculta o la pantalla bloqueada, App Nap bajaba el timer de 1 kHz a ~20 Hz y la prioridad del proceso a 4.
- Diagnóstico: `EMU_SENALES_DIR=carpeta` escribe `senales_<pid>.log` (sigaction, setitimer y un conteo cada 5 s). `EMU_CONTAR=1` además cuenta entregas por hilo (perturba la medida). `EMU_ITIMER_US=N` cambia el periodo.

`correr_emulador.sh` lo carga por defecto con `EMU_ALRM_HILO=1 EMU_SIN_APPNAP=1`. `--sin-parche` arranca sin él.

Compilar (siempre a un archivo nuevo y luego `mv`: los emuladores que corren tienen abierto el viejo):

```sh
cd imwatch/emulador/rosetta
clang -arch x86_64 -dynamiclib -O2 -Wall -Wextra -mmacosx-version-min=10.13 -lobjc \
    -Wl,-install_name,senales.dylib -o senales.dylib.nuevo senales.c && mv -f senales.dylib.nuevo senales.dylib
```

Las variables `DYLD_*` no pasan a través de binarios protegidos por SIP (`/bin/sh`, `/usr/bin/perl`, `/usr/bin/env`) cuando ya vienen en su entorno. Sí llegan si el script las exporta o si `env VAR=... programa` las pone justo antes de ejecutar un binario no protegido.

## Pruebas

`prueba_estabilidad.sh NOMBRE SEGUNDOS AVD PUERTO [VAR=valor ...]` arranca el AVD con el sistema del reloj y su SD, pone carga de adb como la del espejo (lee `/dev/graphics/fb0` cada 0,2 s) y anota en `resultados.tsv` cuánto aguantó. `serie_pruebas.sh` lo repite hasta gastar el tiempo dado. Los registros quedan en `registros/`.

Estrés: con `EMU_SENALES_DIR` hay un hilo de registro (`vigia-senales`) dormido en `nanosleep`, que es víctima fácil. Sirve para comparar rápido.

Resultados del 2026-12-12 (`resultados.tsv`). La pantalla de la Mac estuvo bloqueada durante todas las pruebas:

| Configuración | Tiempo | Caídas |
|---|---|---|
| Sin interposer (como estaba) | 4 arranques | 3 (105, 117 y 295 s); uno aguantó 780 s |
| Timer del kernel + estrés, con App Nap | 600 s | 14, cada 32–49 s |
| Timer del kernel + estrés, sin App Nap | 600 s | 3 (53, 100 y 112 s); la cuarta aguantó 326 s hasta el límite |
| `EMU_ALRM_HILO=1`, sin estrés | 901 s | 0 |
| `EMU_ALRM_HILO=1` + estrés, con App Nap | 600 s | 0, pero a los ~40 s App Nap bajó el ritmo a ~20 señales/s |
| `EMU_ALRM_HILO=1` + estrés, sin App Nap | 602 s, a ~960 señales/s | 0 |

- Sin parche, los hilos que abortaron fueron el registro (`vigia-senales`, en `nanosleep`), el principal (`com.apple.main-thread`) y `NSEventThread`.
- Con la tasa de caídas sin parche de la prueba justa (3 en ~590 s), sobrevivir 602 s por azar tiene ~5 % de probabilidad. Es buena señal, no prueba definitiva: el parche quita la señal de proceso, pero sigue habiendo una señal asíncrona bajo Rosetta, y la carrera interna de Rosetta podría seguir existiendo en MainLoopThread.
- App Nap empeora mucho las caídas sin parche: con App Nap, 14 caídas en 10 min; sin App Nap, 3.

Si vuelve a caerse con el parche, el siguiente paso es no usar señales: un hilo que llame directo al manejador de QEMU (`host_alarm_handler` solo marca banderas y llama a `cpu_exit`), como hace QEMU moderno. Otras salidas:
- correr el emulador en hardware x86: la MacBook Air o el PC Windows, viéndolo desde la M2 con el espejo por túnel SSH;
- MiniDroid, un tablero goldfish sobre QEMU moderno nativo, sin probar con este sistema.

Rosetta de uso general solo está prometido hasta macOS 27.

## Archivos

- `senales.c`, `senales.dylib`: el interposer.
- `prueba_estabilidad.sh`, `serie_pruebas.sh`: pruebas de estabilidad.
- `resultados.tsv`: una línea por prueba.
- `registros/`: salida del emulador y `senales_<pid>.log` de cada prueba.
