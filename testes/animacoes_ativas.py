"""Valida os gestos do launcher com animações normais no Android 15; não mede FPS."""
from busca_favoritos_rolaveis import estado
from previa_android import APP, adb, aguardar_janela, arvore, capturar, centro, deslizar, encontrar, texto, tocar
import re

ESCALAS = ("window_animation_scale", "transition_animation_scale", "animator_duration_scale")


def conferir_inicio(etapa):
    try:
        encontrar(lambda n: n.get("content-desc", "").endswith(". Abrir alarmes"), etapa)
        nos = [n.attrib for n in arvore().iter("node")]
        assert not any(n.get("class") == "android.widget.EditText" for n in nos), "Campo de busca ficou na Home"
        assert not any(n.get("text") == "Todos os apps" for n in nos), "Lista de apps ficou aberta"
    except AssertionError:
        print([(n.get("package"), n.get("text"), n.get("content-desc"))
               for n in arvore().iter("node")][:55], flush=True)
        capturar("diagnostico-home-animacoes.png")
        raise


def executar():
    originais = [adb("shell", "settings", "get", "global", k).decode().strip() for k in ESCALAS]
    try:
        for chave in ESCALAS:
            adb("shell", "settings", "put", "global", chave, "1.0")
            assert float(adb("shell", "settings", "get", "global", chave)) == 1
        pacote = APP.split("/")[0]
        adb("shell", "am", "force-stop", pacote)
        adb("shell", "am", "start", "-W", "-n", APP)
        texto("FAVORITOS")
        _, raiz, _ = estado()
        escala = int(re.findall(r"\d+", adb("shell", "wm", "density").decode())[-1]) / 160
        x, y = (raiz[0] + raiz[2]) // 2, raiz[3] - round(14 * escala)
        deslizar(x, y, x, y - round(110 * escala), 450)
        eh_busca = lambda n: (n.get("content-desc") == "Pesquisar aplicativos"
                              and n.get("class") == "android.widget.EditText")
        tocar(encontrar(eh_busca, "busca pelo gesto inferior"))
        encontrar(lambda n: eh_busca(n) and n.get("focused") == "true", "busca com foco")
        adb("shell", "input", "text", "Chrome")
        encontrar(lambda n: eh_busca(n) and n.get("text") == "Chrome", "consulta escrita no campo")
        texto("Chrome")
        adb("shell", "input", "keyevent", "KEYCODE_ENTER")
        aguardar_janela(lambda j: "com.android.chrome/" in j, "Chrome não abriu pela busca")
        encontrar(lambda n: n.get("package") == "com.android.chrome", "Chrome no primeiro plano pela busca")
        adb("shell", "input", "keyevent", "KEYCODE_HOME")
        aguardar_janela(lambda j: pacote in j, "Home não voltou após abrir pela busca")
        conferir_inicio("relógio ao voltar da busca")
        regua = lambda letra: encontrar(lambda n: n.get("content-desc") == f"Ir para {letra}", f"régua {letra}")
        outra = next((n.get("content-desc")[len("Ir para "):]
                      for n in arvore().iter("node")
                      if n.get("content-desc", "").startswith("Ir para ")
                      and n.get("content-desc") != "Ir para C"), None)
        assert outra is not None, "Régua precisa de duas letras para o gesto"
        a, b = centro(regua(outra)), centro(regua("C"))
        deslizar(*a, *b, 420)
        texto("Todos os apps")
        tocar(texto("Chrome"))
        aguardar_janela(lambda j: "com.android.chrome/" in j, "Chrome não abriu pela régua")
        encontrar(lambda n: n.get("package") == "com.android.chrome", "Chrome no primeiro plano pela régua")
        adb("shell", "input", "keyevent", "KEYCODE_HOME")
        aguardar_janela(lambda j: pacote in j, "Home não voltou ao launcher")
        conferir_inicio("relógio ao voltar da régua")
        regua("C")
        capturar("08-inicio-com-animacoes.png")
        print("Animações em 1x: busca e foco, arraste de letras, abertura e retorno à Home conferidos.")
    finally:
        for chave, valor in zip(ESCALAS, originais):
            if valor == "null":
                adb("shell", "settings", "delete", "global", chave)
            else:
                adb("shell", "settings", "put", "global", chave, valor)


if __name__ == "__main__":
    executar()
