"""Contrato de privacidade/armazenamento para personalização de ícones."""
import xml.etree.ElementTree as ET
from pathlib import Path

BASE = Path("app/src/main")
FONTES = BASE / "java/br/com/joaolds/launcher"
NS = "{http://schemas.android.com/apk/res/android}"


def verificar(manifesto, inicio, implementacao, dados):
    raiz = ET.fromstring(manifesto)
    permissoes = {no.get(NS + "name") for no in raiz.findall("uses-permission")}
    assert permissoes.isdisjoint({
        "android.permission.INTERNET", "android.permission.QUERY_ALL_PACKAGES",
        "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.READ_MEDIA_IMAGES"
    })
    assert "Intent.ACTION_OPEN_DOCUMENT" in inicio
    assert "Intent.EXTRA_LOCAL_ONLY" in inicio and "Intent.CATEGORY_OPENABLE" in inicio
    assert "Intent.FLAG_GRANT_READ_URI_PERMISSION" in inicio
    assert "takePersistableUriPermission" not in inicio + implementacao
    assert 'File(contexto.filesDir, "icones-locais")' in implementacao
    assert "IconeDados.nomeArquivo" in implementacao and "AtomicFile" in implementacao
    assert "inJustDecodeBounds = true" in implementacao
    assert "IconeDados.lerLimitado" in implementacao
    assert "getResourcesForApplication" in implementacao
    assert 'org.adw.launcher.THEMES' in manifesto
    assert "createPackageContext" not in implementacao and "DexClassLoader" not in implementacao
    assert not any(call in implementacao for call in ("startActivity(", "HttpUrl", "openConnection("))
    assert 'MessageDigest.getInstance("SHA-256")' in dados
    assert "local() ?: pacote() ?: nativo()" in dados
    print("Permissões, armazenamento, limites e fallback do ícone conferidos por inspeção.")


if __name__ == "__main__":
    verificar((BASE / "AndroidManifest.xml").read_text(encoding="utf8"),
              (FONTES / "Inicio.kt").read_text(encoding="utf8"),
              (FONTES / "IconesPersonalizados.kt").read_text(encoding="utf8"),
              (FONTES / "IconeDados.kt").read_text(encoding="utf8"))
