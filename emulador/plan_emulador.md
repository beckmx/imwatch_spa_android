# Plan: ver la UI del i'm Watch en un emulador

Fecha: 2026-12-12.
Base: cuatro frentes de análisis y su verificación independiente.
Nada de este plan se ha ejecutado todavía. Son pasos para que los corras tú.

> **Actualización 2026-12-12, tarde:** se probó la variante Rosetta (sección 8) con el camino B en el **M2** y funciona: el emulador clásico 25.1.7, copiado de la Air, arranca el /system del reloj en ~70 s y muestra el launcher bertha. Cómo usarlo: `README.md` y `correr_emulador.sh` de esta carpeta. Ya no hace falta la Air.
Ningún paso usa el reloj, salvo los marcados **[RELOJ]**.

**Respuesta corta.** No existe emulador oficial del i'm Watch. Pero sí puedes ver la UI de tu reloj en un emulador: el emulador clásico de Android 1.6 en la MacBook Air, arrancado con el /system de tu reloj (camino B). No hace falta descargar nada. El arranque aún no se ha probado.

## 0. Cómo leer este plan

- **[V]** verificado, con fuente.
- **[S]** supuesto con base, sin probar.
- **[NV]** no se puede verificar sin arrancar el emulador.
- **[OK]** necesita tu aprobación: copia de binarios, escritura en otra máquina o descarga.
- Fuentes web: (W1), (W2)… en la sección 12.

Atajos de rutas:

| Atajo | Ruta |
|---|---|
| `PERFIL` | `perfil_memoria/20261212_115320_base_reinicio` |
| `ARBOL` | `trabajo/p5/arbol` (el /system del reloj) |
| `E` | `emulador` (esta carpeta) |
| `S` | `<carpeta temporal local>/emulador_calc` (temporal: se borra al reiniciar) |
| `AIR_SDK` | `~/Downloads/adt-bundle-mac-x86_64-20140702/sdk`, en `<usuario>@<mac-air>.local` |

## 1. Resumen

### Lo que puedes tener hoy

1. **La UI real, en vivo.** El espejo del reloj real ya funciona [V] (`imwatch/espejo/README.md`).
2. **Un emulador de Android 1.6 en la MacBook Air, sin descargar nada.**
   - La Air tiene SDK Tools 25.1.7 con `emulator64-arm`, el motor clásico [V] (`AIR_SDK/tools`).
   - Tiene `platforms/android-4` rev 3 con kernel, ramdisk y `system.img` [V].
   - Falta crear el AVD. Eso escribe en `~/.android` de la Air [OK].
   - El arranque no está probado [NV].
3. **Un `system.img` con el /system de tu reloj, hecho para ese emulador.**
   - Está en `S/receta_yaffs/system_reloj_emu.img` (62,046,336 B) [V].
   - Lleva un parche de 2 bytes en `libui.so`: pasa de 24 a 16 bpp [V, análisis estático].
   - Tiene un error: usa `test`, que no existe en el `sh` de Donut. Hay que regenerarlo (paso B1) [V].
4. **Una cadena para compilar apps API 4 en tu Mac, sin Gradle.** El APK de prueba sale bien formado [V]. No se ha probado en un dispositivo [NV].
5. **Los archivos.** El /system ya está extraído en `ARBOL` [V]. Con el camino B también puedes recorrerlo en vivo con `adb -s <emulador> shell`, sin tocar el reloj.

### Lo que no se puede

- No hay emulador oficial del i'm Watch: ni add-on, ni imagen de AVD, ni skin [V] (W1, W2, W5; búsquedas CDX en Wayback).
- El emulador de tu Mac (35.4.9) no arranca API 4 en ARM [V]. Respondió `PANIC: CPU Architecture 'arm' is not supported by the QEMU2 emulator` (prueba en `S/prueba_moderno`).
- Las versiones 36 y 37 tampoco: solo admiten arm64, x86 y x86_64 [V] (W7).
- Google retiró el motor clásico en el emulador 29.0.6. La última versión con él es la 28.0.25 [V] (W6, W24).
- VirtualBox 7.2.4 en el M2 no corre máquinas x86_64 [V] (W8).
- No se pueden recuperar: las imágenes ADB de desarrollador (v0.6.0, v2.1.1), el SDK para Windows de 2011-2012, el tarball GPL ni el firmware 2.2.2 [V] (CDX vacío; el host de CloudFront no resuelve).
- En ningún emulador funcionan: Bluetooth (Bluetopia), sensores del reloj, brillo, ID del equipo ni i'm Cloud [V, análisis estático].

### Recomendación

1. En la Air, arranca primero el camino A (Donut de serie). Así confirmas que el emulador funciona.
2. Después, el camino B: el /system del reloj. Es lo más parecido a la UI real.
3. Si B no arranca, usa el camino C: apps del reloj sobre Donut de serie.
4. Escribe tus apps con el camino D en el Mac. Pruébalas en B. Valida en el reloj con el espejo.
5. El emulador en el M2 vía Rosetta es opcional (sección 8). No está probado.

### Ruta corta, si apruebas

1. P0: salva el trabajo del scratch (M2).
2. B1 y B2: arregla el script y regenera la imagen (M2).
3. P2: crea los AVD `imwatch_stock` e `imwatch_reloj` (Air).
4. A2: arranca Donut de serie (Air). Si ves el escritorio de 1.6, el emulador funciona.
5. B3 y B5: copia la imagen a la Air y arranca con el /system del reloj.
6. Mira la pantalla en la Air, por Compartir Pantalla o por túnel (P3).

## 2. Caminos, por fidelidad y esfuerzo

| Orden | Camino | Fidelidad a la UI real | Esfuerzo | Máquina | Descargas | Estado |
|---|---|---|---|---|---|---|
| 0 | Espejo del reloj real (referencia) | Total: es el reloj | Ninguno | Mac M2 + reloj | Ninguna | Funciona [V] |
| 1 | B: /system del reloj en goldfish API 4 | Alta: launcher, framework y temas del reloj; sin BT, sensores ni nube | Medio | Imagen en el M2; emulador en la Air | Ninguna | Imagen hecha; hay que regenerarla; arranque [NV] |
| 2 | C: AVD Donut + 20 apps del reloj | Media: pantallas de las apps; marco, barra y teclas de 1.6 | Bajo | Air | Ninguna | [NV] |
| 3 | A: AVD "oficial" (Donut de serie) | Baja: Android 1.6 genérico | Bajo | Air | Ninguna | [NV] |
| 4 | D: compilar apps API 4 | No muestra UI: produce tus APK | Bajo | Mac M2 | Ninguna obligatoria | APK de prueba bien formado [V] |
| — | Variante: A, B o C en el M2 con Rosetta | La del camino elegido | Medio | Mac M2 | Ninguna si copias de la Air (≈388 MiB) | Sin probar [NV] |
| — | Variante C2: AVD moderno del M2 | Muy baja: framework de Android 16 | Bajo | Mac M2 | Ninguna | [S] |

## 3. Preparación común

### P0. Salva el trabajo del scratch [OK]

El scratch se borra al reiniciar el Mac. Ahí están los scripts y el `mkyaffs2image` ya compilado.

```sh
E=emulador
S=<carpeta temporal local>/emulador_calc
mkdir -p "$E/build"
cp -R "$S/scripts" "$S/mkyaffs2_build" "$E/"
cp -R "$S/build_chain/scripts" "$E/build/scripts"
cp -R "$S/build_chain/hola" "$E/build/hola"
```

