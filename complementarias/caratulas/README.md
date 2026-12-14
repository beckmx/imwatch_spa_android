# Carátulas para el i'm Watch

Es una APK (`mx.consultware.caratulas`, unos 75 KB, API 4) con seis carátulas. Cada carátula es una
actividad con `MAIN + LAUNCHER + it.imwatch.category.WATCH` en el mismo intent-filter. Por eso sale en
el selector de relojes del launcher, que se abre manteniendo presionada la hora en el inicio. La que
elijas se abre al tocar la hora.

| Carátula | Qué muestra | Ritmo | CPU en el emulador |
|---|---|---|---|
| Gradiente | Dígitos de trazo fino: horas con degradado de amarillo a naranja, minutos de plateado a gris. El segundero es un punto que da la vuelta al borde una vez por minuto. Respeta el formato 12/24 h. | 1 paso/s, solo repinta el punto | ~0 % |
| Tourbillon | Esfera azul con guilloché, índices pulidos y agujas Dauphine. A las 6 hay un tourbillon: la jaula gira una vez por minuto y hace de segundero, el volante oscila y la rueda de escape avanza a saltos. | 10 cuadros/s, solo repinta la ventana | 10-12 % |
| Buceo | Bisel de cerámica con escala de 60 min, índices luminiscentes, fecha con lupa y segundero de barrido a 8 pasos/s (como un calibre de 28 800 a/h). | 8 pasos/s, solo repinta el segundero | 3-8 % |
| Anillo | Anillo de progreso radial: desde las 12 se llena con los minutos, con un degradado de índigo a rosa. En la cabeza del progreso hay una bolita blanca con el minuto y un brillo. La hora va en grande dentro del círculo negro. Fecha arriba; AM/PM abajo, o el día de la semana en formato de 24 h. | 1 redibujo por minuto | 0-1 % |
| Cifras | Analógica: las cifras 12, 9, 3 y 6 en un estilo extendido y geométrico llenan la pantalla con un degradado de azul a rosa. Encima van manecillas blancas con un filete azul y un segundero azul fino. Las cifras se pintan una sola vez en un Bitmap; el icono sale de una captura (`herramientas/icono_cifras.py`). | 1 paso/s: compone el Bitmap con las manecillas | ~0 % (reloj real: ~1 %) |
| Panel | Digital: hora en cifras grandes inclinadas (horas blancas, minutos naranjas). Arriba, en curva, la ciudad, la temperatura y la condición de la **última ciudad vista en la app Clima** (Clima guarda `vista.xml` legible por otras apps; si no hay, se usa la ciudad de casa). Los datos salen del provider del clima original. A la izquierda va una pastilla con el icono y la temperatura, a la derecha la fecha y abajo la batería. Un arco a la derecha hace de segundero. Todo menos el arco vive en una capa RGB_565. | 1 paso/s: blit de la capa + arco; recompone por minuto, batería o clima | ~0 % (reloj real: 0-1 %) |

Todas dejan de correr cuando pasan al fondo o se apaga la pantalla (`onPause`). Los dígitos de
Gradiente están dibujados con `Path` (`Digitos.java`) porque Android 1.6 no trae fuentes delgadas.
Ninguna usa marcas ni logotipos de terceros.

## Compilar e instalar

```bash
cd imwatch
E=$PWD/emulador P=$PWD/complementarias/caratulas
KS=$E/build/prueba-debug.keystore FW_DIR=$PWD/trabajo/p5/arbol/framework \
  bash $E/build/scripts/build_apk.sh $P $E/sdk25/platforms/android-4/android.jar $P/out
adb -s emulator-5554 install -r $P/out/app.apk
```

`FW_DIR` revisa que cada referencia exista en el framework real del reloj. Para actualizar sin
desinstalar hay que firmar siempre con la misma llave.

Los iconos se generan con `python3 -I herramientas/iconos.py res`.

## Detalles

- **Tareas:** cada actividad usa `launchMode="singleTop"` y su propio `taskAffinity`. El launcher las
  abre con `NEW_TASK|CLEAR_TOP`, y así se reutiliza la instancia en vez de recrearla, y las carátulas no
  se apilan entre sí.
- **Esferas:** las esferas se pintan una vez por proceso en un `Bitmap` RGB_565 estático. En Buceo, las
  agujas de hora y minuto se componen cada 10 s en otro Bitmap.
- **Desinstalar:** si desinstalas la app, el launcher regresa solo a la carátula de manecillas original.
- **Reloj real (2026-12-13):** instalada con `adb -s 10.0.0.168:5555 install -r out/app.apk`. Aparecen en el selector (pulsación larga en el reloj del inicio). CPU medido con `top -b` de BusyBox en el i.MX233: Gradiente ~1%, Buceo ~5%, Tourbillon ~14%. Sin crashes en logcat. Ojo: con el espejo abierto `adbd` consume ~50% por las capturas; no es de las carátulas.
