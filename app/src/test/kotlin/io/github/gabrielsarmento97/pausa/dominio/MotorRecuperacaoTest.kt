package io.github.gabrielsarmento97.pausa.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorRecuperacaoTest {

    private val s = Simulador(A)

    private fun esgotar() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
    }

    @Test
    fun `queda durante o uso perde no maximo 10 segundos`() {
        s.mostrar(A)
        s.usar(2 * MINUTO + 9 * SEGUNDO)
        s.derrubar(foraMs = 2 * SEGUNDO)
        s.mostrar(A)

        assertEquals(2 * MINUTO, s.usadoMs(A))
    }

    @Test
    fun `tempo sem monitoramento conta como ausencia`() {
        s.mostrar(A)
        s.usar(2 * MINUTO)
        s.derrubar(foraMs = 15 * MINUTO)
        s.mostrar(A)

        assertEquals(0, s.usadoMs(A))
    }

    @Test
    fun `queda durante o cooldown nao muda o restante`() {
        esgotar()
        s.usar(4 * MINUTO)
        s.derrubar(foraMs = 1 * MINUTO)
        s.mostrar(A)

        assertEquals(Popup.Cooldown(A, 10 * MINUTO), s.popup)
    }

    @Test
    fun `desligamento pendente se cumpre se o cooldown acabou durante a queda`() {
        esgotar()
        s.evento(Evento.Alternar(A, ligado = false))
        s.derrubar(foraMs = 15 * MINUTO)

        assertEquals(false, s.app(A)!!.ligado)
    }

    @Test
    fun `reinicio com relogio de rede conta o periodo desligado`() {
        esgotar()
        s.reiniciar(desligadoMs = 5 * MINUTO, ligadoMs = 1 * MINUTO, comRede = true)
        s.mostrar(A)

        assertEquals(Popup.Cooldown(A, 9 * MINUTO), s.popup)
    }

    @Test
    fun `reinicio sem relogio de rede conta so o tempo ligado`() {
        esgotar()
        s.reiniciar(desligadoMs = 5 * MINUTO, ligadoMs = 1 * MINUTO, comRede = false)
        s.mostrar(A)

        assertEquals(Popup.Cooldown(A, 14 * MINUTO), s.popup)
    }

    @Test
    fun `periodo desligado e confirmado quando o relogio de rede volta`() {
        esgotar()
        s.reiniciar(desligadoMs = 5 * MINUTO, ligadoMs = 1 * MINUTO, comRede = false)
        s.mostrar(A)
        // Apagar a tela grava o estado, mas não pode perder a referência de antes do reinício.
        s.evento(Evento.Tela(ativa = false))
        s.passar(1 * MINUTO)
        s.obterRede()
        s.evento(Evento.Tela(ativa = true))

        assertEquals(Popup.Cooldown(A, 8 * MINUTO), s.popup)
    }

    @Test
    fun `sem rede nenhuma o tempo ligado se acumula entre reinicios`() {
        val semRede = Simulador(A, agora = Momento(inicializacao = 1, decorridoMs = 1_000_000, redeMs = null))
        semRede.mostrar(A)
        semRede.usar(5 * MINUTO)
        semRede.passar(4 * MINUTO)
        semRede.evento(Evento.Desligando)

        val depois = Motor.recuperar(
            semRede.estado.configuracao,
            semRede.estado.ciclos,
            Momento(inicializacao = 2, decorridoMs = 1 * MINUTO, redeMs = null),
        )
        val agora = Momento(inicializacao = 2, decorridoMs = 1 * MINUTO, redeMs = null)

        assertEquals(10 * MINUTO, (depois.ciclos[A] as Ciclo.EmCooldown).restanteEm(agora))
    }

    @Test
    fun `uso interrompido por reinicio continua de onde parou`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.reiniciar(desligadoMs = 1 * MINUTO, ligadoMs = 1 * MINUTO, comRede = true)
        s.mostrar(A)

        assertEquals(3 * MINUTO, s.usadoMs(A))
    }

    @Test
    fun `chamada suspende o popup e o cooldown segue`() {
        esgotar()
        s.evento(Evento.Chamada(emCurso = true))
        assertNull(s.popup)
        s.usar(3 * MINUTO)
        s.evento(Evento.Chamada(emCurso = false))

        assertEquals(Popup.Cooldown(A, 12 * MINUTO), s.popup)
    }

    @Test
    fun `uso durante a chamada conta e o popup aparece ao fim dela`() {
        s.mostrar(A)
        s.evento(Evento.Chamada(emCurso = true))
        s.usar(6 * MINUTO)
        assertNull(s.popup)
        assertTrue(s.ciclo(A) is Ciclo.EmCooldown)
        s.evento(Evento.Chamada(emCurso = false))

        assertEquals(Popup.Cooldown(A, 14 * MINUTO), s.popup)
    }
}
