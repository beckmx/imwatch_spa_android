# Sensores del i'm Watch

## Lo que hay (revisado en el reloj real, 2026-12-14)

| Qué | Chip | Cómo se ve en el sistema |
|---|---|---|
| Micrófono | ADMP441 (MEMS digital I2S) | ALSA tarjeta 0, captura (`pcmC0D0c`) |
| Bocina | DAC del i.MX233 | ALSA tarjeta 1, reproducción (`pcmC1D0p`) |
| Touch | FocalTech FT5x06, I2C 0x38 | input "foca", IRQ 149 = GPIO0_21 |
| Acelerómetro + magnetómetro | ST **LSM303DLHC**: acelerómetro en I2C 0x19 (WHO_AM_I 0x0F = 0x33), magnetómetro en 0x1E (ID 0x0A-0x0C = "H43") | Sin driver ni HAL de sensores: lo leen desde las apps `libi2c-jni.so` (`laser.testcompass.I2cNativeLib`) por `/dev/i2c-0` (crw-rw-rw-) |
| Temperatura | controlador de batería | `/sys/class/power_supply/battery/temp` y `batt_temp` |

No tiene vibrador, sensor de luz, GPS ni sensor de ritmo cardiaco.

Hoy usan el acelerómetro: Compass, sacudir para posponer (alarma) y sacudir para rechazar llamada (iws).
No hay encendido de pantalla al girar la muñeca.

## Pines de interrupción del LSM303DLHC

| Pin del sensor | GPIO del i.MX233 | Cómo se comprobó |
|---|---|---|
| INT1 | **GPIO1_13** (banco 1, bit 13) | sigue a H_LACTIVE (CTRL_REG6_A bit 1) y pulsa con I1_DRDY1 (CTRL_REG3_A bit 4) |
| INT2 | **GPIO1_12** | sigue a H_LACTIVE, no pulsa con I1_DRDY1 |

- Los dos pines ya están en modo GPIO: MUXSEL2 = 0xFFAB0000, bits 24-27 = 3.
- Son entradas: DOE1 no tiene los bits 12 ni 13.
- PIN2IRQ1 los deja usar como fuente de interrupción.
- El kernel no les tiene ninguna interrupción registrada.

**Prueba:** se alternó la polaridad tres veces y siempre siguieron los mismos dos pines, sin ruido en reposo.
Al terminar se dejaron los registros como estaban: CTRL_REG1_A = 0x27 y CTRL_REG2..6_A = 0x00.

**Comprobado (2026-12-14): girar la muñeca enciende la pantalla y bajar el brazo la apaga, también desde suspensión.**
Módulo en `modulo_muneca/muneca.c` (se compila con `sh construir.sh`; procedimiento en `PRUEBA.md`).

Cómo funciona:
- INT1 del LSM303 → GPIO1_13 → IRQ 173, pedida con `IRQF_TRIGGER_HIGH | IRQF_ONESHOT | IRQF_NO_SUSPEND`: saca al i.MX233 de la suspensión (`wakeup wake lock: muneca`).
- Dos estados, con condición de nivel y umbral distinto (el 6D del LSM303 no tiene histéresis):
  - esperando subir: posición 6D solo ZH (`INT1_CFG=0xE0`, `INT1_THS=0x2C` = 704 mg, cono de ~43°), confirmada 200 ms después con el bit ZH de INT1_SRC. Con IA no sirve: en modo posición IA no se vuelve a activar (0x60 y luego 0x20).
  - esperando bajar: Z bajo en modo OR (`INT1_CFG=0x10`, `INT1_THS=0x10` = 256 mg, más de ~75°), sostenido 600 ms y nunca antes de 1,5 s desde que se encendió (al subir, el gesto sacude Z).
- Sin filtro pasa-altos (CTRL_REG2=0): el 6D necesita la gravedad. Boca arriba: Z = +960 mg, así que pantalla arriba = +Z.
- Encender: input_dev propio "muneca" que manda KEY_POWER (116). Android 1.6 (no 2.x) lo detecta en caliente (`EventHub: New keyboard ... keylayout=qwerty.kl`). Con la pantalla apagada, `interceptKeyTq` solo despierta y no entrega la tecla. Con la pantalla encendida la entrega, pero ninguna app la usa. En 1.6, WAKE y WAKE_DROPPED dan lo mismo: KEY_BACK llegaría a la app.
- Apagar: KEY_END (107, ENDCALL), igual que el botón; `end_button_behavior` = 2 (dormir) por defecto. Como el reloj no tiene servicio `phone`, `endCall()` no hace nada. Solo apaga si la pantalla la encendió el gesto; si la encendió el botón, una llamada o una alarma, no la toca.
- Estado de la pantalla: `register_early_suspend` (nivel 200). En el kernel del reloj `struct early_suspend` **no tiene** el campo `pm_mode` de los headers de Freescale; se comprobó por CRC con genksyms, y el módulo declara su propia struct.
- Medidas de seguridad: tope de 30 entradas al hilo en 10 s (con ecos) → apaga la interrupción. El tope saltó solo con una versión intermedia defectuosa y dejó el reloj bien. Reintento de I2C de hasta 3 s (un timeout de i2c-mxs dura 1 s). Una tecla de encender por cada apagado.

