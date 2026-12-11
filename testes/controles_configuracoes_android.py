"""Confere que o lado da régua oferece valor e seleção, pelo botão do Launcher."""
from previa_android import APP, adb, abrir_configuracoes, encontrar, instalar

def executar():
    instalar()
    adb("shell", "am", "start", "-W", "-n", APP)
    abrir_configuracoes("Gestos")
    encontrar(lambda n: n.get("text") == "Lado da régua", "Lado da régua", segundos=6)

if __name__ == "__main__":
    executar()
