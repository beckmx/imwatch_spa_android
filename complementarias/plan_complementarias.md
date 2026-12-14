# Plan: el i'm Watch con tu iPhone (app propia, script en la Mac, ESP32)

Fecha: 2026-12-12.
Base: tres frentes de análisis (Bluetooth e iPhone, sincronización desde la Mac, ESP32), cada uno con verificación independiente.
Nada de este plan se ha ejecutado en el reloj. Ningún camino se probó en vivo: el reloj estuvo sin red casi todo el análisis.
El emulador en esta Mac está en `emulador/plan_emulador.md`; aquí no se trata.

> **Antes de nada.** Hacia las 15:54 el reloj se reinició mientras se leía `/sys/class/regulator` por adb. La Mac no creó la interfaz nueva porque la pantalla estaba bloqueada. Pasos: sección 3, paso 0. Riesgo: sección 5, R1.

Marcas:

- **[V]** verificado: código, logs o documentación.
- **[S]** supuesto con base, sin probar.
- **[NV]** no verificable hoy.
- **[OK]** necesita tu aprobación.

| Atajo | Ruta o comando |
|---|---|
| `ARBOL` | `trabajo/p5/arbol` (el /system del reloj) |
| `P1` | `trabajo/p1` (logs de jul–ago 2014) |
| `PERFIL` | `perfil_memoria/20261212_115320_base_reinicio` |
| `ADB` | `perl -e 'alarm 20; exec @ARGV' ~/Library/Android/sdk/platform-tools/adb -s 10.0.0.168:5555` |
| `S` | `(carpeta temporal local, no incluida)` (temporal: se borra al reiniciar) |

---

## 1. Respuestas directas

### (a) ¿Una app propia en el iPhone?

**Sí, pero no por Bluetooth directo entre la app y el reloj.**

Por qué no directo:

- El reloj solo tiene Bluetooth clásico 2.1+EDR, sin BLE [V]. Chip ST STLC2500 por UART; pila Bluetopia PM 4.0.1.1 con SPP, HFP, PBAP, PAN y MAP, sin GATT [V].
- iOS solo deja a una app usar Bluetooth clásico con accesorios MFi (External Accessory) [V]. El reloj no es MFi. SPP queda fuera [V].
- ANCS y AMS (notificaciones y música del iPhone) solo van por BLE [V]. El reloj no puede recibirlas solo.
- Core Bluetooth también habla GATT sobre Bluetooth clásico, pero el reloj no tiene GATT. Cambiar su pila por BlueZ cuesta semanas o meses y quita llamadas y SMS. No hay ningún caso público que funcione; en 2023 iOS rechazaba el canal GATT por BR/EDR en el sentido inverso (foro de Apple, hilo 728173). No lo recomiendo [V docs; S resultado].

Qué sí se puede:

1. **Sin app.** El iPhone habla con el reloj por perfiles estándar: llamadas (HFP), SMS (MAP) e internet (Compartir Internet, PAN). Así funcionaba con iPhone en 2013 [V docs oficiales]. Agenda (PBAP): probable [S]. Con iOS 26/27, sin probar [NV].
2. **Con Atajos o una app iOS.** El iPhone sube datos (texto de mensajes, correo, calendario) a un servidor tuyo. Una app pequeña en el reloj los baja por el Compartir Internet del iPhone [S]. Requiere un plan con Compartir Internet y una app en el reloj [OK].
3. **Notificaciones de cualquier app del iPhone:** solo con un puente BLE (ESP32, punto c). La vía nueva de Apple (AccessoryNotifications, iOS 26.5) también exige un accesorio BLE y, para usuarios finales, solo funciona en la UE [V].

### (b) ¿Un script en la Mac que sincronice?

**Sí. Es lo más barato (US$0, 1–2 días), pero solo con el reloj conectado por cable a la Mac.**

- Idea: la Mac se hace pasar por i'm Cloud, el servidor original, que ya no existe. El agente del reloj (imagent) hace un POST a `www.imcloud.com` y reparte la respuesta a las apps nativas [V código y logs de 2014].
- El TLS del reloj acepta cualquier certificado [V]. La Mac sirve TLS 1.0; probado en loopback [V].
- imagent envía aunque solo haya red USB [V código]. Se sospechó lo contrario y quedó refutado.
- Llega a la UI nativa [V formatos; S en vivo]:
  - clima en la esfera y en la app Weather (actual + 3 días);
  - citas con recordatorio;
  - avisos nativos en Facebook y Twitter, con el texto que quieras (se ven con esa marca);
  - titulares en News y Stock;
  - tarjetas PNG en la app Images;
  - correo, con un relé IMAPS en la Mac.
- No llega: llamadas, contactos, SMS nativos ni música [V].
- Del iPhone, la Mac pasa lo que ya recibe: calendario y recordatorios (EventKit), mensajes (`chat.db`) y avisos espejados (Duplicación del iPhone). Los dos últimos exigen Acceso total al disco. Que los avisos espejados queden guardados no está verificado [S].
- En el reloj hacen falta dos escrituras [OK]: resolver `www.imcloud.com` a 10.0.0.1 y un `am broadcast` por ciclo.
- Extra: un dex lanzado con `app_process`, sin instalar APK, puede crear avisos en la app Mensajes [S, OK].

