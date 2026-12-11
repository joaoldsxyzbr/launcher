"""Testa a interface nativa Android em um emulador já iniciado."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

CAPTURAS = Path("capturas")
DUMP = "/data/local/tmp/launcher-previa.xml"
APP = "br.com.joaolds.launcher/.Inicio"


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=40)


def arvore():
    for tentativa in range(3):
        try:
            # Se a janela acabou de abrir, o UiAutomator pode devolver raiz vazia.
            # Não reutilize o XML de uma janela anterior.
            adb("shell", "rm", "-f", DUMP)
            adb("shell", "uiautomator", "dump", DUMP)
            return ET.fromstring(adb("shell", "cat", DUMP))
        except (subprocess.CalledProcessError, ET.ParseError, subprocess.TimeoutExpired):
            if tentativa == 2:
                raise
            time.sleep(.8)


def encontrar(testar, etapa, segundos=30):
    prazo = time.monotonic() + segundos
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


def abrir_configuracoes(categoria=None):
    tocar(encontrar(lambda n: n.get("content-desc") == "Configurações", "abrir Configurações"))
    texto("Ajustes do Launcher")
    if categoria:
        tocar(texto(categoria))
        texto(categoria)

def sair_configuracoes():
    encontrar(lambda n: n.get("text") in {"Aparência", "Apps e favoritos", "Gestos", "Sistema"},
              "categoria antes de sair")
    voltar()
    texto("Ajustes do Launcher")
    voltar()

def capturar(nome):
    dados = adb("exec-out", "screencap", "-p")
    assert dados.startswith(b"\x89PNG\r\n\x1a\n")
    (CAPTURAS / nome).write_bytes(dados)


def aguardar_janela(teste, descricao):
    ultima = ""
    prazo = time.monotonic() + 20
    while time.monotonic() < prazo:
        resumo = adb("shell", "dumpsys", "activity", "activities").decode(errors="replace")
        ultima = " ".join(linha for linha in resumo.splitlines()
                          if "topResumedActivity=" in linha or "ResumedActivity:" in linha)
        if teste(ultima):
            return
        time.sleep(.5)
    raise AssertionError(f"{descricao}: {ultima}")


def instalar():
    apk = "app/build/outputs/apk/debug/app-debug.apk"
    for tentativa in range(3):
        try:
            adb("shell", "cmd", "package", "list", "packages", "android")
            adb("install", "--no-streaming", "-t", "-r", apk)
            return
        except subprocess.CalledProcessError:
            if tentativa == 2:
                raise
            time.sleep(6)


def executar(apenas_abertura=False):
    CAPTURAS.mkdir(exist_ok=True)
    print(adb("shell", "df", "-h", "/data").decode(), flush=True)
    instalar()
    antigo = adb("shell", "cmd", "package", "resolve-activity", "--brief",
                 "-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME").decode()
    papel = adb("shell", "cmd", "package", "set-home-activity", "--user", "0", APP).decode()
    assert "Success" in papel, papel
    if "com.google.android.apps.nexuslauncher/" in antigo:
        # Evita que o launcher antigo deixe um ANR em cima do app durante a inicialização do AVD.
        adb("shell", "am", "force-stop", "com.google.android.apps.nexuslauncher")
    inicio = adb("shell", "am", "start", "-W", "-n", APP).decode(errors="replace")
    print(inicio, flush=True)
    if "Error:" in inicio or "Exception" in inicio:
        raise AssertionError(inicio)
    if apenas_abertura:
        api = adb("shell", "getprop", "ro.build.version.sdk").decode().strip()
        assert api == "37", f"API inesperada no emulador do Android 17: {api}"
        aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Launcher não abriu no Android 17")
        pid = adb("shell", "pidof", APP.split("/")[0]).decode().strip()
        time.sleep(3)
        assert pid and adb("shell", "pidof", APP.split("/")[0]).decode().strip() == pid
        aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Launcher não permaneceu em primeiro plano")
        capturar("01-abertura-android-17.png")
        print("Android 17: APK instalado, Activity em primeiro plano e processo estável na abertura.")
        return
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
    adb("shell", "input", "text", "chrmoe")
    texto("RESULTADOS APROXIMADOS")
    texto("Chrome")
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Enter abriu uma sugestão aproximada")
    texto("RESULTADOS APROXIMADOS")
    adb("shell", "input", "keyevent", *(["KEYCODE_DEL"] * len("chrmoe")))
    adb("shell", "input", "text", "chr%some")
    texto("Chrome")
    capturar("03-busca.png")
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    aguardar_janela(lambda janela: "com.android.chrome/" in janela, "Enter não abriu o único resultado")
    # O primeiro frame do Chrome pode ainda estar entrando quando o sistema reporta foco.
    time.sleep(1)
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    try:
        aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Home não voltou ao launcher")
    except AssertionError:
        adb("shell", "input", "keyevent", "KEYCODE_HOME")
        aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Home não voltou ao launcher após repetir")
    texto("PARA COMEÇAR")
    print("Enter abre resultado único e Home volta ao início.", flush=True)
    x, y = centro(texto("Chrome"))
    deslizar(x, y, x, y, duracao=850)
    tocar(texto("Fixar nos favoritos"))
    texto("FAVORITOS")
    tocar(encontrar(lambda n: n.get("content-desc") == "Ir para C", "letra C"))
    x, y = centro(texto("Camera"))
    deslizar(x, y, x, y, duracao=850)
    tocar(texto("Fixar nos favoritos"))
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")
    x, y = centro(texto("Camera"))
    deslizar(x, y, x, y, duracao=850)
    tocar(texto("Mover para cima"))
    assert centro(texto("Camera"))[1] < centro(texto("Chrome"))[1], "Favorito não subiu"
    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")
    assert centro(texto("Camera"))[1] < centro(texto("Chrome"))[1], "Ordem dos favoritos não persistiu"
    capturar("01-tela-inicial.png")
    print("Gestos, busca e persistência dos favoritos conferidos.", flush=True)
    tocar(texto("Chrome"))
    aguardar_janela(lambda janela: "com.android.chrome/" in janela, "Chrome não abriu pelo favorito")
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    texto("FAVORITOS")
    aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Launcher não voltou ao pressionar Início")
    abrir_configuracoes("Gestos")
    tocar(texto("Lado da régua"))
    tocar(texto("Esquerda"))
    texto("Esquerda")
    sair_configuracoes()
    esquerda = encontrar(lambda n: n.get("content-desc") == "Ir para C", "índice reposicionado")
    assert centro(esquerda)[0] < largura // 4, "O índice não mudou de lado"
    tocar(esquerda)
    texto("Todos os apps")
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")
    adb("shell", "settings", "put", "system", "font_scale", "1.30")
    try:
        adb("shell", "am", "force-stop", APP.split("/")[0])
        adb("shell", "am", "start", "-W", "-n", APP)
        texto("FAVORITOS")
        texto("Camera")
        esquerda = encontrar(lambda n: n.get("content-desc") == "Ir para C", "lado salvo com fonte maior")
        assert centro(esquerda)[0] < largura // 4, "O lado do índice não persistiu"
        data = encontrar(lambda n: re.search(r"\d+ de [a-zç]+$", n.get("text", "")) is not None,
                         "data na tela inicial")
        fim_da_regua = int(re.findall(r"\d+", esquerda["bounds"])[2])
        inicio_da_data = int(re.findall(r"\d+", data["bounds"])[0])
        assert inicio_da_data > fim_da_regua, "A data entra na área da régua esquerda com fonte maior"
        capturar("05-indice-esquerdo-fonte-maior.png")
    finally:
        adb("shell", "settings", "put", "system", "font_scale", "1.0")
    abrir_configuracoes("Gestos")
    tocar(texto("Como usar os gestos"))
    texto("Como usar os gestos")
    encontrar(lambda n: "barra de status" in n.get("text", "").lower(), "explicação das notificações")
    capturar("06-guia-de-gestos.png")
    tocar(encontrar(lambda n: n.get("resource-id") == "android:id/button1"
                     and n.get("text", "").casefold() == "entendi", "fechar guia"))
    sair_configuracoes()
    texto("FAVORITOS")
    print("Índice à esquerda, fonte de 130% e guia de gestos conferidos.")
    def verificar_painel():
        encontrar(lambda no: no.get("package") == "com.android.systemui"
                   and no.get("resource-id", "").split("/")[-1] in {
                       "notification_panel", "notification_stack_scroller", "quick_settings_panel",
                       "quick_qs_panel", "notification_container_parent"
                   }, "painel nativo de notificações", segundos=7)
    time.sleep(1)
    deslizar(largura // 2, 24, largura // 2, altura // 2)
    try:
        verificar_painel()
    except AssertionError:
        # UI do sistema pode consumir o primeiro gesto logo após trocar de app.
        deslizar(largura // 2, 10, largura // 2, altura * 2 // 3, 550)
        verificar_painel()
    capturar("04-notificacoes-android.png")
    voltar()
    texto("FAVORITOS")
    print("App aberto pelo favorito, Início padrão e notificações da barra do sistema conferidos.", flush=True)


if __name__ == "__main__":
    try:
        executar(apenas_abertura='--apenas-abertura' in sys.argv)
    except Exception:
        try:
            for comando in [
                ("shell", "dumpsys", "activity", "activities"),
                ("logcat", "-b", "crash", "-d", "-t", "100"),
            ]:
                saida = adb(*comando).decode(errors="replace")
                if comando[0] == "shell":
                    saida = "\n".join(linha for linha in saida.splitlines()
                                      if "ResumedActivity" in linha or "topResumed" in linha)
                print(saida, flush=True)
            capturar("diagnostico-tela-ao-falhar.png")
            print([no.attrib.get("text") for no in arvore().iter("node")
                   if no.attrib.get("text")], flush=True)
        except Exception as erro:
            print(f"Diagnóstico incompleto: {erro}", flush=True)
        raise
