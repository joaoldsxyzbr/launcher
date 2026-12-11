package br.com.joaolds.launcher

import android.app.Activity
import android.app.AlertDialog

internal data class EntradaOrganizacao(val id: String, val nome: String)

/** Diálogos nativos com navegação por toque, teclado ou leitor de tela. */
internal class OrganizarFavoritos(private val atividade: Activity) {
    fun editar(
        instalados: List<EntradaOrganizacao>,
        atuais: List<String>,
        aoSalvar: (List<String>) -> Unit,
    ) {
        if (instalados.isEmpty()) {
            AlertDialog.Builder(atividade).setTitle("Editar favoritos")
                .setMessage("Nenhum aplicativo instalado está disponível.")
                .setPositiveButton("Entendi", null).show()
            return
        }
        val idsAtuais = atuais.toSet()
        val disponiveis = instalados.mapTo(HashSet()) { it.id }
        val selecionados = idsAtuais.intersect(disponiveis).toMutableSet()
        AlertDialog.Builder(atividade).setTitle("Editar favoritos")
            .setMultiChoiceItems(
                instalados.map { it.nome }.toTypedArray(),
                BooleanArray(instalados.size) { instalados[it].id in selecionados }
            ) { _, posicao, marcado ->
                val id = instalados[posicao].id
                if (marcado) selecionados.add(id) else selecionados.remove(id)
            }
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar") { _, _ ->
                // Salvar não reordena preferidos já existentes nem apaga itens temporariamente indisponíveis.
                aoSalvar(atuais.filter { it !in disponiveis || it in selecionados } +
                    instalados.map { it.id }.filter { it in selecionados && it !in idsAtuais })
            }.show()
    }

    fun restaurar(ocultas: List<EntradaOrganizacao>, aoRestaurar: (Set<String>) -> Unit) {
        if (ocultas.isEmpty()) return
        val marcadas = mutableSetOf<String>()
        val dialogo = AlertDialog.Builder(atividade).setTitle("Restaurar sugestões ocultas")
            .setMultiChoiceItems(ocultas.map { it.nome }.toTypedArray(), BooleanArray(ocultas.size)) { dialogo, posicao, marcada ->
                if (marcada) marcadas.add(ocultas[posicao].id) else marcadas.remove(ocultas[posicao].id)
                (dialogo as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = marcadas.isNotEmpty()
            }
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Restaurar") { _, _ -> aoRestaurar(marcadas.toSet()) }
            .show()
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
    }
}
