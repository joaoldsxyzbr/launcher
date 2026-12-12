"""Fixture de Android independente do app. Só para AVDs de laboratório."""
import argparse
import math
import re
import struct
import zlib
from pathlib import Path

PACOTE = "br.com.joaolds.fixtureicones"
TOTAL = 240

def png(lado, indice):
    def chunk(tipo, dados):
        return struct.pack(">I", len(dados)) + tipo + dados + struct.pack(">I", zlib.crc32(tipo + dados))
    centro = (181, 16, 209, 255) if indice == 0 else (indice, 111, 255 - indice, 255)
    alterno = (centro[0], 231, centro[2], 255)
    linhas = []
    for y in range(lado):
        linhas.append(b"\x00" + b"".join(
            bytes(centro if lado // 4 <= x < 3 * lado // 4 and lado // 4 <= y < 3 * lado // 4
                  else (alterno if (x + y) % 2 == 0 else centro)) for x in range(lado)
        ))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", lado, lado, 8, 6, 0, 0, 0)) +
            chunk(b"IDAT", zlib.compress(b"".join(linhas))) + chunk(b"IEND", b""))

def gerar(pasta, lado):
    if not 1 <= lado <= 512:
        raise ValueError("Lado fora do intervalo do laboratório")
    res = pasta / "res/drawable-nodpi"
    res.mkdir(parents=True, exist_ok=True)
    aliases = []
    for i in range(TOTAL):
        nome = f"icone_{i:03d}"
        (res / f"{nome}.png").write_bytes(png(lado, i))
        label = f"{chr(65 + i // 10)} Fixture {i:03d}"
        aliases.append(f"""  <activity-alias android:name=".Fixture{i:03d}" android:targetActivity="android.app.Activity"
      android:exported="true" android:label="{label}" android:icon="@drawable/{nome}">
    <intent-filter><action android:name="android.intent.action.MAIN" />
      <category android:name="android.intent.category.LAUNCHER" /></intent-filter>
  </activity-alias>""")
    (pasta / "AndroidManifest.xml").write_text(f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{PACOTE}">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35" />
<application android:label="Fixture de ícones" android:hasCode="false">
  <activity android:name="android.app.Activity" android:exported="false" />
{chr(10).join(aliases)}
</application>
</manifest>
""", encoding="utf-8")

def p95(amostras):
    valores = sorted(amostras)
    if not valores:
        raise ValueError("Sem amostras de retorno")
    return valores[math.ceil(len(valores) * .95) - 1]

def extrair_pss(texto):
    # No sumário do meminfo, a primeira coluna corresponde a PSS (KiB), não RSS.
    mapa = {"total": "TOTAL PSS", "nativo":"Native Heap", "java":"Java Heap", "graficos":"Graphics"}
    valores = {}
    for chave, rotulo in mapa.items():
        achou = re.search(r"^\s*" + rotulo + r":\s+(\d+)", texto, re.MULTILINE)
        if not achou:
            raise ValueError(f"Campo {rotulo} ausente no sumário meminfo")
        valores[f"{chave}_kib"] = int(achou.group(1))
    return valores

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pasta", type=Path)
    parser.add_argument("--lado", type=int, required=True)
    args = parser.parse_args()
    gerar(args.pasta, args.lado)
