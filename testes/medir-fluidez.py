"""Mede abertura e rolagem com ADB já autorizado; só emite métricas locais."""
import argparse
import json
import re
from statistics import median
import subprocess
import sys
import time

PACKAGE = "br.com.joaolds.launcher"
COMPONENT = PACKAGE + "/.Inicio"
SCROLL_SECONDS = 15
# Filtrar no aparelho: nenhum nome de outro launcher é devolvido ao coletor.
HOME_QUERY = (
    'home=$(cmd package resolve-activity --user current --brief'
    ' -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null | tail -n 1); '
    'case "$home" in '
    'br.com.joaolds.launcher/*) echo launcher-home ;; '
    '*/*) echo different-home ;; '
    '*) echo unknown-home ;; esac'
)


class MeasurementError(Exception):
    pass


def adb_shell(target, *args):
    flag = "-d" if target == "celular-usb" else "-e"
    try:
        proc = subprocess.run(
            ["adb", flag, "shell", *args], capture_output=True, text=True, timeout=45,
            check=True,
        )
    except (OSError, subprocess.SubprocessError) as error:
        raise MeasurementError(
            "ADB indisponível ou alvo não acessível. Nenhum acesso é autorizado pelo script."
        ) from error
    return proc.stdout


def startup_time(output):
    output = output.replace("\r", "")
    if not re.search(r"^Status:[ \t]*ok[ \t]*$", output, re.M):
        raise MeasurementError("Android não confirmou a abertura; verifique se a prévia está instalada.")
    state = re.findall(r"^LaunchState:[ \t]*(\w+)[ \t]*$", output, re.M)
    ms = re.findall(r"^TotalTime:[ \t]*(\d+)[ \t]*$", output, re.M)
    if (state and state != ["COLD"]) or len(ms) != 1 or int(ms[0]) <= 0:
        raise MeasurementError("Abertura a frio sem TotalTime válido; nenhum resultado foi registrado.")
    return int(ms[0])


def scroll_stats(output):
    def metric(pattern):
        values = re.findall(pattern, output, re.M)
        if len(values) != 1:
            raise MeasurementError("Formato gfxinfo inesperado ou mais de um processo; sem amostra válida.")
        return values[0]

    frames = int(metric(r"^Total frames rendered:[ \t]*(\d+)[ \t]*$"))
    janky, rate = metric(r"^Janky frames:[ \t]*(\d+)[ \t]*\(([0-9]+(?:\.[0-9]+)?)%\)[ \t]*$")
    if not 0 < frames or not 0 <= int(janky) <= frames or not 0 <= float(rate) <= 100:
        raise MeasurementError("Sem quadros de rolagem válidos. Repita com a lista de aplicativos aberta.")
    return {
        "frames": frames, "janky_frames": int(janky), "janky_percent": float(rate),
        **{f"p{p}_ms": int(metric(rf"^{p}th percentile:[ \t]*(\d+)ms[ \t]*$"))
           for p in (50, 95, 99)},
    }


def measure_startup(adb, runs, wait=time.sleep):
    results = []
    for _ in range(runs):
        if adb(HOME_QUERY).strip() != "different-home":
            raise MeasurementError(
                "A prévia está como tela inicial padrão ou isso não pôde ser verificado. "
                "A medição de abertura não encerra o launcher padrão."
            )
        results.append(startup_time(adb(
            "am", "start", "-S", "-W", "-a", "android.intent.action.MAIN",
            "-c", "android.intent.category.LAUNCHER", "-n", COMPONENT,
        ).replace("\r", "")))
        wait(2)
    return {"cold_ttid_ms": results, "median_cold_ttid_ms": median(results)}


def measure_scroll(adb, ready, wait=time.sleep):
    def read_or_reset(*args):
        data = adb("dumpsys", "gfxinfo", PACKAGE, *args).replace("\r", "")
        if re.search(r"no process found|permission denial|can't find service", data, re.I):
            raise MeasurementError("A prévia precisa estar aberta e o Android deve permitir gfxinfo.")
        return data

    ready("Abra a lista completa no topo e pressione Enter para começar.\n")
    read_or_reset("reset")
    print(f"JÁ: role a lista por {SCROLL_SECONDS} s, seis vezes para baixo e seis para cima.",
          file=sys.stderr, flush=True)
    wait(SCROLL_SECONDS)
    return scroll_stats(read_or_reset())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--alvo", choices=("celular-usb", "emulador"), required=True)
    parser.add_argument("cena", choices=("abertura", "rolagem"))
    args = parser.parse_args()

    def adb(*command):
        return adb_shell(args.alvo, *command)

    def ready(message):
        print(message, file=sys.stderr)
        input()

    try:
        qemu = adb('getprop ro.kernel.qemu; getprop ro.boot.qemu').split()
        if ("1" in qemu) != (args.alvo == "emulador"):
            raise MeasurementError("O dispositivo detectado não corresponde ao alvo escolhido.")
        sdk = adb("getprop", "ro.build.version.sdk").strip()
        if not re.fullmatch(r"[0-9]{2,3}", sdk):
            raise MeasurementError("Não foi possível identificar a API do Android.")
        measurements = measure_startup(adb, 5) if args.cena == "abertura" else measure_scroll(adb, ready)
    except (MeasurementError, EOFError) as error:
        parser.exit(1, f"Sem resultado: {error}\n")
    print(json.dumps({"target": args.alvo, "android_api": int(sdk), "scenario": args.cena,
                      **measurements}, ensure_ascii=False))


if __name__ == "__main__":
    main()
