"""Exercita a entrada do atualizador e captura o estilo, sem depender da internet."""
import re

from previa_android import APP, adb, arvore, capturar, deslizar, encontrar, texto, tocar, voltar

r = adb("shell", "am", "instrument", "-w", "-e", "atualizacao", "1",
        "br.com.joaolds.launcher.test/br.com.joaolds.launcher.WallpaperFixture")
assert b"INSTALADOR_FIXTURE_OK" in r and b"INSTRUMENTATION_CODE: -1" in r, r.decode()
print("PackageManager leu ID/versão/assinatura; conteúdo só leitura; instalador nativo resolvido")
adb("shell", "am", "start", "-W", "-n", APP)
texto("FAVORITOS")
tocar(encontrar(lambda n: n.get("content-desc") == "Configurações", "configurações"))
texto("Configurações")
capturar("08-configuracoes.png")
# Confere também o fim do menu quando a lista não cabe inteira.
for _ in range(3):
    if any(n.get("text") == "Backup local" for n in arvore().iter("node")):
        break
    limite = encontrar(lambda n: n.get("scrollable") == "true", "lista de configurações")
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", limite["bounds"]))
    meio = (x1 + x2) // 2
    deslizar(meio, y2 - (y2-y1)//6, meio, y1 + (y2-y1)//6, duracao=450)
texto("Backup local")
capturar("08b-configuracoes-fim.png")
voltar()
tocar(encontrar(lambda n: n.get("content-desc") == "Configurações", "configurações"))
tocar(texto("Atualizações"))
encontrar(lambda n: "Versão instalada:" in n.get("text", ""), "versão instalada")
encontrar(lambda n: n.get("text", "").casefold() == "verificar", "verificar")
capturar("09-atualizacoes.png")
adb("shell", "input", "keyevent", "KEYCODE_BACK")
texto("FAVORITOS")
print("Configurações → Atualizações: aberto e fechado sem consulta automática")
