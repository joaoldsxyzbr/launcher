package br.com.joaolds.launcher

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentUris
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ResolveInfo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.CalendarContract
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
import android.widget.AbsListView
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
    private data class App(val nomeOriginal: String, val componente: ComponentName, val origemIcone: ResolveInfo, val apelido: String? = null) {
        val nome = apelido ?: nomeOriginal
        val chave = componente.flattenToShortString()
        val nomeBusca = Busca.nome(nome)
        val letra = Busca.grupo(nomeBusca)
    }
    private enum class Tela { INICIO, APPS, BUSCA }
    private enum class Densidade(val rotulo: String, val alturaDp: Int) {
        COMPACTA("Compacta", 50), PADRAO("Padrão", 59), ESPACADA("Espaçada", 72),
    }
    private data class Linha(val app: App? = null, val titulo: String = "", val aviso: Boolean = false,
                             val grupo: GrupoFavorito? = null, val dentroDeGrupo: Boolean = false)
    private val fundo by lazy { getColor(R.color.launcher_fundo) }
    private val painel by lazy { getColor(R.color.launcher_painel) }
    private val texto by lazy { getColor(R.color.launcher_texto) }
    private val suave by lazy { getColor(R.color.launcher_texto_suave) }
    private val destaque by lazy { getColor(R.color.launcher_destaque) }
    private val pt = Locale.forLanguageTag("pt-BR")
    private val io = Executors.newSingleThreadExecutor()
    private val atalhosFavoritos by lazy { AtalhosFavoritos(this, io) }
    private companion object {
        const val EXPORTAR_BACKUP = 20
        const val IMPORTAR_BACKUP = 21
    }
    private var configuracoes: TelaConfiguracoes? = null
    private var configuracoesOrigemBuscaVazia = false
    private var rotuloPacoteIcones: Pair<String, String?>? = null
    private var consultaRotuloIcones: String? = null
    private val atualizador = AtualizadorLauncher(this)
    private val ioBackup = Executors.newSingleThreadExecutor()
    private val relogio = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }
    private lateinit var fundoDoLauncher: FrameLayout
    private val gruposFavoritos by lazy { GruposFavoritos(prefs) }
    private var grupoAberto: String? = null
    private val catalogoLocal by lazy { CatalogoLocal(prefs) }
    private val organizarFavoritos by lazy { OrganizarFavoritos(this) }
    private val iconesPersonalizados by lazy { IconesPersonalizados(this) }
    private var componenteParaIcone: String? = null
    private lateinit var raiz: LinearLayout
    private lateinit var cabecalho: LinearLayout
    private lateinit var espacoWidget: FrameLayout
    private val posWidget = IntArray(2)
    private val widget by lazy { WidgetOpcional(this, ::atualizarWidget) }
    private var inicioVisivel = false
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
    private var densidade = Densidade.PADRAO
    private var tituloHora: TextView? = null
    private var tituloData: TextView? = null
    private var campo: EditText? = null
    private var tela = Tela.INICIO
    private var posicaoAppsRestaurada: Bundle? = null
    private class CatalogoProjetado(
        val instalados: List<App>,
        val visivel: CatalogoSnapshot<App, Linha>,
        val busca: Busca.Indice<App>,
    )
    private class ResultadoCatalogo(val catalogo: CatalogoProjetado, val usouFallback: Boolean)
    private var catalogo: CatalogoProjetado? = null
    private val apps get() = catalogo?.visivel?.apps.orEmpty()
    private val appsPorId get() = catalogo?.visivel?.porId.orEmpty()
    private val letrasCatalogo get() = catalogo?.visivel?.letras.orEmpty()
    private val indiceBuscaInicial = projetarBusca(emptyList())
    private val indiceBusca get() = catalogo?.busca ?: indiceBuscaInicial
    private val ordens = mutableMapOf<String, Pair<String, List<String>>>()
    private val appsInstalados get() = catalogo?.instalados.orEmpty()
    private var carregando = true
    private var catalogoMonitorado = false
    private val monitorCatalogo = object : LauncherApps.Callback() {
        override fun onPackageAdded(pacote: String, perfil: UserHandle) =
            pacoteMudou(perfil, listOf(pacote))
        override fun onPackageRemoved(pacote: String, perfil: UserHandle) =
            pacoteMudou(perfil, listOf(pacote))
        override fun onPackageChanged(pacote: String, perfil: UserHandle) =
            pacoteMudou(perfil, listOf(pacote))
        override fun onPackagesAvailable(pacotes: Array<out String>, perfil: UserHandle, replacing: Boolean) =
            pacoteMudou(perfil, pacotes.asList())
        override fun onPackagesUnavailable(pacotes: Array<out String>, perfil: UserHandle, replacing: Boolean) =
            pacoteMudou(perfil, pacotes.asList())
    }
    private val recargaCatalogo = RecargaCatalogo()
    private val mudancasCatalogo = MudancasCatalogo()
    private val ioCatalogo = Executors.newSingleThreadExecutor()
    private var catalogoEstavel = false
    private var carregamentoIniciado = false
    private var catalogoFalhou = false
    private val ioIcones = Executors.newSingleThreadExecutor()
    private val filaIcones = FilaIcones<String, Drawable.ConstantState>(96)
    private var iconesPendentes = true
    private val observadorIcones = ViewTreeObserver.OnPreDrawListener {
        if (iconesPendentes) {
            iconesPendentes = false
            ligarIconesVisiveis()
        }
        true
    }
    // Acessados só no executor de ícones. O mapa é lido apenas ao pedir o primeiro ícone.
    private var versaoMapaIcones = -1L
    private var mapaIcones: IconesPersonalizados.Pacote? = null
    private var ativo = false

    private class AssociacaoIcone(val app: App) {
        val vinculo = VinculoIcone<String, Drawable.ConstantState>(app.chave)
    }
    private var linhas = emptyList<Linha>()
    private val secoes get() = catalogo?.visivel?.secoes.orEmpty()
    private val adaptador = Linhas()
    private val pulso = object : Runnable {
        override fun run() { atualizarHora(); relogio.postDelayed(this, 15000L) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        densidade = Densidade.entries.firstOrNull {
            it.name == prefs.getString("densidade_lista", null)
        } ?: Densidade.PADRAO
        componenteParaIcone = savedInstanceState?.getString("componente_para_icone")
        posicaoAppsRestaurada = savedInstanceState?.getBundle("posicao_apps")
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        val janela = FrameLayout(this)
        fundoDoLauncher = janela
        atualizarFundoDoLauncher()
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
        cabecalho = coluna().apply { setPadding(dp(24),dp(4),dp(24),dp(5)) }
        raiz.addView(cabecalho, LinearLayout.LayoutParams(-1,-2))
        espacoWidget = FrameLayout(this).apply { visibility = View.GONE }
        raiz.addView(espacoWidget, LinearLayout.LayoutParams(-1,-2))
        widget.restaurar(savedInstanceState)
        val corpo = faixa()
        lista = ListView(this).apply {
            setOnScrollListener(object : AbsListView.OnScrollListener {
                override fun onScrollStateChanged(view: AbsListView?, estado: Int) = Unit
                override fun onScroll(view: AbsListView?, primeiro: Int, visiveis: Int, total: Int) {
                    iconesPendentes = true
                }
            })
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> iconesPendentes = true }
            divider = null
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(dp(16),0,dp(8),dp(6))
            adapter = adaptador
            setOnItemClickListener { _, _, pos, _ ->
                val linha = linhas.getOrNull(pos) ?: return@setOnItemClickListener
                val grupo = linha.grupo
                if (grupo == null) linha.app?.let(::abrir)
                else {
                    grupoAberto = if (grupoAberto == grupo.id) null else grupo.id
                    atualizarLinhas()
                }
            }
            setOnItemLongClickListener { _, _, pos, _ ->
                val linha = linhas.getOrNull(pos) ?: return@setOnItemLongClickListener false
                if (linha.grupo != null) menuGrupo(linha.grupo)
                else if (linha.app != null) alterarFavorito(linha.app)
                else return@setOnItemLongClickListener false
                true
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
        janela.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> redimensionarIndice() }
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
        if (Build.VERSION.SDK_INT >= 34) {
            // A superfície translúcida não muda sozinha a oclusão da Activity no WindowManager.
            janela.post {
                if (!isFinishing && !isDestroyed && getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)) {
                    setTranslucent(prefs.getBoolean("mostrar_papel_de_parede", false))
                    atualizarFundoDoLauncher()
                }
            }
        }
        trocar(if (posicaoAppsRestaurada == null) Tela.INICIO else Tela.APPS)
        catalogoMonitorado = runCatching {
            getSystemService(LauncherApps::class.java).registerCallback(monitorCatalogo, relogio)
        }.isSuccess
    }

    override fun onStart() {
        super.onStart()
        inicioVisivel = true
        atualizarWidget()
    }

    override fun onStop() {
        inicioVisivel = false
        widget.visibilidade(false)
        super.onStop()
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        savedInstanceState?.getString("configuracoes_rota")?.let {
            opcoes(it, savedInstanceState.getBoolean("configuracoes_busca_vazia"))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (tela == Tela.APPS) {
            val posicao = lista.firstVisiblePosition
            val linha = linhas.getOrNull(posicao)?.takeUnless { it.aviso }
            outState.putBundle("posicao_apps", posicaoAppsRestaurada ?: Bundle().apply {
                putString("app", linha?.app?.chave)
                putString("letra", linha?.app?.letra ?: linha?.titulo)
                putInt("posicao", posicao)
                putInt("topo", lista.getChildAt(0)?.top?.minus(lista.paddingTop) ?: 0)
            })
        }
        configuracoes?.takeIf { it.isShowing }?.let {
            outState.putString("configuracoes_rota", it.rota)
            outState.putBoolean("configuracoes_busca_vazia", configuracoesOrigemBuscaVazia)
        }
        widget.salvar(outState)
        outState.putString("componente_para_icone", componenteParaIcone)
        super.onSaveInstanceState(outState)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            0x6a31 -> receberIcone(resultCode, data)
            EXPORTAR_BACKUP, IMPORTAR_BACKUP -> receberBackup(requestCode, resultCode, data)
            else -> widget.resultado(requestCode, resultCode, data)
        }
    }

    override fun onResume() {
        super.onResume()
        relogio.post(pulso)
        ativo = true
        lista.viewTreeObserver.addOnPreDrawListener(observadorIcones)
        if (!carregamentoIniciado || !catalogoMonitorado || catalogoFalhou) carregarApps()
        pedirFrameIcones()
    }
    override fun onPause() {
        ativo = false
        lista.viewTreeObserver.removeOnPreDrawListener(observadorIcones)
        relogio.removeCallbacks(pulso)
        super.onPause()
    }
    override fun onDestroy() {
        configuracoes?.dismiss()
        configuracoes = null
        if (catalogoMonitorado) {
            getSystemService(LauncherApps::class.java).unregisterCallback(monitorCatalogo)
        }
        recargaCatalogo.fechar()
        filaIcones.invalidar()
        ioCatalogo.shutdownNow()
        ioIcones.shutdownNow()
        io.shutdownNow()
        ioBackup.shutdownNow()
        atualizador.fechar()
        super.onDestroy()
    }

    private fun pacoteMudou(perfil: UserHandle, pacotes: List<String>) {
        if (perfil != android.os.Process.myUserHandle()) return
        val afetados = pacotes.filter { it != packageName }.toSet()
        if (afetados.isEmpty()) return
        afetados.forEach(mudancasCatalogo::marcarPacote)
        catalogoEstavel = false
        // Um pacote de ícones ativo é a fonte de ícones de outros apps também.
        if (prefs.getString("pacote_icones", null) in afetados) invalidarIcones()
        else {
            filaIcones.invalidarOnde { it.substringBefore('/') in afetados }
            pedirFrameIcones()
        }
        pedirProjecaoCatalogo()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        configuracoes?.dismiss()
        trocar(Tela.INICIO)
    }
    @Suppress("DEPRECATION")
    override fun onBackPressed() { if (tela != Tela.INICIO) trocar(Tela.INICIO) else super.onBackPressed() }

    private fun carregarApps() {
        carregamentoIniciado = true
        mudancasCatalogo.marcarIntegral()
        catalogoEstavel = false
        invalidarIcones()
        pedirProjecaoCatalogo()
    }

    private fun pedirProjecaoCatalogo() {
        recargaCatalogo.pedir()?.let(::consultarCatalogo)
    }

    private fun consultarCatalogo(chamada: Long) {
        val lote = mudancasCatalogo.fotografar()
        val anterior = appsInstalados
        val jaTemCatalogo = catalogo != null
        ioCatalogo.execute {
            val resultado = runCatching {
                if (!recargaCatalogo.atual(chamada)) return@runCatching null
                val idioma = Collator.getInstance(pt)
                val ordem = compareBy<App> { it.letra == "#" }
                    .thenComparator { a, b -> idioma.compare(a.nome, b.nome) }.thenBy { it.chave }
                var usouFallback = false
                val instalados = when {
                    !jaTemCatalogo || lote.integral -> consultarInstalados(null, chamada).sortedWith(ordem)
                    lote.pacotes.isEmpty() -> anterior
                    else -> {
                        val parcial = runCatching {
                            val atualizados = lote.pacotes.flatMap { pacote ->
                                if (recargaCatalogo.atual(chamada)) consultarInstalados(pacote, chamada) else emptyList()
                            }
                            mesclarPacotes(anterior, atualizados, lote.pacotes, { it.componente.packageName }, ordem)
                        }
                        if (!recargaCatalogo.atual(chamada)) return@runCatching null
                        parcial.getOrElse {
                            usouFallback = true
                            consultarInstalados(null, chamada).sortedWith(ordem)
                        }
                    }
                }
                if (!recargaCatalogo.atual(chamada)) return@runCatching null
                val ocultos = catalogoLocal.ocultos()
                var mudouOrdem = false
                val visiveis = instalados.asSequence().filterNot { it.chave in ocultos }
                    .map { app ->
                        val apelido = catalogoLocal.apelido(app.chave)
                        if (apelido == null) app else {
                            mudouOrdem = true
                            app.copy(apelido = apelido)
                        }
                    }.toList().let { if (mudouOrdem) it.sortedWith(ordem) else it }
                val snapshot = CatalogoSnapshot(visiveis, App::chave, App::letra,
                    { Linha(titulo = it) }, { Linha(app = it) })
                ResultadoCatalogo(CatalogoProjetado(instalados, snapshot, projetarBusca(visiveis)), usouFallback)
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (recargaCatalogo.atual(chamada)) {
                    carregando = false
                    catalogoEstavel = true
                    catalogoFalhou = resultado.isFailure
                    resultado.getOrNull()?.let {
                        mudancasCatalogo.confirmar(lote)
                        if (it.usouFallback) invalidarIcones()
                        publicarCatalogo(it.catalogo)
                    }
                    if (catalogoFalhou && catalogo == null) atualizarLinhas()
                    pedirFrameIcones()
                }
                recargaCatalogo.concluir(chamada)?.let(::consultarCatalogo)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun consultarInstalados(pacote: String?, chamada: Long): List<App> {
        val consulta = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        if (pacote != null) consulta.setPackage(pacote)
        return projetarCatalogo(
            packageManager.queryIntentActivities(consulta, 0).asSequence()
                .filter { it.activityInfo.packageName != packageName },
            atual = { recargaCatalogo.atual(chamada) },
            chave = { Pair(it.activityInfo.packageName, it.activityInfo.name) },
        ) { item ->
            val classe = item.activityInfo
            val componente = ComponentName(classe.packageName, classe.name)
            App(item.loadLabel(packageManager).toString().ifBlank { classe.packageName }, componente, item)
        }
    }

    private fun invalidarIcones() {
        filaIcones.invalidar()
        pedirFrameIcones()
    }

    private fun pedirFrameIcones() {
        iconesPendentes = true
        lista.invalidate()
    }

    private fun aplicarIcone(imagem: ImageView, associacao: AssociacaoIcone) {
        associacao.vinculo.aplicar(filaIcones) { estado ->
            imagem.setImageDrawable(estado?.newDrawable(resources)?.mutate() ?: getDrawable(R.drawable.marca))
        }
    }

    private fun ligarIconesVisiveis() {
        if (!ativo || !lista.isShown || lista.childCount == 0) return
        var proximo: Pair<FilaIcones.Pedido<String>, App>? = null
        for (i in 0 until lista.childCount) {
            val linha = lista.getChildAt(i) as? LinearLayout ?: continue
            if (linha.bottom <= lista.paddingTop || linha.top >= lista.height - lista.paddingBottom) continue
            val imagem = linha.getChildAt(0) as? ImageView ?: continue
            val associacao = imagem.tag as? AssociacaoIcone ?: continue
            aplicarIcone(imagem, associacao)
            // A ordem da lista já põe favoritos antes de demais linhas no Início.
            if (catalogoEstavel && proximo == null) {
                val pedido = filaIcones.pedirComponente(associacao.app.chave)
                if (pedido != null) proximo = pedido to associacao.app
            }
        }
        val (pedido, app) = proximo ?: return
        val idPacote = prefs.getString("pacote_icones", null)
        val pixels = dp(36).coerceAtLeast(1)
        ioIcones.execute {
            val estado = runCatching {
                if (versaoMapaIcones != pedido.geracao) {
                    mapaIcones = iconesPersonalizados.carregarPacote(idPacote)
                    versaoMapaIcones = pedido.geracao
                }
                val drawable = iconesPersonalizados.resolver(app.componente, mapaIcones) {
                    runCatching { app.origemIcone.loadIcon(packageManager) }.getOrNull()
                }
                drawable?.constantState ?: drawable?.let { icon ->
                    // Não compartilha Drawable sem estado clonável entre duas linhas.
                    val bitmap = Bitmap.createBitmap(pixels, pixels, Bitmap.Config.ARGB_8888)
                    icon.setBounds(0, 0, pixels, pixels)
                    icon.draw(Canvas(bitmap))
                    BitmapDrawable(resources, bitmap).constantState
                }
            }.getOrNull()
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                filaIcones.entregar(pedido, estado)
                // O próximo frame só aplica o cache às associações atualmente visíveis.
                pedirFrameIcones()
            }
        }
    }

    private fun aplicarCatalogoLocal() = pedirProjecaoCatalogo()

    private fun publicarCatalogo(novo: CatalogoProjetado) {
        val naLista = tela == Tela.APPS
        // A primeira publicação troca a linha de carregamento pelo catálogo real.
        val restaurada = posicaoAppsRestaurada.also { posicaoAppsRestaurada = null }
        val primeira = restaurada?.getInt("posicao") ?: lista.firstVisiblePosition
        val ancora = if (naLista && restaurada == null) linhas.getOrNull(primeira) else null
        val deslocamento = restaurada?.getInt("topo")
            ?: lista.getChildAt(0)?.top?.minus(lista.paddingTop) ?: 0
        // Em modo teclado, setSelectionFromTop também altera a seleção, não só a rolagem.
        val selecionada = if (naLista && !lista.isInTouchMode) {
            val chave = linhas.getOrNull(lista.selectedItemPosition)?.app?.chave
            val topo = lista.selectedView?.top
            if (chave != null && topo != null) chave to (topo - lista.paddingTop) else null
        } else null
        catalogo = novo
        atualizarLinhas()
        if (naLista && letraAposLayout == null && linhas.isNotEmpty()) {
            val letraAtiva = ultimaLetra.takeIf { segueIndice }?.let(secoes::get)
            val posicao = (restaurada?.getString("app") ?: ancora?.app?.chave)?.let(novo.visivel.posicoes::get)
                ?: (restaurada?.getString("letra") ?: ancora?.titulo)?.let(secoes::get)
                ?: primeira.coerceIn(0, linhas.lastIndex)
            val posicaoSelecionada = selecionada?.first?.let(novo.visivel.posicoes::get)
            when {
                letraAtiva != null -> lista.setSelectionFromTop(letraAtiva, 0)
                posicaoSelecionada != null && selecionada != null ->
                    lista.setSelectionFromTop(posicaoSelecionada, selecionada.second)
                restaurada != null -> posicionarAppsAposLayout(novo, posicao, deslocamento)
                else -> lista.setSelectionFromTop(posicao, deslocamento)
            }
        }
    }

    private fun posicionarAppsAposLayout(catalogoAlvo: CatalogoProjetado, posicao: Int, deslocamento: Int) {
        // Como no salto pelo índice, o primeiro layout do ListView pode sobrescrever a seleção.
        lista.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                lista.viewTreeObserver.removeOnPreDrawListener(this)
                if (tela != Tela.APPS || catalogo !== catalogoAlvo || letraAposLayout != null) return true
                lista.setSelectionFromTop(posicao, deslocamento)
                return false
            }
        })
    }

    private fun projetarBusca(catalogo: List<App>) = Busca.Indice(catalogo, App::nomeBusca) {
        if (it.apelido != null) it.nomeOriginal else null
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
        val mudouTela = tela != nova
        tela = nova
        if (nova != Tela.INICIO) grupoAberto = null
        if (nova != Tela.APPS) {
            letraAposLayout = null
            posicaoAppsRestaurada = null
        }
        faixaBusca.visibility = if (nova == Tela.INICIO) View.VISIBLE else View.GONE
        campo = null
        tituloHora = null
        tituloData = null
        cabecalho.removeAllViews()
        val marca = faixa().apply { gravity = Gravity.CENTER_VERTICAL }
        marca.addView(View(this).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO },
            LinearLayout.LayoutParams(0,0,1f))
        marca.addView(botao("⋯") { opcoes() }.apply { contentDescription = "Configurações" },
            LinearLayout.LayoutParams(dp(48),dp(48)))
        cabecalho.addView(marca)
        when (nova) {
            Tela.INICIO -> {
                tituloHora = atalhoDoInicio(68f, texto, true, ::abrirAlarmes).apply {
                    includeFontPadding = false
                    letterSpacing = -.035f
                }
                tituloData = atalhoDoInicio(16f, suave, false, ::abrirAgenda)
                cabecalho.addView(tituloHora, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(2) })
                cabecalho.addView(tituloData, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(10) })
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
                            atualizarLinhas(apenasConsulta = true)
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
        atualizarWidget()
        lista.setSelection(0)
        if (mudouTela) suavizarEntradaDaLista(nova)
    }

    private fun animacoesAtivas(): Boolean =
        Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()

    private fun suavizarEntradaDaLista(destino: Tela) {
        lista.animate().cancel()
        lista.alpha = 1f
        // O índice nunca espera uma animação para chegar à letra escolhida.
        if (destino == Tela.APPS || !animacoesAtivas()) return
        lista.alpha = .83f
        lista.animate().alpha(1f).setDuration(115L)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
    }

    private fun atualizarWidget() {
        val mostrarNaHome = tela == Tela.INICIO
        widget.visibilidade(mostrarNaHome && inicioVisivel)
        val vista = if (mostrarNaHome) widget.obterVista() else null
        if (vista == null) {
            espacoWidget.removeAllViews()
            espacoWidget.visibility = View.GONE
        } else {
            if (vista.parent !== espacoWidget) {
                espacoWidget.removeAllViews()
                espacoWidget.addView(vista, FrameLayout.LayoutParams(-1, dp(WidgetOpcional.ALTURA_DP)))
            }
            espacoWidget.visibility = View.VISIBLE
        }
    }

    private fun dentroDoWidget(evento: MotionEvent): Boolean {
        if (espacoWidget.visibility != View.VISIBLE) return false
        espacoWidget.getLocationInWindow(posWidget)
        return evento.x >= posWidget[0] + espacoWidget.paddingLeft &&
            evento.x < posWidget[0] + espacoWidget.width - espacoWidget.paddingRight &&
            evento.y >= posWidget[1] && evento.y < posWidget[1] + espacoWidget.height - espacoWidget.paddingBottom
    }

    private fun atualizarHora() {
        val agora = Date()
        tituloHora?.apply {
            val hora = SimpleDateFormat("HH:mm",pt).format(agora)
            text = hora
            contentDescription = "$hora. Abrir alarmes"
        }
        tituloData?.apply {
            val data = SimpleDateFormat("EEEE, d 'de' MMMM",pt).format(agora)
                .replaceFirstChar { it.titlecase(pt) }
            text = data
            contentDescription = "$data. Abrir agenda"
        }
    }

    private fun atalhoDoInicio(tamanho: Float, cor: Int, forte: Boolean, abrir: () -> Unit) =
        rotulo("", tamanho, cor, forte).apply {
            minHeight = dp(48)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            isFocusable = true
            setOnClickListener { abrir() }
            val valor = android.util.TypedValue()
            if (theme.resolveAttribute(android.R.attr.selectableItemBackground, valor, true)) {
                setBackgroundResource(valor.resourceId)
            }
        }

    private fun abrirAlarmes() = tentarAtalho(
        "Não há um app disponível para mostrar os alarmes.",
        Intent(AlarmClock.ACTION_SHOW_ALARMS),
    )

    private fun abrirAgenda() {
        val hoje = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
        ContentUris.appendId(hoje, System.currentTimeMillis())
        tentarAtalho(
            "Não há um app de agenda disponível.",
            Intent(Intent.ACTION_VIEW, hoje.build()),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
        )
    }

    private fun tentarAtalho(mensagem: String, vararg opcoes: Intent) {
        for (intent in opcoes) {
            try {
                startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // Alguns aparelhos não têm app para esta ação.
            } catch (_: SecurityException) {
                // Um app do fabricante pode restringir a atividade.
            }
        }
        Toast.makeText(this, mensagem, Toast.LENGTH_SHORT).show()
    }

    private fun ordem(campo: String): List<String> {
        val bruto = prefs.getString(campo, "").orEmpty()
        ordens[campo]?.let { (anterior, ids) -> if (anterior == bruto) return ids }
        val ids = bruto.split('\n').filter(String::isNotBlank)
        ordens[campo] = bruto to ids
        return ids
    }

    private fun atualizarLinhas(apenasConsulta: Boolean = false) {
        if (apenasConsulta && tela != Tela.BUSCA) return
        val consulta = if (tela == Tela.BUSCA) campo?.text?.toString().orEmpty() else ""
        val novasLinhas = when {
            carregando -> listOf(Linha(titulo = "Carregando os aplicativos…",aviso = true))
            tela == Tela.INICIO -> linhasInicio()
            tela == Tela.APPS -> catalogo?.visivel?.linhas.orEmpty().ifEmpty {
                listOf(Linha(titulo = "Nenhum aplicativo encontrado.", aviso = true))
            }
            consulta.isBlank() -> {
                val recentes = ordem("recentes").asSequence().mapNotNull(appsPorId::get)
                val favoritos = ordem("favoritos").asSequence().mapNotNull(appsPorId::get)
                val ocultas = sugestoesOcultas()
                val sugestoes = (recentes + favoritos + apps.asSequence())
                    .filter { it.chave !in ocultas }.distinctBy { it.chave }.take(5).toList()
                if (sugestoes.isEmpty()) listOf(Linha(titulo = "Digite para encontrar um aplicativo.",aviso = true))
                else listOf(Linha(titulo = "SUGESTÕES")) + sugestoes.map { Linha(app = it) }
            }
            else -> {
                val resultado = indiceBusca.buscar(consulta)
                if (resultado.itens.isEmpty()) {
                    listOf(Linha(titulo = "Nenhum aplicativo encontrado.", aviso = true))
                } else buildList {
                    // Um palpite sempre exige toque; Enter só abre um resultado direto.
                    if (resultado.aproximado) add(Linha(titulo = "RESULTADOS APROXIMADOS"))
                    resultado.itens.forEach { add(Linha(app = it)) }
                }
            }
        }
        if (!apenasConsulta || novasLinhas != linhas) {
            linhas = novasLinhas
            adaptador.notifyDataSetChanged()
        }
        if (!apenasConsulta) atualizarIndice()
    }

    private fun linhasInicio(): List<Linha> {
        val favoritos = ordem("favoritos").mapNotNull(appsPorId::get)
        val grupos = gruposFavoritos.listar()
        if (favoritos.isEmpty() && grupos.isEmpty()) {
            return listOf(Linha(titulo = "PARA COMEÇAR"),
                Linha(titulo = "Segure um aplicativo para fixar nos favoritos.",aviso = true)) +
                apps.take(4).map { Linha(app = it) }
        }
        return buildList {
            add(Linha(titulo = "FAVORITOS"))
            favoritos.forEach { add(Linha(app = it)) }
            grupos.forEach { grupo ->
                add(Linha(grupo = grupo))
                if (grupoAberto == grupo.id) {
                    val membros = grupo.chaves.mapNotNull(appsPorId::get)
                    if (membros.isEmpty()) add(Linha(titulo = "Nenhum app do grupo está disponível.", aviso = true))
                    else membros.forEach { add(Linha(app = it, dentroDeGrupo = true)) }
                }
            }
        }
    }

    private fun posicaoIndice() = FrameLayout.LayoutParams(
        dp(48), alturaIndice(), Gravity.CENTER_VERTICAL or (if (indiceEsquerdo) Gravity.START else Gravity.END)
    ).apply {
        topMargin = dp(44)
        marginStart = dp(4)
        marginEnd = dp(4)
    }

    private fun alturaIndice(): Int {
        if (!::indice.isInitialized || letrasIndice.isEmpty()) return 0
        val pai = indice.parent as? View ?: return 0
        val disponivel = (pai.height - pai.paddingTop - pai.paddingBottom - dp(144)).coerceAtLeast(0)
        val alturaAlvo = dp(36) * letrasIndice.size
        return minOf(disponivel, alturaAlvo)
    }

    private fun redimensionarIndice() {
        if (segueIndice) return
        val altura = alturaIndice()
        val params = indice.layoutParams
        if (params.height != altura) {
            params.height = altura
            indice.layoutParams = params
        }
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
        if (espacoWidget.paddingStart != cabecalhoInicio || espacoWidget.paddingEnd != cabecalhoFim) {
            espacoWidget.setPaddingRelative(cabecalhoInicio, 0, cabecalhoFim, dp(12))
        }
        val inicio = dp(if (mostrar && indiceEsquerdo) 54 else 16)
        val fim = dp(if (mostrar && !indiceEsquerdo) 54 else 16)
        if (lista.paddingStart != inicio || lista.paddingEnd != fim) {
            lista.setPaddingRelative(inicio, 0, fim, dp(6))
        }
        val letras = letrasCatalogo
        if (tela == Tela.BUSCA || segueIndice || letras == letrasIndice) return
        letrasIndice = letras
        redimensionarIndice()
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
        if (letraAmpliada.visibility != View.VISIBLE) {
            letraAmpliada.visibility = View.VISIBLE
            if (animacoesAtivas()) {
                letraAmpliada.scaleX = .86f
                letraAmpliada.scaleY = .86f
                letraAmpliada.animate().scaleX(1f).scaleY(1f).setDuration(100L).start()
            }
        }
    }

    private fun limparSelecaoIndice() {
        destacarLetra(null)
        ultimaLetra = null
        letraAmpliada.animate().cancel()
        letraAmpliada.scaleX = 1f
        letraAmpliada.scaleY = 1f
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
            podeBuscar = tela == Tela.INICIO && !lista.canScrollVertically(1) && !dentroDoWidget(evento)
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
        }
        if (evento.actionMasked == MotionEvent.ACTION_UP) {
            val buscar = podeBuscar
            podeBuscar = false
            if (tela == Tela.INICIO) {
                val inicioDoGesto = yInicial >= raiz.height * .55f
                if (buscar && inicioDoGesto && subiuParaPesquisar(evento) && !lista.canScrollVertically(1)) {
                    cancelarToque(evento)
                    abrirBuscaComTeclado()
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

    private fun buscaEstaVazia() = tela == Tela.BUSCA && campo?.text.isNullOrBlank()

    private fun sugestoesOcultas(): Set<String> =
        prefs.getStringSet("sugestoes_ocultas", null).orEmpty()

    private fun ocultarSugestao(chave: String) {
        prefs.edit().putStringSet("sugestoes_ocultas", sugestoesOcultas() + chave).apply()
        atualizarLinhas()
    }

    private fun editarFavoritosEmLote() {
        organizarFavoritos.editar(apps.map { EntradaOrganizacao(it.chave, it.nome) }, ordem("favoritos")) { novas ->
            prefs.edit().putString("favoritos", novas.joinToString("\n")).apply()
            atualizarLinhas()
        }
    }

    private fun restaurarSugestoes() {
        val ocultas = sugestoesOcultas()
        val nomes = apps.associate { it.chave to it.nome }
        val entradas = ocultas.map { EntradaOrganizacao(it, nomes[it] ?: it.substringBefore('/')) }
            .sortedWith(compareBy({ Busca.chave(it.nome) }, { it.id }))
        organizarFavoritos.restaurar(entradas) { restauradas ->
            prefs.edit().putStringSet("sugestoes_ocultas", sugestoesOcultas() - restauradas).apply()
            atualizarLinhas()
        }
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
        opcoes.addAll(listOf("Renomear no launcher", "Ocultar do launcher"))
        if (ehFavoritoNaTela(app)) opcoes.add("Ações rápidas")
        if (buscaEstaVazia() && app.chave in ordem("recentes")) opcoes.add("Ocultar da busca vazia")
        AlertDialog.Builder(this).setTitle(app.nome).setItems(opcoes.toTypedArray()) { _, opcao ->
            when (opcoes[opcao]) {
                "Renomear no launcher" -> { renomearApp(app); return@setItems }
                "Ocultar do launcher" -> { confirmarOcultacao(app); return@setItems }
            }
            if (opcoes[opcao] == "Ocultar da busca vazia") {
                ocultarSugestao(app.chave)
                return@setItems
            }
            if (opcoes[opcao] == "Ações rápidas") {
                // Aguarda o fechamento do menu para que a janela volte a receber foco.
                lista.postDelayed({ mostrarAtalhosFavorito(app) }, 150L)
                return@setItems
            }
            val novos = acoes.getValue(opcoes[opcao]).invoke()
            prefs.edit().putString("favoritos",novos.joinToString("\n")).apply()
            atualizarLinhas()
        }.setNeutralButton("Ícone") { _, _ -> personalizarIcone(app) }.show()
    }

    private fun personalizarIcone(app: App) {
        AlertDialog.Builder(this).setTitle("Ícone: ${app.nome}")
            .setItems(arrayOf("Escolher imagem local", "Remover ícone personalizado")) { _, acao ->
                if (acao == 0) {
                    componenteParaIcone = app.chave
                    try {
                        @Suppress("DEPRECATION")
                        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            type = "image/*"
                            addCategory(Intent.CATEGORY_OPENABLE)
                            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }, 0x6a31)
                    } catch (_: android.content.ActivityNotFoundException) {
                        componenteParaIcone = null
                        avisoIcone("O seletor de imagens não está disponível.")
                    }
                } else {
                    io.execute {
                        val removeu = iconesPersonalizados.restaurar(app.chave)
                        runOnUiThread {
                            if (isDestroyed || isFinishing) return@runOnUiThread
                            if (removeu) invalidarIcones() else avisoIcone("Não consegui remover o ícone.")
                        }
                    }
                }
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun receberIcone(resultCode: Int, data: Intent?) {
        val chave = componenteParaIcone ?: return
        componenteParaIcone = null
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        io.execute {
            val salvou = iconesPersonalizados.salvar(chave, uri)
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                if (salvou) invalidarIcones()
                else avisoIcone("Escolha um PNG, JPEG ou WebP local de até 2 MB e 4096 pixels por lado.")
            }
        }
    }

    private fun escolherPacoteDeIcones() {
        io.execute {
            val pacotes = runCatching { iconesPersonalizados.listarPacotes() }.getOrDefault(emptyList())
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                val nomes = listOf("Usar ícones do Android") + pacotes.map { it.nome }
                AlertDialog.Builder(this).setTitle("Pacote de ícones")
                    .setItems(nomes.toTypedArray()) { _, opcao ->
                        val id = pacotes.getOrNull(opcao - 1)?.id
                        if (id == null) {
                            prefs.edit().remove("pacote_icones").apply()
                            invalidarIcones()
                            configuracoes?.atualizarEstados()
                        } else io.execute {
                            val compativel = iconesPersonalizados.carregarPacote(id) != null
                            runOnUiThread {
                                if (!isDestroyed && !isFinishing) {
                                    if (compativel) {
                                        prefs.edit().putString("pacote_icones", id).apply()
                                        rotuloPacoteIcones = id to pacotes[opcao - 1].nome
                                        invalidarIcones()
                                        configuracoes?.atualizarEstados()
                                    } else avisoIcone("Esse pacote não tem um mapa de ícones compatível.")
                                }
                            }
                        }
                    }.setNegativeButton("Cancelar", null).show()
            }
        }
    }

    private fun avisoIcone(texto: String) {
        Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
    }

    private fun renomearApp(app: App) {
        val entrada = EditText(this).apply {
            hint = app.nomeOriginal
            contentDescription = "Apelido do aplicativo"
            setSingleLine(true)
            setText(app.apelido.orEmpty())
            selectAll()
        }
        val dialogo = AlertDialog.Builder(this).setTitle("Renomear no launcher")
            .setMessage("O nome do aplicativo no Android não muda.")
            .setView(FrameLayout(this).apply {
                setPadding(dp(24), 0, dp(24), 0)
                addView(entrada, FrameLayout.LayoutParams(-1, -2))
            })
            .setPositiveButton("Salvar", null).setNegativeButton("Cancelar", null)
        if (app.apelido != null) dialogo.setNeutralButton("Remover apelido") { _, _ ->
            catalogoLocal.removerApelido(app.chave)
            aplicarCatalogoLocal()
        }
        val janela = dialogo.create()
        janela.show()
        janela.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (!catalogoLocal.salvarApelido(app.chave, entrada.text.toString())) {
                entrada.error = CatalogoLocal.ERRO_APELIDO
                return@setOnClickListener
            }
            aplicarCatalogoLocal()
            janela.dismiss()
        }
    }

    private fun confirmarOcultacao(app: App) {
        AlertDialog.Builder(this).setTitle("Ocultar ${app.nome}?")
            .setMessage("O app sai da lista, dos favoritos visíveis e da busca. Não é desinstalado; em Apps ocultos você pode restaurá-lo.")
            .setPositiveButton("Ocultar") { _, _ ->
                catalogoLocal.alterarVisibilidade(app.chave, true)
                aplicarCatalogoLocal()
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun mostrarAppsOcultos() {
        val ids = catalogoLocal.ocultos()
        val ocultos = appsInstalados.filter { it.chave in ids }
        val dialogo = AlertDialog.Builder(this).setTitle("Apps ocultos")
            .setNegativeButton("Fechar", null)
        if (ocultos.isEmpty()) dialogo.setMessage("Nenhum aplicativo instalado está oculto.")
        else dialogo.setItems(ocultos.map { catalogoLocal.apelido(it.chave) ?: it.nomeOriginal }.toTypedArray()) { _, posicao ->
            catalogoLocal.alterarVisibilidade(ocultos[posicao].chave, false)
            aplicarCatalogoLocal()
        }
        dialogo.show()
    }

    private fun abrir(app: App) {
        val intent = Intent.makeMainActivity(app.componente)
        try {
            startActivity(intent)
            val novos = (listOf(app.chave) + ordem("recentes").filterNot { it == app.chave }).take(12)
            prefs.edit().putString("recentes",novos.joinToString("\n")).apply()
            // Em vários aparelhos, Home apenas traz o launcher para frente, sem emitir novo Intent.
            if (tela != Tela.INICIO) trocar(Tela.INICIO)
        } catch (_: android.content.ActivityNotFoundException) {
            avisoApp()
        } catch (_: SecurityException) { avisoApp() }
    }

    private fun avisoApp() {
        Toast.makeText(this,"Não foi possível abrir o aplicativo.",Toast.LENGTH_SHORT).show()
        carregarApps()
    }

    private fun atualizarFundoDoLauncher() {
        FundoLauncher.aplicar(window, fundoDoLauncher, fundo, prefs.getBoolean("mostrar_papel_de_parede", false))
    }

    private fun alternarPapelDeParede() {
        val atual = prefs.getBoolean("mostrar_papel_de_parede", false)
        prefs.edit().putBoolean("mostrar_papel_de_parede", !atual).apply()
        // Reabre a superfície: algumas composições do Android não trocam o fundo em uma janela já exibida.
        recreate()
    }

    private fun estadoPacoteDeIcones(): String {
        val id = prefs.getString("pacote_icones", null) ?: return "Ícones do Android"
        rotuloPacoteIcones?.takeIf { it.first == id }?.let {
            return it.second ?: "Pacote indisponível"
        }
        if (consultaRotuloIcones != id) {
            consultaRotuloIcones = id
            io.execute {
                val nome = runCatching { iconesPersonalizados.listarPacotes().firstOrNull { it.id == id }?.nome }.getOrNull()
                runOnUiThread {
                    if (consultaRotuloIcones == id) {
                        consultaRotuloIcones = null
                        if (!isFinishing && !isDestroyed && prefs.getString("pacote_icones", null) == id) {
                            rotuloPacoteIcones = id to nome
                            configuracoes?.atualizarEstados()
                        }
                    }
                }
            }
        }
        return "Consultando pacote…"
    }

    private fun selecionarLadoDaRegua() {
        AlertDialog.Builder(this).setTitle("Lado da régua")
            .setSingleChoiceItems(arrayOf("Esquerda", "Direita"), if (indiceEsquerdo) 0 else 1) { dialogo, opcao ->
                if ((opcao == 0) != indiceEsquerdo) inverterIndice()
                dialogo.dismiss()
                configuracoes?.atualizarEstados()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun opcoes(rota: String? = null, origemBuscaVazia: Boolean = buscaEstaVazia()) {
        if (configuracoes?.isShowing == true || isFinishing || isDestroyed) return
        configuracoesOrigemBuscaVazia = origemBuscaVazia
        fun item(
            rotulo: String,
            detalhe: () -> String? = { null },
            visivel: () -> Boolean = { true },
            acao: () -> Unit,
        ) = TelaConfiguracoes.Item({ rotulo }, detalhe, visivel, acao = acao)
        fun valor(rotulo: String, estado: () -> String, acao: () -> Unit) =
            TelaConfiguracoes.Item({ rotulo }, tipo = TelaConfiguracoes.Tipo.VALOR, estado = estado, acao = acao)
        val paginas = listOf(
            TelaConfiguracoes.Pagina("aparencia", "Aparência", "Densidade, ícones, papel de parede e widget", listOf(
                valor("Densidade da lista", { densidade.rotulo }) { escolherDensidade() },
                TelaConfiguracoes.Item(
                    { "Papel de parede" },
                    detalhe = { "Aplica no Início" },
                    visivel = { FundoLauncher.disponivel() },
                    tipo = TelaConfiguracoes.Tipo.ACAO,
                    estado = { if (prefs.getBoolean("mostrar_papel_de_parede", false)) "Visível" else "Oculto" },
                    verbo = { if (prefs.getBoolean("mostrar_papel_de_parede", false)) "Ocultar" else "Mostrar" },
                ) {
                    // A troca recria a Home para dar novamente a ela o alvo nativo do wallpaper.
                    configuracoes?.dismiss()
                    alternarPapelDeParede()
                },
                valor("Pacote de ícones", ::estadoPacoteDeIcones) { escolherPacoteDeIcones() },
                item("Widget do Início") { widget.gerenciar(raiz.width - espacoWidget.paddingLeft - espacoWidget.paddingRight) },
            )),
            TelaConfiguracoes.Pagina("apps", "Apps e favoritos", "Organize favoritos, grupos e apps ocultos", listOf(
                item("Editar favoritos") { editarFavoritosEmLote() },
                item("Grupos de favoritos") { mostrarGrupos() },
                item("Apps ocultos") { mostrarAppsOcultos() },
                item("Restaurar sugestões ocultas", visivel = {
                    origemBuscaVazia && sugestoesOcultas().isNotEmpty()
                }) { restaurarSugestoes() },
            )),
            TelaConfiguracoes.Pagina("gestos", "Gestos", "Guia de gestos e posição da régua", listOf(
                item("Como usar os gestos") { mostrarGestos() },
                valor("Lado da régua", { if (indiceEsquerdo) "Esquerda" else "Direita" }) { selecionarLadoDaRegua() },
            )),
            TelaConfiguracoes.Pagina("sistema", "Sistema", "Tela inicial padrão, atualização e backup", listOf(
                item("Escolher tela inicial padrão", { "Abre o seletor do Android" }) { escolherTelaInicial() },
                item("Atualizações") { atualizador.abrir() },
                item("Backup local") { opcoesBackup() },
                item("Sobre esta prévia") {
                    AlertDialog.Builder(this).setTitle("Prévia 0.1")
                        .setMessage("Apps, favoritos e busca ficam no dispositivo. A consulta de atualização ao GitHub só acontece quando você solicita.")
                        .setPositiveButton("Fechar", null).show()
                },
            )),
        )
        val atalhos = listOf(
            item("Todos os apps") { configuracoes?.dismiss(); trocar(Tela.APPS) },
            item("Pesquisar aplicativos") { configuracoes?.dismiss(); trocar(Tela.BUSCA) },
        )
        TelaConfiguracoes(this, paginas, atalhos, rota).also { janela ->
            configuracoes = janela
            janela.setOnDismissListener { if (configuracoes === janela) configuracoes = null }
            janela.show()
        }
    }

    private fun escolherTelaInicial() {
        if (Build.VERSION.SDK_INT >= 29) {
            val papeis = getSystemService(RoleManager::class.java)
            if (papeis.isRoleAvailable(RoleManager.ROLE_HOME) && !papeis.isRoleHeld(RoleManager.ROLE_HOME)) {
                @Suppress("DEPRECATION")
                startActivityForResult(papeis.createRequestRoleIntent(RoleManager.ROLE_HOME), 1)
                return
            }
        }
        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    private fun escolherDensidade() {
        val densidades = Densidade.entries
        AlertDialog.Builder(this).setTitle("Densidade da lista")
            .setSingleChoiceItems(densidades.map { it.rotulo }.toTypedArray(), densidade.ordinal) { dialogo, opcao ->
                val nova = densidades[opcao]
                if (densidade != nova) {
                    densidade = nova
                    prefs.edit().putString("densidade_lista", nova.name).apply()
                    adaptador.notifyDataSetChanged()
                }
                dialogo.dismiss()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun mostrarGrupos() {
        val grupos = gruposFavoritos.listar()
        val nomes = arrayOf("Criar grupo", *grupos.map { it.nome }.toTypedArray())
        AlertDialog.Builder(this).setTitle("Grupos de favoritos").setItems(nomes) { _, posicao ->
            if (posicao == 0) {
                if (grupos.size >= GruposFavoritos.LIMITE) {
                    Toast.makeText(this, "Limite de 12 grupos atingido.", Toast.LENGTH_SHORT).show()
                } else editarNomeGrupo(null)
            } else menuGrupo(grupos[posicao - 1])
        }.setNegativeButton("Fechar", null).show()
    }

    private fun menuGrupo(grupo: GrupoFavorito) {
        val opcoes = arrayOf("Renomear grupo", "Editar apps do grupo", "Excluir grupo")
        AlertDialog.Builder(this).setTitle(grupo.nome).setItems(opcoes) { _, escolha ->
            when (escolha) {
                0 -> editarNomeGrupo(grupo)
                1 -> escolherAppsDoGrupo(grupo, grupo.nome)
                2 -> AlertDialog.Builder(this).setTitle("Excluir grupo?")
                    .setMessage("Os apps e seus favoritos individuais não serão alterados.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Excluir") { _, _ ->
                        gruposFavoritos.remover(grupo.id)
                        if (grupoAberto == grupo.id) grupoAberto = null
                        atualizarLinhas()
                    }.show()
            }
        }.setNegativeButton("Fechar", null).show()
    }

    private fun editarNomeGrupo(grupo: GrupoFavorito?) {
        val entrada = EditText(this).apply {
            hint = "Nome do grupo"
            contentDescription = hint
            setSingleLine(true)
            setText(grupo?.nome.orEmpty())
            selectAll()
        }
        val dialogo = AlertDialog.Builder(this)
            .setTitle(if (grupo == null) "Criar grupo" else "Renomear grupo")
            .setView(FrameLayout(this).apply {
                setPadding(dp(24), 0, dp(24), 0)
                addView(entrada, FrameLayout.LayoutParams(-1, -2))
            })
            .setPositiveButton(if (grupo == null) "Continuar" else "Salvar", null)
            .setNegativeButton("Cancelar", null).show()
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val nome = entrada.text.toString().trim()
            if (!gruposFavoritos.nomeValido(nome) ||
                gruposFavoritos.listar().any { it.id != grupo?.id && it.nome.equals(nome, true) }) {
                entrada.error = "Use um nome único com até 40 caracteres."
                return@setOnClickListener
            }
            if (grupo == null) {
                dialogo.dismiss()
                escolherAppsDoGrupo(null, nome)
            } else if (gruposFavoritos.salvar(grupo.id, nome, grupo.chaves)) {
                dialogo.dismiss()
                atualizarLinhas()
            }
        }
    }

    private fun escolherAppsDoGrupo(grupo: GrupoFavorito?, nome: String) {
        val opcoes = apps.toList()
        val selecionados = grupo?.chaves.orEmpty().toMutableSet()
        val marcas = BooleanArray(opcoes.size) { i -> opcoes[i].chave in selecionados }
        val dialogo = AlertDialog.Builder(this)
            .setTitle("Escolha de 2 a 16 apps")
            .setMultiChoiceItems(opcoes.map { it.nome }.toTypedArray(), marcas) { _, i, marcado ->
                if (marcado) selecionados.add(opcoes[i].chave) else selecionados.remove(opcoes[i].chave)
            }
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar", null).show()
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (selecionados.size !in GruposFavoritos.MINIMO_APPS..GruposFavoritos.MAXIMO_APPS) {
                Toast.makeText(this, "Escolha de 2 a 16 apps.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (gruposFavoritos.salvar(grupo?.id, nome, selecionados.toList())) {
                dialogo.dismiss()
                atualizarLinhas()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun opcoesBackup() {
        AlertDialog.Builder(this).setTitle("Backup local")
            .setItems(arrayOf("Exportar favoritos e ajustes", "Importar backup")) { _, opcao ->
                val exportar = opcao == 0
                val intent = Intent(if (exportar) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
                    .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                if (exportar) intent.putExtra(Intent.EXTRA_TITLE, "launcher-backup.txt")
                try {
                    startActivityForResult(intent, if (exportar) EXPORTAR_BACKUP else IMPORTAR_BACKUP)
                } catch (_: android.content.ActivityNotFoundException) {
                    Toast.makeText(this, "O seletor de arquivos não está disponível.", Toast.LENGTH_LONG).show()
                }
            }.show()
    }

    private fun receberBackup(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode != RESULT_OK) return
        val uri = data?.data
        if (uri == null || uri.scheme != "content") {
            Toast.makeText(this, "Não foi possível acessar o arquivo selecionado.", Toast.LENGTH_LONG).show()
            return
        }
        if (requestCode == EXPORTAR_BACKUP) exportarBackup(uri) else importarBackup(uri)
    }

    private fun exportarBackup(uri: Uri) {
        val dados = BackupLocal.Dados(ordem("favoritos"), indiceEsquerdo)
        ioBackup.execute {
            val resultado = runCatching {
                val bytes = BackupLocal.gravar(dados)
                val saida = contentResolver.openOutputStream(uri, "wt")
                    ?: throw java.io.IOException("Sem acesso ao arquivo de destino.")
                saida.use { it.write(bytes) }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val mensagem = if (resultado.isSuccess) "Backup exportado." else "Não foi possível exportar o backup."
                Toast.makeText(this, mensagem, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun importarBackup(uri: Uri) {
        ioBackup.execute {
            val resultado = runCatching {
                val entrada = contentResolver.openInputStream(uri)
                    ?: throw java.io.IOException("Sem acesso ao arquivo selecionado.")
                entrada.use(BackupLocal::ler)
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                resultado.onSuccess(::revisarBackup).onFailure { erro ->
                    val mensagem = (erro as? BackupLocal.Invalido)?.message
                        ?: "Não foi possível ler o backup."
                    AlertDialog.Builder(this).setTitle("Backup não importado")
                        .setMessage("$mensagem Nenhum dado foi alterado.")
                        .setPositiveButton("Fechar", null).show()
                }
            }
        }
    }

    private fun revisarBackup(dados: BackupLocal.Dados) {
        val quantidadeAtual = ordem("favoritos").size
        val ladoAtual = if (indiceEsquerdo) "esquerda" else "direita"
        val ladoNovo = if (dados.indiceEsquerdo) "esquerda" else "direita"
        val nomes = apps.associate { it.chave to it.nome }
        val amostra = dados.favoritos.take(5).joinToString(", ") { id ->
            nomes[id]?.replace('\n', ' ')?.take(40) ?: id.substringBefore('/')
        }
        val lista = if (amostra.isEmpty()) "" else "Ordem no backup: $amostra" +
            (if (dados.favoritos.size > 5) " e mais ${dados.favoritos.size - 5}" else "") + ".\n"
        AlertDialog.Builder(this).setTitle("Revisar backup")
            .setMessage(
                "Favoritos: $quantidadeAtual agora; ${dados.favoritos.size} no backup.\n" +
                "Índice: $ladoAtual → $ladoNovo.\n$lista\n" +
                "Isso substitui a lista e sua ordem. Apps não instalados ficam na lista salva, " +
                "mas não aparecem até voltarem ao aparelho. O histórico e outros ajustes não mudam."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Substituir") { _, _ ->
                prefs.edit()
                    .putString("favoritos", dados.favoritos.joinToString("\n"))
                    .putBoolean("indice_esquerdo", dados.indiceEsquerdo)
                    .apply()
                indiceEsquerdo = dados.indiceEsquerdo
                indice.layoutParams = posicaoIndice()
                letraAmpliada.layoutParams = posicaoLetraAmpliada()
                redimensionarIndice()
                atualizarLinhas()
                Toast.makeText(this, "Backup restaurado.", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun mostrarGestos() {
        AlertDialog.Builder(this).setTitle("Como usar os gestos")
            .setMessage(
                "Busca: deslize para cima começando logo acima da barra do Android, " +
                "mesmo se houver mais favoritos abaixo. No meio da lista, deslize para rolar. " +
                "Com um único resultado, toque em Ir no teclado para abri-lo.\n\n" +
                "Apps: arraste ou toque nas letras da lateral. Você pode escolher o lado no menu.\n\n" +
                "Notificações: puxe a barra de status do Android, no topo da tela.\n\n" +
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
        override fun isEnabled(position: Int) = getItem(position).let { it.app != null || it.grupo != null }
        override fun getViewTypeCount() = 3
        override fun getItemViewType(position: Int) = getItem(position).let { if (it.grupo != null) 2 else if (it.app != null) 1 else 0 }
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val item = getItem(position)
            item.grupo?.let { grupo ->
                val aberto = grupoAberto == grupo.id
                val linhaGrupo = (convertView as? LinearLayout) ?: faixa().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), 0, dp(12), 0)
                    addView(rotulo("", 18f, texto, true), LinearLayout.LayoutParams(0, -2, 1f))
                    addView(rotulo("", 20f, destaque, true).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO })
                }
                linhaGrupo.minimumHeight = dp(densidade.alturaDp)
                (linhaGrupo.getChildAt(0) as TextView).text = grupo.nome
                if (Build.VERSION.SDK_INT >= 30) linhaGrupo.stateDescription = if (aberto) "Expandido" else "Recolhido"
                (linhaGrupo.getChildAt(1) as TextView).text = if (aberto) "⌄" else "›"
                return linhaGrupo
            }
            val app = item.app
            if (app == null) return ((convertView as? TextView) ?: rotulo("",13f,destaque,true)).apply {
                text = item.titulo
                val secaoInicio = tela == Tela.INICIO && item.titulo == "FAVORITOS"
                textSize = if (item.aviso) 15f else if (secaoInicio) 11f else 13f
                setTextColor(if (item.aviso || secaoInicio) suave else destaque)
                letterSpacing = if (item.aviso) 0f else .09f
                setPadding(dp(12),dp(if (secaoInicio) 6 else 12),dp(12),dp(if (secaoInicio) 4 else 8))
            }
            val linha = (convertView as? LinearLayout) ?: faixa().apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10),dp(4),dp(10),dp(4))
                val tema = android.util.TypedValue()
                this@Inicio.theme.resolveAttribute(android.R.attr.selectableItemBackground,tema,true)
                if (tema.resourceId != 0) setBackgroundResource(tema.resourceId)
                addView(ImageView(this@Inicio),LinearLayout.LayoutParams(dp(36),dp(36)))
                addView(rotulo("",18f,texto,false),LinearLayout.LayoutParams(0,-2,1f).apply { marginStart = dp(16) })
            }
            linha.minimumHeight = dp(densidade.alturaDp)
            linha.setPadding(dp(if (item.dentroDeGrupo) 28 else 10), dp(4), dp(10), dp(4))
            val imagem = linha.getChildAt(0) as ImageView
            val antiga = imagem.tag as? AssociacaoIcone
            val associacao = if (antiga != null && antiga.app === app) antiga else AssociacaoIcone(app).also { imagem.tag = it }
            aplicarIcone(imagem, associacao)
            iconesPendentes = true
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