- `scripts/` y `mkyaffs2_build/` deben quedar juntos. El script busca `../mkyaffs2_build/mkyaffs2image` [V] (`S/scripts/construir_system_img.sh`). También puedes fijar `MKYAFFS2IMAGE`.
- `mkyaffs2image` sale del código de Donut (W15). Está compilado para arm64: corre en el M2, no en la Air [V].
- La carpeta `imwatch/` tiene `.gitignore` con `*`: nada de esto entra en git [V].

### P1. Reglas de adb para no tocar el reloj

- Usa siempre `adb -s <serial>`. Nunca `adb` a secas.
- Seriales:
  - Emulador visto desde la Air: `emulator-5554`.
  - Emulador visto desde el Mac por túnel: `127.0.0.1:15555`.
  - Reloj: `10.0.0.168:5555`.
- No uses `ADBHOST` para el reloj. Con `ADBHOST`, el reloj aparece como `emulator-5554` y se confunde con un emulador [V] (el adb moderno aún lo admite: `client/transport_emulator.cpp` l.143).
- Antes de instalar, comprueba `adb -s <serial> shell getprop ro.hardware`.
  - El reloj dice `imwatch` [V] (`PERFIL/getprop.txt`). Si sale eso, para.
  - El emulador debe decir `goldfish` [S].
- Si el reloj está enchufado a la Air, desconéctalo mientras pruebas.

### P2. Crea los AVD en la Air [OK]

Hoy no existe `~/.android` en la Air [V]. Haz dos AVD:

- `imwatch_stock`, para los caminos A y C.
- `imwatch_reloj`, para el camino B.

Así no se mezclan sus datos.

```sh
# En la Air, por ssh o en su Terminal. Ejecútalo dos veces: N=imwatch_stock y N=imwatch_reloj.
N=imwatch_reloj
SDK="$HOME/Downloads/adt-bundle-mac-x86_64-20140702/sdk"
A="$HOME/.android/avd/$N.avd"
mkdir -p "$A"
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-4\n' "$A" > "$HOME/.android/avd/$N.ini"
cat > "$A/config.ini" <<'EOF'
avd.ini.encoding=UTF-8
abi.type=armeabi
hw.cpu.arch=arm
image.sysdir.1=platforms/android-4/images/
skin.name=240x239
skin.path=240x239
hw.lcd.width=240
hw.lcd.height=239
hw.lcd.density=120
hw.ramSize=128
vm.heapSize=24
hw.keyboard=no
hw.dPad=no
hw.trackBall=no
hw.camera.back=none
hw.camera.front=none
hw.gps=no
hw.audioInput=no
hw.accelerometer=no
hw.sdCard=yes
disk.dataPartition.size=256M
EOF
"$SDK/tools/mksdcard" 512M "$A/sdcard.img"
```

Por qué estos valores:

- Las claves `hw.*`, `vm.heapSize` y `disk.dataPartition.size` existen en las tools 25.1.7 [V] (`AIR_SDK/tools/lib/hardware-properties.ini`). `abi.type`, `image.sysdir.1` y `skin.*` son claves de AVD válidas [V].
- API 4, 240x239, 120 dpi, 128 MB de RAM, heap de 24 MB y SD de 4 GiB es la receta oficial [V] (W1; W2, diapositiva 11).
- `vm.heapSize=24` no hace efecto: Donut fija `-Xmx16m` [V] (`AndroidRuntime.cpp` de donut-release; strings de `ARBOL/lib/libandroid_runtime.so`).
- Densidad 120: el reloj tiene `ro.sf.lcd_density=120` [V] (`ARBOL/build.prop`, `PERFIL/getprop.txt`). La guía de 2012 decía 160 (W3). Usa 120.
- 240x239 y no 240x240 [V]:
  - Donut da orientación "cuadrada" (3) si ancho = alto, y horizontal (2) si ancho > alto (`WindowManagerService.java` de donut-release, l.3761-3767; copia en `S/verif_toolchain/donut_WMS.java`).
  - El reloj real reporta `orien=2` (`PERFIL/dumpsys_activity.txt`, l.22).
  - i'm SpA lo llama "bug with square displays" (W2, diapositiva 11).
  - Coste: falta una fila de píxeles frente al reloj.
- SD de 512M: basta para probar. La guía de 2013 pedía 4 GiB (W1).
- El `mksdcard` de las tools 25.1.7 es i386. Corre en la Air, no en el M2 [V].
- Alternativa [S]: `echo no | "$SDK/tools/android" create avd -n "$N" -t android-4 -s 240x239 -c 512M -f`. Luego añade densidad, RAM y datos al `config.ini`. Necesita Java; la Air tiene JDK 1.6, 1.7 y 1.8 [V].

### P3. Cómo ver el emulador desde el M2

El emulador abre su ventana en la pantalla de la Air. Opciones:

1. **Mirar la Air.** Lanza el emulador desde su Terminal. La Air tiene tu sesión gráfica abierta y no se duerme (`pmset sleep 0`) [V].
2. **Compartir Pantalla de la Air.** Lo activas tú en la Air: es un ajuste del sistema.
3. **Sin ventana, por túnel adb.** Lanza con `-no-window` y conecta desde el Mac:

```sh
# Terminal 1 (Mac): túnel a la Air
ssh -N -L 15555:127.0.0.1:5555 -L 15554:127.0.0.1:5554 <usuario>@<mac-air>.local
# Terminal 2 (Mac)
ADB=~/Library/Android/sdk/platform-tools/adb
"$ADB" connect 127.0.0.1:15555
"$ADB" -s 127.0.0.1:15555 shell getprop ro.hardware   # debe decir goldfish
```

- El túnel es viable: el SSH de la Air permite reenvío y la Air no tiene adb corriendo [V]. En vivo no se ha probado [NV].
- No uses el adb de la Air al mismo tiempo: competiría por la conexión con el emulador [S].
- La consola (puerto 15554) pide `auth` con un token guardado en la Air. No lo copies ni lo muestres.
- Para ver la pantalla por adb hay que adaptar el espejo [V] (W10):
  - goldfish usa RGB565 de 16 bpp, no RGB888.
  - Tiene dos páginas: `yres_virtual` = 2 × alto. Hay que leer la página visible.
  - El táctil y sus rangos se leen con `getevent -p` [S].
- DDMS (el Eclipse ADT de la Air) sí captura el emulador. El servicio `framebuffer:` del adbd de Donut asume 16 bpp [V] (`imwatch/espejo/README.md`).
- Si lanzas por SSH sin `-no-window`, la ventana Qt probablemente no se abra [S].

## 4. Referencia: espejo del reloj real

- **Qué es:** la pantalla real del reloj en el navegador, con toques y teclas. No es un emulador [V] (`imwatch/espejo/README.md`).
- **Fidelidad:** total. **Esfuerzo:** ninguno. **Descargas:** ninguna.
- **Máquina:** Mac M2 con el reloj por USB (RNDIS), IP 10.0.0.168.
- **Uso** [V] (README):
  - `adb connect 10.0.0.168:5555`.
  - `python3 -I imwatch/espejo/espejo.py` y abre http://127.0.0.1:8765. O la configuración `espejo-reloj`.
  - Tras reiniciar el reloj: `sudo ifconfig en18 inet 10.0.0.1 netmask 255.255.255.0 alias`.
