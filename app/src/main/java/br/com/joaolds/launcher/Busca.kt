package br.com.joaolds.launcher

import java.text.Normalizer
import java.util.Locale

object Busca {
    private val marcas = Regex("\\p{M}+")
    private val espacos = Regex("[\\s\\p{Z}]+")
    private val separadoresDePalavra = Regex("[^\\p{L}\\p{N}]+")

    class Nome internal constructor(
        internal val chave: String,
        internal val palavras: List<String>,
    )

    fun chave(texto: String): String =
        Normalizer.normalize(texto, Normalizer.Form.NFD).replace(marcas, "")
            .lowercase(Locale.ROOT).replace(espacos, " ").trim()

    fun nome(rotulo: String): Nome {
        val normalizado = chave(rotulo)
        return Nome(normalizado, normalizado.split(separadoresDePalavra).filter(String::isNotEmpty))
    }

    fun grupo(texto: String): String {
        val letra = chave(texto).firstOrNull()?.uppercaseChar()
        return if (letra != null && letra in 'A'..'Z') letra.toString() else "#"
    }

    fun bate(nome: String, consulta: String): Boolean {
        val alvo = chave(nome)
        return chave(consulta).split(' ').all { it in alvo }
    }

    /** Retém a ordem original (a do catálogo) dentro de cada nível de relevância. */
    fun <T> ordenar(catalogo: List<T>, consulta: String, rotulo: (T) -> Nome): List<T> {
        val procura = chave(consulta)
        if (procura.isEmpty()) return catalogo
        val termos = procura.split(' ')
        val grupos = List(4) { mutableListOf<T>() }
        for (item in catalogo) {
            val nome = rotulo(item)
            val nivel = when {
                nome.chave == procura -> 0
                nome.chave.startsWith(procura) -> 1
                termos.all { termo -> nome.palavras.any { it.startsWith(termo) } } -> 2
                termos.all { it in nome.chave } -> 3
                else -> continue
            }
            grupos[nivel].add(item)
        }
        return grupos.flatten()
    }
}
