package io.github.gabrielsarmento97.pausa.dominio

/** O que a lista mostra de um app limitado. É calculada por [Motor.situacao] e nunca guardada. */
sealed interface Situacao {
    /** O tempo que diminui sozinho nesta situação. Nulo quando nada muda até o próximo evento. */
    val correndoMs: Long?

    data class SemUso(val restanteMs: Long) : Situacao {
        override val correndoMs get() = null
    }

    data class EmUso(val restanteMs: Long) : Situacao {
        override val correndoMs get() = restanteMs
    }

    /** Usado em parte e fora da tela: o limite inteiro volta em [zeraEmMs]. */
    data class Pausado(val restanteMs: Long, val zeraEmMs: Long) : Situacao {
        override val correndoMs get() = zeraEmMs
    }

    data class EmCooldown(val liberaEmMs: Long) : Situacao {
        override val correndoMs get() = liberaEmMs
    }
}

/** Arredonda para cima, para só chegar a zero quando o tempo de fato terminar. */
fun formatarRestante(ms: Long): String {
    val total = (ms + 999) / 1000
    val horas = total / 3600
    val minutos = total / 60 % 60
    val segundos = total % 60
    return if (horas > 0) "%d:%02d:%02d".format(horas, minutos, segundos) else "%02d:%02d".format(minutos, segundos)
}

/** Quanto esperar até o texto de [formatarRestante] mudar. Sempre entre 1 e 1000 ms. */
fun ateMudarSegundo(ms: Long): Long = (ms - 1).mod(1000L) + 1
