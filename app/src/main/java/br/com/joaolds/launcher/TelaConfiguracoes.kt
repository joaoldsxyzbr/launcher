package br.com.joaolds.launcher

import android.app.Dialog
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Janela própria: não reaproveita a raiz nem o despacho de gestos do Launcher. */
internal class TelaConfiguracoes(
    contexto: Context,
    private val paginas: List<Pagina>,
    private val atalhos: List<Item>,
    paginaInicial: String?,
) : Dialog(contexto, R.style.TemaConfiguracoes) {

    data class Item(
        val titulo: () -> String,
        val detalhe: () -> String? = { null },
        val visivel: () -> Boolean = { true },
        val acao: () -> Unit,
    )

    data class Pagina(val id: String, val titulo: String, val descricao: String, val itens: List<Item>)

    private var pagina: Pagina? = paginas.firstOrNull { it.id == paginaInicial }
    private lateinit var corpo: LinearLayout
    private lateinit var rolagem: ScrollView
    private val atualizarLinhas = mutableListOf<() -> Unit>()
    private val alvosRaiz = mutableMapOf<String, View>()
    private var posicaoRaiz = 0
    private var callbackVoltar: OnBackInvokedCallback? = null
    val rota: String get() = pagina?.id ?: "raiz"

    private val fundo get() = context.getColor(R.color.launcher_fundo)
    private val principal get() = context.getColor(R.color.launcher_texto)
    private val secundario get() = context.getColor(R.color.launcher_texto_suave)
    private fun dp(valor: Int) = (valor * context.resources.displayMetrics.density + .5f).toInt()
    private fun coluna() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setCanceledOnTouchOutside(false)
        val superficie = coluna().apply {
            setBackgroundColor(fundo)
            if (Build.VERSION.SDK_INT >= 30) {
                setOnApplyWindowInsetsListener { v, ins ->
                    val bordas = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    v.setPadding(bordas.left, bordas.top, bordas.right, bordas.bottom)
                    ins
                }
            }
        }
        val barra = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(12), 0)
            addView(rotulo("‹  Voltar", 16, principal).apply {
                gravity = Gravity.CENTER_VERTICAL
                minHeight = dp(48)
                minWidth = dp(48)
                setPadding(dp(10), dp(4), dp(14), dp(4))
                contentDescription = "Voltar"
                acionar(this) { voltarNaTela() }
            })
        }
        superficie.addView(barra, LinearLayout.LayoutParams(-1, -2))
        rolagem = ScrollView(context).apply {
            isFillViewport = true
            clipToPadding = false
            corpo = coluna().apply {
                setPadding(dp(24), dp(8), dp(24), dp(24))
            }
            addView(corpo, ViewGroup.LayoutParams(-1, -2))
        }
        superficie.addView(rolagem, LinearLayout.LayoutParams(-1, 0, 1f))
        window?.setBackgroundDrawableResource(R.color.launcher_fundo)
        if (Build.VERSION.SDK_INT >= 30) window?.setDecorFitsSystemWindows(false)
        setContentView(superficie)
        desenhar()
    }

    override fun onStart() {
        super.onStart()
        window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        if (Build.VERSION.SDK_INT >= 33 && callbackVoltar == null) {
            val callback = OnBackInvokedCallback { voltarNaTela() }
            callbackVoltar = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        }
    }

    override fun onStop() {
        if (Build.VERSION.SDK_INT >= 33) {
            callbackVoltar?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
            callbackVoltar = null
        }
        super.onStop()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() = voltarNaTela()

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) atualizarLinhas.forEach { it() }
    }

    private fun voltarNaTela() {
        val anterior = pagina
        if (anterior == null) {
            dismiss()
        } else {
            pagina = null
            desenhar(anterior.id)
        }
    }

    private fun rotulo(valor: String, sp: Int, cor: Int) = TextView(context).apply {
        text = valor
        textSize = sp.toFloat()
        setTextColor(cor)
        breakStrategy = android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY
    }

    private fun acionar(view: View, acao: () -> Unit) {
        val fundoToque = TypedValue()
        if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, fundoToque, true)) {
            view.setBackgroundResource(fundoToque.resourceId)
        }
        view.isFocusable = true
        view.setOnClickListener { acao() }
    }

    private fun espaco(altura: Int) {
        corpo.addView(View(context).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO },
            LinearLayout.LayoutParams(-1, dp(altura)))
    }

    private fun linha(item: Item): View {
        val linha = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56)
            setPadding(dp(6), dp(12), dp(4), dp(12))
        }
        val titulo = rotulo("", 17, principal)
        val detalhe = rotulo("", 14, secundario)
        val texto = coluna().apply {
            addView(titulo)
            addView(detalhe)
        }
        linha.addView(texto, LinearLayout.LayoutParams(0, -2, 1f))
        linha.addView(rotulo("›", 23, secundario).apply {
            setPadding(dp(10), 0, 0, 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        val atualizar = {
            linha.visibility = if (item.visivel()) View.VISIBLE else View.GONE
            titulo.text = item.titulo()
            val estado = item.detalhe()
            detalhe.text = estado
            detalhe.visibility = if (estado.isNullOrBlank()) View.GONE else View.VISIBLE
        }
        atualizar()
        atualizarLinhas.add(atualizar)
        acionar(linha) {
            item.acao()
            if (isShowing) atualizar()
        }
        corpo.addView(linha, LinearLayout.LayoutParams(-1, -2))
        return linha
    }

    private fun desenhar(focoRaiz: String? = null) {
        atualizarLinhas.clear()
        alvosRaiz.clear()
        corpo.removeAllViews()
        val destino = pagina
        val titulo = rotulo(destino?.titulo ?: "Configurações", 32, principal).apply {
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            isFocusableInTouchMode = true
        }
        corpo.addView(titulo)
        corpo.addView(rotulo(destino?.descricao ?: "Ajustes do Launcher", 15, secundario))
        espaco(26)
        if (destino == null) {
            paginas.forEach { categoria ->
                alvosRaiz[categoria.id] = linha(Item({ categoria.titulo }, { categoria.descricao }) {
                    posicaoRaiz = rolagem.scrollY
                    pagina = categoria
                    desenhar()
                })
            }
            espaco(20)
            corpo.addView(rotulo("Atalhos", 15, secundario).apply {
                if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            })
            espaco(4)
            atalhos.forEach { linha(it) }
        } else {
            destino.itens.forEach { linha(it) }
        }
        rolagem.post {
            val alvo = focoRaiz?.let { alvosRaiz[it] }
            (alvo ?: titulo).requestFocus()
            rolagem.scrollTo(0, if (focoRaiz == null) 0 else posicaoRaiz)
        }
    }
}
