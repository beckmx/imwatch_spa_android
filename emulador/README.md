# Emulador del i'm Watch en esta Mac

Corre el **sistema del reloj** (su `/system`: framework, launcher bertha y apps) en el emulador clásico de Android, en esta Mac con Apple Silicon.

## Arrancar

```bash
imwatch/emulador/correr_emulador.sh reloj              # sistema del reloj
imwatch/emulador/correr_emulador.sh serie              # Android 1.6 de serie, para comparar
imwatch/emulador/correr_emulador.sh reloj --limpio     # borra los datos del emulador (vuelve el selector de inicio)
imwatch/emulador/correr_emulador.sh reloj --sin-ventana
```

- Se abre una ventana nativa pequeña (240x239). Para verla al doble y con botones, usa el espejo: configuración `espejo-emulador` de `.claude/launch.json`, o `python3 -I imwatch/espejo/espejo.py --port 8766 --serial emulator-5554` y abre http://127.0.0.1:8766.
- Para detenerlo, cierra la ventana o mata el proceso `emulator64-arm`.
- Después de reiniciar el emulador, recarga la página del espejo.
- `correr_emulador.sh` carga `rosetta/senales.dylib`, un parche para las caídas `rosetta error: unexpectedly got a signal in sigtramp`. También desactiva App Nap, para que el emulador no se frene con la ventana oculta. Sin parche, el emulador se caía cada pocos minutos; con parche aguantó 35 min de pruebas sin caerse. `--sin-parche` arranca sin él. Detalles en `rosetta/README.md`. Si aun así se cae, vuelve a correrlo y guarda el informe de macOS.
- En adb aparece como `emulator-5554`. Usa siempre `adb -s emulator-5554 ...`: el reloj real es `10.0.0.168:5555`.
- Registro: `logs/imwatch_reloj.log` o `logs/imwatch_stock.log`. Para ver el logcat: `adb -s emulator-5554 logcat`.

## Cómo funciona

