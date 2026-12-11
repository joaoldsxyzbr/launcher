"""Contrato de privacidade para o gesto opcional de notificações."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

BASE = Path("app/src/main")
NS = "{http://schemas.android.com/apk/res/android}"
CLASSE = ".PainelNotificacoes"
ATIVACAO = "gesto_notificacoes_consentido"


def atributo(elemento, nome):
    return elemento.get(NS + nome)


def verificar(manifesto, configuracao, servico, inicio):
    raiz = ET.fromstring(manifesto)
    assert not raiz.findall("uses-permission"), "Não se espera permissão adicional de runtime ou rede"
    registro = next((s for s in raiz.findall("application/service")
                     if atributo(s, "name") == CLASSE), None)
    assert registro is not None, "Serviço opcional ainda não declarado"
    assert atributo(registro, "permission") == "android.permission.BIND_ACCESSIBILITY_SERVICE"
    assert atributo(registro, "process") is None, "Consentimento e serviço devem usar o mesmo processo"
    assert atributo(registro.find("meta-data"), "resource") == "@xml/painel_notificacoes"
    xml = ET.fromstring(configuracao)
    assert xml.tag == "accessibility-service"
    assert atributo(xml, "canRetrieveWindowContent") == "false"
    for nome in ("accessibilityEventTypes", "accessibilityFlags"):
        assert atributo(xml, nome) is None, f"Serviço não deve pedir {nome}"
    for nome in ("canRequestTouchExplorationMode", "canRequestFilterKeyEvents",
                 "canPerformGestures", "canTakeScreenshot", "isAccessibilityTool"):
        assert atributo(xml, nome) in (None, "false"), f"Serviço não deve pedir {nome}"
    assert servico.count("performGlobalAction(") == 1
    assert "performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)" in servico
    assert "override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit" in servico
    for proibido in ("rootInActiveWindow", "NotificationListenerService", "dispatchGesture(",
                     "takeScreenshot(", "Settings.Secure", "java.lang.reflect"):
        assert proibido not in servico, f"Operação fora do escopo: {proibido}"
    assert inicio.count(f'prefs.getBoolean("{ATIVACAO}", false)') == 1, "Precisa iniciar desligado"
    assert "Settings.ACTION_ACCESSIBILITY_SETTINGS" in inicio
    assert "Settings.Secure" not in inicio, "Não habilite o serviço automaticamente"
    assert "lista.canScrollVertically(-1)" in inicio, "Rolagem para cima tem prioridade"
    assert "PainelNotificacoes.abrir()" in inicio
    print("Contrato do gesto opcional de notificações verificado.")


if __name__ == "__main__":
    if len(sys.argv) > 1:
        verificar(*sys.argv[1:])
    else:
        fontes = BASE / "java/br/com/joaolds/launcher"
        verificar(*(p.read_text(encoding="utf-8") for p in (
            BASE / "AndroidManifest.xml", BASE / "res/xml/painel_notificacoes.xml",
            fontes / "PainelNotificacoes.kt", fontes / "Inicio.kt")))
