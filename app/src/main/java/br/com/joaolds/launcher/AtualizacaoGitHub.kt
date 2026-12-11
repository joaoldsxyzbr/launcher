package br.com.joaolds.launcher

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

internal data class ReleaseLauncher(val tag: String, val url: String, val bytes: Long, val sha256: String)
internal class ErroAtualizacao(val motivo: String, causa: Throwable? = null) : IOException(motivo, causa)

internal interface CanalAtualizacao {
    fun release(): ReleaseLauncher
    fun baixar(release: ReleaseLauncher, destino: File)
}

internal object AtualizacaoGitHub : CanalAtualizacao {
    private const val API = "https://api.github.com/repos/joaoldsxyzbr/launcher/releases/latest"
    private const val MAX_METADATA = 256 * 1024
    private const val MAX_APK = 64L * 1024 * 1024

    override fun release(): ReleaseLauncher {
        val conexao = conexao(API)
        try {
            conexao.setRequestProperty("Accept", "application/vnd.github+json")
            conexao.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            when (conexao.responseCode) {
                200 -> Unit
                404 -> throw ErroAtualizacao("Ainda não há uma versão estável publicada no GitHub.")
                403, 429 -> throw ErroAtualizacao("O GitHub limitou a consulta. Tente novamente mais tarde.")
                else -> throw ErroAtualizacao("O GitHub não respondeu à consulta de atualização. Tente novamente mais tarde.")
            }
            val dados = conexao.inputStream.use {
                val buffer = java.io.ByteArrayOutputStream()
                copiarLimitado(it, buffer, MAX_METADATA.toLong())
                JSONObject(buffer.toString("UTF-8"))
            }
            val tag = dados.getString("tag_name")
            if (dados.getBoolean("draft") || dados.getBoolean("prerelease")) {
                throw ErroAtualizacao("Ainda não há uma versão estável publicada no GitHub.")
            }
            val anexos = dados.getJSONArray("assets")
            for (indice in 0 until anexos.length()) {
                val anexo = anexos.getJSONObject(indice)
                if (anexo.optString("name") != "launcher.apk" || anexo.optString("state") != "uploaded") continue
                val url = anexo.optString("browser_download_url")
                val bytes = anexo.optLong("size")
                val digest = anexo.optString("digest").lowercase(Locale.ROOT)
                if (urlOficialDoApk(tag, url) && bytes in 1..MAX_APK && digest.matches(Regex("sha256:[a-f0-9]{64}"))) {
                    return ReleaseLauncher(tag, url, bytes, digest.removePrefix("sha256:"))
                }
            }
            throw ErroAtualizacao("A versão publicada não oferece um APK oficial compatível com a atualização pelo app.")
        } finally {
            conexao.disconnect()
        }
    }

    override fun baixar(release: ReleaseLauncher, destino: File) {
        require(urlOficialDoApk(release.tag, release.url) && release.bytes in 1..MAX_APK)
        var url = release.url
        repeat(4) { tentativa ->
            val c = conexao(url)
            try {
                when (c.responseCode) {
                    301, 302, 303, 307, 308 -> {
                        val proxima = c.getHeaderField("Location").orEmpty()
                        if (tentativa == 3 || !hostDeDownloadPermitido(proxima)) {
                            throw ErroAtualizacao("O GitHub enviou um endereço de download não aceito.")
                        }
                        url = proxima
                    }
                    200 -> {
                        val digest = MessageDigest.getInstance("SHA-256")
                        val bytes = c.inputStream.use { entrada ->
                            destino.outputStream().use { saida -> copiarLimitado(entrada, saida, release.bytes, digest) }
                        }
                        if (bytes != release.bytes || hexadecimal(digest.digest()) != release.sha256) {
                            throw ErroAtualizacao("O arquivo baixado está incompleto ou não confere com o GitHub.")
                        }
                        return
                    }
                    else -> throw ErroAtualizacao("Não foi possível baixar o APK oficial. Tente novamente mais tarde.")
                }
            } finally {
                c.disconnect()
            }
        }
    }

    private fun conexao(url: String): HttpsURLConnection = (URL(url).openConnection() as HttpsURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 12_000
        readTimeout = 15_000
        useCaches = false
        setRequestProperty("Accept-Encoding", "identity")
        setRequestProperty("User-Agent", "LauncherAndroid")
    }

    private fun copiarLimitado(
        entrada: InputStream, saida: OutputStream, max: Long, digest: MessageDigest? = null
    ): Long {
        var total = 0L
        val inicio = System.nanoTime()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            if (Thread.currentThread().isInterrupted || System.nanoTime() - inicio > 60_000_000_000L) {
                throw IOException("Transferência interrompida ou demorada")
            }
            val n = entrada.read(buffer)
            if (n < 0) return total
            total += n
            if (total > max) throw ErroAtualizacao("O arquivo é maior do que o tamanho aceito.")
            digest?.update(buffer, 0, n)
            saida.write(buffer, 0, n)
        }
    }
}

internal fun hexadecimal(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 255) }
