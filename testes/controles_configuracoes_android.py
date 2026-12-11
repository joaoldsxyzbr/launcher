"""Aceitação do refinamento: seleção real, cancelamento, captura e persistência."""
from previa_android import (APP, CAPTURAS, adb, abrir_configuracoes, capturar,
                            encontrar, sair_configuracoes, texto, tocar, voltar)

PACOTE = APP.split("/")[0]


def categoria(nome):
    texto(nome)
    encontrar(lambda n: n.get("content-desc") == "Voltar", "barra de navegação")


def capturar_estado():
    categoria("Aparência")
    texto("Densidade da lista")
    texto("Espaçada")
    texto("Ícones do Android")
    data = adb("exec-out", "screencap", "-p")
    assert data.startswith(b"\x89PNG\r\n\x1a\n"), "Captura não é PNG"
    assert tuple(int.from_bytes(data[i:i+4], "big") for i in (16, 20)) == (1080, 2400), (
        "Resolução precisa ser a mesma da prévia anterior")
    (CAPTURAS / "configuracoes-06-aparencia-densidade-alterada.png").write_bytes(data)


def iniciar():
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("PARA COMEÇAR")


def executar():
    assert adb("shell", "getprop", "ro.kernel.qemu").strip() == b"1", "Use apenas um AVD"
    adb("shell", "pm", "clear", PACOTE)
    iniciar()
    abrir_configuracoes("Gestos")
    categoria("Gestos")
    texto("Direita")
    tocar(texto("Lado da régua"))
    texto("Esquerda")
    voltar()
    categoria("Gestos")
    texto("Direita")
    tocar(texto("Lado da régua"))
    tocar(texto("Esquerda"))
    categoria("Gestos")
    texto("Esquerda")
    sair_configuracoes()
    abrir_configuracoes("Aparência")
    texto("Padrão")
    tocar(texto("Densidade da lista"))
    tocar(texto("Espaçada"))
    texto("Espaçada")
    tocar(texto("Pacote de ícones"))
    texto("Usar ícones do Android")
    voltar()
    categoria("Aparência")
    texto("Ícones do Android")
    adb("shell", "am", "force-stop", PACOTE)
    iniciar()
    abrir_configuracoes("Aparência")
    capturar_estado()
    sair_configuracoes()
    abrir_configuracoes("Gestos")
    texto("Esquerda")
    print("Lado: cancelar sem mudança; mudança para Esquerda e Densidade Espaçada persistiram após reinício. PNG 1080×2400.", flush=True)


if __name__ == "__main__":
    executar()
