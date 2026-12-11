"""Baseline do laboratório: sem mudanças no APK de produção."""
import json
import re
import runpy
import time
from pathlib import Path
from statistics import median

PASTA = Path(__file__).resolve().parent
PACOTE = "br.com.joaolds.launcher"
NAV = "com.android.internal.systemui.navbar."
MODOS = {"gestos": NAV + "gestural", "tres_botoes": NAV + "threebutton"}


def marcas(dado):
    def numero(regex):
        valores = re.findall(regex, dado.replace("\r", ""), re.M)
        if len(valores) != 1:
            raise ValueError("Resultado ausente ou duplicado da fixture")
        return int(valores[0])

    if numero(r"^INSTRUMENTATION_CODE: (-?\d+)$") != -1:
        raise ValueError("Fixture de abertura falhou")
    valores = {nome: numero(r"^INSTRUMENTATION_RESULT: " + nome + r"=(\d+)$")
               for nome in ("nomes_us", "icones_us", "linhas")}
    if not 0 < valores["nomes_us"] <= valores["icones_us"] or valores["linhas"] < 1:
        raise ValueError("Marcos fora de ordem ou coorte sem apps")
    return valores


def resumir_gestos(amostras):
    if not amostras or any(not 0 < a["frames"] or not 0 <= a["janky_frames"] <= a["frames"]
                           or not 0 < a["p95_ms"] for a in amostras):
        raise ValueError("Janela sem frames válidos")
    total = sum(a["frames"] for a in amostras)
    jank = sum(a["janky_frames"] for a in amostras)
    return dict(amostras=amostras, total_frames=total, janky_frames=jank,
                janky_percent=round(100 * jank / total, 2),
                mediana_p95_ms=median(a["p95_ms"] for a in amostras))


def retorno_home(acao, tecla, esperar):
    if acao is not None:
        acao()
        if esperar(4):
            return "navegacao"
    tecla()
    if not esperar(10):
        raise AssertionError("Home não voltou nem por KEYCODE_HOME")
    return "keyevent"