Lo que se aprendió en el camino:
- Con latch, una condición de umbral se vuelve a activar en cuanto se lee INT1_SRC mientras la condición se mantenga: un gesto daba ~10 eventos en 60 ms. Por eso se usan estados.
- Con la pantalla recién apagada hay una ventana de ~1 s antes de que llegue el early_suspend: un giro en ese momento no la enciende.
- `rmmod` de busybox falla (busca /lib/modules): usar `toolbox rmmod`.

**Instalado en el reloj (2026-12-14), carga solo al arrancar.** Archivos en `modulo_muneca/instalar/`:
- `/system/lib/modules/muneca.ko`: el módulo.
- `/system/etc/muneca/cargar.sh`: lo carga una vez por arranque (lock en `/dev/muneca.lock`), 45 s después de arrancar.
- `/system/bin/rild`: envoltorio. `init.rc` vive en el ramdisk del boot, y `ril-daemon` es el único servicio que corre como root con su binario en `/system`. El envoltorio lanza `cargar.sh` con `setsid` y hace `exec /system/bin/rild.orig`. En un reloj sin módem, rild no hace nada útil.
- Respaldo del rild original: `trabajo/respaldo_instalacion_muneca/rild.original` (md5 c10601a6efa38ab61185c38ce34c2ec0, igual al de `trabajo/p5/arbol/bin/rild`). También queda en el reloj como `rild.orig`.
- Verificado tras reiniciar: `muneca-arranque: cargado` a los 55 s, EventHub lo ve como teclado y `ril-daemon` sigue `running`.

Interruptores:
- No cargarlo: `adb shell touch /data/local/muneca.no`. Borrarlo para volver a cargar.
- Antes de `insmod` se crea `/data/local/muneca.cargando`, y se borra 60 s después. Si al arrancar todavía existe, el arranque anterior se cayó en ese minuto: no se carga y se crea `muneca.no`. Así se evita un ciclo de reinicios. Un reinicio normal dentro de ese minuto también lo desactiva.
- Quitar ya (sin reiniciar): `adb shell toolbox rmmod muneca`.

Desinstalar:

```bash
adb -s 10.0.0.168:5555 shell "mv /system/bin/rild.orig /system/bin/rild && rm -r /system/etc/muneca /system/lib/modules/muneca.ko && sync"
```

Actualizar el módulo: `sh construir.sh`, luego `adb push muneca.ko /system/lib/modules/muneca.ko`, `toolbox rmmod muneca` y `insmod /system/lib/modules/muneca.ko`.

## Registros GPIO del i.MX233 (base PINCTRL 0x80018000)

| Registro | Dirección |
|---|---|
| MUXSEL0..7 | 0x100..0x170 |
| DOUT0..2 | 0x500 / 0x510 / 0x520 |
| DIN0..2 | 0x600 / 0x610 / 0x620 |
| DOE | 0x700.. |
| PIN2IRQ | 0x800.. |
| IRQEN | 0x900.. |
| IRQLEVEL | 0xA00.. |
| IRQPOL | 0xB00.. |
| IRQSTAT | 0xC00.. |

Cada registro tiene alias SET, CLR y TOG en +4, +8 y +C.

`busybox devmem` (v1.14.3) no imprime nada si la salida no es una terminal. Por eso la sonda trae su propio lector.

## `sonda_i2c/`

Binario estático ARMv5 sin libc, con syscalls EABI directas.

```bash
clang --target=armv5te-none-eabi -march=armv5te -marm -mfloat-abi=soft -ffreestanding -fno-builtin \
  -fno-stack-protector -fno-unwind-tables -fno-asynchronous-unwind-tables -nostdlib -O2 -c sonda.c -o sonda.o
python3 -I enlazar.py sonda.o sonda        # no hay ld ARM en la Mac: enlazador mínimo propio
adb -s 10.0.0.168:5555 push sonda /data/local/tmp/sonda   # y chmod 755
```

Uso:
- `sonda r <addr> <reg> [n]`: lee registros I2C. Con n>1 pone el bit 0x80 de auto-incremento, que solo entiende el acelerómetro.
- `sonda w <addr> <reg> <val>`: escribe un registro I2C.
- `sonda m <física> [n]`: lee memoria física por mmap de `/dev/mem`, solo lectura.

Ejecutar los scripts con `busybox sh`: el `sh` del sistema pierde la salida en `$(...)`.
