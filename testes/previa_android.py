"""Testa a interface nativa Android em um emulador já iniciado."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

CAPTURAS = Path("capturas")
DUMP = "/data/local/tmp/launcher-previa.xml"
APP = "br.com.joaolds.launcher/.Inicio"


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=40)


def arvore():
    adb("shell", "uiautomator", "dump", DUMP)
    xml = adb("shell", "cat", DUMP)
    return ET.fromstring(xml)


def encontrar(testar, etapa):
    prazo = time.monotonic() + 30
    while time.monotonic() < prazo:
        for no in arvore().iter("node"):
            if testar(no.attrib):
                return no.attrib
        time.sleep(.35)
    raise AssertionError(f"Tela Android não confirmada: {etapa}")


def texto(valor):
    return encontrar(lambda n: n.get("text") == valor, valor)


def tocar(no):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", no["bounds"]))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


def capturar(nome):
    dados = adb("exec-out", "screencap", "-p")
    assert dados.startswith(b"\x89PNG\r\n\x1a\n")
    (CAPTURAS / nome).write_bytes(dados)


def executar():
    CAPTURAS.mkdir(exist_ok=True)
    adb("install", "-t", "-r", "app/build/outputs/apk/debug/app-debug.apk")
    inicio = adb("shell", "am", "start", "-W", "-n", APP).decode(errors="replace")
    print(inicio, flush=True)
    if "Error:" in inicio or "Exception" in inicio:
        raise AssertionError(inicio)
    texto("PARA COMEÇAR")
    capturar("01-tela-inicial.png")
    tocar(texto("Apps"))
    texto("Todos os apps")
    encontrar(lambda n: n.get("content-desc", "").startswith("Ir para "), "índice alfabético")
    capturar("02-apps-instalados.png")
    tocar(texto("Busca"))
    campo = encontrar(
        lambda n: n.get("content-desc") == "Pesquisar aplicativos"
        and n.get("class") == "android.widget.EditText",
        "campo de pesquisa",
    )
    texto("Digite para encontrar um aplicativo.")
    capturar("03-busca.png")
    tocar(campo)
    adb("shell", "input", "text", "zzzxqsemresultado")
    texto("Nenhum aplicativo encontrado.")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tocar(texto("Início"))
    texto("PARA COMEÇAR")
    print("Navegação, índice e busca sem resultado conferidos no emulador.")


if __name__ == "__main__":
    try:
        executar()
    except Exception:
        try:
            capturar("diagnostico-tela-ao-falhar.png")
            for comando in [
                ("shell", "dumpsys", "activity", "activities"),
                ("logcat", "-b", "crash", "-d", "-t", "100"),
            ]:
                saida = adb(*comando).decode(errors="replace")
                if comando[0] == "shell":
                    saida = "\n".join(linha for linha in saida.splitlines()
                                      if "ResumedActivity" in linha or "topResumed" in linha)
                print(saida, flush=True)
            print([no.attrib.get("text") for no in arvore().iter("node")
                   if no.attrib.get("text")], flush=True)
        except Exception as erro:
            print(f"Diagnóstico incompleto: {erro}", flush=True)
        raise
