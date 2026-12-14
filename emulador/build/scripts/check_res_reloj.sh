#!/bin/bash
# Verifica que los recursos/atributos del framework (0x01xxxxxx) que usa un APK existan y sean PUBLICOS
# en el framework-res.apk REAL del reloj (un id nuevo puede chocar con un recurso privado distinto de Donut).
# Uso: check_res_reloj.sh <app.apk> <framework-res.apk del reloj>
set -euo pipefail
APK="$1"; FWRES="$2"; BT="$HOME/Library/Android/sdk/build-tools/36.0.0"; AAPT="$BT/aapt"
TMP=$(mktemp -d "${TMPDIR:-/tmp}/chkres.XXXXXX")
# id nombre flags (flags=0x40000000 => publico)
"$AAPT" dump resources "$FWRES" | sed -nE 's/^ *spec resource (0x01[0-9a-f]{6}) (android:[a-z]+\/[A-Za-z0-9_.]+): flags=(0x[0-9a-f]+).*/\1 \2 \3/p' | sort -u > "$TMP/fw.txt"
{ "$AAPT" dump --values resources "$APK" 2>/dev/null
  for x in $(unzip -Z1 "$APK" | grep -E '\.xml$'); do "$AAPT" dump xmltree "$APK" "$x" 2>/dev/null; done; } \
  | grep -oE "0x01[0-9a-f]{6}" | sort -u > "$TMP/app.txt"
IGNORAR="0x01010572 0x01010573"   # compileSdkVersion(Codename): aapt los inyecta en el manifest; 1.6 los ignora
faltan=0
while read -r id; do
  case " $IGNORAR " in *" $id "*) continue;; esac
  case "$id" in 0x0100*) continue;; esac   # claves internas de bags (ATTR_TYPE/MIN/MAX...), no son recursos
  linea=$(grep -m1 "^$id " "$TMP/fw.txt" || true)
  if [ -z "$linea" ]; then
    echo "  X $id no existe en el reloj"; faltan=$((faltan+1))
  elif [ "${linea##* }" != "0x40000000" ]; then
    echo "  X $id en el reloj es PRIVADO ($(echo $linea | cut -d' ' -f2)): el id de tu SDK apunta a otra cosa"; faltan=$((faltan+1))
  fi
done < "$TMP/app.txt"
echo "ids 0x01 usados: $(wc -l < "$TMP/app.txt" | tr -d ' '); problemas: $faltan"
rm -rf "$TMP"; [ "$faltan" -eq 0 ]
