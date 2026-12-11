package br.com.joaolds.launcher

import android.app.Instrumentation
import android.content.Intent
import java.io.File
import java.security.MessageDigest

/** A única fonte de release local existe no APK de instrumentação, que não é distribuído. */
object AtualizacaoE2eFixture {
    @JvmStatic
    fun abrir(runner: Instrumentation) {
        val dados = runner.context.assets.open("launcher-mais-novo.apk").use { it.readBytes() }
        val sha256 = hexadecimal(MessageDigest.getInstance("SHA-256").digest(dados))
        val atividade = runner.startActivitySync(Intent(runner.targetContext, Inicio::class.java)
            .setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        runner.runOnMainSync {
            val fonte = object : CanalAtualizacao {
                override fun release() = ReleaseLauncher(
                    "v0.1.1", "https://github.com/joaoldsxyzbr/launcher/releases/download/v0.1.1/launcher.apk",
                    dados.size.toLong(), sha256
                )
                override fun baixar(release: ReleaseLauncher, destino: File) = destino.writeBytes(dados)
            }
            AtualizadorLauncher(atividade, fonte).abrir()
        }
    }
}
