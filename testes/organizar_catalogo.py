"""Verifica apelidos e apps ocultos após previa_android.py no mesmo emulador."""
from previa_android import APP, adb, abrir_configuracoes, sair_configuracoes, arvore, centro, deslizar, encontrar, texto, tocar

APELIDO = "Navegador Teste"


def carregar_inicio():
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")




def botao(nome):
    return encontrar(lambda n: n.get("class") == "android.widget.Button"
                     and n.get("text", "").casefold() == nome.casefold(), nome)


def toque_longo(nome):
    x, y = centro(texto(nome))
    deslizar(x, y, x, y, 850)


def buscar(termo):
    abrir_configuracoes()
    tocar(texto("Pesquisar aplicativos"))
    tocar(encontrar(lambda n: n.get("class") == "android.widget.EditText", "campo de pesquisa"))
    adb("shell", "input", "text", termo)


def executar():
    carregar_inicio()
    toque_longo("Chrome")
    tocar(texto("Renomear no launcher"))
    tocar(botao("Salvar"))
    botao("Salvar")  # O diálogo não foi fechado por um apelido vazio.
    campo = encontrar(lambda n: n.get("class") == "android.widget.EditText", "campo do apelido")
    tocar(campo)
    adb("shell", "input", "text", APELIDO.replace(" ", "%s"))
    tocar(botao("Salvar"))
    texto(APELIDO)
    adb("shell", "am", "force-stop", APP.split("/")[0])
    carregar_inicio()
    texto(APELIDO)
    buscar("chrome")
    texto(APELIDO)
    carregar_inicio()
    toque_longo(APELIDO)
    tocar(texto("Ocultar do launcher"))
    tocar(botao("Ocultar"))
    texto("FAVORITOS")
    assert not any(no.get("text") == APELIDO for no in arvore().iter("node")), "App oculto na home"
    adb("shell", "am", "force-stop", APP.split("/")[0])
    carregar_inicio()
    assert not any(no.get("text") == APELIDO for no in arvore().iter("node")), "Ocultação não persistiu"
    assert adb("shell", "pm", "path", "com.android.chrome").startswith(b"package:"), "App não está instalado"
    for termo in ("navegador", "chrome"):
        buscar(termo)
        texto("Nenhum aplicativo encontrado.")
        carregar_inicio()
    abrir_configuracoes("Apps e favoritos")
    tocar(texto("Apps ocultos"))
    tocar(texto(APELIDO))
    sair_configuracoes()
    texto(APELIDO)
    toque_longo(APELIDO)
    tocar(texto("Renomear no launcher"))
    tocar(botao("Remover apelido"))
    texto("Chrome")


if __name__ == "__main__":
    executar()
