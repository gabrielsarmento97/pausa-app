package io.github.gabrielsarmento97.pausa.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Situação mostrada na lista, com limite de 5 min e cooldown de 15 min. */
class SituacaoTest {

    private val s = Simulador(A)

    private fun usarESair(ms: Long) {
        s.mostrar(A)
        s.usar(ms)
        s.mostrar(INICIO)
    }

    private fun esgotarESair() = usarESair(5 * MINUTO)

    // Formato e espera

    @Test
    fun `formato arredonda para cima e so mostra horas a partir de uma`() {
        assertEquals("00m 00s", formatarRestante(0))
        assertEquals("00m 01s", formatarRestante(1))
        assertEquals("00m 01s", formatarRestante(1 * SEGUNDO))
        assertEquals("59m 59s", formatarRestante(60 * MINUTO - 1 * SEGUNDO))
        assertEquals("1h 00m 00s", formatarRestante(60 * MINUTO))
    }

    @Test
    fun `leitura por extenso usa o mesmo arredondamento e omite o que for zero`() {
        assertEquals("0 segundos", descreverRestante(0))
        assertEquals("1 segundo", descreverRestante(1))
        assertEquals("1 minuto", descreverRestante(1 * MINUTO))
        assertEquals("14 minutos e 55 segundos", descreverRestante(14 * MINUTO + 55 * SEGUNDO))
        assertEquals("1 hora", descreverRestante(60 * MINUTO))
        assertEquals("2 horas, 1 minuto e 9 segundos", descreverRestante(121 * MINUTO + 9 * SEGUNDO))
    }

    @Test
    fun `espera vai ate o segundo mostrado mudar`() {
        assertEquals(1L, ateMudarSegundo(1))
        assertEquals(999L, ateMudarSegundo(999))
        assertEquals(1000L, ateMudarSegundo(1000))
        assertEquals(1L, ateMudarSegundo(1001))
    }

    // Cada situação

    @Test
    fun `app sem registro ou desligado nao tem situacao`() {
        assertNull(s.situacao(B))

        s.evento(Evento.Alternar(A, ligado = false))
        assertNull(s.situacao(A))
    }

    @Test
    fun `sem uso contado mostra o limite inteiro parado`() {
        assertEquals(Situacao.SemUso(5 * MINUTO), s.situacao(A))
        assertNull(s.situacao(A)!!.correndoMs)

        s.passar(1 * MINUTO)
        assertEquals(Situacao.SemUso(5 * MINUTO), s.situacao(A))
    }

    @Test
    fun `sem uso contado mostra o limite proprio`() {
        s.evento(Evento.DefinirProprios(A, Tempos(limiteMin = 8, cooldownMin = 20)))

        assertEquals(Situacao.SemUso(8 * MINUTO), s.situacao(A))
    }

    @Test
    fun `em uso o restante diminui`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        assertEquals(Situacao.EmUso(2 * MINUTO), s.situacao(A))

