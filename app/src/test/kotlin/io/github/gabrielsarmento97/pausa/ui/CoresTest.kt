package io.github.gabrielsarmento97.pausa.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contraste mínimo entre as cores usadas juntas (FR-019), pela fórmula da WCAG. */
class CoresTest {

    @Test
    fun `formula confere com valores conhecidos`() {
        assertEquals(21.0, contraste(Color.White, Color.Black), 0.001)
        assertEquals(1.0, contraste(Color.Red, Color.Red), 0.001)
        // Exemplo usual da WCAG: o cinza mais claro aprovado sobre branco.
        assertEquals(4.54, contraste(Color(0xFF767676), Color.White), 0.01)
    }

    @Test
    fun `tema claro cumpre os contrastes`() = conferir(Cores.Claras)

    @Test
    fun `tema escuro cumpre os contrastes`() = conferir(Cores.Escuras)

    private fun conferir(cores: Cores) = with(cores) {
        val pares = listOf(
            Par("tinta / fundo", tinta, fundo, TEXTO),
            Par("tinta / rosado", tinta, rosado, TEXTO),
            Par("apagado / fundo", apagado, fundo, TEXTO),
            Par("apagado / rosado", apagado, rosado, TEXTO),
            Par("terracota / fundo", terracota, fundo, GRANDE_OU_ESTADO),
            Par("terracota / rosado", terracota, rosado, GRANDE_OU_ESTADO),
            Par("laranja / fundo", laranja, fundo, GRANDE_OU_ESTADO),
            Par("contraste / areia", contraste, areia, TEXTO),
            Par("contraste / verde", contraste, verde, TEXTO),
            Par("sobre terracota / terracota", sobreTerracota, terracota, TEXTO),
            Par("sobre contraste / contraste", sobreContraste, contraste, TEXTO),
        )
        val reprovados = pares
            .filter { contraste(it.frente, it.atras) < it.minimo }
            .map { "${it.nome}: ${contraste(it.frente, it.atras)}" }
        assertTrue("Abaixo do mínimo: $reprovados", reprovados.isEmpty())
    }

    private class Par(val nome: String, val frente: Color, val atras: Color, val minimo: Double)

    private fun contraste(a: Color, b: Color): Double {
        val (escura, clara) = listOf(luminancia(a), luminancia(b)).sorted()
        return (clara + 0.05) / (escura + 0.05)
    }

    private fun luminancia(cor: Color) =
        0.2126 * linear(cor.red) + 0.7152 * linear(cor.green) + 0.0722 * linear(cor.blue)

    private fun linear(canal: Float): Double =
        if (canal <= 0.04045f) canal / 12.92 else ((canal + 0.055) / 1.055).pow(2.4)

    private companion object {
        const val TEXTO = 4.5
        const val GRANDE_OU_ESTADO = 3.0
    }
}
