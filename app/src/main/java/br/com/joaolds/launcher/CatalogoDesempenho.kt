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
    private var emVooInvalido = false

    init { require(limite > 0) }

    fun obter(chave: Chave): Entrada<Valor>? = memoria[chave]

    fun pedirComponente(chave: Chave): Pedido<Chave>? =
        if (emVoo != null || memoria.containsKey(chave)) null
        else Pedido(chave, geracao).also {
            emVoo = it
            emVooInvalido = false
        }

    fun entregar(pedido: Pedido<Chave>, valor: Valor?): Boolean {
        if (pedido !== emVoo) return false
        emVoo = null
        if (pedido.geracao != geracao || emVooInvalido) return false
        memoria[pedido.chave] = Entrada(valor)
        if (memoria.size > limite) memoria.remove(memoria.entries.first().key)
        return true
    }

    fun invalidarOnde(alvo: (Chave) -> Boolean) {
        memoria.keys.removeAll(alvo)
        if (emVoo?.chave?.let(alvo) == true) emVooInvalido = true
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

/** Projeção pronta para instalar na interface; construída e preenchida no executor de catálogo. */
internal class CatalogoSnapshot<App, Linha>(
    ordenados: List<App>,
    chave: (App) -> String,
    secao: (App) -> String,
    cabecalho: (String) -> Linha,
    linha: (App) -> Linha,
) {
    val apps: List<App> = ordenados.toList()
    val porId: Map<String, App> = apps.associateBy(chave)
    val letras: List<String>
    val linhas: List<Linha>
    val secoes: Map<String, Int>
    val posicoes: Map<String, Int>

    init {
        val linhasLocais = ArrayList<Linha>(apps.size + 27)
        val secoesLocais = linkedMapOf<String, Int>()
        val posicoesLocais = hashMapOf<String, Int>()
        // A ordenação usa o rótulo exibido, mas a letra vem do rótulo normalizado.
        // Um espaço inicial pode separar duas entradas de uma letra no Collator.
        for ((letra, grupo) in apps.groupBy(secao)) {
            secoesLocais[letra] = linhasLocais.size
            linhasLocais.add(cabecalho(letra))
            for (app in grupo) {
                posicoesLocais[chave(app)] = linhasLocais.size
                linhasLocais.add(linha(app))
            }
        }
        letras = secoesLocais.keys.toList()
        linhas = linhasLocais.toList()
        secoes = secoesLocais.toMap()
        posicoes = posicoesLocais.toMap()
    }
}

/** Acumula deltas até o snapshot vencedor ser publicado. Usada somente pela UI. */
internal class MudancasCatalogo {
    data class Lote(val integral: Boolean, val pacotes: Set<String>, val versao: Long)

    private var integral = false
    private var versao = 0L
    private val pacotes = linkedSetOf<String>()

    fun marcarIntegral() {
        versao++
        integral = true
    }

    fun marcarPacote(pacote: String) {
        versao++
        pacotes.add(pacote)
    }

    fun fotografar() = Lote(integral, pacotes.toSet(), versao)

    fun confirmar(lote: Lote) {
        if (lote.versao != versao) return
        integral = false
        pacotes.clear()
    }
}

/** Remove todas as Activities dos pacotes alterados, reinsere as atuais e preserva o resto. */
internal fun <App> mesclarPacotes(
    anterior: List<App>, atualizados: List<App>, pacotes: Set<String>,
    pacote: (App) -> String, ordem: Comparator<App>,
): List<App> {
    val novos = atualizados.sortedWith(ordem)
    val mesclados = ArrayList<App>(anterior.size + novos.size)
    var proximo = 0
    for (app in anterior) {
        if (pacote(app) in pacotes) continue
        while (proximo < novos.size && ordem.compare(novos[proximo], app) < 0) {
            mesclados.add(novos[proximo++])
        }
        mesclados.add(app)
    }
    while (proximo < novos.size) mesclados.add(novos[proximo++])
    return mesclados
}
