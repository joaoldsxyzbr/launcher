import unittest
import xml.etree.ElementTree as ET

from fixture_catalogo import criar_manifesto, PACOTE, ANDROID, contagens


class CatalogoSinteticoTeste(unittest.TestCase):
    def test_cada_cenario_tem_componentes_distintos_e_ordem_reproduzivel(self):
        for quantidade in (50, 250, 500):
            with self.subTest(quantidade=quantidade):
                manifesto = criar_manifesto(quantidade)
                self.assertEqual(manifesto, criar_manifesto(quantidade))
                raiz = ET.fromstring(manifesto)
                self.assertEqual(raiz.get("package"), PACOTE)
                self.assertEqual(raiz.findall("./uses-permission"), [])
                aliases = raiz.findall("./application/activity-alias")
                self.assertEqual(len(aliases), quantidade)
                nomes = {a.get(ANDROID + "name") for a in aliases}
                self.assertEqual(len(nomes), quantidade)
                self.assertTrue(any(a.get(ANDROID + "label").startswith("D ") for a in aliases))
                self.assertTrue(any(a.get(ANDROID + "label").startswith("F ") for a in aliases))
                for alias in aliases:
                    self.assertEqual(alias.find("./intent-filter/category").get(ANDROID + "name"),
                                     "android.intent.category.LAUNCHER")

    def test_contagens_separam_fixture_de_apps_reais(self):
        saida = f"android/.Settings\n{PACOTE}/.A000\n{PACOTE}/.A001\n{PACOTE}/.A001\n"
        self.assertEqual(contagens(saida), (2, 1))
        with self.assertRaises(ValueError):
            contagens("Error: unknown command")
