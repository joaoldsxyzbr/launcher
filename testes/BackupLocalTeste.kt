package br.com.joaolds.launcher

import java.io.ByteArrayInputStream
import java.io.InputStream

fun main() {
    fun ler(texto: String) = BackupLocal.ler(ByteArrayInputStream(texto.encodeToByteArray()))
    fun invalido(dados: String) = check(runCatching { ler(dados) }.exceptionOrNull() is BackupLocal.Invalido)
    fun base(qtd: Int) = "MeusAppsBackup/1\nindice=esquerda\nfavoritos=$qtd\n"
    val esperado = BackupLocal.Dados(listOf("br.example.z/.Launcher", "org.example.a/.Main\$Home"), true)
    val bytes = BackupLocal.gravar(esperado)
    check(BackupLocal.ler(ByteArrayInputStream(bytes)) == esperado)
    check(bytes.decodeToString() == base(2) +
        "favorito=br.example.z/.Launcher\nfavorito=org.example.a/.Main\$Home\n")
    check(ler(base(1) + "favorito=br.example.z/br.example.z.Launcher\n") ==
        BackupLocal.Dados(listOf("br.example.z/.Launcher"), true))
    check(ler(base(0).replace("\n", "\r\n")) == BackupLocal.Dados(emptyList(), true))
    check(ler("MeusAppsBackup/1\nindice=direita\nfavoritos=1\nfavorito=android/.Main\n") ==
        BackupLocal.Dados(listOf("android/.Main"), false))
    check(ler(BackupLocal.gravar(BackupLocal.Dados(emptyList(), false)).decodeToString()) ==
        BackupLocal.Dados(emptyList(), false))

    listOf(
        "", base(0).replace("/1", "/2"), "MeusAppsBackup/1\n", base(0).replace("esquerda", "false"),
        base(1) + "indice=direita\n", base(1) + "recentes=com.test/.Home\n",
        base(2) + "favorito=com.test/.Home\nfavorito=com.test/com.test.Home\n",
        base(2) + "favorito=com.test/.Home\nfavorito=com.test/.Home\n",
        base(1) + "favorito=com.test\n", base(1) + "favorito=com.test/.home/screens\n",
        base(1) + "favorito=com.test/\n", base(1) + "favorito= com.test/.Main\n",
        base(1) + "favorito=com.test/.Control\u0000\n",
        base(1) + "favorito=com..test/.Main\n", base(1) + "\n",
        base(1) + "favorito=com.test/." + "A".repeat(600) + "\n",
        base(4097) + (0..4096).joinToString("\n", postfix = "\n") { "favorito=org.example/.App$it" },
        base(2) + "favorito=com.test/.Home\n",
        base(1) + "favorito=com.test/.Home",
    ).forEach(::invalido)
    check(runCatching {
        BackupLocal.ler(ByteArrayInputStream(base(1).encodeToByteArray() + byteArrayOf(0xc3.toByte(), 0x28)))
    }.exceptionOrNull() is BackupLocal.Invalido)
    check(runCatching {
        BackupLocal.ler(object : InputStream() {
            override fun read(): Int = 'x'.code
        })
    }.exceptionOrNull() is BackupLocal.Invalido)
    check(runCatching {
        BackupLocal.gravar(BackupLocal.Dados(listOf("invalid"), true))
    }.exceptionOrNull() is BackupLocal.Invalido)
    println("BackupLocal: round-trip, ordem, ausência de favoritos e entradas inválidas validadas.")
}
