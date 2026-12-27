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

/** Com as unidades, para não parecer hora do relógio. */
fun formatarRestante(ms: Long): String {
    val (horas, minutos, segundos) = partes(ms)
    return if (horas > 0) "%dh %02dm %02ds".format(horas, minutos, segundos) else "%02dm %02ds".format(minutos, segundos)
}

/** O mesmo tempo por extenso, para o leitor de tela: "14m" poderia ser lido como metros. */
fun descreverRestante(ms: Long): String {
    val (horas, minutos, segundos) = partes(ms)
    val textos = listOf(horas to "hora", minutos to "minuto", segundos to "segundo")
        .filter { (valor, _) -> valor > 0 }
        .map { (valor, unidade) -> if (valor == 1L) "1 $unidade" else "$valor ${unidade}s" }
    return when (textos.size) {
        0 -> "0 segundos"
        1 -> textos.single()
        else -> textos.dropLast(1).joinToString() + " e " + textos.last()
    }
}

/** Horas, minutos e segundos. Arredonda para cima, para só chegar a zero quando o tempo de fato terminar. */
private fun partes(ms: Long): Triple<Long, Long, Long> {
    val total = (ms + 999) / 1000
    return Triple(total / 3600, total / 60 % 60, total % 60)
}

/** Quanto esperar até o texto de [formatarRestante] mudar. Sempre entre 1 e 1000 ms. */
fun ateMudarSegundo(ms: Long): Long = (ms - 1).mod(1000L) + 1
