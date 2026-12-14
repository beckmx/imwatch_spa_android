# Prueba de muneca.ko en el reloj real

## 1. Cargar (con USB conectado: así el reloj no se suspende)

```bash
adb -s 10.0.0.168:5555 push muneca.ko /data/local/tmp/muneca.ko
adb -s 10.0.0.168:5555 shell insmod /data/local/tmp/muneca.ko
adb -s 10.0.0.168:5555 shell dmesg | grep muneca     # "muneca: listo, IRQ 173 ..."
adb -s 10.0.0.168:5555 shell cat /proc/interrupts    # línea 173 "muneca"
```

Mover el reloj. Debe salir "muneca: movimiento N (INT1_SRC=..)" y subir el contador de la IRQ 173.

## 2. ¿Despierta de la suspensión?

Con el USB conectado el reloj no se suspende (no hubo ninguna suspensión en 40 min conectado).
La pantalla **no** se va a encender: el módulo solo despierta el kernel y toma un wake lock de 3 s; Android vuelve a dormirse. Lo que se mira es el log.

El kernel ya registra la causa de cada despertar (`/sys/module/wakelock/parameters/debug_mask` = 3):
`wakeup wake lock: <causa>` y `suspend: exit suspend, ret = 0 (<fecha> UTC)`. El reloj del reloj va ~18 s atrasado respecto a la Mac (medido el 2026-12-14).

1. **Control (quieto):** desconectar el USB y dejar el reloj quieto sobre la mesa, pantalla apagada, 3 minutos. No moverlo.
2. **Movimiento:** sin tocar botón ni pantalla, girarlo una vez. Anotar la hora exacta (UTC o local con segundos). Dejarlo quieto 1 minuto.
3. Conectar el USB. Si la Mac pierde la IP de en18, volver a ponerla.
4. Leer:

```bash
adb -s 10.0.0.168:5555 shell dmesg | grep -E "muneca|suspend: (enter|exit)|wakeup wake lock"
```

- **Control válido:** durante los 3 min quieto solo hay despertares `alarm_rtc` (u otros) y ningún `muneca: movimiento`.
- **Sí despierta:** hay un `wakeup wake lock: muneca` seguido de `suspend: exit suspend (...)` con hora igual a la anotada (±2 s, corrigiendo los 18 s), sin `alarm_rtc` en ese despertar, y justo después `muneca: movimiento N`.
- **No despierta:** el `muneca: movimiento` solo aparece cuando otra cosa lo despertó (alarma, botón, USB), con hora distinta de la del giro.

Ojo: el sensor retiene el evento (latch). Si se movió mientras el reloj estaba suspendido y algo más lo despertó, el kernel podría culpar a `muneca`. Por eso cuenta la hora, no solo el nombre.

## 3. Quitar

```bash
adb -s 10.0.0.168:5555 shell toolbox rmmod muneca    # el rmmod de busybox falla: busca /lib/modules
adb -s 10.0.0.168:5555 shell rm /data/local/tmp/muneca.ko
```

Al descargarse, el módulo deja los registros del sensor como estaban. Si algo saliera mal, reiniciar el reloj borra todo: el módulo no se instala en ningún lado.
