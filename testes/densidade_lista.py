"""Confere o espaçamento das linhas e a preferência após reiniciar o launcher."""
from previa_android import APP, adb, aguardar_janela, centro, encontrar, instalar, texto, tocar


def menu():
    tocar(encontrar(lambda no: no.get("content-desc") == "Configurações", "menu do launcher"))


def abrir_inicio():
    adb("shell", "am", "start", "-W", "-n", APP)
    aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Launcher não voltou")


def escolher(rotulo):
    menu()
    tocar(texto("Densidade da lista"))
    tocar(texto(rotulo))


def intervalo():
    return centro(texto("Camera"))[1] - centro(texto("Calendar"))[1]


def executar():
    instalar()
    abrir_inicio()
    menu()
    tocar(texto("Todos os apps"))
    try:
        escolher("Padrão")
        padrao = intervalo()
        escolher("Compacta")
        compacta = intervalo()
        escolher("Espaçada")
        espacada = intervalo()
        assert 0 < compacta < padrao < espacada, (compacta, padrao, espacada)

        adb("shell", "am", "force-stop", APP.split("/")[0])
        abrir_inicio()
        menu()
        tocar(texto("Todos os apps"))
        assert intervalo() == espacada, "Densidade não persistiu"
    finally:
        escolher("Padrão")
    abrir_inicio()
    print(f"Densidades conferidas e preferência persistida: {compacta}, {padrao}, {espacada} px.")


if __name__ == "__main__":
    executar()
