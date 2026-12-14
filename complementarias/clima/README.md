# Clima (`mx.consultware.clima`)

App propia para el i'm Watch (Android 1.6, API 4). Tiene dos partes:

1. **Pantalla de clima propia** ("Clima" en el menú de apps), pensada para 240x240:
   - **Ahora:** icono, temperatura grande con dígitos finos, condición, máxima, mínima, sensación térmica,
     humedad, viento con rumbo y probabilidad de lluvia de hoy.
   - **Por hora:** las próximas 12 horas, con curva de temperatura, iconos cada 3 h y barras de lluvia.
   - **7 días:** mínima y máxima con barras sobre una escala común, la temperatura actual marcada, y la
     probabilidad de lluvia cuando es de 20 % o más.
   - **Sol:** arco con la posición del sol, salida, puesta, horas de luz, índice UV con su color, viento
     máximo, y cuándo se actualizó.
   - Swipe lateral cambia de ciudad; swipe vertical cambia de página; mantener presionado actualiza.
   - Los iconos son vectoriales, con versión de noche, y el fondo cambia según el clima y si es de día o de
     noche.
   - Funciona sin conexión con la última descarga (`files/pronostico.json`).
2. **Alimentador de la app de clima original** (`it.kynetics.imwatch.weather`): con los mismos datos. Así la app original y el clima del
launcher ("16°C ☀ Monterrey") vuelven a mostrar datos actuales con su mismo diseño. No modifica ninguna app
original ni escribe en `/system`.

## Cómo funciona

- **Entrega.** Hace lo mismo que hacía imagent con la nube: bind a `.ImCloudWeatherService` (exportado y sin
  permiso) y transacción 1 del AIDL `it.kynetics.imwatch.imcloud.ImCloudService`, es decir
  `updateFromCloud(boolean, String appData)`. Escrita a mano en `Empuje.java`.
- **Datos.** `OpenMeteo.java` es un port de `complementarias/nube/datos.py` (`clima`, `validar_clima`).
  - La app original borra su base **antes** de leer el JSON: solo se entrega un JSON validado.
  - Si Open-Meteo falla, se conserva el dato anterior.
  - Después de cada entrega se comprueba en el provider original que la casa quedó con 4 filas y una
    sola condición actual.
- **Cuándo se actualiza.** Solo cuando el reloj tiene internet por el iPhone, cada 20 min como mucho:
  - `android.intent.action.SYNC_STATE_CHANGED` con `active=true`: arranca imagent. iws ya conectó el PAN y
    lo mantiene mientras imagent corre, unos 9 s o más. Pasa cada 15 min y en cada reconexión.
  - `it.imwatch.tethering.status_change` con `connected=true`: iws acaba de conectar el PAN. Llega antes del
    DHCP, por eso la descarga reintenta durante unos 20 s.
  - Botón "Actualizar" en la app (sin esperar).
  - Tras fallos seguidos espera 2, 4, 8… hasta 60 min.
  - Cada ciclo tiene un plazo de 45 s y el wakelock se suelta como mucho a los 60 s.
- **Mejoras frente a la nube original:**
  - el pronóstico son los 3 días siguientes, porque hoy ya sale arriba;
  - la llovizna sale como lluvia;
  - la tormenta con granizo sale como tormenta eléctrica;
  - el nombre del día se calcula con la zona horaria del reloj;
  - la hora viene del servidor, no del reloj.

## Aviso de lluvia y frío (versión 3)

Avisa de Monterrey (la casa) a la hora en que empieza la lluvia o en que la temperatura llega a 10° o
menos, redondeada como se ve en pantalla.

**Qué cuenta como lluvia:** el código WMO de llovizna, lluvia, nieve o tormenta, o 60 % o más de
probabilidad en esa hora.

**Al avisar:**
- enciende la pantalla y muestra `AvisoActivity`;
- suena `res/raw/gotita.wav` en el volumen de notificaciones: no suena en silencio y en modo vibración
  solo vibra;