        s.passar(1 * SEGUNDO)
        assertEquals(Situacao.EmUso(2 * MINUTO - 1 * SEGUNDO), s.situacao(A))
        assertEquals(2 * MINUTO - 1 * SEGUNDO, s.situacao(A)!!.correndoMs)
    }

    @Test
    fun `pausado mantem o restante e conta o tempo para zerar`() {
        usarESair(3 * MINUTO)
        s.passar(4 * MINUTO)

        assertEquals(Situacao.Pausado(2 * MINUTO, zeraEmMs = 11 * MINUTO), s.situacao(A))
        assertEquals(11 * MINUTO, s.situacao(A)!!.correndoMs)
    }

    @Test
    fun `em cooldown mostra o tempo ate a liberacao`() {
        esgotarESair()
        s.passar(6 * MINUTO)

        assertEquals(Situacao.EmCooldown(9 * MINUTO), s.situacao(A))
        assertEquals(9 * MINUTO, s.situacao(A)!!.correndoMs)
    }

    @Test
    fun `liberado com o popup na tela mostra o limite inteiro`() {
        s.mostrar(A)
        s.usar(20 * MINUTO)

        assertEquals(Popup.Liberado(A), s.popup)
        assertEquals(Situacao.SemUso(5 * MINUTO), s.situacao(A))
    }

    @Test
    fun `cada app tem a sua situacao`() {
        val dois = Simulador(A, B)
        dois.mostrar(A)
        dois.usar(5 * MINUTO)
        dois.mostrar(B)
        dois.usar(5 * MINUTO)
        dois.mostrar(INICIO)

        assertEquals(Situacao.EmCooldown(10 * MINUTO), dois.situacao(A))
        assertEquals(Situacao.EmCooldown(15 * MINUTO), dois.situacao(B))
    }

    // Limites exatos, sem nenhum evento no meio

    @Test
    fun `fim do limite vira cooldown inteiro`() {
        s.mostrar(A)
        s.passar(5 * MINUTO - 1)
        assertEquals(Situacao.EmUso(1), s.situacao(A))

        s.passar(1)
        assertEquals(Situacao.EmCooldown(15 * MINUTO), s.situacao(A))
    }

    @Test
    fun `fim da ausencia devolve o limite inteiro`() {
        usarESair(3 * MINUTO)
        s.passar(15 * MINUTO - 1)
        assertEquals(Situacao.Pausado(2 * MINUTO, zeraEmMs = 1), s.situacao(A))

        s.passar(1)
        assertEquals(Situacao.SemUso(5 * MINUTO), s.situacao(A))
    }

    @Test
    fun `fim do cooldown devolve o limite inteiro`() {
        esgotarESair()
        s.passar(15 * MINUTO - 1)
        assertEquals(Situacao.EmCooldown(1), s.situacao(A))

        s.passar(1)
        assertEquals(Situacao.SemUso(5 * MINUTO), s.situacao(A))
    }

    // Mudanças de configuração

    @Test
    fun `tempos alterados com o app pausado so valem no proximo ciclo`() {
        usarESair(3 * MINUTO)
        s.evento(Evento.DefinirGerais(Tempos(limiteMin = 10, cooldownMin = 20)))
        assertEquals(Situacao.Pausado(2 * MINUTO, zeraEmMs = 15 * MINUTO), s.situacao(A))

        s.passar(15 * MINUTO)
        assertEquals(Situacao.SemUso(10 * MINUTO), s.situacao(A))
    }

    @Test
    fun `tempos alterados no cooldown so valem no proximo ciclo`() {
        esgotarESair()
        s.evento(Evento.DefinirProprios(A, Tempos(limiteMin = 10, cooldownMin = 1)))
        s.passar(6 * MINUTO)
        assertEquals(Situacao.EmCooldown(9 * MINUTO), s.situacao(A))

        s.passar(9 * MINUTO)
        assertEquals(Situacao.SemUso(10 * MINUTO), s.situacao(A))
    }

    @Test
    fun `desligado no cooldown mostra o cooldown ate o fim e depois nada`() {
        esgotarESair()
        s.evento(Evento.Alternar(A, ligado = false))
        s.passar(15 * MINUTO - 1)
        assertEquals(Situacao.EmCooldown(1), s.situacao(A))

        // Sem evento: o estado ainda diz ligado, como acontece com o serviço desconectado.
        s.passar(1)
        assertTrue(s.app(A)!!.ligado)
        assertNull(s.situacao(A))
    }

    @Test
    fun `limite religado mostra o uso restante de fato`() {
        usarESair(3 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = false))
        assertNull(s.situacao(A))

        s.passar(4 * MINUTO)
        s.evento(Evento.Alternar(A, ligado = true))
        assertEquals(Situacao.Pausado(2 * MINUTO, zeraEmMs = 11 * MINUTO), s.situacao(A))
    }

    @Test
    fun `app desinstalado nao tem situacao`() {
        usarESair(3 * MINUTO)
        s.evento(Evento.Desinstalado(A))

        assertNull(s.situacao(A))
    }

    // Ausência e tela apagada

    @Test
    fun `voltar ao app e sair de novo recomeca o tempo para zerar`() {
        usarESair(3 * MINUTO)
        s.passar(4 * MINUTO)
        usarESair(10 * SEGUNDO)

        assertEquals(Situacao.Pausado(2 * MINUTO - 10 * SEGUNDO, zeraEmMs = 15 * MINUTO), s.situacao(A))
    }

    @Test
    fun `tela apagada durante o uso vira ausencia`() {
        s.mostrar(A)
        s.usar(3 * MINUTO)
        s.evento(Evento.Tela(ativa = false))
        s.passar(4 * MINUTO)

        assertEquals(Situacao.Pausado(2 * MINUTO, zeraEmMs = 11 * MINUTO), s.situacao(A))
    }

    @Test
    fun `ausencia e cooldown seguem correndo com a tela apagada`() {
        val dois = Simulador(A, B)
        dois.mostrar(A)
        dois.usar(5 * MINUTO)
        dois.mostrar(B)
        dois.usar(3 * MINUTO)
        dois.mostrar(INICIO)
        dois.passar(1 * MINUTO)
        dois.evento(Evento.Tela(ativa = false))
        dois.passar(3 * MINUTO)

        assertEquals(Situacao.EmCooldown(8 * MINUTO), dois.situacao(A))
        assertEquals(Situacao.Pausado(2 * MINUTO, zeraEmMs = 11 * MINUTO), dois.situacao(B))
    }

    // Queda e reinício

    /** A lista e o pop-up precisam mostrar o mesmo tempo (FR-012). */
    private fun conferirComPopup(esperadoMs: Long) {
        assertEquals(Situacao.EmCooldown(esperadoMs), s.situacao(A))
        s.mostrar(A)
        assertEquals(Popup.Cooldown(A, esperadoMs), s.popup)
    }

    @Test
    fun `cooldown apos queda e igual ao do popup`() {
        esgotarESair()
        s.passar(4 * MINUTO)
        s.derrubar(foraMs = 1 * MINUTO)

        conferirComPopup(10 * MINUTO)
    }

    @Test
    fun `cooldown apos reinicio com rede e igual ao do popup`() {
        esgotarESair()
        s.reiniciar(desligadoMs = 5 * MINUTO, ligadoMs = 1 * MINUTO, comRede = true)

        conferirComPopup(9 * MINUTO)
    }

    @Test
    fun `cooldown apos reinicio sem rede e igual ao do popup`() {
        esgotarESair()
        s.reiniciar(desligadoMs = 5 * MINUTO, ligadoMs = 1 * MINUTO, comRede = false)

        conferirComPopup(14 * MINUTO)
    }

    @Test
    fun `uso interrompido por queda aparece pausado desde a ultima gravacao`() {
        s.mostrar(A)
        s.usar(2 * MINUTO + 9 * SEGUNDO)
        s.derrubar(foraMs = 2 * SEGUNDO)

        assertEquals(Situacao.Pausado(3 * MINUTO, zeraEmMs = 15 * MINUTO - 11 * SEGUNDO), s.situacao(A))
    }

    // Consultar não muda nada (FR-013)

    @Test
    fun `consultar a cada segundo nao muda o estado nem os eventos seguintes`() {
        val consultado = Simulador(A)
        val outro = Simulador(A)
        fun comparar(ms: Long) {
            repeat((ms / SEGUNDO).toInt()) {
                consultado.passar(SEGUNDO)
                val antes = consultado.estado
                consultado.situacao(A)
                assertEquals(antes, consultado.estado)
            }
            outro.passar(ms)
        }

        for (pacote in listOf(A, INICIO, A, INICIO, A)) {
            consultado.mostrar(pacote)
            outro.mostrar(pacote)
            assertEquals(outro.resultado, consultado.resultado)
            comparar(3 * MINUTO)
        }
        consultado.evento(Evento.Prazo)
        outro.evento(Evento.Prazo)
        assertEquals(outro.resultado, consultado.resultado)
    }
}
