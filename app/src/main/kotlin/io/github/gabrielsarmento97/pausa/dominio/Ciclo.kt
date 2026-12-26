package io.github.gabrielsarmento97.pausa.dominio

/**
 * Situação de um app limitado. Zerado é a ausência de ciclo. Os valores guardados são os do momento `desde`; os atuais
 * são calculados a partir dele. Os tempos são os do início do ciclo.
 */
sealed interface Ciclo {
    val tempos: Tempos

    data class EmUso(override val tempos: Tempos, val usadoMs: Long, val desde: Momento) : Ciclo {
        fun usadoEm(agora: Momento) = usadoMs + Momento.intervalo(desde, agora)
    }

    data class Pausado(
        override val tempos: Tempos,
        val usadoMs: Long,
        val ausenteMs: Long,
        val desde: Momento,
    ) : Ciclo {
        fun ausenteEm(agora: Momento) = ausenteMs + Momento.intervalo(desde, agora)
    }

    data class EmCooldown(override val tempos: Tempos, val restanteMs: Long, val desde: Momento) : Ciclo {
        fun restanteEm(agora: Momento) = (restanteMs - Momento.intervalo(desde, agora)).coerceAtLeast(0)
    }

    /** O cooldown terminou com o app na tela. Dura só enquanto o pop-up espera a escolha e não é gravado. */
    data class Liberado(override val tempos: Tempos) : Ciclo
}
