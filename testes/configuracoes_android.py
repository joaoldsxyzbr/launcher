"""Exercita a janela de Configurações pelo botão real do Launcher (AVD apenas)."""
from previa_android import CAPTURAS, APP, adb, encontrar, instalar, texto, tocar

def raiz():
    tocar(encontrar(lambda n: n.get("content-desc") == "Configurações", "abrir Configurações"))
    texto("Configurações")

def executar():
    instalar()
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("PARA COMEÇAR")
    CAPTURAS.mkdir(exist_ok=True)
    raiz()
    for categoria in ("Aparência", "Apps e favoritos", "Gestos", "Sistema"):
        encontrar(lambda n: n.get("text") == categoria, f"categoria {categoria}", segundos=5)
    texto("Atalhos")
    texto("Todos os apps")
    texto("Pesquisar aplicativos")

if __name__ == "__main__":
    executar()
