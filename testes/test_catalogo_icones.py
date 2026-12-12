import hashlib
import tempfile
import unittest
from pathlib import Path
from gerar_catalogo_icones import gerar, p95, extrair_pss

class LaboratorioIcones(unittest.TestCase):
    def test_fixture_independente(self):
        with tempfile.TemporaryDirectory() as tmp:
            pasta = Path(tmp)
            gerar(pasta, 192)
            icons = list((pasta / "res/drawable-nodpi").glob("*.png"))
            self.assertEqual(len(icons), 240)
            self.assertEqual(len({hashlib.sha256(p.read_bytes()).hexdigest() for p in icons}), 240)
            self.assertEqual((pasta / "AndroidManifest.xml").read_text().count("<activity-alias "), 240)

    def test_nearest_rank(self):
        self.assertEqual(p95(range(1, 21)), 19)
        with self.assertRaises(ValueError):
            p95([])

    def test_pss_usa_sumario_em_kib(self):
        self.assertEqual(extrair_pss("  Native Heap: 42  63\n Java Heap: 12  45\n Graphics: 3  15\n TOTAL PSS: 75 TOTAL RSS: 123\n"), {"total_kib":75,"nativo_kib":42,"java_kib":12,"graficos_kib":3})
        with self.assertRaises(ValueError):
            extrair_pss("sem o sumário do processo")

if __name__ == "__main__":
    unittest.main()