- **Datos del reloj** [V] (README): mxsfb 240x240 RGB888, stride 720; táctil `/dev/input/event1` "foca", ABS 0..240; teclas en `/dev/input/event0` (HOME 102, BACK 158, END 107).
- **Para qué en este plan:**
  - Es la referencia. Compara cada pantalla del emulador con el reloj.
  - Las capturas van a `imwatch/espejo/capturas/`.
  - Es la validación final de tus apps **[RELOJ]**.
- **Riesgo:** todo pasa en el reloj de verdad.

## 5. Camino B: el /system del reloj en el emulador clásico (goldfish, API 4)

- **Fidelidad:** alta. Corren el framework, `framework-res`, el launcher bertha y las apps del reloj [NV hasta arrancar].
- **Esfuerzo:** medio.
- **Máquina:** la imagen se hace en el M2. El emulador corre en la Air. En el M2, solo con Rosetta (sección 8).
- **Descargas:** ninguna.
- **Estado:** imagen construida y comprobada [V] (`S/receta_yaffs/system_reloj_emu.img`).
  - 62,046,336 B = 29,378 páginas de 2112 B. Mismo formato yaffs2 que el `system.img` del SDK.
  - Al extraerla, sus 381 entradas coinciden con la copia de trabajo.
  - Hay que regenerarla por el error de `test` (B1).

### Por qué debería arrancar

- El BOOTCLASSPATH del reloj es el de Donut [V] (`PERFIL/rcfiles.txt`; W12).
- El ramdisk del SDK sirve tal cual. Los binarios que arranca existen en `ARBOL/bin` [V].
  - Faltan `playmp3`, `hcid`, `hfag`, `hsag`, `nexus`, `qemud` y `qemu-props`. Fallan una vez y el arranque sigue [V].
- El /system del reloj no tiene `.odex`. Se puede trasplantar [V].
- Las librerías del reloj ya traen las rutas del emulador: audio por `/dev/eac`, `qemu_check` y `/sys/class/power_supply` [V] (strings de `ARBOL/lib`).
- Los HAL `*.imwatch.so` no se cargan en goldfish. No hay que cambiarlos [V].
- Con `ro.kernel.qemu=1`, `system_server` usa un servicio Bluetooth nulo de emulador [V] (strings de `services.jar`).
- El `vold` del reloj entiende `emu_media_path`, el formato del `vold.conf` del emulador [V] (W13).
- La pantalla, resuelta en papel:
  - `libui.so` del reloj fuerza 24 bpp RGB888 [V] (desensamblado; `PERFIL/logcat_main.txt`, l.223-235).
  - goldfish solo acepta 16 bpp RGB565 [V] (W10, W11).
  - El script parchea 2 bytes de una copia: `0x1a160` `18 21`→`10 21` y `0x1a420` `03 21`→`04 21` [V estático; NV en ejecución].
  - md5 original `bc6fc124c1b6429da6b5c768de878c92`; parcheado `dbd7603c9bdf2aa01f0db66423a8b3db` [V].

### Pasos

**B1. Arregla el script (M2).**
El `sh` de Donut no tiene `test` ni `[` [V] (`sh/builtins.def` l.89 y `toolbox/Android.mk` de donut-release; tampoco están en `ARBOL/bin`).
En `E/scripts/construir_system_img.sh` (o en `S/scripts/` si no hiciste P0), cambia este bloque:

```sh
if test ! -e /imdata; then
    mount -o remount,rw rootfs /
    ln -s /sdcard /imdata
fi
```

por estas tres líneas:

```sh
mount -o remount,rw rootfs /
ln -s /sdcard /imdata
mount -o remount,ro rootfs /
```

- El rootfs se crea de cero en cada arranque. `/imdata` nunca existe antes [V].
- `ln -s` y `mount -o remount` existen en el toolbox de Donut [V] (`toolbox/ln.c` l.18; `toolbox/mount.c` l.52).
- `init.goldfish.sh` corre como root [V] (`init.goldfish.rc` no tiene `user`).

**B2. Regenera la imagen (M2).**

```sh
E=emulador
sh "$E/scripts/construir_system_img.sh" \
  trabajo/p5/arbol \
  "$E/system_reloj_emu.img" \
  "$E/trabajo_img"
tail -4 "$E/trabajo_img/system/etc/init.goldfish.sh"   # deben verse las 3 líneas nuevas
```

- Cuidado: el script borra (`rm -rf`) el tercer argumento y lo crea de nuevo. Usa una carpeta solo para esto.
- Qué hace [V] (lectura del script):
  - Copia `ARBOL`; no lo toca.
  - Parchea `libui.so`. Rechaza un archivo con otro md5.
  - Pone el `vold.conf` de goldfish con `/sdcard`.
  - Añade el enlace `/imdata` → `/sdcard`.
  - Añade `dalvik.vm.checkjni=false` a `build.prop`.
  - Quita `firstboot`. Con `SIN_FIRSTBOOT=0` lo conserva, y saldrá un aviso por el ID de equipo [V].
  - Llama a `mkyaffs2image -f`.

**B3. Copia la imagen a la Air [OK].**

```sh
ssh <usuario>@<mac-air>.local 'mkdir -p ~/imwatch_emu'
scp "$E/system_reloj_emu.img" <usuario>@<mac-air>.local:imwatch_emu/
```

**B4. Crea el AVD `imwatch_reloj`** (P2) [OK].

**B5. Arranca, en la Terminal de la Air.**

```sh
SDK="$HOME/Downloads/adt-bundle-mac-x86_64-20140702/sdk"
A="$HOME/.android/avd/imwatch_reloj.avd"
caffeinate -i "$SDK/tools/emulator" -avd imwatch_reloj \
  -system "$HOME/imwatch_emu/system_reloj_emu.img" \
  -skin 240x239 -partition-size 256 -sdcard "$A/sdcard.img" \
  -wipe-data -no-boot-anim -gpu off -show-kernel -logcat '*:W'
```

- Quita `-wipe-data` después del primer arranque bueno.
- Por SSH, añade `-no-window` [S].
- Según el código del lanzador r25, elige el motor clásico para ARM si no hay `kernel-ranchu` [S para 25.1.7]. Si no lo hace, añade `-engine classic` o usa `"$SDK/tools/emulator64-arm"` con los mismos argumentos.
- `-no-boot-anim` sí llega al sistema [V] (cmdline `android.bootanim=0` e `init.goldfish.sh`).
- `-scale` ya no funciona en r25 [V]. La ventana será pequeña.

**B6. Primer arranque.**

- Hará dexopt de 64 `classes.dex` (31.5 MiB) [V]. Tardará minutos [S].
- Saldrá el selector de inicio [S]. Elige `it.imwatch.launcher.bertha` y marca "usar por defecto".
- La otra opción será `it.kynetics.imwatch.watch/.WatchActivity` [V].
- Teclas probables [S]: Inicio = HOME, Esc = BACK, F4 = colgar, F7 = encendido, F2 = MENU.

**B7. Comprueba, en el emulador.**
Desde la Air (o desde el Mac con `-s 127.0.0.1:15555`):

```sh
ADB="$HOME/Downloads/adt-bundle-mac-x86_64-20140702/sdk/platform-tools/adb"
"$ADB" -s emulator-5554 shell getprop ro.hardware        # goldfish; si dice imwatch, para
"$ADB" -s emulator-5554 logcat -d | grep -E "EGLDisplaySurface|FATAL EXCEPTION|Displayed"
"$ADB" -s emulator-5554 shell ls -l /imdata              # debe apuntar a /sdcard
"$ADB" -s emulator-5554 shell dumpsys activity | grep orien
```

