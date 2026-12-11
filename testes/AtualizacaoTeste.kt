package br.com.joaolds.launcher

fun main() {
    val instalado = PacoteAtualizacao("br.com.joaolds.launcher", 5, setOf("A"))
    fun valida(candidato: PacoteAtualizacao?) = validarAtualizacao(instalado, candidato)
    check(valida(instalado.copy(versao = 6)) == Compatibilidade.OK)
    check(valida(null) == Compatibilidade.APK_INVALIDO)
    check(valida(instalado.copy(versao = 6, id = "outro")) == Compatibilidade.OUTRO_APP)
    check(valida(instalado.copy(versao = 4)) == Compatibilidade.MESMA_OU_ANTERIOR)
    check(valida(instalado) == Compatibilidade.MESMA_OU_ANTERIOR)
    check(valida(instalado.copy(versao = 6, assinantes = setOf("B"))) == Compatibilidade.ASSINATURA_DIFERENTE)
    check(valida(instalado.copy(versao = 6, assinantes = setOf("A", "B"))) == Compatibilidade.ASSINATURA_DIFERENTE)
    check(valida(instalado.copy(versao = 6, assinantes = emptySet())) == Compatibilidade.ASSINATURA_DIFERENTE)
    check(validarAtualizacao(instalado.copy(assinantes = emptySet()), instalado.copy(versao = 6, assinantes = emptySet())) == Compatibilidade.ASSINATURA_DIFERENTE)
    val oficial = "https://github.com/joaoldsxyzbr/launcher/releases/download/v1.2.3/launcher.apk"
    check(urlOficialDoApk("v1.2.3", oficial))
    check(!urlOficialDoApk("v1.2.3", oficial.replace("launcher/releases", "outro/releases")))
    check(!urlOficialDoApk("../v1.2.3", oficial))
    check(!urlOficialDoApk("v1.2.3", oficial + "?token=1"))
    check(!urlOficialDoApk("v1.2.3", oficial.replace("https", "http")))
    check(hostDeDownloadPermitido("https://release-assets.githubusercontent.com/path?token=teste"))
    check(!hostDeDownloadPermitido("https://release-assets.githubusercontent.com.evil.test/apk"))
    check(!hostDeDownloadPermitido("https://release-assets.githubusercontent.com:404/apk"))
    check(!hostDeDownloadPermitido("https://usuario@release-assets.githubusercontent.com/apk"))
    check(!hostDeDownloadPermitido("https://evil.test@release-assets.githubusercontent.com/apk#fragmento"))
    check(!hostDeDownloadPermitido("http://release-assets.githubusercontent.com/apk"))
    println("19 casos de segurança do atualizador passaram")
}
