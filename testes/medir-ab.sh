#!/usr/bin/env bash
# A/B só de TTID, em AVD de laboratório. Nunca aponte para um telefone.
set -euo pipefail
if [ "$#" -ne 4 ] || [ "${AVD_DESCARTAVEL:-}" != 1 ]; then
  echo "Uso: AVD_DESCARTAVEL=1 bash $0 base.apk candidato.apk 0|50|250|500 saida.jsonl" >&2
  exit 2
fi
base="$1" candidato="$2" quantidade="$3" saida="$4"
test -r "$base" && test -r "$candidato" && test ! -e "$saida"
case "$quantidade" in 0|50|250|500) ;; *) exit 2 ;; esac
raiz="$(cd "$(dirname "$0")" && pwd)"
pacote=br.com.joaolds.launcher
fixture=br.com.joaolds.launcherfixture
pasta="$(mktemp -d)"
fixture_instalada=0
cleanup() {
  if [ "$fixture_instalada" = 1 ]; then adb -e uninstall "$fixture" >/dev/null || true; fi
  rm -rf "$pasta"
}
trap cleanup EXIT
a() { adb -e "$@"; }
[ "$(a shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ]
home="$(a shell cmd package resolve-activity --user current --brief   -a android.intent.action.MAIN -c android.intent.category.HOME | tr -d '\r' | tail -n 1)"
case "$home" in "$pacote/"*|*ResolverActivity|!*|"" ) echo "Deixe o launcher de sistema como HOME." >&2; exit 1 ;; */*) ;; *) exit 1 ;; esac
if a shell pm path "$fixture" | grep -q '^package:'; then
  echo "Fixture já instalada: comece com AVD limpo." >&2
  exit 1
fi
if [ "$quantidade" -gt 0 ]; then
  bash "$raiz/gerar-fixture-catalogo.sh" "$quantidade" "$pasta/catalogo.apk"
  a install --no-streaming -t "$pasta/catalogo.apk"
  fixture_instalada=1
fi
contagem() {
  a shell cmd package query-activities --brief --components     -a android.intent.action.MAIN -c android.intent.category.LAUNCHER |
    python3 "$raiz/fixture_catalogo.py" --validar "$quantidade"
}
# ABBA + BAAB reduz efeito fixo de ordem; cada bloco alterna no mesmo AVD.
ordem=(A B B A B A A B)
for i in "${!ordem[@]}"; do
  variante="${ordem[$i]}"
  apk="$base"
  if [ "$variante" = B ]; then apk="$candidato"; fi
  if a shell pm path "$pacote" | grep -q '^package:'; then a uninstall "$pacote"; fi
  a install --no-streaming -t "$apk"
  metadados="$(contagem)"
  sha="$(sha256sum "$apk" | cut -d ' ' -f 1)"
  medidas="$(python3 "$raiz/medir-fluidez.py" --alvo emulador abertura)"
  python3 - "$i" "$variante" "$sha" "$metadados" "$medidas" >> "$saida" <<'PY'
import json
import sys
i, variante, sha, catalogo, medidas = sys.argv[1:]
print(json.dumps(dict(bloco=int(i) + 1, variante=variante, apk_sha256=sha,
                      **json.loads(catalogo), **json.loads(medidas))))
PY
done
