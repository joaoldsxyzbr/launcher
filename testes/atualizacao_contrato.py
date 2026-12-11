"""Confere o escopo das permissões e da superfície de instalação."""
from pathlib import Path
from xml.etree import ElementTree as ET

BASE = Path("app/src/main")
NS = "{http://schemas.android.com/apk/res/android}"
manifesto = ET.parse(BASE / "AndroidManifest.xml").getroot()
permissoes = {no.get(NS + "name") for no in manifesto.findall("uses-permission")}
assert permissoes == {"android.permission.BIND_APPWIDGET", "android.permission.INTERNET",
                       "android.permission.REQUEST_INSTALL_PACKAGES"}
app = manifesto.find("application")
assert app.get(NS + "usesCleartextTraffic") == "false"
provedores = app.findall("provider")
assert len(provedores) == 1
assert provedores[0].get(NS + "exported") == "false"
assert provedores[0].get(NS + "grantUriPermissions") == "true"
assert app.findall("service") == []
fontes = BASE / "java/br/com/joaolds/launcher"
rede = {p.name for p in fontes.glob("*.kt") if "openConnection(" in p.read_text(encoding="utf-8")}
assert rede == {"AtualizacaoGitHub.kt"}
temas = ET.parse(BASE / "res/values/styles.xml").getroot()
assert temas.find("style[@name='TemaLauncher']/item[@name='android:alertDialogTheme']").text == "@style/DialogoLauncher"
print("Permissões, canal de download e tema compartilhado conferidos")
