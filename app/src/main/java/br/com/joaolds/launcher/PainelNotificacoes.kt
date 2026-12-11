package br.com.joaolds.launcher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/** Só abre o painel nativo em resposta a um gesto no início do launcher. */
class PainelNotificacoes : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        conectado = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        desconectar()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        desconectar()
        super.onDestroy()
    }

    private fun desconectar() {
        if (conectado === this) conectado = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        private var conectado: PainelNotificacoes? = null
        fun disponivel(): Boolean = conectado != null
        fun desligar() { conectado?.disableSelf() }
        fun abrir(): Boolean =
            conectado?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) == true
    }
}