### (c) ¿Un ESP32 por el jack?

**Sí, como base de escritorio.** Nada probado en hardware.

- El jack es USB y el reloj es un dispositivo de red USB (ECM) [V]. El ESP32 tiene que ser host USB y tener BLE: **ESP32-S3** [V]. El S2 no tiene Bluetooth. El ESP32 clásico, el C3 y el C6 no tienen host USB [V].
- Bloqueo: la librería USB host de Espressif elige mal la configuración de este reloj. Hace falta un parche de pocas líneas [V código].
- Con el parche: red IP entre el ESP32 (10.0.0.1) y el reloj (10.0.0.168) [S]. Por BLE, el ESP32 recibe del iPhone todas las notificaciones (ANCS) y la música (AMS), sin app iOS [V ejemplos oficiales de ESP-IDF].
- Falta un receptor en el reloj: cloud falso, inyector o app propia [OK].
- Carga: según el BSP, el reloj solo carga en serio cuando el host lo enumera (450 mA). El puerto host de la placa limita a 500 mA y puede saltar. Hay que medir [S].
- Coste: ~US$30 la ESP32-S3-USB-OTG, más ~US$10 un medidor USB.
- El reloj queda atado al cable. No es un dongle para llevar puesto.

**Variante inalámbrica.**

- El reloj no tiene Wi-Fi [V]. Solo queda Bluetooth clásico.
- Un **ESP32 clásico** (~US$11) hace de punto de red Bluetooth (PAN NAP), como hacía el teléfono. El reloj ya sabe conectarse así (PANU, con DHCP) [V logs de 2014]. Por BLE recibe ANCS/AMS del iPhone y se lo pasa al reloj por IP [S].
- ESP-IDF ya trae PAN NAP, pero solo en master y v6.2-beta [V]. Con NAPT puede dar internet al reloj por el Wi-Fi de casa, sin plan del operador [S].
- Más difícil: 1–3 semanas, probablemente más. iws conecta la red a demanda y a un solo "dispositivo preferido". Los ejemplos no sirven tal cual. Usar a la vez el iPhone (llamadas) y el ESP32 no está probado [S].

---

## 2. Tabla de caminos

### 2.1 Qué llega al reloj

| Camino | Llamadas | Mensajes | Notificaciones de apps | Clima | Calendario | Música | Datos para apps propias | Base |
|---|---|---|---|---|---|---|---|---|
| 1. Perfiles nativos del iPhone, sin app | Sí: número, contestar, colgar | SMS por MAP, condicionado; iMessage [NV] | No | No | No | No | Batería, señal y estado de llamada del iPhone (para una app propia) | [V] código y docs de 2013; [NV] con iOS 26/27 |
| 2. Compartir Internet + servidor + Atajos | Por el camino 1 | Texto vía Atajos, con retraso | No | Sí | Sí | No | Sí | [V] docs de iOS; [S] el resto |
| 3. Mac: i'm Cloud falso (cable) | No | Como aviso Facebook/Twitter, si la Mac tiene el texto [S] | Igual, si la Mac las lee [S] | Sí: esfera y app | Sí, con recordatorio | No (solo como texto) | Sí: JSON a apps, News, Images | [V] código y logs de 2014; [S] en vivo |
| 3b. Mac: inyector `app_process` | No | Aviso en la app Mensajes | Como "mensaje" | No | No | No | No | [V] código; [S] en vivo |
| 4. ESP32-S3 por el jack (base) | No | Sí, como notificación (ANCS) | Sí, todas (ANCS) | Si el ESP32 usa Wi-Fi | Avisos del Calendario (ANCS) | Metadatos y control (AMS), con app propia | Sí: IP 10.0.0.x | [V] fuentes y ejemplos; [S] en hardware |
| 5. ESP32 clásico por Bluetooth (PAN) | No; puede desplazar al iPhone [S] | Sí (ANCS) | Sí, todas (ANCS) | Con NAPT | Avisos (ANCS) | Metadatos y control (AMS), con app propia | Sí: IP por PAN; internet sin plan | [V] fuentes y ejemplos; [S] en hardware |

La música no tiene vista nativa en el reloj para datos remotos [V]. Mostrarla o controlarla exige una app propia.

### 2.2 Condiciones, esfuerzo, coste y requisitos

