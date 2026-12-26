package io.github.gabrielsarmento97.pausa.dominio

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** O domínio precisa continuar em Kotlin puro (constituição, princípio IV). */
class PurezaTest {

    // O Gradle executa os testes a partir da pasta do módulo.
    private val pasta = File("src/main/kotlin/io/github/gabrielsarmento97/pausa/dominio")

    @Test
    fun `dominio nao importa o Android`() {
        val arquivos = pasta.walk().filter { it.extension == "kt" }.toList()
        assertTrue("Nenhum arquivo encontrado em ${pasta.absolutePath}", arquivos.isNotEmpty())

        val proibido = Regex("""^\s*import\s+androidx?\.""")
        val infracoes = arquivos.flatMap { arquivo ->
            arquivo.readLines().filter { proibido.containsMatchIn(it) }.map { "${arquivo.name}: ${it.trim()}" }
        }

        assertEquals(emptyList<String>(), infracoes)
    }
}