def executar():
    from previa_android import (APP, adb, aguardar_janela, arvore, centro, deslizar,
                                 encontrar, instalar, texto, tocar, voltar)

    def shell(*args):
        return adb("shell", *args).decode(errors="replace").replace("\r", "")

    assert "1" in shell("getprop", "ro.kernel.qemu").split(), "Use somente em AVD descartável"
    assert shell("getprop", "ro.build.version.sdk").strip() == "35", "Fixture calibrada para API 35"
    fluidez = runpy.run_path(str(PASTA / "medir-fluidez.py"))
    instalar()
    adb("install", "--no-streaming", "-t", "-r",
        "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk")
    ttid = fluidez["measure_startup"](shell, 5)
    medidas = []
    relatorio = {"android_api": 35, "ambiente": "avd", "ttid": ttid,
                 "marcos_desde_activity_oncreate": medidas}
    pasta_medicoes = Path("medicoes")
    pasta_medicoes.mkdir(exist_ok=True)
    def salvar():
        (pasta_medicoes / "interacao-api35.json").write_text(
            json.dumps(relatorio, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    salvar()
    for _ in range(5):
        dado = shell("am", "instrument", "-w", "-e", "fixture", "medir",
                     PACOTE + ".test/" + PACOTE + ".WallpaperFixture")
        try:
            medidas.append(marcas(dado))
            salvar()
        except ValueError as erro:
            raise AssertionError(dado) from erro

    print(json.dumps(relatorio, ensure_ascii=False), flush=True)

    antes = shell("cmd", "overlay", "list", "--user", "0", "android")
    overlays = set(re.findall(r"^\[[ x]\]\s+(" + re.escape(NAV) + r"[\w.]+)$", antes, re.M))
    ativos = re.findall(r"^\[x\]\s+(" + re.escape(NAV) + r"[\w.]+)$", antes, re.M)
    medir_modos = {chave: valor for chave, valor in MODOS.items() if valor in overlays}
    alterar_overlay = bool(medir_modos) and len(ativos) == 1
    original = ativos[0] if alterar_overlay else None
    assert "Success" in shell("cmd", "package", "set-home-activity", "--user", "0", APP)

    def overlay(alvo):
        shell("cmd", "overlay", "enable-exclusive", "--user", "0", "--category", alvo)
        time.sleep(1)
        eh_ativo = re.search(r"^\[x\]\s+" + re.escape(alvo) + r"$",
                            shell("cmd", "overlay", "list", "--user", "0", "android"), re.M)
        assert eh_ativo, f"Overlay não ativo: {alvo}"

    def tamanho_tela():
        w, h = re.findall(r"(\d+)x(\d+)", shell("wm", "size"))[-1]
        return int(w), int(h)

    def home(modo):
        w, h = tamanho_tela()
        densidade = int(re.findall(r"\d+", shell("wm", "density"))[-1])
        dp = lambda n: round(n * densidade / 160)

        def esperar(segundos):
            limite = time.monotonic() + segundos
            while time.monotonic() < limite:
                resumo = shell("dumpsys", "activity", "activities")
                if any(PACOTE + "/" in linha for linha in resumo.splitlines()
                       if "topResumedActivity=" in linha or "ResumedActivity:" in linha):
                    return True
                time.sleep(.15)
            return False

        acao = None
        if modo == "gestos":
            acao = lambda: deslizar(w // 2, h - dp(8), w // 2, h // 3, duracao=340)
        elif modo == "tres_botoes":
            # A barra do sistema não pertence à janela ativa retornada pelo UiAutomator.
            # No perfil Pixel vertical do AVD, Home está no centro, na faixa de 48 dp.
            acao = lambda: adb("shell", "input", "tap", str(w // 2), str(h - dp(24)))
        acionamento = retorno_home(acao, lambda: shell("input", "keyevent", "KEYCODE_HOME"), esperar)
        texto("PARA COMEÇAR")
        return acionamento

    def confirmar_ime():
        fim = time.monotonic() + 6
        while time.monotonic() < fim:
            if "mInputShown=true" in shell("dumpsys", "input_method"):
                return
            time.sleep(.12)
        raise AssertionError("A busca recebeu foco, mas o teclado do Android não apareceu")

    def esperar_busca():
        encontrar(lambda n: n.get("focused") == "true"
                  and n.get("class") == "android.widget.EditText"
                  and n.get("content-desc") == "Pesquisar aplicativos",
                  "busca focada sem tocar no campo", segundos=8)
        confirmar_ime()

    def janela(acao):
        shell("dumpsys", "gfxinfo", PACOTE, "reset")
        acao()
        time.sleep(.35)
        return fluidez["scroll_stats"](shell("dumpsys", "gfxinfo", PACOTE))

    def gesto_busca():
        # A Home segue o gesto da faixa de conteúdo, acima da navbar do sistema.
        w, h = tamanho_tela()
        deslizar(w // 2, h * 4 // 5, w // 2, h * 2 // 5)

    modos = medir_modos if alterar_overlay else {"keyevent": None}
    busca_por_modo = {}
    try:
        for modo, alvo in modos.items():
            if alvo:
                overlay(alvo)
            amostras, retornos = [], []
            for ciclo in range(3):
                shell("am", "start", "-W", "-a", "android.settings.SETTINGS")
                aguardar_janela(lambda janela: "com.android.settings/" in janela, "Configurações Android")
                retornos.append(home(modo))
                if "mInputShown=true" in shell("dumpsys", "input_method"):
                    raise AssertionError(f"IME já aberto antes do gesto ({modo}/{ciclo + 1})")
                amostras.append(janela(gesto_busca))
                try:
                    esperar_busca()
                except AssertionError as erro:
                    raise AssertionError(f"{modo}/{ciclo + 1}: {erro}") from erro
                shell("input", "text", "chrome")
                texto("chrome")
                texto("Chrome")
            busca_por_modo[modo] = dict(retornos_home=retornos, **resumir_gestos(amostras))
            relatorio["busca_por_modo"] = busca_por_modo
            salvar()
            print(f"PASS: {modo}: app → Home → busca focada + IME → texto e resultado (3 ciclos; Home: {retornos}).", flush=True)

        shell("am", "start", "-W", "-n", APP)
        texto("PARA COMEÇAR")
        letras = [n.attrib for n in arvore().iter("node")
                  if n.get("content-desc", "").startswith("Ir para ") and n.get("enabled") == "true"]
        assert len(letras) >= 4
        def regua():
            x, y = centro(letras[0])
            xf, yf = centro(letras[3])
            deslizar(x, y, xf, yf, duracao=550)
        indices = []
        for _ in range(3):
            indices.append(janela(regua))
            texto("Todos os apps")
        w, h = tamanho_tela()
        rolados = []
        for _ in range(3):
            tocar(letras[0])
            texto("Todos os apps")
            rolados.append(janela(lambda: deslizar(w // 2, h * 3 // 4, w // 2, h // 3, duracao=500)))
    finally:
        if original:
            overlay(original)

    relatorio.update(modos_nao_verificados=sorted(set(MODOS) - busca_por_modo.keys()),
                     regua=resumir_gestos(indices), rolagem=resumir_gestos(rolados))
    salvar()
    print(json.dumps(relatorio, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    executar()