| Camino | Cable | Bluetooth | Wi-Fi | App iOS en primer plano | Esfuerzo | Coste | Requisitos |
|---|---|---|---|---|---|---|---|
| 1 | No | Clásico, con el iPhone | No | No hay app | Minutos | 0 | Emparejar (tú). En el reloj: "Calls" y "Messages" sí, "Tethering" no. En el iPhone: "Mostrar notificaciones". |
| 2 | No | PAN con el iPhone | No; usa datos móviles [S] | No, con Atajos | Días | Plan con Compartir Internet; VPS ~US$5/mes opcional [S] | App en el reloj [OK]. HTTP o TLS 1.0 sin SNI. Línea de hosts antes [OK]. |
| 3 | Sí, a la Mac | No | No | No | 1–2 días | 0 | Dos escrituras [OK]. Servidor python3 con TLS 1.0 y filtro por IP. LaunchDaemon o permiso de Red local. |
| 3b | Sí, a la Mac | No | No | No | 1–3 días | 0 | Subir un dex y ejecutarlo como root [OK]. |
| 4 | Sí, al ESP32 | BLE con el iPhone (~10 m) | Opcional | No | 3–6 días firmware + 2–4 días receptor | ~US$40 | Parche USB. ESP-IDF 5.5.3+ (AMS: master o v6.2). Receptor [OK]. |
| 5 | No | Clásico con el reloj; BLE con el iPhone (~10 m) | Opcional | No | 1–3 semanas o más | ~US$11 | ESP-IDF master/v6.2-beta o BTstack (no comercial). Emparejar (tú). Receptor [OK]. |

### 2.3 Descartados

- **App iOS por SPP / External Accessory: no factible** [V]. Exige licencia MFi y chip de autenticación. El reloj no los tiene. Bluetopia trae una API iAP1, no iAP2.
- **App iOS por GATT sobre BR/EDR, con BlueZ en el reloj: no recomendado.** Semanas o meses. Pierde llamadas, SMS y PAN. Escribe en /system. El kernel no tiene SCO ni ERTM. iOS solo conecta a BR/EDR con la app en primer plano. No hay ningún caso público [V docs; S resultado].
- **ESP32-P4:** sin radio propia (BLE por un C6 aparte) y placa EOL. No aporta frente al S3.
- **Otros chips:** el ESP32-H4 (USB OTG + BLE) está en muestras y `iot_usbh_ecm` no lo soporta. El ESP32-S31 lo junta todo y ya hay placas baratas, pero su SDK es joven.

---

## 3. Recomendación y orden de prototipos

**Resumen.** Empieza por lo gratis: prueba los perfiles nativos con el iPhone (minutos) y monta el cloud falso en la Mac (1–2 días). Para las notificaciones del iPhone hace falta un ESP32. Decide antes si el reloj vivirá en el escritorio (ESP32-S3 por cable) o en la muñeca (ESP32 clásico por Bluetooth). Descarta la app iOS por Bluetooth directo.

### Paso 0. Recuperar el enlace con el reloj

1. Desbloquea la Mac. Con la pantalla bloqueada, macOS ignora la interfaz USB nueva del reloj [V log del sistema].
2. Busca la interfaz con `ifconfig -l`. Si no aparece, reconectar el cable es decisión tuya.
3. Vuelve a poner el alias (tú, con sudo): `sudo ifconfig <if> inet 10.0.0.1 netmask 255.255.255.0 alias`.
4. `~/Library/Android/sdk/platform-tools/adb connect 10.0.0.168:5555`.
5. Antes de cualquier otro reinicio, solo lectura: `ADB shell cat /proc/last_kmsg > ~/Documents/EAGLE/projects/imwatch/complementarias/last_kmsg.txt`. Dice qué falló. Solo se conserva durante un arranque.
6. No vuelvas a leer `/sys/class/regulator`.

### Paso 1. Perfiles nativos con el iPhone (minutos, US$0)

Cambia el emparejamiento del reloj. Lo haces tú, desde los menús.

1. En el reloj: Bluetooth encendido y visible. Perfiles: "Calls" y "Messages" sí; "Tethering" no. Si "Tethering" queda activo sin hotspot, iws apaga el Bluetooth a los 240 s [V logs de 2014].
2. En el iPhone: Ajustes > Bluetooth > `imwatch-XXXXX`. Confirma el código en los dos aparatos.
3. En la ficha del reloj en el iPhone: activa "Mostrar notificaciones" y la sincronización de contactos, si aparecen [S].
4. Prueba: una llamada entrante, un SMS y un iMessage.
5. Lectura, con el reloj por cable: `ADB shell logcat -d > logcat_iphone.txt`. Busca `MapHelper`, `HfpHelper`, `PbaHelper` y `Turning BT OFF`.

Si llegan llamadas y SMS, el camino 1 ya cubre eso sin código.

### Paso 2. i'm Cloud falso en la Mac (1–2 días, US$0)

**Estado 2026-12-12:** los puntos 2 a 4 están hechos y probados contra el emulador. Código y uso en `complementarias/nube/` (ver su README).
- Las 7 apps contestaron `Success` y no hubo crashes.
- El launcher mostró el clima real (Open-Meteo) y News insertó titulares re-servidos por la Mac.
- Cada petición se ve en el panel "Peticiones de la nube" del espejo.
- Siguen pendientes Bolsa, Imágenes y Correo.
- Facebook, Twitter e Instagram se quitaron del sistema del emulador sin efectos visibles: el usuario no las quiere en el reloj. El 2026-12-12 se quitaron también del reloj real (APK de p5, dex y datos de p6), con respaldo en `respaldo_apps_quitadas_2026-12-12/`; los originales completos siguen en `particiones/` y `respaldo_emmc/`.
- `nube.py` contesta GENERAL a todo origen que no sea 127.0.0.1 salvo con `--reloj-success`: el primer contacto con el reloj real debe ser inerte.
- Con el reloj real falta todo lo que requiere escribir en él (puntos 5 y 6).

