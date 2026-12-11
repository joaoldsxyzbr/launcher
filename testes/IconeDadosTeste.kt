// kotlinc app/src/main/java/br/com/joaolds/launcher/IconeDados.kt testes/IconeDadosTeste.kt -include-runtime -d /tmp/icones-teste.jar && java -jar /tmp/icones-teste.jar
package br.com.joaolds.launcher

import java.io.ByteArrayInputStream

fun main() {
    val chave = "br.com.exemplo/.Inicio"
    val nome = IconeDados.nomeArquivo(chave)
    check(nome.matches(Regex("[a-f0-9]{64}\\.png")))
    check(nome == IconeDados.nomeArquivo(chave))
    check(nome != IconeDados.nomeArquivo("br.com.outro/.Inicio"))
    check(IconeDados.nomeArquivo("../../fuga").matches(Regex("[a-f0-9]{64}\\.png")))
    check(IconeDados.lerLimitado(ByteArrayInputStream(byteArrayOf(1,2,3)), 3)!!.contentEquals(byteArrayOf(1,2,3)))
    check(IconeDados.lerLimitado(ByteArrayInputStream(byteArrayOf(1,2,3,4)), 3) == null)
    check(IconeDados.lerLimitado(ByteArrayInputStream(byteArrayOf()), 3)!!.isEmpty())
    check(IconeDados.nomeRecurso("com_example_app") == "com_example_app")
    check(IconeDados.nomeRecurso("../../imagem") == null)
    check(IconeDados.nomeRecurso("@drawable/icone") == null)
    val chamadas = mutableListOf<String>()
    fun fonte(nome: String, existe: Boolean): () -> String? = {
        chamadas.add(nome)
        nome.takeIf { existe }
    }
    check(IconeDados.priorizar(fonte("local", true), fonte("pacote", true), fonte("nativo", true)) == "local")
    check(chamadas == listOf("local"))
    chamadas.clear()
    check(IconeDados.priorizar(fonte("local", false), fonte("pacote", true), fonte("nativo", true)) == "pacote")
    check(chamadas == listOf("local", "pacote"))
    check(IconeDados.priorizar(fonte("local", false), fonte("pacote", false), fonte("nativo", true)) == "nativo")
    println("Ícones: dados, limite e prioridade passaram.")
}
