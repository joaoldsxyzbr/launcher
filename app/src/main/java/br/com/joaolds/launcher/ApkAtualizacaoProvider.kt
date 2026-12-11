package br.com.joaolds.launcher

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** Somente APKs verificados, em cache privado, com leitura concedida ao instalador do sistema. */
class ApkAtualizacaoProvider : ContentProvider() {
    companion object {
        internal const val MIME = "application/vnd.android.package-archive"
        private val NOME = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.apk")
    }

    override fun onCreate() = true

    private fun arquivo(uri: Uri): File {
        val ctx = context ?: throw FileNotFoundException()
        val nome = uri.pathSegments.singleOrNull()
        if (uri.authority != "${ctx.packageName}.atualizacao" || nome == null ||
            !NOME.matches(nome) || uri.query != null || uri.fragment != null
        ) throw FileNotFoundException()
        return File(File(ctx.cacheDir, "atualizacoes"), nome).takeIf { it.isFile } ?: throw FileNotFoundException()
    }

    override fun getType(uri: Uri): String = MIME
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException()
        return ParcelFileDescriptor.open(arquivo(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val arquivo = arquivo(uri)
        val colunas = projection?.toList()?.toTypedArray() ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(colunas, 1).apply {
            addRow(colunas.map { chave -> when (chave) {
                OpenableColumns.DISPLAY_NAME -> "launcher.apk"
                OpenableColumns.SIZE -> arquivo.length()
                else -> null
            } })
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
}
