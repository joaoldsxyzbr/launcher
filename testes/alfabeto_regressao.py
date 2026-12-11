"""Regressão da régua por limites reais, nos dois lados da tela.

Importe testar_indice nas verificações do emulador depois de executar a prévia.
O aparelho deve estar na tela inicial do Launcher, sem diálogo aberto.
"""
import re
import subprocess
import time

from previa_android import APP, adb, arvore, capturar, centro, deslizar, texto, tocar


def letras():
    return [no.attrib for no in arvore().iter("node")
            if no.get("content-desc", "").startswith("Ir para ")]


def limites(no):
    return tuple(map(int, re.findall(r"\d+", no["bounds"])))


def testar_lado_indice():
    itens = letras()
    assert len(itens) >= 3, "Índice insuficiente para testar arrasto"
    ox, oy, fx, _ = limites(itens[0])
    fim_indice = limites(itens[-1])[3]
    x = (ox + fx) // 2
    inicio = (oy + limites(itens[0])[3]) // 2
    # Procura uma borda interna em que a antiga divisão proporcional selecionava
    # outra letra. Não usa o último grupo: ListView pode mostrar itens anteriores
    # quando não há linhas suficientes para preencher a tela após o grupo.
    candidatos = []
    for i, item in enumerate(itens[1:4], start=1):
        _, topo, _, base = limites(item)
        for y in (topo, base - 1):
            previsao_antiga = int((y - oy) * len(itens) / (fim_indice - oy))
            candidatos.append((previsao_antiga != i, y, item["text"]))
    _, destino, esperada = max(candidatos, key=lambda item: item[0])
    deslizar(x, inicio, x, destino, duracao=650)
    texto("Todos os apps")
    titulos = [no.get("text") for no in arvore().iter("node")
               if len(no.get("text", "")) == 1 and not no.get("content-desc")]
    assert titulos and titulos[0] == esperada, f"Esperava {esperada}, recebeu {titulos}"
    adb("shell", "am", "start", "-W", "-n", APP)


def testar_indice():
    arv = arvore()
    assert not any(no.get("text") == "LAUNCHER" for no in arv.iter("node")), "Marca de protótipo ainda visível"
    escala = int(re.findall(r"\d+", adb("shell", "wm", "density").decode())[-1]) / 160
    for item in letras():
        esquerda, topo, direita, base = limites(item)
        assert direita - esquerda >= round(48 * escala) - 1, "Alvo lateral estreito"
        assert 0 < base - topo <= round(36 * escala) + 2, "Régua não está compacta"
    testar_lado_indice()
    anterior = limites(letras()[0])[0]
    menu = next(no.attrib for no in arvore().iter("node") if no.get("content-desc") == "Configurações")
    tocar(menu)
    opcoes = {no.get("text") for no in arvore().iter("node")}
    lado = "Índice à esquerda" if "Índice à esquerda" in opcoes else "Índice à direita"
    tocar(texto(lado))
    assert limites(letras()[0])[0] != anterior, "Régua não mudou de lado"
    testar_lado_indice()
    inicial_alvo = letras()[1]
    x, y = centro(inicial_alvo)
    # Guarda a prova da letra ampliada enquanto o dedo ainda está na régua.
    toque = subprocess.Popen(["adb", "shell", "input", "swipe", str(x), str(y),
                              str(x), str(y), "2500"])
    try:
        time.sleep(1.0)
        capturar("07-letra-ampliada.png")
    finally:
        assert toque.wait(timeout=8) == 0, "Não foi possível manter o toque na régua"
    texto("Todos os apps")
    grupos_visiveis = [no.get("text") for no in arvore().iter("node")
                       if len(no.get("text", "")) == 1 and not no.get("content-desc")]
    assert grupos_visiveis and grupos_visiveis[0] == inicial_alvo["text"], (
        f"Toque parado na letra {inicial_alvo['text']} não saltou: {grupos_visiveis}")
    print("Limites reais e toque direto na régua conferidos.", flush=True)


if __name__ == "__main__":
    testar_indice()
