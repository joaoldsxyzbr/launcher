"""Regressões reais de pacote e de ciclo de vida no AVD Android 15."""
import subprocess
import sys
import time

from catalogo_incremental_android import aguardar_lista, textos_visiveis_lista
from fixture_catalogo import PACOTE
from previa_android import APP, adb, aguardar_janela, arvore, deslizar, encontrar, centro, texto, tocar, voltar

LAUNCHER = APP.split("/")[0]
A1, A2, A3 = ("M Fixture 012", "M Atualizado 012", "M Substituído 012")


def pid():
    return subprocess.run(["adb", "shell", "pidof", LAUNCHER], capture_output=True, timeout=10).stdout.decode().strip()


def tela_apps(letra="M"):
    # Depois de instalar a fixture, a régua é redimensionada no primeiro layout.
    # Só estabilizar a pré-condição inicial; o teste de restauração não toca na régua.
    visiveis = []
    for _ in range(3):
        tocar(encontrar(lambda n: n.get("content-desc") == f"Ir para {letra}", f"índice {letra}"))
        texto("Todos os apps")
        visiveis = textos_visiveis_lista()
        if letra in visiveis[:5]:
            return
    raise AssertionError(f"pré-condição: índice não posicionou {letra!r}: {visiveis!r}")


def tem_apps():
    return any(n.get("text") == "Todos os apps" for n in arvore().iter("node"))


def verificar_ancora(contexto):
    encontrar(lambda n: n.get("text") == "Todos os apps", f"{contexto}: Apps restaurado", segundos=15)
    assert "M" in aguardar_lista("M")[:5], f"{contexto}: posição fora da região M"
    print(f"{contexto}: Apps e âncora M preservados", flush=True)


def instalar(apk, substituir=False):
    assert b"Success" in adb("install", "--no-streaming", "-t", *(["-r"] if substituir else []), apk)


def selecionado():
    for lista in arvore().iter("node"):
        if lista.get("class") == "android.widget.ListView":
            for linha in lista.findall("node"):
                if linha.get("selected") == "true":
                    return next((n.get("text") for n in linha.iter("node") if n.get("text")), None)
    return None


def teclado_selecionar(rotulo):
    # A primeira tecla pode apenas sair do modo toque e devolver foco à lista.
    for direcao in ("DPAD_DOWN", "DPAD_DOWN", "DPAD_UP", "DPAD_DOWN", "DPAD_UP"):
        if selecionado() == rotulo:
            return
        adb("shell", "input", "keyevent", direcao)
    assert selecionado() == rotulo, f"pré-condição: foco por teclado em {rotulo!r}, obtido {selecionado()!r}"


def substituir(v1, v2, v3):
    instalar(v1)
    try:
        tela_apps()
        x, y = centro(texto(A1))
        deslizar(x, y, x, y, 900)
        tocar(texto("Fixar nos favoritos"))
        voltar()
        aguardar_lista(A1)
        tela_apps()
        teclado_selecionar(A1)
        antes = pid()
        instalar(v2, substituir=True)
        aguardar_lista(A2, sem=A1)
        assert selecionado() == A2, f"upgrade perdeu foco no componente: {selecionado()!r}"
        assert pid() == antes, "upgrade reiniciou o Launcher"
        voltar()
        aguardar_lista(A2, sem=A1)
        tela_apps()
        instalar(v3, substituir=True)
        assert "M" in aguardar_lista(A3, sem=A2)[:5], "troca de componente deslocou a lista"
        voltar()
        assert not ({A1, A2, A3} & set(textos_visiveis_lista())), "favorito antigo virou outro componente"
        tela_apps("C")
    finally:
        assert b"Success" in adb("uninstall", PACOTE)
    assert pid() == antes, "remoção reiniciou o Launcher"
    aguardar_lista("Chrome", sem="C Substituído 002", ancora="C")
    assert tem_apps(), "remoção saiu da lista de apps"
    voltar()
    assert not ({A1, A2, A3} & set(textos_visiveis_lista())), "favorito removido segue visível"
    print("Pacote: instalação, upgrade com componente idêntico, troca de componente e remoção verificadas", flush=True)


