package io.github.gabrielsarmento97.pausa.dominio

/** O que a lista mostra de um app limitado. É calculada por [Motor.situacao] e nunca guardada. */
sealed interface Situacao {
    /** O tempo que diminui sozinho nesta situação. Nulo quando nada muda até o próximo evento. */
    val correndoMs: Long?

    /** Quanto do limite já foi usado, de 0 a 1, para a barra. */
    val parteUsada: Float

    data class SemUso(val restanteMs: Long) : Situacao {
        override val correndoMs get() = null
        override val parteUsada get() = 0f
    }

    /** [limiteMs] é o do início do ciclo, e não o configurado agora. */
    data class EmUso(val restanteMs: Long, val limiteMs: Long) : Situacao {
        override val correndoMs get() = restanteMs
        override val parteUsada get() = usada(restanteMs, limiteMs)
    }

    /** Usado em parte e fora da tela: o limite inteiro volta em [zeraEmMs]. */
    data class Pausado(val restanteMs: Long, val zeraEmMs: Long, val limiteMs: Long) : Situacao {
        override val correndoMs get() = zeraEmMs
        override val parteUsada get() = usada(restanteMs, limiteMs)
    }

    /** [totalMs] é o cooldown do início do ciclo. */
    data class EmCooldown(val liberaEmMs: Long, val totalMs: Long) : Situacao {
        override val correndoMs get() = liberaEmMs
        override val parteUsada get() = 1f
    }
}

private fun usada(restanteMs: Long, limiteMs: Long) =
    ((limiteMs - restanteMs).toFloat() / limiteMs).coerceIn(0f, 1f)

/** O cooldown mais perto do fim. É calculado por [Motor.proximaLiberacao] e nunca guardado. */
data class Destaque(val pacote: String, val restanteMs: Long, val totalMs: Long) {
    /** Descontado do restante como ele é mostrado, para os dois sempre somarem o total. */
    val passadoMs get() = (totalMs - segundosMostrados(restanteMs) * 1000).coerceAtLeast(0)

    /** Quanto do cooldown já passou, de 0 a 1, para a barra. */
    val fracao get() = (passadoMs.toFloat() / totalMs).coerceIn(0f, 1f)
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

/** Arredonda para cima, para só chegar a zero quando o tempo de fato terminar. */
fun segundosMostrados(ms: Long): Long = (ms + 999) / 1000

/** Horas, minutos e segundos. */
private fun partes(ms: Long): Triple<Long, Long, Long> {
    val total = segundosMostrados(ms)
    return Triple(total / 3600, total / 60 % 60, total % 60)
}

/** Quanto esperar até o texto de [formatarRestante] mudar. Sempre entre 1 e 1000 ms. */
fun ateMudarSegundo(ms: Long): Long = (ms - 1).mod(1000L) + 1
