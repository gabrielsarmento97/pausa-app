package io.github.gabrielsarmento97.pausa.dominio

import org.junit.Assert.assertEquals
import org.junit.Test

class MomentoTest {

    @Test
    fun `na mesma inicializacao usa o tempo decorrido`() {
        val de = Momento(inicializacao = 7, decorridoMs = 10_000, redeMs = null)
        val ate = Momento(inicializacao = 7, decorridoMs = 70_000, redeMs = null)

        assertEquals(60_000, Momento.intervalo(de, ate))
    }

    @Test
    fun `na mesma inicializacao ignora o relogio de rede`() {
        val de = Momento(inicializacao = 7, decorridoMs = 10_000, redeMs = 1_000_000)
        val ate = Momento(inicializacao = 7, decorridoMs = 70_000, redeMs = 9_000_000)

        assertEquals(60_000, Momento.intervalo(de, ate))
    }

    @Test
    fun `no mesmo instante o intervalo e zero`() {
        val momento = Momento(inicializacao = 7, decorridoMs = 10_000, redeMs = 1_000_000)

        assertEquals(0, Momento.intervalo(momento, momento))
    }

    @Test
    fun `apos reiniciar com relogio de rede conta o periodo desligado`() {
        val de = Momento(inicializacao = 7, decorridoMs = 500_000, redeMs = 1_000_000)
        val ate = Momento(inicializacao = 8, decorridoMs = 30_000, redeMs = 1_600_000)

        assertEquals(600_000, Momento.intervalo(de, ate))
    }

    @Test
    fun `apos reiniciar vale o tempo ligado quando supera a diferenca de rede`() {
        val de = Momento(inicializacao = 7, decorridoMs = 500_000, redeMs = 1_000_000)
        val ate = Momento(inicializacao = 8, decorridoMs = 30_000, redeMs = 1_010_000)

        assertEquals(30_000, Momento.intervalo(de, ate))
    }

    @Test
    fun `apos reiniciar sem relogio de rede no inicio conta so o tempo ligado`() {
        val de = Momento(inicializacao = 7, decorridoMs = 500_000, redeMs = null)
        val ate = Momento(inicializacao = 8, decorridoMs = 30_000, redeMs = 1_600_000)

        assertEquals(30_000, Momento.intervalo(de, ate))
    }

    @Test
    fun `apos reiniciar sem relogio de rede no fim conta so o tempo ligado`() {
        val de = Momento(inicializacao = 7, decorridoMs = 500_000, redeMs = 1_000_000)
        val ate = Momento(inicializacao = 8, decorridoMs = 30_000, redeMs = null)

        assertEquals(30_000, Momento.intervalo(de, ate))
    }

    @Test
    fun `nunca e negativo na mesma inicializacao`() {
        val de = Momento(inicializacao = 7, decorridoMs = 70_000, redeMs = null)
        val ate = Momento(inicializacao = 7, decorridoMs = 10_000, redeMs = null)

        assertEquals(0, Momento.intervalo(de, ate))
    }

    @Test
    fun `nunca e negativo quando o relogio de rede recua`() {
        val de = Momento(inicializacao = 7, decorridoMs = 500_000, redeMs = 2_000_000)
        val ate = Momento(inicializacao = 8, decorridoMs = 0, redeMs = 1_000_000)

        assertEquals(0, Momento.intervalo(de, ate))
    }
}
