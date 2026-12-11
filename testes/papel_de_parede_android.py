"""Valida papel de parede no Android 14+ isoladamente, com o wallpaper padrão do AVD."""
import struct
import time

from previa_android import APP, CAPTURAS, adb, capturar, encontrar, instalar, texto, tocar


def menu():
    tocar(encontrar(lambda n: n.get("content-desc") == "Configurações", "configurações"))


def inicio():
    encontrar(lambda n: n.get("text") in {"PARA COMEÇAR", "FAVORITOS"}, "início do launcher")


def reiniciar():
    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    inicio()


def amostra():
    dados = adb("exec-out", "screencap")
    largura, altura, formato = struct.unpack_from("<III", dados)
    assert formato in (1, 2, 3), formato  # RGBA_8888, RGBX_8888 ou RGB_888.
    passo = 3 if formato == 3 else 4
    inicio = len(dados) - largura * altura * passo
    assert inicio in (12, 16), f"Captura ADB incompleta: {largura}x{altura}, formato {formato}, {len(dados)} bytes"
    return [tuple(dados[pos:pos + 3]) for pos in (
        inicio + (altura * py // 100 * largura + largura * px // 100) * passo
        for py in (73, 78, 83, 88) for px in (46, 54, 62, 70)
    )]


def executar():
    if int(adb("shell", "getprop", "ro.build.version.sdk")) < 34:
        return
    CAPTURAS.mkdir(exist_ok=True)
    instalar()
    # A imagem do Pixel pode deixar um ANR do launcher padrão sobre a nossa janela.
    antigo = adb("shell", "cmd", "package", "resolve-activity", "--brief",
                 "-a", "android.intent.action.MAIN", "-c", "android.intent.category.HOME")
    perfil = adb("shell", "cmd", "package", "set-home-activity", "--user", "0", APP)
    assert b"Success" in perfil, perfil
    if b"com.google.android.apps.nexuslauncher/" in antigo:
        adb("shell", "am", "force-stop", "com.google.android.apps.nexuslauncher")
    reiniciar()
    base = amostra()
    menu()
    tocar(texto("Mostrar papel de parede"))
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
    assert max(max(rgb) for rgb in com_papel) <= 62, "Fundo claro demais sob o texto"
    capturar("07-papel-de-parede.png")
    reiniciar()
    assert amostra() != base, "Papel de parede não persistiu"
    menu()
    tocar(texto("Ocultar papel de parede"))
    time.sleep(1)
    assert amostra() == base, "Desativar não restaurou o fundo original"
    reiniciar()
    assert amostra() == base, "Fundo original não persistiu"
    print("Papel de parede, contraste de fundo e persistência conferidos.", flush=True)


if __name__ == "__main__":
    executar()
