package br.com.joaolds.launcher

import android.content.ComponentName
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class GrupoFavorito(val id: String, val nome: String, val chaves: List<String>)

/** Guarda grupos separadamente dos favoritos; a ordem e os IDs do catálogo não mudam. */
internal class GruposFavoritos(private val prefs: SharedPreferences) {
    companion object {
        const val CHAVE = "grupos_favoritos_v1"
        const val LIMITE = 12
        const val MINIMO_APPS = 2
        const val MAXIMO_APPS = 16
    }

    fun listar(): List<GrupoFavorito> = runCatching {
        val dados = JSONArray(prefs.getString(CHAVE, "[]"))
        (0 until minOf(dados.length(), LIMITE)).mapNotNull { i ->
            val dado = dados.optJSONObject(i) ?: return@mapNotNull null
            val apps = dado.optJSONArray("apps") ?: return@mapNotNull null
            val nome = dado.optString("nome")
            val id = dado.optString("id")
            if (!nomeValido(nome) || id.isBlank() || id.length > 64) return@mapNotNull null
            val chaves = (0 until minOf(apps.length(), MAXIMO_APPS)).map { apps.optString(it) }
                .filter { ComponentName.unflattenFromString(it) != null }.distinct()
            if (chaves.size < MINIMO_APPS) null else GrupoFavorito(id, nome, chaves)
        }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    fun nomeValido(nome: String): Boolean =
        nome.isNotBlank() && nome.codePointCount(0, nome.length) <= 40 &&
            nome.none { Character.isISOControl(it) || it == '\u2028' || it == '\u2029' }

    fun salvar(id: String?, nome: String, chaves: List<String>): Boolean {
        val normalizado = nome.trim()
        val atuais = listar()
        val apps = chaves.distinct()
        if (!nomeValido(normalizado) || atuais.any { it.id != id && it.nome.equals(normalizado, true) } ||
            apps.size !in MINIMO_APPS..MAXIMO_APPS || apps.any { ComponentName.unflattenFromString(it) == null }) return false
        if (id == null && atuais.size >= LIMITE) return false
        if (id != null && atuais.none { it.id == id }) return false
        val grupo = GrupoFavorito(id ?: UUID.randomUUID().toString(), normalizado, apps)
        gravar(if (id == null) atuais + grupo else atuais.map { if (it.id == id) grupo else it })
        return true
    }

    fun remover(id: String) {
        gravar(listar().filterNot { it.id == id })
    }

    private fun gravar(grupos: List<GrupoFavorito>) {
        val dados = JSONArray()
        grupos.forEach {
            dados.put(JSONObject().put("id", it.id).put("nome", it.nome).put("apps", JSONArray(it.chaves)))
        }
        prefs.edit().putString(CHAVE, dados.toString()).apply()
    }
}
