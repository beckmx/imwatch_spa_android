# Reviving the i'm Watch (2026)

The **i'm Watch** by i'm SpA (Italy, 2012) was one of the first Android smartwatches. Its cloud (i'm
Cloud) shut down around 2016, which left the watch with no data and no updates. This repository has
everything needed to bring one back:
- the USB cable;
- adb access;
- an eMMC backup;
- an emulator that runs the watch's own firmware;
- new apps (watch faces, weather with alerts);
- a kernel module that turns the screen on when you raise your wrist;
- a fake cloud;
- a printable strap.

The sub-folder READMEs and the code comments are in Spanish. Folder names are Spanish too; the table in
section 2 translates them.

![Watch faces](docs/caratulas.png)

## The watch

| | |
|---|---|
| SoC | Freescale **i.MX233** (ARM926EJ-S, 454 MHz) |
| Display | 240x240 touchscreen (FocalTech FT5x06, I2C 0x38), `mxsfb` framebuffer, RGB888, double-buffered (virtual 240x480) |
| System | Android **1.6 Donut (API 4)**, Linux kernel 2.6.35.7, firmware `2.2.2_release_dev` (the "i'm Droid" image with adb, already rooted) |
| Storage | 3.6 GB eMMC: p1 FAT32 `/imdata` (= `/sdcard`), p3 factory, p4 SB bootstream, p5 `/system` ext3, p6 `/data` ext3 |
| Sensors | ST LSM303DLHC accelerometer + magnetometer (I2C 0x19/0x1E), ADMP441 microphone (I2S), speaker on the SoC DAC |
| Radio | Classic Bluetooth on the Stonestreet One Bluetopia stack (PAN, SPP, HFP, MAP). No BLE, Wi-Fi or GPS |
| Missing | Vibration motor, light sensor, heart-rate sensor |

## 1. The cable: the 3.5 mm jack is USB

The watch's "headphone" jack is actually **USB 2.0**: charging and data. The original cable was
proprietary and its pinout was never published. We worked it out with a multimeter:

![USB cable](docs/cable_usb_jack.svg)

| TRRS plug section | Signal | USB wire colour | USB-A pin |
|---|---|---|---|
| Sleeve (next to the body) | VBUS 5 V | red | 1 |
| Ring 1 | GND | black | 4 |
| Ring 2 | D− (or D+) | white | 2 |
| Tip | D+ (or D−) | green | 3 |

(The diagram labels are in Spanish: *Base (manga)* = sleeve, *Anillo* = ring, *Punta* = tip.)

- **How it was measured.** With the battery disconnected and the multimeter in diode mode, red probe on
  GND and black on the sleeve reads a steady ~779 mV: that is the VBUS protection diode. With the probes
  reversed, the reading climbs to OL while the input capacitors charge. Tip and ring 2 read OL both ways:
  they are the data pair.
- **Why VBUS is on the sleeve.** When you insert the plug, the sleeve is the only section that never
  slides past the GND contact, so it cannot cause a momentary short.
- **D+ and D−.** If the computer does not see the watch, swap the green and white wires. Swapping them
  does no harm.
- **Watch out for generic "USB to 3.5 mm" charging cables.** They put 5 V on the tip and GND on the
  sleeve. On this watch that reverses VBUS and GND, so measure any cable before you plug it in.
- **The original battery was swollen.** It was replaced with a new one before any testing.

![Jack pads](docs/fotos/interior_pads_jack.jpg)

*Inside, with the back open and the swollen battery removed. The large silver pads at the top are the
3.5 mm jack's solder pads; the black jack body shows on the right. The rectangular pad at the top right is
GND: it has continuity with the battery negative.*

### Connecting

Over USB the watch shows up only as **"RNDIS/Ethernet Gadget"** (VID 0525, PID a4a2). It offers no mass
storage and no USB adb: **adb runs over the network**. The watch has a fixed IP, `10.0.0.168`, on its
`usb0`.

```bash
# macOS: a new interface (enXX) appears when you plug the watch in
sudo ifconfig en18 inet 10.0.0.1 netmask 255.255.255.0 alias
adb connect 10.0.0.168:5555
adb -s 10.0.0.168:5555 shell
```

If the watch reboots, the Mac loses the alias and you have to add it again. i'm SpA's official guide
(archived on the Wayback Machine) used the same IP.

> **Warnings for the real watch**
> - **Do not read `/sys/class/regulator/*`:** it reboots the watch (kernel oops).
> - **`www.imcloud.com` has belonged to someone else since 2016.** This repo blocks it in the watch's
>   and the emulator's `hosts` file.
> - **Back up before you touch `/system`:** `adb pull /dev/block/mmcblk0` (~1.2 MB/s). Busybox `nc`
>   truncates copies.

