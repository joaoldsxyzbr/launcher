"""Exercita edição em lote e sugestões. Execute após previa_android.py."""
from previa_android import APP, adb, abrir_configuracoes, sair_configuracoes, arvore, capturar, centro, deslizar, encontrar, texto, tocar, voltar




def acao(valor):
    tocar(encontrar(lambda n: n.get("text", "").casefold() == valor.casefold(), valor))


def segurar(no):
    x, y = centro(no)
    deslizar(x, y, x, y, duracao=850)


def abrir_busca():
    abrir_configuracoes()
    acao("Pesquisar aplicativos")
    texto("SUGESTÕES")


def executar():
    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")
    abrir_configuracoes("Apps e favoritos")
    acao("Editar favoritos")
    capturar("07-editar-favoritos.png")
    for nome in ("Camera", "Chrome"):
        assert texto(nome).get("checked") == "true"
        acao(nome)
    acao("Cancelar")
    sair_configuracoes()
    texto("FAVORITOS")
    abrir_configuracoes("Apps e favoritos")
    acao("Editar favoritos")
    for nome in ("Camera", "Chrome"):
        assert texto(nome).get("checked") == "true", "Cancelar alterou os favoritos"
        acao(nome)
    acao("Salvar")
    sair_configuracoes()
    try:
        texto("PARA COMEÇAR")
    except AssertionError as erro:
        visiveis = [no.get("text") for no in arvore().iter("node") if no.get("text")]
        raise AssertionError(f"Esperava a tela sem favoritos, visível: {visiveis}") from erro
    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("PARA COMEÇAR")
    abrir_configuracoes("Apps e favoritos")
    acao("Editar favoritos")
    for nome in ("Camera", "Chrome"):
        assert texto(nome).get("checked") == "false"
        acao(nome)
    acao("Salvar")
    sair_configuracoes()
    texto("FAVORITOS")

    abrir_busca()
    segurar(texto("Chrome"))
    acao("Ocultar da busca vazia")
    texto("SUGESTÕES")
    assert not any(n.get("text") == "Chrome" for n in arvore().iter("node")), "Chrome segue sugerido"
    campo = encontrar(lambda n: n.get("class") == "android.widget.EditText", "campo de busca")
    tocar(campo)
    adb("shell", "input", "text", "chrome")
    texto("Chrome")
    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")
    abrir_busca()
    assert not any(n.get("text") == "Chrome" for n in arvore().iter("node")), "Ocultação não persistiu"
    abrir_configuracoes("Apps e favoritos")
    acao("Restaurar sugestões ocultas")
    capturar("08-restaurar-sugestoes.png")
    acao("Chrome")
    acao("Restaurar")
    sair_configuracoes()
    texto("Chrome")
    voltar()
    print("Favoritos em lote; cancelar, salvar e persistir; ocultar e restaurar recentes conferidos.")


if __name__ == "__main__":
    executar()