1. Solo lectura, con el reloj conectado: `ADB shell 'getprop | grep net.; cat /system/etc/hosts'`.
2. Prototipo en la Mac, sin tocar el reloj: un servidor python3 (biblioteca estándar) que solo sirva el clima.
   - TLS: mínimo y máximo TLSv1; cifrados `AES128-SHA:AES256-SHA:DES-CBC3-SHA:@SECLEVEL=0`; certificado RSA-2048 autofirmado [V en loopback].
   - HTTP/1.1: contesta `100 Continue` (el cliente lo espera 2 s) y no exijas Content-Type (llega duplicado) [V].
   - Escucha en `0.0.0.0:443` y rechaza todo origen distinto de 10.0.0.168. Sin root no puede atarse a `10.0.0.1:443` [V].
   - Clima: Open-Meteo con lat/lon fija, sin clave y para uso no comercial [V].
   - Prueba local: `openssl s_client -tls1 -cipher 'AES128-SHA:@SECLEVEL=0' -connect 127.0.0.1:443`.
   - Mejor probarlo antes contra el emulador, que corre el /system del reloj [S]. Eso lo decide la sesión del emulador.
3. Reglas de la respuesta. Si no se cumplen, imagent instala, desinstala o deja su contraseña en null [V código]:
   - una sola línea JSON con `"error":"SUCCESS"`;
   - `newPassword` igual al `password` recibido en el POST;
   - solo paquetes instalados en el reloj, cada uno con `installed:true`, `version:0`, sin `apk`, `subscriptionExpired:false` y un `appData` válido;
   - nunca `installed:false`.
4. Reglas del clima. Si no se cumplen, el launcher cae en bucle hasta corregir la BD [V código]:
   - `location` con coma: "Ciudad, País";
   - una ubicación con `isHomeLocation:true`;
   - 4 condiciones por ubicación: la actual y 3 días, con el mismo formato que los datos de 2014 en `P1`;
   - `weatherId` entero 0–12. 13 y 14 son iconos duplicados: en 2014 llegó 13 dos veces; la nube falsa no los usa;
   - temperaturas como texto `"NN °C"` en UTF-8.
5. Con aprobación [OK], una escritura para el nombre. Recomiendo hosts: es persistente, no necesita DNS en la Mac y bloquea el `imcloud.com` real.
   - Copia: `ADB pull /system/etc/hosts hosts.orig`.
   - Escritura: `ADB shell "echo '10.0.0.1 www.imcloud.com' >> /system/etc/hosts"`. /system ya está montado rw [V].
   - Reversión: `ADB push hosts.orig /system/etc/hosts`. Hoy solo contiene `127.0.0.1 localhost` [V].
   - Alternativa volátil: `ADB shell setprop net.dns1 10.0.0.1`, más un DNS en la Mac (UDP 53, con root o permiso de Red local). Cambia todo el DNS del reloj hasta reiniciar.
6. Con aprobación [OK], un ciclo: `ADB shell am broadcast -a it.imwatch.imagent.IWS_WAKEUP`.
   - Verifica con `ADB shell logcat -d -s ImAgentService`. Busca `Action [UPDATE] App [...]: Success.`.
   - Mira la esfera con el espejo (`imwatch/espejo`).
7. No uses `am broadcast` de `ANY_DATA_STATE`. Sobra y puede tocar el DNS [V].
8. Después: un servicio en la Mac que detecte el cable y repita cada 15–30 min.
   - Un LaunchDaemon de root queda exento del permiso de Red local y puede atarse a 10.0.0.1 [V doc].
   - Instalarlo es un cambio en la Mac [OK].
   - Facebook y Twitter descartan avisos repetidos: cada aviso debe ser único. Para vaciar la lista, envía un `errorCode` distinto de `SUCCESS` y de `GENERAL_ERROR` [V código].

### Paso 3. ESP32, según uso

Decide primero: ¿escritorio o muñeca? Las dos placas cuestan ~US$41; con el medidor, ~US$51.

**3A. Muñeca: prueba de PAN (horas, ~US$11).** Decide si hay solución inalámbrica.

1. Compra un ESP32-DevKitC-VE (ESP32-WROVER-E, 8 MB de PSRAM) [OK].
2. Sin la línea de hosts del paso 2, no le des internet al reloj: al conectar el PAN, iws lanza imagent, que llamaría al `imcloud.com` real [V logs de 2014].
3. Flashea `examples/bluetooth/bluedroid/classic_bt/bt_pan_nap` de ESP-IDF master.
   - Tal cual, el ejemplo aborta si no conecta a un Wi-Fi [V]. Para esta prueba, comenta `wifi_uplink_init()` en `main.c`: así no hay salida a internet [S]. Si prefieres dejar el Wi-Fi, pon antes la línea de hosts.
   - Comandos: `idf.py set-target esp32`, `idf.py menuconfig`, `idf.py -p <puerto> flash monitor`.
