"""Teste do gesto e do fallback, sem habilitar acessibilidade por ADB."""
import argparse
import re

from previa_android import APP, adb, arvore, capturar, deslizar, encontrar, tocar, voltar, CAPTURAS


IDS_PAINEL = {"notification_panel", "notification_stack_scroller", "quick_settings_panel",
             "quick_qs_panel", "notification_container_parent"}
SERVICO = "br.com.joaolds.launcher/.PainelNotificacoes"


def eh_painel(no):
    return (no.get("package") == "com.android.systemui"
            and no.get("resource-id", "").split("/")[-1] in IDS_PAINEL)


def menu():
    return encontrar(lambda no: no.get("content-desc") == "Configurações", "menu do launcher")


def testar(ativo, checar_fallback=True):
    assert adb("shell", "getprop", "ro.kernel.qemu").decode().strip() == "1", "Use só um emulador de teste"
    habilitados = adb("shell", "settings", "get", "secure", "enabled_accessibility_services").decode().strip()
    presentes = {nome.replace("br.com.joaolds.launcher/br.com.joaolds.launcher.",
                              "br.com.joaolds.launcher/.") for nome in habilitados.split(":")}
    assert (SERVICO in presentes) == ativo, "Prepare o estado manualmente antes do teste"
    CAPTURAS.mkdir(exist_ok=True)
    tocar(menu())
    tocar(encontrar(lambda no: no.get("text") == "Gesto de notificações", "opção do gesto"))
    esperado = "O gesto está ligado." if ativo else "O gesto está desligado."
    descricao = encontrar(lambda no: esperado in no.get("text", ""), "estado do gesto")["text"]
    assert "Não lê a tela, mensagens ou notificações" in descricao
    capturar("09-consentimento-ativo.png" if ativo else "07-consentimento-desligado.png")
    tocar(encontrar(lambda no: no.get("resource-id") == "android:id/button2", "fechar sem alterar a opção"))
    menu()
    raiz = next(arvore().iter("node"))
    x0, y0, x1, y1 = map(int, re.findall(r"\d+", raiz.attrib["bounds"]))
    largura, altura = x1 - x0, y1 - y0
    x = x0 + largura * 2 // 5
    deslizar(x, y0 + altura * 2 // 5, x, y0 + altura * 3 // 4)
    if ativo:
        encontrar(eh_painel, "painel nativo por gesto no meio da tela", segundos=12)
        capturar("08-painel-por-gesto.png")
        voltar()
        menu()
    else:
        assert not any(eh_painel(no.attrib) for no in arvore().iter("node")), "Gesto ativado sem consentimento"
        if checar_fallback:
            menu()
            deslizar(x, 10, x, altura * 2 // 3)
            encontrar(eh_painel, "painel nativo pela barra do Android", segundos=12)
            voltar()
            menu()
    print("Estado do gesto, aviso e abertura do painel conferidos.")


def configurar_no_emulador():
    assert adb("shell", "getprop", "ro.kernel.qemu").decode().strip() == "1", "Não execute em aparelho real"
    tocar(menu())
    tocar(encontrar(lambda no: no.get("text") == "Gesto de notificações", "opção do gesto"))
    tocar(encontrar(lambda no: no.get("resource-id") == "android:id/button1", "aceitar e abrir configurações"))
    servico = lambda no: no.get("text", "").casefold() == "launcher: gesto de notificações"
    try:
        tocar(encontrar(servico, "serviço em Acessibilidade", segundos=7))
    except AssertionError:
        tocar(encontrar(lambda no: no.get("text", "").casefold() in {
            "downloaded apps", "installed apps", "apps transferidos por download", "apps instalados"
        }, "apps de acessibilidade instalados", segundos=8))
        tocar(encontrar(servico, "serviço instalado"))
    tocar(encontrar(lambda no: no.get("class") == "android.widget.Switch"
                    and no.get("checked") == "false", "interruptor do serviço"))
    tocar(encontrar(lambda no: no.get("text", "").casefold() in {"allow", "permitir", "ok"}
                    and no.get("class") == "android.widget.Button",
                    "consentimento do Android no emulador"))
    adb("shell", "am", "start", "-W", "-n", APP)
    menu()
    testar(True)
    tocar(menu())
    tocar(encontrar(lambda no: no.get("text") == "Gesto de notificações", "opção do gesto"))
    tocar(encontrar(lambda no: no.get("resource-id") == "android:id/button3", "desligar o gesto"))
    testar(False, checar_fallback=False)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--ativado-manualmente", action="store_true")
    parser.add_argument("--simular-opt-in-no-emulador", action="store_true")
    args = parser.parse_args()
    if args.simular_opt_in_no_emulador:
        # previa_android.py já testa a barra nativa nesse emulador.
        # Aqui medimos só estado desligado e abertura dentro do Launcher.
        try:
            testar(False, checar_fallback=False)
            configurar_no_emulador()
        except Exception:
            print([(n.get("text"), n.get("resource-id")) for n in arvore().iter("node")], flush=True)
            capturar("diagnostico-consentimento.png")
            raise
    else:
        testar(args.ativado_manualmente)
