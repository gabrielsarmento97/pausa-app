package io.github.gabrielsarmento97.pausa.dominio

/** Limite de uso e cooldown, em minutos inteiros. */
data class Tempos(val limiteMin: Int, val cooldownMin: Int) {
    init {
        require(limiteMin in FAIXA_LIMITE) { "Limite fora da faixa: $limiteMin" }
        require(cooldownMin in FAIXA_COOLDOWN) { "Cooldown fora da faixa: $cooldownMin" }
    }

    val limiteMs get() = limiteMin * 60_000L
    val cooldownMs get() = cooldownMin * 60_000L

    companion object {
        val FAIXA_LIMITE = 1..180
        val FAIXA_COOLDOWN = 1..1440
        val PADRAO = Tempos(limiteMin = 5, cooldownMin = 15)

        /** Nulo se o texto não for um número inteiro dentro da [faixa]. */
        fun lerMinutos(texto: String, faixa: IntRange): Int? = texto.trim().toIntOrNull()?.takeIf { it in faixa }
    }
}