def inclinacao():
    return int(arvore().attrib["rotation"]) in {1, 3}


def girar(horizontal):
    adb("shell", "wm", "user-rotation", "lock", "1" if horizontal else "0")
    prazo = time.monotonic() + 20
    while inclinacao() != horizontal:
        assert time.monotonic() < prazo, "Android não aplicou a rotação"


def rotacao():
    tela_apps()
    assert not inclinacao(), "pré-condição: tela em retrato"
    try:
        girar(True)
        verificar_ancora("Mudança de configuração")
    finally:
        girar(False)


def descartar_transitorios():
    tela_apps()
    x, y = centro(texto(A1))
    deslizar(x, y, x, y, 900)
    texto("Renomear no launcher")
    try:
        girar(True)
        verificar_ancora("Mudança de configuração com menu aberto")
        assert not any(n.get("text") == "Renomear no launcher" for n in arvore().iter("node"))
    finally:
        girar(False)
    voltar()
    tocar(encontrar(lambda n: n.get("content-desc") == "Configurações", "Configurações"))
    tocar(texto("Pesquisar aplicativos"))
    tocar(encontrar(lambda n: n.get("class") == "android.widget.EditText", "campo da busca"))
    adb("shell", "input", "text", "consulta_nao_persistida")
    texto("consulta_nao_persistida")
    try:
        girar(True)
        encontrar(lambda n: n.get("text") in {"PARA COMEÇAR", "FAVORITOS"}, "Busca não deve ser restaurada")
        assert not any(n.get("class") == "android.widget.EditText" for n in arvore().iter("node"))
    finally:
        girar(False)
    print("Mudança de configuração não restaura menu de app, consulta ou foco do teclado", flush=True)


def morte_em_fundo():
    tela_apps()
    antes = pid()
    assert antes, "pré-condição: PID inicial"
    adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS")
    aguardar_janela(lambda janela: "com.android.settings/" in janela, "Configurações Android não apareceu")
    prazo = time.monotonic() + 15
    while pid():
        adb("shell", "am", "kill", LAUNCHER)
        assert time.monotonic() < prazo, "Android não encerrou processo em plano de fundo"
        time.sleep(.5)
    voltar()
    aguardar_janela(lambda janela: LAUNCHER in janela, "task do Launcher não retomada")
    prazo = time.monotonic() + 15
    novo = pid()
    while not novo or novo == antes:
        assert time.monotonic() < prazo, f"PID não mudou de {antes!r}: {novo!r}"
        time.sleep(.3)
        novo = pid()
    print(f"Processo encerrado com am kill e PID alterado: {antes} → {novo}", flush=True)
    verificar_ancora("Processo retomado pelo Voltar após am kill")


def home_reseta():
    tela_apps()
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    encontrar(lambda n: n.get("text") in {"PARA COMEÇAR", "FAVORITOS"}, "Home deve reabrir Início")
    assert not tem_apps(), "Home manteve lista apesar do reset deliberado"
    print("Home deliberado voltou ao Início", flush=True)


def executar(v1, v2, v3):
    assert adb("shell", "getprop", "ro.kernel.qemu").strip() == b"1", "use apenas AVD descartável"
    adb("shell", "pm", "clear", LAUNCHER)
    adb("shell", "am", "start", "-W", "-n", APP)
    erros = []
    try:
        substituir(v1, v2, v3)
    except AssertionError as erro:
        erros.append(f"Pacote: {erro}")
    instalar(v1)
    try:
        for caso in (rotacao, morte_em_fundo, home_reseta, descartar_transitorios):
            adb("shell", "am", "start", "-W", "-n", APP)
            try:
                caso()
            except AssertionError as erro:
                msg = f"{caso.__name__}: {erro}"
                print(msg, flush=True)
                erros.append(msg)
    finally:
        adb("uninstall", PACOTE)
    assert not erros, "\n".join(erros)


if __name__ == "__main__":
    executar(*sys.argv[1:])
