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

    fun grupo(texto: String): String = grupoDaChave(chave(texto))

    fun grupo(nome: Nome): String = grupoDaChave(nome.chave)

    private fun grupoDaChave(chave: String): String {
        val letra = chave.firstOrNull()?.uppercaseChar()
        return if (letra != null && letra in 'A'..'Z') letra.toString() else "#"
    }

    fun bate(nome: String, consulta: String): Boolean {
        val alvo = chave(nome)
        return chave(consulta).split(' ').all { it in alvo }
    }

    data class Resultado<T>(val itens: List<T>, val aproximado: Boolean = false)

    fun <T> ordenar(catalogo: List<T>, consulta: String, rotulo: (T) -> Nome): List<T> =
        chave(consulta).let { procura ->
            if (procura.isEmpty()) catalogo else ordenarNormal(catalogo, procura, procura.split(' '), rotulo)
        }

    fun <T> buscar(
        catalogo: List<T>, consulta: String, rotulo: (T) -> Nome,
        rotuloAlternativo: (T) -> String? = { null },
    ): Resultado<T> {
        val procura = chave(consulta)
        if (procura.isEmpty()) return Resultado(catalogo)
        val termos = procura.split(' ')
        val normais = ordenarNormal(catalogo, procura, termos, rotulo)
        val alternativos = catalogo.filter { item -> rotuloAlternativo(item)?.let { bate(it, procura) } == true }
        val diretos = (normais + alternativos).distinct()
        if (diretos.isNotEmpty()) return Resultado(diretos)
        return talvezAproximar(catalogo, procura, termos, rotulo)
    }

    /** Projeção de uma geração do catálogo visível, em sua ordem original. */
    internal class Indice<T>(
        catalogo: List<T>,
        private val rotulo: (T) -> Nome,
        rotuloAlternativo: (T) -> String?,
    ) {
        private val itens = catalogo.toList()
        private val alternativos = itens.mapNotNull { item ->
            rotuloAlternativo(item)?.let { item to chave(it) }
        }
        private var ultimaConsulta: String? = null
        private var ultimaChave: String? = null
        private var ultimoResultado = Resultado<T>(emptyList())

        fun buscar(consulta: String): Resultado<T> {
            if (consulta == ultimaConsulta) return ultimoResultado
            val procura = chave(consulta)
            ultimaConsulta = consulta
            if (procura == ultimaChave) return ultimoResultado
            ultimaChave = procura
            ultimoResultado = buscarNormalizado(procura)
            return ultimoResultado
        }

        private fun buscarNormalizado(procura: String): Resultado<T> {
            if (procura.isEmpty()) return Resultado(itens)
            val termos = procura.split(' ')
            val normais = ordenarNormal(itens, procura, termos, rotulo)
            val diretos = LinkedHashSet(normais)
            for ((item, alternativo) in alternativos) {
                if (termos.all { it in alternativo }) diretos.add(item)
            }
            if (diretos.isNotEmpty()) return Resultado(diretos.toList())
            return talvezAproximar(itens, procura, termos, rotulo)
        }
    }

    private fun <T> talvezAproximar(
        catalogo: List<T>, procura: String, termos: List<String>, rotulo: (T) -> Nome,
    ): Resultado<T> {
        if (procura.length !in 4..48 || termos.size > 4 ||
            termos.none { it.length >= 4 } || termos.any { termo -> termo.any { !it.isLetterOrDigit() } }
        ) return Resultado(emptyList())
        val aproximados = aproximar(catalogo, termos, rotulo)
        return Resultado(aproximados, aproximado = aproximados.isNotEmpty())
    }

    /** Retém a ordem original (a do catálogo) dentro de cada nível de relevância. */
    private fun <T> ordenarNormal(
        catalogo: List<T>, procura: String, termos: List<String>, rotulo: (T) -> Nome,
    ): List<T> {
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

    private fun <T> aproximar(catalogo: List<T>, termos: List<String>, rotulo: (T) -> Nome): List<T> {
        val nomesInteiros = mutableListOf<T>()
        val outros = mutableListOf<T>()
        candidatos@ for (item in catalogo) {
            val nome = rotulo(item)
            var erros = 0
            for (termo in termos) {
                if (nome.palavras.any { it.startsWith(termo) }) continue
                if (erros > 0 || termo.length < 4 ||
                    nome.palavras.none { umaEdicao(termo, it) }
                ) continue@candidatos
                erros++
            }
            if (erros != 1) continue
            val resultados = if (termos.size == 1 && nome.palavras.size == 1) nomesInteiros else outros
            if (resultados.size < 5) resultados.add(item)
            if (nomesInteiros.size == 5) break
        }
        return (nomesInteiros + outros).take(5)
    }

    /** Uma inserção, remoção, substituição ou inversão de vizinhos (sem matriz de distâncias). */
    private fun umaEdicao(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1 || a == b) return false
        if (a.length != b.length) {
            val menor = if (a.length < b.length) a else b
            val maior = if (a.length > b.length) a else b
            var i = 0
            while (i < menor.length && menor[i] == maior[i]) i++
            return maior.regionMatches(i + 1, menor, i, menor.length - i)
        }
        var i = 0
        while (i < a.length && a[i] == b[i]) i++
        return a.regionMatches(i + 1, b, i + 1, a.length - i - 1) ||
            (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                a.regionMatches(i + 2, b, i + 2, a.length - i - 2))
    }
}
