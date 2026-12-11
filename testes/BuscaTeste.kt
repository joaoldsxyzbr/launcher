// kotlinc app/src/main/java/br/com/joaolds/launcher/Busca.kt testes/BuscaTeste.kt -include-runtime -d /tmp/busca-teste.jar && java -jar /tmp/busca-teste.jar
package br.com.joaolds.launcher

fun main() {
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
    println("Busca: 18 cenários passaram.")
}