- Espera `bpp = 16` en `EGLDisplaySurface` [S]. Los offsets saldrán 0:8/8:8/16:8: es solo cosmético [V].
- Espera `orien=2`, como el reloj real [S].

**B8. Si algo falla.**

- Pantalla corrupta o negra: el parche quizá no basta [NV]. Prueba la `libui.so` del SDK (riesgo de ABI):
  1. [OK] Copia el `system.img` del SDK (63,408,576 B, red local):
     `scp <usuario>@<mac-air>.local:Downloads/adt-bundle-mac-x86_64-20140702/sdk/platforms/android-4/images/system.img "$E/sdk_api4.img"`
  2. Extrae: `python3 -I "$E/scripts/unyaffs2.py" extract "$E/sdk_api4.img" "$E/sdk_api4"`
  3. Busca su `libui.so` (`find "$E/sdk_api4" -name libui.so`) y cópiala sobre `"$E/trabajo_img/system/lib/libui.so"`.
  4. Reempaqueta: `"$E/mkyaffs2_build/mkyaffs2image" -f "$E/trabajo_img/system" "$E/system_reloj_libui_sdk.img"`. La ruta de entrada debe terminar en `system` [V].
- Franja negra o rotación rara: prueba 240x240 (`-skin 240x240` y `hw.lcd.height=240`) [S].
- Toques desplazados: el framework del reloj podría escalar para el táctil "foca" [NV].
- Diagnóstico: añade `-verbose`. Mira la salida de `-show-kernel` y `-logcat`.

**B9. Opcional: GSM, GPS, sensores y `-prop`.**

- Necesitan `qemud`, `qemu-props` y `sensors.goldfish.so`. El reloj no los trae [V] (W14: son módulos de depuración).
- Sácalos del `system.img` del SDK (B8, pasos 1 y 2). Que `sensors.goldfish.so` esté ahí es [S].
- Ponlos en una carpeta plana y pásala como cuarto argumento del script.

### Qué se rompe

- **Bluetooth:** `SS1BTPM` no arranca. `iws` reintenta cada 10 s y llena el log [V]. No hay llamadas, SMS, notificaciones ni tethering.
- **Brillo:** `lights.imwatch.so` no se carga [V].
- **ID del equipo** (`/sys/uid/device/id`): solo afecta a `firstboot` y a Ajustes > Info [V].
- **Nube:** i'm Cloud ya no existe (`www.imcloud.com` no resuelve) [V]. Weather, news, twitter, facebook, instagram, stockmarket, email y messages saldrán vacías [S].
- **Sin `qemud` ni `qemu-props`:** no hay GSM, GPS, sensores ni propiedades del emulador [V].
- **Batería:** `iws` cambia el inicio a `WatchActivity` con 15 % o menos [V] (dexdump de iws). Se puede probar con `power capacity` en la consola [S].
- Deberían funcionar [NV]: bertha, imtime, watch, alarmclock, calculator, appointments, gallery, images, music (archivos locales), volumes, settings y LatinIME.
- No funcionarán [NV]: phone.tardis, compass, sport, imarket, imagent y bluetooth.api.

### Riesgos

- El parche no basta si `libagl` o `libpixelflinger` también asumen 24 bpp [NV].
- Kernel goldfish 2.6.29 frente al 2.6.35 del reloj. El userland es el mismo Donut; riesgo bajo [NV].
- El dexopt necesita espacio en `/data`; por eso 256 MB [S].
- Probabilidad estimada de ver bertha: ~60 % al primer intento; 75-80 % tras uno o dos ajustes [NV].
- Nunca flashees esta imagen ni el `libui.so` parcheado al reloj. Podría quedarse sin pantalla [S].

## 6. Camino C: AVD de Donut de serie + apps del reloj

- **Fidelidad:** media. Ves las pantallas de 20 apps del reloj. El marco es Android 1.6 de serie: barra de estado, teclas y tema de AOSP.
- **Esfuerzo:** bajo.
- **Máquina:** Air (o M2 con Rosetta, sección 8).
- **Descargas:** ninguna.

### Base [V]

- 21 apps del reloj van firmadas con el certificado de desarrollador de i'm SpA, SHA-1 `1E:0C:BC:A8…` (`S/verif_goldfish/fps.txt`).
- No usan `sharedUserId`, `uses-library` ni librerías `.so`.
- Solo usan recursos públicos de Donut (W16). La excepción es `textAllCaps` (API 14), que es inofensiva.
- `it.imwatch.alarmclock` choca con el proveedor `com.android.alarmclock` del AlarmClock de serie. Fallaría con `INSTALL_FAILED_CONFLICTING_PROVIDER`. Queda fuera.
- No se pueden instalar: `iws`, `imagent`, `imarket`, `firstboot` y `bluetooth.api` (usan el UID de sistema), ni `sport` (pide la librería Bluetopia).

### Pasos

**C1.** Crea el AVD `imwatch_stock` (P2) [OK].

**C2.** Arráncalo como en A2. Añade `-no-window` si usas el túnel (P3).

**C3.** Instala las 20 apps desde el Mac, por túnel:

```sh
ADB=~/Library/Android/sdk/platform-tools/adb
DEV=127.0.0.1:15555
APP=trabajo/p5/arbol/app
if [ "$("$ADB" -s "$DEV" shell getprop ro.hardware | tr -d '\r')" = goldfish ]; then
  for p in it.imwatch.launcher.bertha it.imwatch.imtime it.imwatch.calculator \
           it.imwatch.compass it.imwatch.instagram it.imwatch.phone.tardis \
           it.kynetics.imwatch.appointments it.kynetics.imwatch.email \
           it.kynetics.imwatch.facebook it.kynetics.imwatch.gallery \
           it.kynetics.imwatch.images it.kynetics.imwatch.messages \
           it.kynetics.imwatch.music it.kynetics.imwatch.news \
           it.kynetics.imwatch.settings it.kynetics.imwatch.stockmarket \
           it.kynetics.imwatch.twitter it.kynetics.imwatch.volumes \
           it.kynetics.imwatch.watch it.kynetics.imwatch.weather; do
    "$ADB" -s "$DEV" install "$APP/$p.apk"
  done
else
  echo "Ese dispositivo no es el emulador: no instalo nada"
fi
```

- Con un adbd de 1.6, el adb moderno hace "Push Install": copia a `/data/local/tmp` y llama a `pm install` [V] (W20).

**C4.** Pulsa Inicio y elige bertha [S].

### Qué se rompe

- bertha, instalado en `/data/app`, no recibe el permiso `START_STOP_IWS` (signatureOrSystem) [V]. Sus llamadas a iws fallarán [S].
- No hay iws, imagent ni el `framework-res` del reloj [V].
- Barra de estado, teclas y tema son los de Android 1.6 de serie [V].
- Además, todo lo de "Qué se rompe" del camino B.

### Riesgos

- Probabilidad estimada de ver las pantallas: ~80 % [NV].

### Variante C2: el AVD moderno del M2 (fidelidad muy baja) [S]

- Ya tienes el AVD `Medium_Phone_API_36` (target android-36) [V] (`~/.android/avd/Medium_Phone_API_36.ini`).
- Android 15 y posteriores bloquean apps con targetSdk < 24. Hay que instalar con `--bypass-low-target-sdk-block` [V] (W22; AOSP `InstallPackageHelper`).
- Las apps del reloj no traen `.so`: deberían correr en arm64 [S].
- Se verán con el framework de Android 16 y en pantalla de teléfono. No se parece al reloj.
- Ejemplo, solo si el reloj no aparece como `emulator-5554` en tu adb:
  `~/Library/Android/sdk/platform-tools/adb -s emulator-5554 install --bypass-low-target-sdk-block trabajo/p5/arbol/app/it.imwatch.calculator.apk`

