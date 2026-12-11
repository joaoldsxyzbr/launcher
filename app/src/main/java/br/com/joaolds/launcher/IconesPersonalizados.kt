package br.com.joaolds.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.AtomicFile
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt

/** Somente imagens locais e recursos do pacote escolhido; nunca carrega código externo. */
internal class IconesPersonalizados(private val contexto: Context) {
    data class OpcaoPacote(val id: String, val nome: String)
    data class Pacote(val id: String, val recursos: Resources, val mapeamento: Map<String, String>)

    private val dir = File(contexto.filesDir, "icones-locais")
    private val pm = contexto.packageManager

    private fun arquivo(componente: String) = AtomicFile(File(dir, IconeDados.nomeArquivo(componente)))

    /** O URI serve só para ler e copiar uma vez; nenhuma concessão persistente é feita. */
    fun salvar(componente: String, uri: Uri): Boolean {
        if (uri.scheme != "content") return false
        return runCatching {
            val dados = contexto.contentResolver.openInputStream(uri)?.use {
                IconeDados.lerLimitado(it, MAX_IMAGEM)
            } ?: return false
            val bitmap = decodificar(dados) ?: return false
            try {
                if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) return false
                synchronized(ACESSO_ATOMICO) {
                    val destino = arquivo(componente)
                    val saida = destino.startWrite()
                    try {
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, saida)) throw IOException("PNG inválido")
                        destino.finishWrite(saida)
                    } catch (falha: Exception) {
                        destino.failWrite(saida)
                        throw falha
                    }
                }
                true
            } finally { bitmap.recycle() }
        }.getOrDefault(false)
    }

    fun restaurar(componente: String): Boolean = runCatching {
        synchronized(ACESSO_ATOMICO) {
            val destino = arquivo(componente)
            destino.delete()
            !destino.baseFile.exists()
        }
    }.getOrDefault(false)

    fun listarPacotes(): List<OpcaoPacote> = ACOES.asSequence().flatMap { acao ->
        pm.queryIntentActivities(Intent(acao), 0).asSequence()
    }.filter { it.activityInfo.packageName != contexto.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map { item ->
            OpcaoPacote(item.activityInfo.packageName,
                item.activityInfo.applicationInfo.loadLabel(pm).toString())
        }.sortedBy { it.nome }.toList()

    fun carregarPacote(id: String?): Pacote? {
        if (id.isNullOrBlank()) return null
        return runCatching {
            if (ACOES.none { acao -> pm.queryIntentActivities(Intent(acao).setPackage(id), 0).isNotEmpty() }) {
                return null
            }
            val recursos = pm.getResourcesForApplication(id)
            val recursoXml = recursos.getIdentifier("appfilter", "xml", id)
            val mapa = if (recursoXml != 0) {
                recursos.getXml(recursoXml).use(::lerMapa)
            } else {
                val bytes = recursos.assets.open("appfilter.xml").use {
                    IconeDados.lerLimitado(it, MAX_XML)
                } ?: return null
                val parser = Xml.newPullParser().apply {
                    setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
                    setInput(bytes.inputStream(), "UTF-8")
                }
                lerMapa(parser)
            }
            if (mapa.isEmpty()) null else Pacote(id, recursos, mapa)
        }.getOrNull()
    }

    fun resolver(componente: ComponentName, pacote: Pacote?, nativo: () -> Drawable?): Drawable? {
        val chave = componente.flattenToShortString()
        return IconeDados.priorizar(
            local = {
                val dados = runCatching {
                    synchronized(ACESSO_ATOMICO) {
                        if (!dir.isDirectory) null else
                            arquivo(chave).openRead().use { IconeDados.lerLimitado(it, MAX_IMAGEM) }
                    }
                }.getOrNull()
                dados?.let(::decodificar)?.let { BitmapDrawable(contexto.resources, it) }
            },
            pacote = {
                if (pacote == null) null else lerDoPacote(pacote, chave)
            },
            nativo = nativo,
        )
    }

    private fun lerDoPacote(pacote: Pacote, componente: String): Drawable? = runCatching {
        val nome = pacote.mapeamento[componente] ?: return null
        val id = pacote.recursos.getIdentifier(nome, "drawable", pacote.id)
            .takeIf { it != 0 } ?: pacote.recursos.getIdentifier(nome, "mipmap", pacote.id)
        if (id == 0) return null
        val dados = pacote.recursos.openRawResource(id).use {
            IconeDados.lerLimitado(it, MAX_IMAGEM)
        } ?: return null
        decodificar(dados)?.let { BitmapDrawable(contexto.resources, it) }
    }.getOrNull()

    private fun lerMapa(parser: XmlPullParser): Map<String, String> {
        val mapa = linkedMapOf<String, String>()
        var eventos = 0
        var evento = parser.eventType
        while (evento != XmlPullParser.END_DOCUMENT && eventos++ < MAX_EVENTOS_XML) {
            if (evento == XmlPullParser.DOCDECL) return emptyMap()
            if (evento == XmlPullParser.START_TAG && parser.name == "item") {
                val valor = parser.getAttributeValue(null, "component")
                val nome = IconeDados.nomeRecurso(parser.getAttributeValue(null, "drawable"))
                val chave = valor?.takeIf { it.length <= 512 && it.startsWith("ComponentInfo{") && it.endsWith("}") }
                    ?.removePrefix("ComponentInfo{")?.dropLast(1)?.let(ComponentName::unflattenFromString)
                    ?.flattenToShortString()
                if (chave != null && nome != null && mapa.size < MAX_ITENS) mapa.putIfAbsent(chave, nome)
            }
            evento = parser.nextToken()
        }
        return if (evento == XmlPullParser.END_DOCUMENT) mapa else emptyMap()
    }

    private fun decodificar(dados: ByteArray): Bitmap? = runCatching {
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(dados, 0, dados.size, limites)
        val formato = limites.outMimeType ?: return null
        if (formato !in FORMATOS ||
            limites.outWidth !in 1..MAX_DIMENSAO || limites.outHeight !in 1..MAX_DIMENSAO
        ) return null
        val maior = maxOf(limites.outWidth, limites.outHeight)
        var amostra = 1
        while ((maior + amostra - 1) / amostra > 2 * TAMANHO_ICONE) amostra *= 2
        val opcoes = BitmapFactory.Options().apply {
            inSampleSize = amostra
            inScaled = false
        }
        val bitmap = BitmapFactory.decodeByteArray(dados, 0, dados.size, opcoes) ?: return null
        val dimensao = maxOf(bitmap.width, bitmap.height)
        if (dimensao <= TAMANHO_ICONE) bitmap else {
            val escala = TAMANHO_ICONE.toFloat() / dimensao
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * escala).roundToInt().coerceAtLeast(1),
                (bitmap.height * escala).roundToInt().coerceAtLeast(1), true).also {
                if (it !== bitmap) bitmap.recycle()
            }
        }
    }.getOrNull()

    private companion object {
        // AtomicFile recupera gravações interrompidas, mas exige exclusão mútua do chamador.
        val ACESSO_ATOMICO = Any()
        val ACOES = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
        val FORMATOS = setOf("image/png", "image/jpeg", "image/webp")
        const val MAX_IMAGEM = 2 * 1024 * 1024
        const val MAX_XML = 4 * 1024 * 1024
        const val MAX_DIMENSAO = 4096
        const val TAMANHO_ICONE = 128
        const val MAX_ITENS = 40000
        const val MAX_EVENTOS_XML = 180000
    }
}
