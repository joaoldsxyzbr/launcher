"""Exercita a entrada do atualizador e captura o estilo, sem depender da internet."""
import re

from previa_android import APP, adb, abrir_configuracoes, capturar, encontrar, sair_configuracoes, texto, tocar, voltar

r = adb("shell", "am", "instrument", "-w", "-e", "atualizacao", "1",
        "br.com.joaolds.launcher.test/br.com.joaolds.launcher.WallpaperFixture")
assert b"INSTALADOR_FIXTURE_OK" in r and b"INSTRUMENTATION_CODE: -1" in r, r.decode()
print("PackageManager leu ID/versão/assinatura; conteúdo só leitura; instalador nativo resolvido")
adb("shell", "am", "start", "-W", "-n", APP)
texto("FAVORITOS")
abrir_configuracoes("Sistema")
texto("Backup local")
tocar(texto("Atualizações"))
encontrar(lambda n: "Versão instalada:" in n.get("text", ""), "versão instalada")
encontrar(lambda n: n.get("text", "").casefold() == "verificar", "verificar")
capturar("09-atualizacoes.png")
voltar()
texto("Sobre esta prévia")
sair_configuracoes()
texto("FAVORITOS")
print("Configurações → Atualizações: aberto e fechado sem consulta automática")
