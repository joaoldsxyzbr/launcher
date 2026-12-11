package br.com.joaolds.launcher

import java.net.URI

internal data class PacoteAtualizacao(val id: String, val versao: Long, val assinantes: Set<String>)
internal enum class Compatibilidade { OK, APK_INVALIDO, OUTRO_APP, MESMA_OU_ANTERIOR, ASSINATURA_DIFERENTE }

internal fun validarAtualizacao(instalado: PacoteAtualizacao, candidato: PacoteAtualizacao?): Compatibilidade = when {
    candidato == null -> Compatibilidade.APK_INVALIDO
    candidato.id != instalado.id -> Compatibilidade.OUTRO_APP
    candidato.versao <= instalado.versao -> Compatibilidade.MESMA_OU_ANTERIOR
    instalado.assinantes.isEmpty() || candidato.assinantes != instalado.assinantes -> Compatibilidade.ASSINATURA_DIFERENTE
    else -> Compatibilidade.OK
}

private const val PREFIXO_APK = "https://github.com/joaoldsxyzbr/launcher/releases/download/"
internal fun urlOficialDoApk(tag: String, url: String): Boolean =
    tag.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,79}")) && url == "$PREFIXO_APK$tag/launcher.apk"

internal fun hostDeDownloadPermitido(url: String): Boolean {
    val uri = try { URI(url) } catch (_: Exception) { return false }
    return uri.scheme == "https" && uri.rawUserInfo == null && uri.fragment == null &&
        (uri.port == -1 || uri.port == 443) &&
        uri.host in setOf("release-assets.githubusercontent.com", "objects.githubusercontent.com")
}
