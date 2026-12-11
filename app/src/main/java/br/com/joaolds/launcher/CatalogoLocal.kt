package br.com.joaolds.launcher

import android.content.SharedPreferences

/** Preferências locais; nunca modifica o Android nem as listas persistidas de favoritos/recentes. */
internal class CatalogoLocal(private val prefs: SharedPreferences) {
    companion object {
        private const val OCULTOS = "apps_ocultos"
        private const val PREFIXO_APELIDO = "apelido:"
        const val ERRO_APELIDO = "Use entre 1 e 40 caracteres e uma única linha."
    }

    fun apelido(id: String): String? = prefs.getString(PREFIXO_APELIDO + id, null)

    fun salvarApelido(id: String, valor: String): Boolean {
        val nome = valor.trim()
        if (nome.isEmpty() || nome.codePointCount(0, nome.length) > 40 ||
            nome.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) return false
        prefs.edit().putString(PREFIXO_APELIDO + id, nome).apply()
        return true
    }

    fun removerApelido(id: String) {
        prefs.edit().remove(PREFIXO_APELIDO + id).apply()
    }

    fun ocultos(): Set<String> = prefs.getStringSet(OCULTOS, emptySet()).orEmpty().toSet()

    fun alterarVisibilidade(id: String, ocultar: Boolean) {
        val itens = ocultos()
        prefs.edit().putStringSet(OCULTOS, if (ocultar) itens + id else itens - id).apply()
    }
}
