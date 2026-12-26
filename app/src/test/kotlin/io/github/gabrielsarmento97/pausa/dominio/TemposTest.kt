package io.github.gabrielsarmento97.pausa.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class TemposTest {

    @Test
    fun `valores iniciais sao 5 e 15 minutos`() {
        assertEquals(Tempos(limiteMin = 5, cooldownMin = 15), Configuracao().gerais)
    }

    @Test
    fun `aceita os extremos das faixas`() {
        assertEquals(1 * MINUTO, Tempos(1, 1).limiteMs)
        assertEquals(1 * MINUTO, Tempos(1, 1).cooldownMs)
        assertEquals(180 * MINUTO, Tempos(180, 1440).limiteMs)
        assertEquals(1440 * MINUTO, Tempos(180, 1440).cooldownMs)
    }

    @Test
    fun `recusa valores fora das faixas`() {
        listOf(0 to 15, -1 to 15, 181 to 15, 5 to 0, 5 to -1, 5 to 1441).forEach { (limite, cooldown) ->
            assertThrows("$limite e $cooldown", IllegalArgumentException::class.java) { Tempos(limite, cooldown) }
        }
    }

    @Test
    fun `le o texto digitado dentro da faixa`() {
        assertEquals(1, Tempos.lerMinutos("1", Tempos.FAIXA_LIMITE))
        assertEquals(180, Tempos.lerMinutos(" 180 ", Tempos.FAIXA_LIMITE))
        assertEquals(1440, Tempos.lerMinutos("1440", Tempos.FAIXA_COOLDOWN))
    }

    @Test
    fun `texto vazio, fora da faixa ou que nao e inteiro nao tem valor`() {
        listOf("", " ", "0", "181", "-5", "2,5", "2.5", "cinco", "99999999999").forEach {
            assertNull(it, Tempos.lerMinutos(it, Tempos.FAIXA_LIMITE))
        }
        assertNull(Tempos.lerMinutos("0", Tempos.FAIXA_COOLDOWN))
        assertNull(Tempos.lerMinutos("1441", Tempos.FAIXA_COOLDOWN))
    }
}
