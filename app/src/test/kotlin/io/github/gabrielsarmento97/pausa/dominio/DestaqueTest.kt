package io.github.gabrielsarmento97.pausa.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Próxima liberação, mostrada no alto da tela, com limite de 5 min e cooldown de 15 min. */
class DestaqueTest {

    private val s = Simulador(A, B)

    private fun Simulador.esgotar(vararg pacotes: String) {
        mostrar(*pacotes)
        usar(5 * MINUTO)
        mostrar(INICIO)
    }

    private fun destaque(pacote: String, restanteMs: Long) = Destaque(pacote, restanteMs, totalMs = 15 * MINUTO)

    // Escolha do app

    @Test
    fun `sem cooldown nao ha destaque`() {
        assertNull(s.proximaLiberacao())
        assertNull(s.proximaLiberacao(A, B))

        s.mostrar(A)
        s.usar(3 * MINUTO)
        assertNull(s.proximaLiberacao(A, B))

        s.mostrar(INICIO)
        assertNull(s.proximaLiberacao(A, B))
    }

    @Test
    fun `um cooldown e o destaque mesmo com outro app em uso`() {
        s.esgotar(A)
        s.mostrar(B)
        s.usar(1 * MINUTO)

        assertEquals(destaque(A, 14 * MINUTO), s.proximaLiberacao(A, B))
        assertEquals(destaque(A, 14 * MINUTO), s.proximaLiberacao(B, A))
    }

    @Test
    fun `entre varios vale o mais proximo do fim em qualquer ordem da lista`() {
        s.esgotar(A)
        s.esgotar(B)

        assertEquals(destaque(A, 10 * MINUTO), s.proximaLiberacao(A, B))
        assertEquals(destaque(A, 10 * MINUTO), s.proximaLiberacao(B, A))
    }

    @Test
    fun `menos de um segundo de diferenca nao faz o destaque alternar`() {
        s.esgotar(B)
        // A termina 300 ms depois de B, então os dois mostram o mesmo segundo em parte do tempo.
        s.evento(Evento.DefinirProprios(A, Tempos(limiteMin = 5, cooldownMin = 10)))
        s.passar(300)
        s.esgotar(A)

        repeat(50) {
            assertEquals(B, s.proximaLiberacao(A, B)!!.pacote)
            s.passar(100)
        }
    }

    @Test
    fun `no empate vale o primeiro da lista ate o fim`() {
        s.esgotar(A, B)

        repeat(15 * 60) {
            assertEquals(A, s.proximaLiberacao(A, B)!!.pacote)
            assertEquals(B, s.proximaLiberacao(B, A)!!.pacote)
            s.passar(1 * SEGUNDO)
        }
        assertNull(s.proximaLiberacao(A, B))
    }

    @Test
    fun `app nao instalado nao aparece`() {
        s.esgotar(A)
        s.esgotar(B)

        assertEquals(destaque(B, 15 * MINUTO), s.proximaLiberacao(B))
        assertNull(s.proximaLiberacao(INICIO))
    }

    @Test
    fun `limite desligado no cooldown conta ate o fim`() {
        s.esgotar(A)
        s.evento(Evento.Alternar(A, ligado = false))
        s.passar(15 * MINUTO - 1)
        assertEquals(destaque(A, 1), s.proximaLiberacao(A, B))

        s.passar(1)
        assertNull(s.proximaLiberacao(A, B))
    }

    // Limites exatos, sem nenhum evento no meio

    @Test
    fun `passa ao proximo app e some no instante exato do fim`() {
        s.esgotar(A)
        s.esgotar(B)

        s.passar(10 * MINUTO - 1)
        assertEquals(destaque(A, 1), s.proximaLiberacao(A, B))
        s.passar(1)
        assertEquals(destaque(B, 5 * MINUTO), s.proximaLiberacao(A, B))

        s.passar(5 * MINUTO - 1)
        assertEquals(destaque(B, 1), s.proximaLiberacao(A, B))
        s.passar(1)
        assertNull(s.proximaLiberacao(A, B))
    }

    @Test
    fun `aparece no instante exato em que o limite termina`() {
        s.mostrar(A)
        s.passar(5 * MINUTO - 1)
        assertNull(s.proximaLiberacao(A, B))

        s.passar(1)
        assertEquals(destaque(A, 15 * MINUTO), s.proximaLiberacao(A, B))
    }

    // Barra e legendas

    @Test
    fun `6 de 15 min passados sao 40 por cento`() {
        s.esgotar(A)
        s.passar(6 * MINUTO)

        val atual = s.proximaLiberacao(A)!!
        assertEquals(6 * MINUTO, atual.passadoMs)
        assertEquals(15 * MINUTO, atual.totalMs)
        assertEquals(0.4f, atual.fracao, 0.0001f)
    }

    @Test
    fun `fracao vai de zero a um`() {
        s.esgotar(A)
        assertEquals(0f, s.proximaLiberacao(A)!!.fracao, 0f)

        s.passar(15 * MINUTO - 1)
        assertTrue(s.proximaLiberacao(A)!!.fracao in 0.99f..1f)
    }

    @Test
    fun `restante e passado mostrados somam o total com milissegundos quebrados`() {
        s.esgotar(A)
        for (ms in listOf(1L, 299L, 700L, 1L, 998L, 1L, 61_234L)) {
            s.passar(ms)
            val atual = s.proximaLiberacao(A)!!
            assertEquals(0L, atual.passadoMs % SEGUNDO)
            assertEquals(15 * 60L, segundosMostrados(atual.restanteMs) + segundosMostrados(atual.passadoMs))
        }
    }

    @Test
    fun `tempos alterados no cooldown nao mexem no destaque`() {
        s.esgotar(A)
        s.passar(6 * MINUTO)
        s.evento(Evento.DefinirGerais(Tempos(limiteMin = 1, cooldownMin = 60)))

        assertEquals(destaque(A, 9 * MINUTO), s.proximaLiberacao(A))
    }

    @Test
    fun `mostra o mesmo tempo que a linha do app`() {
        s.esgotar(A)
        s.passar(4 * MINUTO + 321)
        s.derrubar(foraMs = 1 * MINUTO)

        val linha = s.situacao(A) as Situacao.EmCooldown
        assertEquals(Destaque(A, linha.liberaEmMs, linha.totalMs), s.proximaLiberacao(A))
    }
}