4. Empareja el reloj con el ESP32 desde el menú del reloj (tú).
   - El reloj usa SSP con comparación numérica [V]. El ejemplo solo atiende esa confirmación, así que debería encajar [S].
5. En el log del ESP32: ¿el reloj conecta como PANU y recibe una IP 192.168.100.x?
6. Si conecta: añadir ANCS en modo dual BR/EDR + BLE (sin ejemplo que lo haga) y un receptor en el reloj (3C).

**3B. Escritorio: base USB (días, ~US$40).**

1. Compra [OK]: ESP32-S3-USB-OTG (~US$30) y un medidor USB (~US$10). Fuente de 5 V y 1 A o más.
   - En esa placa el puerto host solo toma 5 V del conector USB_DEV (USB-A macho), con GPIO12 y GPIO17 en alto. GPIO21 avisa de sobrecorriente [V guía].
   - Alternativa sin limitador: ESP32-S3-DevKitC-1 con un USB-A hembra cableado a GPIO19 (D−), GPIO20 (D+) y 5 V directos [S].
2. Primer firmware, sin escribir en el reloj:
   - enumerar el reloj (VID:PID `0525:a4a2`) y volcar los descriptores de configuración de los índices 0 y 1;
   - confirmar que negocia full speed y que el índice 1 es ECM con valor 1 (el índice 0 es RNDIS con valor 2) [V gadget];
   - parche: copiar el componente `usb` (esp-usb 1.6.1) al proyecto y, para este VID:PID, pedir el índice 1 con valor 1, o recorrer los índices comparando `bConfigurationValue`, como hace TinyUSB;
   - `iot_usbh_ecm` con IP estática 10.0.0.1/24, sin DHCP (el reloj no usa DHCP en usb0) [V];
   - `ping 10.0.0.168`.
3. Mide la corriente: el reloj debería cargar solo después de que el ESP32 lo enumere [S].
4. Añade `ble_ancs` (NimBLE) y empareja desde Ajustes > Bluetooth del iPhone, sin app. Luego `ble_ams` (master o v6.2).
5. Receptor en el reloj (3C).

**3C. Receptor en el reloj, común a 3A y 3B.** Cualquiera es una escritura [OK].

- Cloud falso del paso 2: avisos en Facebook/Twitter y tarjetas en Images. El mbedTLS de ESP-IDF 5/6 ya no trae TLS 1.0 [S], así que el ESP32 no puede servirlo directo: que reenvíe al servidor de la Mac o la PC.
- Inyector (camino 3b): avisos en Mensajes. Desde el ESP32, vía adb por TCP y con lista blanca de comandos.
- App propia (API 4) con un socket TCP: lo más flexible (música, control). La cadena de compilación ya existe (`emulador/build/scripts/build_apk.sh`); la app de prueba `hola` corre en el emulador. Necesita el permiso INTERNET (kernel con PARANOID_NETWORK) [V].

### Paso 4 (opcional). iPhone fuera de casa, sin ESP32

- Solo si tu plan incluye Compartir Internet. Mira si aparece Ajustes > Compartir Internet.
- Antes, la línea de hosts del paso 2 [OK].
- En el iPhone: automatizaciones de Atajos con los disparadores Mensaje o Correo. Corren sin pedir confirmación [V guía de Atajos]. Suben el texto a un servidor accesible por HTTP o TLS 1.0 sin SNI.
- En el reloj: una app propia [OK], o el cloud falso con hosts apuntando a ese servidor [S].
- Desactiva "Tethering" cuando no haya hotspot (riesgo R7).

### No hacer

- App iOS por SPP o por GATT/BlueZ (2.3).
- `ANY_DATA_STATE` (paso 2.7).
- Leer `/sys/class/regulator`.
- Dar internet al reloj antes de fijar `www.imcloud.com`.
- adb automático sin lista blanca.

---

## 4. Lo que exige tu aprobación

### 4.1 Escrituras y cambios en el reloj

| Acción | Para qué | Reversión |
|---|---|---|
| Añadir `10.0.0.1 www.imcloud.com` a `/system/etc/hosts` (p5, persistente) | Cloud falso; bloquea el `imcloud.com` real | Restaurar `hosts.orig` |
| O bien `setprop net.dns1 10.0.0.1` (volátil) | Lo mismo, sin tocar /system | Reiniciar el reloj |
| `am broadcast -a it.imwatch.imagent.IWS_WAKEUP` en cada ciclo | Dispara imagent, que escribe en las BD de las apps (~3,9 MB de VM transitoria) | — |
| Respuestas del cloud falso | Escritura indirecta: mal armadas, instalan, desinstalan o cambian la contraseña | Reglas del paso 2.3 |
| `adb push` de un dex a `/data/local/tmp` y `app_process` como root | Inyector de avisos en Mensajes | Borrar el archivo |
| Instalar una app propia | Receptor de los caminos 2, 4 y 5 | `pm uninstall` |
| Emparejar con el iPhone o el ESP32, y cambiar "Calls", "Messages" y "Tethering" (lo haces tú) | Caminos 1 y 5 | Desemparejar; cambia el "dispositivo preferido" |
| Fijar hosts o apagar imagent antes de dar internet al reloj | Seguridad (R2) | — |
| Apagar betalogger (opcional) | Que lo sincronizado no quede en `/imdata/logcat` | Volver a activarlo |
| Activar la hora automática (opcional) | imagent ajusta la hora por NTP (`pool.ntp.org`); además habría que resolver ese nombre y servir NTP desde la Mac [S] | Desactivarla |
| Comandos adb desde el ESP32 | Receptor | Solo con lista blanca |
| Reconectar el cable o reiniciar el reloj tras el incidente | Paso 0 | — |
| GATT/BlueZ: parar SS1BTPM y escribir en /system | — | No recomendado |

