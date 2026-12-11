// kotlinc app/src/main/java/br/com/joaolds/launcher/Busca.kt testes/BuscaTeste.kt -include-runtime -d /tmp/busca-teste.jar && java -jar /tmp/busca-teste.jar
package br.com.joaolds.launcher

fun main(argumentos: Array<String>) {
    fun resultados(consulta: String, vararg nomes: String): List<String> =
        Busca.ordenar(nomes.toList(), consulta) { Busca.nome(it) }

    check(resultados("mapa", "Supermapa", "Open Mapa", "Mapas", "Mapa") ==
        listOf("Mapa", "Mapas", "Open Mapa", "Supermapa"))
    check(resultados("ab", "Xabl", "Imagem/Abc", "X Abelha") ==
        listOf("Imagem/Abc", "X Abelha", "Xabl"))
    check(resultados(" cAmÉRa   aZ ", "A câmera azul", "Câmera Azul", "Outro") ==
        listOf("Câmera Azul", "A câmera azul"))
    check(resultados("az cam", "Minha Câmera Azul", "Az Cam", "Casa Antiga") ==
        listOf("Az Cam", "Minha Câmera Azul"))
    check(resultados("cafe", "Café Bom", "CAFÉ", "Café Azul") ==
        listOf("CAFÉ", "Café Bom", "Café Azul"))
    check(resultados("x9", "Bancos").isEmpty())
    check(resultados(" ", "B", "A") == listOf("B", "A"))
    check(Busca.bate("Google Drive", "goo dri"))
    check(Busca.grupo("Álbum") == "A")
    fun busca(consulta: String, vararg nomes: Pair<String, String?>) =
        Busca.buscar(nomes.toList(), consulta, { Busca.nome(it.first) }, { it.second })
    val chrome = "Chrome" to null
    val nota = "Notas" to "Chome"
    check(busca("chome", chrome).aproximado)
    check(busca("crhome", chrome).itens == listOf(chrome))
    check(busca("chome", chrome, nota).let { !it.aproximado && it.itens == listOf(nota) })
    check(busca("chome", chrome, "Chome Beta" to null, nota).itens ==
        listOf("Chome Beta" to null, nota))
    check(busca("chro", chrome).let { !it.aproximado && it.itens == listOf(chrome) })
    check(busca("chm", chrome).itens.isEmpty())
    check(busca("chx+ome", chrome).itens.isEmpty())
    check(busca("chome", *(1..7).map { "Chrome $it" to null }.toTypedArray()).itens.size == 5)
    check(resultados("chome", "Chrome").isEmpty())
    testarIndiceProjetado()
    println("Busca: ranking e equivalência em catálogos sintéticos de 50/250/500 passaram.")
    if ("--medir" in argumentos) medirBuscaSintetica()
}

private data class EntradaBusca(val id: Int, val nome: String, val original: String? = null, val oculto: Boolean = false) {
    val nomeBusca = Busca.nome(nome)
}

// Catálogos sintéticos. A busca antiga é a referência semântica; não representam dados de um telefone.
private fun catalogoSintetico(quantidade: Int): List<EntradaBusca> {
    val conhecidos = listOf(
        EntradaBusca(1, "Notas", "Câmera Azul"),
        EntradaBusca(2, "Câmera Azul"),
        EntradaBusca(3, "Minha Câmera Azul", "Lente"),
        EntradaBusca(4, "Chrome"),
        EntradaBusca(5, "Chrome Beta"),
        EntradaBusca(6, "Mapas", oculto = true),
        EntradaBusca(7, "Câmara", "Notas"),
        EntradaBusca(8, "Lente Pró", "Notas"),
        EntradaBusca(9, "X-Câmera Azul"),
        EntradaBusca(10, "Álbum"),
    )
    val sinteticos = (11..quantidade).map {
        EntradaBusca(it, "Ferramenta $it", if (it % 3 == 0) "Aplicação Original $it" else null)
    }
    return conhecidos + sinteticos
}

private val consultasSinteticas = listOf(
    "Câmera Azul", " camera   AZUL ", "camera", "az cam", "LENTE", "Notas", "crhome",
    "chome", "chro", "chx+ome", "Ferr", "Original 12", "mapas", " álbum ",
    "não encontrado", "\u0301", "  ", "Q", "ABCDEFGHIJKLMNOPQRSTUVWXYZ12345678901234567890123456",
)

