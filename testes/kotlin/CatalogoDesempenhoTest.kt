package br.com.joaolds.launcher

// Rode com os mesmos arquivos Kotlin puros dos demais testes de testes/kotlin.
private fun verificarSnapshot() {
    val tipo = runCatching { Class.forName("br.com.joaolds.launcher.CatalogoSnapshot") }.getOrNull()
    check(tipo != null) { "Falta o snapshot pré-calculado de catálogo" }
    val ordenados = ('A'..'Z').flatMap { letra -> (1..24).map { "$letra-$it" } }
    val chave: (String) -> String = { it }
    val secao: (String) -> String = { it.first().toString() }
    val linha: (String) -> String = { "item:$it" }
    val cabecalho: (String) -> String = { "secao:$it" }
    val snapshot = tipo.constructors.single().newInstance(ordenados, chave, secao, cabecalho, linha)
    val linhas = tipo.getMethod("getLinhas").invoke(snapshot) as List<*>
    val secoes = tipo.getMethod("getSecoes").invoke(snapshot) as Map<*, *>
    val posicoes = tipo.getMethod("getPosicoes").invoke(snapshot) as Map<*, *>
    check(linhas.size == 650 && linhas[75] == "secao:D")
    check(secoes["F"] == 125 && posicoes["F-2"] == 127)
}

private fun verificarDeltaIcone() {
    val fila = FilaIcones<String, String>(4)
    val fora = checkNotNull(fila.pedirComponente("fora"))
    check(fila.entregar(fora, "fora"))
    val alvo = checkNotNull(fila.pedirComponente("alvo"))
    val invalidar = FilaIcones::class.java.methods.singleOrNull {
        it.name == "invalidarOnde" && it.parameterCount == 1
    }
    check(invalidar != null) { "Falta invalidação seletiva de ícones" }
    val teste: (String) -> Boolean = { it == "alvo" }
    invalidar.invoke(fila, teste)
    check(!fila.entregar(alvo, "obsoleto") && fila.obter("fora")?.valor == "fora")
    check(fila.pedirComponente("alvo") != null)
}

private fun verificarEventosCoalescidos() {
    val tipo = runCatching { Class.forName("br.com.joaolds.launcher.MudancasCatalogo") }.getOrNull()
    check(tipo != null) { "Falta preservar pacotes distintos enquanto uma atualização está em voo" }
    val eventos = tipo.constructors.single().newInstance()
    val pacote = tipo.getMethod("marcarPacote", String::class.java)
    val integral = tipo.getMethod("marcarIntegral")
    val capturar = tipo.getMethod("fotografar")
    pacote.invoke(eventos, "b")
    val antiga = capturar.invoke(eventos)
    pacote.invoke(eventos, "a")
    pacote.invoke(eventos, "b")
    val recente = capturar.invoke(eventos)
    val lote = recente.javaClass
    val confirmar = tipo.getMethod("confirmar", lote)
    val pacotes = lote.getMethod("getPacotes")
    val ehIntegral = lote.getMethod("getIntegral")
    check(pacotes.invoke(antiga) == setOf("b"))
    check(pacotes.invoke(recente) == setOf("b", "a"))
    confirmar.invoke(eventos, antiga)
    check(pacotes.invoke(capturar.invoke(eventos)) == setOf("b", "a"))
    confirmar.invoke(eventos, recente)
    check(pacotes.invoke(capturar.invoke(eventos)) == emptySet<String>())
    integral.invoke(eventos)
    pacote.invoke(eventos, "c")
    check(ehIntegral.invoke(capturar.invoke(eventos)) == true)
}

fun main() {
    verificarEventosCoalescidos()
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
    println("Catálogo: 500 pedidos, 2 execuções e 1 geração publicável; fila e invalidação de ícones OK.")
}
