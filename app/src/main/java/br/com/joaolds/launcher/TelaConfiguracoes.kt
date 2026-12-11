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

    enum class Tipo { NAVEGACAO, VALOR, ACAO }

    data class Item(
        val titulo: () -> String,
        val detalhe: () -> String? = { null },
        val visivel: () -> Boolean = { true },
        val tipo: Tipo = Tipo.NAVEGACAO,
        val estado: () -> String? = { null },
        val verbo: () -> String? = { null },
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
        if (hasFocus) atualizarEstados()
    }

    fun atualizarEstados() = atualizarLinhas.forEach { it() }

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

    private fun separador(altura: Int = 1) = View(context).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        setBackgroundColor(0x26C3C3C3)
        layoutParams = LinearLayout.LayoutParams(-1, altura).apply {
            marginStart = dp(6)
            marginEnd = dp(6)
        }
    }

    private fun linha(item: Item): View {
        val bloco = coluna()
        val linha = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(58)
            setPadding(dp(6), dp(12), dp(6), dp(12))
            if (Build.VERSION.SDK_INT >= 28) isScreenReaderFocusable = true
        }
        val titulo = rotulo("", 17, principal)
        val detalhe = rotulo("", 14, secundario).apply { setPadding(0, dp(3), 0, 0) }
        val estado = rotulo("", 15, context.getColor(R.color.launcher_destaque))
        val ehVertical = context.resources.configuration.fontScale > 1.3f ||
            context.resources.configuration.screenWidthDp < 355
        val texto = coluna().apply {
            addView(titulo)
            addView(detalhe)
            if (ehVertical && item.tipo != Tipo.NAVEGACAO) {
                estado.setPadding(0, dp(5), 0, 0)
                addView(estado)
            }
        }
        linha.addView(texto, LinearLayout.LayoutParams(0, -2, 1f))
        if (!ehVertical && item.tipo != Tipo.NAVEGACAO) {
            estado.gravity = Gravity.END
            estado.maxWidth = dp(137)
            estado.setPadding(dp(12), 0, 0, 0)
            linha.addView(estado)
        }
        val simbolo = when (item.tipo) {
            Tipo.NAVEGACAO -> "›"
            Tipo.VALOR -> "⌄"
            Tipo.ACAO -> null
        }
        if (simbolo != null) {
            linha.addView(rotulo(simbolo, 22, secundario).apply {
                setPadding(dp(12), 0, 0, 0)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            })
        }
        val atualizar: () -> Unit = {
            bloco.visibility = if (item.visivel()) View.VISIBLE else View.GONE
            titulo.text = item.titulo()
            val info = item.detalhe()
            val valor = item.estado()
            detalhe.text = if (item.tipo == Tipo.ACAO) listOfNotNull(valor, info).joinToString(" · ") else info
            detalhe.visibility = if (detalhe.text.isNullOrBlank()) View.GONE else View.VISIBLE
            estado.text = if (item.tipo == Tipo.ACAO) item.verbo() else valor
            if (Build.VERSION.SDK_INT >= 30 && item.tipo == Tipo.VALOR) linha.stateDescription = valor
        }
        atualizar()
        atualizarLinhas.add(atualizar)
        acionar(linha) {
            item.acao()
            if (isShowing) atualizar()
        }
        bloco.addView(linha, LinearLayout.LayoutParams(-1, -2))
        bloco.addView(separador())
        corpo.addView(bloco, LinearLayout.LayoutParams(-1, -2))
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
        corpo.addView(rotulo(destino?.descricao ?: "Ajustes do Launcher", 15, secundario).apply {
            setPadding(0, dp(5), 0, 0)
        })
        espaco(24)
        if (destino == null) {
            paginas.forEach { categoria ->
                alvosRaiz[categoria.id] = linha(Item({ categoria.titulo }, { categoria.descricao }) {
                    posicaoRaiz = rolagem.scrollY
                    pagina = categoria
                    desenhar()
                })
            }
            espaco(20)
            corpo.addView(rotulo("Atalhos", 15, principal).apply {
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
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