### 4.2 Cambios en la Mac y en el iPhone

- Mac: instalar un LaunchDaemon de root, o dar permiso de Red local a un LaunchAgent.
- Mac: el firewall deja pasar solo a python3 firmado; no hay que tocarlo, pero hay que filtrar por IP [S: no se llegó a abrir el puerto].
- Mac: Acceso total al disco para leer avisos del iPhone o `chat.db`. Es una decisión de privacidad.
- Mac: permiso de Calendarios y Recordatorios para EventKit. Sin permiso: una URL ICS.
- Mac: alias 10.0.0.1 con sudo tras cada reinicio del reloj (ya lo haces).
- iPhone: "Mostrar notificaciones" del reloj (camino 1); Compartir Internet y "Permitir a otros conectarse" (camino 2); permitir notificaciones al ESP32 al emparejarlo (caminos 4 y 5).

### 4.3 Compras

Precios aproximados de búsqueda web, dic-2026, no verificados uno a uno. No se compró nada.

| Pieza | Para | Precio aprox. |
|---|---|---|
| ESP32-DevKitC-VE (ESP32-WROVER-E, 8 MB PSRAM) | Camino 5 | ~US$11 (DigiKey NL: 9,35 €) |
| ESP32-S3-USB-OTG | Camino 4 | ~US$30 (LCSC: US$30,51; DigiKey FI: 29,75 €) |
| O bien ESP32-S3-DevKitC-1-N16R8 + conector USB-A hembra | Camino 4, sin limitador | ~US$15–18 + US$1–3 [S] |
| Medidor USB en línea (USB-A) | Medir la carga | ~US$10 |
| Fuente de 5 V y 1 A o más | Alimentar la base | Probablemente ya tienes una [S] |
| Más adelante: ESP32-S31 (Waveshare S31-Zero; WeAct S31 Core; ESP-Mosaico) | Un solo chip para 4 y 5 | US$9–13; US$11,25; US$59 en preventa. SDK joven |
| No recomendada: ESP32-P4-Function-EV-Board | — | US$57,50; EOL |
| Opcional: Apple Developer Program | App iOS más de 7 días, APNs, entitlements de accesorios | US$99/año |
| Opcional: plan con Compartir Internet | Camino 2 | Según operador; puede tener costo extra |
| Opcional: VPS o túnel que acepte HTTP o TLS 1.0 sin SNI | Camino 2 | ~US$5/mes [S] |

### 4.4 Descargas

No se descargó nada.

| Nombre | URL | Tamaño |
|---|---|---|
| ESP-IDF (v6.1.1 estable; master o release/v6.2 para PAN y AMS) | https://github.com/espressif/esp-idf | No medido; del orden de GB con herramientas [S] |
| Componentes `espressif/usb` 1.6.1, `iot_usbh_ecm` 0.4.0, `iot_usbh_cdc` 3.1.x, `iot_eth` | https://components.espressif.com | No medido |
| BTstack (alternativa; solo uso no comercial) | https://github.com/bluekitchen/btstack | No medido |
| Accessory Design Guidelines (PDF, opcional) | https://developer.apple.com/accessories/Accessory-Design-Guidelines.pdf | 31,9 MB (cabecera HTTP) |
| Xcode 26.5 o posterior (solo AccessoryNotifications) | Mac App Store | Varios GB |
| mediaremote-adapter (opcional; revisar el código antes) | https://github.com/ungive/mediaremote-adapter | No comprobado |

Para los caminos 1, 2 y 3 no hace falta descargar nada. Ya están en la Mac [V]: python3 3.14.5 con OpenSSL 3.0.20, build-tools 35/36 con `d8`, JDK 17 y 24, y Xcode con el SDK de iOS 26.2.

---

## 5. Dudas abiertas y riesgos

### 5.1 Riesgos

