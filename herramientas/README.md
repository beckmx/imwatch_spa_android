# imgkit

Kit para extraer, editar y reempacar las imagenes ext3 del i'm Watch (Android 1.6,
kernel 2.6.35) en este Mac, sin montarlas, sin root y sin FUSE. Usa `debugfs`,
`e2fsck` y `dumpe2fs` de e2fsprogs (Homebrew). Tambien monta la FAT32 (p1) con `hdiutil`.

- `imgkit`: envoltura bash, ejecuta `imgkit.py` con `python3 -I` (solo biblioteca estandar).
- `imgkit.py`: el kit.
- `prueba_imgkit.py`: pruebas de punta a punta.

Variables opcionales: `IMGKIT_E2FSPROGS` (carpeta de debugfs y demas; por defecto
`/opt/homebrew/opt/e2fsprogs/sbin`), `IMGKIT_PYTHON` (interprete), `IMGKIT_PROTEGIDOS`
(carpetas extra donde nunca se escribe, separadas por `:`), `IMGKIT_MONTAJES` (carpeta
auxiliar de `montar-fat`, ver abajo) e `IMGKIT_DEBUG=1` (traceback en errores internos).

## Flujo

1. `extraer` copia todo el sistema de archivos a `<dir>/arbol/` y guarda en
   `<dir>/manifest.json` el tipo, modo, uid, gid, tamano, mtime, md5, destino de
   symlinks e inodo de cada ruta. Tambien guarda la ruta y el md5 de la imagen de origen.
2. Editas `<dir>/arbol/` con las herramientas del Mac.
3. `diff` muestra lo que cambiaria.
4. `empacar` copia la imagen ORIGINAL y le aplica solo los cambios con `debugfs -w`.
   Despues verifica la salida con `e2fsck -fn`, compara las features con el original
   y relee todo el sistema de archivos. Si algo falla, no deja la salida.

Las imagenes originales (`particiones/`, `respaldo_emmc/`, la imagen del manifest y
cualquier archivo sin permiso de escritura) nunca se escriben. Las carpetas protegidas
se comparan por identidad (dispositivo + inodo del ancestro que exista), no por texto:
`PARTICIONES/`, `Respaldo_Emmc/`, `/System/Volumes/Data/Users/...`, `/users/...`, un
symlink o un hardlink a un original tambien se rechazan (APFS no distingue mayusculas ni
normalizacion Unicode). Tampoco escribe, extrae ni monta dentro de `herramientas/`.
Si la imagen tiene `needs_recovery` (journal sin aplicar), el kit trabaja sobre una copia
temporal con el journal aplicado por `e2fsck -fy`.

## Ejemplos

Desde `la raíz del repo (`imwatch/`)`:

```sh
K=herramientas/imgkit
P5=particiones/mmcblk0p5_system_ext3.img

# Resumen y chequeo (no escribe la imagen)
$K info $P5

# Extraer /system (p5). La carpeta no debe tener ya arbol/ ni manifest.json.
$K extraer $P5 trabajo/p5

# Editar /build.prop (con un editor de texto plano o desde la terminal)
echo "ro.debuggable=1" >> trabajo/p5/arbol/build.prop

# Quitar un APK
rm trabajo/p5/arbol/app/it.kynetics.imwatch.twitter.apk

# Agregar un archivo con dueno y modo propios
cp mi_script.sh trabajo/p5/arbol/bin/mi_script.sh
cat > trabajo/p5/metadatos.json <<'EOF'
{"/bin/mi_script.sh": {"uid": 0, "gid": 2000, "modo": "0755"}}
EOF

# Ver los cambios y empacar una imagen nueva
$K diff trabajo/p5
$K empacar trabajo/p5 trabajo/p5_modificada.img

# Revisar la imagen resultante sin montarla
$K ls   trabajo/p5_modificada.img /bin
$K cat  trabajo/p5_modificada.img /build.prop | tail -3
$K stat trabajo/p5_modificada.img /bin/mi_script.sh
```

Montar la p1 (FAT32, la /sdcard del reloj) en solo lectura:

```sh
$K montar-fat particiones/mmcblk0p1_imdata_fat32.img trabajo/p1
ls trabajo/p1            # o ls -l trabajo/p1/  (con barra final)
$K desmontar trabajo/p1
```

En este macOS la FAT se monta con FSKit, y FSKit no puede montar dentro de
`~/Documents`, `~/Desktop`, `~/Downloads` ni iCloud (TCC): `hdiutil` falla con
"no mountable file systems". Por eso, si el punto cae en una de esas carpetas (como
`trabajo/`), `montar-fat` monta el volumen en una carpeta auxiliar propia
(`$IMGKIT_MONTAJES`, por defecto `<temporal del usuario>/imgkit_montajes`, 0700) y deja
el punto como enlace simbolico a ella. Para recorrerlo usa la barra final: `ls -l
trabajo/p1/`, `find trabajo/p1/`, `cp -R trabajo/p1/ destino`, `rsync -a trabajo/p1/ destino`
(sin la barra, `ls -l`, `cp -R` y `rsync` toman el enlace y no el volumen). `desmontar <punto>` desmonta, quita el enlace (y
devuelve la carpeta vacia si existia) y borra la carpeta auxiliar; tambien limpia un
enlace viejo si el volumen ya no estaba montado (p. ej. tras reiniciar). Fuera de esas
carpetas (p. ej. `/tmp/p1`) se monta directo, sin enlace. `montar-fat` se niega si la
imagen ya esta adjunta o si el punto ya es un montaje o un enlace de imgkit.

