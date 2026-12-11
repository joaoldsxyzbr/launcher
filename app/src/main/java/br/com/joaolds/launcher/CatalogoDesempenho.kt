package br.com.joaolds.launcher

/** Um trabalho em voo e apenas o pedido mais recente pendente. Chamadas no thread da UI,
 * exceto [atual], que o trabalhador consulta antes de cada registro. */
internal class RecargaCatalogo {
    @Volatile private var ultima = 0L
    @Volatile private var fechada = false
    private var emVoo: Long? = null

    fun pedir(): Long? {
        if (fechada) return null
        ultima++
        return if (emVoo == null) ultima.also { emVoo = it } else null
    }

    fun atual(geracao: Long) = !fechada && geracao == ultima

    fun concluir(geracao: Long): Long? {
        if (fechada || emVoo != geracao) return null
        emVoo = null
        return if (geracao != ultima) ultima.also { emVoo = it } else null
    }

    fun fechar() {
        fechada = true
        emVoo = null
    }
}

internal fun <Origem, Chave, Destino> projetarCatalogo(
    origem: Sequence<Origem>,
    atual: () -> Boolean,
    chave: (Origem) -> Chave,
    projetar: (Origem) -> Destino,
): List<Destino> {
    val vistos = hashSetOf<Chave>()
    val resultado = arrayListOf<Destino>()
    val itens = origem.iterator()
    while (atual() && itens.hasNext()) {
        val item = itens.next()
        if (vistos.add(chave(item))) resultado.add(projetar(item))
    }
    return resultado
}

/** Sem fila acumulada: escolhe o primeiro visível ainda não resolvido ao liberar o trabalhador. */
internal class FilaIcones<Chave, Valor>(private val limite: Int) {
    class Pedido<Chave>(val chave: Chave, val geracao: Long)
    class Entrada<Valor>(val valor: Valor?)

    var geracao = 0L
        private set
    private val memoria = LinkedHashMap<Chave, Entrada<Valor>>(16, .75f, true)
    private var emVoo: Pedido<Chave>? = null

    init { require(limite > 0) }

    fun obter(chave: Chave): Entrada<Valor>? = memoria[chave]

    fun pedirComponente(chave: Chave): Pedido<Chave>? =
        if (emVoo != null || memoria.containsKey(chave)) null
        else Pedido(chave, geracao).also { emVoo = it }

    fun entregar(pedido: Pedido<Chave>, valor: Valor?): Boolean {
        if (pedido !== emVoo) return false
        emVoo = null
        if (pedido.geracao != geracao) return false
        memoria[pedido.chave] = Entrada(valor)
        if (memoria.size > limite) memoria.remove(memoria.entries.first().key)
        return true
    }

    fun invalidar() {
        geracao++
        memoria.clear()
        // O trabalhador antigo pode terminar, mas não publica nem cria uma segunda tarefa em paralelo.
    }
}

/** Ligação de uma ImageView com um componente. Uma vista reciclada recebe outra ligação. */
internal class VinculoIcone<Chave, Valor>(private val chave: Chave) {
    private var geracao = -1L
    private var exibido: FilaIcones.Entrada<Valor>? = null

    fun aplicar(fila: FilaIcones<Chave, Valor>, exibir: (Valor?) -> Unit) {
        val cache = fila.obter(chave)
        val novaGeracao = fila.geracao
        if (geracao == novaGeracao && exibido === cache) return
        geracao = novaGeracao
        exibido = cache
        exibir(cache?.valor)
    }
}