- **R1. Lecturas que reinician el reloj.** Leer `/sys/class/regulator` lo reinició hacia las 15:54:28 [V: volvió con otra MAC]. Causa probable: un oops del kernel; con `panic_on_oops=1` acaba en pánico y reinicio a los 5 s [S]. Todo adb automático (Mac o ESP32) necesita lista blanca.
- **R2. imagent es una puerta abierta.** Corre como system, instala y desinstala apps, acepta cualquier certificado y llama a `www.imcloud.com`. Ese dominio lo registró un tercero el 2016-09-27; hoy no resuelve [V]. Fija el nombre en hosts, o apaga imagent, antes de dar internet al reloj.
- **R3. Respuesta mal armada.** Puede instalar, desinstalar o dejar la contraseña del dispositivo en null (paso 2.3).
- **R4. Clima mal formado.** Tumba el launcher en bucle hasta corregir la BD (paso 2.4).
- **R5. Privacidad.** Lo sincronizado queda en claro en `/imdata/logcat` (betalogger) y en las BD. Las credenciales de Email viajan en appData y quedan en el reloj, aunque no en el log.
- **R6. Puertos de la Mac.** El firewall deja pasar a python3 firmado sin avisar [S]: filtra por 10.0.0.168. Un LaunchAgent necesita permiso de Red local para conectar con el reloj o responder DNS; un LaunchDaemon de root no.
- **R7. iws apaga el Bluetooth** si un perfil activado no conecta en 240 s, aunque HFP esté conectado (76 veces en 2014). Solo lo vuelve a encender al encender la pantalla [V].
- **R8. MAP poco fiable.** Con el Android de 2014: 3.438 intentos, 61 conexiones, 1.883 timeouts y 2 SMS leídos [V]. Apple describe MAP solo para coches.
- **R9. PAN a demanda.** En 2014 iws conectaba cada 15 min y cortaba sin tráfico. Hoy la alarma de imagent está en 0 (desactivada) [V perfil]. Un envío por PAN solo llega con el enlace arriba.
- **R10. Un solo dispositivo preferido.** iws conecta todos los perfiles a uno. ESP32 por PAN e iPhone por HFP/MAP a la vez: sin probar [S].
- **R11. Carga con el ESP32.** El BSP limita a ~100 mA hasta que el host enumera y luego a 450 mA. El driver del reloj está modificado: hay que medir. El limitador de 500 mA de la S3-USB-OTG puede saltar.
- **R12. TLS viejo.** El reloj solo habla TLS 1.0, sin SNI ni CA actuales [V]. Túneles y CDN que exigen SNI o TLS 1.2 no sirven.
- **R13. Hotspot.** Gasta batería y datos. El iPhone podría perder el Wi-Fi con el reloj conectado [S]. El corte a los 90 s sin tráfico está documentado para Wi-Fi; para Bluetooth es [S].
- **R14. Memoria.** Tras reiniciar hay ~27 MB libres (~78 MB recuperables) [V]. Cada `am` arranca una VM (~3,9 MB, lento). Un ciclo del cloud falso: ~14–18 MB transitorios [S].
- **R15. ESP-IDF joven.** El PAN de Bluedroid y AMS solo están en master/v6.2-beta. `bt_pan_nap` aborta sin Wi-Fi, libera la memoria de BLE y no gestiona PIN. El ejemplo de BTstack rechaza el PIN heredado. Tres radios a la vez: sin documentar.

### 5.2 Dudas abiertas

- Estado del reloj tras el reinicio y causa exacta (`/proc/last_kmsg`).
- ¿iOS 26/27 lista el reloj y muestra "Mostrar notificaciones" para un dispositivo que no es un coche?
- ¿Llegan los iMessage por MAP? En iOS 6 sí, según un post de 2013 [NV].
- ¿La pila de 2013 (SSP P-192) empareja y reconecta con un iPhone actual?
- ¿Qué suites TLS ofrece de verdad el reloj? Se esperan AES128-SHA, AES256-SHA o DES-CBC3-SHA.
- Valor de `msg_type` para MessagesService. Las claves sí se conocen: `msg_type`, `datetime`, `sender_name`, `sender` y `text`.
- ¿EventKit funciona desde launchd (TCC)? Alternativa: una URL ICS.
- ¿Los avisos del iPhone espejados en la Mac quedan en la BD de usernoted?
- ¿El reloj negocia full speed con el ESP32-S3? ¿Cuál es la corriente real de carga?
- ¿iws acepta un NAP que no es un teléfono? ¿Cómo elige el dispositivo preferido? ¿Puede el NAP iniciar la conexión?
- ¿ANCS pide fuera de la UE un permiso extra al emparejar?
- ¿AccessoryNotifications sirve con una app personal instalada desde Xcode fuera de la UE? ¿Con qué cuenta? Variante [S]: BLE solo para el alta y luego avisos por red a un servidor propio.
- ¿Xcode 26.2 instala en un iPhone con iOS 27.x? La cuenta gratuita no permite APNs ni entitlements de accesorios [S].
- Sin comparar [S]: la Pi Zero como host USB (Linux elige ECM sin parche) más un adaptador BLE.
- Sin verificar [S]: iPhone con USB-C y adaptador Ethernet, por cable hacia el reloj.
- Tus decisiones: ¿escritorio o muñeca? ¿Qué escrituras apruebas?

---

## 6. Fuentes

### Locales

