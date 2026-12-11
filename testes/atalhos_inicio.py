"""Exercita os atalhos da tela inicial no emulador Google APIs já iniciado."""
from previa_android import APP, adb, aguardar_janela, encontrar, instalar, tocar


def inicio():
    adb("shell", "am", "start", "-W", "-n", APP)
    aguardar_janela(lambda janela: APP.split("/")[0] in janela, "Launcher não voltou")


def abrir_atalho(rotulo, pacotes):
    no = encontrar(lambda no: no.get("clickable") == "true"
                   and no.get("content-desc", "").endswith(rotulo), rotulo)
    tocar(no)
    aguardar_janela(lambda janela: any(f"{p}/" in janela for p in pacotes), rotulo)


def executar():
    instalar()
    inicio()
    abrir_atalho("Abrir alarmes", ("com.google.android.deskclock", "com.android.deskclock"))
    inicio()
    abrir_atalho("Abrir agenda", ("com.google.android.calendar", "com.android.calendar"))
    inicio()
    print("Relógio abriu os alarmes e data abriu a agenda, sem sair do fluxo de Início.")


if __name__ == "__main__":
    executar()
