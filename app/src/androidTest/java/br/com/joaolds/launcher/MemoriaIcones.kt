package br.com.joaolds.launcher

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import java.util.IdentityHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Executado apenas no AVD do laboratório. Nunca incluído no APK do usuário. */
class MemoriaIcones : Instrumentation() {
    private val titulo = "A Fixture 000"
    private lateinit var inicio: Activity
    private lateinit var lista: ListView
    @Volatile private var inicioRetomado: Activity? = null
    private val vistos = mutableSetOf<String>()

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun callActivityOnResume(activity: Activity) {
        super.callActivityOnResume(activity)
        if (activity.javaClass.name == "br.com.joaolds.launcher.Inicio") inicioRetomado = activity
    }

    override fun onStart() {
        try {
            val contexto = targetContext
            check(contexto.getSharedPreferences("launcher", 0).edit()
                .putString("favoritos", "br.com.joaolds.fixtureicones/.Fixture000").commit())
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setClassName(contexto.packageName, "br.com.joaolds.launcher.Inicio")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            inicio = startActivitySync(intent)
            val aliases = contexto.packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage("br.com.joaolds.fixtureicones"), 0
            ).map { it.activityInfo.name }.toSet()
            check(aliases.size == 240) { "Somente ${aliases.size} aliases encontrados" }
            lista = ui { encontrarLista(inicio.window.decorView) ?: error("ListView ausente") }

            esperar("favorito inicial") { pronta() }
            quadro()
            registrarPss("inicio")
            val forma = Class.forName("br.com.joaolds.launcher.Inicio\$Tela")
            val trocar = inicio.javaClass.getDeclaredMethod("trocar", forma).apply { isAccessible = true }
            val apps = checkNotNull(forma.enumConstants).single { it.toString() == "APPS" }
            ui { trocar.invoke(inicio, apps) }
            esperar("catálogo sintético") { lista.adapter.count >= 240 }
            val total = ui { lista.adapter.count }
            val passo = ui { (lista.childCount / 2).coerceAtLeast(2) }
            val posicoes = (0 until total step passo).toList()
            repeat(3) {
                for (pos in posicoes + posicoes.asReversed()) {
                    // Cabeçalhos de seção não são selecionáveis: A posição proposta deve
                    // ficar visível, não necessariamente se tornar a primeira linha.
                    ui { lista.setSelectionFromTop(pos, 0) }
                    quadro()
                    // A própria lista pode normalizar posições. A cobertura mínima é
                    // verificada pelos ícones realmente desenhados, não pelo índice pedido.
                    // Espera curta e constante para que o pipeline de ícones da janela carregue os itens.
                    SystemClock.sleep(32)
                    ui { observarVisiveis() }
                }
                swipe(true)
                swipe(false)
            }
            check(vistos.size > 96) { "Somente ${vistos.size} ícones sintéticos renderizados" }
            SystemClock.sleep(350)
            registrarPss("rolagem")
            Log.i(TAG, "fixture_vistos=${vistos.size} linhas_total=$total pid=${Process.myPid()}")

            // O Android pode trazer de volta a Activity existente sem reiniciar a tela.
            // Depois de aquecer Todas as apps, saia pela navegação normal antes dos ciclos.
            shell("input keyevent KEYCODE_BACK")
            esperar("Início antes dos retornos") { pronta() }
            quadro()
            var retornos = 0
            for (ciclo in 1..20) {
                val anterior = inicio
                val settings = shell("am start -W -a android.settings.SETTINGS")
                try {
                    check("Status: ok" in settings) { "Configurações não confirmou a abertura: $settings" }
                    esperar("Configurações no retorno $ciclo") { !inicio.hasWindowFocus() }
                    val t0 = SystemClock.elapsedRealtimeNanos()
                    shell("input keyevent KEYCODE_HOME")
                    esperar("favorito no retorno $ciclo") {
                        val atual = inicioRetomado
                        if (atual != null && atual !== inicio) {
                            val ativa = encontrarLista(atual.window.decorView)
                            if (ativa != null) {
                                inicio = atual
                                lista = ativa
                            }
                        }
                        pronta()
                    }
                    quadro()
                    val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6
                    Log.i(TAG, "retorno $ciclo $ms")
                    Log.i(TAG, "instancia $ciclo nova=${inicio !== anterior}")
                    retornos++
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "home_incompleto ciclo=$ciclo diagnóstico=${e.message}")
                    Log.e(TAG, "ultima_activity ${shell("dumpsys activity activities").lineSequence()
                        .filter { it.contains("ResumedActivity") || it.contains("mFocused") }
                        .joinToString(" ").take(1200)}")
                    Log.e(TAG, "ultimo_foco ${shell("dumpsys window").lineSequence()
                        .filter { it.contains("mCurrentFocus") || it.contains("mFocusedApp") }
                        .joinToString(" ").take(800)}")
                    Log.e(TAG, "launcher ${ui { "focus=${inicio.hasWindowFocus()} destroyed=${inicio.isDestroyed} labels=${linhas().take(3).map { it.first }}" }}")
                    break
                }
            }
            registrarPss("apos_retornos")
            finish(Activity.RESULT_OK, Bundle().apply { putString("medicao", "memória OK: $retornos retornos confirmados") })
        } catch (e: Throwable) {
            Log.e(TAG, "Rodada inválida", e)
            finish(Activity.RESULT_CANCELED, Bundle().apply { putString("stream", "FALHOU: $e\n") })
        }
    }

    private fun swipe(baixo: Boolean) {
        val c = ui {
            val p = IntArray(2)
            lista.getLocationOnScreen(p)
            intArrayOf(p[0] + lista.width / 2, p[1] + lista.height / 3, p[1] + 2 * lista.height / 3)
        }
        val (de, ate) = if (baixo) c[2] to c[1] else c[1] to c[2]
        shell("input swipe ${c[0]} $de ${c[0]} $ate 220")
        SystemClock.sleep(200)
    }

    private fun observarVisiveis() {
        linhas().forEach { (nome, bitmap) -> if (bitmap != null && nome.contains(" Fixture ")) vistos.add(nome) }
    }

    private fun linhas(): List<Pair<String, Bitmap?>> = (0 until lista.childCount).mapNotNull { i ->
        val linha = lista.getChildAt(i) as? ViewGroup ?: return@mapNotNull null
        val nome = linha.getChildAt(1) as? TextView ?: return@mapNotNull null
        val imagem = linha.getChildAt(0) as? ImageView ?: return@mapNotNull null
        if (!linha.isShown || linha.bottom <= 0 || linha.top >= lista.height) return@mapNotNull null
        nome.text.toString() to (imagem.drawable as? BitmapDrawable)?.bitmap
    }

    private fun pronta() = inicio.hasWindowFocus() && !inicio.isDestroyed &&
        rotuloNaArvore(inicio.window.decorView, "FAVORITOS") &&
        linhas().any { (nome, imagem) -> nome == titulo && imagem != null }

    private fun rotuloNaArvore(view: View, texto: String): Boolean =
        (view is TextView && view.isShown && view.text.toString() == texto) ||
            (view is ViewGroup && (0 until view.childCount).any { rotuloNaArvore(view.getChildAt(it), texto) })

    private fun quadro() {
        val concluido = CountDownLatch(1)
        ui {
            val decor = inicio.window.decorView
            check(decor.isHardwareAccelerated)
            decor.viewTreeObserver.registerFrameCommitCallback { concluido.countDown() }
            decor.invalidate()
        }
        check(concluido.await(3, TimeUnit.SECONDS)) { "Frame não confirmado" }
    }

    private fun registrarPss(etapa: String) {
        val texto = shell("dumpsys meminfo ${Process.myPid()}")
        check(Regex("TOTAL PSS:\\s+\\d+").containsMatchIn(texto))
        val bitmaps = ui {
            val dedup = IdentityHashMap<Bitmap, Boolean>()
            linhas().forEach { (_, bitmap) -> if (bitmap != null) dedup[bitmap] = true }
            dedup.size to dedup.keys.sumOf { it.allocationByteCount.toLong() }
        }
        val cache = ui {
            val fila = campo(inicio, "filaIcones") ?: error("Fila ausente")
            val entradas = campo(fila, "memoria") as Map<*, *>
            check(entradas.size <= 96) { "Cache ultrapassou 96 entradas" }
            val bitmaps = IdentityHashMap<Bitmap, Boolean>()
            var naoBitmaps = 0
            for (entrada in entradas.values.filterNotNull()) {
                val estado = campo(entrada, "valor") as? Drawable.ConstantState ?: continue
                val bitmap = (estado.newDrawable(inicio.resources) as? BitmapDrawable)?.bitmap
                if (bitmap != null) bitmaps[bitmap] = true else naoBitmaps++
            }
            listOf(entradas.size, bitmaps.size, bitmaps.keys.sumOf { it.allocationByteCount.toLong() }, naoBitmaps)
        }
        Log.i(TAG, "cache $etapa ${cache.joinToString(" ")}")
        Log.i(TAG, "visiveis $etapa ${bitmaps.first} ${bitmaps.second}")
        texto.lineSequence().filter { Regex("^\\s*(Native Heap|Java Heap|Graphics|TOTAL PSS):").containsMatchIn(it) }
            .forEach { Log.i(TAG, "meminfo $etapa ${it.trim()}") }
    }

    private fun esperar(etapa: String, condicao: () -> Boolean) {
        val limite = SystemClock.elapsedRealtime() + 4000
        while (!ui(condicao)) {
            check(SystemClock.elapsedRealtime() < limite) { "Timeout em $etapa" }
            SystemClock.sleep(8)
        }
    }

    private fun <T> ui(bloco: () -> T): T {
        var resultado: Result<T>? = null
        runOnMainSync { resultado = runCatching(bloco) }
        return resultado!!.getOrThrow()
    }

    private fun shell(comando: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(comando))
            .bufferedReader().use { it.readText() }

    private fun campo(alvo: Any, nome: String): Any? =
        alvo.javaClass.getDeclaredField(nome).apply { isAccessible = true }.get(alvo)

    private fun encontrarLista(view: View): ListView? {
        if (view is ListView) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) {
            encontrarLista(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    companion object { private const val TAG = "MemoriaIcones" }
}
