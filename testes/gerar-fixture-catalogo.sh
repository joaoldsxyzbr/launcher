#!/usr/bin/env bash
# Somente gera um APK descartável. O chamador escolhe e confirma um AVD.
set -euo pipefail
[ "$#" -eq 2 ] || { echo "Uso: $0 50|250|500 saida.apk" >&2; exit 2; }
quantidade="$1"
saida="$2"
raiz="$(cd "$(dirname "$0")" && pwd)"
pasta="$(mktemp -d)"
trap 'rm -rf "$pasta"' EXIT
sdk="${ANDROID_HOME:?ANDROID_HOME deve apontar para o SDK Android}"
aapt="$(find "$sdk/build-tools" -type f -name aapt | sort -V | tail -1)"
test -x "$aapt" || { echo "aapt não encontrado em $sdk/build-tools." >&2; exit 1; }
build_tools="$(dirname "$aapt")"
chave="$pasta/fixture.p12"
# A fixture tem outro package e não precisa da assinatura do Launcher.
# Evita depender do local da chave de debug do Gradle durante a ação do emulador.
keytool -genkeypair -noprompt -storetype PKCS12 -keystore "$chave" \
  -storepass android -keypass android -alias launcher-fixture -keyalg RSA -keysize 2048 \
  -validity 2 -dname "CN=Launcher Fixture" >&2
python3 "$raiz/fixture_catalogo.py" "$quantidade" > "$pasta/AndroidManifest.xml"
"$aapt" package -f -M "$pasta/AndroidManifest.xml" -I "$sdk/platforms/android-35/android.jar" \
  -F "$pasta/sem-assinatura.apk"
"$build_tools/zipalign" -f 4 "$pasta/sem-assinatura.apk" "$pasta/alinhado.apk"
"$build_tools/apksigner" sign --ks "$chave" --ks-key-alias launcher-fixture --ks-pass pass:android --key-pass pass:android \
  --out "$saida" "$pasta/alinhado.apk"
"$build_tools/apksigner" verify "$saida"
