"""Valida papel de parede no Android 14+ isoladamente, com um wallpaper laranja definido no AVD."""
import time
from io import BytesIO
from subprocess import CalledProcessError, TimeoutExpired

from PIL import Image

from previa_android import APP, CAPTURAS, adb, abrir_configuracoes, sair_configuracoes, capturar, encontrar, instalar, texto, tocar




def inicio():
    encontrar(lambda n: n.get("text") in {"PARA COMEÇAR", "FAVORITOS"}, "início do launcher")


def reiniciar():
    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    inicio()


def amostra():
    # PNG evita transferir mais de 10 MiB de framebuffer cru em cada amostra.
    for tentativa in range(3):
        try:
            dados = adb("exec-out", "screencap", "-p")
            with Image.open(BytesIO(dados), formats=["PNG"]) as imagem:
                rgb = imagem.convert("RGB")  # carrega toda a imagem; PNG incompleto falha.
            largura, altura = rgb.size
            return [rgb.getpixel((largura * px // 100, altura * py // 100))
                    for py in (73, 78, 83, 88) for px in (46, 54, 62, 70)]
        except (OSError, CalledProcessError, TimeoutExpired) as erro:
            if tentativa == 2:
                raise RuntimeError("Sem captura PNG válida do emulador") from erro
            time.sleep(2)


def aguardar_grafite():
    esperado = [(21, 21, 21)] * 16  # #151515 dos recursos do tema.
    for _ in range(12):
        observado = amostra()
        if observado == esperado:
            return observado
        time.sleep(0.25)
    raise AssertionError(f"Fundo grafite não estabilizou: {observado}")


def executar():
    if int(adb("shell", "getprop", "ro.build.version.sdk")) < 34:
        return
    CAPTURAS.mkdir(exist_ok=True)
    instalar()
    apk_testes = "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
    adb("install", "--no-streaming", "-t", "-r", apk_testes)
    resultado = adb("shell", "am", "instrument", "-w",
                    "br.com.joaolds.launcher.test/br.com.joaolds.launcher.WallpaperFixture")
    assert b"WALLPAPER_FIXTURE_OK" in resultado and b"INSTRUMENTATION_CODE: -1" in resultado, resultado.decode()
    print(resultado.decode(), flush=True)
    # A imagem do Pixel pode deixar um ANR do launcher padrão sobre a nossa janela.
    antigo = adb("shell", "cmd", "package", "resolve-activity", "--brief",
                 "-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME")
    perfil = adb("shell", "cmd", "package", "set-home-activity", "--user", "0", APP)
    assert b"Success" in perfil, perfil
    if b"com.google.android.apps.nexuslauncher/" in antigo:
        adb("shell", "am", "force-stop", "com.google.android.apps.nexuslauncher")
    reiniciar()
    base = aguardar_grafite()
    abrir_configuracoes("Aparência")
    tocar(texto("Mostrar papel de parede"))
    texto("Ocultar papel de parede")
    sair_configuracoes()
    inicio()
    for _ in range(20):
        com_papel = amostra()
        if com_papel != base:
            break
        time.sleep(0.25)
    if com_papel == base:
        capturar("diagnostico-papel-de-parede.png")
        print(f"Pixels fundo antes={base}; depois={com_papel}", flush=True)
        prefs = adb("shell", "run-as", APP.split("/")[0], "ls", "shared_prefs").decode(errors="replace")
        for arquivo in prefs.splitlines():
            if arquivo.endswith(".xml"):
                dados = adb("shell", "run-as", APP.split("/")[0], "cat", f"shared_prefs/{arquivo}").decode(errors="replace")
                for linha in dados.splitlines():
                    if "mostrar_papel_de_parede" in linha:
                        print(linha.strip(), flush=True)
        for linha in adb("shell", "dumpsys", "window", APP.split("/")[0]).decode(errors="replace").splitlines():
            if any(s in linha for s in ("Wallpaper", "wallpaper", "SHOW_WALLPAPER", "mCurrentFocus", "mAttrs", "mHasSurface", "TRANSLUCENT", "mSurfaceShown")):
                print(linha.strip(), flush=True)
        for linha in adb("shell", "dumpsys", "wallpaper").decode(errors="replace").splitlines():
            if any(s in linha.lower() for s in ("wallpaper component", "wallpaper file", "wallpaper id", "wallpaper target", "mwallpapertarget")):
                print(linha.strip(), flush=True)
        raise AssertionError("Ativar não deixou o wallpaper visível no AVD")
    assert sum(r > g > b for r, g, b in com_papel) >= 12, com_papel
    assert max(max(rgb) for rgb in com_papel) <= 62, "Fundo claro demais sob o texto"
    capturar("07-papel-de-parede.png")
    reiniciar()
    assert amostra() != base, "Papel de parede não persistiu"
    abrir_configuracoes("Aparência")
    tocar(texto("Ocultar papel de parede"))
    texto("Mostrar papel de parede")
    sair_configuracoes()
    inicio()
    aguardar_grafite()
    reiniciar()
    aguardar_grafite()
    print("Papel de parede, contraste de fundo e persistência conferidos.", flush=True)


if __name__ == "__main__":
    executar()