- `ARBOL`: `lib/firmware/STLC2500_R5_03_*`, `bin/SS1BTPM`, `lib/libbtpmj.so`, `lib/libssl.so`, `framework/com.stonestreetone.bluetopiapm.jar`, `framework/core.jar`, `framework/am.jar`, `framework/services.jar`, `app/it.kynetics.imwatch.iws.apk`, `app/it.kynetics.imwatch.imagent.apk`, `etc/hosts`, `etc/dhcpcd/set_netdns.sh`.
- `P1`: `logcat` a `logcat.4` (unas 426.000 líneas); `manuals/i'm Watch Quick Guide.pdf` (2013-03-11).
- `PERFIL`: `kconfig.txt`, `dmesg.txt`, `getprop.txt`, `rcfiles.txt`, `df_mount.txt`, `logcat_main.txt`, `system_ls.txt`, `extras.txt`, `ps.txt`.
- p6 (DATA), leída con imgkit: `/data/BTPMCFG.btc`, `/data/BTPMDEV.btd`, preferencias y BD de weather y news.
- `perfil_memoria/linea_base.md` (memoria tras reiniciar).
- `emulador/plan_emulador.md` y `emulador/build/scripts/build_apk.sh` (cadena API 4).
- Temporales en `S`: `bt-iphone`, `bt-iphone_verif`, `sync-mac` (incluye `scripts/tls10_server.py`), `sync-mac_verif`, `esp32` (código fuente leído).

### Apple e iOS

- External Accessory: https://developer.apple.com/documentation/externalaccessory ; QA1657 (2012-10-23).
- Perfiles Bluetooth del iPhone: https://support.apple.com/HT204387
- Compartir Internet: https://support.apple.com/HT204023 ; guía "Troubleshoot Personal Hotspot connections" (2025-10-22).
- Core Bluetooth: https://developer.apple.com/documentation/corebluetooth ; WWDC19, sesión 901.
- Especificaciones ANCS (2014-10-20) y AMS (2014-09-17).
- Foro de desarrolladores, hilo 728173 (PSM 0x1f, 2023).
- AccessoryNotifications, AccessoryTransportExtension y AccessorySetupKit (developer.apple.com/documentation).
- TN3179 (privacidad de red local); TN3152: https://developer.apple.com/documentation/technotes/tn3152-migrating-to-the-latest-calendar-access-levels
- Avisos del iPhone en la Mac: https://support.apple.com/120684
- Guía de Atajos de iOS 27 (automatizaciones personales).
- discussions.apple.com, hilos 254903772 y 254852928 ("Show Notifications").
- imsg-formats (docs.rs): el MAP del iPhone solo reporta SMS_GSM.
- WeatherKit: https://developer.apple.com/weatherkit/get-started/ ; Apple Developer Program: https://developer.apple.com/programs/

### i'm Watch (Wayback Machine)

- developer.imsmart.com/develop/about-i-m-watch (2013): "Radios: Bluetooth 2.1 EDR".
- developer.imsmart.com/libraries/bluetooth-apis (2013-09-07): el iPhone no soporta SPP.
- support.imsmart.com, FAQ: capturas 20131110031145, 20130907073855, 20130907074111, 20150617020048 y 20150617021718.

### Mac

- Open-Meteo: https://open-meteo.com/en/terms ; https://open-meteo.com/en/docs
- `chat.db`: https://jachimo.github.io/research/imessage-chatdb-reference
- BD de usernoted: 9to5mac, 2024-07-14.
- https://github.com/ungive/mediaremote-adapter

### ESP32, USB y kernel

- esp-iot-solution (`components/usb/iot_usbh_ecm`, `iot_usbh_rndis`): https://github.com/espressif/esp-iot-solution
- esp-usb (`host/usb/src/enum.c`): https://github.com/espressif/esp-usb
- ESP-IDF (`examples/bluetooth`: `ble_ancs`, `ble_ams`, `bt_pan_nap`; `esp_pan_api.h`): https://github.com/espressif/esp-idf
- Coexistencia: https://docs.espressif.com/projects/esp-idf/en/latest/esp32/api-guides/coexist.html
- Guías de las placas ESP32-S3-USB-OTG y ESP32-P4-Function-EV-Board (docs.espressif.com).
- ESP32-S31: https://www.espressif.com/en/news/ESP32_S31_Release ; waveshare.com (S31-Zero); cnx-software, 2026-12-07 (WeAct S31 Core).
- BTstack: https://github.com/bluekitchen/btstack
- TinyUSB (`src/host/usbh.c`): https://github.com/hathach/tinyusb
- ESP32-ANCS-Notifications (Arduino, GPL-3.0): https://github.com/Smartphone-Companions/ESP32-ANCS-Notifications
- Linux v2.6.35: `drivers/usb/gadget/ether.c`, `composite.c`, `f_ecm.c`, `f_rndis.c`.
- BSP de Freescale (`drivers/power/mxs/linux.c`, `plat-mxs/usb_common.c`): https://github.com/genesi/linux-legacy
- adb de Donut: android.googlesource.com/platform/system/core, rama donut-release.
