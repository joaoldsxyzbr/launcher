"""Valida criação e expansão de grupos após previa_android.py (emulador dedicado)."""
from previa_android import APP, adb, abrir_configuracoes, sair_configuracoes, arvore, centro, deslizar, encontrar, texto, tocar

NOME = "Meu Grupo"


def botao(nome):
    return encontrar(lambda n: n.get("class") == "android.widget.Button"
                     and n.get("text", "").casefold() == nome.casefold(), nome)


def home():
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("FAVORITOS")


def nomes_na_tela(nome):
    return [n for n in arvore().iter("node") if n.get("text") == nome]


def executar():
    home()
    abrir_configuracoes("Apps e favoritos")
    tocar(texto("Grupos de favoritos"))
    tocar(texto("Criar grupo"))
    campo = encontrar(lambda n: n.get("class") == "android.widget.EditText", "nome do grupo")
    tocar(campo)
    adb("shell", "input", "text", NOME.replace(" ", "%s"))
    tocar(botao("Continuar"))
    tocar(texto("Camera"))
    tocar(texto("Chrome"))
    tocar(botao("Salvar"))
    sair_configuracoes()
    texto(NOME)
    assert len(nomes_na_tela("Chrome")) == 1, "Grupo deve começar recolhido"
    tocar(texto(NOME))
    assert len(nomes_na_tela("Chrome")) == 2, "Chrome precisaria aparecer também dentro do grupo"
    tocar(texto(NOME))
    assert len(nomes_na_tela("Chrome")) == 1, "Grupo não recolheu"
    adb("shell", "am", "force-stop", APP.split("/")[0])
    home()
    x, y = centro(texto(NOME))
    deslizar(x, y, x, y, 850)
    tocar(texto("Excluir grupo"))
    tocar(botao("Excluir"))
    texto("Chrome")
    assert not nomes_na_tela(NOME), "Grupo não foi removido"


if __name__ == "__main__":
    executar()