## 2. What is in the repository

| Folder | What it is |
|---|---|
| [`complementarias/caratulas`](complementarias/caratulas/README.md) (watch faces) | APK with 7 watch faces: Gradiente, Tourbillon, Buceo, Anillo, Cifras, Panel and Franjas. They appear in the launcher's watch picker (long-press the time). |
| [`complementarias/clima`](complementarias/clima/README.md) (weather) | **Clima** app with Open-Meteo data for several cities and 4 pages per city. It plays a sound and shows an on-screen alert when rain starts or the temperature drops to 10 °C or below. It also feeds the stock weather app. |
| [`complementarias/sensores`](complementarias/sensores/README.md) (sensors) | Sensor and pin map. `modulo_muneca/` is our own kernel module (`muneca.ko`): it turns the screen on when you raise your wrist and off when you lower your arm, using the LSM303DLHC INT1 line (GPIO1_13), even from suspend. |
| [`complementarias/nube`](complementarias/nube/README.md) (cloud) | **Fake i'm Cloud**: an HTTPS server that answers the watch's agent (imagent) with weather, news and appointments. |
| [`complementarias/plan_complementarias.md`](complementarias/plan_complementarias.md) | Ideas and research: iPhone, Bluetooth, notifications. |
| [`emulador`](emulador/README.md) (emulator) | The **watch's firmware running in an emulator** on an Apple Silicon Mac: QEMU1 from SDK Tools 25.1.7 under Rosetta 2, with a signal patch in `rosetta/`. `build/scripts/build_apk.sh` builds API 4 APKs without Gradle. |
| [`espejo`](espejo/README.md) (mirror) | Browser mirror: see the watch's or the emulator's screen and send it taps and keys. |
| [`herramientas`](herramientas/README.md) (tools) | `imgkit`: extracts, edits and repacks the watch's ext3 images on macOS without mounting them. |
| [`correa`](correa/README.md) (strap) | Parametric TPU strap in OpenSCAD, with a button or buckle closure, plus print-ready STLs. |
| `perfil_memoria` (memory profile) | Memory profile of the watch (~2 MB free) and a plan to slim it down. |
| `trabajo/p5` | Extracted copy of the watch's `/system` partition. |
| `trabajo/decomp` | System apps decompiled with jadx: imagent, weather, launcher, iws, sport… |
| `trabajo/kernel_src` | Kernel sources used as a reference for the module. |
| `respaldo_*` (backups) | Backups of everything changed on the watch (hosts, removed apps, weather data), with restore instructions. |
| `imdata_extraido` | Sensor calibration and update metadata from `/imdata`. |

### Weather

![Weather](docs/clima.png)

## 3. Building and installing an app

```bash
E=$PWD/emulador P=$PWD/complementarias/clima
KS=$E/build/prueba-debug.keystore FW_DIR=$PWD/trabajo/p5/arbol/framework \
  bash $E/build/scripts/build_apk.sh $P $E/sdk25/platforms/android-4/android.jar $P/out
adb -s emulator-5554 install -r $P/out/app.apk      # emulator
adb -s 10.0.0.168:5555 install -r $P/out/app.apk    # real watch
```

- You need JDK 17 and `d8`.
- `FW_DIR` checks that every class and method the app uses exists in the watch's real framework.
- `prueba-debug.keystore` is a debug-only key. Always sign with the same key so updates install over the
  previous version.

## 4. What is NOT here

- **Personal data:** the full eMMC backup, the partitions (`/data` holds messages, accounts and photos)
  and the `/imdata` gallery.
- **Emulator disks:** `userdata`, the SD card (a copy of p1) and the cache. The AVDs' `config.ini` files
  are included. `correr_emulador.sh` regenerates `emulador/avd/*.ini` on every start, because it holds the
  absolute path of your copy.
- **The fake cloud's TLS key.** Generate your own (see `complementarias/nube/README.md`).

`emulador/system_reloj_emu.img` (the watch's `/system`, already adapted) is included, so the emulator
boots without a watch. For the SD card, copy p1 from your own watch (`adb pull /dev/block/mmcblk0p1`) and
add a partition table as described in `emulador/README.md`. If you have no SD image, create the AVD with
an empty SD card.

## Credits and licences

- The firmware, i'm SpA's apps and the decompiled code belong to their owners. They are included only as
  a reference for preserving the device.
- The Android SDK (`emulador/sdk25`, `emulador/sdk_api4_system`) is under the Android SDK licence.
- The Linux kernel is under GPLv2.
- Everything else (apps, module, scripts, strap and docs) is this project's own work.