- vibra dos veces;
- deja una notificación con una gota (`ic_aviso`) que abre la página Por hora.

La alerta se cierra con un toque o sola al minuto.

**Funciona sin red:** una alarma `RTC_WAKEUP` se programa con el pronóstico de 24 h guardado. Se vuelve
a programar después de cada descarga, al abrir la app, al encender el reloj, al cambiar la hora o la zona y
al actualizar la app.

**Reglas** (en `Avisos.calcular`, función pura con pruebas en la Mac):
- **Un aviso por episodio.** Se guarda hasta cuándo dura lo ya avisado. Lo que empiece antes de ese
  momento más 3 h es el mismo episodio: no avisa otra vez y alarga ese plazo. Así una lluvia o un frío
  largos no vuelven a avisar con cada descarga, aunque la ventana del pronóstico siempre empiece en la hora
  de la descarga.
- **Hora de la lluvia.** En Open-Meteo, la lluvia y su probabilidad marcadas a las HH son de la hora
  anterior: si están marcadas 15–17, el episodio va de 14:00 a 17:00. La temperatura sí es la de ese
  instante.
- **Silencio de 22:00 a 7:00**, en la hora local de la ciudad (`utc_offset`). Si el episodio sigue a las
  7:00, avisa a esa hora; si acaba antes, no avisa.
- **El texto de frío** dice la mínima que falta por venir ("Bajará a 4° a las 5:00"), o "Está a X°" si la
  mínima es la de ahora.

**Pruebas:**

```bash
adb -s emulator-5554 shell am start -n mx.consultware.clima/.ClimaActivity --ez aviso_prueba true
adb -s emulator-5554 shell am start -n mx.consultware.clima/.ClimaActivity --ez avisos true
```

- La primera muestra una alerta inventada: lluvia y frío. Se puede apagar cada tipo con
  `--ez prueba_lluvia false` o `--ez prueba_frio false`.
- La segunda vuelve a programar la alarma. Para probar sin esperar, mete en la caché lluvia en la hora
  actual.
- La lógica se prueba en la Mac con un `PruebaAvisos.java` compilado contra `android.jar`: 15 casos,
  incluidos los episodios largos con descargas cada hora.

**El sonido:** `herramientas/sonido.py` genera el WAV: dos gotas y un tintineo de 1 s, en 22050 Hz mono.

## Ciudades

Están en `Estado.CIUDADES`: Monterrey (casa, la del launcher), San Luis Potosí y Morelia, en °C.
- Se bajan todas en una sola petición, de unos 7 KB.
- Se ven con swipe en la pantalla propia y en la app original.
- Para agregar una ciudad basta con sumarla a la lista. Los nombres deben ser únicos.

## No usar junto con la nube falsa

Si `www.imcloud.com` apunta a la nube falsa (`complementarias/nube`) y esa nube sirve el clima, imagent y
esta app escriben a la vez en la misma base. Hay que usar una sola de las dos. En el reloj real imcloud
está bloqueado (`127.0.0.1`), así que no hay conflicto.

## Compilar e instalar

```bash
cd imwatch
E=$PWD/emulador P=$PWD/complementarias/clima
KS=$E/build/prueba-debug.keystore FW_DIR=$PWD/trabajo/p5/arbol/framework \
  bash $E/build/scripts/build_apk.sh $P $E/sdk25/platforms/android-4/android.jar $P/out
adb -s emulator-5554 install -r $P/out/app.apk
```

El icono se genera con `python3 -I herramientas/icono.py res`.

## Pruebas

**Emulador (2026-12-14):**
- El aviso `SYNC_STATE_CHANGED` probó la ruta completa: descarga, validación, entrega, revisión del provider
  y fin, en 1,4 s.
