# Revivir el i'm Watch (2026)

El **i'm Watch** de i'm SpA (Italia, 2012) fue uno de los primeros relojes inteligentes con Android. Su
nube (i'm Cloud) se apagó hacia 2016 y el reloj se quedó sin datos ni actualizaciones. Este repositorio
reúne todo lo necesario para revivir uno:
- el cable USB;
- el acceso por adb;
- un respaldo del eMMC;
- un emulador que corre su firmware;
- apps nuevas (carátulas, clima con avisos);
- un módulo de kernel que enciende la pantalla al girar la muñeca;
- una nube falsa;
- una correa imprimible.

![Carátulas](docs/caratulas.png)

## El reloj

| | |
|---|---|
| SoC | Freescale **i.MX233** (ARM926EJ-S, 454 MHz) |
| Pantalla | 240x240 táctil (FocalTech FT5x06, I2C 0x38), framebuffer `mxsfb` RGB888 con doble búfer (virtual 240x480) |
| Sistema | Android **1.6 Donut (API 4)**, kernel Linux 2.6.35.7, firmware `2.2.2_release_dev` (la imagen "i'm Droid" con adb, ya rooteada) |
| Almacenamiento | eMMC de 3.6 GB: p1 FAT32 `/imdata` (= `/sdcard`), p3 factory, p4 bootstream SB, p5 `/system` ext3, p6 `/data` ext3 |
| Sensores | Acelerómetro y magnetómetro ST LSM303DLHC (I2C 0x19/0x1E), micrófono ADMP441 (I2S), bocina por el DAC del SoC |
| Radio | Bluetooth clásico con la pila Stonestreet One Bluetopia (PAN, SPP, HFP, MAP). No tiene BLE, Wi-Fi ni GPS |
| No tiene | Vibrador, sensor de luz, sensor de ritmo cardiaco |

## 1. El cable: el jack de 3.5 mm es USB

El jack de "audífonos" del reloj es en realidad **USB 2.0**: carga y datos. El cable original era propio y
su pinout no estaba publicado. Lo sacamos midiendo:

![Cable USB](docs/cable_usb_jack.svg)

| Sección del plug TRRS | Señal | Color USB | Pin USB-A |
|---|---|---|---|
| Base (manga, junto al cuerpo) | VBUS 5 V | rojo | 1 |
| Anillo 1 | GND | negro | 4 |
| Anillo 2 | D− (o D+) | blanco | 2 |
| Punta | D+ (o D−) | verde | 3 |

- **Cómo se midió.** Con la batería desconectada y el multímetro en modo diodo, la roja en GND y la negra
  en la base dan ~779 mV estables: es el diodo de protección de VBUS. Al invertir las puntas, la lectura
  sube hasta OL mientras se cargan los capacitores de entrada. La punta y el anillo 2 dan OL en los dos
  sentidos: son la pareja de datos.
- **Por qué VBUS va en la base.** Al meter el plug, la base es la única sección que no roza el contacto de
  GND, así que no hace un corto momentáneo.
- **D+ y D−.** Si la computadora no ve el reloj, intercambia el verde y el blanco. Invertirlos no daña
  nada.
- **Cuidado con los cables genéricos** "USB a 3.5 mm" de carga: ponen 5 V en la punta y GND en la base.
  En este reloj eso invierte VBUS y GND, así que mide cualquier cable antes de conectarlo.
- **La batería original estaba inflada** y se cambió por una nueva antes de las pruebas.

![Pads del jack y del cargador](docs/fotos/interior_pads_jack.jpg)

*Interior, con la tapa abierta y la batería inflada ya retirada. Los pads plateados grandes de arriba
son las patas del jack de 3.5 mm (el cuerpo negro asoma a la derecha). El pad rectangular de arriba a la
derecha es GND: tiene continuidad con el negativo de la batería.*

### Conectarse

Por USB, el reloj aparece solo como **"RNDIS/Ethernet Gadget"** (VID 0525, PID a4a2). No ofrece
almacenamiento masivo ni adb por USB: **adb va por red**. El reloj tiene una IP fija, `10.0.0.168`, en su
`usb0`.

```bash
# macOS: la interfaz nueva (enXX) aparece al conectar el reloj
sudo ifconfig en18 inet 10.0.0.1 netmask 255.255.255.0 alias
adb connect 10.0.0.168:5555
adb -s 10.0.0.168:5555 shell
```

Si reinicias el reloj, el Mac pierde el alias y hay que volver a ponerlo. La guía oficial de i'm SpA
(archivada en Wayback) usaba la misma IP.

> **Advertencias del reloj real**
> - **No leas `/sys/class/regulator/*`:** reinicia el reloj (oops del kernel).
> - **`www.imcloud.com` pertenece a otra persona desde 2016.** Este repo la bloquea en el `hosts` del
>   reloj y del emulador.
> - **Respalda antes de tocar `/system`:** `adb pull /dev/block/mmcblk0` (~1.2 MB/s). El `nc` de busybox
>   corta las copias.

## 2. Qué hay en el repositorio

| Carpeta | Qué es |
|---|---|
| [`complementarias/caratulas`](complementarias/caratulas/README.md) | APK con 7 carátulas: Gradiente, Tourbillon, Buceo, Anillo, Cifras, Panel y Franjas. Salen en el selector de relojes del launcher (mantén presionada la hora). |
| [`complementarias/clima`](complementarias/clima/README.md) | App **Clima** con datos de Open-Meteo para varias ciudades y 4 páginas por ciudad. Avisa con sonido y alerta en pantalla cuando empieza a llover o la temperatura baja a 10° o menos. También alimenta la app de clima original. |
| [`complementarias/sensores`](complementarias/sensores/README.md) | Mapa de sensores y pines. `modulo_muneca/` es un módulo de kernel propio (`muneca.ko`): enciende la pantalla al girar la muñeca y la apaga al bajar el brazo, usando INT1 del LSM303DLHC (GPIO1_13), incluso desde suspensión. |
| [`complementarias/nube`](complementarias/nube/README.md) | **i'm Cloud falso**: servidor HTTPS que contesta al agente del reloj (imagent) con clima, noticias y citas. |
| [`complementarias/plan_complementarias.md`](complementarias/plan_complementarias.md) | Ideas e investigación: iPhone, Bluetooth, notificaciones. |
| [`emulador`](emulador/README.md) | El **firmware del reloj corriendo en un emulador** en un Mac con Apple Silicon: QEMU1 de las SDK Tools 25.1.7 bajo Rosetta 2, con un parche de señales en `rosetta/`. `build/scripts/build_apk.sh` compila APKs para API 4 sin Gradle. |
| [`espejo`](espejo/README.md) | Espejo en el navegador: ve la pantalla del reloj o del emulador y mándale toques y teclas. |
| [`herramientas`](herramientas/README.md) | `imgkit`: extrae, edita y reempaca las imágenes ext3 del reloj en macOS, sin montarlas. |
| [`correa`](correa/README.md) | Correa de TPU paramétrica en OpenSCAD, con cierre de botón o hebilla, y sus STL listos para imprimir. |
| `perfil_memoria` | Perfil de memoria del reloj (~2 MB libres) y plan para aligerarlo. |
| `trabajo/p5` | Copia extraída de la partición `/system` del reloj. |
| `trabajo/decomp` | Apps del sistema decompiladas con jadx: imagent, clima, launcher, iws, sport… |
| `trabajo/kernel_src` | Fuentes del kernel usadas como referencia para el módulo. |
| `respaldo_*` | Respaldos de lo que se cambió en el reloj (hosts, apps quitadas, datos del clima), con instrucciones para restaurar. |
| `imdata_extraido` | Calibración de los sensores y metadatos de actualizaciones de `/imdata`. |

### Clima

![Clima](docs/clima.png)

## 3. Compilar e instalar una app

```bash
E=$PWD/emulador P=$PWD/complementarias/clima
KS=$E/build/prueba-debug.keystore FW_DIR=$PWD/trabajo/p5/arbol/framework \
  bash $E/build/scripts/build_apk.sh $P $E/sdk25/platforms/android-4/android.jar $P/out
adb -s emulator-5554 install -r $P/out/app.apk      # emulador
adb -s 10.0.0.168:5555 install -r $P/out/app.apk    # reloj real
```

- Necesitas JDK 17 y `d8`.
- `FW_DIR` revisa que cada clase o método que usa la app exista en el framework real del reloj.
- La llave `prueba-debug.keystore` es solo de depuración. Firma siempre con la misma para poder actualizar.

## 4. Lo que NO está aquí

- **Datos personales:** el respaldo completo del eMMC, las particiones (`/data` tiene mensajes, cuentas y
  fotos) y la galería de `/imdata`.
- **Discos del emulador:** `userdata`, la SD (es copia de p1) y la caché. `emulador/avd/*.ini` y
  `config.ini` sí están.
- **La llave TLS de la nube falsa.** Genera una propia (ver `complementarias/nube/README.md`).

`emulador/system_reloj_emu.img` (el `/system` del reloj, ya adaptado) sí está, así que el emulador arranca
sin el reloj. Para la SD, copia la p1 de tu propio reloj (`adb pull /dev/block/mmcblk0p1`) y ponle una
tabla de particiones como se explica en `emulador/README.md`. Si no tienes SD, crea un AVD con una SD
vacía.

## Créditos y licencias

- El firmware, las apps de i'm SpA y el código decompilado pertenecen a sus dueños. Se incluyen solo como
  referencia para conservar el dispositivo.
- El SDK de Android (`emulador/sdk25`, `emulador/sdk_api4_system`) está bajo la licencia del SDK de Android.
- El kernel Linux está bajo GPLv2.
- Lo demás (apps, módulo, scripts, correa y documentación) es trabajo propio de este proyecto.
