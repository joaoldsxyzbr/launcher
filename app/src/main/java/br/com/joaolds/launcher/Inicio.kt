package br.com.joaolds.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class Inicio : Activity() {
    private data class App(val nome: String, val componente: ComponentName, val icone: Drawable?) {
        val chave = componente.flattenToShortString()
        val nomeBusca = Busca.nome(nome)
        val letra = Busca.grupo(nome)
    }
    private enum class Tela { INICIO, APPS, BUSCA }
    private data class Linha(val app: App? = null, val titulo: String = "", val aviso: Boolean = false)
    private val fundo by lazy { getColor(R.color.launcher_fundo) }
    private val painel by lazy { getColor(R.color.launcher_painel) }
    private val texto by lazy { getColor(R.color.launcher_texto) }
    private val suave by lazy { getColor(R.color.launcher_texto_suave) }
    private val destaque by lazy { getColor(R.color.launcher_destaque) }
    private val pt = Locale.forLanguageTag("pt-BR")
    private val io = Executors.newSingleThreadExecutor()
    private val atalhosFavoritos by lazy { AtalhosFavoritos(this, io) }
    private val relogio = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }
    private lateinit var raiz: LinearLayout
    private lateinit var cabecalho: LinearLayout
    private lateinit var lista: ListView
    private lateinit var faixaBusca: View
    private val posFaixaBusca = IntArray(2)
    private var segueFaixaBusca = false
    private var faixaBuscaCancelada = false
    private lateinit var indice: LinearLayout
    private lateinit var letraAmpliada: TextView
    private var indiceEsquerdo = false
    private val posIndice = IntArray(2)
    private var segueIndice = false
    private var celulasNoInicio = emptyList<Pair<Int,String>>()
    private var indiceCancelado = false
    private var instanteUltimoToque = 0L
    private var ultimaLetra: String? = null
    private var letrasIndice = emptyList<String>()
    private var letraAposLayout: String? = null
    private var xInicial = 0f
    private var yInicial = 0f
    private var podeBuscar = false
    private var podeAbrirNotificacoes = false
    private var tituloHora: TextView? = null
    private var tituloData: TextView? = null
    private var campo: EditText? = null
    private var tela = Tela.INICIO
    private var apps = emptyList<App>()
    private var carregando = true
    private var catalogoMonitorado = false
    private val monitorCatalogo = object : LauncherApps.Callback() {
        override fun onPackageAdded(pacote: String, perfil: UserHandle) = recarregarCatalogo()
        override fun onPackageRemoved(pacote: String, perfil: UserHandle) = recarregarCatalogo()
        override fun onPackageChanged(pacote: String, perfil: UserHandle) = recarregarCatalogo()
        override fun onPackagesAvailable(pacotes: Array<out String>, perfil: UserHandle, replacing: Boolean) =
            recarregarCatalogo()
        override fun onPackagesUnavailable(pacotes: Array<out String>, perfil: UserHandle, replacing: Boolean) =
            recarregarCatalogo()
    }
    private val atualizaCatalogo = Runnable { carregarApps() }
    private var geracao = 0
    private var linhas = emptyList<Linha>()
    private val secoes = linkedMapOf<String,Int>()
    private val adaptador = Linhas()
    private val pulso = object : Runnable {
        override fun run() { atualizarHora(); relogio.postDelayed(this, 15000L) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        val janela = FrameLayout(this).apply { setBackgroundColor(fundo) }
        raiz = coluna()
        janela.addView(raiz, FrameLayout.LayoutParams(-1, -1))
        janela.setOnApplyWindowInsetsListener { view, ins ->
            if (Build.VERSION.SDK_INT >= 30) {
                val barras = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val teclado = ins.getInsets(WindowInsets.Type.ime()).bottom
                val gestos = ins.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom
                view.setPadding(barras.left, barras.top, barras.right, maxOf(teclado, barras.bottom, gestos))
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(ins.systemWindowInsetLeft, 0, ins.systemWindowInsetRight, 0)
            }
            ins
        }
        cabecalho = coluna().apply { setPadding(dp(24),dp(12),dp(24),dp(5)) }
        raiz.addView(cabecalho, LinearLayout.LayoutParams(-1,-2))
        val corpo = faixa()
        lista = ListView(this).apply {
            divider = null
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(dp(16),0,dp(8),dp(6))
            adapter = adaptador
            setOnItemClickListener { _, _, pos, _ -> linhas.getOrNull(pos)?.app?.let(::abrir) }
            setOnItemLongClickListener { _, _, pos, _ ->
                val app = linhas.getOrNull(pos)?.app ?: return@setOnItemLongClickListener false
                alterarFavorito(app); true
            }
        }
        lista.setOnTouchListener(GestoFavorito<App>(
            encontrar = { posicao ->
                linhas.getOrNull(posicao)?.app?.takeIf { ehFavoritoNaTela(it) }
            },
            aoSoltar = ::mostrarAtalhosFavorito
        ))
        corpo.addView(lista, LinearLayout.LayoutParams(0,-1,1f))
        indice = coluna().apply { gravity = Gravity.CENTER }
        indiceEsquerdo = prefs.getBoolean("indice_esquerdo", false)
        janela.addView(indice, posicaoIndice())
        letraAmpliada = rotulo("",24f,fundo,true).apply {
            gravity = Gravity.CENTER
            background = caixa(destaque, 16)
            visibility = View.INVISIBLE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        janela.addView(letraAmpliada, posicaoLetraAmpliada())
        raiz.addView(corpo, LinearLayout.LayoutParams(-1,0,1f))
        faixaBusca = View(this).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        raiz.addView(faixaBusca, LinearLayout.LayoutParams(-1,dp(28)))
        setContentView(janela)
        trocar(Tela.INICIO)
        catalogoMonitorado = runCatching {
            getSystemService(LauncherApps::class.java).registerCallback(monitorCatalogo, relogio)
        }.isSuccess
    }

    override fun onResume() {
        super.onResume()
        relogio.post(pulso)
        if (carregando || !catalogoMonitorado) carregarApps()
    }
    override fun onPause() { relogio.removeCallbacks(pulso); super.onPause() }
    override fun onDestroy() {
        if (catalogoMonitorado) {
            getSystemService(LauncherApps::class.java).unregisterCallback(monitorCatalogo)
        }
        relogio.removeCallbacks(atualizaCatalogo)
        geracao++
        io.shutdownNow()
        super.onDestroy()
    }

    private fun recarregarCatalogo() {
        relogio.removeCallbacks(atualizaCatalogo)
        relogio.postDelayed(atualizaCatalogo, 180L)
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); trocar(Tela.INICIO) }
    @Suppress("DEPRECATION")
    override fun onBackPressed() { if (tela != Tela.INICIO) trocar(Tela.INICIO) else super.onBackPressed() }

    @Suppress("DEPRECATION")
    private fun carregarApps() {
        val chamada = ++geracao
        io.execute {
            val resultado = runCatching {
                val consulta = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val idioma = Collator.getInstance(pt)
                packageManager.queryIntentActivities(consulta,0).asSequence()
                    .filter { it.activityInfo.packageName != packageName }
                    .map { item ->
                        val classe = item.activityInfo
                        App(item.loadLabel(packageManager).toString()
                            .ifBlank { classe.packageName },
                            ComponentName(classe.packageName,classe.name),
                            runCatching { item.loadIcon(packageManager) }.getOrNull())
                    }
                    .distinctBy { it.chave }
                    .sortedWith(compareBy<App> { it.letra == "#" }
                        .thenComparator { a, b -> idioma.compare(a.nome,b.nome) }.thenBy { it.chave })
                    .toList()
            }
            runOnUiThread {
                if (chamada != geracao || isDestroyed) return@runOnUiThread
                carregando = false
                resultado.onSuccess { apps = it }
                atualizarLinhas()
            }
        }
    }

    private fun trocar(nova: Tela) {
        if (tela == Tela.BUSCA && nova != Tela.BUSCA) {
            getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(raiz.windowToken,0)
        }
        if (nova == Tela.BUSCA && campo != null) {
            campo?.requestFocus()
            campo?.let { getSystemService(InputMethodManager::class.java).showSoftInput(it,InputMethodManager.SHOW_IMPLICIT) }
            return
        }
        tela = nova
        if (nova != Tela.APPS) letraAposLayout = null
        faixaBusca.visibility = if (nova == Tela.INICIO) View.VISIBLE else View.GONE
        campo = null
        tituloHora = null
        tituloData = null
        cabecalho.removeAllViews()
        val marca = faixa().apply { gravity = Gravity.CENTER_VERTICAL }
        marca.addView(rotulo("LAUNCHER",12f,destaque,true).apply { letterSpacing = .21f },
            LinearLayout.LayoutParams(0,-2,1f))
        marca.addView(botao("⋯") { opcoes() }.apply { contentDescription = "Configurações" },
            LinearLayout.LayoutParams(dp(48),dp(48)))
        cabecalho.addView(marca)
        when (nova) {
            Tela.INICIO -> {
                tituloHora = rotulo("",68f,texto,true).apply { includeFontPadding = false; letterSpacing = -.035f }
                tituloData = rotulo("",16f,suave,false)
                cabecalho.addView(tituloHora, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(12) })
                cabecalho.addView(tituloData, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(18) })
                atualizarHora()
            }
            Tela.APPS -> cabecalho.addView(rotulo("Todos os apps",31f,texto,true))
            Tela.BUSCA -> {
                val busca = EditText(this).apply {
                    hint = "Pesquisar aplicativos"
                    contentDescription = "Pesquisar aplicativos"
                    isSingleLine = true
                    imeOptions = EditorInfo.IME_ACTION_GO
                    setOnEditorActionListener { entrada, acao, evento ->
                        val enter = evento?.keyCode == KeyEvent.KEYCODE_ENTER ||
                            evento?.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                        if (acao != EditorInfo.IME_ACTION_GO && !enter) {
                            return@setOnEditorActionListener false
                        }
                        if (evento == null || evento.action == KeyEvent.ACTION_UP) {
                            if (entrada.text.isNotBlank()) {
                                linhas.singleOrNull()?.app?.let(::abrir)
                            }
                        }
                        true
                    }
                    textSize = 18f
                    setTextColor(texto)
                    setHintTextColor(suave)
                    background = caixa(painel,20)
                    setPadding(dp(16),0,dp(16),0)
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            atualizarLinhas()
                            lista.setSelection(0)
                        }
                        override fun afterTextChanged(s: Editable?) {}
                    })
                }
                campo = busca
                cabecalho.addView(busca, LinearLayout.LayoutParams(-1,dp(54)))
                // Mostra sugestões sem abrir o teclado até a pessoa tocar no campo.
                cabecalho.isFocusableInTouchMode = true
                cabecalho.requestFocus()
            }
        }
        atualizarLinhas()
        lista.setSelection(0)
    }

    private fun atualizarHora() {
        val agora = Date()
        tituloHora?.text = SimpleDateFormat("HH:mm",pt).format(agora)
        tituloData?.text = SimpleDateFormat("EEEE, d 'de' MMMM",pt).format(agora)
            .replaceFirstChar { it.titlecase(pt) }
    }

    private fun ordem(campo: String): List<String> =
        prefs.getString(campo,"").orEmpty().split("\n").filter { it.isNotBlank() }

    private fun atualizarLinhas() {
        val porId = apps.associateBy { it.chave }
        val favoritos = ordem("favoritos").mapNotNull(porId::get)
        val consulta = campo?.text?.toString().orEmpty()
        secoes.clear()
        linhas = when {
            carregando -> listOf(Linha(titulo = "Carregando os aplicativos…",aviso = true))
            tela == Tela.INICIO -> if (favoritos.isNotEmpty()) {
                listOf(Linha(titulo = "FAVORITOS")) + favoritos.map { Linha(app = it) }
            } else {
                listOf(Linha(titulo = "PARA COMEÇAR"),
                    Linha(titulo = "Segure um aplicativo para fixar nos favoritos.",aviso = true)) +
                    apps.take(4).map { Linha(app = it) }
            }
            tela == Tela.APPS -> buildList {
                for ((letra, grupo) in apps.groupBy { it.letra }) {
                    secoes[letra] = size
                    add(Linha(titulo = letra))
                    addAll(grupo.map { Linha(app = it) })
                }
                if (size == 0) add(Linha(titulo = "Nenhum aplicativo encontrado.",aviso = true))
            }
            consulta.isBlank() -> {
                val recentes = ordem("recentes").mapNotNull(porId::get)
                val sugestoes = (recentes + favoritos + apps.take(5)).distinctBy { it.chave }.take(5)
                if (sugestoes.isEmpty()) listOf(Linha(titulo = "Digite para encontrar um aplicativo.",aviso = true))
                else listOf(Linha(titulo = "SUGESTÕES")) + sugestoes.map { Linha(app = it) }
            }
            else -> {
                Busca.ordenar(apps, consulta) { it.nomeBusca }
                    .map { Linha(app = it) }
                    .ifEmpty { listOf(Linha(titulo = "Nenhum aplicativo encontrado.",aviso = true)) }
            }
        }
        adaptador.notifyDataSetChanged()
        atualizarIndice()
    }

    private fun posicaoIndice() = FrameLayout.LayoutParams(
        dp(48), -1, Gravity.TOP or (if (indiceEsquerdo) Gravity.START else Gravity.END)
    ).apply {
        topMargin = dp(116)
        bottomMargin = dp(28)
        marginStart = dp(4)
        marginEnd = dp(4)
    }

    private fun posicaoLetraAmpliada() = FrameLayout.LayoutParams(
        dp(52), dp(48), Gravity.TOP or (if (indiceEsquerdo) Gravity.START else Gravity.END)
    ).apply {
        marginStart = dp(60)
        marginEnd = dp(60)
    }

    private fun inverterIndice() {
        indiceEsquerdo = !indiceEsquerdo
        prefs.edit().putBoolean("indice_esquerdo", indiceEsquerdo).apply()
        indice.layoutParams = posicaoIndice()
        letraAmpliada.layoutParams = posicaoLetraAmpliada()
        atualizarIndice()
    }

    private fun atualizarIndice() {
        val mostrar = tela != Tela.BUSCA && apps.isNotEmpty()
        indice.visibility = if (mostrar) View.VISIBLE else View.GONE
        // A data e o relógio não devem entrar na régua, sobretudo com fonte ampliada.
        val cabecalhoInicio = dp(if (mostrar && indiceEsquerdo) 60 else 24)
        val cabecalhoFim = dp(if (mostrar && !indiceEsquerdo) 60 else 24)
        if (cabecalho.paddingStart != cabecalhoInicio || cabecalho.paddingEnd != cabecalhoFim) {
            cabecalho.setPaddingRelative(cabecalhoInicio, cabecalho.paddingTop,
                cabecalhoFim, cabecalho.paddingBottom)
        }
        val inicio = dp(if (mostrar && indiceEsquerdo) 54 else 16)
        val fim = dp(if (mostrar && !indiceEsquerdo) 54 else 16)
        if (lista.paddingStart != inicio || lista.paddingEnd != fim) {
            lista.setPaddingRelative(inicio, 0, fim, dp(6))
        }
        val letras = apps.map { it.letra }.distinct()
        if (segueIndice || letras == letrasIndice) return
        letrasIndice = letras
        indice.removeAllViews()
        for (letra in letras) indice.addView(rotulo(letra,12f,destaque,true).apply {
            gravity = Gravity.CENTER
            contentDescription = "Ir para $letra"
            isFocusable = true
            setOnClickListener { irParaLetra(letra) }
        }, LinearLayout.LayoutParams(-1,0,1f))
    }

    private fun destacarLetra(letra: String?) {
        val anterior = letrasIndice.indexOfFirst { it == ultimaLetra }
        (indice.getChildAt(anterior) as? TextView)?.apply {
            setTextColor(destaque)
            isSelected = false
            background = null
        }
        val ativa = letrasIndice.indexOfFirst { it == letra }
        (indice.getChildAt(ativa) as? TextView)?.apply {
            setTextColor(fundo)
            isSelected = true
            background = caixa(destaque, 12)
        }
    }

    private fun mostrarLetraAmpliada(letra: String, y: Float) {
        val margem = dp(8)
        val pai = indice.parent as View
        val maximo = (pai.height - pai.paddingBottom - letraAmpliada.height - margem)
            .coerceAtLeast(pai.paddingTop + margem)
        val topo = (indice.top + y - letraAmpliada.height / 2f)
            .coerceIn((pai.paddingTop + margem).toFloat(), maximo.toFloat())
        letraAmpliada.text = letra
        letraAmpliada.translationY = topo - letraAmpliada.top
        letraAmpliada.visibility = View.VISIBLE
    }

    private fun limparSelecaoIndice() {
        destacarLetra(null)
        ultimaLetra = null
        letraAmpliada.visibility = View.INVISIBLE
    }

    private fun irParaLetra(letra: String) {
        if (tela != Tela.APPS) {
            trocar(Tela.APPS)
            letraAposLayout = letra
            // A primeira medição do ListView pode substituir a seleção aplicada antes do layout.
            lista.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    lista.viewTreeObserver.removeOnPreDrawListener(this)
                    val alvo = letraAposLayout
                    letraAposLayout = null
                    val posicao = if (tela == Tela.APPS && alvo != null) secoes[alvo] else null
                    if (posicao == null || posicao == 0) return true
                    lista.setSelectionFromTop(posicao, 0)
                    return false
                }
            })
        } else if (letraAposLayout != null) {
            letraAposLayout = letra
        } else {
            secoes[letra]?.let { lista.setSelectionFromTop(it, 0) }
        }
    }

    override fun dispatchTouchEvent(evento: MotionEvent): Boolean {
        if (evento.actionMasked == MotionEvent.ACTION_DOWN) {
            xInicial = evento.x
            yInicial = evento.y
            podeBuscar = tela == Tela.INICIO && !lista.canScrollVertically(1)
            podeAbrirNotificacoes = tela == Tela.INICIO && !lista.canScrollVertically(-1) &&
                notificacoesConsentidas() && PainelNotificacoes.disponivel()
            ultimaLetra = null
            indice.getLocationInWindow(posIndice)
            indiceCancelado = false
            segueIndice = indice.visibility == View.VISIBLE && indice.height > 0 &&
                letrasIndice.isNotEmpty() &&
                evento.x >= posIndice[0] && evento.x < posIndice[0] + indice.width &&
                evento.y >= posIndice[1] && evento.y < posIndice[1] + indice.height
            celulasNoInicio = if (segueIndice) letrasIndice.mapIndexedNotNull { i, letra ->
                indice.getChildAt(i)?.takeIf { it.height > 0 }?.let { it.bottom to letra }
            } else emptyList()
            segueIndice = celulasNoInicio.isNotEmpty()
            faixaBuscaCancelada = false
            faixaBusca.getLocationInWindow(posFaixaBusca)
            segueFaixaBusca = !segueIndice && tela == Tela.INICIO && faixaBusca.height > 0 &&
                evento.x >= posFaixaBusca[0] && evento.x < posFaixaBusca[0] + faixaBusca.width &&
                evento.y >= posFaixaBusca[1] && evento.y < posFaixaBusca[1] + faixaBusca.height
        }
        if (segueIndice) {
            val acao = evento.actionMasked
            if (acao == MotionEvent.ACTION_POINTER_DOWN) {
                indiceCancelado = true
                limparSelecaoIndice()
            }
            if (!indiceCancelado && (acao == MotionEvent.ACTION_DOWN ||
                    acao == MotionEvent.ACTION_MOVE || acao == MotionEvent.ACTION_UP)) {
                val y = evento.y - posIndice[1]
                val letra = (celulasNoInicio.firstOrNull { y < it.first }
                    ?: celulasNoInicio.last()).second
                if (letra != ultimaLetra) {
                    irParaLetra(letra)
                    destacarLetra(letra)
                    ultimaLetra = letra
                    val agora = android.os.SystemClock.uptimeMillis()
                    if (agora - instanteUltimoToque >= 45) {
                        indice.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        instanteUltimoToque = agora
                    }
                }
                if (acao != MotionEvent.ACTION_UP) mostrarLetraAmpliada(letra, y)
            }
            if (acao == MotionEvent.ACTION_UP || acao == MotionEvent.ACTION_CANCEL) {
                limparSelecaoIndice()
                segueIndice = false
                celulasNoInicio = emptyList()
                atualizarIndice()
            }
            return true
        }
        if (segueFaixaBusca) {
            when (evento.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN -> faixaBuscaCancelada = true
                MotionEvent.ACTION_CANCEL -> segueFaixaBusca = false
                MotionEvent.ACTION_UP -> {
                    segueFaixaBusca = false
                    if (!faixaBuscaCancelada && tela == Tela.INICIO && subiuParaPesquisar(evento)) {
                        abrirBuscaComTeclado()
                    }
                }
            }
            return true
        }
        if (evento.actionMasked == MotionEvent.ACTION_POINTER_DOWN ||
            evento.actionMasked == MotionEvent.ACTION_CANCEL) {
            podeBuscar = false
            podeAbrirNotificacoes = false
        }
        if (evento.actionMasked == MotionEvent.ACTION_UP) {
            val buscar = podeBuscar
            val abrirNotificacoes = podeAbrirNotificacoes
            podeBuscar = false
            podeAbrirNotificacoes = false
            if (tela == Tela.INICIO) {
                val inicioDoGesto = yInicial >= raiz.height * .55f
                if (buscar && inicioDoGesto && subiuParaPesquisar(evento) && !lista.canScrollVertically(1)) {
                    cancelarToque(evento)
                    abrirBuscaComTeclado()
                    return true
                }
                if (abrirNotificacoes && desceuParaNotificacoes(evento) &&
                    !lista.canScrollVertically(-1) && notificacoesConsentidas() &&
                    PainelNotificacoes.abrir()) {
                    cancelarToque(evento)
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(evento)
    }

    private fun cancelarToque(evento: MotionEvent) {
        val cancelar = MotionEvent.obtain(evento)
        cancelar.action = MotionEvent.ACTION_CANCEL
        super.dispatchTouchEvent(cancelar)
        cancelar.recycle()
    }

    private fun desceuParaNotificacoes(evento: MotionEvent): Boolean {
        val descida = evento.y - yInicial
        val lateral = kotlin.math.abs(evento.x - xInicial)
        // Um movimento deliberado. Se os favoritos ainda podem voltar ao topo, rolam primeiro.
        return descida >= dp(120) && descida > lateral * 1.7f
    }

    private fun subiuParaPesquisar(evento: MotionEvent): Boolean {
        val subida = yInicial - evento.y
        val lateral = kotlin.math.abs(evento.x - xInicial)
        return subida >= dp(72) && subida > lateral * 1.7f
    }

    private fun abrirBuscaComTeclado() {
        trocar(Tela.BUSCA)
        campo?.let { entrada ->
            entrada.requestFocus()
            entrada.post {
                getSystemService(InputMethodManager::class.java)
                    .showSoftInput(entrada, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }

    private fun ehFavoritoNaTela(app: App): Boolean =
        tela == Tela.INICIO && app.chave in ordem("favoritos")

    private fun mostrarAtalhosFavorito(app: App) {
        if (!ehFavoritoNaTela(app)) return
        atalhosFavoritos.mostrar(app.nome, app.componente,
            aindaValido = { ehFavoritoNaTela(app) },
            abrir = { abrir(app) }
        )
    }

    private fun alterarFavorito(app: App) {
        val atual = ordem("favoritos")
        val posicao = atual.indexOf(app.chave)
        val acoes = linkedMapOf<String, () -> List<String>>()
        if (posicao < 0) {
            acoes["Fixar nos favoritos"] = { atual + app.chave }
        } else {
            if (posicao > 0) acoes["Mover para cima"] = {
                atual.toMutableList().apply { add(posicao - 1, removeAt(posicao)) }
            }
            if (posicao < atual.lastIndex) acoes["Mover para baixo"] = {
                atual.toMutableList().apply { add(posicao + 1, removeAt(posicao)) }
            }
            acoes["Remover dos favoritos"] = { atual.filterNot { it == app.chave } }
        }
        val opcoes = acoes.keys.toMutableList()
        if (ehFavoritoNaTela(app)) opcoes.add("Ações rápidas")
        AlertDialog.Builder(this).setTitle(app.nome).setItems(opcoes.toTypedArray()) { _, opcao ->
            if (opcoes[opcao] == "Ações rápidas") {
                // Aguarda o fechamento do menu para que a janela volte a receber foco.
                lista.postDelayed({ mostrarAtalhosFavorito(app) }, 150L)
                return@setItems
            }
            val novos = acoes.values.elementAt(opcao).invoke()
            prefs.edit().putString("favoritos",novos.joinToString("\n")).apply()
            atualizarLinhas()
        }.show()
    }

    private fun abrir(app: App) {
        val intent = Intent.makeMainActivity(app.componente)
        try {
            startActivity(intent)
            val novos = (listOf(app.chave) + ordem("recentes").filterNot { it == app.chave }).take(12)
            prefs.edit().putString("recentes",novos.joinToString("\n")).apply()
        } catch (_: android.content.ActivityNotFoundException) {
            avisoApp()
        } catch (_: SecurityException) { avisoApp() }
    }

    private fun avisoApp() {
        Toast.makeText(this,"Não foi possível abrir o aplicativo.",Toast.LENGTH_SHORT).show()
        carregarApps()
    }

    private fun opcoes() {
        val lado = if (indiceEsquerdo) "Índice à direita" else "Índice à esquerda"
        AlertDialog.Builder(this).setTitle("Configurações")
            .setItems(arrayOf("Todos os apps","Pesquisar aplicativos",lado,"Escolher tela inicial padrão","Como usar os gestos","Gesto de notificações","Sobre esta prévia")) { _, qual ->
                if (qual == 0) trocar(Tela.APPS)
                else if (qual == 1) trocar(Tela.BUSCA)
                else if (qual == 2) inverterIndice()
                else if (qual == 3) {
                    if (Build.VERSION.SDK_INT >= 29) {
                        val papeis = getSystemService(RoleManager::class.java)
                        if (papeis.isRoleAvailable(RoleManager.ROLE_HOME) && !papeis.isRoleHeld(RoleManager.ROLE_HOME)) {
                            @Suppress("DEPRECATION")
                            startActivityForResult(papeis.createRequestRoleIntent(RoleManager.ROLE_HOME),1)
                            return@setItems
                        }
                    }
                    startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                } else if (qual == 4) mostrarGestos()
                else if (qual == 5) configurarNotificacoes()
                else AlertDialog.Builder(this).setTitle("Prévia 0.1")
                    .setMessage("Apps, favoritos e busca ficam no dispositivo. Nenhum dado sai daqui.")
                    .setPositiveButton("Fechar",null).show()
            }.show()
    }

    private fun notificacoesConsentidas(): Boolean =
        prefs.getBoolean("gesto_notificacoes_consentido", false)

    private fun configurarNotificacoes() {
        val consentido = notificacoesConsentidas()
        val status = if (!consentido) "O gesto está desligado."
            else if (PainelNotificacoes.disponivel()) "O gesto está ligado."
            else "O gesto aguarda sua autorização nas configurações do Android."
        val dialogo = AlertDialog.Builder(this).setTitle("Gesto de notificações")
            .setMessage(
                "$status\n\n" +
                "Se quiser, deslize para baixo na tela inicial para abrir o painel do Android. " +
                "O serviço de acessibilidade do Launcher usa esse acesso só para abrir o painel " +
                "ao seu gesto. Não lê a tela, mensagens ou notificações e não coleta nem compartilha dados.\n\n" +
                "O Android só liga o serviço se você ativá-lo manualmente. Você pode desligá-lo " +
                "nas configurações do Android a qualquer momento. Sem ativar nada, o gesto " +
                "normal da barra de status continua funcionando."
            )
            .setNegativeButton("Fechar", null)
            .setPositiveButton(if (consentido) "Abrir configurações" else "Aceitar e abrir configurações") { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    prefs.edit().putBoolean("gesto_notificacoes_consentido", true).apply()
                } catch (_: android.content.ActivityNotFoundException) {
                    Toast.makeText(this, "Abra Acessibilidade nas configurações do Android.",
                        Toast.LENGTH_LONG).show()
                }
            }
        if (consentido) dialogo.setNeutralButton("Desligar gesto") { _, _ ->
            prefs.edit().remove("gesto_notificacoes_consentido").apply()
            PainelNotificacoes.desligar()
        }
        dialogo.show()
    }

    private fun mostrarGestos() {
        AlertDialog.Builder(this).setTitle("Como usar os gestos")
            .setMessage(
                "Busca: deslize para cima começando logo acima da barra do Android, " +
                "mesmo se houver mais favoritos abaixo. No meio da lista, deslize para rolar. " +
                "Com um único resultado, toque em Ir no teclado para abri-lo.\n\n" +
                "Apps: arraste ou toque nas letras da lateral. Você pode escolher o lado no menu.\n\n" +
                "Notificações: puxe a barra de status do Android, no topo da tela. Para abrir " +
                "com um gesto mais abaixo no Início, o acesso opcional pode ser configurado em " +
                "Gesto de notificações no menu. Se os favoritos estiverem rolados, volte ao topo primeiro.\n\n" +
                "Favoritos: segure um app para fixar, mover ou remover."
            )
            .setPositiveButton("Entendi", null)
            .show()
    }

    private inner class Linhas : BaseAdapter() {
        override fun getCount() = linhas.size
        override fun getItem(position: Int) = linhas[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun areAllItemsEnabled() = false
        override fun isEnabled(position: Int) = getItem(position).app != null
        override fun getViewTypeCount() = 2
        override fun getItemViewType(position: Int) = if (isEnabled(position)) 1 else 0
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val item = getItem(position)
            val app = item.app
            if (app == null) return ((convertView as? TextView) ?: rotulo("",13f,destaque,true)).apply {
                text = item.titulo
                textSize = if (item.aviso) 15f else 13f
                setTextColor(if (item.aviso) suave else destaque)
                letterSpacing = if (item.aviso) 0f else .09f
                setPadding(dp(12),dp(12),dp(12),dp(8))
            }
            val linha = (convertView as? LinearLayout) ?: faixa().apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(59)
                setPadding(dp(10),dp(4),dp(10),dp(4))
                val tema = android.util.TypedValue()
                this@Inicio.theme.resolveAttribute(android.R.attr.selectableItemBackground,tema,true)
                if (tema.resourceId != 0) setBackgroundResource(tema.resourceId)
                addView(ImageView(this@Inicio),LinearLayout.LayoutParams(dp(36),dp(36)))
                addView(rotulo("",18f,texto,false),LinearLayout.LayoutParams(0,-2,1f).apply { marginStart = dp(16) })
            }
            (linha.getChildAt(0) as ImageView).setImageDrawable(
                app.icone?.constantState?.newDrawable(resources) ?: app.icone ?: getDrawable(R.drawable.marca)
            )
            (linha.getChildAt(1) as TextView).apply {
                text = app.nome
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            return linha
        }
    }

    private fun coluna() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun faixa() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    private fun rotulo(valor: String,tamanho: Float,cor: Int,forte: Boolean) = TextView(this).apply {
        text = valor; textSize = tamanho; setTextColor(cor)
        if (forte) typeface = Typeface.create("sans-serif-medium",Typeface.NORMAL)
    }
    private fun botao(valor: String,acao: () -> Unit) = rotulo(valor,15f,texto,true).apply {
        gravity = Gravity.CENTER; isFocusable = true; setOnClickListener { acao() }
    }
    private fun caixa(cor: Int,raio: Int) = GradientDrawable().apply {
        cornerRadius = dp(raio).toFloat(); setColor(cor)
    }
    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
}
