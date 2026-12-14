#!/bin/bash
# Cadena minima para Android 1.6 (API 4): aapt (v1) + javac + d8 + zipalign + apksigner [+ chequeos contra el /system del reloj]
# Uso: build_apk.sh <proyecto> <android.jar> <out_dir>
#   proyecto = carpeta con AndroidManifest.xml, res/, src/ [y libs/*.jar opcional]
#   android.jar = platforms/android-4/android.jar (estricto) o android-35 (+ chequeos FW_DIR)
# Variables: KS, KS_ALIAS, KS_PASS (keystore); JAVA_HOME (JDK 17 o 21); FW_DIR (= .../arbol/framework del reloj)
set -euo pipefail
PROJ="$1"; ANDROID_JAR="$2"; OUT="$3"
BT="${BT:-$HOME/Library/Android/sdk/build-tools/36.0.0}"
JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
HERE="$(cd "$(dirname "$0")" && pwd)"
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/obj" "$OUT/dex"
LIBS=""; if [ -d "$PROJ/libs" ]; then LIBS=$(find "$PROJ/libs" -name '*.jar' | tr '\n' ':'); fi
# 1) R.java + recursos (aapt v1; con minSdk < 8 escribe string pools UTF-16, que es lo unico que lee Android 1.6)
"$BT/aapt" package -f -m --utf16 -J "$OUT/gen" -M "$PROJ/AndroidManifest.xml" -S "$PROJ/res" \
    -I "$ANDROID_JAR" --min-sdk-version 4 --target-sdk-version 4 -F "$OUT/app.unsigned.apk"
# 2) javac: bytecode 8 contra android.jar como bootclasspath (+ stubs para lambdas)
"$JAVA_HOME/bin/javac" -source 8 -target 8 -encoding UTF-8 -Xlint:-options \
    -bootclasspath "$ANDROID_JAR" -classpath "$BT/core-lambda-stubs.jar:$LIBS" \
    -d "$OUT/obj" $(find "$PROJ/src" "$OUT/gen" -name '*.java')
# 3) d8 -> classes.dex (dex 035; desugariza lambdas y backportea metodos)
"$BT/d8" --release --min-api 4 --lib "$ANDROID_JAR" --output "$OUT/dex" \
    $(find "$OUT/obj" -name '*.class') $(echo "$LIBS" | tr ':' ' ')
# 4) classes.dex en la raiz del APK
( cd "$OUT/dex" && zip -q -X "../app.unsigned.apk" classes.dex )
# 5) zipalign ANTES de apksigner
"$BT/zipalign" -f 4 "$OUT/app.unsigned.apk" "$OUT/app.aligned.apk"
# 6) firma v1 (JAR, SHA-1): lo unico que verifica Android 1.6; v2/v3/v4 apagadas
"$BT/apksigner" sign --ks "$KS" --ks-key-alias "${KS_ALIAS:-androiddebugkey}" --ks-pass "pass:${KS_PASS:-android}" \
    --min-sdk-version 4 --v1-signing-enabled true --v2-signing-enabled false \
    --v3-signing-enabled false --v4-signing-enabled false \
    --out "$OUT/app.apk" "$OUT/app.aligned.apk" 2>&1 | grep -v "^WARNING: " || true
"$BT/apksigner" verify --min-sdk-version 4 "$OUT/app.apk" 2>&1 | grep -v "^WARNING: " || true
# 7) chequeos contra el framework REAL del reloj (opcional)
if [ -n "${FW_DIR:-}" ]; then
  python3 -I "$HERE/check_api_reloj.py" "$OUT/app.apk" "$FW_DIR" || echo "!! revisar referencias de API"
  "$HERE/check_res_reloj.sh" "$OUT/app.apk" "$FW_DIR/framework-res.apk" || echo "!! revisar recursos"
fi
ls -la "$OUT/app.apk"
