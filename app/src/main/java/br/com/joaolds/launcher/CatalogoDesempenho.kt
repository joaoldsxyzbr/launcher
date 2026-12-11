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

    fun proximo(visiveis: Iterable<Chave>): Pedido<Chave>? {
        if (emVoo != null) return null
        for (chave in visiveis) {
            if (!memoria.containsKey(chave)) return Pedido(chave, geracao).also { emVoo = it }
        }
        return null
    }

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
