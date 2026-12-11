"""Atualização real do APK em AVD descartável, com release local só no APK de teste."""
from pathlib import Path
import subprocess
import time

from previa_android import APP, adb, capturar, encontrar, texto, tocar

PACOTE = APP.split("/")[0]

def botao(rotulo):
    return encontrar(lambda n: n.get("text", "").casefold() == rotulo.casefold(), rotulo)

def versao(n):
    return f"versionCode={n} ".encode() in adb("shell", "dumpsys", "package", PACOTE)

def instrumentar():
    return subprocess.Popen(["adb", "shell", "am", "instrument", "-w", "-e",
                             "instalacaoCompleta", "1",
                             f"{PACOTE}.test/br.com.joaolds.launcher.WallpaperFixture"],
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT)

def executar():
    Path("capturas").mkdir(exist_ok=True)
    adb("install", "-r", "app/build/outputs/apk/debug/app-debug.apk")
    adb("install", "-t", "-r", "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk")
    assert versao(1), "Pré-requisito: v1 instalada"
    # Ambiente de teste descartável; equivale a o testador permitir essa fonte no Android.
    # Não altera, ignora ou desabilita o Play Protect.
    adb("shell", "cmd", "appops", "set", PACOTE, "REQUEST_INSTALL_PACKAGES", "allow")
    processo = instrumentar()
    try:
        botao("Verificar")
        tocar(botao("Verificar"))
        tocar(botao("Baixar e verificar"))
        texto("Atualização verificada")
        capturar("atualizacao-local-verificada.png")
        assert versao(1), "Não deve instalar ao baixar"
        tocar(botao("Abrir instalador"))
        instalar = encontrar(lambda n: n.get("text", "").casefold() in {"install", "update", "instalar", "atualizar"}
                             and n.get("package") != PACOTE, "confirmar no instalador Android")
        capturar("atualizacao-local-instalação-android.png")
        assert versao(1), "Não deve instalar antes da confirmação do Android"
        tocar(instalar)
        for _ in range(30):
            if versao(2):
                adb("shell", "am", "start", "-W", "-n", APP)
                encontrar(lambda n: n.get("package") == PACOTE and
                          n.get("text") in {"PARA COMEÇAR", "FAVORITOS"}, "home da v2")
                capturar("atualizacao-local-v2-iniciada.png")
                print("AVD: v1 → v2 instalada somente após confirmar no instalador do Android; v2 abriu a home.")
                return
            time.sleep(1)
        raise AssertionError("O Android não instalou a v2")
    except Exception:
        capturar("diagnostico-atualizacao-local.png")
        raise
    finally:
        processo.terminate()
        saida, _ = processo.communicate(timeout=15)
        print(saida.decode(errors="replace"))

if __name__ == "__main__":
    executar()