## 7. Camino A: el "SDK oficial" (Donut de serie, receta de i'm SpA)

- **¿Existe un emulador oficial?** No [V].
  - i'm SpA no publicó add-on, imagen de AVD ni skin (W1, W2, W5; CDX de sus dominios).
  - La "ADB system image" era firmware para el reloj real, no para emulador (W4).
  - La receta oficial era un AVD estándar de Android 1.6 (W1; W2, diapositiva 11).
- **Fidelidad:** baja. Android 1.6 genérico. La propia charla dice "No i'm Watch UI customizations" y "No i'm Watch APIs" [V] (W2).
- **Esfuerzo:** bajo.
- **Máquina:** Air (o M2 con Rosetta, sección 8).
- **Descargas:** ninguna. Las imágenes ya están en `AIR_SDK/platforms/android-4/images` [V]:
  - `kernel-qemu` 1,410,704 B; `ramdisk.img` 156,287 B; `system.img` 63,408,576 B; `userdata.img` 2,266,176 B.
- **Para qué sirve:** confirmar que el emulador clásico arranca en la Air; probar layouts a 240x239 y 120 dpi; base del camino C.

### Pasos

**A1.** Crea el AVD `imwatch_stock` (P2) [OK].

**A2.** Arranca, en la Terminal de la Air:

```sh
SDK="$HOME/Downloads/adt-bundle-mac-x86_64-20140702/sdk"
A="$HOME/.android/avd/imwatch_stock.avd"
caffeinate -i "$SDK/tools/emulator" -avd imwatch_stock -skin 240x239 \
  -sdcard "$A/sdcard.img" -partition-size 256 -gpu off -no-boot-anim -show-kernel
```

**A3.** Si no arranca: añade `-verbose`. Prueba `-engine classic` o `"$SDK/tools/emulator64-arm"` [S].

### Qué se rompe

- Nada del reloj está presente: ni launcher, ni temas, ni APIs propias [V].

### Riesgos

- Falta una fila de píxeles frente al reloj (240x239) [V].
- La Air es de 2011: Core i7-2677M, 4 GB, macOS 10.12.6 [V]. Si está apagada, no hay emulador.

## 8. Variante: A, B o C en el M2 con Rosetta

- **Estado:** sin probar con el binario real [NV].
- **Base** [V]:
  - Rosetta 2 está activo en el M2 (macOS 27.2.1): `arch -x86_64 /usr/bin/true` funciona y `oahd` corre.
  - Las 18 librerías de sistema que pide `emulator64-arm` cargan en x86_64, QTKit incluida (`S/scripts/dlopen_test.py`).
  - Código JIT x86_64 que se reescribe a sí mismo corre bajo Rosetta (`S/scripts/jit_test.py`). Es una prueba sintética.
- **Límite:** Apple dice que macOS 27 es la última versión con Rosetta general [V] (W9).
- **Descargas:** ninguna si copias de la Air. Planes B y C en la sección 11.

### Pasos [OK: copia ≈388 MiB de binarios de 2016 desde la Air]

```sh
mkdir -p ~/AndroidLegacy/sdk/platforms ~/AndroidLegacy/avd ~/AndroidLegacy/.android
rsync -a <usuario>@<mac-air>.local:Downloads/adt-bundle-mac-x86_64-20140702/sdk/tools ~/AndroidLegacy/sdk/
rsync -a <usuario>@<mac-air>.local:Downloads/adt-bundle-mac-x86_64-20140702/sdk/platforms/android-4 ~/AndroidLegacy/sdk/platforms/
export ANDROID_SDK_ROOT=~/AndroidLegacy/sdk ANDROID_AVD_HOME=~/AndroidLegacy/avd ANDROID_EMULATOR_HOME=~/AndroidLegacy/.android
```

- `tools` ocupa 286 MiB y `android-4` 102 MiB [V] (`du` en la Air).
- Las tools 25.1.7 leen esas tres variables [V] (strings). Así no tocas el SDK de Android Studio.
- Crea el AVD como en P2, cambiando `$HOME/.android/avd` por `$HOME/AndroidLegacy/avd`.
- Crea la SD con el `mksdcard` moderno; el viejo es i386 y no corre [V]:
  `~/Library/Android/sdk/emulator/mksdcard 512M ~/AndroidLegacy/avd/imwatch_reloj.avd/sdcard.img`
- Arranca (ejemplo del camino B):

```sh
~/AndroidLegacy/sdk/tools/emulator -avd imwatch_reloj \
  -system emulador/system_reloj_emu.img \
  -skin 240x239 -partition-size 256 \
  -sdcard ~/AndroidLegacy/avd/imwatch_reloj.avd/sdcard.img \
  -wipe-data -gpu off -no-audio -no-boot-anim -show-kernel
```

- No uses `~/Library/Android/sdk/emulator/emulator`: aborta por la arquitectura [V].

### Si la ventana Qt 5.5 falla

1. Prueba `-no-window` y mira por adb (`emulator-5554`) [S].
2. Plan B: el emulador 28.0.25, el último con motor clásico [V la versión]. Se descomprime en `~/AndroidLegacy/sdk/emulator` y se lanza `~/AndroidLegacy/sdk/emulator/emulator` con el mismo AVD [S].
3. Plan C: las tools r24.4.1, con interfaz SDL [S].

### Riesgos

- Doble traducción: ARM → x86_64 → arm64. Será lento [S].
- El emulador moderno también usa el puerto 5554. No corras los dos a la vez [S].
- `emulator64-arm` busca `libc++` en `/tmp/darwin-x86_64-clang-3.5/lib` [V]. Si alguien crea esa ruta, podría colar una librería. Riesgo bajo.

## 9. Camino D: compilar tus apps para API 4

- **Fidelidad:** no muestra UI por sí solo. Produce los APK que verás en B, C, A o el reloj.
- **Esfuerzo:** bajo.
- **Máquina:** Mac M2.
- **Descargas:** ninguna obligatoria.
- **Estado:** el APK de prueba sale bien formado [V] (`S/build_chain/out_final/app.apk`, 7,594 B):
  - dex 035, string pools UTF-16, firma v1 con SHA-1, minSdk y targetSdk 4.
  - No probado en un dispositivo [NV].

### Lo que ya tienes [V]

- build-tools 36.0.0 y 35.0.1, los dos con `aapt` v1 (universal). No los borres.
- `d8` 8.10.9-dev, `zipalign` y `apksigner` 0.9.
- JDK 17 de Homebrew (`openjdk@17`) y JBR 21 de Android Studio. Solo JDK 17 compila `-source 8` sin avisos.

### Por qué sin Gradle [V]

- AGP usa `aapt2` (W26). `aapt2` escribe string pools UTF-8 en los recursos (W17).
- Donut no entiende pools UTF-8 (W18).
- `aapt` v1 escribe UTF-16 cuando minSdk < 8 (W19).
- Por tanto, un APK de Gradle no cargaría sus recursos en el reloj [S, inferencia fuerte].

### Pasos

**D1.** Salva los scripts (P0) [OK].

**D2.** En `E/build/scripts/build_apk.sh`, añade `--utf16` a la llamada `aapt package` [V]. Así no dependes del minSdk del manifiesto. Opcional: `--max-res-version 4`.

