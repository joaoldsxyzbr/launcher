"""Contrato do widget opcional. O fluxo interativo exige Android."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

BASE = Path("app/src/main")
NS = "{http://schemas.android.com/apk/res/android}"


def verificar(manifesto, inicios, widgets):
    permissoes = {no.get(NS + "name") for no in ET.fromstring(manifesto).findall("uses-permission")}
    assert "android.permission.BIND_APPWIDGET" in permissoes, "Widget ainda não suporta consentimento nativo"
    assert not any(chamada in widgets for chamada in ("HttpUrl", "openConnection(", "java.net.", "okhttp"))
    assert "WidgetOpcional" in inicios
    assert "WidgetOpcional.ALTURA_DP" in inicios
    for operacao in ("allocateAppWidgetId()", "bindAppWidgetIdIfAllowed(",
                     "ACTION_APPWIDGET_BIND", "startAppWidgetConfigureActivityForResult(",
                     "deleteAppWidgetId(", "stopListening()", "startListening()"):
        assert operacao in widgets, f"Ciclo incompleto: {operacao}"
    assert "MATCH_SYSTEM_ONLY" in widgets, "Consentimento deve abrir um seletor do sistema"
    assert "Process.myUserHandle()" in widgets, "Seletor limitado ao perfil atual"
    assert "getInt(ID_ATIVO, INVALIDO)" in widgets, "Nada é exibido por padrão"
    assert "limparPendente()" in widgets
    assert "RESULT_CANCELED" in widgets or "resultCode != Activity.RESULT_OK" in widgets
    for proibido in ("RemoteViews", "getAppWidgetOptions(", "java.lang.reflect"):
        assert proibido not in widgets, "O launcher não deve inspecionar o conteúdo do widget"
    print("Contrato de privacidade e ciclo do widget verificado.")


if __name__ == "__main__":
    if len(sys.argv) > 1:
        verificar(*sys.argv[1:])
    else:
        raiz = BASE / "java/br/com/joaolds/launcher"
        verificar(*(p.read_text(encoding="utf-8") for p in (
            BASE / "AndroidManifest.xml", raiz / "Inicio.kt", raiz / "WidgetOpcional.kt")))
