package br.com.joaolds.launcher

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest

internal object IconeDados {
    private val recurso = Regex("[a-zA-Z0-9_]{1,128}")

    fun nomeArquivo(componente: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(componente.toByteArray(Charsets.UTF_8))
        val hex = "0123456789abcdef"
        return buildString(68) {
            for (byte in digest) {
                val valor = byte.toInt() and 0xff
                append(hex[valor ushr 4])
                append(hex[valor and 0xf])
            }
            append(".png")
        }
    }

    fun nomeRecurso(valor: String?): String? = valor?.takeIf(recurso::matches)

    fun lerLimitado(entrada: InputStream, maximo: Int): ByteArray? {
        require(maximo > 0)
        val saida = ByteArrayOutputStream(minOf(8192, maximo))
        val buffer = ByteArray(8192)
        var restante = maximo
        while (true) {
            // Lê no máximo um byte além do limite para distinguir EOF de excesso.
            val n = entrada.read(buffer, 0, minOf(buffer.size, restante + 1))
            if (n == -1) return saida.toByteArray()
            if (n == 0 || n > restante) return null
            saida.write(buffer, 0, n)
            restante -= n
        }
    }

    inline fun <T> priorizar(local: () -> T?, pacote: () -> T?, nativo: () -> T?): T? =
        local() ?: pacote() ?: nativo()
}
