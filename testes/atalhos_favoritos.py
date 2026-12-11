"""Valida ações rápidas com Chrome já fixado na tela inicial.

Rode no mesmo emulador e depois de previa_android.py. O APK de produção
não depende do teste nem recebe permissões adicionais.
"""
import re
import time

from previa_android import adb, arvore, capturar, centro, deslizar, encontrar, texto, tocar, voltar


def executar():
    texto("FAVORITOS")
    no = texto("Chrome")
    x, y = centro(no)
    _, _, direita, _ = tuple(map(int, re.findall(r"\d+", no["bounds"])))
    assert direita > x
    deslocamento = max((direita - x) * 3 // 4, 1)
    deslizar(x, y, x - deslocamento, y)
    texto("Ações rápidas: Chrome")
    texto("Abrir aplicativo")
    texto("Informações do app")
    voltar()
    texto("FAVORITOS")
    deslizar(x, y, x, y, duracao=850)
    texto("Remover dos favoritos")
    encontrar(lambda n: n.get("text", "").casefold() == "ícone", "botão Ícone")
    capturar("07-menu-contexto.png")
    tocar(texto("Ações rápidas"))
    texto("Ações rápidas: Chrome")
    voltar()
    texto("FAVORITOS")
    # Deslocamento insuficiente não pode mostrar o painel (o toque simples
    # pode abrir o app; volta à Home para obter a mesma referência do gesto).
    deslizar(x, y, x - 8, y, duracao=180)
    assert not any(n.get("text") == "Ações rápidas: Chrome" for n in arvore().iter("node"))
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    texto("FAVORITOS")
    print("Ações rápidas pelo arraste lateral e pelo menu de toque longo conferidas.", flush=True)


if __name__ == "__main__":
    executar()
