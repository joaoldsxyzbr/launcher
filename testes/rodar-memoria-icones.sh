#!/usr/bin/env bash
set -euo pipefail
pacote=br.com.joaolds.launcher
fixture=br.com.joaolds.fixtureicones
dir=resultados-memoria-icones
# Não permite instalar, trocar o Início padrão ou limpar dados em aparelhos reais.
case "$(adb get-serialno)" in emulator-*) ;; *) echo "Somente AVD dedicado" >&2; exit 2;; esac
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 35
mkdir -p "$dir"
git rev-parse HEAD > "$dir/sha.txt"
adb shell getprop ro.build.fingerprint > "$dir/android.txt"
adb shell wm density >> "$dir/android.txt"
adb shell wm size >> "$dir/android.txt"
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell cmd package set-home-activity "$pacote/.Inicio"
for bloco in 1-192 2-96 3-96 4-192; do
    lado="${bloco#*-}"
    adb shell am start -W -a android.settings.SETTINGS
    adb uninstall "$fixture" || true
    adb install "/tmp/memoria-icones/fixture-$lado/fixture.apk"
    adb shell pm clear "$pacote" | grep -Fx Success
    adb shell cmd package set-home-activity "$pacote/.Inicio"
    adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME |
        grep -F "$pacote/.Inicio"
    adb logcat -c
    adb shell am instrument -w "$pacote.test/br.com.joaolds.launcher.MemoriaIcones" | tee "$dir/instrumentacao-$bloco.txt"
    adb logcat -d -v brief -s MemoriaIcones:I '*:S' | tee "$dir/log-$bloco.txt"
    grep -Fx 'INSTRUMENTATION_CODE: -1' "$dir/instrumentacao-$bloco.txt"
done

python3 - "$dir" <<'PY'
import json
import re
import sys
from pathlib import Path
from statistics import median

sys.path.insert(0, "testes")
from gerar_catalogo_icones import extrair_pss, p95

diretorio = Path(sys.argv[1])
resultados = []
for arq in sorted(diretorio.glob("log-*.txt")):
    log = arq.read_text()
    tempos = re.findall(r"retorno (\d+) (\d+\.\d+)", log)
    if [int(i) for i, _ in tempos] != list(range(1, len(tempos) + 1)) or len(tempos) > 20:
        raise SystemExit(f"Número/ordem incorreta de retornos em {arq}")
    meta = re.search(r"fixture_vistos=(\d+) linhas_total=(\d+) pid=(\d+)", log)
    if not meta or int(meta[1]) <= 96 or int(meta[2]) < 240:
        raise SystemExit(f"Catálogo sintético insuficiente em {arq}")
    memoria = {}
    for etapa in ("inicio", "rolagem", "apos_retornos"):
        dump = "\n".join(re.findall(r"meminfo " + etapa + r" (.*)", log))
        visivel = re.search(r"visiveis " + etapa + r" (\d+) (\d+)", log)
        cache = re.search(r"cache " + etapa + r" (\d+) (\d+) (\d+) (\d+)", log)
        if not cache or not visivel:
            raise SystemExit(f"Snapshots de bitmaps faltando em {arq} ({etapa})")
        memoria[etapa] = dict(extrair_pss(dump), bitmaps_visiveis=int(visivel[1]), bytes_visiveis=int(visivel[2]),
                              cache_entradas=int(cache[1]), cache_bitmaps=int(cache[2]),
                              cache_bytes_bitmaps=int(cache[3]), cache_estados_nao_bitmap=int(cache[4]))
    tempos = [float(ms) for _, ms in tempos]
    resultados.append(dict(rodada=arq.stem, fixture_vistos=int(meta[1]), linhas=int(meta[2]),
                           p50_ms=median(tempos) if len(tempos) == 20 else None,
                           p95_ms=p95(tempos) if len(tempos) == 20 else None,
                           retorno_ms=tempos, memoria=memoria))
if len(resultados) != 4:
    raise SystemExit("Esperadas quatro rodadas A/B/B/A")
texto = json.dumps(resultados, indent=2)
(diretorio / "resumo.json").write_text(texto + "\n")
print(texto)
if any(len(r["retorno_ms"]) != 20 for r in resultados):
    raise SystemExit("Memória coletada; Home incompleto (consultar logs sem publicar p95)")
PY
