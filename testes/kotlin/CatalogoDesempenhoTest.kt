package br.com.joaolds.launcher

// Rode com os mesmos arquivos Kotlin puros dos demais testes de testes/kotlin.
private fun verificarSnapshot() {
    val ordenados = ('A'..'Z').flatMap { letra -> (1..24).map { "$letra-$it" } }.toMutableList()
    val snapshot = CatalogoSnapshot(ordenados, { it }, { it.first().toString() },
        { "secao:$it" }, { "item:$it" })
    ordenados.clear()
    check(snapshot.apps.size == 624 && snapshot.porId["D-2"] == "D-2")
    check(snapshot.linhas.size == 650 && snapshot.linhas[75] == "secao:D")
    check(snapshot.secoes["F"] == 125 && snapshot.posicoes["F-2"] == 127)
    check(snapshot.letras == ('A'..'Z').map(Char::toString))
    // O Collator pode colocar um label com NBSP inicial antes de A, mesmo que a busca o normalize para Z.
    val misturados = listOf("Zebra", "Alpha", "Zoo", "#fora")
    val grupos = CatalogoSnapshot(misturados, { it }, { it.first().toString() }, { it }, { it })
    check(grupos.apps == misturados)
    check(grupos.linhas == listOf("Z", "Zebra", "Zoo", "A", "Alpha", "#", "#fora")) {
        "As Activities de uma letra não podem aparecer sob outro cabeçalho"
    }
    check(grupos.secoes["A"] == 3 && grupos.posicoes["Zoo"] == 2)
}

private fun verificarDeltaIcone() {
    val fila = FilaIcones<String, String>(4)
    val fora = checkNotNull(fila.pedirComponente("fora"))
    check(fila.entregar(fora, "fora"))
    val alvo = checkNotNull(fila.pedirComponente("alvo"))
    fila.invalidarOnde { it == "alvo" }
    check(!fila.entregar(alvo, "obsoleto") && fila.obter("fora")?.valor == "fora")
    check(fila.pedirComponente("alvo") != null)

    val outraFila = FilaIcones<String, String>(4)
    val emVoo = checkNotNull(outraFila.pedirComponente("nao-afetado"))
    outraFila.invalidarOnde { it == "alvo" }
    check(outraFila.entregar(emVoo, "válido"))
}

private fun verificarEventosCoalescidos() {
    val eventos = MudancasCatalogo()
    eventos.marcarPacote("b")
    val antiga = eventos.fotografar()
    eventos.marcarPacote("a")
    eventos.marcarPacote("b")
    val recente = eventos.fotografar()
    check(antiga.pacotes == setOf("b"))
    check(recente.pacotes == setOf("b", "a"))
    eventos.confirmar(antiga)
    check(eventos.fotografar().pacotes == setOf("b", "a"))
    eventos.confirmar(recente)
    check(eventos.fotografar().pacotes.isEmpty())
    eventos.marcarIntegral()
    eventos.marcarPacote("c")
    check(eventos.fotografar().integral)
    val integracao = eventos.fotografar()
    eventos.marcarPacote("c") // atualização depois da foto do mesmo pacote não pode ser confirmada
    eventos.confirmar(integracao)
    check(eventos.fotografar().integral && eventos.fotografar().pacotes == setOf("c"))
}

private fun verificarMesclaPorPacote() {
    data class Entrada(val nome: String, val pacote: String)
    val ordem = compareBy<Entrada> { it.nome }
    val mantem = Entrada("B", "nao-alterado")
    val anterior = listOf(Entrada("A", "substituir"), mantem, Entrada("C", "substituir"), Entrada("D", "remover"))
    val atualizados = listOf(Entrada("Z", "substituir"), Entrada("E", "substituir"), Entrada("F", "novo"))
    val fim = mesclarPacotes(anterior, atualizados, setOf("substituir", "remover", "novo"), Entrada::pacote, ordem)
    check(fim.map { it.nome } == listOf("B", "E", "F", "Z"))
    check(fim.first() === mantem)
}

fun main() {
    verificarEventosCoalescidos()
    verificarMesclaPorPacote()
    verificarSnapshot()
    verificarDeltaIcone()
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
    fun resolver(vararg visiveis: String) = visiveis.firstNotNullOfOrNull(fila::pedirComponente)
    var imagemNaLinha: String? = "imagem reciclada"
    val vinculoFavorito = VinculoIcone<String, String>("favorito")
    vinculoFavorito.aplicar(fila) { imagemNaLinha = it }
    check(imagemNaLinha == null) // linha clicável já pode usar o placeholder
    val favorito = checkNotNull(resolver("favorito", "favorito", "outro"))
    check(favorito.chave == "favorito")
    check(resolver("favorito", "outro") == null)
    // A linha foi reciclada antes da resolução do favorito.
    val vinculoOutro = VinculoIcone<String, String>("outro")
    vinculoOutro.aplicar(fila) { imagemNaLinha = it }
    check(fila.entregar(favorito, "imagem do favorito"))
    vinculoOutro.aplicar(fila) { imagemNaLinha = it }
    check(imagemNaLinha == null)
    vinculoFavorito.aplicar(fila) { imagemNaLinha = it }
    check(imagemNaLinha == "imagem do favorito")
    vinculoFavorito.aplicar(fila) { error("O mesmo estado não precisa redesenhar") }
    val outro = checkNotNull(resolver("favorito", "outro"))
    check(outro.chave == "outro")
    fila.invalidar()
    check(fila.obter("favorito") == null)
    vinculoFavorito.aplicar(fila) { imagemNaLinha = it }
    check(imagemNaLinha == null)
    check(!fila.entregar(outro, "ícone anterior à atualização"))
    check(fila.obter("outro") == null)
    val novo = checkNotNull(resolver("outro"))
    check(fila.entregar(novo, null))
    check(resolver("outro") == null) // erro/fallback não gera loop
    for (chave in listOf("a", "b")) {
        check(fila.entregar(checkNotNull(resolver(chave)), chave))
    }
    check(fila.obter("outro") == null)
    check(fila.obter("a")?.valor == "a" && fila.obter("b")?.valor == "b")

    val projetados = projetarCatalogo(sequenceOf("a", "a", "b"), { true }, { it }) { "$it!" }
    check(projetados == listOf("a!", "b!"))
    var chamadas = 0
    val interrompido = projetarCatalogo((1..500).asSequence(), { chamadas < 2 }, { it }) { ++chamadas }
    check(interrompido == listOf(1, 2) && chamadas == 2)
    println("Catálogo: snapshot com 624 apps; mescla e ordem por pacote, invalidação seletiva e coalescimento OK.")
}
