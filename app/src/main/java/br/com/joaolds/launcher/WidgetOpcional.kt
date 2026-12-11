package br.com.joaolds.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.SizeF
import android.widget.Toast
import java.text.Collator

/** Gerencia um único widget escolhido para o perfil atual. */
internal class WidgetOpcional(
    private val atividade: Activity,
    private val atualizarTela: () -> Unit,
) {
    companion object {
        const val ALTURA_DP = 112
        private const val ID_HOST = 604
        private const val INVALIDO = AppWidgetManager.INVALID_APPWIDGET_ID
        private const val ID_ATIVO = "widget_ativo"
        private const val ID_PENDENTE = "widget_pendente"
        private const val ETAPA = "widget_etapa"
        private const val AUTORIZAR = 6040
        private const val CONFIGURAR = 6041
    }

    private val prefs = atividade.getSharedPreferences("widget_opcional", Context.MODE_PRIVATE)
    private val manager by lazy { AppWidgetManager.getInstance(atividade) }
    private val host by lazy { AppWidgetHost(atividade, ID_HOST) }
    private var pendente = INVALIDO
    private var etapa = 0
    private var visivel = false
    private var escutando = false
    private var vista: AppWidgetHostView? = null
    private val ativo get() = prefs.getInt(ID_ATIVO, INVALIDO)

    fun restaurar(estado: Bundle?) {
        pendente = prefs.getInt(ID_PENDENTE, INVALIDO)
        if (pendente == INVALIDO) return
        etapa = estado?.getInt(ETAPA, 0) ?: 0
        if (estado?.getInt(ID_PENDENTE, INVALIDO) != pendente ||
            (etapa != AUTORIZAR && etapa != CONFIGURAR)) limparPendente()
    }

    fun salvar(estado: Bundle) {
        estado.putInt(ID_PENDENTE, pendente)
        estado.putInt(ETAPA, etapa)
    }

    fun visibilidade(visivel: Boolean) {
        this.visivel = visivel
        sincronizarEscuta()
    }

    private fun sincronizarEscuta() {
        if (visivel && ativo != INVALIDO && cabeNoInicio() && !escutando) {
            escutando = runCatching { host.startListening() }.isSuccess
        } else if ((!visivel || ativo == INVALIDO || !cabeNoInicio()) && escutando) {
            runCatching { host.stopListening() }
            escutando = false
        }
    }

    private fun cabeNoInicio(): Boolean = atividade.resources.configuration.let {
        it.orientation == Configuration.ORIENTATION_PORTRAIT && it.screenHeightDp >= 500
    }

    fun gerenciar(larguraPixels: Int) {
        if (pendente != INVALIDO) {
            if (etapa == 0) limparPendente()
            if (pendente != INVALIDO) return
        }
        if (ativo != INVALIDO) {
            AlertDialog.Builder(atividade)
                .setTitle("Widget do Início")
                .setMessage("Remover o widget desta tela? Isso não desinstala o aplicativo.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Remover widget") { _, _ -> remover() }
                .show()
            return
        }
        if (!cabeNoInicio() || larguraPixels <= 0) {
            aviso("Abra o Início no modo retrato para adicionar um widget compacto.")
            return
        }
        val pm = atividade.packageManager
        val ordem = Collator.getInstance()
        val opcoes = runCatching {
            manager.getInstalledProvidersForProfile(Process.myUserHandle())
                .filter { info ->
                    !oculto(info) && cabe(info, larguraPixels)
                }.map { info ->
                    info to runCatching { info.loadLabel(pm) }.getOrNull().orEmpty()
                        .ifBlank { info.provider.packageName }
                }.sortedWith { a, b -> ordem.compare(a.second, b.second) }
        }.getOrElse {
            aviso("O Android não conseguiu listar os widgets.")
            return
        }
        if (opcoes.isEmpty()) {
            aviso("Nenhum widget compacto disponível neste perfil.")
            return
        }
        AlertDialog.Builder(atividade).setTitle("Adicionar widget")
            .setItems(opcoes.map { it.second }.toTypedArray()) { _, i ->
                preparar(opcoes[i].first, larguraPixels)
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun oculto(info: AppWidgetProviderInfo): Boolean =
        Build.VERSION.SDK_INT >= 28 &&
            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER) != 0

    private fun cabe(info: AppWidgetProviderInfo, largura: Int): Boolean {
        val minimoLargura = minimo(info.minWidth, info.minResizeWidth,
            (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0)
        val minimoAltura = minimo(info.minHeight, info.minResizeHeight,
            (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0)
        val altura = (ALTURA_DP * atividade.resources.displayMetrics.density).toInt()
        return minimoLargura <= largura && minimoAltura <= altura
    }

    private fun minimo(padrao: Int, reduzido: Int, flexivel: Boolean): Int =
        if (flexivel && reduzido > 0) minOf(reduzido, padrao) else padrao

    @SuppressLint("QueryPermissionsNeeded")
    @Suppress("DEPRECATION")
    private fun preparar(info: AppWidgetProviderInfo, larguraPixels: Int) {
        if (ativo != INVALIDO || pendente != INVALIDO) return
        try {
            pendente = host.allocateAppWidgetId()
            check(pendente > INVALIDO)
            check(prefs.edit().putInt(ID_PENDENTE, pendente).commit())
            val opcoes = opcoesDeTamanho(larguraPixels)
            if (manager.bindAppWidgetIdIfAllowed(pendente, info.profile, info.provider, opcoes)) {
                configurarOuConcluir()
                return
            }
            val intencao = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendente)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, opcoes)
            val seletor = atividade.packageManager.queryIntentActivities(
                intencao, PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY
            ).firstOrNull()?.activityInfo
                ?: error("Seletor de widgets do Android não encontrado")
            intencao.setClassName(seletor.packageName, seletor.name)
            etapa = AUTORIZAR
            atividade.startActivityForResult(intencao, AUTORIZAR)
        } catch (_: RuntimeException) {
            falhou()
        }
    }

    fun resultado(codigo: Int, resultCode: Int, dados: Intent?): Boolean {
        if (codigo != AUTORIZAR && codigo != CONFIGURAR) return false
        if (pendente == INVALIDO || etapa != codigo) return true
        if (resultCode != Activity.RESULT_OK) {
            limparPendente()
            return true
        }
        val id = dados?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendente) ?: pendente
        if (id != pendente) {
            falhou()
            return true
        }
        try {
            if (codigo == AUTORIZAR) configurarOuConcluir()
            else vincularAoInicio()
        } catch (_: RuntimeException) {
            falhou()
        }
        return true
    }

    private fun configurarOuConcluir() {
        val info = manager.getAppWidgetInfo(pendente) ?: error("Widget não associado")
        check(info.profile == Process.myUserHandle())
        val opcionais = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or
            AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
        val configuracaoOpcional = Build.VERSION.SDK_INT >= 31 &&
            (info.widgetFeatures and opcionais) == opcionais
        if (info.configure != null && !configuracaoOpcional) {
            etapa = CONFIGURAR
            host.startAppWidgetConfigureActivityForResult(atividade, pendente, 0, CONFIGURAR, null)
        } else vincularAoInicio()
    }

    private fun vincularAoInicio() {
        check(ativo == INVALIDO)
        val info = manager.getAppWidgetInfo(pendente) ?: error("Widget não associado")
        check(info.profile == Process.myUserHandle())
        if (!prefs.edit().putInt(ID_ATIVO, pendente).remove(ID_PENDENTE).commit()) {
            prefs.edit().remove(ID_ATIVO).putInt(ID_PENDENTE, pendente).apply()
            error("O widget não foi salvo")
        }
        pendente = INVALIDO
        etapa = 0
        sincronizarEscuta()
        atualizarTela()
    }

    private fun falhou() {
        limparPendente()
        aviso("Não foi possível adicionar o widget.")
    }

    private fun limparPendente() {
        if (pendente == INVALIDO) return
        etapa = 0
        if (excluirId(pendente)) {
            pendente = INVALIDO
            prefs.edit().remove(ID_PENDENTE).apply()
        } else aviso("O Android não liberou o widget. Tente novamente no menu.")
    }

    private fun remover() {
        val id = ativo
        if (id == INVALIDO) return
        if (!excluirId(id)) {
            aviso("Não foi possível remover o widget. Tente novamente.")
            return
        }
        prefs.edit().remove(ID_ATIVO).apply()
        vista = null
        sincronizarEscuta()
        atualizarTela()
    }

    private fun excluirId(id: Int): Boolean = runCatching { host.deleteAppWidgetId(id) }.isSuccess

    fun obterVista(): AppWidgetHostView? {
        val id = ativo
        if (id == INVALIDO || !cabeNoInicio()) return null
        val info = try {
            manager.getAppWidgetInfo(id)
        } catch (_: RuntimeException) {
            return null
        }
        if (info == null || info.profile != Process.myUserHandle()) {
            if (excluirId(id)) prefs.edit().remove(ID_ATIVO).apply()
            vista = null
            sincronizarEscuta()
            return null
        }
        vista?.let { return it }
        return runCatching {
            host.createView(atividade, id, info).apply {
                addOnLayoutChangeListener { _, esq, sup, dir, inf, esqOld, supOld, dirOld, infOld ->
                    val largura = dir - esq
                    val altura = inf - sup
                    if (largura > 0 && altura > 0 &&
                        (largura != dirOld - esqOld || altura != infOld - supOld)) {
                        atualizarTamanho(this, largura, altura)
                    }
                }
            }.also { vista = it }
        }.getOrNull()
    }

    private fun opcoesDeTamanho(larguraPixels: Int): Bundle {
        val larguraDp = (larguraPixels / atividade.resources.displayMetrics.density).toInt()
        return Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, larguraDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, larguraDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, ALTURA_DP)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, ALTURA_DP)
            putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        }
    }

    @Suppress("DEPRECATION")
    private fun atualizarTamanho(view: AppWidgetHostView, larguraPx: Int, alturaPx: Int) {
        val densidade = atividade.resources.displayMetrics.density
        val largura = larguraPx / densidade
        val altura = alturaPx / densidade
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                view.updateAppWidgetSize(Bundle(), listOf(SizeF(largura, altura)))
            } else {
                view.updateAppWidgetSize(Bundle(), largura.toInt(), altura.toInt(),
                    largura.toInt(), altura.toInt())
            }
        }
    }

    private fun aviso(texto: String) {
        Toast.makeText(atividade, texto, Toast.LENGTH_SHORT).show()
    }
}
