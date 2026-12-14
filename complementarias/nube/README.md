# i'm Cloud falso

Servidor en la Mac que reemplaza a i'm Cloud (apagado desde ~2016). El agente del reloj
(`it.kynetics.imwatch.imagent`) le pide actualizaciones. La respuesta lleva el appData de cada app
nativa (clima, noticias, citas). Cada petición queda anotada y se ve en el panel "Peticiones de la nube"
del espejo.

Probado de punta a punta con el emulador el 2026-12-12. Con Facebook, Twitter e Instagram, las 7 apps
contestaron "Success" y no hubo crashes. Después esas 3 apps se quitaron del sistema del emulador (ver
abajo); con clima, noticias y citas la sincronización sigue limpia. El launcher mostró "20°C ☀ Monterrey" con datos reales de Open-Meteo, y News insertó titulares
de Google News re-servidos por la Mac. **Con el reloj real todavía no se ha probado.**

## Archivos

| Archivo | Qué es |
|---|---|
| `nube.py` | Servidor HTTPS (443) para imagent y HTTP (8080, solo 127.0.0.1) para los RSS. Escribe `registros/`. |
| `datos.py` | Arma el appData de cada fuente: `clima`, `noticias`, `citas`. |
| `transporte.py` | TLS compatible con el cliente del reloj (OpenSSL 0.9.8h, TLS 1.0, AES128-SHA) y filtro por IP de origen. |
| `config.json` | Qué app recibe qué fuente, las ubicaciones del clima, los feeds de noticias y las citas. Se valida al arrancar: `nube.py` no arranca con un modo, una app o una fuente que no estén permitidos. |
| `tls/` | Certificado autofirmado CN=www.imcloud.com (el cliente acepta cualquiera). La llave es `chmod 600`. |
| `registros/peticiones.jsonl` | Una línea JSON por petición: cabeceras, cuerpo (con el id y el password enmascarados), respuesta y acción por app. |
| `registros/nube_estado.json` | Latido cada 5 s. El espejo lo usa para mostrar "nube: activa". |

## Uso con el emulador

1. La imagen del emulador debe traer `10.0.2.2 www.imcloud.com` en `/system/etc/hosts`.
   `emulador/scripts/construir_system_img.sh` lo agrega por defecto (`NUBE_IP`). Con `XBIN_SDK` copia
   además `sqlite3` y `nc` del SDK 1.6.
2. El emulador necesita un `android_id`: sin él, imagent nunca contacta a la nube. La imagen no trae
   firstboot, que era quien lo escribía. Con la imagen que trae sqlite3:
   ```
   adb -s emulator-5554 shell sqlite3 /data/data/com.android.providers.settings/databases/settings.db \
     "insert into secure (name, value) values ('android_id', 'EMU000-000000001');"
   ```
   Se guarda en el userdata del AVD y sobrevive reinicios.
3. Arranca la nube:
   ```
   cd imwatch/complementarias/nube && python3 -I nube.py            # modo de config.json (success)
   python3 -I nube.py --modo general                                 # respuesta inerte, para probar
   ```
4. **Antes de disparar, verifica que el emulador resuelva a la Mac.** El dominio www.imcloud.com es de
   un tercero desde 2016. Si no resuelve a la Mac, el id y el password irían a ese tercero.
   ```
   adb -s emulator-5554 shell cat /system/etc/hosts      # debe estar 10.0.2.2 www.imcloud.com
   ```
5. Dispara la sincronización y mira el panel del espejo (`http://localhost:8766`):
   ```
   adb -s emulator-5554 shell am broadcast -a it.imwatch.imagent.IWS_WAKEUP
   adb -s emulator-5554 logcat -v time ImAgentService:V WEATHER:V NEWS:V *:S
   ```

## Qué resuelve solo y qué falta