**D3.** Crea tu llave (una vez):

```sh
/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home/bin/keytool -genkeypair \
  -keystore emulador/build/imwatch-dev.keystore \
  -alias imwatchdev -keyalg RSA -keysize 2048 -validity 10000
```

- keytool te pide la contraseña. No la guardes en archivos.
- `-sigalg SHA1withRSA` es opcional [S]. Dos apps instaladas en el reloj ya usan certificados sha256WithRSA [V] (`PERFIL/packages_xml.txt`).

**D4.** Compila contra android-35, con chequeos contra el framework real del reloj:

```sh
E=emulador
read -s KS_PASS; export KS_PASS
KS="$E/build/imwatch-dev.keystore" KS_ALIAS=imwatchdev \
FW_DIR=trabajo/p5/arbol/framework \
"$E/build/scripts/build_apk.sh" "$E/build/hola" ~/Library/Android/sdk/platforms/android-35/android.jar "$E/build/out_hola"
```

- Los chequeos comparan clases, métodos y campos con `core.jar`, `framework.jar` y `ext.jar` del reloj (6,651 clases) [V].
- También exigen que los recursos `0x01…` sean públicos en el `framework-res.apk` del reloj [V].

**D5.** Modo estricto [OK]. Copia el `android.jar` de API 4 de la Air (3,241,948 B, red local):

```sh
mkdir -p herramientas/api4
scp <usuario>@<mac-air>.local:Downloads/adt-bundle-mac-x86_64-20140702/sdk/platforms/android-4/android.jar \
  herramientas/api4/
```

- Pásalo como segundo argumento de `build_apk.sh`.
- Con este jar y `@Override`, javac detecta callbacks que no existen en 1.6 [V].
- `check_api_reloj.py` no los detecta: da un OK falso si sobrescribes `onBackPressed`, `onAttachedToWindow` u `onStartCommand` [V].

**D6.** Instala en el emulador:

```sh
DEV=127.0.0.1:15555 "$E/build/scripts/deploy_reloj.sh" "$E/build/out_hola/app.apk" mx.prueba.hola .HolaActivity
```

- Ojo: sin `DEV`, el script va al reloj (`10.0.0.168:5555`). Revisa siempre `DEV`.
- En el AVD moderno (C2) hace falta `--bypass-low-target-sdk-block`. El script no lo pone [V].

**D7. [RELOJ]** Instala en el reloj cuando tú decidas:

```sh
"$E/build/scripts/deploy_reloj.sh" "$E/build/out_hola/app.apk" mx.prueba.hola .HolaActivity
```

- Míralo en el espejo.
- La app aparece sola en el cajón de bertha si declara MAIN/LAUNCHER [V] (dexdump de bertha).

**D8.** Si `logcat` muestra errores `VFY` o `DexOpt`, cambia d8 por dx:

- Compila con `javac -source 7 -target 7` (JDK 17, sin lambdas).
- Convierte con `java -jar dx.jar --dex --output=classes.dex obj/` [V].
- El `dx` 1.11 de build-tools 23.0.3 (en la Air) no acepta `--min-sdk-version` [V].
- El `dx` de build-tools 30.0.3 sí la acepta (descarga, sección 11) [V].

### Reglas para apps del reloj

Pantalla [V] (`PERFIL/dumpsys_activity.txt`, l.22; `PERFIL/getprop.txt`):

- 240x240 px a 120 dpi = 320x320 dp, tamaño `small` (`layout=17`).
- Recursos en `drawable-ldpi` y `layout-small`.
- `layout-land` sí aplica: el reloj da `orien=2`.
- Tema `@android:style/Theme.Black.NoTitleBar.Fullscreen`, como las apps nativas.
- Usa `fill_parent`. `match_parent` no existe en API 4.
- Unidades dp y sp. Sin multitouch.

API, comprobada contra el framework del reloj [V]:

- No existen: `onBackPressed` (usa `onKeyDown` con `KEYCODE_BACK`), `onStartCommand` y `startForeground` (usa `onStart` y `setForeground`), `Editor.apply` (usa `commit`), `String.isEmpty`, `Base64`, `JsonReader`, `Fragment`, `ActionBar`, `ValueAnimator`, `Notification.Builder`, `View.setAlpha`, `Switch`, `NumberPicker`, `ArrayDeque`, `Arrays.copyOf`, `getExternalFilesDir`, `BluetoothAdapter`, `ContactsContract`, `AccountManager` y `MotionEvent.getPointerCount`.
- Sí existen: `AsyncTask`, `org.json`, `DefaultHttpClient`, `SensorManager`, `LocationManager`, `WebView`, `AppWidgetProvider`, `SoundPool`, `TextToSpeech`, `GestureOverlayView` y `Contacts`.

Memoria [V]:

- Heap de 16 MB (`-Xmx16m` fijo).
- El reloj tiene unos 2 MB de RAM libres (`imwatch/perfil_memoria`).
- Nada de AndroidX ni Kotlin. Si necesitas Fragments: support-v4 24.1.1 o anterior (W21).

Guía oficial de i'm Droid [V] (página "about-i-m-droid" de developer.imsmart.com, Wayback 2013):

- No funcionan: menús de opciones (usa OverlayMenu), IMEs salvo NumPad, vibración, grabación de audio ni voz.
- Evita enlaces clicables.
- Los sensores necesitan `imwatchsensorslibrary.jar`.

Cajón de bertha [V]:

- Oculta paquetes que empiezan por `com.android` o `it.kynetics.imwatch.iws`.
- Oculta apps que declaran `CATEGORY_HOME`.

Enlace con el teléfono:

- Bluetooth SPP con `imWatchBluetoothApi.jar` (licencia Apache-2.0) [V] (W28):
  - Permiso `it.imwatch.bluetooth.api.BIND_API_SERVICE`.
  - UUID `00001101-0000-1000-8000-00805F9B34FB`.
  - Requiere i'm Droid 2.2.0 o superior. Tu reloj tiene 2.2.2 [V] (`PERFIL/getprop.txt`).
- Solo en el reloj real: el emulador no tiene Bluetooth [V].
- El iPhone no soporta SPP [V] (página oficial "bluetooth-apis", Wayback 2013).
- En desarrollo, la app podría hablar por TCP con el Mac (10.0.0.1) por el cable USB. Necesita el permiso INTERNET [S].

Sincronización estilo i'm Cloud [V] (dex de `ARBOL/app/it.kynetics.imwatch.imagent.apk`; W2, diapositivas 18-21):

- Recibe la acción `it.imwatch.imcloud.UPDATE` con el extra `JSON_DATA`.
- Responde con `it.imwatch.imcloud.UPDATE_DONE` y el extra `SENDER_PROCESS` = tu paquete.
- SyncEmu (W27) usa `it.imwatch.JSON_DATA`. El firmware 2.2.2 no lee esa clave.
- i'm Cloud ya no existe. Los datos tendrán que venir por SPP o por la red USB [S].
- Para simularlo en el emulador [S: sintaxis de `am` en 1.6 y escape del JSON]:
  `adb -s <serial> shell am broadcast -a it.imwatch.imcloud.UPDATE -e JSON_DATA '<json>'`
- Quizá la app deba pedir `uses-permission` de `it.imwatch.imcloud.UPDATE` [S].

Depuración:

- El reloj tiene `ro.debuggable=1` y `ro.secure=0` [V] (`PERFIL/getprop.txt`).
- Se podría depurar por JDWP con `adb forward` y `jdb` [S].

