package io.github.gabrielsarmento97.pausa.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorAppsTest {

    private val s = Simulador(A, B)

    @Test
    fun `trocar de app pausa um e conta o outro`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.mostrar(B)
        s.usar(4 * MINUTO)

        assertEquals(3 * MINUTO, s.usadoMs(A))
        assertEquals(4 * MINUTO, s.usadoMs(B))
    }

    @Test
    fun `cooldown de um app nao afeta o outro`() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
        s.mostrar(B)

        assertNull(s.popup)
        assertEquals(0, s.usadoMs(B))
    }

    @Test
    fun `dois apps visiveis contam cada um o seu tempo`() {
        s.mostrar(A)
        s.usar(2 * MINUTO)
        s.mostrar(A, B)
        s.usar(1 * MINUTO)

        assertEquals(3 * MINUTO, s.usadoMs(A))
        assertEquals(1 * MINUTO, s.usadoMs(B))
    }

    @Test
    fun `com dois em cooldown o popup mostra o de maior restante`() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
        s.mostrar(B)
        s.usar(5 * MINUTO)
        s.mostrar(A, B)

        assertEquals(10 * MINUTO, s.restanteMs(A))
        assertEquals(Popup.Cooldown(B, 15 * MINUTO), s.popup)
    }

    @Test
    fun `cooldown de um app visivel prevalece sobre outro ja liberado`() {
        s.mostrar(A)
        s.usar(1 * MINUTO)
        s.mostrar(A, B)
        s.usar(5 * MINUTO)
        s.usar(14 * MINUTO)

        assertTrue(s.ciclo(A) is Ciclo.Liberado)
        assertEquals(Popup.Cooldown(B, 1 * MINUTO), s.popup)
    }

    @Test
    fun `app nao limitado e ignorado`() {
        s.mostrar("app.livre")
        s.usar(60 * MINUTO)

        assertNull(s.popup)
        assertNull(s.prazoMs)
        assertTrue(s.estado.ciclos.isEmpty())
    }

    @Test
    fun `tela apagada conta como ausencia`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.evento(Evento.Tela(ativa = false))
        assertNull(s.prazoMs)
        s.passar(15 * MINUTO)
        s.evento(Evento.Tela(ativa = true))

        assertEquals(0, s.usadoMs(A))
    }

    @Test
    fun `tela apagada por pouco tempo so pausa`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.evento(Evento.Tela(ativa = false))
        s.passar(10 * MINUTO)
        s.evento(Evento.Tela(ativa = true))

        assertEquals(3 * MINUTO, s.usadoMs(A))
    }

    @Test
    fun `cooldown corre com a tela apagada e sem popup`() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
        s.evento(Evento.Tela(ativa = false))
        assertNull(s.popup)
        s.passar(6 * MINUTO)
        s.evento(Evento.Tela(ativa = true))

        assertEquals(Popup.Cooldown(A, 9 * MINUTO), s.popup)
    }

    @Test
    fun `ausencias curtas nao se somam`() {
        s.mostrar(A)
        s.usar(1 * MINUTO)
        repeat(3) {
            s.mostrar(INICIO)
            s.passar(10 * MINUTO)
            s.mostrar(A)
            s.usar(1 * MINUTO)
        }

        assertEquals(4 * MINUTO, s.usadoMs(A))
    }

    @Test
    fun `apagar a tela durante a ausencia nao reinicia a ausencia`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.mostrar(INICIO)
        s.passar(8 * MINUTO)
        s.evento(Evento.Tela(ativa = false))
        s.passar(7 * MINUTO)
        s.evento(Evento.Tela(ativa = true))
        s.mostrar(A)

        assertEquals(0, s.usadoMs(A))
    }

    @Test
    fun `ligar o limite com o app visivel comeca a contar`() {
        s.mostrar("app.c")
        s.passar(10 * MINUTO)
        s.evento(Evento.Alternar("app.c", ligado = true))

        assertEquals(0, s.usadoMs("app.c"))
    }

    @Test
    fun `desligar fora do cooldown e imediato e religar nao renova o tempo`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = false))
        assertFalse(s.app(A)!!.ligado)
        s.usar(6 * MINUTO)
        assertNull(s.popup)
        s.evento(Evento.Alternar(A, ligado = true))

        assertEquals(3 * MINUTO, s.usadoMs(A))
    }

    @Test
    fun `desligar no cooldown so vale no fim`() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = false))
        assertTrue(s.app(A)!!.ligado)
        assertTrue(s.app(A)!!.desligarAoFim)
        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)

        s.usar(15 * MINUTO)
        assertFalse(s.app(A)!!.ligado)
        assertFalse(s.app(A)!!.desligarAoFim)
        s.evento(Evento.VoltarAoApp(A))
        assertNull(s.popup)
        assertNull(s.ciclo(A))
    }

    @Test
    fun `desligamento pendente se cumpre com o app fechado`() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = false))
        s.mostrar(INICIO)
        s.usar(15 * MINUTO)

        assertFalse(s.app(A)!!.ligado)
    }

    @Test
    fun `religar antes do fim cancela o desligamento`() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = false))
        s.evento(Evento.Alternar(A, ligado = true))
        s.usar(15 * MINUTO)

        assertTrue(s.app(A)!!.ligado)
    }

    @Test
    fun `app desinstalado perde o registro e o ciclo`() {
        s.mostrar(A)
        s.usar(1 * MINUTO)
        s.mostrar(INICIO)
        s.evento(Evento.Desinstalado(A))

        assertNull(s.app(A))
        assertNull(s.ciclo(A))
    }
}
