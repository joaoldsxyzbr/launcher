"""Exercita a substituição de atividades reais com o launcher em primeiro plano."""
import sys
import time

from fixture_catalogo import PACOTE
from previa_android import APP, adb, arvore, encontrar, texto, tocar


def textos_visiveis_lista():
    for no in arvore().iter("node"):
        if no.get("class") == "android.widget.ListView":
            return [n.get("text") for n in no.iter("node") if n.get("text")]
    return []


def aguardar_lista(com, sem=None, ancora=None):
    prazo = time.monotonic() + 35
    visiveis = []
    while time.monotonic() < prazo:
        visiveis = textos_visiveis_lista()
        if com in visiveis and (sem is None or sem not in visiveis):
            if ancora is not None:
                assert visiveis[0] == ancora, (ancora, visiveis)
            return visiveis
    raise AssertionError(f"Pacote não refletido. Esperado {com!r} sem {sem!r}: {visiveis!r}")


def executar(versao_1, versao_2):
    nome_launcher = APP.split("/")[0]
    adb("shell", "am", "start", "-W", "-n", APP)
    pid = adb("shell", "pidof", nome_launcher).strip()
    assert pid, "Launcher não iniciou"
    tocar(encontrar(lambda no: no.get("content-desc") == "Ir para C", "letra C"))
    texto("Todos os apps")
    antes = aguardar_lista("Chrome")
    assert antes[0] == "C", antes
    assert "C Fixture 002" not in antes
    assert b"Success" in adb("install", "--no-streaming", "-t", versao_1)
    try:
        aguardar_lista("C Fixture 002", ancora="C")
        assert b"Success" in adb("install", "--no-streaming", "-t", "-r", versao_2)
        aguardar_lista("C Atualizado 002", sem="C Fixture 002", ancora="C")
        assert b"disabled-user" in adb("shell", "pm", "disable-user", "--user", "0", PACOTE)
        aguardar_lista("Chrome", sem="C Atualizado 002", ancora="C")
        assert b"enabled" in adb("shell", "pm", "enable", PACOTE)
        aguardar_lista("C Atualizado 002", ancora="C")
    finally:
        assert b"Success" in adb("uninstall", PACOTE)
    aguardar_lista("Chrome", sem="C Atualizado 002", ancora="C")
    tocar(encontrar(lambda no: no.get("content-desc") == "Configurações", "configurações"))
    tocar(texto("Pesquisar aplicativos"))
    tocar(encontrar(lambda no: no.get("class") == "android.widget.EditText", "campo da busca"))
    adb("shell", "input", "text", "C%sAtualizado%s002")
    texto("Nenhum aplicativo encontrado.")
    assert adb("shell", "pidof", nome_launcher).strip() == pid
    print("Catálogo incremental: instalação, versão nova, desativação, reativação e remoção; âncora C e processo preservados.")


if __name__ == "__main__":
    executar(*sys.argv[1:])
