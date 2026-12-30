package io.github.gabrielsarmento97.pausa.dados

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AparenciaTest {

    @Test
    fun `sem nada gravado, nao ha escolha`() {
        assertNull(interpretarTema(null))
    }

    @Test
    fun `le os dois temas`() {
        assertEquals(Tema.CLARO, interpretarTema("claro"))
        assertEquals(Tema.ESCURO, interpretarTema("escuro"))
    }

    @Test
    fun `texto desconhecido vale como ausente`() {
        listOf("", " ", "azul", "CLARO", "escuro ").forEach { assertNull("\"$it\"", interpretarTema(it)) }
    }

    @Test
    fun `valor de outro tipo vale como ausente`() {
        listOf(1, 1L, 1f, true, setOf("claro")).forEach { assertNull("$it", interpretarTema(it)) }
    }

    @Test
    fun `o que e gravado e lido de volta`() {
        Tema.entries.forEach { assertEquals(it, interpretarTema(it.gravado)) }
    }
}
