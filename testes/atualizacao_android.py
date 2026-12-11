"""Exercita a entrada do atualizador e captura o estilo, sem depender da internet."""
from pathlib import Path
from previa_android import APP, adb, encontrar, texto, tocar

r = adb("shell", "am", "instrument", "-w", "-e", "atualizacao", "1",
        "br.com.joaolds.launcher.test/br.com.joaolds.launcher.WallpaperFixture")
assert b"INSTALADOR_FIXTURE_OK" in r and b"INSTRUMENTATION_CODE: -1" in r, r.decode()
print("PackageManager leu ID/versão/assinatura; conteúdo só leitura; instalador nativo resolvido")
adb("shell", "am", "start", "-W", "-n", APP)
texto("FAVORITOS")
tocar(encontrar(lambda n: n.get("content-desc") == "Configurações", "configurações"))
tocar(texto("Atualizações"))
encontrar(lambda n: "Versão instalada:" in n.get("text", ""), "versão instalada")
encontrar(lambda n: n.get("text", "").casefold() == "verificar", "verificar")
Path("capturas").mkdir(exist_ok=True)
Path("capturas/atualizacoes.png").write_bytes(adb("exec-out", "screencap", "-p"))
adb("shell", "input", "keyevent", "KEYCODE_BACK")
texto("FAVORITOS")
print("Configurações → Atualizações: aberto e fechado sem consulta automática")
