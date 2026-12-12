"""Gera apps de laboratório no AVD, nunca instala nem usa dados do telefone."""
import argparse
import re
import string
import xml.etree.ElementTree as ET

PACOTE = "br.com.joaolds.launcherfixture"
ANDROID = "{http://schemas.android.com/apk/res/android}"
ET.register_namespace("android", ANDROID[1:-1])
CENARIOS = (50, 250, 500)


def criar_manifesto(quantidade, versao=1):
    if quantidade not in CENARIOS:
        raise ValueError("Escolha um dos conjuntos sintéticos: 50, 250 ou 500.")
    raiz = ET.Element("manifest", {"package": PACOTE, ANDROID + "versionCode": str(versao)})
    nome = {1: "Fixture", 2: "Atualizado", 3: "Substituído"}[versao]
    ET.SubElement(raiz, "uses-sdk", {ANDROID + "minSdkVersion": "26", ANDROID + "targetSdkVersion": "35"})
    app = ET.SubElement(raiz, "application", {ANDROID + "label": "Launcher fixture", ANDROID + "hasCode": "false",
                                                ANDROID + "icon": "@android:drawable/ic_menu_info_details"})
    ET.SubElement(app, "activity", {ANDROID + "name": "android.app.Activity", ANDROID + "exported": "false"})
    for i in range(quantidade):
        letra = string.ascii_uppercase[i % len(string.ascii_uppercase)]
        alias = ET.SubElement(app, "activity-alias", {
            ANDROID + "name": f".NovoApp{i:03}" if versao == 3 else f".App{i:03}",
            ANDROID + "targetActivity": "android.app.Activity",
            ANDROID + "exported": "true",
            ANDROID + "label": f"{letra} {nome} {i:03}",
        })
        filtro = ET.SubElement(alias, "intent-filter")
        ET.SubElement(filtro, "action", {ANDROID + "name": "android.intent.action.MAIN"})
        ET.SubElement(filtro, "category", {ANDROID + "name": "android.intent.category.LAUNCHER"})
    return ET.tostring(raiz, encoding="unicode")


def contagens(saida):
    componentes = {linha.strip() for linha in saida.splitlines() if linha.strip()}
    padrao = r"[\w.]+/[\w.$]+"
    if not componentes or not all(re.fullmatch(padrao, item) for item in componentes):
        raise ValueError("Resposta inesperada da consulta de atividades Android.")
    sinteticos = sum(item.startswith(PACOTE + "/") for item in componentes)
    outros = sum(not item.startswith((PACOTE + "/", "br.com.joaolds.launcher/")) for item in componentes)
    return sinteticos, outros


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("quantidade", type=int, choices=CENARIOS, nargs="?")
    cli.add_argument("--versao", type=int, choices=(1, 2, 3), default=1)
    cli.add_argument("--validar", type=int, choices=(0,) + CENARIOS)
    args = cli.parse_args()
    if args.validar is not None and args.quantidade is None:
        import sys
        sinteticos, outros = contagens(sys.stdin.read())
        if sinteticos != args.validar:
            cli.exit(1, f"Esperado {args.validar}, encontrado {sinteticos} sintéticos.\n")
        print(f'{{"atividades_sinteticas": {sinteticos}, "atividades_preexistentes": {outros}}}')
    elif args.validar is None and args.quantidade is not None:
        print(criar_manifesto(args.quantidade, args.versao))
    else:
        cli.error("Informe a quantidade para gerar ou --validar para contar.")
