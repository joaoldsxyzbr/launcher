package br.com.joaolds.launcher

import java.text.Normalizer
import java.util.Locale

object Busca {
    private val marcas = Regex("\\p{M}+")
    private val separadores = Regex("\\s+")

    fun chave(texto: String): String =
        Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(marcas, "").lowercase(Locale.ROOT).trim()

    fun grupo(texto: String): String {
        val letra = chave(texto).firstOrNull()?.uppercaseChar()
        return if (letra != null && letra in 'A'..'Z') letra.toString() else "#"
    }

    fun bate(nome: String, consulta: String): Boolean {
        val alvo = chave(nome)
        return chave(consulta).split(separadores).all { it in alvo }
    }
}