`--rw` monta en lectura-escritura, pero solo sobre una copia: se niega con los
originales (tambien escritos con otras mayusculas o via enlaces).
`hdiutil` avisa que esta obsoleto, pero funciona.

## metadatos.json (opcional)

`<dir>/metadatos.json` fija dueno y modo dentro de la imagen:

```json
{
  "/bin/mi_script.sh": {"uid": 0, "gid": 2000, "modo": "0755"},
  "/xbin/herramienta": {"uid": 0, "gid": 2000, "modo": "06755"},
  "/app/Settings.apk": {"modo": "0644"}
}
```

- `modo` va como texto octal y puede incluir setuid/setgid/sticky (`"06755"`, `"01777"`).
- Para rutas nuevas: si una ruta no esta en el archivo, queda con uid/gid 0:0 y el modo
  del Mac sin escritura de grupo y otros. Los symlinks nuevos quedan en 0777.
- Para rutas existentes: el archivo fuerza dueno y modo, cambie o no el contenido.
  Sin el archivo se conservan los del manifest, aunque cambies los permisos en el Mac.

## Reglas utiles

- Revisa `imgkit diff` antes de empacar. Los respaldos de editores (`archivo~`,
  `.swp`) aparecen como archivos nuevos. Solo `.DS_Store` y `._*` se ignoran.
- `diff` sale con 0 si todo esta bien y con 1 si lista algun ERROR (los mismos que
  harian negarse a `empacar`).
- Si algo del arbol no se puede leer (p. ej. `chmod 000`), `diff`/`empacar` dan ERROR;
  una carpeta ilegible NO se toma como borrada.
- `empacar` no sobrescribe una salida existente sin `--sobrescribir`, y nunca escribe
  sobre `<dir>/manifest.json`, `<dir>/metadatos.json`, `<dir>` ni dentro de `<dir>/arbol`.
- Ctrl-C, `kill` (SIGTERM) o cerrar la terminal (SIGHUP) durante `extraer`/`empacar`
  borran los temporales (`.imgkit_tmp_*`) y no dejan salida; codigos 130, 143 y 129.
- `debugfs write` guarda como huecos los bloques que son todo ceros: el archivo se lee
  igual, pero queda disperso. `empacar` lo avisa en el resumen.
- Los permisos en el Mac no son los de la imagen: `extraer` los deja editables
  (`modo | 0600`, directorios `| 0700`). Los reales estan en `manifest.json`.
- APFS no distingue mayusculas ni normalizacion Unicode. Si dos rutas de la imagen
  solo difieren en eso, `extraer` se niega. Con `--forzar` extrae la primera, omite
  las demas, las lista, y `empacar` las conserva intactas.
- Los dispositivos, FIFOs y sockets no se extraen (`no_extraido` en el manifest) y
  se conservan al empacar. Se borran solo si borras su carpeta.
- La salida queda sin `needs_recovery` (el journal ya esta aplicado), con las mismas
  features que el original. Ademas, `e2fsck` actualiza el contador de montajes y la
  fecha de revision del superbloque.

## Limitaciones

- Solo ext2/ext3 con mapas de bloques. No soporta extents ni 64bit, y nunca agrega ni
  quita features.
- No se pueden modificar ni borrar archivos con atributos extendidos (xattrs):
  `debugfs` deja su bloque EA huerfano. `diff` lo marca como ERROR. La p5 no tiene xattrs.
- No crea dispositivos, FIFOs ni sockets nuevos.
- Los archivos modificados quedan con un numero de inodo nuevo. El contenido, el dueno,
  el modo, la mtime y los hardlinks se conservan.
- Maximo 1000 bytes por linea de `debugfs`: las rutas muy largas se rechazan antes
  de escribir. Cada nombre nuevo puede tener como maximo 255 bytes en UTF-8 (APFS acepta
  255 caracteres, p. ej. 200 `ñ` = 400 bytes; `diff` lo marca como ERROR).
- No acepta nombres con salto de linea ni archivos de 2 GiB o mas.
- `diff` y `empacar` calculan el md5 de todo el arbol: la p5 tarda unos segundos.

## Pruebas

```sh
python3 -I herramientas/prueba_imgkit.py sintetica   # imagenes ext3 sinteticas
python3 -I herramientas/prueba_imgkit.py arreglos    # protecciones, montaje en trabajo/, nombres, senales...
python3 -I herramientas/prueba_imgkit.py fat         # montar-fat/desmontar (+ p1 solo lectura)
python3 -I herramientas/prueba_imgkit.py p5          # p5 real: sin cambios y con build.prop editado
python3 -I herramientas/prueba_imgkit.py originales  # md5 de las imagenes originales
```

Las pruebas verifican con un oraculo independiente que solo usa `debugfs`
(`ls -p`, `stat`, `dump`). Trabajan en `trabajo/` y borran lo que crean (los montajes
auxiliares de `fat`/`arreglos` van al temporal del usuario y tambien se quitan).
`fat` y `arreglos` montan la p1 original solo en lectura y comprueban que `--rw` se niega.
