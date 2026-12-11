package br.com.joaolds.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Process
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.ListView
import android.widget.Toast
import java.util.concurrent.Executor
import kotlin.math.abs

/** Só intercepta um arraste horizontal inequívoco iniciado em um favorito. */
internal class GestoFavorito<T : Any>(
    private val encontrar: (Int) -> T?,
    private val aoSoltar: (T) -> Unit,
) : View.OnTouchListener {
    private var candidato: T? = null
    private var xInicial = 0f
    private var yInicial = 0f
    private var capturou = false
    private var cancelado = false

    override fun onTouch(view: View, evento: MotionEvent): Boolean {
        val lista = view as ListView
        val acao = evento.actionMasked
        when (acao) {
            MotionEvent.ACTION_DOWN -> {
                candidato = encontrar(lista.pointToPosition(evento.x.toInt(), evento.y.toInt()))
                xInicial = evento.x
                yInicial = evento.y
                capturou = false
                cancelado = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!capturou && candidato != null) {
                    val dx = abs(evento.x - xInicial)
                    val dy = abs(evento.y - yInicial)
                    val margem = ViewConfiguration.get(view.context).scaledTouchSlop
                    val minimo = 56f * view.resources.displayMetrics.density
                    val passouTempo = evento.eventTime - evento.downTime >= ViewConfiguration.getLongPressTimeout()
                    when {
                        passouTempo || (dy >= margem && dy >= dx) -> candidato = null
                        dx >= minimo && dx > dy * 1.6f -> {
                            // Cancela clique, toque longo e eventual tracking de rolagem do ListView.
                            val cancelar = MotionEvent.obtain(evento)
                            cancelar.action = MotionEvent.ACTION_CANCEL
                            lista.onTouchEvent(cancelar)
                            cancelar.recycle()
                            capturou = true
                        }
                    }
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                cancelado = true
                candidato = null
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val consumiu = capturou
                val item = candidato
                val dx = abs(evento.x - xInicial)
                val dy = abs(evento.y - yInicial)
                val minimo = 56f * view.resources.displayMetrics.density
                capturou = false
                candidato = null
                if (consumiu && !cancelado && acao == MotionEvent.ACTION_UP && item != null &&
                    dx >= minimo && dx > dy * 1.6f
                ) aoSoltar(item)
                return consumiu
            }
        }
        return capturou
    }
}

/** Consulta apenas atalhos que o Android expõe ao launcher atual. */
internal class AtalhosFavoritos(private val contexto: Activity, private val executor: Executor) {
    private data class Atalho(val id: String, val nome: String)
    private var pedido = 0

    fun mostrar(nome: String, componente: ComponentName, aindaValido: () -> Boolean, abrir: () -> Unit) {
        val atual = ++pedido
        val servico = contexto.getSystemService(LauncherApps::class.java)
        val perfil = Process.myUserHandle()
        executor.execute {
            val atalhos = runCatching {
                if (servico == null || !servico.hasShortcutHostPermission()) emptyList()
                else {
                    val consulta = LauncherApps.ShortcutQuery().setPackage(componente.packageName)
                        .setActivity(componente)
                        .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
                    servico.getShortcuts(consulta, perfil).orEmpty().asSequence()
                        .filter { it.isEnabled }
                        .sortedBy { it.rank }
                        .mapNotNull {
                            val rotulo = it.shortLabel?.toString()?.trim().orEmpty()
                            if (rotulo.isEmpty()) null else Atalho(it.id, rotulo)
                        }.take(5).toList()
                }
            }.getOrDefault(emptyList())
            contexto.runOnUiThread {
                if (atual != pedido || contexto.isFinishing || contexto.isDestroyed ||
                    !contexto.hasWindowFocus() || !aindaValido()
                ) return@runOnUiThread
                val nomes = arrayOf("Abrir aplicativo", "Informações do app") + atalhos.map { it.nome }
                AlertDialog.Builder(contexto).setTitle("Ações rápidas: $nome")
                    .setItems(nomes) { _, escolha ->
                        when (escolha) {
                            0 -> abrir()
                            1 -> tentar {
                                contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", componente.packageName, null)))
                            }
                            else -> tentar {
                                servico?.startShortcut(componente.packageName, atalhos[escolha - 2].id,
                                    null, null, perfil)
                            }
                        }
                    }.setNegativeButton("Cancelar", null).show()
            }
        }
    }

    private fun tentar(acao: () -> Unit) {
        try {
            acao()
        } catch (_: ActivityNotFoundException) {
            indisponivel()
        } catch (_: SecurityException) {
            indisponivel()
        } catch (_: IllegalStateException) {
            indisponivel()
        }
    }

    private fun indisponivel() {
        Toast.makeText(contexto, "Esta ação não está disponível agora.", Toast.LENGTH_SHORT).show()
    }
}
