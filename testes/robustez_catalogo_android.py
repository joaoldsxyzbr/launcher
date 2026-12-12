"""Regressões reais de pacote e de ciclo de vida no AVD Android 15."""
import re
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


def tela_apps():
    tocar(encontrar(lambda n: n.get("content-desc") == "Ir para M", "índice M"))
    aguardar_lista("M", ancora="M")
    texto("Todos os apps")


def tem_apps():
    return any(n.get("text") == "Todos os apps" for n in arvore().iter("node"))


def verificar_ancora(contexto):
    assert tem_apps(), f"{contexto}: Apps não foi restaurado"
    aguardar_lista("M", ancora="M")
    print(f"{contexto}: Apps e âncora M preservados", flush=True)


def instalar(apk, substituir=False):
    assert b"Success" in adb("install", "--no-streaming", "-t", *(["-r"] if substituir else []), apk)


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
        antes = pid()
        instalar(v2, substituir=True)
        aguardar_lista(A2, sem=A1, ancora="M")
        assert pid() == antes, "upgrade reiniciou o Launcher"
        voltar()
        aguardar_lista(A2, sem=A1)
        tela_apps()
        instalar(v3, substituir=True)
        aguardar_lista(A3, sem=A2, ancora="M")
        voltar()
        assert not ({A1, A2, A3} & set(textos_visiveis_lista())), "favorito antigo virou outro componente"
        tela_apps()
    finally:
        assert b"Success" in adb("uninstall", PACOTE)
    assert pid() == antes, "remoção reiniciou o Launcher"
    assert A3 not in textos_visiveis_lista(), "componente removido ainda está visível"
    voltar()
    assert not ({A1, A2, A3} & set(textos_visiveis_lista())), "favorito removido segue visível"
    print("Pacote: instalação, upgrade com componente idêntico, troca de componente e remoção verificadas", flush=True)


def inclinacao():
    raiz = next(arvore().iter("node"))
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", raiz.get("bounds")))
    return x2 - x1 > y2 - y1


def rotacao():
    tela_apps()
    assert not inclinacao(), "pré-condição: tela em retrato"
    try:
        adb("shell", "wm", "user-rotation", "lock", "1")
        prazo = time.monotonic() + 20
        while not inclinacao():
            assert time.monotonic() < prazo, "Android não aplicou a rotação"
        verificar_ancora("Mudança de configuração")
    finally:
        adb("shell", "wm", "user-rotation", "lock", "0")
        prazo = time.monotonic() + 20
        while inclinacao():
            assert time.monotonic() < prazo, "Android não voltou a retrato"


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
    assert pid() and pid() != antes, f"PID não mudou de {antes!r}"
    verificar_ancora("Processo retomado pelo Voltar após am kill")


def home_reseta():
    tela_apps()
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    encontrar(lambda n: n.get("text") == "PARA COMEÇAR", "Home deve reabrir Início")
    assert not tem_apps(), "Home manteve lista apesar do reset deliberado"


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
        for caso in (rotacao, morte_em_fundo, home_reseta):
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
