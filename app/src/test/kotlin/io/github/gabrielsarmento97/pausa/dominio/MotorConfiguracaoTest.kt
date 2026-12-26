package io.github.gabrielsarmento97.pausa.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mudanças de configuração, a partir de 5 min de limite e 15 min de cooldown gerais. */
class MotorConfiguracaoTest {

    private val s = Simulador(A, B)

    private fun definirGerais(limiteMin: Int, cooldownMin: Int) =
        s.evento(Evento.DefinirGerais(Tempos(limiteMin, cooldownMin)))

    private fun definirProprios(pacote: String, limiteMin: Int, cooldownMin: Int) =
        s.evento(Evento.DefinirProprios(pacote, Tempos(limiteMin, cooldownMin)))

    @Test
    fun `tempos gerais valem para todos os apps sem personalizacao`() {
        definirGerais(2, 3)
        s.mostrar(A)
        s.usar(2 * MINUTO)
        assertEquals(Popup.Cooldown(A, 3 * MINUTO), s.popup)

        s.mostrar(B)
        s.usar(2 * MINUTO)
        assertEquals(Popup.Cooldown(B, 3 * MINUTO), s.popup)
    }

    @Test
    fun `tempos proprios valem so para o app`() {
        definirProprios(A, 1, 2)
        s.mostrar(A)
        s.usar(1 * MINUTO)
        assertEquals(Popup.Cooldown(A, 2 * MINUTO), s.popup)

        s.mostrar(B)
        s.usar(5 * MINUTO)
        assertEquals(Popup.Cooldown(B, 15 * MINUTO), s.popup)
    }

    @Test
    fun `mudar os gerais nao altera os proprios`() {
        definirProprios(A, 1, 2)
        definirGerais(10, 20)
        s.mostrar(A)
        s.usar(1 * MINUTO)

        assertEquals(Popup.Cooldown(A, 2 * MINUTO), s.popup)
    }

    @Test
    fun `voltar aos gerais vale no proximo ciclo`() {
        definirProprios(A, 1, 2)
        s.mostrar(A)
        s.evento(Evento.DefinirProprios(A, null))
        s.usar(1 * MINUTO)
        assertEquals(Popup.Cooldown(A, 2 * MINUTO), s.popup)

        s.usar(2 * MINUTO)
        s.evento(Evento.VoltarAoApp(A))
        s.usar(5 * MINUTO)
        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)
    }

    @Test
    fun `mudanca durante o uso so vale no proximo ciclo`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        definirGerais(1, 1)
        assertNull(s.popup)
        s.usar(2 * MINUTO)
        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)

        s.usar(15 * MINUTO)
        s.evento(Evento.VoltarAoApp(A))
        s.usar(1 * MINUTO)
        assertEquals(Popup.Cooldown(A, 1 * MINUTO), s.popup)
    }

    @Test
    fun `mudanca com o app pausado mantem o limite e a ausencia do ciclo`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.mostrar(INICIO)
        definirGerais(10, 1)
        s.passar(15 * MINUTO - 1)
        s.mostrar(A)

        assertEquals(3 * MINUTO, s.usadoMs(A))
        s.usar(2 * MINUTO)
        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)
    }

    @Test
    fun `reduzir o cooldown ou aumentar o limite nao muda o cooldown atual`() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
        definirGerais(180, 1)
        definirProprios(A, 180, 1)
        assertEquals(Popup.Cooldown(A, 15 * MINUTO), s.popup)

        s.usar(15 * MINUTO - 1)
        assertEquals(Popup.Cooldown(A, 1), s.popup)
    }

    @Test
    fun `mudanca com o app liberado vale ao voltar a ele`() {
        s.mostrar(A)
        s.usar(20 * MINUTO)
        assertEquals(Popup.Liberado(A), s.popup)
        definirProprios(A, 2, 3)
        s.evento(Evento.VoltarAoApp(A))
        s.usar(2 * MINUTO)

        assertEquals(Popup.Cooldown(A, 3 * MINUTO), s.popup)
    }

    @Test
    fun `personalizar um app desligado nao o liga`() {
        definirProprios("app.c", 1, 1)
        s.mostrar("app.c")
        s.usar(10 * MINUTO)
        assertFalse(s.app("app.c")!!.ligado)
        assertNull(s.popup)

        s.evento(Evento.Alternar("app.c", ligado = true))
        s.usar(1 * MINUTO)
        assertEquals(Popup.Cooldown("app.c", 1 * MINUTO), s.popup)
    }

    @Test
    fun `usar os gerais num app nunca ligado nao cria registro`() {
        s.evento(Evento.DefinirProprios("app.c", null))

        assertNull(s.app("app.c"))
    }

    @Test
    fun `desligar e religar mantem os tempos proprios e o tempo usado`() {
        definirProprios(A, 4, 6)
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = false))
        s.usar(6 * MINUTO - 1)
        s.evento(Evento.Alternar(A, ligado = true))

        assertEquals(Tempos(4, 6), s.app(A)!!.tempos)
        assertEquals(3 * MINUTO, s.usadoMs(A))
    }

    @Test
    fun `religar depois de um cooldown inteiro desligado zera o tempo usado`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = false))
        s.usar(15 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = true))

        assertEquals(0, s.usadoMs(A))
    }

    @Test
    fun `mudar os tempos nao cancela nem antecipa o desligamento pendente`() {
        s.mostrar(A)
        s.usar(5 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = false))
        definirProprios(A, 1, 1)
        s.usar(15 * MINUTO - 1)
        assertTrue(s.app(A)!!.desligarAoFim)
        assertEquals(Popup.Cooldown(A, 1), s.popup)

        s.usar(1)
        assertFalse(s.app(A)!!.ligado)
        assertEquals(Tempos(1, 1), s.app(A)!!.tempos)
    }
}