private fun testarIndiceProjetado() {
    for (quantidade in listOf(50, 250, 500)) {
        val visiveis = catalogoSintetico(quantidade).filterNot { it.oculto }
        val indice = Busca.Indice(visiveis, EntradaBusca::nomeBusca, EntradaBusca::original)
        for (consulta in consultasSinteticas) {
            val base = Busca.buscar(visiveis, consulta, EntradaBusca::nomeBusca, EntradaBusca::original)
            check(indice.buscar(consulta) == base) { "Catálogo ${quantidade}; consulta «${consulta}»" }
        }

        val direto = indice.buscar(" CÂMERA   AZUL ")
        check(direto.itens.map { it.id } == listOf(2, 3, 9, 1) && !direto.aproximado)
        check(indice.buscar("camera azul") === direto) { "Consulta equivalente não reutilizou a projeção" }
        check(indice.buscar("mapas").itens.isEmpty())
        check(indice.buscar("crhome").let { it.aproximado && it.itens.map(EntradaBusca::id) == listOf(4, 5) })
        check(indice.buscar("alubm").let { it.aproximado && it.itens.single().id == 10 })

        val atualizados = visiveis.filterNot { it.id == 2 }.map {
            if (it.id == 4) it.copy(nome = "Navegador", original = "Chrome") else it
        }
        val indiceAtualizado = Busca.Indice(atualizados, EntradaBusca::nomeBusca, EntradaBusca::original)
        check(indiceAtualizado.buscar("camera azul").itens.none { it.id == 2 })
        check(indiceAtualizado.buscar("chrome").itens.map { it.id } == listOf(5, 4))
        check(indiceAtualizado.buscar("navegador").itens.single().id == 4)
    }
}

/** Medição informativa no JVM; ignora criação de índice, renderização e tempo de toque. */
private fun medirBuscaSintetica() {
    val digitacao = listOf("c", "ca", "cam", "came", "camer", "camera", "Câmera", "camera azul",
        "crhome", "ori", "original 12", "a", "al", "alb", "álbum", "zxzy")
    println("Busca sintética JVM: mediana de 7 rodadas, 35 sequências/rodada, após aquecimento.")
    for (quantidade in listOf(50, 250, 500)) {
        val visiveis = catalogoSintetico(quantidade).filterNot { it.oculto }
        val indice = Busca.Indice(visiveis, EntradaBusca::nomeBusca, EntradaBusca::original)
        val antiga = { consulta: String -> Busca.buscar(visiveis, consulta, EntradaBusca::nomeBusca, EntradaBusca::original) }
        val nova = indice::buscar

        fun rodada(buscar: (String) -> Busca.Resultado<EntradaBusca>): Pair<Long, Int> {
            var soma = 0
            val inicio = System.nanoTime()
            repeat(35) {
                for (termo in digitacao) {
                    val resultado = buscar(termo)
                    soma += 31 * resultado.itens.size + (resultado.itens.firstOrNull()?.id ?: 0)
                }
            }
            return (System.nanoTime() - inicio) to soma
        }
        repeat(5) { check(rodada(antiga).second == rodada(nova).second) }
        val temposAntiga = mutableListOf<Long>()
        val temposNova = mutableListOf<Long>()
        repeat(7) { i ->
            val a: Pair<Long, Int>
            val b: Pair<Long, Int>
            if (i % 2 == 0) {
                a = rodada(antiga)
                b = rodada(nova)
            } else {
                b = rodada(nova)
                a = rodada(antiga)
            }
            check(a.second == b.second)
            temposAntiga.add(a.first)
            temposNova.add(b.first)
        }
        fun medianaEmUsPorConsulta(tempos: List<Long>) = tempos.sorted()[3] / (35.0 * digitacao.size * 1_000)
        val base = medianaEmUsPorConsulta(temposAntiga)
        val projetada = medianaEmUsPorConsulta(temposNova)
        println("Sintético ${quantidade} entradas: antiga=${"%.1f".format(java.util.Locale.ROOT, base)} µs/consulta; " +
            "projetada=${"%.1f".format(java.util.Locale.ROOT, projetada)} µs/consulta")
    }
}
