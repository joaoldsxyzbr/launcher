"""Valida recarga sob mudança de pacote na sessão ativa de um AVD descartável."""
from previa_android import APP, adb, encontrar, texto, tocar

CHROME = "com.android.chrome"


def executar():
    nome_launcher = APP.split("/")[0]
    adb("shell", "am", "start", "-W", "-n", APP)
    pid = adb("shell", "pidof", nome_launcher).strip()
    assert pid, "Launcher não iniciou"
    tocar(encontrar(lambda no: no.get("content-desc") == "Configurações", "configurações"))
    tocar(texto("Pesquisar aplicativos"))
    campo = encontrar(lambda no: no.get("class") == "android.widget.EditText", "campo da busca")
    tocar(campo)
    adb("shell", "input", "text", "chrome")
    texto("Chrome")
    try:
        resposta = adb("shell", "pm", "disable-user", "--user", "0", CHROME).decode()
        assert "disabled-user" in resposta, resposta
        texto("Nenhum aplicativo encontrado.")
    finally:
        adb("shell", "pm", "enable", "--user", "0", CHROME)
    texto("Chrome")
    assert adb("shell", "pidof", nome_launcher).strip() == pid, "A recarga exigiu reiniciar"
    print("Mudança de pacote refletida na busca sem reiniciar o launcher.")


if __name__ == "__main__":
    executar()
