package br.com.joaolds.launcher

// Rode com os mesmos arquivos Kotlin puros dos demais testes de testes/kotlin.
fun main() {
    val recarga = RecargaCatalogo()
    val primeira = checkNotNull(recarga.pedir())
    repeat(499) { check(recarga.pedir() == null) }
    check(!recarga.atual(primeira))
    val ultima = checkNotNull(recarga.concluir(primeira))
    check(recarga.atual(ultima) && ultima == 500L)
    check(recarga.concluir(ultima) == null)
    // Erro também conclui o trabalho; não trava a próxima tentativa.
    val tentativa = checkNotNull(recarga.pedir())
    check(recarga.atual(tentativa))
    recarga.concluir(tentativa)
    val aoDestruir = checkNotNull(recarga.pedir())
    check(recarga.pedir() == null)
    recarga.fechar()
    check(!recarga.atual(aoDestruir))
    check(recarga.concluir(aoDestruir) == null && recarga.pedir() == null)

    val fila = FilaIcones<String, String>(2)
    val favorito = checkNotNull(fila.proximo(listOf("favorito", "favorito", "outro")))
    check(favorito.chave == "favorito")
    check(fila.proximo(listOf("favorito", "outro")) == null)
    check(fila.entregar(favorito, "imagem do favorito"))
    check(fila.obter("favorito")?.valor == "imagem do favorito")
    // A linha agora representa outro componente: não usa o resultado do favorito.
    check(fila.obter("outro") == null)
    val outro = checkNotNull(fila.proximo(listOf("favorito", "outro")))
    check(outro.chave == "outro")
    fila.invalidar()
    check(fila.obter("favorito") == null)
    check(!fila.entregar(outro, "ícone anterior à atualização"))
    check(fila.obter("outro") == null)
    val novo = checkNotNull(fila.proximo(listOf("outro")))
    check(fila.entregar(novo, null))
    check(fila.proximo(listOf("outro")) == null) // erro/fallback não gera loop
    for (chave in listOf("a", "b")) {
        check(fila.entregar(checkNotNull(fila.proximo(listOf(chave))), chave))
    }
    check(fila.obter("outro") == null)
    check(fila.obter("a")?.valor == "a" && fila.obter("b")?.valor == "b")

    val projetados = projetarCatalogo(sequenceOf("a", "a", "b"), { true }, { it }) { "$it!" }
    check(projetados == listOf("a!", "b!"))
    var chamadas = 0
    val interrompido = projetarCatalogo((1..500).asSequence(), { chamadas < 2 }, { it }) { ++chamadas }
    check(interrompido == listOf(1, 2) && chamadas == 2)
    println("Catálogo: 500 pedidos, 2 execuções e 1 geração publicável; fila e invalidação de ícones OK.")
}
