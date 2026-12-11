"""Gestos da tela inicial quando os favoritos ultrapassam a altura disponível."""
import re
from xml.sax.saxutils import escape

from previa_android import APP, adb, arvore, centro, deslizar, encontrar, texto, voltar


def retangulo(no):
    return tuple(map(int, re.findall(r"\d+", no.get("bounds", ""))))


def app_visivel(no):
    # Linhas reais do ListView são clicáveis e têm um rótulo de app.
    return no.get("text", "") and no.get("class") == "android.widget.TextView"


def estado():
    arv = arvore()
    pais = {filho: pai for pai in arv.iter() for filho in pai}
    lista = next(no for no in arv.iter("node") if no.get("class") == "android.widget.ListView")
    raiz = pais[pais[lista]]
    nomes = [no.get("text") for no in lista.iter("node")
             if app_visivel(no) and no.get("text") != "FAVORITOS"]
    return retangulo(lista), retangulo(raiz), nomes


def popular_favoritos():
    pacote = APP.split("/")[0]
    bruto = adb("shell", "cmd", "package", "query-activities", "--components", "-a",
                "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER").decode()
    chaves = []
    for linha in bruto.splitlines():
        linha = linha.strip()
        if not re.fullmatch(r"[\w.$]+/[\w.$]+", linha):
            continue
        nome, classe = linha.split("/", 1)
        if nome == pacote:
            continue
        if classe.startswith(nome + "."):
            classe = classe[len(nome):]
        chaves.append(nome + "/" + classe)
    chaves = list(dict.fromkeys(chaves))
    assert len(chaves) >= 8, f"Catálogo insuficiente para preencher a tela: {bruto}"
    xml = '<map><string name="favoritos">' + escape("\n".join(chaves)) + '</string></map>'
    # Só no emulador de CI, no espaço privado do APK debug.
    adb("shell", "am", "force-stop", pacote)
    adb("shell", "run-as", pacote, "mkdir", "-p", "shared_prefs")
    import subprocess
    subprocess.run(["adb", "shell", "-T", "run-as", pacote, "tee", "shared_prefs/launcher.xml"],
                   input=xml.encode(), check=True, timeout=25, stdout=subprocess.DEVNULL)
    return len(chaves)


def executar():
    escala = int(re.findall(r"\d+", adb("shell", "wm", "density").decode())[-1]) / 160
    dp = lambda n: int(n * escala + .5)
    quantos = popular_favoritos()
    try:
        adb("shell", "wm", "size", f"{dp(340)}x{dp(455)}")
        adb("shell", "am", "start", "-W", "-n", APP)
        texto("FAVORITOS")
        lista, raiz, iniciais = estado()
        assert 1 <= len(iniciais) < quantos, (iniciais, quantos)
        x = (lista[0] + lista[2]) // 2
        y = lista[1] + (lista[3] - lista[1]) * 3 // 4
        deslizar(x, y, x, y - dp(85), duracao=520)
        _, _, rolados = estado()
        assert rolados != iniciais, "Deslizar no corpo não rolou os favoritos"
        assert not any(n.get("content-desc") == "Pesquisar aplicativos" for n in arvore().iter("node"))
        # Mede a raiz de conteúdo, que termina acima da barra de navegação.
        y = raiz[3] - dp(14)
        deslizar(x, y, x + dp(45), y - dp(22), duracao=400)
        assert not any(n.get("content-desc") == "Pesquisar aplicativos" for n in arvore().iter("node"))
        deslizar(x, y, x, y - dp(110), duracao=530)
        encontrar(lambda n: n.get("content-desc") == "Pesquisar aplicativos"
                  and n.get("class") == "android.widget.EditText", "busca pela faixa inferior")
        print("Favoritos roláveis: corpo rola, diagonal não pesquisa, faixa inferior abre busca.", flush=True)
    finally:
        adb("shell", "wm", "size", "reset")


if __name__ == "__main__":
    executar()