- **Motor:** el emulador moderno de Android Studio no arranca API 4. Se usa el motor clásico QEMU1 de las SDK Tools 25.1.7 (`sdk25/tools/emulator64-arm`, x86_64, ventana Qt 5.5), que en esta Mac corre con **Rosetta 2**. Se copió de la MacBook Air junto con `platforms/android-4`.
- **AVD:** `avd/imwatch_reloj` y `avd/imwatch_stock`: 240x239, 120 dpi, 128 MB de RAM (receta oficial de i'm SpA). Todo está en esta carpeta; no se toca `~/.android`.
- **Imagen del sistema:** `system_reloj_emu.img` (yaffs2). La genera `scripts/construir_system_img.sh` a partir de `imwatch/trabajo/p5/arbol` (la copia de `/system` del reloj):
  - parchea 2 bytes de `libui.so` para que la pantalla use RGB565 de 16 bpp (goldfish) en vez de RGB888;
  - pone el `vold.conf` de goldfish y enlaza `/imdata` → `/sdcard`;
  - añade `qemud`, `qemu-props` y `sensors.goldfish.so` del sistema del SDK (`piezas_sdk/`), y lanza `qemu-props` en segundo plano: con el emulador 25.1.7 se queda esperando y bloqueaba el resto de `init.goldfish.sh`;
  - cambia el `vold` del reloj por el del SDK: el del reloj solo monta la ruta fija de su eMMC (`.../mxs-mmc.1/.../mmcblk0p1`) y rechaza la SD del emulador con `No supported filesystems`;
  - pone en `build.prop` la zona horaria de la Mac (`persist.sys.timezone`; `ZONA=...` para otra);
  - quita el asistente de primer arranque (`firstboot`).
  - fija `10.0.2.2 www.imcloud.com` en `/system/etc/hosts` para el i'm Cloud falso de la Mac (`complementarias/nube/`). Otros nombres que usan las apps (NTP, Instagram, Google, Nasdaq) van a 127.0.0.1 y nunca salen a internet. `NUBE_IP=no` lo deja como en el reloj;
  - con `XBIN_SDK=…/sdk_api4_system/xbin` copia `sqlite3` y `nc` del SDK 1.6 a `/system/xbin` (depuración).
  - con `QUITAR_APPS="…apk …apk"` quita APK de `/system/app`. La imagen actual se construyó sin Facebook, Twitter ni Instagram (2026-12-12): el launcher las saca de la lista y la sincronización con la nube sigue limpia. Sus carpetas viejas en `/data/data` del AVD quedan huérfanas (Donut no las borra) y no estorban.
- **android_id:** sin firstboot nadie lo escribe, e imagent no contacta a la nube sin él. El AVD `imwatch_reloj` ya tiene `EMU000-000000001` en `settings.db` (tabla `secure`). Ver `complementarias/nube/README.md`.
- **Tarjeta SD:** `avd/imwatch_reloj.avd/sdcard_imdata.img` (3,3 GB) es una copia de la partición `/imdata` del reloj (p1: fotos, música y manuales reales) con una tabla de particiones delante: el `vold` del reloj solo monta FAT dentro de una partición (tipo 0x0b en LBA 2048, como en el eMMC). El emulador escribe en la copia, nunca en el original.
- **Hora:** la imagen trae la zona de la Mac en `build.prop`, y el script también pasa `-timezone`.

Para regenerar la imagen después de cambiar algo en el `/system`:

```bash
E=imwatch/emulador
QUITAR_APPS="it.kynetics.imwatch.facebook.apk it.kynetics.imwatch.twitter.apk it.imwatch.instagram.apk" \
  XBIN_SDK=$E/sdk_api4_system/xbin sh $E/scripts/construir_system_img.sh imwatch/trabajo/p5/arbol $E/system_reloj_emu.img.nuevo $E/trabajo_img $E/piezas_sdk
mv $E/system_reloj_emu.img.nuevo $E/system_reloj_emu.img   # con el emulador parado
```

(El tercer argumento se borra y se crea de nuevo en cada corrida.)

## Compilar apps para el reloj (API 4)

`build/scripts/build_apk.sh` compila sin Gradle con las build-tools 36 de Android Studio y el JDK 17 de Homebrew: aapt v1 (`--utf16`, lo único que lee 1.6), javac contra el `android.jar` de API 4, d8 `--min-api 4`, zipalign y firma v1.

```bash
E=imwatch/emulador
KS=$E/build/prueba-debug.keystore FW_DIR=imwatch/trabajo/p5/arbol/framework \
  bash $E/build/scripts/build_apk.sh $E/build/hola $E/sdk25/platforms/android-4/android.jar $E/build/out_hola
~/Library/Android/sdk/platform-tools/adb -s emulator-5554 install -r $E/build/out_hola/app.apk
```

- Con `FW_DIR`, el script comprueba que cada método y recurso que usa la app existe en el framework **del reloj**.
- `build/hola` es una app mínima de ejemplo (`mx.prueba.hola`).
- La llave `prueba-debug.keystore` es solo de prueba.

## Qué funciona y qué no

- Funciona: el arranque (~70 s el primero, por el dexopt; luego ~30-55 s), el launcher bertha, la carátula con la hora local, la SD con los archivos reales del reloj (se monta sola en `/sdcard` = `/imdata`), toques y las teclas Atrás e Inicio desde el espejo, instalar y abrir apps propias.
- No funciona: Bluetooth (no hay `SS1BTPM`; `iws` reintenta cada 10 s y llena el logcat), brillo, ID del equipo, i'm Cloud (ya no existe: clima, noticias y redes salen vacíos), sensores reales.
- Límite: Apple dice que macOS 27 es la última versión con Rosetta general.

Nunca instales esta imagen ni su `libui.so` parcheada en el reloj real.