- La app original mostró "Monterrey, Mexico / TODAY / Sunny / 16°C" con pronóstico de martes a jueves.
- El launcher mostró "16°C ☀ Monterrey".
- Sin red, los reintentos y el registro del fallo también funcionaron.
- El emulador de este proyecto no trae `net.dns1`. Para probar: `adb -s emulator-5554 shell setprop net.dns1 10.0.2.3`.

**Reloj real (2026-12-14):** instalada con el OK del usuario.
- Con internet por el iPhone, un `SYNC_STATE_CHANGED` entregó el clima en 6,9 s.
- La primera consulta DNS por Bluetooth pasó de 5 s; el reintento la resolvió.
- La app original y el launcher muestran 16°C de Monterrey, con pronóstico de martes a jueves (`reloj_real_2026-12-14.png`).
- La base anterior, con datos de 2014, quedó respaldada en `respaldo_clima_2026-12-14/`.

**Pantalla propia, en el emulador (2026-12-14):** cada página tarda en pintarse entre 25 y 64 ms. Para
probar sin tocar la pantalla:

```bash
adb -s emulator-5554 shell am start -n mx.consultware.clima/.ClimaActivity --ei ciudad 1 --ei pagina 2
adb -s emulator-5554 shell am start -n mx.consultware.clima/.ClimaActivity --ez galeria true
```

El segundo comando muestra todos los iconos, de día y de noche.

**Revisión (2026-12-14):** dos rondas de revisión adversarial; todas las correcciones están aplicadas.
- La caché queda ligada a las coordenadas de cada ciudad. Si cambias la lista, al abrir se descarta y se
  vuelve a bajar.
- Si la caché es de ayer, "Ahora" no muestra la máxima, la mínima ni la lluvia de ayer.
- Si el reloj va atrasado (1970 tras reiniciar), el pronóstico no se marca como viejo.
- Abrir la app sin red no alarga la pausa de las actualizaciones automáticas. Probado en el emulador: sigue
  `fallos_seguidos=0` y aparece "Sin internet…".
- Una ciudad incompleta no tumba a las demás. A la casa nunca se le entrega un clima inventado.
- Si no se pudo guardar la caché, no cuenta como actualización.

**Reloj real, versión 2 (2026-12-14):** instalada con el OK del usuario.
- Al abrirla bajó las 3 ciudades y se las entregó a la app original en 6,8 s.
- Cada página tarda entre 22 y 123 ms en dibujarse; la primera, con la descarga en curso, tardó 266 ms.
- Capturas en `reloj_v2_2026-12-14.png`.
- Para capturar la pantalla del reloj, toma el búfer que indica `/sys/class/graphics/fb0/pan`, porque usa
  doble búfer de 240x480.

**Ver qué pasa:**

```bash
adb -s <reloj> logcat -v time -s ClimaDirecto:V WEATHER:V
```

## Archivos

| Archivo | Qué hace |
|---|---|
| `Receptor.java` | Recibe los avisos de red y decide si toca actualizar. |
| `ServicioClima.java` | Hace el ciclo: descarga, entrega y comprobación, con wakelock y plazo. |
| `OpenMeteo.java` | Pide los datos por HTTP, con DNS con plazo; arma y valida el appData. |
| `Empuje.java` | Hace el bind y la transacción con la app original, y revisa su provider. |
| `Estado.java` | Ciudades, intervalos, pausas tras fallos y último resultado. |
| `Datos.java` | Arma la petición de todas las ciudades, lee la respuesta y guarda la caché. |
| `Pantalla.java` | Dibuja las 4 páginas por ciudad en bitmaps y maneja swipe, animación y presión larga. |
| `Iconos.java` | Dibuja los iconos vectoriales, de día y de noche, y da los textos en español por código WMO. |
| `Digitos.java` | Dígitos de trazo fino, copiados de `complementarias/caratulas`. |
| `ClimaActivity.java` | Muestra la pantalla, revisa la caché cada segundo y actualiza al abrir si el dato es viejo. |
