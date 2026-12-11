"""Fluxo ponta a ponta, navegação, escala e capturas reais no AVD Android 15."""
import re

from previa_android import (CAPTURAS, APP, adb, abrir_configuracoes, aguardar_janela,
                            arvore, capturar, deslizar, encontrar, instalar,
                            sair_configuracoes, texto, tocar, voltar)

CATEGORIAS = {
    "Aparência": ("02-aparencia", ("Densidade da lista", "Papel de parede", "Oculto · Aplica no Início", "Mostrar",
                                  "Pacote de ícones", "Ícones do Android", "Widget do Início")),
    "Apps e favoritos": ("03-apps-e-favoritos", ("Editar favoritos", "Grupos de favoritos", "Apps ocultos")),
    "Gestos": ("04-gestos", ("Como usar os gestos", "Lado da régua", "Direita")),
    "Sistema": ("05-sistema", ("Escolher tela inicial padrão", "Atualizações",
                              "Backup local", "Sobre esta prévia")),
}


def raiz():
    texto("Configurações")
    texto("Ajustes do Launcher")


def botao(rotulo):
    return encontrar(lambda n: n.get("text", "").casefold() == rotulo.casefold(), rotulo)


def pela_barra():
    tocar(encontrar(lambda n: n.get("content-desc") == "Voltar", "voltar da barra"))


def buscar_rolando(rotulo, cima=False):
    for _ in range(7):
        ar = arvore()
        item = next((n.attrib for n in ar.iter("node") if n.get("text") == rotulo), None)
        vis = next(n.attrib for n in ar.iter("node") if n.get("class") == "android.widget.ScrollView")
        a, b, c, d = map(int, re.findall(r"\d+", vis["bounds"]))
        if item is not None:
            _, y1, _, y2 = map(int, re.findall(r"\d+", item["bounds"]))
            if y1 >= b + 1 and y2 <= d - 1 and y2 > y1:
                return item
        x = (a + c) // 2
        inicio, fim = b+(d-b)*4//5, b+(d-b)//5
        deslizar(x, fim if cima else inicio, x, inicio if cima else fim, duracao=390)
    raise AssertionError(f"Opção não alcançada com a janela rolável: {rotulo}")


def executar():
    assert adb("shell", "getprop", "ro.kernel.qemu").strip() == b"1", "Use apenas um AVD"
    instalar()
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("PARA COMEÇAR")
    CAPTURAS.mkdir(exist_ok=True)
    abrir_configuracoes()
    raiz()
    for categoria in CATEGORIAS:
        encontrar(lambda n: n.get("text") == categoria, f"categoria {categoria}", segundos=5)
    for rotulo in ("Atalhos", "Todos os apps", "Pesquisar aplicativos"):
        texto(rotulo)
    capturar("configuracoes-01-raiz.png")
    for n, (categoria, (slug, opcoes)) in enumerate(CATEGORIAS.items()):
        tocar(texto(categoria))
        texto(categoria)
        for rotulo in opcoes:
            texto(rotulo)
        if categoria == "Apps e favoritos":
            assert not any(no.get("text") == "Restaurar sugestões ocultas" for no in arvore().iter("node"))
        capturar(f"configuracoes-{slug}.png")
        (pela_barra if n % 2 == 0 else voltar)()
        raiz()
    tocar(texto("Todos os apps"))
    texto("Todos os apps")
    abrir_configuracoes("Gestos")
    texto("Direita")
    tocar(texto("Lado da régua"))
    tocar(texto("Esquerda"))
    texto("Esquerda")
    sair_configuracoes()
    texto("Todos os apps")

    adb("shell", "am", "force-stop", APP.split("/")[0])
    adb("shell", "am", "start", "-W", "-n", APP)
    texto("PARA COMEÇAR")
    abrir_configuracoes("Gestos")
    texto("Esquerda")
    voltar()
    raiz()
    tocar(texto("Aparência"))
    tocar(texto("Densidade da lista"))
    tocar(texto("Espaçada"))
    texto("Espaçada")
    voltar()
    raiz()
    tocar(texto("Sistema"))
    tocar(texto("Backup local"))
    tocar(texto("Importar backup"))
    aguardar_janela(lambda j: "documentsui" in j.lower(), "seletor nativo de arquivos")
    voltar()
    texto("Sobre esta prévia")  # O seletor devolve a mesma página, não o Início.
    tocar(texto("Atualizações"))
    encontrar(lambda n: "Versão instalada:" in n.get("text", ""), "versão instalada")
    botao("Verificar")
    voltar()
    texto("Sobre esta prévia")
    pela_barra()
    raiz()
    tocar(texto("Pesquisar aplicativos"))
    campo = encontrar(lambda n: n.get("class") == "android.widget.EditText" and
                      n.get("content-desc") == "Pesquisar aplicativos", "campo de busca")
    tocar(campo)
    adb("shell", "input", "text", "chrome")
    texto("chrome")
    voltar()  # Fecha só o IME.
    abrir_configuracoes("Sistema")
    sair_configuracoes()
    texto("chrome")
    texto("Chrome")
    print("Categorias, Voltar em ambas as formas, procura preservada, preferências e seletor nativo OK.", flush=True)

    densidade = int(re.findall(r"\d+", adb("shell", "wm", "density").decode())[-1])
    original = adb("shell", "settings", "get", "system", "font_scale").decode().strip()
    dp = lambda n: round(n * densidade / 160)
    try:
        adb("shell", "settings", "put", "system", "font_scale", "2.0")
        adb("shell", "wm", "size", f"{dp(340)}x{dp(455)}")
        adb("shell", "am", "force-stop", APP.split("/")[0])
        adb("shell", "am", "start", "-W", "-n", APP)
        abrir_configuracoes()
        raiz()
        # A última opção dos atalhos fica abaixo da dobra e deve aparecer por rolagem.
        buscar_rolando("Pesquisar aplicativos")
        tocar(buscar_rolando("Sistema", cima=True))
        tocar(buscar_rolando("Sobre esta prévia"))
        texto("Prévia 0.1")
        voltar()
        buscar_rolando("Sobre esta prévia")
        pela_barra()
        # O ajuste volta à posição de rolagem da categoria que tinha sido aberta.
        texto("Sistema")
        buscar_rolando("Configurações", cima=True)
        raiz()
        print("Tela compacta ~340×455 dp e fonte 200%: rolagem, seleção e retorno confirmados.", flush=True)
    finally:
        adb("shell", "wm", "size", "reset")
        if original == "null":
            adb("shell", "settings", "delete", "system", "font_scale")
        else:
            adb("shell", "settings", "put", "system", "font_scale", original)


if __name__ == "__main__":
    executar()
