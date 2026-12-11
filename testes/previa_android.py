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


def centro(no):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", no["bounds"]))
    return (x1 + x2) // 2, (y1 + y2) // 2


def tocar(no):
    adb("shell", "input", "tap", *map(str, centro(no)))


def deslizar(x, y, xf, yf, duracao=420):
    adb("shell", "input", "swipe", *map(str, (x, y, xf, yf, duracao)))


def voltar():
    adb("shell", "input", "keyevent", "KEYCODE_BACK")


def capturar(nome):
    dados = adb("exec-out", "screencap", "-p")
    assert dados.startswith(b"\x89PNG\r\n\x1a\n")
    (CAPTURAS / nome).write_bytes(dados)


def aguardar_janela(teste, descricao):
    ultima = ""
    prazo = time.monotonic() + 20
    while time.monotonic() < prazo:
        resumo = adb("shell", "dumpsys", "window", "windows").decode(errors="replace")
        ultima = " ".join(linha for linha in resumo.splitlines() if "mCurrentFocus=" in linha)
        if teste(ultima):
            return
        time.sleep(.5)
    raise AssertionError(f"{descricao}: {ultima}")


def executar():
    CAPTURAS.mkdir(exist_ok=True)
    adb("install", "-t", "-r", "app/build/outputs/apk/debug/app-debug.apk")
    inicio = adb("shell", "am", "start", "-W", "-n", APP).decode(errors="replace")
    print(inicio, flush=True)
    if "Error:" in inicio or "Exception" in inicio:
        raise AssertionError(inicio)
    texto("PARA COMEÇAR")
    inicial = list(arvore().iter("node"))
    assert not any(n.get("text") in {"Início", "Apps", "Busca"} for n in inicial), "Barra antiga segue visível"
    capturar("01-tela-inicial.png")
    letras = [n.attrib for n in inicial if n.get("content-desc", "").startswith("Ir para ")]
    assert len(letras) >= 2, "Índice alfabético não apareceu na tela inicial"
    x, y = centro(letras[0])
    xf, yf = centro(letras[1])
    deslizar(x, y, xf, yf)
    texto("Todos os apps")
    alvo = letras[1]["text"]
    nos = list(arvore().iter("node"))
    titulos = [n.get("text") for n in nos
               if len(n.get("text", "")) == 1 and not n.get("content-desc")]
    assert titulos and titulos[0] == alvo, f"Lista não saltou para {alvo}: {titulos}"
    capturar("02-apps-instalados.png")
    voltar()
    texto("PARA COMEÇAR")
    raiz = next(arvore().iter("node"))
    _, _, largura, altura = map(int, re.findall(r"\d+", raiz.attrib["bounds"]))
    deslizar(largura // 2, altura * 4 // 5, largura // 2, altura * 2 // 5)
    campo = encontrar(
        lambda n: n.get("content-desc") == "Pesquisar aplicativos"
        and n.get("class") == "android.widget.EditText",
        "campo de pesquisa",
    )
    tocar(campo)
    adb("shell", "input", "text", "zzzxqsemresultado")
    texto("Nenhum aplicativo encontrado.")
    adb("shell", "input", "keyevent", *(["KEYCODE_DEL"] * len("zzzxqsemresultado")))
    adb("shell", "input", "text", "chrome")
    texto("Chrome")
    capturar("03-busca.png")
    voltar()
    if any(no.get("content-desc") == "Pesquisar aplicativos" for no in arvore().iter("node")):
        voltar()
    texto("PARA COMEÇAR")
    x, y = centro(texto("Chrome"))
    deslizar(x, y, x, y, duracao=850)
    tocar(texto("Fixar nos favoritos"))
    texto("FAVORITOS")
    texto("Chrome")
    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")
    texto("Chrome")
    capturar("01-tela-inicial.png")
    print("Gestos, busca e persistência dos favoritos conferidos.", flush=True)
    papel = adb("shell", "cmd", "package", "set-home-activity", "--user", "0", APP).decode()
    assert "Success" in papel, papel
    tocar(texto("Chrome"))
    aguardar_janela(lambda janela: "com.android.chrome/" in janela, "Chrome não abriu pelo favorito")
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    texto("FAVORITOS")
    aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Launcher não voltou ao pressionar Início")
    deslizar(largura // 2, 8, largura // 2, altura // 2)
    aguardar_janela(lambda janela: "NotificationShade" in janela, "Painel nativo de notificações não abriu")
    capturar("04-notificacoes-android.png")
    voltar()
    texto("FAVORITOS")
    print("App aberto pelo favorito, Início padrão e notificações da barra do sistema conferidos.")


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
