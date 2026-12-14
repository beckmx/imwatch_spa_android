#!/bin/bash
# Instala y abre un APK en el i'm Watch por la red USB (RNDIS). NO lo ejecuto yo: lo corre el usuario.
# Requisito previo (una vez por conexion, lo hace el usuario con sudo): IP 10.0.0.1/24 en la interfaz RNDIS del Mac.
# Uso: deploy_reloj.sh <app.apk> <paquete> <.Actividad>     p.ej. deploy_reloj.sh out/app.apk mx.prueba.hola .HolaActivity
set -euo pipefail
APK="$1"; PKG="$2"; ACT="$3"
DEV="${DEV:-10.0.0.168:5555}"          # para el emulador: DEV=emulator-5554
ADB="$HOME/Library/Android/sdk/platform-tools/adb"
case "$DEV" in emulator-*) ;; *) "$ADB" connect "$DEV" ;; esac
# adb moderno + adbd de Android 1.6 (sin feature "cmd") => "Performing Push Install": push a /data/local/tmp + pm install
OUT=$("$ADB" -s "$DEV" install -r "$APK" 2>&1 || true); echo "$OUT"
if ! echo "$OUT" | grep -q "^Success"; then
  echo "== reintento manual"
  "$ADB" -s "$DEV" push "$APK" /data/local/tmp/app_tmp.apk
  "$ADB" -s "$DEV" shell pm install -r /data/local/tmp/app_tmp.apk
  "$ADB" -s "$DEV" shell rm /data/local/tmp/app_tmp.apk
fi
"$ADB" -s "$DEV" shell am start -n "$PKG/$ACT"
sleep 2
"$ADB" -s "$DEV" logcat -d -v time | grep -E "ActivityManager|PackageManager|dalvikvm|AndroidRuntime|$PKG" | tail -30
