package io.github.gabrielsarmento97.pausa.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Transições de data-model.md, com limite de 5 min e cooldown de 15 min. */
class MotorCicloTest {

    private val s = Simulador(A)

    private fun esgotar() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
    }

    @Test
    fun `app que fica visivel comeca a contar do zero`() {
        s.mostrar(A)

        assertTrue(s.ciclo(A) is Ciclo.EmUso)
        assertEquals(0, s.usadoMs(A))
        assertNull(s.popup)
    }

    @Test
    fun `um milissegundo antes do limite ainda nao bloqueia`() {
        s.mostrar(A)
        s.usar(5 * MINUTO - 1)

        assertNull(s.popup)
        assertEquals(1L, s.prazoMs)
    }

    @Test
    fun `no limite exato comeca o cooldown inteiro e mostra o popup`() {
        esgotar()

        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)
    }

    @Test
    fun `sair no exato limite tambem inicia o cooldown`() {
        s.mostrar(A)
        s.passar(5 * MINUTO)
        s.mostrar(INICIO)

        assertEquals(15 * MINUTO, s.restanteMs(A))
        assertNull(s.popup)
    }

    @Test
    fun `sair antes do limite pausa e voltar continua de onde parou`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.mostrar(INICIO)
        s.passar(4 * MINUTO)
        s.mostrar(A)

        assertEquals(3 * MINUTO, s.usadoMs(A))
        s.usar(2 * MINUTO)
        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)
    }

    @Test
    fun `ausencia um milissegundo menor que o cooldown nao zera`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.mostrar(INICIO)
        s.passar(15 * MINUTO - 1)
        s.mostrar(A)

        assertEquals(3 * MINUTO, s.usadoMs(A))
    }

    @Test
    fun `ausencia igual ao cooldown zera`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.mostrar(INICIO)
        s.passar(15 * MINUTO)
        s.mostrar(A)

        assertEquals(0, s.usadoMs(A))
    }

    @Test
    fun `cooldown corre com o app fechado e reabrir mostra o restante`() {
        esgotar()
        s.mostrar(INICIO)
        assertNull(s.popup)
        s.passar(6 * MINUTO)
        s.mostrar(A)

        assertEquals(Popup.Cooldown(A, 9 * MINUTO), s.popup)
    }

    @Test
    fun `um milissegundo antes do fim do cooldown ainda bloqueia`() {
        esgotar()
        s.mostrar(INICIO)
        s.passar(15 * MINUTO - 1)
        s.mostrar(A)

        assertEquals(Popup.Cooldown(A, 1), s.popup)
    }

    @Test
    fun `cooldown que termina com o app fechado zera a contagem`() {
        esgotar()
        s.mostrar(INICIO)
        s.passar(15 * MINUTO)
        s.mostrar(A)

        assertNull(s.popup)
        assertEquals(0, s.usadoMs(A))
    }

    @Test
    fun `cooldown que termina com o popup na tela libera sem contar`() {
        esgotar()
        s.usar(15 * MINUTO)
        assertEquals(Popup.Liberado(A), s.popup)

        s.usar(10 * MINUTO)
        assertEquals(Popup.Liberado(A), s.popup)
    }

    @Test
    fun `voltar ao app inicia uma contagem nova`() {
        esgotar()
        s.usar(16 * MINUTO)
        s.evento(Evento.VoltarAoApp(A))

        assertNull(s.popup)
        assertEquals(0, s.usadoMs(A))
        s.usar(5 * MINUTO)
        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)
    }

    @Test
    fun `sair do popup liberado zera`() {
        esgotar()
        s.usar(15 * MINUTO)
        s.mostrar(INICIO)

        assertNull(s.popup)
        assertNull(s.ciclo(A))
    }

    @Test
    fun `voltar ao app durante o cooldown nao tem efeito`() {
        esgotar()
        s.evento(Evento.VoltarAoApp(A))

        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)
    }
}
