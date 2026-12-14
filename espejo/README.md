# Espejo del i'm Watch

Muestra en el navegador la pantalla del reloj **real** (perfil `reloj`) o del **emulador** (perfil `emulador`) y le manda toques y teclas. Con el perfil `reloj`, todo lo que hagas pasa en el reloj.

## Uso

Requisitos: el reloj conectado por el cable y `adb connect 10.0.0.168:5555` funcionando. Si reiniciaste el reloj, primero vuelve a poner la IP del Mac:

```bash
sudo ifconfig en18 inet 10.0.0.1 netmask 255.255.255.0 alias
```

Para arrancar el espejo:

```bash
python3 -I imwatch/espejo/espejo.py            # luego abre http://127.0.0.1:8765
python3 -I imwatch/espejo/espejo.py --fps 3    # menos carga para el reloj
```

En Claude Code también arranca con la configuración `espejo-reloj` de `.claude/launch.json`.

- Clic: toque.
- Mantener más de 0,6 s: pulsación larga.
- Arrastrar: deslizar.
- Botones: Atrás, Inicio, Pantalla on/off (KEY_END), Captura y Pausar.
- Las capturas se guardan en `imwatch/espejo/capturas/`.

## Cómo funciona

- **Pantalla:** lee `/dev/graphics/fb0` por el servicio `sync` de adb.
  - Formato: mxsfb, 240x240 visibles, RGB888, stride 720. Cada lectura son 172.800 bytes y tarda ~0,13 s.
  - Solo lee mientras alguien mira y como máximo `--fps` veces por segundo.
  - Solo manda un cuadro nuevo si la pantalla cambió.
  - El servicio `framebuffer:` del adbd de Donut no sirve aquí, porque supone 16 bpp.
- **Toques:** `sendevent` en `/dev/input/event1`, el táctil "foca".
  - Usa ABS_X y ABS_Y (0..240), ABS_PRESSURE (0..1) y BTN_TOUCH (330).
- **Teclas:** `sendevent` en `/dev/input/event0`, el dispositivo "Power button".
  - Códigos: KEY_HOME 102, KEY_BACK 158, KEY_END 107.
  - No usa `input keyevent`, porque en Donut cada llamada arranca una VM Dalvik.
- **Comunicación:** habla con el servidor adb local (127.0.0.1:5037) y solo usa la biblioteca estándar de Python.
- **Seguridad:** escucha solo en 127.0.0.1. Las acciones (POST) piden un token que va dentro de la página, así que otras webs no pueden mandar toques al reloj.

## Perfil emulador

Muestra el emulador clásico que corre en esta Mac con el sistema del reloj (ver `imwatch/emulador/correr_emulador.sh`).

```bash
imwatch/emulador/correr_emulador.sh reloj                                    # arranca el emulador
python3 -I imwatch/espejo/espejo.py --port 8766 --serial emulator-5554       # luego abre http://127.0.0.1:8766
```

En Claude Code también arranca con la configuración `espejo-emulador` de `.claude/launch.json`. Con un serial `emulator-NNNN` el perfil se elige solo (`--perfil auto`).

- **Pantalla:** `/dev/graphics/fb0` de goldfish: RGB565, 240x239, stride 480, dos páginas (`virtual_size` 240,478). La página visible sale de `/sys/class/graphics/fb0/pan`. Se convierte a RGB888 con una tabla.
- **Toques y teclas:** `/dev/input/event0` ("qwerty2"): ABS_X 0..239, ABS_Y 0..238 y BTN_TOUCH, sin presión. Teclas HOME 102, BACK 158, END 107 y MENU 229 (botón Menú).
- Las capturas se guardan como `capturas/emulador_*.png`.
- Si reinicias el emulador, recarga la página: la que ya estaba abierta se queda con el último cuadro.

## Panel "Peticiones de la nube"

A la derecha de la pantalla (debajo, si la ventana es angosta) el espejo muestra lo que el reloj o el emulador le pidieron a la nube falsa (`imwatch/complementarias/nube/nube.py`) y lo que ella contestó. Sale en los dos perfiles.

- **De dónde lee:** `imwatch/complementarias/nube/registros/peticiones.jsonl`, una petición por línea. Lo lee cada 2 s y nunca lo escribe ni lo borra. Si todavía no existe, el panel lo dice y espera.
- **Lista:** la más nueva arriba. Clic en una petición: revisión, tabla de apps, cabeceras y cuerpo de la petición, y la respuesta. Los `appData` (texto con JSON dentro) se abren ya formateados. "Copiar JSON" copia la línea completa (con secretos tapados).
- **Qué falta resolver:** junta las rutas que la nube no maneja (HTTP 404/405/501), las apps que `nube.py` marcó como pendientes y los avisos graves. Clic en uno para filtrar la lista.
- **Revisión del espejo:** una segunda revisión, independiente de `nube.py`, de las respuestas a `updatedevice` (pasos 2.3 y 2.4 del plan): `installed` distinto de `true`, `version` distinta de 0, `apk`, `newPassword` null o distinto, `appData` que no es texto, y las reglas del clima (coma en `location`, una sola casa, 4 condiciones, `weatherId` entero, temperaturas `"NN °C"`). Rojo = grave: puede desinstalar o instalar apps, cambiar la contraseña o tumbar la esfera.
- **Estado de la nube:** sale del latido `registros/nube_estado.json` que deja `nube.py` (activa, parada, colgada). Si no existe dice "desconocida"; con `--nube-sonda 127.0.0.1:PUERTO` prueba además una conexión TCP cada 10 s.
- **Secretos:** contraseñas, tokens, `Authorization` y cookies llegan al navegador como `<oculto>`, también dentro de `appData`. Un `null` se deja a la vista.
- **Seguridad:** `/api/nube` pide el token de la página y solo responde con `Host` 127.0.0.1 o localhost. `/api/nube/estado` no lleva datos personales y funciona sin token: `curl http://127.0.0.1:8766/api/nube/estado`.

```bash
python3 -I imwatch/espejo/espejo.py --port 8766 --serial emulator-5554 --nube-registro /otra/ruta/peticiones.jsonl
python3 -I imwatch/espejo/espejo.py --sin-nube      # sin el panel
```
