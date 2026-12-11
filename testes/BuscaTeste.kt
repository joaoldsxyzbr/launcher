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
    check(resultados("crhome", "Câmera", "Google Chrome", "Chrome") ==
        listOf("Chrome", "Google Chrome")) // inversão vizinha; nome inteiro primeiro
    check(resultados("chome", "Chrome") == listOf("Chrome")) // letra faltando
    check(resultados("chroome", "Chrome") == listOf("Chrome")) // letra extra
    check(resultados("chrame", "Chrome") == listOf("Chrome")) // substituição
    check(resultados("camrea", "Câmera") == listOf("Câmera")) // acento e inversão
    check(resultados("go drvie", "Google Drive", "Google Fotos", "Drive") ==
        listOf("Google Drive")) // prefixo curto normal mais um erro permitido
    check(resultados("googel drvie", "Google Drive").isEmpty()) // dois erros não dão palpite
    check(resultados("cma", "Cam", "Câmera").isEmpty()) // termos curtos só buscam normalmente
    check(resultados("zzzxqsemresultado", "Chrome", "Maps").isEmpty()) // sem resultado continua vazio
    check(resultados("chome", "Chrome", "Chome Beta") == listOf("Chome Beta")) // normal é exclusivo
    check(resultados("chome", *(1..8).map { "Chrome $it" }.toTypedArray()) ==
        (1..5).map { "Chrome $it" }) // limite e catálogo nos empates
    check(Busca.buscar(listOf("Chrome"), "crhome", Busca::nome).aproximado)
    check(!Busca.buscar(listOf("Chrome"), "chro", Busca::nome).aproximado)
    println("Busca: 22 cenários passaram.")
}
