import unittest
from resumir_latencia_busca import resumir, percentil

class MedicaoBuscaTeste(unittest.TestCase):
    def test_nearest_rank(self):
        self.assertEqual(percentil(range(1, 33), .50), 16)
        self.assertEqual(percentil(range(1, 33), .95), 31)

    def test_amostras_em_pares_e_intervalos(self):
        texto = ["UI,tecla,001,10,20,30,60,100,200", "CPU,tecla,001,35,12"]
        linhas = resumir(texto, modos=("tecla",), tamanho=1)
        self.assertEqual(linhas["tecla"]["cpu_parede_ns"]["p95"], 35)
        self.assertEqual(linhas["tecla"]["cpu_thread_ns"]["p95"], 12)
        self.assertEqual(linhas["tecla"]["estavel_ns"]["p50"], 200)
        with self.assertRaises(ValueError):
            resumir(texto[:1], modos=("tecla",), tamanho=1)
        with self.assertRaises(ValueError):
            resumir(texto + texto, modos=("tecla",), tamanho=1)
        with self.assertRaises(ValueError):
            resumir(["UI,tecla,001,10,20,30,60,100,90", texto[1]], modos=("tecla",), tamanho=1)

    def test_cpu_independente_da_ui(self):
        linhas = resumir(['CPU,tecla,001,35,12'], modos=('tecla',), tamanho=1, somente_cpu=True)
        self.assertEqual(linhas['tecla']['cpu_thread_ns']['p95'], 12)
        self.assertNotIn('estavel_ns', linhas['tecla'])