| App | Fuente | Qué manda |
|---|---|---|
| weather + launcher | `clima` | Open-Meteo (sin llave), caché de 15 min. WMO → weatherId 0..12. Si Open-Meteo falla y no hay caché, **no lista la app**: un appData vacío borra la base de datos del clima. |
| news | `noticias` | URLs fijas `http://10.0.2.2:8080/feeds/news/N.xml`. La Mac baja el RSS (Google News MX) y lo re-sirve minificado: el parser del reloj acumula el texto entre etiquetas. |
| appointments | `citas` | Lista de `config.json` (vacía por ahora). JSON determinista: la app solo reprocesa si cambia. |
| facebook, twitter, instagram | — | **Quitadas** del sistema del emulador. No se listan: una app ausente con `installed: true` iría a la cola de descargas de imarket. |
| stockmarket, images, email | — | **Pendientes**: aparecen en "Qué falta resolver". Bolsa necesita una fuente de cotizaciones; imágenes, una carpeta de fotos (cambiar el álbum borra `/sdcard/images`); correo, credenciales IMAP reales. |

imarket no se configura: imagent le arma su appData, y `nube.py` se niega a listarlo. Con `version` 0
nunca pide descargas. Pero **todo SUCCESS hace bind a imarket con `{"apps":[]}`**: con su base vacía
(emulador) no pasa nada; con su base llena (reloj real) hace clearDb y borra sus archivos locales.

Todas las apps van con `notificationActive: false`: los datos se guardan sin notificación ni sonido.

## Reglas que no se deben romper

Salen del dex de imagent y de las apps:

- `error`: solo `SUCCESS` o `GENERAL`. Nunca `"apps": null`, porque produce NPE y reintento.
- `newPassword`: igual al password recibido, u omitido si no vino. Otro valor cambia o borra el password guardado.
- Solo listar paquetes **instalados**, con `installed: true` y `version: 0`.
  - `installed` false con el paquete presente → imagent lo desinstala.
  - No instalado con `installed` true → va a la cola de descargas de imarket.
- weather borra su base de datos **antes** de leer el appData:
  - nunca mandar un appData vacío ni con formato malo;
  - la casa va primero y su condición actual lleva la fecha menor;
  - las temperaturas van como `"20 °C"`, y menos de 4 bytes hace que el launcher se reinicie en bucle;
  - `location` lleva coma ("Ciudad, País").
- La respuesta es una sola línea (el cliente lee solo la primera) con `Connection: close`.

## Reloj real (sin probar)

**2026-12-14:** el hosts del reloj ya bloquea `www.imcloud.com` e `imcloud.com` (apuntan a 127.0.0.1), con el OK del usuario. Respaldo y cómo restaurar en `respaldo_hosts_2026-12-14/`. Para usar la nube falsa en el reloj habría que cambiar esa IP por la de la Mac.


Hace falta lo mismo que en el emulador, pero en el reloj, y eso requiere **escribir en el reloj**, cosa
que no se ha aprobado:

- que www.imcloud.com resuelva a la Mac (hosts del reloj o DNS de la red);
- `--permitir 10.0.0.168`;
- servir los feeds en una IP que el reloj alcance (hoy solo 127.0.0.1:8080) y cambiar `noticias.base_url`;
- el reloj ya tiene su android_id y password reales: el registro los enmascara.

A todo origen que no sea 127.0.0.1 `nube.py` le contesta `{"error":"GENERAL"}` (inerte) salvo que se
arranque con `--reloj-success`. **El primer contacto con el reloj debe ser GENERAL.** Un SUCCESS en el
reloj real borra datos de 2014:

- imarket: su fila y el apk descargado (suitch);
- citas: las 2 guardadas y sus alarmas (el JSON cambia);
- noticias: las ~30 filas de cada página (cambian las URLs).

Antes de pasar a SUCCESS, respalda en la Mac, con `adb pull`, `/data/data/it.kynetics.imwatch.imagent/shared_prefs/`
y las bases de imarket, appointments y news. También están en el respaldo completo (`respaldo_emmc/`, `particiones/` p6).

Facebook, Twitter e Instagram ya se quitaron también del reloj real (2026-12-12, aprobado): se borraron
sus APK de `/system/app`, sus `classes.dex` de `/data/dalvik-cache` y sus carpetas de `/data/data`. El
launcher y el resto de las apps siguen bien. Respaldo en `respaldo_apps_quitadas_2026-12-12/` (ver su LEEME).
