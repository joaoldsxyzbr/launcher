"""Valida papel de parede no Android 14+ após a prévia, com wallpaper padrão do AVD."""
import struct
import time

from previa_android import APP, adb, capturar, encontrar, texto, tocar


def menu():
    tocar(encontrar(lambda n: n.get("content-desc") == "Configurações", "configurações"))


def reiniciar():
    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")


def amostra():
    dados = adb("exec-out", "screencap")
    largura, altura, formato = struct.unpack_from("<III", dados)
    assert formato in (1, 2, 3), formato  # RGBA_8888, RGBX_8888 ou RGB_888.
    passo = 3 if formato == 3 else 4
    inicio = len(dados) - largura * altura * passo
    assert inicio in (12, 16), inicio
    return [tuple(dados[pos:pos + 3]) for pos in (
        inicio + (altura * py // 100 * largura + largura * px // 100) * passo
        for py in (73, 78, 83, 88) for px in (46, 54, 62, 70)
    )]


def executar():
    if int(adb("shell", "getprop", "ro.build.version.sdk")) < 34:
        return
    texto("FAVORITOS")
    base = amostra()
    menu()
    tocar(texto("Mostrar papel de parede"))
    time.sleep(1)
    com_papel = amostra()
    assert com_papel != base, "Ativar não deixou o wallpaper visível no AVD"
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