### Qué se rompe

- Builds con Gradle o AGP: recursos ilegibles en 1.6 [V en código; S en el reloj].
- `install -r` sobre tus apps de 2014 falla sin su llave (`CN=Android Debug`, RSA 1024). Esa llave no está en la Air [V]. Desinstalarlas borra sus datos.

### Riesgos

- No está probado que el Dalvik de 1.6 acepte la salida de d8 [S]. Plan B: dx (D8).
- Los chequeos no ven constantes que javac copia al código, ni código protegido por `SDK_INT` [S].
- Un id público nuevo puede coincidir con un recurso privado de Donut. Ejemplo: `Theme.Holo` = `0x0103006b` = `Animation.InputMethodFancy` en el reloj [V]. El resultado es un estilo equivocado, sin error.
- `aapt` v1 está obsoleto (W26). Guarda una copia de build-tools 36.0.0.
- JDK 21, 24 y 25 avisan que `-source 8` es obsoleto [V]. Fija JDK 17.

## 10. Opciones descartadas o de respaldo

- **PC Windows:** no tiene SDK [V]. Habría que instalar ahí las tools r25.2.5 y la plataforma 1.6 para Windows (sección 11), con tu OK. El motor clásico correría como `emulator-arm.exe` de 32 bits [V]. Sin ventana y por SSH [S].
- **VirtualBox en el M2:** no corre máquinas x86_64 [V] (W8).
- **Emulador moderno (35, 36, 37):** no admite ARM de 32 bits [V] (W7).
- **Firmware oficial r2.2.1** (`.upd`): no hace falta; ya tienes el /system 2.2.2 [V].
- **Imágenes ADB de desarrollador, SDK de Windows 2011-2012, tarball GPL y firmware 2.2.2:** no están archivados [V].

## 11. Descargas y copias que debes aprobar

**Para los caminos A, B y C en la Air no hace falta ninguna descarga.**

### 11.1 Copias por red local, sin Internet [OK]

| Qué | Desde → hacia | Tamaño | Para qué |
|---|---|---|---|
| Scripts y `mkyaffs2image` | `S` → `E` | pequeño | P0: no perder el trabajo |
| `system_reloj_emu.img` | M2 → Air (`~/imwatch_emu`) | ≈62 MB | Camino B |
| Dos AVD | se crean en `~/.android` de la Air | — | Caminos A, B y C |
| `android.jar` API 4 | `AIR_SDK/platforms/android-4/` → `imwatch/herramientas/api4/` | 3,241,948 B | Camino D, modo estricto |
| `system.img` del SDK | `AIR_SDK/platforms/android-4/images/` → `E` | 63,408,576 B | Camino B: diagnóstico y piezas `qemud` |
| `tools` + `platforms/android-4` | Air → `~/AndroidLegacy` | ≈388 MiB (286 + 102) | Variante Rosetta |
| `android-support-v4.jar` (rev 23.2.1) | `AIR_SDK/extras/android/support/v4/` | 1,422,188 B | Camino D, solo si usas Fragments |

### 11.2 Descargas de Internet (todas opcionales)

Tamaños medidos con HEAD. SHA-1 de los catálogos de Google cuando existe (W23).

| Prioridad | Archivo | URL | Tamaño | Para qué |
|---|---|---|---|---|
| 1 | Emulador 28.0.25, macOS | https://dl.google.com/android/repository/emulator-darwin-5395263.zip | 236,700,922 B | Variante Rosetta, plan B si falla la ventana Qt 5.5. Versión verificada (W24); que traiga el motor clásico es [S]. |
| 2 | SDK Tools r24.4.1, macOS | https://dl.google.com/android/repository/tools_r24.4.1-macosx.zip | 102,711,295 B (SHA-1 90db74e1827846b0e946a26d22a4314f8cfa3701) | Variante Rosetta, plan C: interfaz SDL. Contenido [S]. |
| 3 | imWatchBluetoothApi.jar | https://raw.githubusercontent.com/imspa/imWatch-Bluetooth/master/imWatchBluetoothApi.jar | 31,577 B | Camino D: SPP reloj ↔ teléfono Android. Apache-2.0. |
| 4 | imwatchsensorslibrary.jar | https://raw.githubusercontent.com/imspa/LibSampleApp/master/libs/imwatchsensorslibrary.jar | 9,675 B | Camino D: acelerómetro y magnetómetro. La copia de Wayback mide 9,677 B (otra compilación). |
| 5 | NumPad (código, BSD-3) | https://github.com/imspa/NumPad | repo ≈450 KB (tamaño del repo, no de una descarga) | Camino D: entrada numérica; el reloj no tiene IME. |
| 6 | OverlayMenu (código, BSD-3) | https://github.com/imspa/OverlayMenu | repo ≈190 KB | Camino D: menús del reloj y `Theme.ImWatch`. |
| 7 | support-v4 24.1.1 (aar) | https://dl.google.com/android/maven2/com/android/support/support-v4/24.1.1/support-v4-24.1.1.aar | 1,312,813 B | Camino D: Fragments y ViewPager en 1.6. Depende de support-annotations 24.1.1 (tamaño no medido). Alternativa: el jar de 2013, https://raw.githubusercontent.com/imspa/LibSampleApp/master/libs/android-support-v4.jar (385,685 B). |
| 8 | Build-tools 30.0.3, macOS | https://dl.google.com/android/repository/f6d24b187cc6bd534c6c37604205171784ac5621.build-tools_r30.0.3-macosx.zip | 51,698,282 B (SHA-1 0807cd3f0dbc33c8be7f3d6faa263f6b14b502b7) | Camino D: `dx` con `--min-sdk-version=4`, solo si d8 falla en el reloj. |
| 9 | Manual de usuario 2013 (PDF) | https://web.archive.org/web/20130802171136/http://support.imsmart.com:80/files/support/User_Manual.pdf | 4,004,458 B | Referencia visual de i'm Droid. Que traiga capturas es [S]. |
| 10 | SDK Tools r25.2.5, macOS | https://dl.google.com/android/repository/tools_r25.2.5-macosx.zip | 200,529,982 B (SHA-1 d2168d963ac5b616e3d3ddaf21511d084baf3659) | Solo si no copias las tools de la Air. Son las últimas Tools con emulador [V] (W23, W25); el contenido es [S]. |
| 11 | Plataforma Android 1.6 r03, macOS | https://dl.google.com/android/repository/android-1.6_r03-macosx.zip | 62,418,496 B (SHA-1 bdafad44f5df9f127979bdb21a1fdd87ee3cd625) | Solo si pierdes la Air: `android.jar` e imágenes API 4. |
| 12 | SDK Tools r25.1.7, macOS | https://dl.google.com/android/repository/tools_r25.1.7-macosx.zip | 161,408,907 B (sin SHA-1 oficial) | Respaldo: la misma versión que la Air. |
| 13 | rtlhelper.jar | https://web.archive.org/web/20130329050132/http://developer.imdeveloper.it:80/libs/rtlhelper.jar | 9,381 B | Camino D: solo para texto árabe o RTL. |
| 14 | Manual de usuario 2012 (PDF) | https://web.archive.org/web/20121203192755id_/http://www.imwatch.it/assets/downloads/manuals/im_user_manual.pdf | 3,396,336 B | Manual de una versión anterior. |
| 15 | unyaffs 0.9.7 (código) | https://deb.debian.org/debian/pool/main/u/unyaffs/unyaffs_0.9.7.orig.tar.gz | 15,795 B | No hace falta: `unyaffs2.py` ya extrae. |
| 16 | SDK Tools r25.2.5, Windows | https://dl.google.com/android/repository/tools_r25.2.5-windows.zip | 306,785,944 B (SHA-1 a7f7ebeae1c8d8f62d3a8466e9c81baee7cc31ca) | Solo para la alternativa PC Windows. |
| 17 | Plataforma 1.6 r03, Windows | https://dl.google.com/android/repository/android-1.6_r03-windows.zip | 64,654,625 B (SHA-1 ce0b5e4ffaf12ca4fd07c2da71a8a1ab4a03dc22) | Solo para la alternativa PC Windows. |

