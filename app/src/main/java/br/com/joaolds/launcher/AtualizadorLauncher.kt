package br.com.joaolds.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.Executors

internal class AtualizadorLauncher(
    private val atividade: Activity,
    private val canal: CanalAtualizacao = AtualizacaoGitHub
) {
    private val executor = Executors.newSingleThreadExecutor()
    private var dialogo: AlertDialog? = null
    private var ocupado = false
    private data class Pronto(val arquivo: File, val release: ReleaseLauncher)
    private var pronto: Pronto? = null

    fun fechar() {
        dialogo?.dismiss()
        executor.shutdownNow()
    }

    fun abrir() {
        val apk = pronto?.takeIf { it.arquivo.isFile }
        if (apk != null) {
            oferecerInstalacao(apk)
            return
        }
        val versao = instalado().versionName.orEmpty()
        mostrar("Atualizações", "Versão instalada: $versao\n\nA consulta ao GitHub só acontece quando você tocar em Verificar. O launcher não envia sua lista de apps ou favoritos.", "Verificar") {
            executar("Consultando versões no GitHub…", canal::release) { release ->
                mostrar("Atualizações", "Versão publicada: ${release.tag}.\n\nBaixe o APK para verificar se ele é mais novo e tem a mesma assinatura desta instalação.", "Baixar e verificar") {
                    executar("Baixando e verificando o APK…", { prepararApk(release) }, ::oferecerInstalacao)
                }
            }
        }
    }

    private fun prepararApk(release: ReleaseLauncher): Pronto {
        val pasta = File(atividade.cacheDir, "atualizacoes")
        if (!pasta.exists() && !pasta.mkdirs()) throw ErroAtualizacao("Não foi possível preparar o armazenamento da atualização.")
        // URLs concedidas ao instalador são únicas e nunca reaproveitadas.
        pasta.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
        val base = UUID.randomUUID().toString()
        val temporario = File(pasta, "rascunho-$base.apk")
        val arquivo = File(pasta, "$base.apk")
        try {
            canal.baixar(release, temporario)
            validarApk(temporario, release)
            if (!temporario.renameTo(arquivo)) throw ErroAtualizacao("Não foi possível preparar o arquivo para o instalador.")
            return Pronto(arquivo, release)
        } finally {
            temporario.delete()
        }
    }

    private fun validarApk(arquivo: File, release: ReleaseLauncher) {
        if (!arquivo.isFile || arquivo.length() != release.bytes) {
            throw ErroAtualizacao("O arquivo temporário não está mais disponível. Baixe a atualização novamente.")
        }
        val digest = MessageDigest.getInstance("SHA-256")
        arquivo.inputStream().use { entrada ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                val n = entrada.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        if (hexadecimal(digest.digest()) != release.sha256) throw ErroAtualizacao("O arquivo não confere com o GitHub.")
        val atual = pacote(instalado())
        val candidato = atividade.packageManager.getPackageArchiveInfo(arquivo.absolutePath, flagsAssinatura())?.let(::pacote)
        val erro = when (validarAtualizacao(atual, candidato)) {
            Compatibilidade.OK -> null
            Compatibilidade.APK_INVALIDO -> "O arquivo baixado não é um APK Android válido."
            Compatibilidade.OUTRO_APP -> "O APK publicado pertence a outro aplicativo. Nada foi instalado."
            Compatibilidade.MESMA_OU_ANTERIOR -> "A versão publicada não é mais nova do que a instalada."
            Compatibilidade.ASSINATURA_DIFERENTE -> "O APK publicado tem outra assinatura. Esta instalação não pode ser atualizada por cima. APKs de teste podem usar assinaturas diferentes."
        }
        if (erro != null) throw ErroAtualizacao(erro)
    }

    private fun oferecerInstalacao(pacote: Pronto) {
        pronto = pacote
        mostrar("Atualização verificada", "O APK é mais novo e tem a mesma assinatura. A instalação só acontece se você confirmar na tela do Android.", "Abrir instalador") {
            if (atividade.packageManager.canRequestPackageInstalls()) {
                executar("Revalidando o APK…", {
                    try {
                        validarApk(pacote.arquivo, pacote.release)
                        pacote.arquivo
                    } catch (erro: Exception) {
                        pacote.arquivo.delete()
                        throw erro
                    }
                }) {
                    dialogo?.dismiss()
                    instalar(it)
                }
            } else {
                mostrar("Permissão do Android", "O Android não autoriza este app a abrir o instalador. Se quiser continuar, permita a instalação por esta fonte nas configurações do Android. Depois volte a Atualizações.", "Abrir configurações") {
                    try {
                        atividade.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${atividade.packageName}")))
                    } catch (_: ActivityNotFoundException) {
                        mostrar("Atualização não instalada", "O Android deste dispositivo não oferece essa configuração.")
                    } catch (_: SecurityException) {
                        mostrar("Atualização não instalada", "A política deste dispositivo não permite alterar essa configuração.")
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun instalar(arquivo: File) {
        if (!arquivo.isFile) {
            pronto = null
            mostrar("Atualização não instalada", "O Android removeu o arquivo temporário. Baixe-o novamente.")
            return
        }
        val uri = Uri.Builder().scheme("content").authority("${atividade.packageName}.atualizacao")
            .appendPath(arquivo.name).build()
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, ApkAtualizacaoProvider.MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val alvo = atividade.packageManager.resolveActivity(intent, PackageManager.MATCH_SYSTEM_ONLY or PackageManager.MATCH_DEFAULT_ONLY)
        if (alvo == null) {
            mostrar("Atualização não instalada", "O instalador do sistema não está disponível neste dispositivo.")
            return
        }
        intent.setClassName(alvo.activityInfo.packageName, alvo.activityInfo.name)
        try {
            atividade.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            mostrar("Atualização não instalada", "O Android não conseguiu abrir o instalador.")
        } catch (_: SecurityException) {
            mostrar("Atualização não instalada", "O Android bloqueou a abertura do instalador.")
        }
    }

    @Suppress("DEPRECATION")
    private fun instalado(): PackageInfo = atividade.packageManager.getPackageInfo(atividade.packageName, flagsAssinatura())

    @Suppress("DEPRECATION")
    private fun flagsAssinatura(): Int = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private fun pacote(info: PackageInfo): PacoteAtualizacao {
        val signatarios = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
        val hashes = signatarios.orEmpty().map { hexadecimal(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }.toSet()
        val versao = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return PacoteAtualizacao(info.packageName, versao, hashes)
    }

    private fun <T> executar(mensagem: String, tarefa: () -> T, sucesso: (T) -> Unit) {
        if (ocupado) return
        ocupado = true
        mostrar("Atualizações", mensagem, bloqueado = true)
        executor.execute {
            val resultado = runCatching(tarefa)
            atividade.runOnUiThread {
                if (atividade.isDestroyed || atividade.isFinishing) return@runOnUiThread
                ocupado = false
                resultado.fold(sucesso) { erro ->
                    val motivo = (erro as? ErroAtualizacao)?.motivo ?: "Não foi possível verificar a atualização. Confira a internet e tente novamente."
                    mostrar("Atualizações", motivo)
                }
            }
        }
    }

    private fun mostrar(titulo: String, mensagem: String, acao: String? = null, bloqueado: Boolean = false, tocar: () -> Unit = {}) {
        dialogo?.dismiss()
        dialogo = AlertDialog.Builder(atividade).setTitle(titulo).setMessage(mensagem)
            .setCancelable(!bloqueado).apply {
                if (!bloqueado) setNegativeButton("Fechar", null)
                if (acao != null) setPositiveButton(acao) { _, _ -> tocar() }
            }.show()
    }
}
