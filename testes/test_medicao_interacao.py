import unittest

from medicao_interacao import marcas, resumir_gestos, retorno_home


class MedicaoInteracaoTeste(unittest.TestCase):
    def test_marcos_sao_microssegundos_com_origem_e_coorte(self):
        dado = "INSTRUMENTATION_RESULT: nomes_us=1500\r\nINSTRUMENTATION_RESULT: icones_us=3200\n"
        dado += "INSTRUMENTATION_RESULT: linhas=5\nINSTRUMENTATION_CODE: -1\n"
        self.assertEqual(marcas(dado), {"nomes_us": 1500, "icones_us": 3200, "linhas": 5})

    def test_marcos_ausentes_invertidos_ou_falhos_nao_viram_zero(self):
        padrao = "INSTRUMENTATION_RESULT: nomes_us=10\nINSTRUMENTATION_RESULT: icones_us=%s\n"
        for dado in (padrao % "1", padrao % "0", "", padrao % "20" + "INSTRUMENTATION_CODE: 0\n"):
            with self.subTest(dado=dado), self.assertRaises(ValueError):
                marcas(dado + "INSTRUMENTATION_RESULT: linhas=1\nINSTRUMENTATION_CODE: -1\n")

    def test_resumo_mantem_amostras_mediana_p95_e_pondera_jank(self):
        amostras = [{"frames": 10, "janky_frames": 5, "p95_ms": 40},
                    {"frames": 90, "janky_frames": 1, "p95_ms": 20}]
        self.assertEqual(resumir_gestos(amostras), {"amostras": amostras, "total_frames": 100,
                         "janky_frames": 6, "janky_percent": 6.0, "mediana_p95_ms": 30})

    def test_keyevent_nao_parece_navegacao_fisica(self):
        passos = []
        resultado = retorno_home(lambda: passos.append("gesto"), lambda: passos.append("tecla"),
                                  lambda segundos: segundos > 5)
        self.assertEqual(passos, ["gesto", "tecla"])
        self.assertEqual(resultado, "keyevent")

    def test_retorno_confirmado_nao_executa_keyevent(self):
        passos = []
        resultado = retorno_home(lambda: passos.append("gesto"), lambda: passos.append("tecla"),
                                  lambda segundos: True)
        self.assertEqual(passos, ["gesto"])
        self.assertEqual(resultado, "navegacao")

    def test_janela_vazia_nao_emite_metrica(self):
        for amostras in ([], [{"frames": 0, "janky_frames": 0, "p95_ms": 0}]):
            with self.assertRaises(ValueError):
                resumir_gestos(amostras)


if __name__ == "__main__":
    unittest.main()