### 11.3 No hace falta

- Firmware r2.2.1: https://web.archive.org/web/20140210021035id_/http://support.imwatch.it/downloads/updates/update_r2.2.1_release.upd (167,251,412 B). La misma URL sin `id_` da 404.
- Command-line tools (sdkmanager): https://dl.google.com/android/repository/commandlinetools-mac_arm64-17093898_latest.zip (148,818,148 B).

### 11.4 No usar

- https://github.com/ehlers/unyaffs: da 404.
- https://d25l0qqym3malo.cloudfront.net/media/download/firmware/update_r2.2.2_release.upd: el host no resuelve.
- https://web.archive.org/web/20230926020610id_/https://www.imsmart.com/files/support-sub/guide-manuals/user-guide.pdf: mide justo 1 MiB; probablemente truncado [S].
- SyncEmu tal cual: usa un extra que el firmware no lee.

## 12. Fuentes

### Web

- W1. Setup checklist oficial (2013): https://web.archive.org/web/20130611163326/http://developer.imsmart.com:80/develop/setup-checklist
- W2. Charla "Developing i'm Watch apps", Droidcon London 2013 (diapositivas 10, 11, 18-21 y 29): https://speakerdeck.com/rock3r/developing-im-watch-apps-droidcon-london-2013
- W3. Guía de imdeveloper.it (2012): https://web.archive.org/web/20120111034108/http://www.imdeveloper.it:80/how_to_install_dt.php
- W4. Página "ADB system image": https://web.archive.org/web/20130614074922/http://developer.imsmart.com:80/download/adb-system-image y https://web.archive.org/web/20140217225607/http://developer.imsmart.com:80/download/adb-system-image
- W5. Repos oficiales de i'm SpA: https://github.com/imspa
- W6. Notas del emulador de Android: https://developer.android.com/studio/releases/emulator
- W7. Lanzador del emulador moderno: https://android.googlesource.com/platform/external/qemu/+/refs/heads/emu-master-dev/android/emulator/main-emulator.cpp
- W8. VirtualBox 7.2: https://docs.oracle.com/en/virtualization/virtualbox/7.2/relnotes/relnotes-rn-features.html
- W9. Apple, fin de Rosetta: https://developer.apple.com/news/?id=w5ngl9k2
- W10. Framebuffer goldfish: https://android.googlesource.com/kernel/goldfish/+/refs/heads/android-goldfish-2.6.29/drivers/video/goldfishfb.c
- W11. EGLDisplaySurface.cpp (Donut): https://android.googlesource.com/platform/frameworks/base/+/refs/heads/donut-release/libs/ui/EGLDisplaySurface.cpp
- W12. init.rc (Donut): https://android.googlesource.com/platform/system/core/+/refs/heads/donut-release/rootdir/init.rc
- W13. vold.conf del SDK (Donut): https://android.googlesource.com/platform/development/+/refs/heads/donut-release/data/etc/vold.conf
- W14. development/emulator (Donut): https://android.googlesource.com/platform/development/+/refs/heads/donut-release/emulator/
- W15. mkyaffs2image.c (Donut): https://android.googlesource.com/platform/external/yaffs2/+/refs/heads/donut-release/yaffs2/utils/mkyaffs2image.c
- W16. public.xml (Donut): https://android.googlesource.com/platform/frameworks/base/+/refs/heads/donut-release/core/res/res/values/public.xml
- W17. aapt2, Link.cpp: https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/tools/aapt2/cmd/Link.cpp
- W18. ResourceTypes.h (Donut): https://android.googlesource.com/platform/frameworks/base/+/refs/heads/donut-release/include/utils/ResourceTypes.h
- W19. aapt, Bundle.h: https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/tools/aapt/Bundle.h
- W20. adb_install.cpp: https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/main/client/adb_install.cpp
- W21. Support Library, versiones: https://developer.android.com/topic/libraries/support-library/rev-archive
- W22. Android 15, cambios de comportamiento: https://developer.android.com/about/versions/15/behavior-changes-all
- W23. Catálogo del SDK: https://dl.google.com/android/repository/repository-11.xml
- W24. Catálogo archivado (28.0.25 = build 5395263): https://web.archive.org/web/20200619111615id_/https://dl.google.com/android/repository/repository2-1.xml
- W25. Notas de SDK Tools (25.3.0 quitó el emulador): https://developer.android.com/studio/releases/sdk-tools
- W26. Documentación de aapt2: https://developer.android.com/tools/aapt2
- W27. SyncEmu (tercero): https://github.com/arnodenhond/SyncEmu
- W28. imWatch-Bluetooth: https://github.com/imspa/imWatch-Bluetooth
- Sin URL exacta en los informes: las páginas "about-i-m-droid" y "bluetooth-apis" de developer.imsmart.com (capturas de Wayback de 2013), y el código AOSP de donut-release citado por ruta (`AndroidRuntime.cpp`, `WindowManagerService.java`, `sh/builtins.def`, `toolbox`).

### Locales

- `PERFIL/`: `getprop.txt`, `rcfiles.txt`, `dumpsys_activity.txt`, `logcat_main.txt`, `packages_xml.txt`.
- `ARBOL/`: `build.prop`, `app/`, `framework/`, `lib/libui.so`, `etc/init.goldfish.sh`.
- `espejo/README.md`.
- `S/`: `receta_yaffs/`, `scripts/`, `mkyaffs2_build/`, `build_chain/`, `verif_goldfish/fps.txt`, `verif_toolchain/donut_WMS.java`, `prueba_moderno/`.
- Air: `AIR_SDK/tools/source.properties` (25.1.7), `AIR_SDK/tools/lib/hardware-properties.ini`, `AIR_SDK/platforms/android-4/`.

## 13. Preguntas abiertas

1. ¿Apruebas P0? Sin él, un reinicio del Mac borra los scripts y la imagen.
2. ¿Apruebas escribir en la Air: dos AVD en `~/.android` y la imagen (≈62 MB) en `~/imwatch_emu`?
3. ¿Cómo quieres ver la pantalla: en la Air, con Compartir Pantalla (lo activas tú) o por túnel con el espejo adaptado a RGB565 (trabajo pendiente)?
4. ¿Probamos Rosetta en el M2? Copia ≈388 MiB de binarios de 2016 desde la Air. Rosetta se acaba con macOS 28.
5. ¿Tu teléfono es Android o iPhone? El enlace SPP del reloj no funciona con iPhone.
6. ¿Tienes la `debug.keystore` de 2014? Sin ella, actualizar tus apps de 2014 obliga a desinstalarlas, y se pierden sus datos.
7. ¿240x239 o 240x240? Se decide al arrancar B, comparando `orien` con el reloj (`orien=2`).
8. ¿Quieres que adapte el espejo para leer el emulador (RGB565, dos páginas)?
