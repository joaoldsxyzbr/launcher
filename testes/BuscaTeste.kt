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
    println("Busca: 9 cenários passaram.")
}
