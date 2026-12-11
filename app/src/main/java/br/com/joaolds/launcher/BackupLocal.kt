package br.com.joaolds.launcher

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException

/** Formato local intencionalmente limitado a favoritos e lado do índice. */
internal object BackupLocal {
    data class Dados(val favoritos: List<String>, val indiceEsquerdo: Boolean)

    class Invalido(mensagem: String) : IllegalArgumentException(mensagem)

    private const val cabecalho = "MeusAppsBackup/1"
    private const val limiteBytes = 512 * 1024
    private const val limiteFavoritos = 4096
    private const val limiteComponente = 512
    private val pacoteValido = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)*")

    fun gravar(dados: Dados): ByteArray {
        val favoritos = normalizar(dados.favoritos)
        val bytes = buildString {
            appendLine(cabecalho)
            appendLine(if (dados.indiceEsquerdo) "indice=esquerda" else "indice=direita")
            appendLine("favoritos=${favoritos.size}")
            favoritos.forEach { append("favorito="); appendLine(it) }
        }.encodeToByteArray()
        if (bytes.size > limiteBytes) throw Invalido("O backup excede 512 KB.")
        return bytes
    }

    fun ler(entrada: InputStream): Dados {
        val conteudo = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val lidos = entrada.read(buf, 0, minOf(buf.size, limiteBytes + 1 - conteudo.size()))
            if (lidos < 0) break
            if (lidos == 0) throw Invalido("Não foi possível ler o backup completo.")
            conteudo.write(buf, 0, lidos)
            if (conteudo.size() > limiteBytes) throw Invalido("O backup excede 512 KB.")
        }
        val texto = try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(conteudo.toByteArray())).toString()
        } catch (_: CharacterCodingException) {
            throw Invalido("O backup precisa estar em UTF-8.")
        }
        if (!texto.endsWith('\n')) throw Invalido("Backup incompleto ou inválido.")
        val linhas = texto.replace("\r\n", "\n").removeSuffix("\n").split('\n')
        if (linhas.firstOrNull() != cabecalho) throw Invalido("Formato ou versão de backup incompatível.")
        val esquerda = when (linhas.getOrNull(1)) {
            "indice=esquerda" -> true
            "indice=direita" -> false
            else -> throw Invalido("O backup não informa um lado válido para o índice.")
        }
        val linhaQuantidade = linhas.getOrNull(2).orEmpty()
        val quantidade = linhaQuantidade.takeIf { it.startsWith("favoritos=") }
            ?.removePrefix("favoritos=")?.toIntOrNull()
        if (quantidade == null || quantidade !in 0..limiteFavoritos || quantidade != linhas.size - 3) {
            throw Invalido("Quantidade de favoritos inválida; o backup pode estar incompleto.")
        }
        val favoritos = linhas.drop(3).map { linha ->
            if (!linha.startsWith("favorito=")) throw Invalido("O backup contém um campo desconhecido.")
            linha.removePrefix("favorito=")
        }
        return Dados(normalizar(favoritos), esquerda)
    }

    private fun normalizar(favoritos: List<String>): List<String> {
        if (favoritos.size > limiteFavoritos) throw Invalido("O backup contém favoritos demais.")
        val vistos = HashSet<String>()
        return favoritos.map { id ->
            val barra = id.indexOf('/')
            if (id.length > limiteComponente || barra <= 0 || barra == id.lastIndex) {
                throw Invalido("O backup contém um identificador de app inválido.")
            }
            val pacote = id.substring(0, barra)
            val classe = id.substring(barra + 1).let { if (it.startsWith(".")) pacote + it else it }
            if (!pacoteValido.matches(pacote) || !classe.split('.').all(::identificadorJava)) {
                throw Invalido("O backup contém um identificador de app inválido.")
            }
            val curta = if (classe.startsWith("$pacote.")) classe.removePrefix(pacote) else classe
            val idNormalizado = "$pacote/$curta"
            if (!vistos.add(idNormalizado)) throw Invalido("O backup contém favoritos duplicados.")
            idNormalizado
        }
    }

    private fun identificadorJava(texto: String): Boolean {
        if (texto.isEmpty() || !Character.isJavaIdentifierStart(texto.codePointAt(0))) return false
        var i = 0
        while (i < texto.length) {
            val codigo = texto.codePointAt(i)
            if (!Character.isJavaIdentifierPart(codigo) || Character.isIdentifierIgnorable(codigo)) return false
            i += Character.charCount(codigo)
        }
        return true
    }
}
